package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.character.CharacterSheet
import tech.meguustudio.odyssey.engine.character.LevelUpChoices
import tech.meguustudio.odyssey.engine.combat.*
import tech.meguustudio.odyssey.engine.dice.AdvantageState
import tech.meguustudio.odyssey.engine.dice.D20TestKind
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.*
import tech.meguustudio.odyssey.engine.rules.*

class SpeciesAndUnarmedMechanicsTest {

    private val basePack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")
    private val pack: ContentPack = basePack.copy(
        species = basePack.species + listOf(
            SpeciesDef(
                id = "srd:species.dragonborn",
                name = "Dragonborn",
                size = CreatureSize.MEDIUM,
                speedFt = 30,
                darkvisionFt = 60,
            ),
            SpeciesDef(
                id = "srd:species.gnome",
                name = "Gnome",
                size = CreatureSize.SMALL,
                speedFt = 30,
                darkvisionFt = 60,
            ),
            SpeciesDef(
                id = "srd:species.goliath",
                name = "Goliath",
                size = CreatureSize.MEDIUM,
                speedFt = 35,
                darkvisionFt = 0,
            ),
            SpeciesDef(
                id = "srd:species.halfling",
                name = "Halfling",
                size = CreatureSize.SMALL,
                speedFt = 30,
                darkvisionFt = 0,
            ),
            SpeciesDef(
                id = "srd:species.tiefling",
                name = "Tiefling",
                size = CreatureSize.MEDIUM,
                speedFt = 30,
                darkvisionFt = 60,
            ),
        ).associateBy { it.id },
        feats = basePack.feats + (
            "srd:feat.grappler" to FeatDef(
                id = "srd:feat.grappler",
                name = "Grappler",
                category = "GENERAL",
                hookId = "feat_grappler",
            )
        ),
        spells = basePack.spells + listOf(
            SpellDef(
                id = "srd:spell.hellish_rebuke",
                name = "Hellish Rebuke",
                level = 1,
                school = SpellSchool.EVOCATION,
                classes = emptyList(),
                combatSpec = SpellCombatSpec(
                    castingTime = ActionType.REACTION,
                    rangeZone = "FAR",
                    targetType = "SINGLE_ENEMY",
                    resolution = SpellResolution(kind = "SAVING_THROW", ability = Ability.DEX),
                    effects = listOf(DamageEffect(dice = "2d10", damageType = DamageType.FIRE, halfOnSave = true, upcastDicePerSlot = "1d10")),
                ),
            ),
            SpellDef(
                id = "srd:spell.faerie_fire",
                name = "Faerie Fire",
                level = 1,
                school = SpellSchool.EVOCATION,
                classes = emptyList(),
                concentration = true,
                combatSpec = SpellCombatSpec(
                    castingTime = ActionType.ACTION,
                    rangeZone = "FAR",
                    targetType = "ALL_ENEMIES_IN_ZONE",
                    resolution = SpellResolution(kind = "SAVING_THROW", ability = Ability.DEX),
                    effects = emptyList(),
                ),
            ),
            SpellDef(
                id = "srd:spell.darkness",
                name = "Darkness",
                level = 2,
                school = SpellSchool.EVOCATION,
                classes = emptyList(),
                concentration = true,
                combatSpec = SpellCombatSpec(
                    castingTime = ActionType.ACTION,
                    rangeZone = "FAR",
                    targetType = "SELF",
                    resolution = SpellResolution(kind = "AUTOMATIC"),
                    effects = emptyList(),
                ),
            ),
            SpellDef(
                id = "srd:spell.speak_with_animals",
                name = "Speak with Animals",
                level = 1,
                school = SpellSchool.DIVINATION,
                classes = emptyList(),
                combatSpec = SpellCombatSpec(
                    castingTime = ActionType.ACTION,
                    rangeZone = "SELF",
                    targetType = "SELF",
                    resolution = SpellResolution(kind = "AUTOMATIC"),
                    effects = emptyList(),
                ),
            ),
        ).associateBy { it.id },
    )

