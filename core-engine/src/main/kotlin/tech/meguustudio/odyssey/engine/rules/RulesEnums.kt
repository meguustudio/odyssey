package tech.meguustudio.odyssey.engine.rules

import kotlinx.serialization.Serializable
import kotlin.math.floor

@Serializable
enum class Ability {
    STR, DEX, CON, INT, WIS, CHA;

    companion object {
        fun modifier(score: Int): Int = floor((score - 10) / 2.0).toInt()
    }
}

@Serializable
enum class Skill(val ability: Ability) {
    ACROBATICS(Ability.DEX),
    ANIMAL_HANDLING(Ability.WIS),
    ARCANA(Ability.INT),
    ATHLETICS(Ability.STR),
    DECEPTION(Ability.CHA),
    HISTORY(Ability.INT),
    INSIGHT(Ability.WIS),
    INTIMIDATION(Ability.CHA),
    INVESTIGATION(Ability.INT),
    MEDICINE(Ability.WIS),
    NATURE(Ability.INT),
    PERCEPTION(Ability.WIS),
    PERFORMANCE(Ability.CHA),
    PERSUASION(Ability.CHA),
    RELIGION(Ability.INT),
    SLEIGHT_OF_HAND(Ability.DEX),
    STEALTH(Ability.DEX),
    SURVIVAL(Ability.WIS),
}

@Serializable
enum class Condition {
    PRONE,
    GRAPPLED,
    POISONED,
    CHARMED,
    FRIGHTENED,
    BLINDED,
    RESTRAINED,
    STUNNED,
    PARALYZED,
    INCAPACITATED,
    UNCONSCIOUS,
}

@Serializable
enum class UnarmedStrikeMode {
    DAMAGE,
    GRAPPLE,
    SHOVE_PRONE,
    SHOVE_PUSH,
}

@Serializable
enum class GiantAncestryBoon {
    CLOUDS_JAUNT,
    FIRES_BURN,
    FROSTS_CHILL,
    HILLS_TUMBLE,
    STONES_ENDURANCE,
    STORMS_THUNDER,
}

@Serializable
enum class DamageType {
    ACID,
    BLUDGEONING,
    COLD,
    FIRE,
    FORCE,
    LIGHTNING,
    NECROTIC,
    PIERCING,
    POISON,
    PSYCHIC,
    RADIANT,
    SLASHING,
    THUNDER,
}

@Serializable
enum class Zone(val step: Int) {
    ENGAGED(0),
    NEAR(1),
    FAR(2);

    fun moveCloser(): Zone = when (this) {
        ENGAGED -> ENGAGED
        NEAR -> ENGAGED
        FAR -> NEAR
    }

    fun moveFarther(): Zone = when (this) {
        ENGAGED -> NEAR
        NEAR -> FAR
        FAR -> FAR
    }

    fun withinRange(maxZone: Zone): Boolean = this.step <= maxZone.step
}

@Serializable
enum class TerrainTag {
    HALF_COVER,
    DIFFICULT_TERRAIN,
    DIM_LIGHT_OR_DARKNESS,
}

@Serializable
enum class WeaponMastery {
    CLEAVE,
    GRAZE,
    NICK,
    PUSH,
    SAP,
    SLOW,
    TOPPLE,
    VEX,
}

@Serializable
enum class WeaponProperty {
    AMMUNITION,
    FINESSE,
    HEAVY,
    LIGHT,
    LOADING,
    REACH,
    THROWN,
    TWO_HANDED,
    VERSATILE,
}

@Serializable
enum class WeaponCategory { SIMPLE, MARTIAL }

@Serializable
enum class AttackRange { MELEE, RANGED }

@Serializable
enum class ArmorCategory { LIGHT, MEDIUM, HEAVY, SHIELD }

@Serializable
enum class ActionType { ACTION, BONUS_ACTION, REACTION, UTILIZE }

@Serializable
enum class SpellSchool {
    ABJURATION,
    CONJURATION,
    DIVINATION,
    ENCHANTMENT,
    EVOCATION,
    ILLUSION,
    NECROMANCY,
    TRANSMUTATION,
}

