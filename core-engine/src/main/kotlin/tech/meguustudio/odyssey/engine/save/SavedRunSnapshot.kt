package tech.meguustudio.odyssey.engine.save

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import tech.meguustudio.odyssey.engine.character.CharacterSheet
import tech.meguustudio.odyssey.engine.combat.CombatEvent
import tech.meguustudio.odyssey.engine.combat.CombatState
import tech.meguustudio.odyssey.engine.rules.GameDifficulty

@Serializable
data class SavedRunSnapshot(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val slotId: Int = 1,
    val savedAtEpochMs: Long = 0L,
    val difficulty: GameDifficulty = GameDifficulty.EXPLORER,
    val turnCoachEnabled: Boolean = true,
    val party: List<CharacterSheet>,
    val floorNumber: Int = 1,
    val roomNumber: Int = 1,
    val shortRestsUsedThisFloor: Int = 0,
    val activeScreenName: String = "CAMP_HUB",
    val activeTerrainId: String? = null,
    val activeDungeonEventId: String? = null,
    val eventResolved: Boolean = false,
    val combatState: CombatState? = null,
    val journalTail: List<CombatEvent> = emptyList(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 2

        private val json = Json {
            ignoreUnknownKeys = true
            prettyPrint = false
            encodeDefaults = true
        }

        fun encode(snapshot: SavedRunSnapshot): String = json.encodeToString(snapshot)

        fun decodeOrNull(raw: String): SavedRunSnapshot? = runCatching {
            val decoded = json.decodeFromString<SavedRunSnapshot>(raw)
            if (decoded.schemaVersion !in 1..CURRENT_SCHEMA_VERSION || decoded.party.isEmpty()) {
                return@runCatching null
            }
            if (decoded.schemaVersion == 1) migrateFromV1(decoded) else decoded
        }.getOrNull()

        private fun migrateFromV1(v1: SavedRunSnapshot): SavedRunSnapshot {
            val migratedParty = v1.party.map(::backfillSheetOwnership)
            val migratedCombat = v1.combatState?.let { combat ->
                combat.copy(
                    combatants = combat.combatants.mapValues { (_, c) ->
                        c.copy(sheet = c.sheet?.let(::backfillSheetOwnership))
                    },
                )
            }
            return v1.copy(
                schemaVersion = CURRENT_SCHEMA_VERSION,
                slotId = v1.slotId.coerceIn(1, 3),
                party = migratedParty,
                combatState = migratedCombat,
            )
        }

        private fun backfillSheetOwnership(sheet: CharacterSheet): CharacterSheet = sheet.copy(
            ownedWeaponIds = sheet.effectiveOwnedWeaponIds(),
            ownedArmorIds = sheet.effectiveOwnedArmorIds(),
            ownsShield = sheet.effectiveOwnsShield(),
            knownSpellIds = sheet.knownSpellIds + sheet.preparedSpellIds,
        )
    }
}
