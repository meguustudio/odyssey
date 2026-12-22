package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.character.LevelUpChoices
import tech.meguustudio.odyssey.engine.combat.*
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.rules.*

class WaveBClassesCombatTest {

    private val pack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")

    private fun makeBard(level: Int = 1) = run {
        var sheet = CharacterBuilder.createCustom(
            name = "Aria",
            classId = "srd:class.bard",
            speciesId = "srd:species.human",
            backgroundId = "srd:background.acolyte",
            baseAbilities = mapOf(Ability.STR to 8, Ability.DEX to 14, Ability.CON to 13, Ability.INT to 12, Ability.WIS to 10, Ability.CHA to 15),
            backgroundBonuses = mapOf(Ability.CHA to 2, Ability.WIS to 1),
            pack = pack,
            instanceId = "hero_bard",
            startingPreparedSpellIds = setOf("srd:spell.vicious_mockery", "srd:spell.bane", "srd:spell.faerie_fire", "srd:spell.heroism", "srd:spell.healing_word"),
        )
        repeat(level - 1) { sheet = sheet.levelUp(pack) }
        sheet
    }

    private fun makeSorcerer(level: Int = 1) = run {
        var sheet = CharacterBuilder.createCustom(
            name = "Ignis",
            classId = "srd:class.sorcerer",
            speciesId = "srd:species.human",
            backgroundId = "srd:background.sage",
            baseAbilities = mapOf(Ability.STR to 8, Ability.DEX to 14, Ability.CON to 14, Ability.INT to 10, Ability.WIS to 12, Ability.CHA to 15),
            backgroundBonuses = mapOf(Ability.CON to 1, Ability.WIS to 1),
            pack = pack,
            instanceId = "hero_sorc",
            startingPreparedSpellIds = setOf("srd:spell.fire_bolt", "srd:spell.sorcerous_burst", "srd:spell.burning_hands", "srd:spell.magic_missile"),
        )
        repeat(level - 1) { idx ->
            val choices = if (idx == 0) {
                LevelUpChoices(chosenMetamagic = setOf(MetamagicOption.QUICKENED, MetamagicOption.CAREFUL))
            } else null
            sheet = sheet.levelUp(pack, choices = choices)
        }
        sheet
    }

    private fun makeWarlock(level: Int = 1) = run {
        var sheet = CharacterBuilder.createCustom(
            name = "Malakor",
            classId = "srd:class.warlock",
            speciesId = "srd:species.human",
            backgroundId = "srd:background.acolyte",
            baseAbilities = mapOf(Ability.STR to 8, Ability.DEX to 14, Ability.CON to 14, Ability.INT to 10, Ability.WIS to 12, Ability.CHA to 15),
            backgroundBonuses = mapOf(Ability.CHA to 2, Ability.WIS to 1),
            pack = pack,
            instanceId = "hero_warlock",
            startingPreparedSpellIds = setOf("srd:spell.eldritch_blast", "srd:spell.hex"),
            invocationChoices = setOf(EldritchInvocation.PACT_OF_THE_BLADE),
        )
        repeat(level - 1) { sheet = sheet.levelUp(pack) }
        sheet
    }

    private fun makeDruid(level: Int = 1, terrain: LandTerrainType = LandTerrainType.ARID) = run {
        var sheet = CharacterBuilder.createCustom(
            name = "Sylva",
            classId = "srd:class.druid",
            speciesId = "srd:species.dwarf",
            backgroundId = "srd:background.acolyte",
            baseAbilities = mapOf(Ability.STR to 10, Ability.DEX to 12, Ability.CON to 14, Ability.INT to 10, Ability.WIS to 15, Ability.CHA to 8),
            backgroundBonuses = mapOf(Ability.WIS to 2, Ability.INT to 1),
            pack = pack,
            instanceId = "hero_druid",
            startingPreparedSpellIds = setOf("srd:spell.shillelagh", "srd:spell.starry_wisp", "srd:spell.entangle", "srd:spell.cure_wounds"),
            primalOrderChoice = PrimalOrderChoice.MAGICIAN,
            landTerrainChoice = terrain,
        )
        repeat(level - 1) { idx ->
            val nextLevel = idx + 2
            val choices = if (nextLevel == 3) LevelUpChoices(chosenLandTerrain = terrain) else null
            sheet = sheet.levelUp(pack, choices = choices)
        }
        sheet
    }