@Serializable
enum class CreatureSize { TINY, SMALL, MEDIUM, LARGE, HUGE, GARGANTUAN }

@Serializable
enum class CreatureType {
    ABERRATION,
    BEAST,
    CELESTIAL,
    CONSTRUCT,
    DRAGON,
    ELEMENTAL,
    FEY,
    FIEND,
    GIANT,
    HUMANOID,
    MONSTROSITY,
    OOZE,
    PLANT,
    UNDEAD,
}

@Serializable
enum class AiArchetype { SKIRMISHER, BRUTE, PACK_HUNTER, AMBUSHER }

@Serializable
enum class EncounterDifficulty { LOW, MODERATE, HIGH }

@Serializable
enum class CunningStrikeOption { NONE, TRIP, WITHDRAW }

@Serializable
enum class ChannelDivinityMode {
    DIVINE_SPARK_HEAL,
    DIVINE_SPARK_RADIANT,
    DIVINE_SPARK_NECROTIC,
    TURN_UNDEAD,
    PRESERVE_LIFE,
    SACRED_WEAPON,
}

@Serializable
enum class HunterPreyChoice {
    COLOSSUS_SLAYER,
    HORDE_BREAKER,
}

@Serializable
enum class OpenHandTechnique {
    NONE,
    ADDLE,
    PUSH,
    TOPPLE,
}

@Serializable
enum class MonkFocusActionMode {
    FLURRY_OF_BLOWS,
    PATIENT_DEFENSE_FREE,
    PATIENT_DEFENSE_FOCUS,
    STEP_OF_THE_WIND_FREE,
    STEP_OF_THE_WIND_FOCUS,
}

@Serializable
enum class LayOnHandsMode {
    HEAL,
    CLEANSE_POISONED,
}

@Serializable
enum class MetamagicOption(val displayName: String, val sorceryPointCost: Int) {
    CAREFUL("Careful Spell", 1),
    EMPOWERED("Empowered Spell", 1),
    QUICKENED("Quickened Spell", 2),
    TWINNED("Twinned Spell", 1),
}

@Serializable
enum class EldritchInvocation(val displayName: String) {
    AGONIZING_BLAST("Agonizing Blast"),
    REPELLING_BLAST("Repelling Blast"),
    ARMOR_OF_SHADOWS("Armor of Shadows"),
    PACT_OF_THE_BLADE("Pact of the Blade"),
}

@Serializable
enum class PrimalOrderChoice(val displayName: String) {
    MAGICIAN("Magician"),
    WARDEN("Warden"),
}

@Serializable
enum class LandTerrainType(val displayName: String) {
    ARID("Arid"),
    POLAR("Polar"),
    TEMPERATE("Temperate"),
    TROPICAL("Tropical");

    fun spellsByLevel(druidLevel: Int): Set<String> = buildSet {
        if (druidLevel >= 3) {
            when (this@LandTerrainType) {
                ARID -> addAll(listOf("srd:spell.blur", "srd:spell.burning_hands", "srd:spell.fire_bolt"))
                POLAR -> addAll(listOf("srd:spell.fog_cloud", "srd:spell.hold_person", "srd:spell.ray_of_frost"))
                TEMPERATE -> addAll(listOf("srd:spell.misty_step", "srd:spell.shocking_grasp", "srd:spell.sleep"))
                TROPICAL -> addAll(listOf("srd:spell.acid_splash", "srd:spell.ray_of_sickness", "srd:spell.web"))
            }
        }
        if (druidLevel >= 5) {
            when (this@LandTerrainType) {
                ARID -> add("srd:spell.fireball")
                POLAR -> add("srd:spell.sleet_storm")
                TEMPERATE -> add("srd:spell.lightning_bolt")
                TROPICAL -> add("srd:spell.stinking_cloud")
            }
        }
        if (druidLevel >= 7) {
            when (this@LandTerrainType) {
                ARID -> add("srd:spell.blight")
                POLAR -> add("srd:spell.ice_storm")
                TEMPERATE -> add("srd:spell.freedom_of_movement")
                TROPICAL -> add("srd:spell.polymorph")
            }
        }
        if (druidLevel >= 9) {
            when (this@LandTerrainType) {
                ARID -> add("srd:spell.wall_of_stone")
                POLAR -> add("srd:spell.cone_of_cold")
                TEMPERATE -> add("srd:spell.tree_stride")
                TROPICAL -> add("srd:spell.insect_plague")
            }
        }
    }
}

