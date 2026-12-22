package tech.meguustudio.odyssey.engine.dm

import tech.meguustudio.odyssey.engine.character.TabletopCharacterRecord
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.MonsterDef
import tech.meguustudio.odyssey.engine.rules.Condition
import tech.meguustudio.odyssey.engine.rules.EncounterDifficulty
import tech.meguustudio.odyssey.engine.rules.SrdMath

object PocketDmEngine {

    fun addCharacter(
        encounter: DmEncounter,
        record: TabletopCharacterRecord,
        pack: ContentPack,
        id: String = "party_${record.id}",
    ): DmEncounter {
        val sheet = record.sheet
        val combatant = DmCombatant(
            id = uniqueId(encounter, id),
            name = sheet.name,
            side = DmCombatantSide.PARTY,
            sourceCharacterId = record.id,
            initiativeBonus = sheet.initiativeBonus(),
            currentHp = sheet.currentHp.coerceIn(0, sheet.maxHp),
            maxHp = sheet.maxHp.coerceAtLeast(1),
            tempHp = sheet.tempHp.coerceAtLeast(0),
            ac = sheet.armorClass(pack),
            conditions = sheet.activeConditions,
        )
        return encounter.copy(combatants = encounter.combatants + combatant)
    }

    fun addMonster(
        encounter: DmEncounter,
        monster: MonsterDef,
        rollHp: Boolean = false,
        roller: DiceRoller = DiceRoller(),
        customName: String? = null,
        id: String? = null,
    ): DmEncounter {
        val existingCount = encounter.combatants.count { it.sourceMonsterId == monster.id }
        val resolvedName = customName?.takeIf { it.isNotBlank() } ?: if (existingCount == 0) {
            monster.name
        } else {
            "${monster.name} ${existingCount + 1}"
        }
        val hp = if (rollHp && monster.hpDice.isNotBlank()) {
            runCatching { roller.rollExpression(monster.hpDice).total.coerceAtLeast(1) }
                .getOrDefault(monster.hpAverage.coerceAtLeast(1))
        } else {
            monster.hpAverage.coerceAtLeast(1)
        }
        val baseId = id ?: "mob_${monster.id.substringAfterLast('.')}_${existingCount + 1}"
        val combatant = DmCombatant(
            id = uniqueId(encounter, baseId),
            name = resolvedName,
            side = DmCombatantSide.MONSTER,
            sourceMonsterId = monster.id,
            initiativeBonus = monster.initiativeBonus,
            currentHp = hp,
            maxHp = hp,
            ac = monster.ac,
            cr = monster.cr,
            xp = monster.xp,
        )
        return encounter.copy(combatants = encounter.combatants + combatant)
    }

    fun addCustomCombatant(
        encounter: DmEncounter,
        name: String,
        side: DmCombatantSide,
        maxHp: Int,
        ac: Int,
        initiativeBonus: Int = 0,
        xp: Int = 0,
        notes: String = "",
        id: String? = null,
    ): DmEncounter {
        val cleanName = name.trim().ifEmpty { "Combatant" }
        val safeMax = maxHp.coerceAtLeast(1)
        val baseId = id ?: "custom_${encounter.combatants.size + 1}"
        val combatant = DmCombatant(
            id = uniqueId(encounter, baseId),
            name = cleanName,
            side = side,
            initiativeBonus = initiativeBonus,
            currentHp = safeMax,
            maxHp = safeMax,
            ac = ac.coerceAtLeast(1),
            xp = xp.coerceAtLeast(0),
            notes = notes,
        )
        return encounter.copy(combatants = encounter.combatants + combatant)
    }

    fun removeCombatant(encounter: DmEncounter, combatantId: String): DmEncounter {
        val activeId = encounter.activeCombatant?.id
        val remaining = encounter.combatants.filterNot { it.id == combatantId }
        val nextIndex = if (remaining.isEmpty()) {
            0
        } else {
            val idx = remaining.indexOfFirst { it.id == activeId }
            if (idx >= 0) idx else encounter.activeIndex.coerceIn(0, remaining.lastIndex)
        }
        return encounter.copy(combatants = remaining, activeIndex = nextIndex)
    }

    fun setInitiative(encounter: DmEncounter, combatantId: String, initiative: Int): DmEncounter =
        encounter.copy(
            combatants = encounter.combatants.map { c ->
                if (c.id == combatantId) c.copy(initiative = initiative) else c
            },
        )

    fun rollAllInitiatives(
        encounter: DmEncounter,
        roller: DiceRoller = DiceRoller(),
        monstersOnly: Boolean = false,
    ): DmEncounter {
        val rolled = encounter.combatants.map { c ->
            if (monstersOnly && c.side != DmCombatantSide.MONSTER) {
                c
            } else {
                c.copy(initiative = roller.rollDie(20) + c.initiativeBonus)
            }
        }
        return sortByInitiative(encounter.copy(combatants = rolled))
    }

    fun sortByInitiative(encounter: DmEncounter): DmEncounter {
        val activeId = encounter.activeCombatant?.id
        val sorted = encounter.combatants.sortedWith(
            compareByDescending<DmCombatant> { it.initiative }
                .thenByDescending { it.initiativeBonus }
                .thenBy { it.name.lowercase() },
        )
        val nextIndex = if (encounter.started && activeId != null) {
            sorted.indexOfFirst { it.id == activeId }.coerceAtLeast(0)
        } else {
            0
        }
        return encounter.copy(combatants = sorted, activeIndex = nextIndex)
    }

    fun startEncounter(encounter: DmEncounter): DmEncounter {
        val sorted = sortByInitiative(encounter)
        return sorted.copy(started = true, round = 1, activeIndex = 0)
    }

