package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.combat.*
import tech.meguustudio.odyssey.engine.dice.AdvantageState
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.rules.*

class WaveAInterruptsAndAutoAllyTest {
    private val pack = WaveATestFixtures.pack

    @Test
    fun `paladin extra attack preserves attack 2 after post-hit divine smite and respects slotted spell lock`() {
        val palLv5 = WaveATestFixtures.makeHero("smiter", "srd:class.paladin", level = 5)
        val fiend = Combatant(
            id = "fiend1",
            name = "Test Fiend",
            faction = Faction.ENEMY,
            zone = Zone.ENGAGED,
            currentHp = 200,
            maxHp = 200,
            ac = 5,
            abilities = mapOf(Ability.STR to 14, Ability.DEX to 10, Ability.CON to 14, Ability.INT to 10, Ability.WIS to 10, Ability.CHA to 10),
            monsterId = "srd:monster.test_fiend",
        )
        val state0 = WaveATestFixtures.combatState(palLv5, listOf(fiend))
        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 11L))

        val atk1 = engine.execute(state0, CombatCommand.WeaponAttack(palLv5.id, fiend.id, palLv5.mainWeaponId!!))
        val prompt1 = atk1.state.pendingPrompt as? InterruptPrompt.DivineSmitePrompt
        assertNotNull(prompt1)
        assertTrue(prompt1!!.targetIsFiendOrUndead)
        assertTrue(prompt1.hasFreeCast)
        assertEquals(listOf(1, 2), prompt1.availableSlotLevels)
        assertEquals(1, atk1.state.combatants.getValue(palLv5.id).economy.attacksRemainingInAction)

        val smiteSlotted = engine.execute(atk1.state, CombatCommand.RespondDivineSmite(palLv5.id, useSmite = true, slotLevel = 2))
        assertNull(smiteSlotted.rejectedReason)
        assertNull(smiteSlotted.state.pendingPrompt)
        val smiteDmg = smiteSlotted.events.first { it.damageRoll != null }.damageRoll!!
        assertTrue(smiteDmg.expression == "4d8" || smiteDmg.expression == "8d8")
        val afterSmite = smiteSlotted.state.combatants.getValue(palLv5.id)
        assertTrue(afterSmite.economy.slottedSpellCastThisTurn)
        assertEquals(0, afterSmite.economy.bonusActionsRemaining)
        assertEquals(1, afterSmite.sheet!!.spellSlotsRemaining[2])
        assertEquals(1, afterSmite.economy.attacksRemainingInAction)

        val atk2 = engine.execute(smiteSlotted.state, CombatCommand.WeaponAttack(palLv5.id, fiend.id, palLv5.mainWeaponId!!))
        assertNull(atk2.rejectedReason)
        assertNull(atk2.state.pendingPrompt)
        assertEquals(0, atk2.state.combatants.getValue(palLv5.id).economy.attacksRemainingInAction)

        val nextTurnState = atk2.state.copy(
            combatants = atk2.state.combatants + (
                palLv5.id to atk2.state.combatants.getValue(palLv5.id).copy(
                    economy = TurnEconomy(slottedSpellCastThisTurn = true),
                )
            ),
        )
        val freePromptRes = engine.execute(nextTurnState, CombatCommand.WeaponAttack(palLv5.id, fiend.id, palLv5.mainWeaponId!!))
        val freePrompt = freePromptRes.state.pendingPrompt as InterruptPrompt.DivineSmitePrompt
        assertTrue(freePrompt.hasFreeCast)
        assertTrue(freePrompt.availableSlotLevels.isEmpty())

        val freeSmite = engine.execute(freePromptRes.state, CombatCommand.RespondDivineSmite(palLv5.id, useSmite = true, slotLevel = 0))
        assertNull(freeSmite.rejectedReason)
        assertTrue(freeSmite.state.combatants.getValue(palLv5.id).sheet!!.paladinFreeSmiteUsed)
        assertEquals(1, freeSmite.state.combatants.getValue(palLv5.id).sheet!!.spellSlotsRemaining[2])
    }

    @Test
    fun `enemy multiattack triggers monk deflect attacks redirect and cleanly resumes remaining attack`() {
        val monkLv5 = WaveATestFixtures.makeHero("kensei", "srd:class.monk", level = 5)
        val enemy = Combatant(
            id = "e1",
            name = "Test Multiattacker",
            faction = Faction.ENEMY,
            zone = Zone.ENGAGED,
            currentHp = 80,
            maxHp = 80,
            ac = 10,
            abilities = mapOf(Ability.STR to 14, Ability.DEX to 6, Ability.CON to 12, Ability.INT to 10, Ability.WIS to 10, Ability.CHA to 10),
            monsterId = "srd:monster.test_multiattacker",
        )
        val baseState = WaveATestFixtures.combatState(monkLv5, listOf(enemy)).copy(
            turnOrder = listOf(enemy.id, monkLv5.id),
            turnIndex = 0,
        )
        val enemyTurn = generateSequence(1L) { it + 1L }
            .map { seed -> ZoneCombatEngine(pack, DiceRoller(seed)).executeEnemyTurn(baseState) }
            .first { it.state.pendingPrompt is InterruptPrompt.DeflectAttacksPrompt }
        val deflectPrompt = enemyTurn.state.pendingPrompt as? InterruptPrompt.DeflectAttacksPrompt
        assertNotNull(deflectPrompt)
        assertTrue(deflectPrompt!!.canRedirectWithFocus)
        assertNotNull(deflectPrompt.resumeContext)
        assertEquals(1, deflectPrompt.resumeContext!!.remainingAttacksAfterThis)

        val deflected = generateSequence(1L) { it + 1L }
            .map { seed ->
                ZoneCombatEngine(pack, DiceRoller(seed)).execute(
                    enemyTurn.state,
                    CombatCommand.RespondDeflectAttacks(monkLv5.id, useDeflect = true, redirectIfZero = true, redirectTargetId = enemy.id),
                )
            }
            .first { it.events.any { ev -> ev.narrative.contains("spends 1 Focus to redirect") } }

        assertNull(deflected.rejectedReason)
        assertNull(deflected.state.pendingPrompt)
        assertTrue(deflected.state.combatants.getValue(enemy.id).currentHp < 80)
        assertEquals(4, deflected.state.combatants.getValue(monkLv5.id).sheet!!.focusPointsRemaining)
        assertTrue(deflected.events.any { it.narrative.contains("Deflect Attacks (Reaction)") })
        assertTrue(deflected.events.any { it.narrative.contains("Blade Slash") })
        assertTrue(deflected.state.combatants.getValue(monkLv5.id).economy.reactionAvailable)
        assertEquals(monkLv5.id, deflected.state.activeActorId)
    }

    @Test
    fun `flurry of blows chains stunning strike prompt, caps at once per turn, resumes strike 2, and clears at monk next turn`() {
        val monkLv5 = WaveATestFixtures.makeHero("stunless", "srd:class.monk", level = 5).copy(mainWeaponId = null, offhandWeaponId = null)
        val lowConFoe = Combatant(
            id = "e1",
            name = "Bandit",
            faction = Faction.ENEMY,
            zone = Zone.ENGAGED,
            currentHp = 100,
            maxHp = 100,
            ac = 5,
            abilities = mapOf(Ability.STR to 10, Ability.DEX to 10, Ability.CON to 2, Ability.INT to 8, Ability.WIS to 8, Ability.CHA to 8),
            monsterId = "srd:monster.bandit",
        )
        val state0 = WaveATestFixtures.combatState(monkLv5, listOf(lowConFoe))
        val flurry = ZoneCombatEngine(pack, DiceRoller(seed = 2L)).execute(
            state0,
            CombatCommand.MonkFocusAction(monkLv5.id, MonkFocusActionMode.FLURRY_OF_BLOWS, targetId = lowConFoe.id, openHandTechnique = OpenHandTechnique.ADDLE),
        )
        val ssPrompt = flurry.state.pendingPrompt as? InterruptPrompt.StunningStrikePrompt
        assertNotNull(ssPrompt)
        assertNotNull(ssPrompt!!.flurryResume)

        val stunnedRes = generateSequence(1L) { it + 1L }
            .map { seed ->
                ZoneCombatEngine(pack, DiceRoller(seed)).execute(
                    flurry.state,
                    CombatCommand.RespondStunningStrike(monkLv5.id, useStunningStrike = true),
                )
            }
            .first { Condition.STUNNED in it.state.combatants.getValue(lowConFoe.id).conditions }

        assertNull(stunnedRes.rejectedReason)
        assertNull(stunnedRes.state.pendingPrompt)
        assertTrue(stunnedRes.state.combatants.getValue(monkLv5.id).economy.stunningStrikeUsedThisTurn)
        assertEquals(3, stunnedRes.state.combatants.getValue(monkLv5.id).sheet!!.focusPointsRemaining)
        assertTrue(stunnedRes.state.combatants.getValue(lowConFoe.id).cannotMakeOpportunityAttacks)

        val endMonk = ZoneCombatEngine(pack, DiceRoller(3L)).execute(stunnedRes.state, CombatCommand.EndTurn(monkLv5.id))
        val skipStunned = ZoneCombatEngine(pack, DiceRoller(3L)).executeEnemyTurn(endMonk.state)
        assertEquals(monkLv5.id, skipStunned.state.activeActorId)
        assertFalse(Condition.STUNNED in skipStunned.state.combatants.getValue(lowConFoe.id).conditions)

        val highConFoe = lowConFoe.copy(id = "e2", abilities = lowConFoe.abilities + (Ability.CON to 24), speedFt = 30)
        val grazeState = WaveATestFixtures.combatState(monkLv5, listOf(highConFoe))
        val grazeFlurry = ZoneCombatEngine(pack, DiceRoller(seed = 2L)).execute(
            grazeState,
            CombatCommand.MonkFocusAction(monkLv5.id, MonkFocusActionMode.FLURRY_OF_BLOWS, targetId = highConFoe.id),
        )
        val grazedRes = generateSequence(1L) { it + 1L }
            .map { seed ->
                ZoneCombatEngine(pack, DiceRoller(seed)).execute(
                    grazeFlurry.state,
                    CombatCommand.RespondStunningStrike(monkLv5.id, useStunningStrike = true),
                )
            }
            .first {
                it.events.any { ev -> ev.narrative.contains("resists Stunning Strike") }
            }
        assertTrue(grazedRes.events.any { it.roll?.advantageState == AdvantageState.ADVANTAGE } || grazedRes.state.combatants.getValue(highConFoe.id).effectiveSpeedFt == 15)
    }

    @Test
    fun `auto-ally AI executes clean turns for all four Wave A classes without stalling`() {
        val classes = listOf("srd:class.barbarian", "srd:class.paladin", "srd:class.ranger", "srd:class.monk")
        classes.forEachIndexed { idx, classId ->
            val hero = WaveATestFixtures.makeHero("ally_$idx", classId, level = 5).copy(autoAlly = true)
            val foe = Combatant(
                id = "e1",
                name = "Test Fiend",
                faction = Faction.ENEMY,
                zone = Zone.ENGAGED,
                currentHp = 80,
                maxHp = 80,
                ac = 10,
                abilities = mapOf(Ability.STR to 12, Ability.DEX to 10, Ability.CON to 12, Ability.INT to 10, Ability.WIS to 10, Ability.CHA to 10),
                monsterId = "srd:monster.test_fiend",
            )
            val state = WaveATestFixtures.combatState(hero, listOf(foe))
            val res = ZoneCombatEngine(pack, DiceRoller(seed = 30L + idx)).executeAllyTurn(state)
            assertNull("Rejected for $classId: ${res.rejectedReason}", res.rejectedReason)
            assertNull("Stalled prompt for $classId: ${res.state.pendingPrompt}", res.state.pendingPrompt)
            assertTrue("Expected damage or combat events for $classId", res.events.isNotEmpty())
            assertEquals("Expected turn to advance for $classId", foe.id, res.state.activeActorId)
        }
    }
}