@Serializable
enum class DeathSaveOutcome {
    NATURAL_20_REVIVE,
    SUCCESS,
    STABILIZED,
    FAILURE,
    NATURAL_1_TWO_FAILURES,
    DEAD,
}

@Serializable
data class TimedCondition(
    val condition: Condition,
    val remainingTurns: Int,
    val repeatSaveAbility: Ability? = null,
    val saveDc: Int? = null,
    val sourceSpellId: String? = null,
    val sourceActorId: String? = null,
    val sleepStage: Int = 0,
)

@Serializable
enum class SoloDeathRule { STANDARD_DELVE, IRONMAN_RAW }

@Serializable
enum class GameDifficulty(
    val displayName: String,
    val subtitle: String,
    val heroHpMultiplier: Double,
    val encounterBudgetMultiplier: Double,
    val soloDeathRule: SoloDeathRule,
    val defaultTurnCoachEnabled: Boolean,
) {
    EXPLORER(
        displayName = "Explorer",
        subtitle = "+50% hero HP, lighter fights, Turn Coach on, and safe retreat to camp.",
        heroHpMultiplier = 1.5,
        encounterBudgetMultiplier = 0.8,
        soloDeathRule = SoloDeathRule.STANDARD_DELVE,
        defaultTurnCoachEnabled = true,
    ),
    BALANCED(
        displayName = "Balanced",
        subtitle = "Standard enemy HP and fight difficulty, with safe retreat to camp.",
        heroHpMultiplier = 1.0,
        encounterBudgetMultiplier = 1.0,
        soloDeathRule = SoloDeathRule.STANDARD_DELVE,
        defaultTurnCoachEnabled = true,
    ),
    TACTICIAN(
        displayName = "Tactician",
        subtitle = "Tougher fights and permanent death if a hero falls at 0 HP.",
        heroHpMultiplier = 1.0,
        encounterBudgetMultiplier = 1.25,
        soloDeathRule = SoloDeathRule.IRONMAN_RAW,
        defaultTurnCoachEnabled = false,
    ),
}

private fun String.toTitleCaseWords(): String =
    lowercase().split('_').joinToString(" ") { part ->
        part.replaceFirstChar { it.uppercase() }
    }

fun DamageType.displayName(): String = name.toTitleCaseWords()
fun Condition.displayName(): String = name.toTitleCaseWords()
fun Zone.displayName(): String = name.toTitleCaseWords()
fun Skill.displayName(): String = name.toTitleCaseWords().replace(" Of ", " of ")
fun WeaponMastery.displayName(): String = name.toTitleCaseWords()
fun ArmorCategory.displayName(): String = name.toTitleCaseWords()
fun ActionType.displayName(): String = name.toTitleCaseWords()
fun WeaponProperty.displayName(): String = name.toTitleCaseWords()

object SrdMath {
    fun proficiencyBonus(level: Int): Int = when {
        level <= 4 -> 2
        level <= 8 -> 3
        level <= 12 -> 4
        level <= 16 -> 5
        else -> 6
    }

    fun xpThresholdForLevel(level: Int): Int = when (level) {
        1 -> 0
        2 -> 300
        3 -> 900
        4 -> 2_700
        5 -> 6_500
        6 -> 14_000
        7 -> 23_000
        8 -> 34_000
        9 -> 48_000
        10 -> 64_000
        11 -> 85_000
        12 -> 100_000
        13 -> 120_000
        14 -> 140_000
        15 -> 165_000
        16 -> 195_000
        17 -> 225_000
        18 -> 265_000
        19 -> 305_000
        20 -> 355_000
        else -> if (level < 1) 0 else 355_000
    }

