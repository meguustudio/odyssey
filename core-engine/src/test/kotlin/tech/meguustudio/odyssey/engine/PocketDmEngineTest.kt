package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.character.TabletopCharacterRecord
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.dm.DmCombatantSide
import tech.meguustudio.odyssey.engine.dm.DmEncounter
import tech.meguustudio.odyssey.engine.dm.PocketDmEngine
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.rules.Condition
import tech.meguustudio.odyssey.engine.rules.EncounterDifficulty

class PocketDmEngineTest {

    private val pack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")

    @Test
    fun `adds party hero and duplicate monsters with auto-numbered names`() {
        val kael = TabletopCharacterRecord(
            id = "kael_1",
            sheet = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack),
        )
        val goblin = pack.monsters.getValue("srd:monster.goblin_warrior")

        var enc = DmEncounter(id = "enc_1", name = "Road Ambush")
        enc = PocketDmEngine.addCharacter(enc, kael, pack)
        enc = PocketDmEngine.addMonster(enc, goblin)
        enc = PocketDmEngine.addMonster(enc, goblin)

        assertEquals(3, enc.combatants.size)
        assertEquals("Kael", enc.combatants[0].name)
        assertEquals(DmCombatantSide.PARTY, enc.combatants[0].side)
        assertEquals(19, enc.combatants[0].ac)
        assertEquals("Goblin Warrior", enc.combatants[1].name)
        assertEquals("Goblin Warrior 2", enc.combatants[2].name)
        assertEquals(goblin.xp * 2, enc.totalMonsterXp)
    }

    @Test
    fun `rolls initiative, sorts descending, and advances turns across rounds`() {
        val goblin = pack.monsters.getValue("srd:monster.goblin_warrior")
        val ogre = pack.monsters.getValue("srd:monster.ogre")
        var enc = DmEncounter(id = "enc_2", name = "Bridge Fight")
        enc = PocketDmEngine.addMonster(enc, goblin, id = "g1")
        enc = PocketDmEngine.addMonster(enc, ogre, id = "o1")
        enc = PocketDmEngine.addCustomCombatant(enc, "Villager", DmCombatantSide.NPC, maxHp = 8, ac = 10, initiativeBonus = 0, id = "npc1")

        enc = PocketDmEngine.rollAllInitiatives(enc, DiceRoller(seed = 77L))
        assertTrue(enc.combatants[0].initiative >= enc.combatants[1].initiative)
        assertTrue(enc.combatants[1].initiative >= enc.combatants[2].initiative)

        enc = PocketDmEngine.startEncounter(enc)
        assertTrue(enc.started)
        assertEquals(1, enc.round)
        assertEquals(0, enc.activeIndex)

        enc = PocketDmEngine.nextTurn(enc)
        enc = PocketDmEngine.nextTurn(enc)
        assertEquals(2, enc.activeIndex)
        enc = PocketDmEngine.nextTurn(enc)
        assertEquals(2, enc.round)
        assertEquals(0, enc.activeIndex)

        enc = PocketDmEngine.previousTurn(enc)
        assertEquals(1, enc.round)
        assertEquals(2, enc.activeIndex)
    }

    @Test
    fun `damage absorbs Temp HP first, flags concentration check DC, and drops concentration at 0 HP`() {
        var enc = DmEncounter(id = "enc_3", name = "Concentration Check")
        enc = PocketDmEngine.addCustomCombatant(enc, "Cleric", DmCombatantSide.PARTY, maxHp = 20, ac = 18, id = "c1")
        enc = PocketDmEngine.grantTempHp(enc, "c1", 6)
        enc = PocketDmEngine.grantTempHp(enc, "c1", 4)
        assertEquals(6, enc.combatants.single().tempHp)

        enc = PocketDmEngine.setConcentration(enc, "c1", "Bless")
        enc = PocketDmEngine.toggleCondition(enc, "c1", Condition.PRONE)
        assertTrue(Condition.PRONE in enc.combatants.single().conditions)

        val hit1 = PocketDmEngine.applyDamage(enc, "c1", 10)
        assertEquals(6, hit1.absorbedByTempHp)
        assertEquals(4, hit1.damageAppliedToHp)
        assertEquals(10, hit1.concentrationCheckDc)
        assertEquals(16, hit1.encounter.combatants.single().currentHp)
        assertEquals("Bless", hit1.encounter.combatants.single().concentratingOn)

        val hit2 = PocketDmEngine.applyDamage(hit1.encounter, "c1", 30)
        assertEquals(0, hit2.encounter.combatants.single().currentHp)
        assertEquals(15, hit2.concentrationCheckDc)
        assertNull(hit2.encounter.combatants.single().concentratingOn)

        val healed = PocketDmEngine.applyHealing(hit2.encounter, "c1", 50)
        assertEquals(20, healed.combatants.single().currentHp)
    }

    @Test
    fun `calculates SRD 5_2_1 XP budget across Tier 1 to 4 and mixed-level parties`() {
        val lv1Four = PocketDmEngine.calculateBudget(listOf(1, 1, 1, 1), totalMonsterXp = 200)
        assertEquals(200, lv1Four.lowThreshold)
        assertEquals(300, lv1Four.moderateThreshold)
        assertEquals(400, lv1Four.highThreshold)
        assertEquals(EncounterDifficulty.LOW, lv1Four.difficulty)
        assertEquals("Low", lv1Four.ratingLabel)

        val lv20Four = PocketDmEngine.calculateBudget(listOf(20, 20, 20, 20), totalMonsterXp = 90_000)
        assertEquals(25_600, lv20Four.lowThreshold)
        assertEquals(52_800, lv20Four.moderateThreshold)
        assertEquals(88_000, lv20Four.highThreshold)
        assertEquals(EncounterDifficulty.HIGH, lv20Four.difficulty)

        val mixed = PocketDmEngine.calculateBudget(listOf(3, 5, 5), totalMonsterXp = 1_500)
        assertEquals(150 + 500 + 500, mixed.lowThreshold)
        assertEquals(225 + 750 + 750, mixed.moderateThreshold)
        assertEquals(400 + 1_100 + 1_100, mixed.highThreshold)
        assertEquals(EncounterDifficulty.LOW, mixed.difficulty)

        val enc = DmEncounter(id = "enc_rt", name = "Round Trip", updatedAtEpochMs = 1234L)
        assertEquals(enc, DmEncounter.decodeOrNull(DmEncounter.encode(enc)))
    }
}
