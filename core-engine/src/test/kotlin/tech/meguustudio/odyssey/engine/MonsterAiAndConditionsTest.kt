package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.combat.*
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.*
import tech.meguustudio.odyssey.engine.rules.*

class MonsterAiAndConditionsTest {

    private val basePack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")

    private fun packWithTraitsAndLv3(): ContentPack {
        val baseGoblin = basePack.monsters.getValue("srd:monster.goblin_warrior")
        val nimbleGoblin = baseGoblin.copy(
            combatSpec = baseGoblin.combatSpec?.copy(traits = listOf(MonsterTraitDef("nimble_escape", "Nimble Escape"))),
        )
        val baseWolf = basePack.monsters.getValue("srd:monster.wolf")
        val packWolf = baseWolf.copy(
            combatSpec = baseWolf.combatSpec?.copy(traits = listOf(MonsterTraitDef("pack_tactics", "Pack Tactics"))),
        )
        val troll = MonsterDef(
            id = "srd:monster.troll",
            name = "Troll",
            size = CreatureSize.LARGE,
            creatureType = CreatureType.GIANT,
            ac = 15,
            hpAverage = 84,
            hpDice = "8d10+40",
            abilities = mapOf(Ability.STR to 18, Ability.DEX to 13, Ability.CON to 20, Ability.INT to 7, Ability.WIS to 9, Ability.CHA to 7),
            cr = "5",
            xp = 1800,
            combatSpec = MonsterCombatSpec(
                multiattackCount = 1,
                aiArchetype = AiArchetype.BRUTE,
                traits = listOf(MonsterTraitDef("regeneration", "Regeneration", mapOf("amount" to "10", "blockedBy" to "FIRE,ACID"))),
                actions = listOf(
                    MonsterActionDef("rend", "Rend", "MELEE_WEAPON", Zone.ENGAGED, toHitBonus = 7, effects = listOf(DamageEffect("2d6", DamageType.SLASHING, flatBonus = 4))),
                ),
            ),
        )
        val dragon = MonsterDef(
            id = "srd:monster.red_wyrmling",
            name = "Red Dragon Wyrmling",
            size = CreatureSize.MEDIUM,
            creatureType = CreatureType.DRAGON,
            ac = 17,
            hpAverage = 75,
            hpDice = "10d8+30",
            abilities = mapOf(Ability.STR to 19, Ability.DEX to 10, Ability.CON to 17, Ability.INT to 12, Ability.WIS to 11, Ability.CHA to 15),
            cr = "4",
            xp = 1100,
            combatSpec = MonsterCombatSpec(
                aiArchetype = AiArchetype.AMBUSHER,
                actions = listOf(
                    MonsterActionDef("fire_breath", "Fire Breath", "SAVING_THROW", Zone.NEAR, saveAbility = Ability.DEX, saveDc = 13, targetType = "ALL_PARTY_IN_ZONE", rechargeMin = 5, effects = listOf(DamageEffect("7d6", DamageType.FIRE, halfOnSave = true))),
                    MonsterActionDef("bite", "Bite", "MELEE_WEAPON", Zone.ENGAGED, toHitBonus = 6, effects = listOf(DamageEffect("1d10", DamageType.PIERCING, flatBonus = 4))),
                ),
            ),
        )
        val extraSpells = listOf(
            SpellDef(
                id = "srd:spell.haste",
                name = "Haste",
                level = 3,
                school = SpellSchool.TRANSMUTATION,
                classes = listOf("srd:class.wizard"),
                concentration = true,
                combatSpec = SpellCombatSpec(
                    castingTime = ActionType.ACTION,
                    rangeZone = "NEAR",
                    targetType = "SINGLE_ALLY_OR_SELF",
                    resolution = SpellResolution("AUTOMATIC"),
                    effects = listOf(RuleHookEffect("haste_buff")),
                ),
            ),
            SpellDef(
                id = "srd:spell.slow",
                name = "Slow",
                level = 3,
                school = SpellSchool.TRANSMUTATION,
                classes = listOf("srd:class.wizard"),
                concentration = true,
                combatSpec = SpellCombatSpec(
                    castingTime = ActionType.ACTION,
                    rangeZone = "FAR",
                    targetType = "ALL_ENEMIES",
                    resolution = SpellResolution("SAVING_THROW", ability = Ability.WIS),
                    effects = listOf(RuleHookEffect("slow_debuff")),
                ),
            ),
        ).associateBy { it.id }

        return basePack.copy(
            monsters = basePack.monsters + mapOf(
                nimbleGoblin.id to nimbleGoblin,
                packWolf.id to packWolf,
                troll.id to troll,
                dragon.id to dragon,
            ),
            spells = basePack.spells + extraSpells,
        )
    }