    fun sneakAttackDiceCount(rogueLevel: Int): Int = (rogueLevel + 1) / 2

    fun encounterXpBudgetPerCharacter(level: Int, difficulty: EncounterDifficulty): Int = when (level.coerceIn(1, 20)) {
        1 -> when (difficulty) { EncounterDifficulty.LOW -> 50; EncounterDifficulty.MODERATE -> 75; EncounterDifficulty.HIGH -> 100 }
        2 -> when (difficulty) { EncounterDifficulty.LOW -> 100; EncounterDifficulty.MODERATE -> 150; EncounterDifficulty.HIGH -> 200 }
        3 -> when (difficulty) { EncounterDifficulty.LOW -> 150; EncounterDifficulty.MODERATE -> 225; EncounterDifficulty.HIGH -> 400 }
        4 -> when (difficulty) { EncounterDifficulty.LOW -> 250; EncounterDifficulty.MODERATE -> 375; EncounterDifficulty.HIGH -> 500 }
        5 -> when (difficulty) { EncounterDifficulty.LOW -> 500; EncounterDifficulty.MODERATE -> 750; EncounterDifficulty.HIGH -> 1_100 }
        6 -> when (difficulty) { EncounterDifficulty.LOW -> 600; EncounterDifficulty.MODERATE -> 1_000; EncounterDifficulty.HIGH -> 1_400 }
        7 -> when (difficulty) { EncounterDifficulty.LOW -> 750; EncounterDifficulty.MODERATE -> 1_300; EncounterDifficulty.HIGH -> 1_700 }
        8 -> when (difficulty) { EncounterDifficulty.LOW -> 1_000; EncounterDifficulty.MODERATE -> 1_700; EncounterDifficulty.HIGH -> 2_100 }
        9 -> when (difficulty) { EncounterDifficulty.LOW -> 1_300; EncounterDifficulty.MODERATE -> 2_000; EncounterDifficulty.HIGH -> 2_600 }
        10 -> when (difficulty) { EncounterDifficulty.LOW -> 1_600; EncounterDifficulty.MODERATE -> 2_300; EncounterDifficulty.HIGH -> 3_100 }
        11 -> when (difficulty) { EncounterDifficulty.LOW -> 1_900; EncounterDifficulty.MODERATE -> 2_900; EncounterDifficulty.HIGH -> 4_100 }
        12 -> when (difficulty) { EncounterDifficulty.LOW -> 2_200; EncounterDifficulty.MODERATE -> 3_700; EncounterDifficulty.HIGH -> 4_700 }
        13 -> when (difficulty) { EncounterDifficulty.LOW -> 2_600; EncounterDifficulty.MODERATE -> 4_200; EncounterDifficulty.HIGH -> 5_400 }
        14 -> when (difficulty) { EncounterDifficulty.LOW -> 2_900; EncounterDifficulty.MODERATE -> 4_900; EncounterDifficulty.HIGH -> 6_200 }
        15 -> when (difficulty) { EncounterDifficulty.LOW -> 3_300; EncounterDifficulty.MODERATE -> 5_400; EncounterDifficulty.HIGH -> 7_800 }
        16 -> when (difficulty) { EncounterDifficulty.LOW -> 3_800; EncounterDifficulty.MODERATE -> 6_100; EncounterDifficulty.HIGH -> 9_800 }
        17 -> when (difficulty) { EncounterDifficulty.LOW -> 4_500; EncounterDifficulty.MODERATE -> 7_200; EncounterDifficulty.HIGH -> 11_700 }
        18 -> when (difficulty) { EncounterDifficulty.LOW -> 5_000; EncounterDifficulty.MODERATE -> 8_700; EncounterDifficulty.HIGH -> 14_200 }
        19 -> when (difficulty) { EncounterDifficulty.LOW -> 5_500; EncounterDifficulty.MODERATE -> 10_700; EncounterDifficulty.HIGH -> 17_200 }
        else -> when (difficulty) { EncounterDifficulty.LOW -> 6_400; EncounterDifficulty.MODERATE -> 13_200; EncounterDifficulty.HIGH -> 22_000 }
    }

