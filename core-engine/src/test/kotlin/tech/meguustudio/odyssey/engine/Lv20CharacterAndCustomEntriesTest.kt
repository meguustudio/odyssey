package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.character.*
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.rules.*

class Lv20CharacterAndCustomEntriesTest {

    private val pack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")

    @Test
    fun `all 12 SRD classes advance cleanly from level 1 to 20 with canonical PB, slots, and classLevels`() {
        val expectedPb = mapOf(
            1 to 2, 4 to 2, 5 to 3, 8 to 3, 9 to 4, 12 to 4,
            13 to 5, 16 to 5, 17 to 6, 20 to 6,
        )
        assertEquals(0, SrdMath.xpThresholdForLevel(1))
        assertEquals(355_000, SrdMath.xpThresholdForLevel(20))

        for (cls in pack.classes.values.sortedBy { it.id }) {
            val base = CharacterBuilder.recommendedAssignment(cls.id, CharacterBuilder.STANDARD_ARRAY)
            var hero = CharacterBuilder.createCustom(
                name = "${cls.name} Hero",
                classId = cls.id,
                speciesId = "srd:species.human",
                backgroundId = "srd:background.soldier",
                baseAbilities = base,
                backgroundBonuses = mapOf(Ability.STR to 2, Ability.CON to 1),
                pack = pack,
                instanceId = "lv20_${cls.id}",
            )
            assertEquals(mapOf(cls.id to 1), hero.effectiveClassLevels())

            for (targetLv in 2..20) {
                hero = hero.levelUp(pack)
                assertEquals("${cls.name} level", targetLv, hero.level)
                assertEquals(mapOf(cls.id to targetLv), hero.classLevels)
                assertEquals(targetLv, hero.totalLevel())
                expectedPb[targetLv]?.let { pb ->
                    assertEquals("${cls.name} Lv $targetLv PB", pb, hero.proficiencyBonus)
                }
            }

            assertFalse(hero.canLevelUp(maxLevel = CharacterSheet.TABLETOP_MAX_LEVEL))
            assertFalse(hero.canLevelUp())
            assertThrows(IllegalArgumentException::class.java) {
                hero.levelUp(pack)
            }

            when (cls.id) {
                "srd:class.wizard", "srd:class.cleric", "srd:class.druid", "srd:class.bard", "srd:class.sorcerer" -> {
                    assertEquals(SrdMath.fullCasterSpellSlots(20), hero.maxSpellSlots(pack))
                    assertEquals(1, hero.maxSpellSlots(pack)[9])
                }
                "srd:class.paladin", "srd:class.ranger" -> {
                    assertEquals(SrdMath.halfCasterSpellSlots(20), hero.maxSpellSlots(pack))
                    assertEquals(2, hero.maxSpellSlots(pack)[5])
                }
                "srd:class.warlock" -> {
                    assertEquals(mapOf(5 to 4), hero.maxSpellSlots(pack))
                    assertEquals(4, hero.pactSlotsRemaining)
                    assertEquals(10, SrdMath.warlockInvocationsCount(20))
                    assertEquals(4, hero.invocationChoices.size)
                }
                "srd:class.fighter" -> {
                    assertEquals(4, hero.featureUsesRemaining["second_wind"])
                    assertEquals(2, hero.featureUsesRemaining["action_surge"])
                    assertEquals(3, hero.featureUsesRemaining["indomitable"])
                }
                "srd:class.barbarian" -> {
                    assertEquals(21, hero.abilityScore(Ability.STR))
                    assertEquals(19, hero.abilityScore(Ability.CON))
                }
                else -> Unit
            }
        }
    }

