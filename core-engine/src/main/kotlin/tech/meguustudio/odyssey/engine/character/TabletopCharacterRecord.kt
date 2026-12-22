package tech.meguustudio.odyssey.engine.character

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import tech.meguustudio.odyssey.engine.pack.ContentPack

@Serializable
data class TabletopCharacterRecord(
    val id: String,
    val rulesetVersion: String = "srd-5.2.1",
    val updatedAtEpochMs: Long = 0L,
    val notes: String = "",
    val sheet: CharacterSheet,
) {
    val canTestDriveInArena: Boolean
        get() = sheet.level in 1..CharacterSheet.ARENA_MAX_LEVEL

    fun toArenaTestDriveClone(
        cloneId: String = "${id}_testdrive",
        resetResources: Boolean = false,
        pack: ContentPack? = null,
    ): CharacterSheet {
        require(canTestDriveInArena) {
            "Arena Test-Drive supports levels 1–${CharacterSheet.ARENA_MAX_LEVEL} (character is level ${sheet.level})"
        }
        val isolated = sheet.copy(
            id = cloneId,
            autoAlly = false,
            abilityScores = sheet.abilityScores.toMap(),
            skillProficiencies = sheet.skillProficiencies.toSet(),
            skillExpertise = sheet.skillExpertise.toSet(),
            featIds = sheet.featIds.toSet(),
            ownedWeaponIds = sheet.ownedWeaponIds.toSet(),
            ownedArmorIds = sheet.ownedArmorIds.toSet(),
            activeMasteryWeaponIds = sheet.activeMasteryWeaponIds.toSet(),
            knownSpellIds = sheet.knownSpellIds.toSet(),
            preparedSpellIds = sheet.preparedSpellIds.toSet(),
            spellSlotsRemaining = sheet.spellSlotsRemaining.toMap(),
            featureUsesRemaining = sheet.featureUsesRemaining.toMap(),
            inventory = sheet.inventory.toMap(),
            metamagicChoices = sheet.metamagicChoices.toSet(),
            invocationChoices = sheet.invocationChoices.toSet(),
            classLevels = sheet.classLevels.toMap(),
            attunedItemIds = sheet.attunedItemIds.toSet(),
            activeConditions = sheet.activeConditions.toSet(),
            customWeapons = sheet.customWeapons.toList(),
            customFeatures = sheet.customFeatures.toList(),
            customSpells = sheet.customSpells.toList(),
        )
        return if (resetResources && pack != null) isolated.longRest(pack) else isolated
    }

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            prettyPrint = false
            encodeDefaults = true
        }

        fun encode(record: TabletopCharacterRecord): String = json.encodeToString(record)

        fun decodeOrNull(raw: String): TabletopCharacterRecord? = runCatching {
            json.decodeFromString<TabletopCharacterRecord>(raw)
        }.getOrNull()
    }
}
