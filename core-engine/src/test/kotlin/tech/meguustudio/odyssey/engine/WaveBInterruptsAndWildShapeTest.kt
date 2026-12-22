package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.combat.*
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.rules.*

class WaveBInterruptsAndWildShapeTest {

    private val pack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")

    @Test
    fun `Lore Bard Cutting Words interrupt triggers on enemy hit and spends BI and reaction`() {
        var bard = CharacterBuilder.createCustom(
            name = "Lyra",
            classId = "srd:class.bard",
            speciesId = "srd:species.human",
            backgroundId = "srd:background.acolyte",
            baseAbilities = mapOf(Ability.STR to 8, Ability.DEX to 14, Ability.CON to 13, Ability.INT to 12, Ability.WIS to 10, Ability.CHA to 15),
            backgroundBonuses = mapOf(Ability.CHA to 2, Ability.WIS to 1),
            pack = pack,
            instanceId = "hero_bard",
        )
        repeat(2) { bard = bard.levelUp(pack) }
        val ally = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack).copy(autoAlly = false)

        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 2024L))
        var state = engine.startCombat(listOf(bard, ally), listOf("srd:monster.ogre")).state
        val ogreId = state.enemies.first().id
        state = state.copy(
            turnOrder = listOf(ogreId, ally.id, bard.id),
            turnIndex = 0,
            combatants = state.combatants + (
                ogreId to state.combatants.getValue(ogreId).copy(zone = Zone.ENGAGED)
                ) + (
                bard.id to state.combatants.getValue(bard.id).copy(ac = 10, sheet = bard.copy(heroicInspiration = false))
                ) + (
                ally.id to state.combatants.getValue(ally.id).copy(ac = 10, sheet = ally.copy(heroicInspiration = false))
                ),
        )

        var sawPrompt = false
        for (attempt in 1..20) {
            val testEngine = ZoneCombatEngine(pack, DiceRoller(seed = attempt.toLong()))
            val res = testEngine.executeEnemyTurn(state)
            if (res.state.pendingPrompt is InterruptPrompt.CuttingWordsPrompt) {
                sawPrompt = true
                val cw = res.state.pendingPrompt as InterruptPrompt.CuttingWordsPrompt
                val beforeBi = res.state.combatants.getValue(cw.bardId).sheet!!.bardicInspirationRemaining
                val resolved = testEngine.execute(
                    res.state,
                    CombatCommand.RespondCuttingWords(cw.bardId, useCuttingWords = true, reduceDamage = true),
                )
                assertNull(resolved.rejectedReason)
                assertNull(resolved.state.pendingPrompt)
                val afterBard = resolved.state.combatants.getValue(cw.bardId)
                assertEquals(beforeBi - 1, afterBard.sheet!!.bardicInspirationRemaining)
                assertFalse(afterBard.economy.reactionAvailable)
                assertTrue(resolved.events.any { it.narrative.contains("Cutting Words") })
                break
            }
        }
        assertTrue("Expected CuttingWordsPrompt to trigger when enemy hits party member", sawPrompt)
    }

    @Test
    fun `Bardic Inspiration prompt triggers on missed weapon attack and consumes die`() {
        var fighter = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack).copy(heroicInspiration = false)
        var sawPrompt = false
        for (seed in 1L..30L) {
            val engine = ZoneCombatEngine(pack, DiceRoller(seed))
            var state = engine.startCombat(listOf(fighter), listOf("srd:monster.knight")).state
            val knightId = state.enemies.first().id
            state = state.copy(
                turnOrder = listOf(fighter.id, knightId),
                turnIndex = 0,
                combatants = state.combatants + (
                    fighter.id to state.combatants.getValue(fighter.id).copy(bardicInspirationDie = "1d8")
                    ) + (
                    knightId to state.combatants.getValue(knightId).copy(zone = Zone.ENGAGED)
                    ),
            )
            val res = engine.execute(state, CombatCommand.WeaponAttack(fighter.id, knightId, "srd:weapon.longsword"))
            if (res.state.pendingPrompt is InterruptPrompt.BardicInspirationPrompt) {
                sawPrompt = true
                val resolved = engine.execute(res.state, CombatCommand.RespondBardicInspiration(fighter.id, useInspiration = true))
                assertNull(resolved.rejectedReason)
                assertNull(resolved.state.pendingPrompt)
                assertNull(resolved.state.combatants.getValue(fighter.id).bardicInspirationDie)
                assertTrue(resolved.events.any { it.narrative.contains("Bardic Inspiration") })
                break
            }
        }
        assertTrue("Expected BardicInspirationPrompt on missed attack", sawPrompt)
    }

    @Test
    fun `Wild Shape enforces CR limit, keeps mental stats and Concentration, absorbs Temp HP overflow, blocks spells, and reverts cleanly`() {
        var druid = CharacterBuilder.createCustom(
            name = "Bramble",
            classId = "srd:class.druid",
            speciesId = "srd:species.dwarf",
            backgroundId = "srd:background.acolyte",
            baseAbilities = mapOf(Ability.STR to 10, Ability.DEX to 12, Ability.CON to 14, Ability.INT to 12, Ability.WIS to 15, Ability.CHA to 8),
            backgroundBonuses = mapOf(Ability.WIS to 2, Ability.INT to 1),
            pack = pack,
            instanceId = "hero_druid",
            startingPreparedSpellIds = setOf("srd:spell.entangle", "srd:spell.starry_wisp"),
        )
        repeat(2) { druid = druid.levelUp(pack) }

        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 88L))
        var state = engine.startCombat(listOf(druid), listOf("srd:monster.goblin_warrior")).state
        val goblinId = state.enemies.first().id
        state = state.copy(
            turnOrder = listOf(druid.id, goblinId),
            turnIndex = 0,
            combatants = state.combatants + (goblinId to state.combatants.getValue(goblinId).copy(zone = Zone.ENGAGED)),
        )

        val tooStrong = engine.execute(state, CombatCommand.WildShape(druid.id, "srd:monster.black_bear"))
        assertNotNull("CR 1/2 beast must be rejected at Druid Lv 3", tooStrong.rejectedReason)

        val castConc = engine.execute(state, CombatCommand.CastSpell(druid.id, "srd:spell.entangle", slotLevel = 1, targetId = goblinId))
        assertNull(castConc.rejectedReason)
        assertEquals("srd:spell.entangle", castConc.state.combatants.getValue(druid.id).concentration?.spellId)

        val originalAc = castConc.state.combatants.getValue(druid.id).ac
        val originalWis = castConc.state.combatants.getValue(druid.id).abilities[Ability.WIS]
        val shifted = engine.execute(castConc.state, CombatCommand.WildShape(druid.id, "srd:monster.wolf"))
        assertNull(shifted.rejectedReason)
        val wolfDruid = shifted.state.combatants.getValue(druid.id)
        assertEquals("srd:monster.wolf", wolfDruid.activeWildShapeBeastId)
        assertEquals(3, wolfDruid.tempHp)
        assertEquals(12, wolfDruid.ac)
        assertEquals(14, wolfDruid.abilities[Ability.STR])
        assertEquals(originalWis, wolfDruid.abilities[Ability.WIS])
        assertEquals("srd:spell.entangle", wolfDruid.concentration?.spellId)

        val blockedSpell = engine.execute(shifted.state, CombatCommand.CastSpell(druid.id, "srd:spell.starry_wisp", targetId = goblinId))
        assertNotNull("Cannot cast spells while in Wild Shape", blockedSpell.rejectedReason)

        val nextTurnState = shifted.state.copy(
            combatants = shifted.state.combatants + (druid.id to shifted.state.combatants.getValue(druid.id).copy(economy = TurnEconomy())),
        )
        val bite = engine.execute(nextTurnState, CombatCommand.BeastAttack(druid.id, goblinId))
        assertNull(bite.rejectedReason)
        assertTrue(bite.events.any { it.narrative.contains("Wolf") })

        val (damagedState, _) = engine.applyDamageInState(bite.state, druid.id, 6, DamageType.SLASHING, "Test Hit")
        val afterOverflow = damagedState.combatants.getValue(druid.id)
        assertEquals(0, afterOverflow.tempHp)
        assertEquals(wolfDruid.currentHp - 3, afterOverflow.currentHp)

        val revertState = bite.state.copy(
            combatants = bite.state.combatants + (druid.id to bite.state.combatants.getValue(druid.id).copy(economy = TurnEconomy())),
        )
        val reverted = engine.execute(revertState, CombatCommand.RevertWildShape(druid.id))
        assertNull(reverted.rejectedReason)
        assertNull(reverted.state.combatants.getValue(druid.id).activeWildShapeBeastId)
        assertEquals(originalAc, reverted.state.combatants.getValue(druid.id).ac)

        val (incapState, _) = engine.applyDamageInState(shifted.state, druid.id, 999, DamageType.BLUDGEONING, "Massive Hit")
        assertNull("Dropping to 0 HP must auto-revert Wild Shape", incapState.combatants.getValue(druid.id).activeWildShapeBeastId)
        assertEquals(originalAc, incapState.combatants.getValue(druid.id).ac)

        val druid4 = druid.levelUp(pack)
        val bearState = engine.startCombat(listOf(druid4), listOf("srd:monster.goblin_warrior")).state
        val bearShift = engine.execute(
            bearState.copy(turnOrder = listOf(druid4.id, bearState.enemies.first().id), turnIndex = 0),
            CombatCommand.WildShape(druid4.id, "srd:monster.black_bear"),
        )
        assertNull("CR 1/2 Black Bear must be allowed at Druid Lv 4", bearShift.rejectedReason)
        assertEquals(4, bearShift.state.combatants.getValue(druid4.id).tempHp)

        val spentShape = druid4.copy(wildShapeUsesRemaining = 0)
        assertEquals(1, spentShape.shortRest(0, DiceRoller(1L), pack).wildShapeUsesRemaining)
    }
}