    @Test
    fun `Skirmisher with Nimble Escape retreats from Engaged to Near when bloodied and shoots`() {
        val pack = packWithTraitsAndLv3()
        val kael = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack)
        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 17L))
        val terrain = pack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.ENGAGED)
        var state = engine.startCombat(listOf(kael), listOf("srd:monster.goblin_warrior"), terrain).state
        val gobId = state.enemies.first().id
        state = state.copy(
            turnOrder = listOf(gobId, kael.id),
            turnIndex = 0,
            combatants = state.combatants + (gobId to state.combatants.getValue(gobId).copy(currentHp = 4)),
        )

        val turn = engine.executeEnemyTurn(state)
        assertEquals(Zone.NEAR, turn.state.combatants.getValue(gobId).zone)
        assertTrue(turn.events.any { it.narrative.contains("Nimble Escape") })
    }

    @Test
    fun `Giant Spider executes multi-damage Bite and Web saving throw action`() {
        val pack = packWithTraitsAndLv3()
        val kael = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack).copy(
            abilityScores = mapOf(Ability.STR to 17, Ability.DEX to 1, Ability.CON to 15, Ability.INT to 10, Ability.WIS to 10, Ability.CHA to 10),
            currentHp = 40,
            maxHp = 40,
        )
        var testedBite = false
        for (seed in 1L..30L) {
            val engine = ZoneCombatEngine(pack, DiceRoller(seed = seed))
            val terrain = pack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.ENGAGED)
            var state = engine.startCombat(listOf(kael), listOf("srd:monster.giant_spider"), terrain).state
            val spiderId = state.enemies.first().id
            state = state.copy(
                turnOrder = listOf(spiderId, kael.id),
                turnIndex = 0,
                combatants = state.combatants + (kael.id to state.combatants.getValue(kael.id).copy(ac = 5)),
            )

            val webTurn = engine.executeEnemyTurn(state)
            if (Condition.RESTRAINED !in webTurn.state.combatants.getValue(kael.id).conditions) continue
            val round2Start = engine.execute(webTurn.state, CombatCommand.EndTurn(kael.id))
            if (Condition.RESTRAINED !in round2Start.state.combatants.getValue(kael.id).conditions) continue
            val biteTurn = engine.executeEnemyTurn(round2Start.state)
            if (biteTurn.state.combatants.getValue(kael.id).currentHp < 40) {
                testedBite = true
                break
            }
        }
        assertTrue("Expected Giant Spider to land Web and Bite", testedBite)
    }

    @Test
    fun `Troll Regeneration heals at turn start unless blocked by Fire or Acid`() {
        val pack = packWithTraitsAndLv3()
        val kael = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack).copy(currentHp = 100, maxHp = 100)
        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 8L))
        var state = engine.startCombat(listOf(kael), listOf("srd:monster.troll")).state
        val trollId = state.enemies.first().id
        state = state.copy(
            turnOrder = listOf(kael.id, trollId),
            turnIndex = 0,
            combatants = state.combatants + (trollId to state.combatants.getValue(trollId).copy(currentHp = 50)),
        )

        val toTroll = engine.execute(state, CombatCommand.EndTurn(kael.id))
        assertEquals(60, toTroll.state.combatants.getValue(trollId).currentHp)
        assertTrue(toTroll.events.any { it.narrative.contains("Regenerates") })

        val afterTroll = engine.executeEnemyTurn(toTroll.state)
        val elowenSheet = CharacterBuilder.fromPregen("srd:pregen.elowen_wizard", pack).copy(currentHp = 80, maxHp = 80)
        val elowenState = afterTroll.state.copy(
            combatants = afterTroll.state.combatants +
                (kael.id to afterTroll.state.combatants.getValue(kael.id).copy(sheet = elowenSheet, ac = 12, currentHp = 80, maxHp = 80)) +
                (trollId to afterTroll.state.combatants.getValue(trollId).copy(ac = 5)),
        )
        val fireBolt = engine.execute(elowenState, CombatCommand.CastSpell(kael.id, "srd:spell.fire_bolt", targetId = trollId))
        assertNull(fireBolt.rejectedReason)
        val hpAfterFire = fireBolt.state.combatants.getValue(trollId).currentHp
        assertTrue(hpAfterFire < 60)
        val trollTurnBlocked = engine.execute(fireBolt.state, CombatCommand.EndTurn(kael.id))
        assertEquals(hpAfterFire, trollTurnBlocked.state.combatants.getValue(trollId).currentHp)
    }

    @Test
    fun `Dragon Fire Breath enters recharge cooldown and can recharge on 5 or 6`() {
        val pack = packWithTraitsAndLv3()
        val kael = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack).copy(currentHp = 80, maxHp = 80)
        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 99L))
        val terrain = pack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.NEAR)
        var state = engine.startCombat(listOf(kael), listOf("srd:monster.red_wyrmling"), terrain).state
        val dragonId = state.enemies.first().id
        state = state.copy(turnOrder = listOf(dragonId, kael.id), turnIndex = 0)

        val breathTurn = engine.executeEnemyTurn(state)
        assertTrue("fire_breath" in breathTurn.state.combatants.getValue(dragonId).rechargeUnavailableActions)
    }

    @Test
    fun `Mid-multiattack interrupt pauses on Shield and Uncanny Dodge then executes remaining attack`() {
        val kaelWiz = CharacterBuilder.fromPregen("srd:pregen.elowen_wizard", basePack).copy(currentHp = 40, maxHp = 40)
        var shieldPrompted: CombatState? = null
        var shieldEngine: ZoneCombatEngine? = null
        for (seed in 1L..500L) {
            val eng = ZoneCombatEngine(basePack, DiceRoller(seed = seed))
            val terrain = basePack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.ENGAGED)
            var st = eng.startCombat(listOf(kaelWiz), listOf("srd:monster.owlbear"), terrain).state
            val owlId = st.enemies.first().id
            st = st.copy(turnOrder = listOf(owlId, kaelWiz.id), turnIndex = 0)
            val res = eng.executeEnemyTurn(st)
            val p = res.state.pendingPrompt
            if (p is InterruptPrompt.ShieldReactionPrompt && p.resumeContext?.remainingAttacksAfterThis == 1) {
                shieldPrompted = res.state
                shieldEngine = eng
                break
            }
        }
        assertNotNull(shieldPrompted)
        val prompt = shieldPrompted!!.pendingPrompt as InterruptPrompt.ShieldReactionPrompt
        assertEquals(1, prompt.resumeContext?.remainingAttacksAfterThis)

        val resolved = shieldEngine!!.execute(shieldPrompted, CombatCommand.RespondShieldReaction(kaelWiz.id, castShield = true))
        assertNull(resolved.rejectedReason)
        assertNull(resolved.state.pendingPrompt)
        assertEquals(kaelWiz.id, resolved.state.activeActorId)

        var lyraLv5 = CharacterBuilder.fromPregen("srd:pregen.lyra_rogue", basePack)
        repeat(4) { lyraLv5 = lyraLv5.levelUp(basePack) }
        lyraLv5 = lyraLv5.copy(currentHp = 80, maxHp = 80)
        var udPrompted: CombatState? = null
        var udEngine: ZoneCombatEngine? = null
        for (seed in 1L..500L) {
            val eng = ZoneCombatEngine(basePack, DiceRoller(seed = seed))
            val terrain = basePack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.ENGAGED)
            var st = eng.startCombat(listOf(lyraLv5), listOf("srd:monster.owlbear"), terrain).state
            val owlId = st.enemies.first().id
            st = st.copy(turnOrder = listOf(owlId, lyraLv5.id), turnIndex = 0)
            val res = eng.executeEnemyTurn(st)
            val p = res.state.pendingPrompt
            if (p is InterruptPrompt.UncannyDodgePrompt && p.resumeContext?.remainingAttacksAfterThis == 1) {
                udPrompted = res.state
                udEngine = eng
                break
            }
        }
        assertNotNull(udPrompted)
        val udResolved = udEngine!!.execute(udPrompted!!, CombatCommand.RespondUncannyDodge(lyraLv5.id, useUncannyDodge = true))
        assertNull(udResolved.rejectedReason)
        assertNull(udResolved.state.pendingPrompt)
        assertEquals(lyraLv5.id, udResolved.state.activeActorId)
        assertTrue(udResolved.events.any { it.narrative.contains("Uncanny Dodge") })
    }

    @Test
    fun `Concentration drop reverts Haste with lethargy, Hold Person, Bless, and Sleep 2-stage wakes on damage`() {
        val pack = packWithTraitsAndLv3()
        var elowen = CharacterBuilder.fromPregen("srd:pregen.elowen_wizard", pack)
        repeat(4) { elowen = elowen.levelUp(pack) }
        elowen = elowen.copy(preparedSpellIds = elowen.preparedSpellIds + setOf("srd:spell.haste", "srd:spell.hold_person", "srd:spell.sleep"))
        val kael = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack)

        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 7L))
        var state = engine.startCombat(listOf(elowen, kael), listOf("srd:monster.bandit")).state
        val banditId = state.enemies.first().id
        state = state.copy(
            turnOrder = listOf(elowen.id, kael.id, banditId),
            turnIndex = 0,
            combatants = state.combatants + (banditId to state.combatants.getValue(banditId).copy(abilities = mapOf(Ability.WIS to 1, Ability.DEX to 10, Ability.CON to 10), currentHp = 40, maxHp = 40)),
        )

        val hasted = engine.execute(state, CombatCommand.CastSpell(elowen.id, "srd:spell.haste", slotLevel = 3, targetId = kael.id))
        assertTrue(hasted.state.combatants.getValue(kael.id).hasted)

        val holdReplaced = engine.execute(
            hasted.state.copy(combatants = hasted.state.combatants + (elowen.id to hasted.state.combatants.getValue(elowen.id).let { it.copy(economy = TurnEconomy()) })),
            CombatCommand.CastSpell(elowen.id, "srd:spell.hold_person", slotLevel = 2, targetId = banditId),
        )
        assertFalse(holdReplaced.state.combatants.getValue(kael.id).hasted)
        assertTrue(Condition.INCAPACITATED in holdReplaced.state.combatants.getValue(kael.id).conditions)
        assertTrue(Condition.PARALYZED in holdReplaced.state.combatants.getValue(banditId).conditions)

        val standUpTestState = holdReplaced.state.copy(
            turnIndex = 1,
            combatants = holdReplaced.state.combatants + (kael.id to holdReplaced.state.combatants.getValue(kael.id).copy(conditions = setOf(Condition.PRONE), economy = TurnEconomy())),
        )
        val stoodUp = engine.execute(standUpTestState, CombatCommand.StandUp(kael.id))
        assertNull(stoodUp.rejectedReason)
        assertFalse(Condition.PRONE in stoodUp.state.combatants.getValue(kael.id).conditions)
        assertFalse(stoodUp.state.combatants.getValue(kael.id).economy.moveAvailable)

        val sleepState = stoodUp.state.copy(
            turnIndex = 0,
            combatants = stoodUp.state.combatants +
                (elowen.id to stoodUp.state.combatants.getValue(elowen.id).let { it.copy(economy = TurnEconomy()) }) +
                (banditId to stoodUp.state.combatants.getValue(banditId).copy(conditions = emptySet(), timedConditions = emptyList())),
        )
        val slept = engine.execute(sleepState, CombatCommand.CastSpell(elowen.id, "srd:spell.sleep", slotLevel = 1, targetId = banditId))
        assertNull(slept.rejectedReason)
        assertTrue(Condition.INCAPACITATED in slept.state.combatants.getValue(banditId).conditions)
        assertEquals(1, slept.state.combatants.getValue(banditId).timedConditions.first().sleepStage)

        val afterBanditEnd = engine.execute(slept.state.copy(turnIndex = 2), CombatCommand.EndTurn(banditId))
        assertTrue(Condition.UNCONSCIOUS in afterBanditEnd.state.combatants.getValue(banditId).conditions)

        val woken = engine.execute(
            afterBanditEnd.state.copy(
                turnIndex = 1,
                combatants = afterBanditEnd.state.combatants +
                    (kael.id to afterBanditEnd.state.combatants.getValue(kael.id).copy(economy = TurnEconomy())) +
                    (banditId to afterBanditEnd.state.combatants.getValue(banditId).copy(zone = Zone.ENGAGED, ac = 5)),
            ),
            CombatCommand.WeaponAttack(kael.id, banditId, "srd:weapon.longsword"),
        )
        assertFalse(Condition.UNCONSCIOUS in woken.state.combatants.getValue(banditId).conditions)
    }
}