    fun encounterXpBudget(level: Int, difficulty: EncounterDifficulty, partySize: Int): Int =
        encounterXpBudgetPerCharacter(level, difficulty) * partySize.coerceAtLeast(1)

    fun concentrationSaveDc(damageTaken: Int): Int = maxOf(10, damageTaken / 2)

    fun preparedSpellLimit(classId: String, level: Int): Int {
        val lv = level.coerceIn(1, 20)
        return when (classId) {
            "srd:class.bard", "srd:class.cleric", "srd:class.druid" -> when (lv) {
                1 -> 4; 2 -> 5; 3 -> 6; 4 -> 7; 5 -> 9; 6 -> 10; 7 -> 11; 8 -> 12; 9 -> 14; 10 -> 15
                11, 12 -> 16; 13, 14 -> 17; 15, 16 -> 18; 17 -> 19; 18 -> 20; 19 -> 21; else -> 22
            }
            "srd:class.sorcerer" -> when (lv) {
                1 -> 2; 2 -> 4; 3 -> 6; 4 -> 7; 5 -> 9; 6 -> 10; 7 -> 11; 8 -> 12; 9 -> 14; 10 -> 15
                11, 12 -> 16; 13, 14 -> 17; 15, 16 -> 18; 17 -> 19; 18 -> 20; 19 -> 21; else -> 22
            }
            "srd:class.wizard" -> when (lv) {
                1 -> 4; 2 -> 5; 3 -> 6; 4 -> 7; 5 -> 9; 6 -> 10; 7 -> 11; 8 -> 12; 9 -> 14; 10 -> 15
                11, 12 -> 16; 13 -> 17; 14 -> 18; 15 -> 19; 16 -> 21; 17 -> 22; 18 -> 23; 19 -> 24; else -> 25
            }
            "srd:class.paladin", "srd:class.ranger" -> when (lv) {
                1 -> 2; 2 -> 3; 3 -> 4; 4 -> 5; 5, 6 -> 6; 7, 8 -> 7; 9, 10 -> 9; 11, 12 -> 10
                13, 14 -> 11; 15, 16 -> 12; 17, 18 -> 14; else -> 15
            }
            "srd:class.warlock" -> when (lv) {
                1 -> 2; 2 -> 3; 3 -> 4; 4 -> 5; 5 -> 6; 6 -> 7; 7 -> 8; 8 -> 9; 9, 10 -> 10
                11, 12 -> 11; 13, 14 -> 12; 15, 16 -> 13; 17, 18 -> 14; else -> 15
            }
            else -> 0
        }
    }

    fun bardicInspirationDie(level: Int): String = when {
        level <= 4 -> "1d6"
        level <= 9 -> "1d8"
        level <= 14 -> "1d10"
        else -> "1d12"
    }

    fun bardicInspirationMax(chaMod: Int): Int = chaMod.coerceAtLeast(1)

    fun sorceryPointsMax(level: Int): Int = if (level >= 2) level else 0

    fun sorceryPointSlotCost(slotLevel: Int): Int = when (slotLevel) {
        1 -> 2
        2 -> 3
        3 -> 5
        4 -> 6
        5 -> 7
        else -> throw IllegalArgumentException("Cannot create spell slot of level $slotLevel")
    }

    fun innateSorceryMaxUses(): Int = 2

    fun pactMagicSlots(level: Int): Map<Int, Int> = when {
        level <= 1 -> mapOf(1 to 1)
        level == 2 -> mapOf(1 to 2)
        level <= 4 -> mapOf(2 to 2)
        level <= 6 -> mapOf(3 to 2)
        level <= 8 -> mapOf(4 to 2)
        level <= 10 -> mapOf(5 to 2)
        level <= 16 -> mapOf(5 to 3)
        else -> mapOf(5 to 4)
    }

