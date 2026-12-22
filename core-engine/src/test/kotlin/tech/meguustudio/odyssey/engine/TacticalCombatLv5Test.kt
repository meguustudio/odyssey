package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.character.LevelUpChoices
import tech.meguustudio.odyssey.engine.combat.*
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.*
import tech.meguustudio.odyssey.engine.rules.*

class TacticalCombatLv5Test {

    private val basePack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")

    private fun packWithLv3Spells(): ContentPack {
        val extraSpells = listOf(
            SpellDef(
                id = "srd:spell.spirit_guardians",
                name = "Spirit Guardians",
                level = 3,
                school = SpellSchool.CONJURATION,
                classes = listOf("srd:class.cleric"),
                concentration = true,
                combatSpec = SpellCombatSpec(
                    castingTime = ActionType.ACTION,
                    rangeZone = "SELF",
                    targetType = "SELF",
                    resolution = SpellResolution("AUTOMATIC"),
                    effects = listOf(RuleHookEffect("spirit_guardians_aura")),
                ),
            ),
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
            SpellDef(
                id = "srd:spell.vampiric_touch",
                name = "Vampiric Touch",
                level = 3,
                school = SpellSchool.NECROMANCY,
                classes = listOf("srd:class.wizard"),
                concentration = true,
                combatSpec = SpellCombatSpec(
                    castingTime = ActionType.ACTION,
                    rangeZone = "ENGAGED",
                    targetType = "SINGLE_ENEMY",
                    resolution = SpellResolution("SPELL_ATTACK", range = "MELEE"),
                    effects = listOf(
                        DamageEffect("3d6", DamageType.NECROTIC, upcastDicePerSlot = "1d6"),
                        RuleHookEffect("vampiric_touch"),
                    ),
                ),
            ),
            SpellDef(
                id = "srd:spell.revivify",
                name = "Revivify",
                level = 3,
                school = SpellSchool.NECROMANCY,
                classes = listOf("srd:class.cleric"),
                combatSpec = SpellCombatSpec(
                    castingTime = ActionType.ACTION,
                    rangeZone = "ENGAGED",
                    targetType = "DEAD_ALLY",
                    resolution = SpellResolution("AUTOMATIC"),
                    effects = listOf(RuleHookEffect("revivify")),
                ),
            ),
            SpellDef(
                id = "srd:spell.beacon_of_hope",
                name = "Beacon of Hope",
                level = 3,
                school = SpellSchool.ABJURATION,
                classes = listOf("srd:class.cleric"),
                concentration = true,
                combatSpec = SpellCombatSpec(
                    castingTime = ActionType.ACTION,
                    rangeZone = "NEAR",
                    targetType = "ALL_ALLIES",
                    resolution = SpellResolution("AUTOMATIC"),
                    effects = listOf(RuleHookEffect("beacon_of_hope")),
                ),
            ),
            SpellDef(
                id = "srd:spell.protection_from_energy",
                name = "Protection from Energy",
                level = 3,
                school = SpellSchool.ABJURATION,
                classes = listOf("srd:class.cleric", "srd:class.wizard"),
                concentration = true,
                combatSpec = SpellCombatSpec(
                    castingTime = ActionType.ACTION,
                    rangeZone = "ENGAGED",
                    targetType = "SINGLE_ALLY_OR_SELF",
                    resolution = SpellResolution("AUTOMATIC"),
                    effects = listOf(RuleHookEffect("protection_from_energy", mapOf("damageType" to "FIRE"))),
                ),
            ),
        ).associateBy { it.id }
        return basePack.copy(spells = basePack.spells + extraSpells)
    }

    private fun levelTo(sheet: tech.meguustudio.odyssey.engine.character.CharacterSheet, targetLevel: Int, pack: ContentPack): tech.meguustudio.odyssey.engine.character.CharacterSheet {
        var cur = sheet
        while (cur.level < targetLevel) {
            cur = cur.levelUp(pack)
        }
        return cur
    }

