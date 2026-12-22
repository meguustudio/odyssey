package tech.meguustudio.odyssey.data

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class InstalledPackRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val corePack: ContentPack by lazy {
        val dir = listOf(
            File("content-packs/pack_srd_5_2_1_core"),
            File("../content-packs/pack_srd_5_2_1_core"),
        ).first { it.isDirectory }
        val files = dir.listFiles { f -> f.isFile && f.extension == "json" }
            ?.associate { it.name to it.readText(Charsets.UTF_8) }
            .orEmpty()
        ContentPackLoader.loadFromJsonMap(files)
    }

    private fun buildZip(entries: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            entries.forEach { (name, bytes) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun validHomebrewEntries(
        packId: String = "pack_homebrew_ember",
        rulesetVersion: String = "srd-5.2.1",
        wrappedFolder: String = "",
    ): Map<String, ByteArray> {
        val manifest = """
            {
              "schemaVersion": "2.0",
              "packId": "$packId",
              "packType": "HOMEBREW_EXPANSION",
              "rulesetVersion": "$rulesetVersion",
              "locale": "en",
              "name": "Ember Grimoire",
              "version": "1.0.0",
              "author": "Test Author",
              "license": "CC-BY-4.0",
              "attribution": "Custom homebrew pack",
              "files": {
                "spells": "spells.json"
              }
            }
        """.trimIndent()

        val spells = """
            [
              {
                "id": "ember:spell.ash_veil",
                "name": "Ash Veil",
                "level": 2,
                "school": "ILLUSION",
                "classes": ["srd:class.wizard"],
                "castingTimeText": "1 Action",
                "rangeText": "30 feet",
                "componentsText": "V, S",
                "durationText": "Concentration, up to 1 minute",
                "concentration": true,
                "ritual": false,
                "description": "A shroud of drifting embers obscures you.",
                "summary": "Obscure yourself with drifting ash."
              }
            ]
        """.trimIndent()

        return linkedMapOf(
            "${wrappedFolder}manifest.json" to manifest.toByteArray(Charsets.UTF_8),
            "${wrappedFolder}spells.json" to spells.toByteArray(Charsets.UTF_8),
        )
    }

    @Test
    fun `imports valid homebrew zip, merges deterministically, toggles and removes cleanly`() {
        val repo = InstalledPackRepository(tempFolder.newFolder("packs"), clockMs = { 1000L })
        val zipBytes = buildZip(validHomebrewEntries(wrappedFolder = "ember_pack/"))

        val result = repo.importFromStream(ByteArrayInputStream(zipBytes), corePack)
        assertTrue(result is PackImportResult.Success)
        val record = (result as PackImportResult.Success).record
        assertEquals("pack_homebrew_ember", record.packId)
        assertEquals(1, record.entryCount)
        assertEquals(1, record.countsByCategory["spells"])

        val merged = repo.buildMergedPack(corePack)
        assertTrue("ember:spell.ash_veil" in merged.mergedPack.content.spells)
        assertEquals("pack_homebrew_ember", merged.mergedPack.sourcePackFor("spell", "ember:spell.ash_veil"))
        assertEquals(2, merged.mergedPack.appliedPacks.size)

        repo.setPackEnabled("pack_homebrew_ember", false)
        val disabledMerged = repo.buildMergedPack(corePack)
        assertFalse("ember:spell.ash_veil" in disabledMerged.mergedPack.content.spells)
        assertEquals(1, disabledMerged.mergedPack.appliedPacks.size)

        repo.removePack("pack_homebrew_ember")
        assertTrue(repo.listInstalledPacks().isEmpty())
    }

    @Test
    fun `imports valid locale overlay zip and applies text override`() {
        val repo = InstalledPackRepository(tempFolder.newFolder("packs"), clockMs = { 2000L })
        val manifest = """
            {
              "schemaVersion": "2.0",
              "packId": "pack_locale_test",
              "packType": "LOCALE_OVERLAY",
              "rulesetVersion": "srd-5.2.1",
              "locale": "id",
              "name": "Indonesian Sample",
              "version": "1.0.0",
              "author": "Test",
              "license": "CC-BY-4.0",
              "attribution": "Overlay sample",
              "files": {
                "spells": "spells.json"
              }
            }
        """.trimIndent()
        val spellsOverlay = """
            {
              "srd:spell.fireball": {
                "name": "Bola Api"
              }
            }
        """.trimIndent()
        val zipBytes = buildZip(
            mapOf(
                "manifest.json" to manifest.toByteArray(Charsets.UTF_8),
                "spells.json" to spellsOverlay.toByteArray(Charsets.UTF_8),
            ),
        )

        val result = repo.importFromStream(ByteArrayInputStream(zipBytes), corePack)
        assertTrue(result is PackImportResult.Success)
        val merged = repo.buildMergedPack(corePack)
        assertEquals("Bola Api", merged.mergedPack.content.spells["srd:spell.fireball"]?.name)
        assertEquals("id", merged.mergedPack.content.manifest.locale)
    }

    @Test
    fun `rejects zip-slip traversal path`() {
        val repo = InstalledPackRepository(tempFolder.newFolder("packs"))
        val zipBytes = buildZip(
            mapOf(
                "../escape.json" to "{}".toByteArray(Charsets.UTF_8),
                "manifest.json" to "{}".toByteArray(Charsets.UTF_8),
            ),
        )

        val result = repo.importFromStream(ByteArrayInputStream(zipBytes), corePack)
        assertEquals(PackImportResult.Failure(PackImportError.UnsafePath), result)
        assertTrue(repo.listInstalledPacks().isEmpty())
    }

    @Test
    fun `rejects absolute path entry inside zip`() {
        val repo = InstalledPackRepository(tempFolder.newFolder("packs"))
        val zipBytes = buildZip(
            mapOf(
                "/etc/evil.json" to "{}".toByteArray(Charsets.UTF_8),
            ),
        )

        val result = repo.importFromStream(ByteArrayInputStream(zipBytes), corePack)
        assertEquals(PackImportResult.Failure(PackImportError.UnsafePath), result)
    }

    @Test
    fun `rejects zip exceeding uncompressed 10 MB safety limit`() {
        val repo = InstalledPackRepository(tempFolder.newFolder("packs"))
        val bigPayload = ByteArray(4 * 1024 * 1024) { 'a'.code.toByte() }
        val entries = validHomebrewEntries().toMutableMap()
        entries["pad1.json"] = bigPayload
        entries["pad2.json"] = bigPayload
        entries["pad3.json"] = bigPayload
        val zipBytes = buildZip(entries)

        val result = repo.importFromStream(ByteArrayInputStream(zipBytes), corePack)
        assertEquals(PackImportResult.Failure(PackImportError.SizeLimitExceeded), result)
    }

    @Test
    fun `rejects missing manifest invalid json and ruleset mismatch`() {
        val repo = InstalledPackRepository(tempFolder.newFolder("packs"))

        val noManifest = buildZip(mapOf("spells.json" to "[]".toByteArray(Charsets.UTF_8)))
        assertEquals(
            PackImportResult.Failure(PackImportError.MissingManifest),
            repo.importFromStream(ByteArrayInputStream(noManifest), corePack),
        )

        val badJson = buildZip(mapOf("manifest.json" to "{not-json".toByteArray(Charsets.UTF_8)))
        assertEquals(
            PackImportResult.Failure(PackImportError.InvalidJson),
            repo.importFromStream(ByteArrayInputStream(badJson), corePack),
        )

        val wrongRuleset = buildZip(validHomebrewEntries(rulesetVersion = "srd-5.1"))
        assertEquals(
            PackImportResult.Failure(PackImportError.RulesetMismatch("srd-5.1", "srd-5.2.1")),
            repo.importFromStream(ByteArrayInputStream(wrongRuleset), corePack),
        )
    }
}
