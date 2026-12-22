package tech.meguustudio.odyssey.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.pack.ContentPackMerger
import tech.meguustudio.odyssey.engine.pack.ContentPackValidator
import tech.meguustudio.odyssey.engine.pack.LocaleOverlayPack
import tech.meguustudio.odyssey.engine.pack.MergedContentPack
import tech.meguustudio.odyssey.engine.pack.PackManifest
import tech.meguustudio.odyssey.engine.pack.PackType
import tech.meguustudio.odyssey.engine.pack.PartialContentPack
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

@Serializable
data class InstalledPackRecord(
    val packId: String,
    val name: String,
    val version: String,
    val author: String,
    val license: String,
    val attribution: String,
    val packType: PackType,
    val rulesetVersion: String,
    val locale: String,
    val entryCount: Int,
    val countsByCategory: Map<String, Int> = emptyMap(),
    val enabled: Boolean = true,
    val importedAtEpochMs: Long = 0L,
)

@Serializable
private data class PackRegistry(
    val packs: List<InstalledPackRecord> = emptyList(),
)

sealed interface PackImportError {
    data object UnsafePath : PackImportError
    data object SizeLimitExceeded : PackImportError
    data object MissingManifest : PackImportError
    data object InvalidJson : PackImportError
    data class RulesetMismatch(val packRuleset: String, val expectedRuleset: String) : PackImportError
    data class InvalidPack(val reason: String) : PackImportError
}

sealed interface PackImportResult {
    data class Success(val record: InstalledPackRecord) : PackImportResult
    data class Failure(val error: PackImportError) : PackImportResult
}

data class MergedPackLoadOutcome(
    val mergedPack: MergedContentPack,
    val installedRecords: List<InstalledPackRecord>,
    val skippedPackIds: List<String> = emptyList(),
)

fun ContentPack.totalCompendiumEntries(): Int =
    classes.size + species.size + backgrounds.size + feats.size +
        weapons.size + armor.size + consumables.size + gear.size + tools.size +
        magicItems.size + spells.size + monsters.size + glossary.size

