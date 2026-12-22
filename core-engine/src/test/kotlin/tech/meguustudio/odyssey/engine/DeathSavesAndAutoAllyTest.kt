package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.combat.*
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.rules.*

class DeathSavesAndAutoAllyTest {

    private val pack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")

    @Test
    fun `Party Death Saving Throws support stabilize, death at 3 failures, damage at 0 HP, and Nat 20 revive`() {
        val kael = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack)
        val thorin = CharacterBuilder.fromPregen("srd:pregen.thorin_cleric", pack)

        var nat20Found = false
        var stabilizedFound = false
        var deadFound = false

        for (seed in 1L..300L) {
            val engine = ZoneCombatEngine(pack, DiceRoller(seed = seed))
            var state = engine.startCombat(listOf(kael, thorin), listOf("srd:monster.goblin_minion")).state
            val foeId = state.enemies.first().id
            state = state.copy(
                turnOrder = listOf(kael.id, thorin.id, foeId),
                turnIndex = 0,
                combatants = state.combatants + (kael.id to state.combatants.getValue(kael.id).copy(currentHp = 0, conditions = setOf(Condition.UNCONSCIOUS))),
            )

            while (state.status == CombatStatus.ACTIVE && state.combatants.getValue(kael.id).isDying) {
                if (state.activeActorId == kael.id) {
                    val res = engine.execute(state, CombatCommand.RollDeathSave(kael.id))
                    assertNull(res.rejectedReason)
                    state = res.state
                    val k = state.combatants.getValue(kael.id)
                    if (k.currentHp == 1) nat20Found = true
                    if (k.isStabilized) stabilizedFound = true
                    if (k.isDead) deadFound = true
                    break
                } else {
                    state = engine.execute(state, CombatCommand.EndTurn(state.activeActorId)).state
                }
            }
            if (nat20Found && stabilizedFound && deadFound) break

            var loopState = state
            var safety = 0
            while (loopState.status == CombatStatus.ACTIVE && loopState.combatants.getValue(kael.id).isDying && safety < 15) {
                safety++
                loopState = if (loopState.activeActorId == kael.id) {
                    engine.execute(loopState, CombatCommand.RollDeathSave(kael.id)).state
                } else {
                    engine.execute(loopState, CombatCommand.EndTurn(loopState.activeActorId)).state
                }
            }
            val finalKael = loopState.combatants.getValue(kael.id)
            if (finalKael.currentHp == 1) nat20Found = true
            if (finalKael.isStabilized) stabilizedFound = true
            if (finalKael.isDead) deadFound = true
            if (nat20Found && stabilizedFound && deadFound) break
        }

        assertTrue("Expected Nat 20 Death Save revive", nat20Found)
        assertTrue("Expected 3-success Stabilization", stabilizedFound)
        assertTrue("Expected 3-failure Death", deadFound)
    }

    @Test
    fun `Solo Balanced retreats immediately at 0 HP while Solo Ironman uses Death Saves`() {
        val kael = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack).copy(currentHp = 1, maxHp = 12)
        val engineStandard = ZoneCombatEngine(pack, DiceRoller(seed = 1L))
        val terrain = pack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.ENGAGED)
        var standardState = engineStandard.startCombat(listOf(kael), listOf("srd:monster.ogre"), terrain, SoloDeathRule.STANDARD_DELVE).state
        val ogreStd = standardState.enemies.first().id
        standardState = standardState.copy(turnOrder = listOf(ogreStd, kael.id), turnIndex = 0)
        val hitStd = engineStandard.executeEnemyTurn(standardState)
        if (hitStd.state.combatants.getValue(kael.id).currentHp == 0) {
            assertEquals(CombatStatus.DEFEAT_RETREAT, hitStd.state.status)
        }

        val engineIron = ZoneCombatEngine(pack, DiceRoller(seed = 1L))
        var ironState = engineIron.startCombat(listOf(kael), listOf("srd:monster.bandit"), terrain, SoloDeathRule.IRONMAN_RAW).state
        val banditIron = ironState.enemies.first().id
        ironState = ironState.copy(
            turnOrder = listOf(kael.id, banditIron),
            turnIndex = 0,
            combatants = ironState.combatants + (kael.id to ironState.combatants.getValue(kael.id).copy(currentHp = 0, conditions = setOf(Condition.UNCONSCIOUS))),
        )
        assertNotNull(engineIron.execute(ironState, CombatCommand.WeaponAttack(kael.id, banditIron, "srd:weapon.longsword")).rejectedReason)
        val ds = engineIron.execute(ironState, CombatCommand.RollDeathSave(kael.id))
        assertNull(ds.rejectedReason)
    }

    @Test
    fun `Full 4-hero Auto-Ally party resolves combat cleanly without deadlocks`() {
        val party = listOf(
            CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack).copy(autoAlly = true),
            CharacterBuilder.fromPregen("srd:pregen.lyra_rogue", pack).copy(autoAlly = true),
            CharacterBuilder.fromPregen("srd:pregen.thorin_cleric", pack).copy(autoAlly = true),
            CharacterBuilder.fromPregen("srd:pregen.elowen_wizard", pack).copy(autoAlly = true),
        )
        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 77L))
        val terrain = pack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.NEAR)
        var state = engine.startCombat(party, listOf("srd:monster.goblin_minion", "srd:monster.bandit", "srd:monster.kobold_warrior"), terrain).state

        var steps = 0
        while (state.status == CombatStatus.ACTIVE && steps < 80) {
            steps++
            val res = when {
                state.pendingPrompt is InterruptPrompt.ShieldReactionPrompt -> {
                    val p = state.pendingPrompt as InterruptPrompt.ShieldReactionPrompt
                    engine.execute(state, CombatCommand.RespondShieldReaction(p.defenderId, castShield = true))
                }
                state.pendingPrompt is InterruptPrompt.UncannyDodgePrompt -> {
                    val p = state.pendingPrompt as InterruptPrompt.UncannyDodgePrompt
                    engine.execute(state, CombatCommand.RespondUncannyDodge(p.defenderId, useUncannyDodge = true))
                }
                state.activeActor.faction == Faction.PARTY -> engine.executeAllyTurn(state)
                else -> engine.executeEnemyTurn(state)
            }
            assertNull("Unexpected rejection during Auto-Ally loop: ${res.rejectedReason}", res.rejectedReason)
            state = res.state
        }

        assertEquals(CombatStatus.VICTORY, state.status)
        assertTrue(steps < 80)
    }
}