    fun pactMagicSlotCount(level: Int): Int = pactMagicSlots(level).values.sum()

    fun warlockInvocationsCount(level: Int): Int = when {
        level <= 1 -> 1
        level <= 4 -> 3
        level <= 6 -> 5
        level <= 8 -> 6
        level <= 11 -> 7
        level <= 14 -> 8
        level <= 17 -> 9
        else -> 10
    }

    fun eldritchBlastBeamCount(level: Int): Int = when {
        level < 5 -> 1
        level < 11 -> 2
        level < 17 -> 3
        else -> 4
    }

    fun wildShapeUsesMax(level: Int): Int = when {
        level < 2 -> 0
        level <= 5 -> 2
        level <= 16 -> 3
        else -> 4
    }

    fun wildShapeMaxCr(level: Int): Double = when {
        level < 2 -> 0.0
        level <= 3 -> 0.25
        level <= 7 -> 0.5
        else -> 1.0
    }

    fun parseChallengeRating(cr: String): Double {
        val trimmed = cr.trim()
        if ('/' in trimmed) {
            val parts = trimmed.split('/')
            val num = parts.getOrNull(0)?.toDoubleOrNull() ?: return 99.0
            val den = parts.getOrNull(1)?.toDoubleOrNull() ?: return 99.0
            return if (den == 0.0) 99.0 else num / den
        }
        return trimmed.toDoubleOrNull() ?: 99.0
    }