    private fun makeHero(
        id: String,
        speciesId: String,
        classId: String = "srd:class.fighter",
        level: Int = 1,
        lineageId: String? = null,
        spellAbility: Ability? = Ability.CHA,
        baseAbilities: Map<Ability, Int> = mapOf(
            Ability.STR to 16,
            Ability.DEX to 14,
            Ability.CON to 14,
            Ability.INT to 10,
            Ability.WIS to 12,
            Ability.CHA to 14,
        ),
        backgroundId: String = "srd:background.soldier",
    ): CharacterSheet {
        val bg = pack.backgrounds.getValue(backgroundId)
        val bonuses = mapOf(bg.abilityScoreOptions.first() to 1)
        var hero = CharacterBuilder.createCustom(
            name = id,
            classId = classId,
            speciesId = speciesId,
            backgroundId = backgroundId,
            baseAbilities = baseAbilities,
            backgroundBonuses = bonuses,
            pack = pack,
            instanceId = id,
            speciesLineageId = lineageId,
            speciesSpellAbility = spellAbility,
        )
        repeat(level - 1) {
            hero = hero.levelUp(pack)
        }
        return hero
    }

    private fun engagedTerrain(): TerrainPresetDef =
        pack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.ENGAGED, terrainTags = emptyList())

    private fun makeLowSaveGoblin(id: String = "enemy_1_goblin_warrior"): Combatant {
        val mon = pack.monsters.getValue("srd:monster.goblin_warrior")
        return Combatant(
            id = id,
            name = "Goblin",
            faction = Faction.ENEMY,
            zone = Zone.ENGAGED,
            currentHp = 25,
            maxHp = 25,
            ac = 10,
            abilities = mapOf(Ability.STR to 6, Ability.DEX to 6, Ability.CON to 10, Ability.INT to 8, Ability.WIS to 8, Ability.CHA to 8),
            monsterId = mon.id,
            size = CreatureSize.SMALL,
        )
    }

    @Test
    fun `unarmed strike damage, grapple lock, stand up block, escape, release, and shove push work RAW`() {
        var hero = makeHero("brawler", "srd:species.human").copy(
            equippedShield = false,
            offhandWeaponId = null,
            mainWeaponId = null,
        )
        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 1L))
        val target = makeLowSaveGoblin()
        var state = CombatState(
            turnOrder = listOf(hero.id, target.id),
            combatants = mapOf(
                hero.id to Combatant(
                    id = hero.id,
                    name = hero.name,
                    faction = Faction.PARTY,
                    zone = Zone.ENGAGED,
                    currentHp = hero.currentHp,
                    maxHp = hero.maxHp,
                    ac = 16,
                    abilities = hero.abilityScores,
                    sheet = hero,
                ),
                target.id to target,
            ),
        )

        val grappleHit = generateSequence(1L) { it + 1L }
            .map { seed ->
                ZoneCombatEngine(pack, DiceRoller(seed)).execute(
                    state,
                    CombatCommand.UnarmedStrike(hero.id, target.id, mode = UnarmedStrikeMode.GRAPPLE),
                )
            }
            .first { Condition.GRAPPLED in it.state.combatants.getValue(target.id).conditions }

        val grappledTarget = grappleHit.state.combatants.getValue(target.id)
        assertEquals(hero.id, grappledTarget.grappledByActorId)
        assertEquals(hero.unarmedStrikeSaveDc(), grappledTarget.grappleEscapeDc)

        val blockedMove = engine.execute(
            grappleHit.state.copy(turnIndex = 1),
            CombatCommand.MoveZone(target.id, towardEnemy = false),
        )
        assertNotNull(blockedMove.rejectedReason)

        val proneAndGrappled = grappleHit.state.copy(
            turnIndex = 1,
            combatants = grappleHit.state.combatants + (target.id to grappledTarget.copy(conditions = grappledTarget.conditions + Condition.PRONE)),
        )
        val blockedStand = engine.execute(proneAndGrappled, CombatCommand.StandUp(target.id))
        assertNotNull(blockedStand.rejectedReason)

        val escaped = generateSequence(1L) { it + 1L }
            .map { seed ->
                ZoneCombatEngine(pack, DiceRoller(seed)).execute(
                    grappleHit.state.copy(turnIndex = 1),
                    CombatCommand.EscapeGrapple(target.id),
                )
            }
            .first { Condition.GRAPPLED !in it.state.combatants.getValue(target.id).conditions }
        assertNull(escaped.state.combatants.getValue(target.id).grappledByActorId)

        val released = engine.execute(grappleHit.state, CombatCommand.ReleaseGrapple(hero.id, target.id))
        assertNull(released.rejectedReason)
        assertFalse(Condition.GRAPPLED in released.state.combatants.getValue(target.id).conditions)

        val pushed = generateSequence(1L) { it + 1L }
            .map { seed ->
                ZoneCombatEngine(pack, DiceRoller(seed)).execute(
                    grappleHit.state.copy(combatants = grappleHit.state.combatants + (hero.id to grappleHit.state.combatants.getValue(hero.id).copy(economy = TurnEconomy()))),
                    CombatCommand.UnarmedStrike(hero.id, target.id, mode = UnarmedStrikeMode.SHOVE_PUSH),
                )
            }
            .first { it.state.combatants.getValue(target.id).zone == Zone.NEAR }
        assertFalse(Condition.GRAPPLED in pushed.state.combatants.getValue(target.id).conditions)

        val twoHanded = hero.copy(mainWeaponId = "srd:weapon.greatsword", equippedShield = false, offhandWeaponId = null)
        val noHandState = state.copy(combatants = state.combatants + (hero.id to state.combatants.getValue(hero.id).copy(sheet = twoHanded)))
        val rejectedNoHand = engine.execute(noHandState, CombatCommand.UnarmedStrike(hero.id, target.id, mode = UnarmedStrikeMode.GRAPPLE))
        assertNotNull(rejectedNoHand.rejectedReason)
        assertEquals(1, rejectedNoHand.state.combatants.getValue(hero.id).economy.actionsRemaining)

        val hugeFoe = target.copy(size = CreatureSize.HUGE)
        val hugeState = state.copy(combatants = state.combatants + (target.id to hugeFoe))
        val rejectedSize = engine.execute(hugeState, CombatCommand.UnarmedStrike(hero.id, target.id, mode = UnarmedStrikeMode.GRAPPLE))
        assertNotNull(rejectedSize.rejectedReason)
        assertEquals(1, rejectedSize.state.combatants.getValue(hero.id).economy.actionsRemaining)

        val dmgHit = generateSequence(1L) { it + 1L }
            .map { seed ->
                ZoneCombatEngine(pack, DiceRoller(seed)).execute(
                    state,
                    CombatCommand.UnarmedStrike(hero.id, target.id, mode = UnarmedStrikeMode.DAMAGE),
                )
            }
            .first { it.state.combatants.getValue(target.id).currentHp < target.currentHp }
        val expectedDamage = 1 + hero.abilityMod(Ability.STR)
        assertEquals(target.currentHp - expectedDamage, dmgHit.state.combatants.getValue(target.id).currentHp)
    }

    @Test
    fun `grappler feat enforces prereqs, grants +1 STR or DEX, punch-and-grab once per turn, and advantage vs grappled`() {
        val weakHero = makeHero(
            "weak",
            "srd:species.human",
            baseAbilities = mapOf(Ability.STR to 10, Ability.DEX to 10, Ability.CON to 12, Ability.INT to 10, Ability.WIS to 10, Ability.CHA to 10),
        ).levelUp(pack).levelUp(pack)

        val prereqError = runCatching {
            weakHero.levelUp(pack, choices = LevelUpChoices(chosenFeatId = "srd:feat.grappler", chosenFeatAbilityBonus = Ability.STR))
        }.exceptionOrNull()
        assertNotNull(prereqError)

        val lv3Hero = makeHero("grappler_hero", "srd:species.human", level = 3).copy(
            mainWeaponId = null,
            offhandWeaponId = null,
            equippedShield = false,
            heroicInspiration = false,
        )
        val strBefore = lv3Hero.abilityScore(Ability.STR)
        val lv4Hero = lv3Hero.levelUp(
            pack,
            choices = LevelUpChoices(chosenFeatId = "srd:feat.grappler", chosenFeatAbilityBonus = Ability.STR),
        )
        assertEquals(strBefore + 1, lv4Hero.abilityScore(Ability.STR))
        assertTrue("srd:feat.grappler" in lv4Hero.featIds)

        val target = makeLowSaveGoblin()
        val state = CombatState(
            turnOrder = listOf(lv4Hero.id, target.id),
            combatants = mapOf(
                lv4Hero.id to Combatant(
                    id = lv4Hero.id,
                    name = lv4Hero.name,
                    faction = Faction.PARTY,
                    zone = Zone.ENGAGED,
                    currentHp = lv4Hero.currentHp,
                    maxHp = lv4Hero.maxHp,
                    ac = 16,
                    abilities = lv4Hero.abilityScores,
                    sheet = lv4Hero,
                ),
                target.id to target,
            ),
        )

        val punched = generateSequence(1L) { it + 1L }
            .map { seed ->
                ZoneCombatEngine(pack, DiceRoller(seed)).execute(
                    state,
                    CombatCommand.UnarmedStrike(lv4Hero.id, target.id, mode = UnarmedStrikeMode.DAMAGE, punchAndGrab = true),
                )
            }
            .first {
                it.state.combatants.getValue(target.id).currentHp < target.currentHp &&
                    Condition.GRAPPLED in it.state.combatants.getValue(target.id).conditions
            }
        assertTrue(punched.state.combatants.getValue(lv4Hero.id).economy.grapplerPunchAndGrabUsedThisTurn)

        val followUpState = punched.state.copy(
            combatants = punched.state.combatants + (
                lv4Hero.id to punched.state.combatants.getValue(lv4Hero.id).copy(
                    economy = punched.state.combatants.getValue(lv4Hero.id).economy.copy(actionsRemaining = 1),
                )
            ),
        )
        val doubleGrab = ZoneCombatEngine(pack, DiceRoller(1L)).execute(
            followUpState,
            CombatCommand.UnarmedStrike(lv4Hero.id, target.id, mode = UnarmedStrikeMode.DAMAGE, punchAndGrab = true),
        )
        assertNotNull(doubleGrab.rejectedReason)

        val advHit = ZoneCombatEngine(pack, DiceRoller(2L)).execute(
            followUpState,
            CombatCommand.UnarmedStrike(lv4Hero.id, target.id, mode = UnarmedStrikeMode.DAMAGE),
        )
        assertEquals(AdvantageState.ADVANTAGE, advHit.events.first { it.roll != null }.roll!!.advantageState)
    }

    @Test
    fun `dragonborn grants ancestry resistance, breath weapon scaling replacing 1 attack, and Lv5 draconic flight ending on incapacitated`() {
        val dbLv1 = makeHero("rhogar_lv1", "srd:species.dragonborn", level = 1, lineageId = "red")
        val lv1Engine = ZoneCombatEngine(pack, DiceRoller(seed = 5L))
        var lv1State = lv1Engine.startCombat(listOf(dbLv1), listOf("srd:monster.goblin_warrior"), engagedTerrain()).state
        val lv1FoeId = lv1State.enemies.first().id
        lv1State = lv1State.copy(turnOrder = listOf(dbLv1.id, lv1FoeId), turnIndex = 0)
        val lv1Breath = lv1Engine.execute(lv1State, CombatCommand.BreathWeapon(dbLv1.id, shape = "CONE"))
        assertNull(lv1Breath.rejectedReason)
        assertEquals("1d10", lv1Breath.events.first { it.damageRoll != null }.damageRoll!!.expression)

        val dbLv5 = makeHero("rhogar", "srd:species.dragonborn", level = 5, lineageId = "blue")
        assertTrue(DamageType.LIGHTNING in dbLv5.effectiveDamageResistances(pack))
        assertEquals(3, dbLv5.speciesTraitUsesRemaining)
        assertEquals(1, dbLv5.featureUsesRemaining["draconic_flight"])

        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 5L))
        var state = engine.startCombat(listOf(dbLv5), listOf("srd:monster.goblin_warrior"), engagedTerrain()).state
        val foeId = state.enemies.first().id
        state = state.copy(turnOrder = listOf(dbLv5.id, foeId), turnIndex = 0)

        val breath = engine.execute(state, CombatCommand.BreathWeapon(dbLv5.id, shape = "LINE"))
        assertNull(breath.rejectedReason)
        assertEquals(2, breath.state.combatants.getValue(dbLv5.id).sheet!!.speciesTraitUsesRemaining)
        assertEquals(1, breath.state.combatants.getValue(dbLv5.id).economy.attacksRemainingInAction)
        assertEquals("2d10", breath.events.first { it.damageRoll != null }.damageRoll!!.expression)

        val flight = engine.execute(breath.state, CombatCommand.DraconicFlight(dbLv5.id))
        assertNull(flight.rejectedReason)
        assertTrue(flight.state.combatants.getValue(dbLv5.id).speciesFlightActive)

        val holdingState = flight.state.copy(
            combatants = flight.state.combatants + (
                foeId to flight.state.combatants.getValue(foeId).copy(
                    conditions = setOf(Condition.GRAPPLED),
                    grappledByActorId = dbLv5.id,
                    grappleEscapeDc = 12,
                )
            ),
        )
        val paralyzeEvents = mutableListOf<CombatEvent>()
        val paralyzed = engine.applyMonsterOnHitConditions(
            state = holdingState,
            targetId = dbLv5.id,
            conditions = listOf(ApplyConditionEffect(condition = Condition.PARALYZED, durationTurns = 1)),
            actionName = "Paralyzing Touch",
            attackerId = foeId,
            events = paralyzeEvents,
        )
        assertTrue(paralyzed.combatants.getValue(dbLv5.id).currentHp > 0)
        assertFalse(paralyzed.combatants.getValue(dbLv5.id).speciesFlightActive)
        assertFalse(Condition.GRAPPLED in paralyzed.combatants.getValue(foeId).conditions)
        assertNull(paralyzed.combatants.getValue(foeId).grappledByActorId)
    }

    @Test
    fun `gnome has advantage on INT WIS CHA saves and forest gnome casts speak with animals freely`() {
        val gnome = makeHero("boddynock", "srd:species.gnome", lineageId = "forest_gnome")
        assertTrue("srd:spell.speak_with_animals" in gnome.innateSpeciesSpellIds())
        assertEquals(2, gnome.featureUsesRemaining[SpeciesRules.innateSpellUseKey("srd:spell.speak_with_animals")])

        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 9L))
        var state = engine.startCombat(listOf(gnome), listOf("srd:monster.bandit"), engagedTerrain()).state
        val foeId = state.enemies.first().id
        state = state.copy(turnOrder = listOf(gnome.id, foeId), turnIndex = 0)

        val gnomeCombatant = state.combatants.getValue(gnome.id)
        val wisSave = engine.rollCombatantSave(gnomeCombatant, Ability.WIS, 12, "Gnome WIS Save")
        val intSave = engine.rollCombatantSave(gnomeCombatant, Ability.INT, 12, "Gnome INT Save")
        val chaSave = engine.rollCombatantSave(gnomeCombatant, Ability.CHA, 12, "Gnome CHA Save")
        val strSave = engine.rollCombatantSave(gnomeCombatant, Ability.STR, 12, "Gnome STR Save")
        assertEquals(AdvantageState.ADVANTAGE, wisSave.advantageState)
        assertEquals(AdvantageState.ADVANTAGE, intSave.advantageState)
        assertEquals(AdvantageState.ADVANTAGE, chaSave.advantageState)
        assertEquals(AdvantageState.STRAIGHT, strSave.advantageState)

        val cast = engine.execute(state, CombatCommand.CastSpell(gnome.id, "srd:spell.speak_with_animals", slotLevel = 0, targetId = gnome.id))
        assertNull(cast.rejectedReason)
        assertFalse(cast.state.combatants.getValue(gnome.id).economy.slottedSpellCastThisTurn)
        assertEquals(1, cast.state.combatants.getValue(gnome.id).sheet!!.featureUsesRemaining[SpeciesRules.innateSpellUseKey("srd:spell.speak_with_animals")])

        val rockGnome = makeHero("gim", "srd:species.gnome", lineageId = "rock_gnome")
        assertEquals(setOf("srd:spell.mending", "srd:spell.prestidigitation"), rockGnome.innateSpeciesSpellIds())
    }

    @Test
    fun `goliath supports speed 35, powerful build, large form, and all 6 giant ancestry boons`() {
        val goliathBase = makeHero("grog", "srd:species.goliath", level = 5, lineageId = "clouds_jaunt")
        assertEquals(35, goliathBase.effectiveSpeedFt(pack))
        assertEquals(1, goliathBase.largeFormUsesRemaining)

        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 11L))
        var state = engine.startCombat(listOf(goliathBase), listOf("srd:monster.goblin_warrior"), engagedTerrain()).state
        val foeId = state.enemies.first().id
        state = state.copy(
            turnOrder = listOf(goliathBase.id, foeId),
            turnIndex = 0,
            combatants = state.combatants + (
                goliathBase.id to state.combatants.getValue(goliathBase.id).copy(
                    conditions = setOf(Condition.GRAPPLED),
                    grappledByActorId = foeId,
                    grappleEscapeDc = 12,
                )
            ),
        )

        val escaped = engine.execute(state, CombatCommand.EscapeGrapple(goliathBase.id))
        assertEquals(AdvantageState.ADVANTAGE, escaped.events.first().roll!!.advantageState)

        val cloud = engine.execute(state, CombatCommand.CloudsJaunt(goliathBase.id, towardEnemy = false))
        assertNull(cloud.rejectedReason)
        assertEquals(Zone.NEAR, cloud.state.combatants.getValue(foeId).zone)
        assertFalse(Condition.GRAPPLED in cloud.state.combatants.getValue(goliathBase.id).conditions)

        val large = engine.execute(cloud.state.copy(combatants = cloud.state.combatants + (goliathBase.id to cloud.state.combatants.getValue(goliathBase.id).copy(economy = TurnEconomy()))), CombatCommand.LargeForm(goliathBase.id))
        assertNull(large.rejectedReason)
        assertEquals(CreatureSize.LARGE, large.state.combatants.getValue(goliathBase.id).effectiveSize)
        assertEquals(45, large.state.combatants.getValue(goliathBase.id).effectiveSpeedFt)

        listOf("fires_burn", "frosts_chill", "hills_tumble").forEach { lineage ->
            val hero = makeHero("g_$lineage", "srd:species.goliath", lineageId = lineage)
            val s0 = engine.startCombat(listOf(hero), listOf("srd:monster.bandit"), engagedTerrain()).state
            val eId = s0.enemies.first().id
            val s1 = s0.copy(turnOrder = listOf(hero.id, eId), turnIndex = 0)
            val hit = generateSequence(1L) { it + 1L }
                .map { seed ->
                    ZoneCombatEngine(pack, DiceRoller(seed)).execute(
                        s1,
                        CombatCommand.WeaponAttack(hero.id, eId, hero.mainWeaponId!!, useGiantAncestry = true),
                    )
                }
                .first { it.state.combatants.getValue(hero.id).sheet!!.speciesTraitUsesRemaining < hero.speciesTraitUsesRemaining }
            val foeAfter = hit.state.combatants.getValue(eId)
            when (lineage) {
                "frosts_chill" -> assertTrue(foeAfter.slowed)
                "hills_tumble" -> assertTrue(Condition.PRONE in foeAfter.conditions)
                "fires_burn" -> assertTrue(hit.events.any { it.narrative.contains("Fire's Burn") })
            }
        }

        val stoneHero = makeHero("stone", "srd:species.goliath", level = 5, lineageId = "stones_endurance")
        val stoneRes = generateSequence(1L) { it + 1L }
            .map { seed ->
                val eng = ZoneCombatEngine(pack, DiceRoller(seed))
                val s0 = eng.startCombat(listOf(stoneHero), listOf("srd:monster.knight"), engagedTerrain()).state
                val eId = s0.enemies.first().id
                eng.executeEnemyTurn(s0.copy(turnOrder = listOf(eId, stoneHero.id), turnIndex = 0))
            }
            .first { it.state.pendingPrompt is InterruptPrompt.StonesEndurancePrompt }
        val stoneDone = engine.execute(stoneRes.state, CombatCommand.RespondStonesEndurance(stoneHero.id, useStonesEndurance = true))
        assertNull(stoneDone.rejectedReason)
        assertTrue(stoneDone.events.any { it.narrative.contains("Stone's Endurance") })
        assertNull(stoneDone.state.pendingPrompt)
        assertEquals(CombatStatus.ACTIVE, stoneDone.state.status)
        assertEquals(stoneHero.id, stoneDone.state.activeActorId)

        val stormHero = makeHero("storm", "srd:species.goliath", level = 5, lineageId = "storms_thunder")
        val stormRes = generateSequence(1L) { it + 1L }
            .map { seed ->
                val eng = ZoneCombatEngine(pack, DiceRoller(seed))
                val s0 = eng.startCombat(listOf(stormHero), listOf("srd:monster.knight"), engagedTerrain()).state
                val eId = s0.enemies.first().id
                eng.executeEnemyTurn(s0.copy(turnOrder = listOf(eId, stormHero.id), turnIndex = 0))
            }
            .first { it.state.pendingPrompt is InterruptPrompt.StormsThunderPrompt }
        val stormEnemyId = (stormRes.state.pendingPrompt as InterruptPrompt.StormsThunderPrompt).attackerId
        val enemyHpBefore = stormRes.state.combatants.getValue(stormEnemyId).currentHp
        val stormDone = engine.execute(stormRes.state, CombatCommand.RespondStormsThunder(stormHero.id, useStormsThunder = true))
        assertNull(stormDone.rejectedReason)
        assertTrue(stormDone.state.combatants.getValue(stormEnemyId).currentHp < enemyHpBefore)
        assertNull(stormDone.state.pendingPrompt)
        assertEquals(CombatStatus.ACTIVE, stormDone.state.status)
        assertEquals(stormHero.id, stormDone.state.activeActorId)
    }

    @Test
    fun `halfling brave gives advantage vs frightened, luck rerolls natural 1 with math log, and naturally stealthy triggers behind medium ally`() {
        val halfling = makeHero("milo", "srd:species.halfling")
        val human = makeHero("ally", "srd:species.human")
        val luckSeed = generateSequence(1L) { it + 1L }.first { seed ->
            DiceRoller(seed).rollDie(20) == 1
        }
        val roll = DiceRoller(luckSeed).rollD20Test(
            label = "Halfling Attack",
            kind = D20TestKind.ATTACK_ROLL,
            modifier = 5,
            targetNumber = 12,
            halflingLuck = true,
        )
        assertTrue(roll.rerolledWithHalflingLuck)
        assertEquals(1, roll.rawRolls.first())
        assertTrue(roll.formatMath().contains("[Halfling Luck]"))

        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 4L))
        var state = engine.startCombat(listOf(halfling, human), listOf("srd:monster.bandit"), engagedTerrain()).state
        val frightenedSave = engine.rollCombatantSave(
            state.combatants.getValue(halfling.id),
            Ability.WIS,
            13,
            "Brave Save",
            saveAgainstCondition = Condition.FRIGHTENED,
        )
        assertEquals(AdvantageState.ADVANTAGE, frightenedSave.advantageState)
        assertTrue(hasNaturallyStealthyCover(state, state.combatants.getValue(halfling.id)))

        state = state.copy(turnOrder = listOf(halfling.id, human.id, state.enemies.first().id), turnIndex = 0)
        val hide = engine.execute(state, CombatCommand.Hide(halfling.id))
        assertNull(hide.rejectedReason)
        assertTrue(hide.events.first().narrative.contains("Naturally Stealthy"))
    }

    @Test
    fun `tiefling and elf lineages apply resistances, darkvision, speed, fey ancestry, free innate spells, and hellish rebuke reaction`() {
        val drow = makeHero("drizzt_lite", "srd:species.elf", level = 5, lineageId = "drow")
        assertEquals(120, drow.effectiveDarkvisionFt(pack))
        assertTrue("srd:spell.faerie_fire" in drow.innateSpeciesSpellIds())
        assertTrue("srd:spell.darkness" in drow.innateSpeciesSpellIds())

        val woodElf = makeHero("legolas_lite", "srd:species.elf", level = 3, lineageId = "wood_elf")
        assertEquals(35, woodElf.effectiveSpeedFt(pack))

        val tiefling = makeHero("karlach_lite", "srd:species.tiefling", level = 5, lineageId = "infernal")
        assertTrue(DamageType.FIRE in tiefling.effectiveDamageResistances(pack))
        assertTrue("srd:spell.hellish_rebuke" in tiefling.innateSpeciesSpellIds())
        assertTrue(DamageType.POISON in makeHero("aby", "srd:species.tiefling", lineageId = "abyssal").effectiveDamageResistances(pack))
        assertTrue(DamageType.NECROTIC in makeHero("cht", "srd:species.tiefling", lineageId = "chthonic").effectiveDamageResistances(pack))

        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 21L))
        val drowState = engine.startCombat(listOf(drow), listOf("srd:monster.bandit"), engagedTerrain()).state
        val charmedSave = engine.rollCombatantSave(
            drowState.combatants.getValue(drow.id),
            Ability.WIS,
            13,
            "Fey Ancestry Save",
            saveAgainstCondition = Condition.CHARMED,
        )
        assertEquals(AdvantageState.ADVANTAGE, charmedSave.advantageState)

        val drowTurn = drowState.copy(turnOrder = listOf(drow.id, drowState.enemies.first().id), turnIndex = 0)
        val freeCast = engine.execute(drowTurn, CombatCommand.CastSpell(drow.id, "srd:spell.darkness", slotLevel = 0, targetId = drow.id))
        assertNull(freeCast.rejectedReason)
        assertFalse(freeCast.state.combatants.getValue(drow.id).economy.slottedSpellCastThisTurn)

        val rebukeRes = generateSequence(1L) { it + 1L }
            .map { seed ->
                val eng = ZoneCombatEngine(pack, DiceRoller(seed))
                val s0 = eng.startCombat(listOf(tiefling), listOf("srd:monster.knight"), engagedTerrain()).state
                val eId = s0.enemies.first().id
                eng.executeEnemyTurn(s0.copy(turnOrder = listOf(eId, tiefling.id), turnIndex = 0))
            }
            .first { it.state.pendingPrompt is InterruptPrompt.HellishRebukePrompt }

        val attackerId = (rebukeRes.state.pendingPrompt as InterruptPrompt.HellishRebukePrompt).attackerId
        val attackerHpBefore = rebukeRes.state.combatants.getValue(attackerId).currentHp
        val rebukeDone = engine.execute(rebukeRes.state, CombatCommand.RespondHellishRebuke(tiefling.id, castHellishRebuke = true, slotLevel = 0))
        assertNull(rebukeDone.rejectedReason)
        assertTrue(rebukeDone.state.combatants.getValue(attackerId).currentHp < attackerHpBefore)
        assertEquals(0, rebukeDone.state.combatants.getValue(tiefling.id).sheet!!.featureUsesRemaining[SpeciesRules.innateSpellUseKey("srd:spell.hellish_rebuke")])
        assertNull(rebukeDone.state.pendingPrompt)
        assertEquals(tiefling.id, rebukeDone.state.activeActorId)
    }
}
