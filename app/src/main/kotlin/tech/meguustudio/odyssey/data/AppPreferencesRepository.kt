package tech.meguustudio.odyssey.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import tech.meguustudio.odyssey.ui.theme.OdysseyThemePreference
import java.io.File

@Serializable
enum class ResumeKind {
    NONE,
    CHARACTER,
    ENCOUNTER,
    DELVE,
}

@Serializable
data class AppPreferences(
    val themePreference: OdysseyThemePreference = OdysseyThemePreference.SYSTEM,
    val lastResumeKind: ResumeKind = ResumeKind.NONE,
    val lastResumeId: String? = null,
    val bookmarkedEntryKeys: Set<String> = emptySet(),
)

class AppPreferencesRepository(private val storageDir: File) {

    constructor(context: Context) : this(context.filesDir)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val prefsFile: File get() = File(storageDir, "app_preferences.json")
    private val tmpFile: File get() = File(storageDir, "app_preferences.json.tmp")

    fun load(): AppPreferences = runCatching {
        if (!prefsFile.exists()) return AppPreferences()
        json.decodeFromString<AppPreferences>(prefsFile.readText(Charsets.UTF_8))
    }.getOrDefault(AppPreferences())

    fun save(preferences: AppPreferences) {
        runCatching {
            if (!storageDir.exists()) storageDir.mkdirs()
            val encoded = json.encodeToString(AppPreferences.serializer(), preferences)
            tmpFile.writeText(encoded, Charsets.UTF_8)
            if (!tmpFile.renameTo(prefsFile)) {
                prefsFile.writeText(encoded, Charsets.UTF_8)
                tmpFile.delete()
            }
        }
    }

    fun updateThemePreference(themePreference: OdysseyThemePreference): AppPreferences {
        val updated = load().copy(themePreference = themePreference)
        save(updated)
        return updated
    }

    fun updateResumeTarget(kind: ResumeKind, id: String?): AppPreferences {
        val updated = load().copy(lastResumeKind = kind, lastResumeId = id)
        save(updated)
        return updated
    }

    fun toggleBookmark(entryKey: String): AppPreferences {
        val current = load()
        val updatedKeys = if (entryKey in current.bookmarkedEntryKeys) {
            current.bookmarkedEntryKeys - entryKey
        } else {
            current.bookmarkedEntryKeys + entryKey
        }
        val updated = current.copy(bookmarkedEntryKeys = updatedKeys)
        save(updated)
        return updated
    }
}