    fun fullCasterSpellSlots(level: Int): Map<Int, Int> = when (level.coerceIn(1, 20)) {
        1 -> mapOf(1 to 2)
        2 -> mapOf(1 to 3)
        3 -> mapOf(1 to 4, 2 to 2)
        4 -> mapOf(1 to 4, 2 to 3)
        5 -> mapOf(1 to 4, 2 to 3, 3 to 2)
        6 -> mapOf(1 to 4, 2 to 3, 3 to 3)
        7 -> mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 1)
        8 -> mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 2)
        9 -> mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 3, 5 to 1)
        10 -> mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 3, 5 to 2)
        11, 12 -> mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 3, 5 to 2, 6 to 1)
        13, 14 -> mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 3, 5 to 2, 6 to 1, 7 to 1)
        15, 16 -> mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 3, 5 to 2, 6 to 1, 7 to 1, 8 to 1)
        17 -> mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 3, 5 to 2, 6 to 1, 7 to 1, 8 to 1, 9 to 1)
        18 -> mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 3, 5 to 3, 6 to 1, 7 to 1, 8 to 1, 9 to 1)
        19 -> mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 3, 5 to 3, 6 to 2, 7 to 1, 8 to 1, 9 to 1)
        else -> mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 3, 5 to 3, 6 to 2, 7 to 2, 8 to 1, 9 to 1)
    }

    fun halfCasterSpellSlots(level: Int): Map<Int, Int> = when (level.coerceIn(1, 20)) {
        1, 2 -> mapOf(1 to 2)
        3, 4 -> mapOf(1 to 3)
        5, 6 -> mapOf(1 to 4, 2 to 2)
        7, 8 -> mapOf(1 to 4, 2 to 3)
        9, 10 -> mapOf(1 to 4, 2 to 3, 3 to 2)
        11, 12 -> mapOf(1 to 4, 2 to 3, 3 to 3)
        13, 14 -> mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 1)
        15, 16 -> mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 2)
        17, 18 -> mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 3, 5 to 1)
        else -> mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 3, 5 to 2)
    }

    fun asiMilestoneLevels(classId: String): Set<Int> = when (classId) {
        "srd:class.fighter" -> setOf(4, 6, 8, 12, 14, 16, 19)
        "srd:class.rogue" -> setOf(4, 8, 10, 12, 16, 19)
        else -> setOf(4, 8, 12, 16, 19)
    }

    fun isAsiLevel(classId: String, level: Int): Boolean = level in asiMilestoneLevels(classId)

    fun fighterSecondWindMax(level: Int): Int = when {
        level <= 3 -> 2
        level <= 9 -> 3
        else -> 4
    }

    fun fighterActionSurgeMax(level: Int): Int = when {
        level < 2 -> 0
        level <= 16 -> 1
        else -> 2
    }

    fun fighterIndomitableMax(level: Int): Int = when {
        level < 9 -> 0
        level <= 12 -> 1
        level <= 16 -> 2
        else -> 3
    }

    fun clericChannelDivinityMax(level: Int): Int = when {
        level < 2 -> 0
        level <= 5 -> 2
        level <= 17 -> 3
        else -> 4
    }

    fun paladinChannelDivinityMax(level: Int): Int = when {
        level < 3 -> 0
        level <= 10 -> 2
        else -> 3
    }

    fun barbarianMaxRages(level: Int): Int = when {
        level <= 2 -> 2
        level <= 5 -> 3
        level <= 11 -> 4
        level <= 16 -> 5
        else -> 6
    }

    fun barbarianRageDamage(level: Int): Int = when {
        level <= 8 -> 2
        level <= 15 -> 3
        else -> 4
    }

    fun monkMartialArtsDie(level: Int): String = when {
        level <= 4 -> "1d6"
        level <= 10 -> "1d8"
        level <= 16 -> "1d10"
        else -> "1d12"
    }

    fun monkFocusPointsMax(level: Int): Int = if (level >= 2) level else 0

    fun monkUnarmoredMovementBonusFt(level: Int): Int = when {
        level < 2 -> 0
        level <= 5 -> 10
        level <= 9 -> 15
        level <= 13 -> 20
        level <= 17 -> 25
        else -> 30
    }

    fun paladinLayOnHandsPool(level: Int): Int = level.coerceAtLeast(0) * 5

    fun rangerFavoredEnemyCasts(level: Int): Int = when {
        level <= 4 -> 2
        level <= 8 -> 3
        level <= 12 -> 4
        level <= 16 -> 5
        else -> 6
    }

    fun hasExtraAttackAtLevel(classId: String, level: Int): Boolean =
        level >= 5 && classId in setOf(
            "srd:class.fighter",
            "srd:class.barbarian",
            "srd:class.paladin",
            "srd:class.ranger",
            "srd:class.monk",
        )

    fun arcaneRecoveryMaxSlotLevels(wizardLevel: Int): Int = (wizardLevel.coerceAtLeast(1) + 1) / 2

    fun breathWeaponDice(level: Int): String = when {
        level >= 17 -> "4d10"
        level >= 11 -> "3d10"
        level >= 5 -> "2d10"
        else -> "1d10"
    }

    fun applyDamageModifiers(
        rawAmount: Int,
        damageType: DamageType,
        resistances: Set<DamageType>,
        vulnerabilities: Set<DamageType>,
        immunities: Set<DamageType>,
    ): Int = when {
        damageType in immunities -> 0
        damageType in resistances -> rawAmount / 2
        damageType in vulnerabilities -> rawAmount * 2
        else -> rawAmount
    }
}

object SpeciesRules {
    fun draconicDamageType(lineageId: String?): DamageType = when (lineageId?.lowercase()) {
        "black", "copper" -> DamageType.ACID
        "blue", "bronze" -> DamageType.LIGHTNING
        "brass", "gold", "red" -> DamageType.FIRE
        "green" -> DamageType.POISON
        "silver", "white" -> DamageType.COLD
        else -> DamageType.FIRE
    }

    fun giantAncestryBoon(lineageId: String?): GiantAncestryBoon? =
        lineageId?.uppercase()?.let { name -> GiantAncestryBoon.entries.find { it.name == name } }