    @Test
    fun `bard progression, Jack of All Trades, Bardic Inspiration, Font of Inspiration, and Heroism work`() {
        val bard1 = makeBard(1)
        assertEquals(3, bard1.bardicInspirationRemaining)
        assertEquals("1d6", SrdMath.bardicInspirationDie(1))

        val bard5 = makeBard(5)
        assertEquals("1d8", SrdMath.bardicInspirationDie(5))
        assertEquals(2, bard5.skillExpertise.size)
        assertTrue(bard5.skillProficiencies.size >= bard1.skillProficiencies.size + 3)

        val nonProfSkill = Skill.entries.first { it !in bard5.skillProficiencies }
        val expectedJoat = bard5.abilityMod(nonProfSkill.ability) + (bard5.proficiencyBonus / 2)
        assertEquals(expectedJoat, bard5.skillBonus(nonProfSkill))

        val spent = bard5.copy(bardicInspirationRemaining = 0)
        val afterShort = spent.shortRest(0, DiceRoller(1L), pack)
        assertEquals(3, afterShort.bardicInspirationRemaining)

        val ally = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack)
        val engine = ZoneCombatEngine(pack, DiceRoller(10L))
        var state = engine.startCombat(listOf(bard5, ally), listOf("srd:monster.goblin_warrior")).state
        state = state.copy(turnOrder = listOf(bard5.id, ally.id, state.enemies.first().id), turnIndex = 0)

        val selfGrant = engine.execute(state, CombatCommand.GrantBardicInspiration(bard5.id, bard5.id))
        assertNotNull(selfGrant.rejectedReason)

        val grant = engine.execute(state, CombatCommand.GrantBardicInspiration(bard5.id, ally.id))
        assertNull(grant.rejectedReason)
        assertEquals("1d8", grant.state.combatants.getValue(ally.id).bardicInspirationDie)
        assertEquals(2, grant.state.combatants.getValue(bard5.id).sheet!!.bardicInspirationRemaining)

        val font = engine.execute(grant.state, CombatCommand.FontOfInspirationRecover(bard5.id, slotLevel = 1))
        assertNull(font.rejectedReason)
        assertEquals(3, font.state.combatants.getValue(bard5.id).sheet!!.bardicInspirationRemaining)
        assertEquals(3, font.state.combatants.getValue(bard5.id).sheet!!.spellSlotsRemaining[1])

