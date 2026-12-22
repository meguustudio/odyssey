package tech.meguustudio.odyssey.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import tech.meguustudio.odyssey.engine.dm.DmEncounter
import java.io.File

@Serializable
private data class EncounterStoreEnvelope(
    val schemaVersion: Int = 1,
    val encounters: List<DmEncounter> = emptyList(),
)

class PocketDmRepository(private val storageDir: File) {

    constructor(context: Context) : this(context.filesDir)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val storeFile: File get() = File(storageDir, "dm_encounters.json")
    private val tmpFile: File get() = File(storageDir, "dm_encounters.json.tmp")

    fun loadAll(): List<DmEncounter> = runCatching {
        if (!storeFile.exists()) return emptyList()
        val raw = storeFile.readText(Charsets.UTF_8)
        json.decodeFromString<EncounterStoreEnvelope>(raw)
            .encounters
            .sortedByDescending { it.updatedAtEpochMs }
    }.getOrDefault(emptyList())

    fun loadById(id: String): DmEncounter? =
        loadAll().firstOrNull { it.id == id }

    fun upsert(encounter: DmEncounter): List<DmEncounter> {
        val current = loadAll().filterNot { it.id == encounter.id }
        val updated = (listOf(encounter) + current).sortedByDescending { it.updatedAtEpochMs }
        saveAll(updated)
        return updated
    }

    fun delete(id: String): List<DmEncounter> {
        val updated = loadAll().filterNot { it.id == id }
        saveAll(updated)
        return updated
    }

    private fun saveAll(encounters: List<DmEncounter>) {
        runCatching {
            if (!storageDir.exists()) storageDir.mkdirs()
            val encoded = json.encodeToString(EncounterStoreEnvelope(encounters = encounters))
            tmpFile.writeText(encoded, Charsets.UTF_8)
            if (!tmpFile.renameTo(storeFile)) {
                storeFile.writeText(encoded, Charsets.UTF_8)
                tmpFile.delete()
            }
        }
    }
}
