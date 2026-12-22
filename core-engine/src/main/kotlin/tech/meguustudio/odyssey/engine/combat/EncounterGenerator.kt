package tech.meguustudio.odyssey.engine.combat

import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.TerrainPresetDef
import tech.meguustudio.odyssey.engine.rules.EncounterDifficulty
import tech.meguustudio.odyssey.engine.rules.SrdMath

object EncounterGenerator {
    data class GeneratedEncounter(
        val terrainPreset: TerrainPresetDef,
        val monsterIds: List<String>,
        val targetXpBudget: Int,
        val actualXp: Int,
    )

    fun generate(
        partyLevel: Int,
        partySize: Int,
        difficulty: EncounterDifficulty,
        pack: ContentPack,
        roller: DiceRoller,
        budgetMultiplier: Double = 1.0,
    ): GeneratedEncounter {
        val rawBudget = SrdMath.encounterXpBudget(partyLevel, difficulty, partySize)
        val budget = (rawBudget * budgetMultiplier).toInt().coerceAtLeast(25)
        val maxEnemies = if (partySize == 1) 3 else 6
        val presets = pack.encounters.terrainPresets
        val preset = presets[roller.rollDie(presets.size) - 1]

        val arenaPool = pack.arenaMonsters.values
        val eligible = arenaPool.filter { it.xp <= budget }.sortedByDescending { it.xp }
        val picked = mutableListOf<String>()
        var remaining = budget

        while (picked.size < maxEnemies) {
            val fits = eligible.filter { it.xp <= remaining }
            if (fits.isEmpty()) break
            val chosen = fits[roller.rollDie(fits.size) - 1]
            picked += chosen.id
            remaining -= chosen.xp
            if (budget - remaining >= (budget * 0.85)) break
        }
        if (picked.isEmpty()) {
            picked += arenaPool.minBy { it.xp }.id
        }
        val actualXp = picked.sumOf { pack.monsters.getValue(it).xp }
        return GeneratedEncounter(preset, picked, budget, actualXp)
    }
}