    @Test
    fun `Fighter Lv 5 Extra Attack grants 2 strikes per Attack Action and Action Surge adds 2 more`() {
        val kaelLv5 = levelTo(CharacterBuilder.fromPregen("srd:pregen.kael_fighter", basePack), 5, basePack)
        val engine = ZoneCombatEngine(basePack, DiceRoller(seed = 101L))
        val terrain = basePack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.ENGAGED)
        var state = engine.startCombat(listOf(kaelLv5), listOf("srd:monster.ogre"), terrain).state
        val foeId = state.enemies.first().id
        state = state.copy(
            turnOrder = listOf(kaelLv5.id, foeId),
            turnIndex = 0,
            combatants = state.combatants + (foeId to state.combatants.getValue(foeId).copy(ac = 5, currentHp = 200, maxHp = 200)),
        )

        val atk1 = engine.execute(state, CombatCommand.WeaponAttack(kaelLv5.id, foeId, "srd:weapon.longsword"))
        assertNull(atk1.rejectedReason)
        assertEquals(0, atk1.state.combatants.getValue(kaelLv5.id).economy.actionsRemaining)
        assertEquals(1, atk1.state.combatants.getValue(kaelLv5.id).economy.attacksRemainingInAction)

        val atk2 = engine.execute(atk1.state, CombatCommand.WeaponAttack(kaelLv5.id, foeId, "srd:weapon.longsword"))
        assertNull(atk2.rejectedReason)
        assertEquals(0, atk2.state.combatants.getValue(kaelLv5.id).economy.attacksRemainingInAction)

        val atk3Rejected = engine.execute(atk2.state, CombatCommand.WeaponAttack(kaelLv5.id, foeId, "srd:weapon.longsword"))
        assertNotNull(atk3Rejected.rejectedReason)

