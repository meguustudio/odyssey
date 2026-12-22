package tech.meguustudio.odyssey.data

import android.content.Context
import tech.meguustudio.odyssey.engine.save.SavedRunSnapshot
import java.io.File

class LocalSaveRepository(private val savesDir: File) {

    constructor(context: Context) : this(context.filesDir)

    companion object {
        const val SLOT_COUNT = 3
        private val LEGACY_FILENAMES = listOf("odyssey_save_v1.json", "active_run.json")
    }

    init {
        migrateLegacyIfNeeded()
    }

    private fun slotFile(slotId: Int): File {
        require(slotId in 1..SLOT_COUNT) { "Save slot must be 1..$SLOT_COUNT, got $slotId" }
        return File(savesDir, "slot_$slotId.json")
    }

    private fun slotTmpFile(slotId: Int): File = File(savesDir, "slot_$slotId.json.tmp")

    fun migrateLegacyIfNeeded() {
        runCatching {
            val slot1 = slotFile(1)
            if (slot1.exists()) return
            for (legacyName in LEGACY_FILENAMES) {
                val legacyFile = File(savesDir, legacyName)
                if (!legacyFile.exists()) continue
                val decoded = SavedRunSnapshot.decodeOrNull(legacyFile.readText(Charsets.UTF_8))
                if (decoded != null) {
                    val normalized = decoded.copy(
                        schemaVersion = SavedRunSnapshot.CURRENT_SCHEMA_VERSION,
                        slotId = 1,
                    )
                    writeAtomic(1, normalized)
                    legacyFile.delete()
                    File(savesDir, "$legacyName.tmp").delete()
                    return
                }
            }
        }
    }

    fun loadSlot(slotId: Int): SavedRunSnapshot? = runCatching {
        if (slotId == 1) migrateLegacyIfNeeded()
        val file = slotFile(slotId)
        if (!file.exists()) return null
        val decoded = SavedRunSnapshot.decodeOrNull(file.readText(Charsets.UTF_8))
        decoded?.copy(slotId = slotId)
    }.getOrNull()

    fun loadAllSlots(): Map<Int, SavedRunSnapshot?> {
        migrateLegacyIfNeeded()
        return (1..SLOT_COUNT).associateWith { loadSlot(it) }
    }

    fun saveSlot(slotId: Int, snapshot: SavedRunSnapshot) {
        val normalized = snapshot.copy(
            schemaVersion = SavedRunSnapshot.CURRENT_SCHEMA_VERSION,
            slotId = slotId,
        )
        runCatching {
            if (!savesDir.exists()) savesDir.mkdirs()
            writeAtomic(slotId, normalized)
        }
    }

    fun deleteSlot(slotId: Int) {
        runCatching {
            slotFile(slotId).delete()
            slotTmpFile(slotId).delete()
        }
    }

    private fun writeAtomic(slotId: Int, snapshot: SavedRunSnapshot) {
        val target = slotFile(slotId)
        val tmp = slotTmpFile(slotId)
        val encoded = SavedRunSnapshot.encode(snapshot)
        tmp.writeText(encoded, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(encoded, Charsets.UTF_8)
            tmp.delete()
        }
    }
}