        val heroism = engine.execute(font.state, CombatCommand.CastSpell(bard5.id, "srd:spell.heroism", slotLevel = 1, targetId = ally.id))
        assertNull(heroism.rejectedReason)
        assertTrue(heroism.state.combatants.getValue(ally.id).tempHp >= 3)
        assertEquals(bard5.id, heroism.state.combatants.getValue(ally.id).heroismSourceActorId)
    }

    @Test
    fun `sorcerer Draconic Resilience, Innate Sorcery, Font of Magic, Metamagic, and Quickened spell lock work`() {
        val sorc2 = makeSorcerer(2)
        val sorc3 = sorc2.levelUp(pack)
        val expectedDraconicHpGain = pack.classes.getValue("srd:class.sorcerer").fixedHpPerLevel + sorc3.abilityMod(Ability.CON) + 3
        assertEquals(sorc2.maxHp + expectedDraconicHpGain, sorc3.maxHp)
        assertEquals(10 + sorc3.abilityMod(Ability.DEX) + sorc3.abilityMod(Ability.CHA), sorc3.armorClass(pack))

        val sorc5 = makeSorcerer(5)
        assertEquals(5, sorc5.sorceryPointsRemaining)
        val spentSp = sorc5.copy(sorceryPointsRemaining = 0)
        val restoredSp = spentSp.shortRest(0, DiceRoller(1L), pack, useSorcerousRestoration = true)
        assertEquals(2, restoredSp.sorceryPointsRemaining)
        assertEquals(0, restoredSp.featureUsesRemaining["sorcerous_restoration"])

        val engine = ZoneCombatEngine(pack, DiceRoller(42L))
        var state = engine.startCombat(listOf(sorc5), listOf("srd:monster.goblin_warrior", "srd:monster.skeleton")).state
        val foeId = state.enemies.first().id
        state = state.copy(turnOrder = listOf(sorc5.id) + state.enemies.map { it.id }, turnIndex = 0)

        val innate = engine.execute(state, CombatCommand.ActivateInnateSorcery(sorc5.id))
        assertNull(innate.rejectedReason)
        assertTrue(innate.state.combatants.getValue(sorc5.id).innateSorceryActive)
        assertEquals(1, innate.state.combatants.getValue(sorc5.id).sheet!!.innateSorceryUsesRemaining)

        val quickened = engine.execute(
            innate.state,
            CombatCommand.CastSpell(sorc5.id, "srd:spell.magic_missile", slotLevel = 1, targetId = foeId, metamagic = MetamagicOption.QUICKENED),
        )
        assertNotNull("Cannot cast Quickened when Bonus Action was already spent by Innate Sorcery", quickened.rejectedReason)

        val freshState = state.copy(combatants = state.combatants + (sorc5.id to state.combatants.getValue(sorc5.id).copy(economy = TurnEconomy())))
        val qOk = engine.execute(
            freshState,
            CombatCommand.CastSpell(sorc5.id, "srd:spell.magic_missile", slotLevel = 1, targetId = foeId, metamagic = MetamagicOption.QUICKENED),
        )
        assertNull(qOk.rejectedReason)
        assertEquals(3, qOk.state.combatants.getValue(sorc5.id).sheet!!.sorceryPointsRemaining)

        val secondSlotted = engine.execute(
            qOk.state,
            CombatCommand.CastSpell(sorc5.id, "srd:spell.burning_hands", slotLevel = 1),
        )
        assertNotNull("Must enforce 1 slotted spell per turn after Quickened Spell", secondSlotted.rejectedReason)

        val slotToSp = engine.execute(qOk.state, CombatCommand.FontOfMagicSlotToPoints(sorc5.id, slotLevel = 2))
        assertNull(slotToSp.rejectedReason)
        assertEquals(5, slotToSp.state.combatants.getValue(sorc5.id).sheet!!.sorceryPointsRemaining)

        val spToSlotState = slotToSp.state.copy(
            combatants = slotToSp.state.combatants + (sorc5.id to slotToSp.state.combatants.getValue(sorc5.id).copy(economy = TurnEconomy())),
        )
        val spToSlot = engine.execute(spToSlotState, CombatCommand.FontOfMagicPointsToSlot(sorc5.id, slotLevel = 1))
        assertNull(spToSlot.rejectedReason)
        assertEquals(3, spToSlot.state.combatants.getValue(sorc5.id).sheet!!.sorceryPointsRemaining)
    }

    @Test
    fun `warlock Pact Magic short rest recovery, Eldritch Blast scaling, Magical Cunning, Pact Blade, and Dark Ones Blessing work`() {
        val lock5 = makeWarlock(5)
        assertEquals(mapOf(3 to 2), lock5.maxSpellSlots(pack))
        assertEquals(2, lock5.pactSlotsRemaining)
        assertTrue(EldritchInvocation.AGONIZING_BLAST in lock5.invocationChoices)
        assertTrue(EldritchInvocation.REPELLING_BLAST in lock5.invocationChoices)
        assertTrue(EldritchInvocation.ARMOR_OF_SHADOWS in lock5.invocationChoices)
        assertTrue(EldritchInvocation.PACT_OF_THE_BLADE in lock5.invocationChoices)

        val emptyLock = lock5.copy(spellSlotsRemaining = mapOf(3 to 0), pactSlotsRemaining = 0)
        val restedLock = emptyLock.shortRest(0, DiceRoller(1L), pack)
        assertEquals(mapOf(3 to 2), restedLock.spellSlotsRemaining)
        assertEquals(2, restedLock.pactSlotsRemaining)

        val engine = ZoneCombatEngine(pack, DiceRoller(101L))
        var state = engine.startCombat(listOf(emptyLock), listOf("srd:monster.goblin_minion", "srd:monster.ogre")).state
        val minionId = state.enemies.first { it.monsterId == "srd:monster.goblin_minion" }.id
        state = state.copy(turnOrder = listOf(emptyLock.id) + state.enemies.map { it.id }, turnIndex = 0)

        val cunning = engine.execute(state, CombatCommand.MagicalCunning(emptyLock.id))
        assertNull(cunning.rejectedReason)
        assertEquals(1, cunning.state.combatants.getValue(emptyLock.id).sheet!!.pactSlotsRemaining)
        assertEquals(0, cunning.state.combatants.getValue(emptyLock.id).sheet!!.featureUsesRemaining["magical_cunning"])

        val armorOfShadows = engine.execute(cunning.state, CombatCommand.CastArmorOfShadows(emptyLock.id))
        assertNull(armorOfShadows.rejectedReason)
        assertTrue(armorOfShadows.state.combatants.getValue(emptyLock.id).mageArmorActive)

        val bond = engine.execute(armorOfShadows.state, CombatCommand.BondPactWeapon(emptyLock.id, "srd:weapon.longsword", DamageType.NECROTIC))
        assertNull(bond.rejectedReason)
        assertEquals(Ability.CHA, bond.state.combatants.getValue(emptyLock.id).sheet!!.weaponAttackAbility("srd:weapon.longsword", pack))
        assertEquals(DamageType.NECROTIC, bond.state.combatants.getValue(emptyLock.id).sheet!!.pactWeaponDamageType)

        val ebState = bond.state.copy(
            combatants = bond.state.combatants + (
                emptyLock.id to bond.state.combatants.getValue(emptyLock.id).copy(economy = TurnEconomy())
                ) + (
                minionId to bond.state.combatants.getValue(minionId).copy(currentHp = 1, zone = Zone.ENGAGED)
                ),
        )
        val eb = engine.execute(ebState, CombatCommand.CastSpell(emptyLock.id, "srd:spell.eldritch_blast", targetId = minionId))
        assertNull(eb.rejectedReason)
        val beamEvents = eb.events.filter { it.roll?.label?.contains("Eldritch Blast") == true }
        assertEquals("Level 5 Eldritch Blast must fire 2 beams", 2, beamEvents.size)
        val blessingGain = maxOf(1, emptyLock.abilityMod(Ability.CHA) + emptyLock.level)
        if (!eb.state.combatants.getValue(minionId).isAlive) {
            assertEquals(blessingGain, eb.state.combatants.getValue(emptyLock.id).tempHp)
        }
    }

    @Test
    fun `druid Primal Order Magician, Land terrain spells, Wild Resurgence, and Lands Aid work`() {
        val druid1 = makeDruid(1, LandTerrainType.ARID)
        assertEquals(
            druid1.abilityMod(Ability.INT) + maxOf(1, druid1.abilityMod(Ability.WIS)),
            druid1.skillBonus(Skill.NATURE),
        )

        val druid5 = makeDruid(5, LandTerrainType.ARID)
        assertTrue("srd:spell.fireball" in druid5.preparedSpellIds)
        assertTrue("srd:spell.burning_hands" in druid5.preparedSpellIds)

        val swapped = druid5.longRest(pack, newLandTerrainChoice = LandTerrainType.TEMPERATE)
        assertTrue("srd:spell.lightning_bolt" in swapped.preparedSpellIds)
        assertFalse("srd:spell.fireball" in swapped.preparedSpellIds)

        val engine = ZoneCombatEngine(pack, DiceRoller(55L))
        var state = engine.startCombat(listOf(druid5), listOf("srd:monster.goblin_warrior", "srd:monster.wolf")).state
        val foeIds = state.enemies.map { it.id }
        state = state.copy(
            turnOrder = listOf(druid5.id) + foeIds,
            turnIndex = 0,
            combatants = state.combatants + (druid5.id to state.combatants.getValue(druid5.id).copy(currentHp = 10)),
        )

        val aid = engine.execute(state, CombatCommand.LandsAid(druid5.id, targetIds = foeIds, healTargetId = druid5.id))
        assertNull(aid.rejectedReason)
        assertEquals(1, aid.state.combatants.getValue(druid5.id).sheet!!.wildShapeUsesRemaining)
        assertTrue(aid.state.combatants.getValue(druid5.id).currentHp > 10)
        assertTrue(foeIds.any { aid.state.combatants.getValue(it).currentHp < aid.state.combatants.getValue(it).maxHp })

        val shapeToSlot = engine.execute(aid.state, CombatCommand.WildResurgence(druid5.id, slotToShape = false))
        assertNull(shapeToSlot.rejectedReason)
        assertEquals(0, shapeToSlot.state.combatants.getValue(druid5.id).sheet!!.wildShapeUsesRemaining)
        assertEquals(5, shapeToSlot.state.combatants.getValue(druid5.id).sheet!!.spellSlotsRemaining[1])

        val slotToShape = engine.execute(shapeToSlot.state, CombatCommand.WildResurgence(druid5.id, slotToShape = true, slotLevel = 1))
        assertNull(slotToShape.rejectedReason)
        assertEquals(1, slotToShape.state.combatants.getValue(druid5.id).sheet!!.wildShapeUsesRemaining)
        assertEquals(4, slotToShape.state.combatants.getValue(druid5.id).sheet!!.spellSlotsRemaining[1])
    }
}