        val surge = engine.execute(atk2.state, CombatCommand.ActionSurge(kaelLv5.id))
        assertNull(surge.rejectedReason)
        val atk3 = engine.execute(surge.state, CombatCommand.WeaponAttack(kaelLv5.id, foeId, "srd:weapon.longsword"))
        assertNull(atk3.rejectedReason)
        assertEquals(1, atk3.state.combatants.getValue(kaelLv5.id).economy.attacksRemainingInAction)
        val atk4 = engine.execute(atk3.state, CombatCommand.WeaponAttack(kaelLv5.id, foeId, "srd:weapon.longsword"))
        assertNull(atk4.rejectedReason)
        assertEquals(0, atk4.state.combatants.getValue(kaelLv5.id).economy.attacksRemainingInAction)
    }

    @Test
    fun `Fighter Lv 5 Second Wind Tactical Shift refreshes movement and Disengage`() {
        val kaelLv5 = levelTo(CharacterBuilder.fromPregen("srd:pregen.kael_fighter", basePack), 5, basePack).copy(currentHp = 20)
        val engine = ZoneCombatEngine(basePack, DiceRoller(seed = 5L))
        var state = engine.startCombat(listOf(kaelLv5), listOf("srd:monster.goblin_minion")).state
        val foeId = state.enemies.first().id
        val actorUsedMove = state.combatants.getValue(kaelLv5.id).let {
            it.copy(economy = it.economy.copy(moveAvailable = false))
        }
        state = state.copy(
            turnOrder = listOf(kaelLv5.id, foeId),
            turnIndex = 0,
            combatants = state.combatants + (kaelLv5.id to actorUsedMove),
        )

        val sw = engine.execute(state, CombatCommand.SecondWind(kaelLv5.id))
        assertNull(sw.rejectedReason)
        val after = sw.state.combatants.getValue(kaelLv5.id)
        assertTrue(after.currentHp > 20)
        assertTrue(after.economy.moveAvailable)
        assertTrue(after.economy.disengagedThisTurn)
    }

    @Test
    fun `Rogue Cunning Action Steady Aim and Cunning Strike Trip and Withdraw work per 2024 RAW`() {
        val lyraLv5 = levelTo(CharacterBuilder.fromPregen("srd:pregen.lyra_rogue", basePack), 5, basePack)
        val engine = ZoneCombatEngine(basePack, DiceRoller(seed = 202L))
        val terrain = basePack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.ENGAGED)
        var state = engine.startCombat(listOf(lyraLv5), listOf("srd:monster.ogre"), terrain).state
        val foeId = state.enemies.first().id
        state = state.copy(
            turnOrder = listOf(lyraLv5.id, foeId),
            turnIndex = 0,
            combatants = state.combatants + (foeId to state.combatants.getValue(foeId).copy(ac = 5, currentHp = 120, maxHp = 120, abilities = mapOf(Ability.STR to 19, Ability.DEX to 2, Ability.CON to 16))),
        )

        val steady = engine.execute(state, CombatCommand.SteadyAim(lyraLv5.id))
        assertNull(steady.rejectedReason)
        assertFalse(steady.state.combatants.getValue(lyraLv5.id).economy.moveAvailable)
        assertNotNull(engine.execute(steady.state, CombatCommand.MoveZone(lyraLv5.id, towardEnemy = false)).rejectedReason)

        val tripHit = engine.execute(
            steady.state,
            CombatCommand.WeaponAttack(lyraLv5.id, foeId, "srd:weapon.shortsword", cunningStrike = CunningStrikeOption.TRIP),
        )
        assertNull(tripHit.rejectedReason)
        assertTrue(tripHit.state.combatants.getValue(lyraLv5.id).economy.sneakAttackUsedThisTurn)
        assertTrue(tripHit.events.any { it.narrative.contains("Cunning Strike Trip") })

        val nextTurn = engine.execute(tripHit.state, CombatCommand.EndTurn(lyraLv5.id))
        val round2 = engine.execute(nextTurn.state, CombatCommand.EndTurn(foeId))
        val withdrawHit = engine.execute(
            round2.state,
            CombatCommand.WeaponAttack(lyraLv5.id, foeId, "srd:weapon.shortsword", cunningStrike = CunningStrikeOption.WITHDRAW),
        )
        assertNull(withdrawHit.rejectedReason)
        assertEquals(Zone.NEAR, withdrawHit.state.combatants.getValue(foeId).zone)

        val dashBonus = engine.execute(withdrawHit.state, CombatCommand.Dash(lyraLv5.id))
        assertNull(dashBonus.rejectedReason)
        assertEquals(0, dashBonus.state.combatants.getValue(lyraLv5.id).economy.bonusActionsRemaining)
        assertTrue(dashBonus.state.combatants.getValue(lyraLv5.id).economy.dashingThisTurn)
    }

    @Test
    fun `Rogue Cunning Action Hide grants hidden on Stealth DC 15`() {
        val lyraLv5 = levelTo(CharacterBuilder.fromPregen("srd:pregen.lyra_rogue", basePack), 5, basePack)
        var succeeded = false
        for (seed in 1L..50L) {
            val engine = ZoneCombatEngine(basePack, DiceRoller(seed = seed))
            var state = engine.startCombat(listOf(lyraLv5), listOf("srd:monster.bandit")).state
            val foeId = state.enemies.first().id
            state = state.copy(turnOrder = listOf(lyraLv5.id, foeId), turnIndex = 0)
            val res = engine.execute(state, CombatCommand.Hide(lyraLv5.id))
            assertNull(res.rejectedReason)
            if (res.state.combatants.getValue(lyraLv5.id).hidden) {
                succeeded = true
                assertEquals(0, res.state.combatants.getValue(lyraLv5.id).economy.bonusActionsRemaining)
                break
            }
        }
        assertTrue(succeeded)
    }

    @Test
    fun `Cleric Channel Divinity Divine Spark, Preserve Life, Turn Undead and Sear Undead`() {
        val thorinLv5 = levelTo(CharacterBuilder.fromPregen("srd:pregen.thorin_cleric", basePack), 5, basePack)
            .copy(currentHp = 12)
        val kaelLv5 = levelTo(CharacterBuilder.fromPregen("srd:pregen.kael_fighter", basePack), 5, basePack)
            .copy(currentHp = 10)
        val engine = ZoneCombatEngine(basePack, DiceRoller(seed = 33L))
        val terrain = basePack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.NEAR)
        var state = engine.startCombat(listOf(thorinLv5, kaelLv5), listOf("srd:monster.skeleton", "srd:monster.zombie"), terrain).state
        val skelId = state.enemies.first().id
        val zombId = state.enemies.last().id
        state = state.copy(turnOrder = listOf(thorinLv5.id, kaelLv5.id, skelId, zombId), turnIndex = 0)

        val preserve = engine.execute(state, CombatCommand.ChannelDivinity(thorinLv5.id, ChannelDivinityMode.PRESERVE_LIFE, targetId = kaelLv5.id))
        assertNull(preserve.rejectedReason)
        val kaelAfterPreserve = preserve.state.combatants.getValue(kaelLv5.id)
        assertTrue(kaelAfterPreserve.currentHp > 10)
        assertTrue(kaelAfterPreserve.currentHp <= kaelAfterPreserve.maxHp / 2)

        val turnState = preserve.state.copy(
            combatants = preserve.state.combatants + (thorinLv5.id to preserve.state.combatants.getValue(thorinLv5.id).let {
                it.copy(economy = it.economy.copy(actionsRemaining = 1))
            }),
        )
        val turn = engine.execute(turnState, CombatCommand.ChannelDivinity(thorinLv5.id, ChannelDivinityMode.TURN_UNDEAD))
        assertNull(turn.rejectedReason)
        assertTrue(turn.events.any { it.narrative.contains("Turned") || it.narrative.contains("resists Turn Undead") })
        if (turn.events.any { it.narrative.contains("Turned") }) {
            assertTrue(turn.events.any { it.narrative.contains("Sear Undead") })
        }

        val healedThorin = turn.state.combatants.getValue(thorinLv5.id).let {
            it.copy(
                economy = it.economy.copy(actionsRemaining = 1),
                sheet = it.sheet!!.copy(featureUsesRemaining = it.sheet!!.featureUsesRemaining + ("channel_divinity" to 1)),
            )
        }
        val stateForSpark = turn.state.copy(combatants = turn.state.combatants + (healedThorin.id to healedThorin))
        val sparkHeal = engine.execute(stateForSpark, CombatCommand.ChannelDivinity(thorinLv5.id, ChannelDivinityMode.DIVINE_SPARK_HEAL, targetId = thorinLv5.id))
        assertNull(sparkHeal.rejectedReason)
        assertTrue(sparkHeal.state.combatants.getValue(thorinLv5.id).currentHp > 12)
    }

    @Test
    fun `Orc Adrenaline Rush grants BA Dash and Temp HP, and Torch removes Darkness`() {
        val base = CharacterBuilder.recommendedAssignment("srd:class.fighter", CharacterBuilder.STANDARD_ARRAY)
        val grom = CharacterBuilder.createCustom(
            name = "Grom",
            classId = "srd:class.fighter",
            speciesId = "srd:species.orc",
            backgroundId = "srd:background.soldier",
            baseAbilities = base,
            backgroundBonuses = mapOf(Ability.STR to 2, Ability.CON to 1),
            pack = basePack,
        )
        val human = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", basePack)
        val darkTerrain = TerrainPresetDef("dark", "Dark Crypt", "", listOf(TerrainTag.DIM_LIGHT_OR_DARKNESS), Zone.NEAR)
        val engine = ZoneCombatEngine(basePack, DiceRoller(seed = 14L))
        var state = engine.startCombat(listOf(grom, human), listOf("srd:monster.bandit"), darkTerrain).state
        val foeId = state.enemies.first().id
        state = state.copy(turnOrder = listOf(grom.id, human.id, foeId), turnIndex = 0)

        val rush = engine.execute(state, CombatCommand.AdrenalineRush(grom.id))
        assertNull(rush.rejectedReason)
        assertEquals(2, rush.state.combatants.getValue(grom.id).tempHp)
        assertTrue(rush.state.combatants.getValue(grom.id).economy.dashingThisTurn)

        val torch = engine.execute(rush.state, CombatCommand.UseConsumable(grom.id, "srd:item.torch", grom.id))
        assertNull(torch.rejectedReason)
        assertFalse(TerrainTag.DIM_LIGHT_OR_DARKNESS in torch.state.terrainTags)
    }

    @Test
    fun `Cantrip Lv 5 scaling applies to Sacred Flame and Upcast scaling scales Burning Hands`() {
        val thorinLv5 = levelTo(CharacterBuilder.fromPregen("srd:pregen.thorin_cleric", basePack), 5, basePack)
        val elowenLv5 = levelTo(CharacterBuilder.fromPregen("srd:pregen.elowen_wizard", basePack), 5, basePack)
        val engine = ZoneCombatEngine(basePack, DiceRoller(seed = 9L))
        val terrain = basePack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.ENGAGED)
        var state = engine.startCombat(listOf(thorinLv5, elowenLv5), listOf("srd:monster.ogre"), terrain).state
        val ogreId = state.enemies.first().id
        state = state.copy(
            turnOrder = listOf(thorinLv5.id, elowenLv5.id, ogreId),
            turnIndex = 0,
            combatants = state.combatants + (ogreId to state.combatants.getValue(ogreId).copy(abilities = mapOf(Ability.STR to 19, Ability.DEX to 1, Ability.CON to 16), currentHp = 150, maxHp = 150)),
        )

        val sf = engine.execute(state, CombatCommand.CastSpell(thorinLv5.id, "srd:spell.sacred_flame", targetId = ogreId))
        assertNull(sf.rejectedReason)
        val sfDmg = sf.events.firstNotNullOf { it.damageRoll }
        assertEquals("2d8", sfDmg.expression)

        val afterThorin = engine.execute(sf.state, CombatCommand.EndTurn(thorinLv5.id))
        val upcastBh = engine.execute(afterThorin.state, CombatCommand.CastSpell(elowenLv5.id, "srd:spell.burning_hands", slotLevel = 3))
        assertNull(upcastBh.rejectedReason)
        val bhDmg = upcastBh.events.firstNotNullOf { it.damageRoll }
        assertEquals("5d6", bhDmg.expression)
    }

    @Test
    fun `Haste grants extra attack action only and blocks second slotted spell`() {
        val pack = packWithLv3Spells()
        val elowenLv5 = levelTo(CharacterBuilder.fromPregen("srd:pregen.elowen_wizard", pack), 5, pack)
            .let { it.copy(preparedSpellIds = it.preparedSpellIds + setOf("srd:spell.haste", "srd:spell.slow", "srd:spell.vampiric_touch", "srd:spell.protection_from_energy")) }
        val kaelLv5 = levelTo(CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack), 5, pack)

        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 21L))
        val terrain = pack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.ENGAGED)
        var state = engine.startCombat(listOf(elowenLv5, kaelLv5), listOf("srd:monster.ogre"), terrain).state
        val ogreId = state.enemies.first().id
        state = state.copy(turnOrder = listOf(elowenLv5.id, kaelLv5.id, ogreId), turnIndex = 0)

        val hasteSelf = engine.execute(state, CombatCommand.CastSpell(elowenLv5.id, "srd:spell.haste", slotLevel = 3, targetId = elowenLv5.id))
        assertNull(hasteSelf.rejectedReason)
        val hastedWiz = hasteSelf.state.combatants.getValue(elowenLv5.id)
        assertTrue(hastedWiz.hasted)
        assertEquals(14, hastedWiz.effectiveAc)
        assertTrue(hastedWiz.economy.hasteActionAvailable)

        val secondSpell = engine.execute(hasteSelf.state, CombatCommand.CastSpell(elowenLv5.id, "srd:spell.magic_missile", slotLevel = 1, targetId = ogreId))
        assertNotNull(secondSpell.rejectedReason)

        val hasteStrike = engine.execute(hasteSelf.state, CombatCommand.WeaponAttack(elowenLv5.id, ogreId, "srd:weapon.quarterstaff"))
        assertNull(hasteStrike.rejectedReason)
        assertFalse(hasteStrike.state.combatants.getValue(elowenLv5.id).economy.hasteActionAvailable)
    }

    @Test
    fun `Lv 3 Cleric and Wizard spells Spirit Guardians, Vampiric Touch, Beacon of Hope, Protection from Energy, Revivify`() {
        val pack = packWithLv3Spells()
        val thorinLv5 = levelTo(CharacterBuilder.fromPregen("srd:pregen.thorin_cleric", pack), 5, pack)
            .let { it.copy(preparedSpellIds = it.preparedSpellIds + setOf("srd:spell.spirit_guardians", "srd:spell.revivify", "srd:spell.beacon_of_hope")) }
        val elowenLv5 = levelTo(CharacterBuilder.fromPregen("srd:pregen.elowen_wizard", pack), 5, pack)
            .let { it.copy(currentHp = 10, preparedSpellIds = it.preparedSpellIds + setOf("srd:spell.vampiric_touch", "srd:spell.protection_from_energy")) }

        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 44L))
        val terrain = pack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.ENGAGED)
        var state = engine.startCombat(listOf(thorinLv5, elowenLv5), listOf("srd:monster.ogre"), terrain).state
        val ogreId = state.enemies.first().id
        state = state.copy(
            turnOrder = listOf(thorinLv5.id, elowenLv5.id, ogreId),
            turnIndex = 0,
            combatants = state.combatants + (ogreId to state.combatants.getValue(ogreId).copy(ac = 5, currentHp = 150, maxHp = 150)),
        )

        val sg = engine.execute(state, CombatCommand.CastSpell(thorinLv5.id, "srd:spell.spirit_guardians", slotLevel = 3))
        assertNull(sg.rejectedReason)
        assertTrue(sg.state.combatants.getValue(thorinLv5.id).spiritGuardiansActive)
        assertTrue(sg.state.combatants.getValue(ogreId).currentHp < 150)

        val afterThorin = engine.execute(sg.state, CombatCommand.EndTurn(thorinLv5.id))
        val vt = engine.execute(afterThorin.state, CombatCommand.CastSpell(elowenLv5.id, "srd:spell.vampiric_touch", slotLevel = 3, targetId = ogreId))
        assertNull(vt.rejectedReason)
        assertTrue(vt.state.combatants.getValue(elowenLv5.id).currentHp > 10)

        val pfe = engine.execute(
            vt.state.copy(combatants = vt.state.combatants + (elowenLv5.id to vt.state.combatants.getValue(elowenLv5.id).let { it.copy(economy = it.economy.copy(actionsRemaining = 1, slottedSpellCastThisTurn = false)) })),
            CombatCommand.CastSpell(elowenLv5.id, "srd:spell.protection_from_energy", slotLevel = 3, targetId = elowenLv5.id, chosenDamageType = DamageType.COLD),
        )
        assertNull(pfe.rejectedReason)
        assertTrue(DamageType.COLD in pfe.state.combatants.getValue(elowenLv5.id).effectiveResistances)

        val deadAllyState = pfe.state.copy(
            turnIndex = 0,
            combatants = pfe.state.combatants +
                (thorinLv5.id to pfe.state.combatants.getValue(thorinLv5.id).let { it.copy(economy = TurnEconomy()) }) +
                (elowenLv5.id to pfe.state.combatants.getValue(elowenLv5.id).copy(currentHp = 0, isDead = true)),
        )
        val revivify = engine.execute(deadAllyState, CombatCommand.CastSpell(thorinLv5.id, "srd:spell.revivify", slotLevel = 3, targetId = elowenLv5.id))
        assertNull(revivify.rejectedReason)
        val revived = revivify.state.combatants.getValue(elowenLv5.id)
        assertFalse(revived.isDead)
        assertEquals(1, revived.currentHp)

        val beaconState = revivify.state.copy(
            combatants = revivify.state.combatants + (thorinLv5.id to revivify.state.combatants.getValue(thorinLv5.id).let {
                it.copy(
                    economy = TurnEconomy(),
                    sheet = it.sheet!!.copy(spellSlotsRemaining = it.sheet!!.spellSlotsRemaining + (3 to 1)),
                )
            }),
        )
        val beacon = engine.execute(beaconState, CombatCommand.CastSpell(thorinLv5.id, "srd:spell.beacon_of_hope", slotLevel = 3))
        assertNull(beacon.rejectedReason)
        assertTrue(beacon.state.combatants.getValue(elowenLv5.id).beaconOfHopeActive)

        val healMax = engine.execute(
            beacon.state.copy(combatants = beacon.state.combatants + (thorinLv5.id to beacon.state.combatants.getValue(thorinLv5.id).let { it.copy(economy = TurnEconomy()) })),
            CombatCommand.CastSpell(thorinLv5.id, "srd:spell.healing_word", slotLevel = 1, targetId = elowenLv5.id),
        )
        assertNull(healMax.rejectedReason)
        val healRoll = healMax.events.firstNotNullOf { it.damageRoll }
        assertEquals(listOf(4, 4), healRoll.rolls)
    }

    @Test
    fun `CharacterSheet Lv 4 ASI retroactive CON HP, Feat, Arcane Recovery, Spell Prep and Gear Equip`() {
        val kaelLv3 = levelTo(CharacterBuilder.fromPregen("srd:pregen.kael_fighter", basePack), 3, basePack)
        val hpBefore = kaelLv3.maxHp
        val kaelLv4 = kaelLv3.levelUp(
            basePack,
            choices = LevelUpChoices(useFixedHp = true, asiBonuses = mapOf(Ability.STR to 1, Ability.CON to 1)),
        )
        assertEquals(18, kaelLv4.abilityScore(Ability.STR))
        assertEquals(16, kaelLv4.abilityScore(Ability.CON))
        assertEquals(hpBefore + 6 + 3 + 3, kaelLv4.maxHp)

        val equippedTwoHand = kaelLv4.equipWeapon("srd:weapon.greatsword", offhand = false, pack = basePack)
        assertEquals("srd:weapon.greatsword", equippedTwoHand.mainWeaponId)
        assertFalse(equippedTwoHand.equippedShield)

        val elowenLv3 = levelTo(CharacterBuilder.fromPregen("srd:pregen.elowen_wizard", basePack), 3, basePack)
            .let { it.copy(spellSlotsRemaining = mapOf(1 to 2, 2 to 1)) }
        val recovered = elowenLv3.arcaneRecovery(listOf(2), basePack)
        assertEquals(2, recovered.spellSlotsRemaining[2])
        assertEquals(0, recovered.featureUsesRemaining["arcane_recovery"])

        val featLv4 = elowenLv3.levelUp(
            basePack,
            choices = LevelUpChoices(
                chosenFeatId = "srd:feat.skilled",
                chosenSkillProficiencies = setOf(Skill.STEALTH, Skill.PERCEPTION, Skill.ATHLETICS),
            ),
        )
        assertTrue("srd:feat.skilled" in featLv4.featIds)
        assertTrue(Skill.STEALTH in featLv4.skillProficiencies)
    }
}
