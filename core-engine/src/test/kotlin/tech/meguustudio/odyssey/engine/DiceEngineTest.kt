package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.dice.*
import tech.meguustudio.odyssey.engine.rules.*

class DiceEngineTest {

    @Test
    fun `advantage and disadvantage cancel out completely regardless of stack counts`() {
        assertEquals(AdvantageState.STRAIGHT, AdvantageState.resolve(0, 0))
        assertEquals(AdvantageState.ADVANTAGE, AdvantageState.resolve(2, 0))
        assertEquals(AdvantageState.DISADVANTAGE, AdvantageState.resolve(0, 3))
        assertEquals(AdvantageState.STRAIGHT, AdvantageState.resolve(3, 1))
        assertEquals(AdvantageState.STRAIGHT, AdvantageState.resolve(1, 4))
    }

    @Test
    fun `seeded dice roller is 100 percent deterministic`() {
        val r1 = DiceRoller(seed = 42L)
        val r2 = DiceRoller(seed = 42L)

        val seq1 = List(10) { r1.rollExpression("2d6+3").total }
        val seq2 = List(10) { r2.rollExpression("2d6+3").total }
        assertEquals(seq1, seq2)
    }

    @Test
    fun `critical hit doubles weapon damage dice but not flat modifier`() {
        val roller = DiceRoller(seed = 7L)
        val crit = roller.rollExpression("1d8+3", criticalHit = true)
        assertTrue(crit.criticalDoubled)
        assertEquals(2, crit.rolls.size)
        assertEquals(3, crit.flatBonus)
        assertEquals(crit.rolls.sum() + 3, crit.total)
    }

    @Test
    fun `2024 exhaustion applies minus 2 per level to all D20 tests`() {
        val r1 = DiceRoller(seed = 99L)
        val r2 = DiceRoller(seed = 99L)

        val clean = r1.rollD20Test("Athletics", D20TestKind.ABILITY_CHECK, modifier = 4, targetNumber = 15, exhaustionLevel = 0)
        val exhausted = r2.rollD20Test("Athletics", D20TestKind.ABILITY_CHECK, modifier = 4, targetNumber = 15, exhaustionLevel = 2)

        assertEquals(clean.chosenD20, exhausted.chosenD20)
        assertEquals(4, exhausted.exhaustionPenalty)
        assertEquals(clean.total - 4, exhausted.total)
    }

    @Test
    fun `2024 heroic inspiration rerolls d20 retroactively and marks breakdown`() {
        val roller = DiceRoller(seed = 123L)
        val first = roller.rollD20Test("Attack", D20TestKind.ATTACK_ROLL, modifier = 5, targetNumber = 15)
        val rerolled = roller.rerollD20WithHeroicInspiration(first)

        assertTrue(rerolled.rerolledWithInspiration)
        assertEquals(first.rawRolls.size + 1, rerolled.rawRolls.size)
        assertEquals(rerolled.rawRolls.last(), rerolled.chosenD20)
        assertTrue(rerolled.formatMath().contains("Heroic Inspiration"))
    }

    @Test
    fun `2024 official SRD 5_2_1 encounter XP budget scales linearly with party size`() {
        assertEquals(50, SrdMath.encounterXpBudget(1, EncounterDifficulty.LOW, partySize = 1))
        assertEquals(75, SrdMath.encounterXpBudget(1, EncounterDifficulty.MODERATE, partySize = 1))
        assertEquals(100, SrdMath.encounterXpBudget(1, EncounterDifficulty.HIGH, partySize = 1))
        assertEquals(200, SrdMath.encounterXpBudget(1, EncounterDifficulty.LOW, partySize = 4))
        assertEquals(400, SrdMath.encounterXpBudget(3, EncounterDifficulty.HIGH, partySize = 1))
        assertEquals(1_600, SrdMath.encounterXpBudget(3, EncounterDifficulty.HIGH, partySize = 4))
    }

    @Test
    fun `BG3-style GameDifficulty presets configure Explorer, Balanced, and Tactician multipliers cleanly`() {
        assertEquals(1.5, GameDifficulty.EXPLORER.heroHpMultiplier, 0.001)
        assertEquals(0.8, GameDifficulty.EXPLORER.encounterBudgetMultiplier, 0.001)
        assertEquals(SoloDeathRule.STANDARD_DELVE, GameDifficulty.EXPLORER.soloDeathRule)
        assertTrue(GameDifficulty.EXPLORER.defaultTurnCoachEnabled)

        assertEquals(1.0, GameDifficulty.BALANCED.heroHpMultiplier, 0.001)
        assertEquals(1.0, GameDifficulty.BALANCED.encounterBudgetMultiplier, 0.001)

        assertEquals(1.25, GameDifficulty.TACTICIAN.encounterBudgetMultiplier, 0.001)
        assertEquals(SoloDeathRule.IRONMAN_RAW, GameDifficulty.TACTICIAN.soloDeathRule)
        assertFalse(GameDifficulty.TACTICIAN.defaultTurnCoachEnabled)
    }
}