class InstalledPackRepository(
    private val packsDir: File,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    constructor(context: Context) : this(File(context.filesDir, "packs"))

    companion object {
        const val MAX_UNCOMPRESSED_BYTES = 10L * 1024L * 1024L
        const val MAX_SINGLE_ENTRY_BYTES = 5L * 1024L * 1024L
        const val MAX_ZIP_ENTRIES = 64
        private val SAFE_PACK_ID = Regex("^[a-zA-Z0-9._-]{1,64}$")
        private val WINDOWS_DRIVE_PREFIX = Regex("^[a-zA-Z]:")
    }

    private val registryJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val registryFile: File get() = File(packsDir, "registry.json")
    private val registryTmpFile: File get() = File(packsDir, "registry.json.tmp")

    fun listInstalledPacks(): List<InstalledPackRecord> = runCatching {
        if (!registryFile.exists()) return emptyList()
        registryJson.decodeFromString<PackRegistry>(registryFile.readText(Charsets.UTF_8)).packs
    }.getOrDefault(emptyList())

    fun importFromStream(inputStream: InputStream, corePack: ContentPack): PackImportResult {
        if (!packsDir.exists()) packsDir.mkdirs()
        val rawFiles = when (val extracted = extractZipEntries(inputStream)) {
            is ZipExtractResult.Failure -> return PackImportResult.Failure(extracted.error)
            is ZipExtractResult.Success -> extracted.files
        }

        val normalizedFiles = normalizeRootFolder(rawFiles)
        val manifestRaw = normalizedFiles["manifest.json"]
            ?: return PackImportResult.Failure(PackImportError.MissingManifest)

        val manifest: PackManifest = try {
            ContentPackLoader.decodeManifest(manifestRaw)
        } catch (_: SerializationException) {
            return PackImportResult.Failure(PackImportError.InvalidJson)
        } catch (_: IllegalArgumentException) {
            return PackImportResult.Failure(PackImportError.InvalidJson)
        }

        if (!SAFE_PACK_ID.matches(manifest.packId)) {
            return PackImportResult.Failure(PackImportError.InvalidPack("Invalid pack ID '${manifest.packId}'."))
        }
        if (manifest.schemaVersion != ContentPackLoader.SUPPORTED_SCHEMA_VERSION) {
            return PackImportResult.Failure(
                PackImportError.InvalidPack("Unsupported schema version '${manifest.schemaVersion}'."),
            )
        }
        if (manifest.packType == PackType.CORE_RULESET) {
            return PackImportResult.Failure(
                PackImportError.InvalidPack("Custom packs cannot declare CORE_RULESET type."),
            )
        }
        if (manifest.rulesetVersion != corePack.manifest.rulesetVersion) {
            return PackImportResult.Failure(
                PackImportError.RulesetMismatch(manifest.rulesetVersion, corePack.manifest.rulesetVersion),
            )
        }

        for (mappedPath in manifest.files.values) {
            if (!isSafeRelativePath(mappedPath)) {
                return PackImportResult.Failure(PackImportError.UnsafePath)
            }
        }

        val countsByCategory: Map<String, Int> = try {
            if (manifest.packType == PackType.LOCALE_OVERLAY) {
                val overlay = ContentPackLoader.loadLocaleOverlayFromJsonMap(normalizedFiles)
                val errors = ContentPackValidator.validateLocaleOverlay(overlay, corePack)
                if (errors.isNotEmpty()) {
                    return PackImportResult.Failure(PackImportError.InvalidPack(errors.first().message))
                }
                countOverlayEntries(overlay)
            } else {
                val partial = ContentPackLoader.loadPartialFromJsonMap(normalizedFiles)
                val errors = ContentPackValidator.validatePartial(partial, corePack)
                if (errors.isNotEmpty()) {
                    return PackImportResult.Failure(PackImportError.InvalidPack(errors.first().message))
                }
                countPartialEntries(partial)
            }
        } catch (_: SerializationException) {
            return PackImportResult.Failure(PackImportError.InvalidJson)
        } catch (e: IllegalArgumentException) {
            return PackImportResult.Failure(PackImportError.InvalidPack(e.message ?: "Validation failed."))
        }

        val totalEntries = countsByCategory.values.sum()
        val packDir = File(packsDir, manifest.packId)
        val stagingDir = File(packsDir, ".staging_${manifest.packId}_${clockMs()}")
        try {
            stagingDir.mkdirs()
            val stagingRoot = stagingDir.canonicalPath
            normalizedFiles.forEach { (relPath, content) ->
                if (!isSafeRelativePath(relPath)) {
                    return PackImportResult.Failure(PackImportError.UnsafePath)
                }
                val target = File(stagingDir, relPath)
                if (!target.canonicalPath.startsWith(stagingRoot + File.separator)) {
                    return PackImportResult.Failure(PackImportError.UnsafePath)
                }
                target.parentFile?.mkdirs()
                target.writeText(content, Charsets.UTF_8)
            }
            if (packDir.exists()) {
                packDir.deleteRecursively()
            }
            if (!stagingDir.renameTo(packDir)) {
                stagingDir.copyRecursively(packDir, overwrite = true)
                stagingDir.deleteRecursively()
            }
        } catch (e: Exception) {
            stagingDir.deleteRecursively()
            return PackImportResult.Failure(PackImportError.InvalidPack(e.message ?: "Failed to store pack files."))
        }

        val record = InstalledPackRecord(
            packId = manifest.packId,
            name = manifest.name,
            version = manifest.version,
            author = manifest.author,
            license = manifest.license,
            attribution = manifest.attribution,
            packType = manifest.packType,
            rulesetVersion = manifest.rulesetVersion,
            locale = manifest.locale,
            entryCount = totalEntries,
            countsByCategory = countsByCategory,
            enabled = true,
            importedAtEpochMs = clockMs(),
        )
        val current = listInstalledPacks()
        val updated = if (current.any { it.packId == record.packId }) {
            current.map { if (it.packId == record.packId) record.copy(enabled = it.enabled) else it }
        } else {
            current + record
        }
        saveRegistry(updated)
        return PackImportResult.Success(updated.first { it.packId == record.packId })
    }

    fun setPackEnabled(packId: String, enabled: Boolean): List<InstalledPackRecord> {
        val updated = listInstalledPacks().map {
            if (it.packId == packId) it.copy(enabled = enabled) else it
        }
        saveRegistry(updated)
        return updated
    }

    fun removePack(packId: String): List<InstalledPackRecord> {
        if (SAFE_PACK_ID.matches(packId)) {
            val packDir = File(packsDir, packId)
            val rootCanonical = packsDir.canonicalPath
            if (packDir.exists() && packDir.canonicalPath.startsWith(rootCanonical + File.separator)) {
                packDir.deleteRecursively()
            }
        }
        val updated = listInstalledPacks().filterNot { it.packId == packId }
        saveRegistry(updated)
        return updated
    }

    fun buildMergedPack(corePack: ContentPack): MergedPackLoadOutcome {
        val records = listInstalledPacks()
        val expansions = mutableListOf<PartialContentPack>()
        val overlays = mutableListOf<LocaleOverlayPack>()
        val skipped = mutableListOf<String>()

        records.filter { it.enabled }.forEach { record ->
            val fileMap = readPackFiles(record.packId)
            if (fileMap == null) {
                skipped += record.packId
                return@forEach
            }
            val loaded = runCatching {
                if (record.packType == PackType.LOCALE_OVERLAY) {
                    val overlay = ContentPackLoader.loadLocaleOverlayFromJsonMap(fileMap)
                    val errors = ContentPackValidator.validateLocaleOverlay(overlay, corePack)
                    if (errors.isEmpty()) overlays += overlay else skipped += record.packId
                } else {
                    val partial = ContentPackLoader.loadPartialFromJsonMap(fileMap)
                    val errors = ContentPackValidator.validatePartial(partial, corePack)
                    if (errors.isEmpty()) expansions += partial else skipped += record.packId
                }
            }
            if (loaded.isFailure) skipped += record.packId
        }

        val mergeResult = ContentPackMerger.merge(corePack, expansions, overlays)
        val merged = mergeResult.merged ?: MergedContentPack(
            content = corePack,
            appliedPacks = listOf(corePack.manifest),
            provenance = emptyMap(),
        )
        return MergedPackLoadOutcome(
            mergedPack = merged,
            installedRecords = records,
            skippedPackIds = skipped,
        )
    }

    private fun readPackFiles(packId: String): Map<String, String>? {
        if (!SAFE_PACK_ID.matches(packId)) return null
        val packDir = File(packsDir, packId)
        if (!packDir.isDirectory) return null
        val rootPath = packDir.canonicalPath
        val result = mutableMapOf<String, String>()
        packDir.walkTopDown().filter { it.isFile && it.extension.equals("json", ignoreCase = true) }.forEach { file ->
            val canonical = file.canonicalPath
            if (!canonical.startsWith(rootPath + File.separator)) return null
            val rel = canonical.removePrefix(rootPath + File.separator).replace('\\', '/')
            result[rel] = file.readText(Charsets.UTF_8)
        }
        return result.takeIf { "manifest.json" in it }
    }

    private fun saveRegistry(packs: List<InstalledPackRecord>) {
        if (!packsDir.exists()) packsDir.mkdirs()
        val encoded = registryJson.encodeToString(PackRegistry.serializer(), PackRegistry(packs))
        registryTmpFile.writeText(encoded, Charsets.UTF_8)
        if (!registryTmpFile.renameTo(registryFile)) {
            registryFile.writeText(encoded, Charsets.UTF_8)
            registryTmpFile.delete()
        }
    }

    private sealed interface ZipExtractResult {
        data class Success(val files: Map<String, String>) : ZipExtractResult
        data class Failure(val error: PackImportError) : ZipExtractResult
    }

    private fun extractZipEntries(inputStream: InputStream): ZipExtractResult {
        val sandboxRoot = File(packsDir, ".zipcheck").canonicalPath
        val files = linkedMapOf<String, String>()
        var totalBytes = 0L
        var entryCount = 0
        val buffer = ByteArray(8192)

        ZipInputStream(inputStream).use { zis ->
            while (true) {
                val entry = try {
                    zis.nextEntry ?: break
                } catch (_: Exception) {
                    return ZipExtractResult.Failure(PackImportError.InvalidPack("Archive is unreadable or corrupted."))
                }
                entryCount++
                if (entryCount > MAX_ZIP_ENTRIES) {
                    return ZipExtractResult.Failure(PackImportError.InvalidPack("Archive contains too many entries."))
                }

                val normalizedName = entry.name.replace('\\', '/')
                if (!isSafeRelativePath(normalizedName, allowTrailingSlash = entry.isDirectory)) {
                    return ZipExtractResult.Failure(PackImportError.UnsafePath)
                }

                val resolved = File(sandboxRoot, normalizedName)
                if (resolved.canonicalPath != sandboxRoot &&
                    !resolved.canonicalPath.startsWith(sandboxRoot + File.separator)
                ) {
                    return ZipExtractResult.Failure(PackImportError.UnsafePath)
                }

                if (entry.isDirectory) {
                    zis.closeEntry()
                    continue
                }

                if (entry.size > MAX_SINGLE_ENTRY_BYTES || (entry.size > 0 && totalBytes + entry.size > MAX_UNCOMPRESSED_BYTES)) {
                    return ZipExtractResult.Failure(PackImportError.SizeLimitExceeded)
                }

                val baos = ByteArrayOutputStream()
                var entryBytes = 0L
                while (true) {
                    val read = zis.read(buffer)
                    if (read == -1) break
                    entryBytes += read
                    totalBytes += read
                    if (entryBytes > MAX_SINGLE_ENTRY_BYTES || totalBytes > MAX_UNCOMPRESSED_BYTES) {
                        return ZipExtractResult.Failure(PackImportError.SizeLimitExceeded)
                    }
                    baos.write(buffer, 0, read)
                }
                zis.closeEntry()

                if (normalizedName.lowercase().endsWith(".json")) {
                    files[normalizedName] = baos.toString(Charsets.UTF_8.name())
                }
            }
        }
        return ZipExtractResult.Success(files)
    }

    private fun isSafeRelativePath(rawPath: String, allowTrailingSlash: Boolean = false): Boolean {
        if (rawPath.isBlank() || '\u0000' in rawPath) return false
        val normalized = rawPath.replace('\\', '/')
        if (normalized.startsWith('/') || WINDOWS_DRIVE_PREFIX.containsMatchIn(normalized)) return false
        val trimmed = if (allowTrailingSlash) normalized.trimEnd('/') else normalized
        if (trimmed.isEmpty()) return false
        val segments = trimmed.split('/')
        return segments.none { it.isEmpty() || it == ".." || it == "." }
    }

    private fun normalizeRootFolder(files: Map<String, String>): Map<String, String> {
        if ("manifest.json" in files || files.isEmpty()) return files
        val topPrefixes = files.keys.mapNotNull { key ->
            val idx = key.indexOf('/')
            if (idx > 0) key.substring(0, idx) else null
        }.toSet()
        if (topPrefixes.size == 1 && files.keys.all { it.startsWith("${topPrefixes.first()}/") }) {
            val prefix = "${topPrefixes.first()}/"
            return files.mapKeys { (k, _) -> k.removePrefix(prefix) }
        }
        return files
    }

    private fun countPartialEntries(partial: PartialContentPack): Map<String, Int> = buildMap {
        if (partial.classes.isNotEmpty()) put("classes", partial.classes.size)
        if (partial.species.isNotEmpty()) put("species", partial.species.size)
        if (partial.backgrounds.isNotEmpty()) put("backgrounds", partial.backgrounds.size)
        if (partial.feats.isNotEmpty()) put("feats", partial.feats.size)
        val equipCount = partial.weapons.size + partial.armor.size + partial.consumables.size +
            partial.gear.size + partial.tools.size
        if (equipCount > 0) put("equipment", equipCount)
        if (partial.magicItems.isNotEmpty()) put("magicItems", partial.magicItems.size)
        if (partial.spells.isNotEmpty()) put("spells", partial.spells.size)
        if (partial.monsters.isNotEmpty()) put("monsters", partial.monsters.size)
        if (partial.glossary.isNotEmpty()) put("glossary", partial.glossary.size)
    }

    private fun countOverlayEntries(overlay: LocaleOverlayPack): Map<String, Int> = buildMap {
        if (overlay.classes.isNotEmpty()) put("classes", overlay.classes.size)
        if (overlay.species.isNotEmpty()) put("species", overlay.species.size)
        if (overlay.backgrounds.isNotEmpty()) put("backgrounds", overlay.backgrounds.size)
        if (overlay.feats.isNotEmpty()) put("feats", overlay.feats.size)
        val equipCount = overlay.equipment.weapons.size + overlay.equipment.armor.size +
            overlay.equipment.consumables.size + overlay.equipment.gear.size + overlay.equipment.tools.size
        if (equipCount > 0) put("equipment", equipCount)
        if (overlay.magicItems.isNotEmpty()) put("magicItems", overlay.magicItems.size)
        if (overlay.spells.isNotEmpty()) put("spells", overlay.spells.size)
        if (overlay.monsters.isNotEmpty()) put("monsters", overlay.monsters.size)
        if (overlay.glossary.isNotEmpty()) put("glossary", overlay.glossary.size)
    }
}
