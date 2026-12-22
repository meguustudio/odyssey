package tech.meguustudio.odyssey.engine.dice

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable
enum class AdvantageState {
    STRAIGHT,
    ADVANTAGE,
    DISADVANTAGE;

    companion object {
        /** Strict D&D 5e 2024 cancel-out rule: any mix of Adv + Disadv = STRAIGHT. */
        fun resolve(advantageSources: Int, disadvantageSources: Int): AdvantageState = when {
            advantageSources > 0 && disadvantageSources > 0 -> STRAIGHT
            advantageSources > 0 -> ADVANTAGE
            disadvantageSources > 0 -> DISADVANTAGE
            else -> STRAIGHT
        }
    }
}

@Serializable
enum class D20TestKind {
    ATTACK_ROLL,
    SAVING_THROW,
    ABILITY_CHECK,
}

@Serializable
enum class D20Outcome {
    CRIT_HIT,
    HIT,
    MISS,
    CRIT_MISS,
    SUCCESS,
    FAILURE,
}

data class DiceExpr(
    val count: Int,
    val sides: Int,
    val flatBonus: Int = 0,
) {
    init {
        require(count >= 0) { "Dice count must be non-negative: $count" }
        require(sides >= 1) { "Dice sides must be >= 1: $sides" }
    }

    companion object {
        private val REGEX = Regex("""^\s*(\d+)d(\d+)\s*([+-]\s*\d+)?\s*$""", RegexOption.IGNORE_CASE)

        fun parse(raw: String): DiceExpr {
            val trimmed = raw.trim()
            trimmed.toIntOrNull()?.let { flat ->
                return DiceExpr(count = 0, sides = 1, flatBonus = flat)
            }
            val match = REGEX.matchEntire(trimmed)
                ?: throw IllegalArgumentException("Invalid dice expression: '$raw'")
            val count = match.groupValues[1].toInt()
            val sides = match.groupValues[2].toInt()
            val bonusStr = match.groupValues[3].replace(" ", "")
            val bonus = if (bonusStr.isEmpty()) 0 else bonusStr.toInt()
            return DiceExpr(count, sides, bonus)
        }
    }
}

@Serializable
data class DiceRollResult(
    val expression: String,
    val rolls: List<Int>,
    val flatBonus: Int,
    val total: Int,
    val criticalDoubled: Boolean = false,
) {
    fun formatMath(): String {
        val dicePart = if (rolls.isEmpty()) "" else "$expression ${rolls}"
        val bonusPart = when {
            flatBonus > 0 && dicePart.isNotEmpty() -> " + $flatBonus"
            flatBonus < 0 && dicePart.isNotEmpty() -> " - ${-flatBonus}"
            dicePart.isEmpty() -> "$flatBonus"
            else -> ""
        }
        return "$dicePart$bonusPart = $total"
    }
}

@Serializable
data class D20RollBreakdown(
    val label: String,
    val kind: D20TestKind,
    val advantageState: AdvantageState,
    val rawRolls: List<Int>,
    val chosenD20: Int,
    val modifier: Int,
    val bonusDiceExpr: String? = null,
    val bonusDiceTotal: Int = 0,
    val exhaustionPenalty: Int = 0,
    val total: Int,
    val targetNumber: Int,
    val outcome: D20Outcome,
    val rerolledWithInspiration: Boolean = false,
    val rerolledWithHalflingLuck: Boolean = false,
) {
    val isSuccess: Boolean
        get() = outcome == D20Outcome.CRIT_HIT || outcome == D20Outcome.HIT || outcome == D20Outcome.SUCCESS

    val isCriticalHit: Boolean
        get() = outcome == D20Outcome.CRIT_HIT

    fun formatMath(): String {
        val rollTag = when (advantageState) {
            AdvantageState.STRAIGHT -> if (rawRolls.size > 1) "d20 $rawRolls → [$chosenD20]" else "d20 [$chosenD20]"
            AdvantageState.ADVANTAGE -> "2d20kh1 $rawRolls → [$chosenD20]"
            AdvantageState.DISADVANTAGE -> "2d20kl1 $rawRolls → [$chosenD20]"
        }
        val modTag = if (modifier >= 0) "+$modifier" else "$modifier"
        val bonusTag = if (bonusDiceExpr != null) " + $bonusDiceExpr [$bonusDiceTotal]" else ""
        val exhTag = if (exhaustionPenalty > 0) " - Exhaustion [$exhaustionPenalty]" else ""
        val vsLabel = if (kind == D20TestKind.ATTACK_ROLL) "AC" else "DC"
        val inspTag = if (rerolledWithInspiration) " [Heroic Inspiration]" else ""
        val luckTag = if (rerolledWithHalflingLuck) " [Halfling Luck]" else ""
        return "$label: $rollTag ($modTag)$bonusTag$exhTag = $total vs $vsLabel $targetNumber → $outcome$inspTag$luckTag"
    }
}

class DiceRoller(seed: Long = Random.nextLong()) {
    private val rng = Random(seed)