    fun damageResistances(
        speciesId: String,
        lineageId: String?,
        baseResistances: Collection<DamageType>,
    ): Set<DamageType> = buildSet {
        addAll(baseResistances)
        when (speciesId) {
            "srd:species.dragonborn" -> add(draconicDamageType(lineageId))
            "srd:species.tiefling" -> when (lineageId?.lowercase()) {
                "abyssal" -> add(DamageType.POISON)
                "chthonic" -> add(DamageType.NECROTIC)
                "infernal" -> add(DamageType.FIRE)
            }
        }
    }

    fun speedFt(speciesId: String, lineageId: String?, baseSpeedFt: Int): Int = when {
        speciesId == "srd:species.goliath" -> maxOf(baseSpeedFt, 35)
        speciesId == "srd:species.elf" && lineageId?.lowercase() == "wood_elf" -> maxOf(baseSpeedFt, 35)
        else -> baseSpeedFt
    }

    fun darkvisionFt(speciesId: String, lineageId: String?, baseDarkvisionFt: Int): Int = when {
        speciesId == "srd:species.elf" && lineageId?.lowercase() == "drow" -> maxOf(baseDarkvisionFt, 120)
        else -> baseDarkvisionFt
    }

    fun innateCantrips(speciesId: String, lineageId: String?): Set<String> = when (speciesId) {
        "srd:species.elf" -> when (lineageId?.lowercase()) {
            "drow" -> setOf("srd:spell.dancing_lights")
            "high_elf" -> setOf("srd:spell.prestidigitation")
            "wood_elf" -> setOf("srd:spell.druidcraft")
            else -> emptySet()
        }
        "srd:species.gnome" -> when (lineageId?.lowercase()) {
            "forest_gnome" -> setOf("srd:spell.minor_illusion")
            "rock_gnome" -> setOf("srd:spell.mending", "srd:spell.prestidigitation")
            else -> emptySet()
        }
        "srd:species.tiefling" -> buildSet {
            add("srd:spell.thaumaturgy")
            when (lineageId?.lowercase()) {
                "abyssal" -> add("srd:spell.poison_spray")
                "chthonic" -> add("srd:spell.chill_touch")
                "infernal" -> add("srd:spell.fire_bolt")
            }
        }
        else -> emptySet()
    }

    fun innateLeveledSpells(speciesId: String, lineageId: String?, level: Int): Map<String, Int> = buildMap {
        when (speciesId) {
            "srd:species.elf" -> when (lineageId?.lowercase()) {
                "drow" -> {
                    if (level >= 3) put("srd:spell.faerie_fire", 1)
                    if (level >= 5) put("srd:spell.darkness", 1)
                }
                "high_elf" -> {
                    if (level >= 3) put("srd:spell.detect_magic", 1)
                    if (level >= 5) put("srd:spell.misty_step", 1)
                }
                "wood_elf" -> {
                    if (level >= 3) put("srd:spell.longstrider", 1)
                    if (level >= 5) put("srd:spell.pass_without_trace", 1)
                }
            }
            "srd:species.gnome" -> if (lineageId?.lowercase() == "forest_gnome") {
                put("srd:spell.speak_with_animals", SrdMath.proficiencyBonus(level))
            }
            "srd:species.tiefling" -> when (lineageId?.lowercase()) {
                "abyssal" -> {
                    if (level >= 3) put("srd:spell.ray_of_sickness", 1)
                    if (level >= 5) put("srd:spell.hold_person", 1)
                }
                "chthonic" -> {
                    if (level >= 3) put("srd:spell.false_life", 1)
                    if (level >= 5) put("srd:spell.ray_of_enfeeblement", 1)
                }
                "infernal" -> {
                    if (level >= 3) put("srd:spell.hellish_rebuke", 1)
                    if (level >= 5) put("srd:spell.darkness", 1)
                }
            }
        }
    }

    fun innateSpellsAtLevel(speciesId: String, lineageId: String?, level: Int): Set<String> =
        innateCantrips(speciesId, lineageId) + innateLeveledSpells(speciesId, lineageId, level).keys

    fun innateSpellUseKey(spellId: String): String = "innate_spell:$spellId"
}
