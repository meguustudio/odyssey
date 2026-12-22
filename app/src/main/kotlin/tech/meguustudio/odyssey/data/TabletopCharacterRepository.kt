package tech.meguustudio.odyssey.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import tech.meguustudio.odyssey.engine.character.TabletopCharacterRecord
import java.io.File

@Serializable
private data class CharacterStoreEnvelope(
    val schemaVersion: Int = 1,
    val characters: List<TabletopCharacterRecord> = emptyList(),
)

class TabletopCharacterRepository(private val storageDir: File) {

    constructor(context: Context) : this(context.filesDir)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val storeFile: File get() = File(storageDir, "tabletop_characters.json")
    private val tmpFile: File get() = File(storageDir, "tabletop_characters.json.tmp")

    fun loadAll(): List<TabletopCharacterRecord> = runCatching {
        if (!storeFile.exists()) return emptyList()
        val raw = storeFile.readText(Charsets.UTF_8)
        json.decodeFromString<CharacterStoreEnvelope>(raw)
            .characters
            .sortedByDescending { it.updatedAtEpochMs }
    }.getOrDefault(emptyList())

    fun loadById(id: String): TabletopCharacterRecord? =
        loadAll().firstOrNull { it.id == id }

    fun upsert(record: TabletopCharacterRecord): List<TabletopCharacterRecord> {
        val current = loadAll().filterNot { it.id == record.id }
        val updated = (listOf(record) + current).sortedByDescending { it.updatedAtEpochMs }
        saveAll(updated)
        return updated
    }

    fun delete(id: String): List<TabletopCharacterRecord> {
        val updated = loadAll().filterNot { it.id == id }
        saveAll(updated)
        return updated
    }

    private fun saveAll(characters: List<TabletopCharacterRecord>) {
        runCatching {
            if (!storageDir.exists()) storageDir.mkdirs()
            val encoded = json.encodeToString(CharacterStoreEnvelope(characters = characters))
            tmpFile.writeText(encoded, Charsets.UTF_8)
            if (!tmpFile.renameTo(storeFile)) {
                storeFile.writeText(encoded, Charsets.UTF_8)
                tmpFile.delete()
            }
        }
    }
}