    @Test
    fun `ASI milestones include Fighter 6 and 14, Rogue 10, and Lv 19 Epic Boon`() {
        assertEquals(setOf(4, 6, 8, 12, 14, 16, 19), SrdMath.asiMilestoneLevels("srd:class.fighter"))
        assertEquals(setOf(4, 8, 10, 12, 16, 19), SrdMath.asiMilestoneLevels("srd:class.rogue"))
        assertEquals(setOf(4, 8, 12, 16, 19), SrdMath.asiMilestoneLevels("srd:class.wizard"))

        var fighter = CharacterBuilder.createCustom(
            name = "Vex",
            classId = "srd:class.fighter",
            speciesId = "srd:species.human",
            backgroundId = "srd:background.soldier",
            baseAbilities = mapOf(
                Ability.STR to 14, Ability.DEX to 12, Ability.CON to 13,
                Ability.INT to 10, Ability.WIS to 10, Ability.CHA to 8,
            ),
            backgroundBonuses = mapOf(Ability.STR to 1, Ability.CON to 1),
            pack = pack,
        )
        for (lv in 2..6) {
            val choices = when (lv) {
                4 -> LevelUpChoices(asiBonuses = mapOf(Ability.STR to 2))
                6 -> LevelUpChoices(asiBonuses = mapOf(Ability.CON to 2))
                else -> null
            }
            fighter = fighter.levelUp(pack, choices = choices)
        }
        assertEquals(17, fighter.abilityScore(Ability.STR))
        assertEquals(16, fighter.abilityScore(Ability.CON))

        for (lv in 7..18) {
            val choices = if (lv == 8) LevelUpChoices(asiBonuses = mapOf(Ability.STR to 2)) else null
            fighter = fighter.levelUp(pack, choices = choices)
        }
        fighter = fighter.levelUp(
            pack,
            choices = LevelUpChoices(
                chosenFeatId = "srd:feat.boon_of_combat_prowess",
                chosenFeatAbilityBonus = Ability.STR,
            ),
        )
        assertEquals(19, fighter.level)
        assertTrue("srd:feat.boon_of_combat_prowess" in fighter.featIds)
        assertEquals(20, fighter.abilityScore(Ability.STR))

        val wizardLow = CharacterBuilder.fromPregen("srd:pregen.elowen_wizard", pack)
            .levelUp(pack)
            .levelUp(pack)
        assertThrows(IllegalArgumentException::class.java) {
            wizardLow.levelUp(pack, choices = LevelUpChoices(chosenFeatId = "srd:feat.boon_of_fate"))
        }
    }

    @Test
    fun `preparedSpellLimit matches SRD 5_2_1 Lv 1 to 20 across casters`() {
        assertEquals(4, SrdMath.preparedSpellLimit("srd:class.wizard", 1))
        assertEquals(21, SrdMath.preparedSpellLimit("srd:class.wizard", 16))
        assertEquals(25, SrdMath.preparedSpellLimit("srd:class.wizard", 20))
        assertEquals(22, SrdMath.preparedSpellLimit("srd:class.cleric", 20))
        assertEquals(22, SrdMath.preparedSpellLimit("srd:class.druid", 20))
        assertEquals(22, SrdMath.preparedSpellLimit("srd:class.bard", 20))
        assertEquals(2, SrdMath.preparedSpellLimit("srd:class.sorcerer", 1))
        assertEquals(22, SrdMath.preparedSpellLimit("srd:class.sorcerer", 20))
        assertEquals(15, SrdMath.preparedSpellLimit("srd:class.paladin", 20))
        assertEquals(15, SrdMath.preparedSpellLimit("srd:class.ranger", 20))
        assertEquals(15, SrdMath.preparedSpellLimit("srd:class.warlock", 20))
    }

    @Test
    fun `attunement caps at 3 items, currency pouch syncs goldGp, and death saves track outcomes`() {
        var hero = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack)
        hero = hero.attuneItem("item_a").attuneItem("item_b").attuneItem("item_c")
        assertEquals(3, hero.attunedItemIds.size)
        assertEquals(hero, hero.attuneItem("item_a"))
        assertThrows(IllegalArgumentException::class.java) { hero.attuneItem("item_d") }
        hero = hero.unattuneItem("item_b").attuneItem("item_d")
        assertEquals(setOf("item_a", "item_c", "item_d"), hero.attunedItemIds)

