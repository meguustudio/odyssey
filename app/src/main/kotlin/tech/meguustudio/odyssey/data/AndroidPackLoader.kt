package tech.meguustudio.odyssey.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.pack.ContentPackValidator
import tech.meguustudio.odyssey.engine.pack.PackManifest

object AndroidPackLoader {
    fun loadCorePack(context: Context, packId: String = "pack_srd_5_2_1_core"): ContentPack {
        val assets = context.assets
        fun readAsset(fileName: String): String =
            assets.open("$packId/$fileName").bufferedReader(Charsets.UTF_8).use { it.readText() }

        val manifestRaw = readAsset("manifest.json")
        val manifest = ContentPackLoader.json.decodeFromString<PackManifest>(manifestRaw)
        val fileMap = buildMap {
            put("manifest.json", manifestRaw)
            manifest.files.values.forEach { fileName ->
                put(fileName, readAsset(fileName))
            }
        }
        val pack = ContentPackLoader.loadFromJsonMap(fileMap)
        val errors = ContentPackValidator.validate(pack)
        require(errors.isEmpty()) { "Invalid content pack '$packId': $errors" }
        return pack
    }

    suspend fun loadCorePackAsync(context: Context, packId: String = "pack_srd_5_2_1_core"): ContentPack =
        withContext(Dispatchers.IO) {
            loadCorePack(context, packId)
        }
}
