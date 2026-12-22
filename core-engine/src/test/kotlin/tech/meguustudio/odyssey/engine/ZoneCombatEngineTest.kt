package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.combat.*
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.rules.*

class ZoneCombatEngineTest {

    private val pack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")

    @Test
    fun `Solo Rogue Vex plus Nick combo triggers Sneak Attack in one Attack Action leaving Bonus Action free`() {
        val lyra = CharacterBuilder.fromPregen("srd:pregen.lyra_rogue", pack)
        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 55L))
        val terrain = pack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.ENGAGED)
        var state = engine.startCombat(listOf(lyra), listOf("srd:monster.bandit"), terrain).state
        val enemyId = state.enemies.first().id
        state = state.copy(turnOrder = listOf(lyra.id, enemyId), turnIndex = 0)
        state = state.copy(combatants = state.combatants + (enemyId to state.combatants.getValue(enemyId).copy(currentHp = 40, maxHp = 40, ac = 5)))

        val hit1 = engine.execute(state, CombatCommand.WeaponAttack(lyra.id, enemyId, "srd:weapon.shortsword"))
        assertNull(hit1.rejectedReason)
        assertEquals(enemyId, hit1.state.combatants.getValue(lyra.id).vexTargetId)
        assertEquals(0, hit1.state.combatants.getValue(lyra.id).economy.actionsRemaining)
        assertEquals(1, hit1.state.combatants.getValue(lyra.id).economy.bonusActionsRemaining)

        val hit2 = engine.execute(hit1.state, CombatCommand.WeaponAttack(lyra.id, enemyId, "srd:weapon.dagger", isOffhandNick = true))
        assertNull(hit2.rejectedReason)
        assertTrue(hit2.state.combatants.getValue(lyra.id).economy.nickUsedThisTurn)
        assertTrue(hit2.state.combatants.getValue(lyra.id).economy.sneakAttackUsedThisTurn)
        assertEquals(1, hit2.state.combatants.getValue(lyra.id).economy.bonusActionsRemaining)
        assertTrue(hit2.events.any { it.narrative.contains("Sneak Attack") })
    }

    @Test
    fun `2024 One Spell with a Spell Slot per Turn allows Cantrip plus Healing Word but blocks two slotted spells`() {
        val thorin = CharacterBuilder.fromPregen("srd:pregen.thorin_cleric", pack)
        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 12L))
        var state = engine.startCombat(listOf(thorin), listOf("srd:monster.goblin_minion")).state
        val enemyId = state.enemies.first().id
        state = state.copy(turnOrder = listOf(thorin.id, enemyId), turnIndex = 0)

        val r1 = engine.execute(state, CombatCommand.CastSpell(thorin.id, "srd:spell.sacred_flame", targetId = enemyId))
        assertNull(r1.rejectedReason)
        val r2 = engine.execute(r1.state, CombatCommand.CastSpell(thorin.id, "srd:spell.healing_word", slotLevel = 1, targetId = thorin.id))
        assertNull("Cantrip + Bonus Action Healing Word must be legal in 2024", r2.rejectedReason)

        val b1 = engine.execute(state, CombatCommand.CastSpell(thorin.id, "srd:spell.bless", slotLevel = 1))
        assertNull(b1.rejectedReason)
        val b2 = engine.execute(b1.state, CombatCommand.CastSpell(thorin.id, "srd:spell.healing_word", slotLevel = 1, targetId = thorin.id))
        assertNotNull("Two slotted spells in one turn must be blocked by 2024 rule", b2.rejectedReason)
        assertTrue(b2.rejectedReason!!.contains("one spell slot per turn", ignoreCase = true))
    }

    @Test
    fun `2024 Potion of Healing uses Bonus Action and restores HP`() {
        val kael = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack).copy(currentHp = 4)
        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 9L))
        var state = engine.startCombat(listOf(kael), listOf("srd:monster.goblin_minion")).state
        val enemyId = state.enemies.first().id
        state = state.copy(turnOrder = listOf(kael.id, enemyId), turnIndex = 0)

        val res = engine.execute(state, CombatCommand.UseConsumable(kael.id, "srd:item.potion_of_healing", kael.id))
        assertNull(res.rejectedReason)
        val after = res.state.combatants.getValue(kael.id)
        assertTrue(after.currentHp > 4)
        assertEquals(1, after.economy.actionsRemaining)
        assertEquals(0, after.economy.bonusActionsRemaining)
        assertEquals(0, after.sheet!!.inventory["srd:item.potion_of_healing"])
    }

    @Test
    fun `Wizard Shield Reaction interrupts enemy hit and deflects damage`() {
        val elowen = CharacterBuilder.fromPregen("srd:pregen.elowen_wizard", pack)
        // Find a seed where Goblin Warrior hits Elowen's AC 12 with total in 12..16 (deflectable by +5 AC Shield)
        var promptedState: CombatState? = null
        var usedEngine: ZoneCombatEngine? = null
        for (seed in 1L..200L) {
            val eng = ZoneCombatEngine(pack, DiceRoller(seed = seed))
            val terrain = pack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.ENGAGED)
            var st = eng.startCombat(listOf(elowen), listOf("srd:monster.goblin_warrior"), terrain).state
            val foeId = st.enemies.first().id
            st = st.copy(turnOrder = listOf(foeId, elowen.id), turnIndex = 0)
            val step = eng.executeEnemyTurn(st)
            if (step.state.pendingPrompt is InterruptPrompt.ShieldReactionPrompt) {
                promptedState = step.state
                usedEngine = eng
                break
            }
        }
        assertNotNull("Expected ShieldReactionPrompt to trigger for deflectable hit", promptedState)
        val beforeHp = promptedState!!.combatants.getValue(elowen.id).currentHp

        val resolved = usedEngine!!.execute(promptedState, CombatCommand.RespondShieldReaction(elowen.id, castShield = true))
        assertNull(resolved.rejectedReason)
        val afterHero = resolved.state.combatants.getValue(elowen.id)
        assertEquals(beforeHp, afterHero.currentHp)
        assertEquals(1, afterHero.sheet!!.spellSlotsRemaining[1])
    }

    @Test
    fun `EncounterGenerator obeys official 2024 XP budget and max 3 enemies guardrail for Pure Solo`() {
        val roller = DiceRoller(seed = 2026L)
        repeat(15) {
            val gen = EncounterGenerator.generate(
                partyLevel = 1,
                partySize = 1,
                difficulty = EncounterDifficulty.MODERATE,
                pack = pack,
                roller = roller,
            )
            assertEquals(75, gen.targetXpBudget)
            assertTrue("Solo guardrail max 3 enemies violated: ${gen.monsterIds}", gen.monsterIds.size <= 3)
            assertTrue("Generated XP (${gen.actualXp}) exceeded budget (${gen.targetXpBudget})", gen.actualXp <= gen.targetXpBudget)
        }
    }
}