        val rich = hero.withCurrency(CurrencyPouch(cp = 50, sp = 5, gp = 12, pp = 2))
        assertEquals(12, rich.goldGp)
        assertEquals(33.0, rich.currency.totalGpEquivalent, 0.0001)

        var dying = rich.copy(currentHp = 0, activeConditions = setOf(Condition.UNCONSCIOUS))
        val (d1, o1) = dying.recordDeathSave(12)
        assertEquals(DeathSaveOutcome.SUCCESS, o1)
        val (d2, o2) = d1.recordDeathSave(1)
        assertEquals(DeathSaveOutcome.NATURAL_1_TWO_FAILURES, o2)
        assertEquals(2, d2.deathSaveFailures)
        val (d3, o3) = d2.recordDeathSave(20)
        assertEquals(DeathSaveOutcome.NATURAL_20_REVIVE, o3)
        assertEquals(1, d3.currentHp)
        assertEquals(0, d3.deathSaveSuccesses)
        assertEquals(0, d3.deathSaveFailures)
        assertFalse(Condition.UNCONSCIOUS in d3.activeConditions)

        val (_, deadOutcome) = d2.recordDeathSave(5)
        assertEquals(DeathSaveOutcome.DEAD, deadOutcome)
    }

    @Test
    fun `custom weapons, features, and spells work cleanly with Short and Long Rest auto-reset`() {
        var hero = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack)
            .addCustomWeapon(
                CustomWeaponEntry(
                    id = "cw_1",
                    name = "Moonblade Replica",
                    damageDice = "1d8",
                    damageType = DamageType.RADIANT,
                    attackAbility = Ability.STR,
                    flatAttackBonus = 1,
                    flatDamageBonus = 1,
                    notes = "Homebrew blade",
                ),
            )
            .addCustomFeature(
                CustomFeatureEntry(
                    id = "cf_short",
                    name = "Tide Surge",
                    source = "Homebrew Subclass",
                    maxUses = 2,
                    usesRemaining = 2,
                    rechargeOn = CustomRecharge.SHORT_REST,
                ),
            )
            .addCustomFeature(
                CustomFeatureEntry(
                    id = "cf_long",
                    name = "Astral Ward",
                    source = "Magic Item",
                    maxUses = 1,
                    usesRemaining = 1,
                    rechargeOn = CustomRecharge.LONG_REST,
                ),
            )
            .addCustomFeature(
                CustomFeatureEntry(
                    id = "cf_none",
                    name = "Manual Charge",
                    maxUses = 3,
                    usesRemaining = 3,
                    rechargeOn = CustomRecharge.NONE,
                ),
            )
            .addCustomSpell(
                CustomSpellEntry(
                    id = "cs_1",
                    name = "Starlight Lance",
                    level = 3,
                    castingTime = "1 Action",
                    range = "90 ft",
                    concentration = false,
                    description = "Beam of pale radiance.",
                ),
            )

        assertEquals(hero.abilityMod(Ability.STR) + hero.proficiencyBonus + 1, hero.customWeaponAttackBonus(hero.customWeapons.single()))
        hero = hero.spendCustomFeatureUse("cf_short")
            .spendCustomFeatureUse("cf_long")
            .spendCustomFeatureUse("cf_none")

        val afterShort = hero.shortRest(0, DiceRoller(1L), pack)
        assertEquals(2, afterShort.customFeatures.first { it.id == "cf_short" }.usesRemaining)
        assertEquals(0, afterShort.customFeatures.first { it.id == "cf_long" }.usesRemaining)
        assertEquals(2, afterShort.customFeatures.first { it.id == "cf_none" }.usesRemaining)

        val afterLong = afterShort.longRest(pack)
        assertEquals(2, afterLong.customFeatures.first { it.id == "cf_short" }.usesRemaining)
        assertEquals(1, afterLong.customFeatures.first { it.id == "cf_long" }.usesRemaining)
        assertEquals(2, afterLong.customFeatures.first { it.id == "cf_none" }.usesRemaining)
    }

    @Test
    fun `TabletopCharacterRecord Test-Drive clone is isolated and rejects Lv 6+`() {
        val sheet = CharacterBuilder.fromPregen("srd:pregen.lyra_rogue", pack)
            .copy(currentHp = 4, spellSlotsRemaining = emptyMap(), goldGp = 55)
        val record = TabletopCharacterRecord(
            id = "tab_lyra",
            updatedAtEpochMs = 1_798_000_000_000L,
            notes = "Friday campaign",
            sheet = sheet,
        )
        assertTrue(record.canTestDriveInArena)

        val clone = record.toArenaTestDriveClone(resetResources = true, pack = pack)
        assertEquals("tab_lyra_testdrive", clone.id)
        assertEquals(clone.maxHp, clone.currentHp)
        assertEquals(4, record.sheet.currentHp)

        val encoded = TabletopCharacterRecord.encode(record)
        assertEquals(record, TabletopCharacterRecord.decodeOrNull(encoded))

        val lv6 = TabletopCharacterRecord(
            id = "tab_lyra_6",
            sheet = sheet.levelUp(pack).levelUp(pack).levelUp(pack).levelUp(pack).levelUp(pack),
        )
        assertFalse(lv6.canTestDriveInArena)
        assertThrows(IllegalArgumentException::class.java) { lv6.toArenaTestDriveClone() }
    }

    @Test
    fun `TabletopRollEngine produces exact transparent math for skills, saves, weapons, and custom dice`() {
        val roller = TabletopRollEngine(DiceRoller(seed = 123L))
        val lyra = CharacterBuilder.fromPregen("srd:pregen.lyra_rogue", pack)
            .addCustomWeapon(
                CustomWeaponEntry(
                    id = "cw_dagger",
                    name = "Whisper",
                    damageDice = "1d4",
                    damageType = DamageType.PSYCHIC,
                    attackAbility = Ability.DEX,
                    flatAttackBonus = 1,
                    flatDamageBonus = 2,
                ),
            )

        val skillRoll = roller.rollSkillCheck(lyra, Skill.STEALTH)
        assertEquals(Skill.STEALTH.ability, Ability.DEX)
        assertTrue(skillRoll.breakdown.contains("Stealth (DEX)"))
        assertTrue(skillRoll.breakdown.contains("(+${lyra.skillBonus(Skill.STEALTH)})"))
        assertFalse(skillRoll.breakdown.contains("vs DC 0"))

        val saveRoll = roller.rollSavingThrow(lyra, Ability.DEX, pack, dc = 15)
        assertTrue(saveRoll.breakdown.contains("vs DC 15"))

        val (atk, dmg) = roller.rollCustomWeaponAttack(lyra, lyra.customWeapons.single(), targetAc = 14)
        assertTrue(atk.breakdown.contains("vs AC 14"))
        assertTrue(dmg.breakdown.contains("Psychic"))

        val custom = roller.rollCustomExpression("Fireball", "8d6", bonus = 0)
        assertEquals(8, custom.dice!!.rolls.size)
        assertEquals(custom.dice!!.rolls.sum(), custom.total)

        val goblin = pack.monsters.getValue("srd:monster.goblin_warrior")
        val (mAtk, mDmg) = roller.rollMonsterAttack(goblin, "Scimitar", toHitBonus = 4, damageDice = "1d6+2", targetAc = 16)
        assertTrue(mAtk.breakdown.contains("Goblin Warrior"))
        assertNotNull(mDmg)
    }
}