    fun rollDie(sides: Int): Int {
        require(sides >= 1) { "sides must be >= 1" }
        return rng.nextInt(1, sides + 1)
    }

    fun rollExpression(
        expr: String,
        extraFlatBonus: Int = 0,
        criticalHit: Boolean = false,
        greatWeaponFighting: Boolean = false,
    ): DiceRollResult {
        val parsed = DiceExpr.parse(expr)
        val effectiveCount = if (criticalHit) parsed.count * 2 else parsed.count
        val rolls = List(effectiveCount) {
            val raw = rollDie(parsed.sides)
            if (greatWeaponFighting && raw <= 2 && parsed.sides >= 3) 3 else raw
        }
        val totalBonus = parsed.flatBonus + extraFlatBonus
        val total = (rolls.sum() + totalBonus).coerceAtLeast(0)
        return DiceRollResult(
            expression = if (criticalHit && parsed.count > 0) "${effectiveCount}d${parsed.sides}" else expr,
            rolls = rolls,
            flatBonus = totalBonus,
            total = total,
            criticalDoubled = criticalHit && parsed.count > 0,
        )
    }

    fun rollD20Test(
        label: String,
        kind: D20TestKind,
        modifier: Int,
        targetNumber: Int,
        advantageSources: Int = 0,
        disadvantageSources: Int = 0,
        exhaustionLevel: Int = 0,
        bonusDiceExpr: String? = null,
        critThreshold: Int = 20,
        halflingLuck: Boolean = false,
    ): D20RollBreakdown {
        val advState = AdvantageState.resolve(advantageSources, disadvantageSources)
        val rawRolls = when (advState) {
            AdvantageState.STRAIGHT -> listOf(rollDie(20))
            AdvantageState.ADVANTAGE, AdvantageState.DISADVANTAGE -> listOf(rollDie(20), rollDie(20))
        }
        val initialChosen = when (advState) {
            AdvantageState.STRAIGHT -> rawRolls.first()
            AdvantageState.ADVANTAGE -> rawRolls.max()
            AdvantageState.DISADVANTAGE -> rawRolls.min()
        }
        var finalRawRolls = rawRolls
        var chosen = initialChosen
        var usedHalflingLuck = false
        if (halflingLuck && initialChosen == 1) {
            val luckDie = rollDie(20)
            finalRawRolls = rawRolls + luckDie
            chosen = when (advState) {
                AdvantageState.STRAIGHT -> luckDie
                AdvantageState.ADVANTAGE -> maxOf(luckDie, rawRolls.max())
                AdvantageState.DISADVANTAGE -> minOf(luckDie, rawRolls.max())
            }
            usedHalflingLuck = true
        }
        val bonusTotal = if (bonusDiceExpr != null) {
            if (bonusDiceExpr.trim().startsWith("-")) {
                -rollExpression(bonusDiceExpr.trim().removePrefix("-")).total
            } else {
                rollExpression(bonusDiceExpr).total
            }
        } else 0
        val exhaustionPenalty = exhaustionLevel.coerceIn(0, 6) * 2
        val total = chosen + modifier + bonusTotal - exhaustionPenalty
        val outcome = evaluateOutcome(kind, chosen, total, targetNumber, critThreshold)

        return D20RollBreakdown(
            label = label,
            kind = kind,
            advantageState = advState,
            rawRolls = finalRawRolls,
            chosenD20 = chosen,
            modifier = modifier,
            bonusDiceExpr = bonusDiceExpr,
            bonusDiceTotal = bonusTotal,
            exhaustionPenalty = exhaustionPenalty,
            total = total,
            targetNumber = targetNumber,
            outcome = outcome,
            rerolledWithHalflingLuck = usedHalflingLuck,
        )
    }

    /** 2024 RAW Heroic Inspiration: reroll the d20 immediately after rolling and use the new roll. */
    fun rerollD20WithHeroicInspiration(
        previous: D20RollBreakdown,
        critThreshold: Int = 20,
    ): D20RollBreakdown {
        val newDie = rollDie(20)
        val total = newDie + previous.modifier + previous.bonusDiceTotal - previous.exhaustionPenalty
        val outcome = evaluateOutcome(previous.kind, newDie, total, previous.targetNumber, critThreshold)
        return previous.copy(
            rawRolls = previous.rawRolls + newDie,
            chosenD20 = newDie,
            total = total,
            outcome = outcome,
            rerolledWithInspiration = true,
        )
    }

    private fun evaluateOutcome(
        kind: D20TestKind,
        chosenD20: Int,
        total: Int,
        targetNumber: Int,
        critThreshold: Int,
    ): D20Outcome = when (kind) {
        D20TestKind.ATTACK_ROLL -> when {
            chosenD20 >= critThreshold -> D20Outcome.CRIT_HIT
            chosenD20 == 1 -> D20Outcome.CRIT_MISS
            total >= targetNumber -> D20Outcome.HIT
            else -> D20Outcome.MISS
        }
        D20TestKind.SAVING_THROW, D20TestKind.ABILITY_CHECK ->
            if (total >= targetNumber) D20Outcome.SUCCESS else D20Outcome.FAILURE
    }
}