    fun nextTurn(encounter: DmEncounter): DmEncounter {
        if (encounter.combatants.isEmpty()) return encounter
        val nextIdx = encounter.activeIndex + 1
        return if (nextIdx >= encounter.combatants.size) {
            encounter.copy(started = true, round = encounter.round + 1, activeIndex = 0)
        } else {
            encounter.copy(started = true, activeIndex = nextIdx)
        }
    }

    fun previousTurn(encounter: DmEncounter): DmEncounter {
        if (encounter.combatants.isEmpty()) return encounter
        return if (encounter.activeIndex > 0) {
            encounter.copy(activeIndex = encounter.activeIndex - 1)
        } else if (encounter.round > 1) {
            encounter.copy(round = encounter.round - 1, activeIndex = encounter.combatants.lastIndex)
        } else {
            encounter
        }
    }

    fun resetEncounter(encounter: DmEncounter): DmEncounter =
        encounter.copy(started = false, round = 1, activeIndex = 0)

    fun applyDamage(encounter: DmEncounter, combatantId: String, amount: Int): DmDamageResult {
        val dmg = amount.coerceAtLeast(0)
        var absorbed = 0
        var hpLoss = 0
        var concDc: Int? = null
        val updated = encounter.combatants.map { c ->
            if (c.id != combatantId) return@map c
            absorbed = minOf(c.tempHp, dmg)
            val remaining = dmg - absorbed
            hpLoss = minOf(c.currentHp, remaining)
            val nextHp = (c.currentHp - remaining).coerceAtLeast(0)
            if (remaining > 0 && c.concentratingOn != null) {
                concDc = SrdMath.concentrationSaveDc(remaining)
            }
            c.copy(
                currentHp = nextHp,
                tempHp = c.tempHp - absorbed,
                concentratingOn = if (nextHp == 0) null else c.concentratingOn,
            )
        }
        return DmDamageResult(
            encounter = encounter.copy(combatants = updated),
            damageAppliedToHp = hpLoss,
            absorbedByTempHp = absorbed,
            concentrationCheckDc = concDc,
        )
    }

    fun applyHealing(encounter: DmEncounter, combatantId: String, amount: Int): DmEncounter {
        val heal = amount.coerceAtLeast(0)
        return encounter.copy(
            combatants = encounter.combatants.map { c ->
                if (c.id == combatantId) {
                    c.copy(currentHp = (c.currentHp + heal).coerceAtMost(c.maxHp))
                } else {
                    c
                }
            },
        )
    }

    fun setTempHp(encounter: DmEncounter, combatantId: String, tempHp: Int): DmEncounter =
        encounter.copy(
            combatants = encounter.combatants.map { c ->
                if (c.id == combatantId) c.copy(tempHp = tempHp.coerceAtLeast(0)) else c
            },
        )

    fun grantTempHp(encounter: DmEncounter, combatantId: String, amount: Int): DmEncounter =
        encounter.copy(
            combatants = encounter.combatants.map { c ->
                if (c.id == combatantId) c.copy(tempHp = maxOf(c.tempHp, amount.coerceAtLeast(0))) else c
            },
        )

    fun toggleCondition(encounter: DmEncounter, combatantId: String, condition: Condition): DmEncounter =
        encounter.copy(
            combatants = encounter.combatants.map { c ->
                if (c.id != combatantId) return@map c
                val next = if (condition in c.conditions) c.conditions - condition else c.conditions + condition
                c.copy(conditions = next)
            },
        )

    fun setConcentration(encounter: DmEncounter, combatantId: String, spellName: String?): DmEncounter =
        encounter.copy(
            combatants = encounter.combatants.map { c ->
                if (c.id == combatantId) c.copy(concentratingOn = spellName?.trim()?.ifEmpty { null }) else c
            },
        )

    fun calculateBudget(partyLevels: List<Int>, totalMonsterXp: Int): DmEncounterBudget {
        val validLevels = partyLevels.map { it.coerceIn(1, 20) }
        val low = validLevels.sumOf { SrdMath.encounterXpBudgetPerCharacter(it, EncounterDifficulty.LOW) }
        val moderate = validLevels.sumOf { SrdMath.encounterXpBudgetPerCharacter(it, EncounterDifficulty.MODERATE) }
        val high = validLevels.sumOf { SrdMath.encounterXpBudgetPerCharacter(it, EncounterDifficulty.HIGH) }
        val xp = totalMonsterXp.coerceAtLeast(0)
        val (difficulty, label) = when {
            validLevels.isEmpty() -> null to "Unrated"
            xp >= high -> EncounterDifficulty.HIGH to "High"
            xp >= moderate -> EncounterDifficulty.MODERATE to "Moderate"
            xp >= low -> EncounterDifficulty.LOW to "Low"
            else -> null to "Trivial"
        }
        return DmEncounterBudget(
            partyLevels = validLevels,
            totalMonsterXp = xp,
            lowThreshold = low,
            moderateThreshold = moderate,
            highThreshold = high,
            difficulty = difficulty,
            ratingLabel = label,
        )
    }

    fun calculateBudget(encounter: DmEncounter, characterLevelsById: Map<String, Int>): DmEncounterBudget {
        val partyLevels = encounter.combatants
            .filter { it.side == DmCombatantSide.PARTY }
            .map { c -> c.sourceCharacterId?.let { characterLevelsById[it] } ?: 1 }
        return calculateBudget(partyLevels, encounter.totalMonsterXp)
    }

    private fun uniqueId(encounter: DmEncounter, baseId: String): String {
        val existing = encounter.combatants.map { it.id }.toSet()
        if (baseId !in existing) return baseId
        var suffix = 2
        while ("${baseId}_$suffix" in existing) suffix++
        return "${baseId}_$suffix"
    }
}
