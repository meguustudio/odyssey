package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.rules.Ability
import tech.meguustudio.odyssey.engine.rules.Skill

class CharacterMathTest {

    private val pack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")

    @Test
    fun `pregen Fighter Soldier calculates exact 2024 HP, AC with Defense + Shield, and Heroic Inspiration`() {
        val kael = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack)

        assertEquals(17, kael.abilityScore(Ability.STR))
        assertEquals(15, kael.abilityScore(Ability.CON))
        assertEquals(12, kael.maxHp)
        assertEquals(19, kael.armorClass(pack))
        assertTrue(kael.heroicInspiration)
        assertEquals(3, kael.activeMasteryWeaponIds.size)
    }

    @Test
    fun `pregen Dwarf Cleric gets Dwarven Toughness plus 1 HP per level and unlocks Life Domain spells at Lv 3`() {
        val thorinLv1 = CharacterBuilder.fromPregen("srd:pregen.thorin_cleric", pack)
        assertEquals(11, thorinLv1.maxHp)
        assertEquals(13, thorinLv1.spellSaveDc(pack))
        assertEquals(5, thorinLv1.spellAttackBonus(pack))

        val thorinLv3 = thorinLv1.levelUp(pack).levelUp(pack)
        assertEquals(3, thorinLv3.level)
        assertEquals("srd:subclass.life_domain", thorinLv3.subclassId)
        assertEquals(27, thorinLv3.maxHp)
        assertTrue("srd:spell.aid" in thorinLv3.preparedSpellIds)
        assertTrue("srd:spell.lesser_restoration" in thorinLv3.preparedSpellIds)
        assertEquals(mapOf(1 to 4, 2 to 2), thorinLv3.spellSlotsRemaining)
    }

    @Test
    fun `2024 Long Rest restores ALL spent Hit Point Dice and reduces Exhaustion by 1`() {
        val roller = DiceRoller(seed = 10L)
        val heroLv3 = CharacterBuilder.fromPregen("srd:pregen.lyra_rogue", pack)
            .levelUp(pack)
            .levelUp(pack)
            .copy(currentHp = 5, exhaustionLevel = 2)

        val afterShort = heroLv3.shortRest(hitDiceToSpend = 2, roller = roller, pack = pack)
        assertEquals(1, afterShort.hitDiceRemaining)
        assertTrue(afterShort.currentHp > 5)

        val afterLong = afterShort.longRest(pack)
        assertEquals(afterLong.maxHp, afterLong.currentHp)
        assertEquals(3, afterLong.hitDiceRemaining)
        assertEquals(1, afterLong.exhaustionLevel)
    }

    @Test
    fun `Rogue Expertise doubles Proficiency Bonus and Criminal Alert adds PB to Initiative`() {
        val lyra = CharacterBuilder.fromPregen("srd:pregen.lyra_rogue", pack)
        assertEquals(7, lyra.skillBonus(Skill.STEALTH))
        assertEquals(5, lyra.initiativeBonus())
    }
}
