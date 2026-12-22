package tech.meguustudio.odyssey.engine.dm

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import tech.meguustudio.odyssey.engine.rules.Condition
import tech.meguustudio.odyssey.engine.rules.EncounterDifficulty

@Serializable
enum class DmCombatantSide {
    PARTY,
    MONSTER,
    NPC,
}

@Serializable
data class DmCombatant(
    val id: String,
    val name: String,
    val side: DmCombatantSide,
    val sourceCharacterId: String? = null,
    val sourceMonsterId: String? = null,
    val initiative: Int = 0,
    val initiativeBonus: Int = 0,
    val currentHp: Int,
    val maxHp: Int,
    val tempHp: Int = 0,
    val ac: Int = 10,
    val cr: String? = null,
    val xp: Int = 0,
    val conditions: Set<Condition> = emptySet(),
    val concentratingOn: String? = null,
    val notes: String = "",
) {
    val isBloodied: Boolean get() = currentHp in 1..(maxHp / 2)
    val isDefeated: Boolean get() = currentHp <= 0
}

@Serializable
data class DmEncounterBudget(
    val partyLevels: List<Int>,
    val totalMonsterXp: Int,
    val lowThreshold: Int,
    val moderateThreshold: Int,
    val highThreshold: Int,
    val difficulty: EncounterDifficulty?,
    val ratingLabel: String,
) {
    val partySize: Int get() = partyLevels.size
}

@Serializable
data class DmDamageResult(
    val encounter: DmEncounter,
    val damageAppliedToHp: Int,
    val absorbedByTempHp: Int,
    val concentrationCheckDc: Int? = null,
)

@Serializable
data class DmEncounter(
    val id: String,
    val name: String,
    val rulesetVersion: String = "srd-5.2.1",
    val round: Int = 1,
    val activeIndex: Int = 0,
    val started: Boolean = false,
    val updatedAtEpochMs: Long = 0L,
    val combatants: List<DmCombatant> = emptyList(),
    val notes: String = "",
) {
    val activeCombatant: DmCombatant?
        get() = combatants.getOrNull(activeIndex)

    val totalMonsterXp: Int
        get() = combatants.filter { it.side == DmCombatantSide.MONSTER }.sumOf { it.xp }

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            prettyPrint = false
            encodeDefaults = true
        }

        fun encode(encounter: DmEncounter): String = json.encodeToString(encounter)

        fun decodeOrNull(raw: String): DmEncounter? = runCatching {
            json.decodeFromString<DmEncounter>(raw)
        }.getOrNull()
    }
}
