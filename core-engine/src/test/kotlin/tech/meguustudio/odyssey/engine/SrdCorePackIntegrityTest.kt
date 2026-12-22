package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.character.CharacterSheet
import tech.meguustudio.odyssey.engine.character.LevelUpChoices
import tech.meguustudio.odyssey.engine.combat.*
import tech.meguustudio.odyssey.engine.dice.DiceExpr
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.*
import tech.meguustudio.odyssey.engine.rules.*

class SrdCorePackIntegrityTest {

    private val pack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")

    @Test
    fun `pack_srd_5_2_1_core loads cleanly with zero validation errors and exact SRD 5_2_1 coverage`() {
        val errors = ContentPackValidator.validate(pack)

        assertTrue("Expected zero validation errors, got: $errors", errors.isEmpty())
        assertEquals("2.0", pack.manifest.schemaVersion)
        assertEquals("srd-5.2.1", pack.manifest.rulesetVersion)
        assertEquals("en", pack.manifest.locale)
        assertEquals(PackType.CORE_RULESET, pack.manifest.packType)
        assertEquals("1.0.0", pack.manifest.version)
        assertEquals("CC-BY-4.0", pack.manifest.license)
        assertTrue(pack.manifest.attribution.contains("System Reference Document 5.2.1"))

        assertEquals(12, pack.classes.size)
        assertEquals(12, pack.arenaClasses.size)
        assertEquals(9, pack.species.size)
        assertEquals(4, pack.backgrounds.size)
        assertEquals(19, pack.feats.size)
        assertEquals(38, pack.weapons.size)
        assertEquals(13, pack.armor.size)
        assertEquals(2, pack.consumables.size)
        assertTrue("Expected full adventuring gear catalog, got ${pack.gear.size}", pack.gear.size >= 100)
        assertTrue("Expected full tool catalog, got ${pack.tools.size}", pack.tools.size >= 20)
        assertTrue("Expected 250+ magic items, got ${pack.magicItems.size}", pack.magicItems.size >= 250)
        assertEquals(339, pack.spells.size)
        assertTrue("Expected 80+ arena spells, got ${pack.arenaSpells.size}", pack.arenaSpells.size >= 80)
        assertEquals(330, pack.monsters.size)
        assertTrue("Expected 30+ arena monsters, got ${pack.arenaMonsters.size}", pack.arenaMonsters.size >= 30)
        assertEquals(8, pack.encounters.dungeonEvents.size)
        assertEquals(2, pack.encounters.lootTables.size)
        assertEquals(12, pack.encounters.pregenHeroes.size)
        assertTrue("Expected 200+ glossary entries, got ${pack.glossary.size}", pack.glossary.size >= 200)

        pack.encounters.pregenHeroes.forEach { pregen ->
            val built = CharacterBuilder.fromPregen(pregen.id, pack)
            assertEquals(pregen.name, built.name)
            assertEquals(pregen.speciesLineageId, built.speciesLineageId)
            assertEquals(pregen.speciesSpellAbility, built.speciesSpellAbility)
        }

        pack.glossary.values.forEach { entry ->
            assertTrue("Glossary '${entry.id}' blank shortTooltip", entry.shortTooltip.isNotBlank())
            val fields = listOf(entry.term, entry.shortTooltip, entry.tabletopTip, entry.srdReference)
            fields.forEach { text ->
                assertFalse("Glossary '${entry.id}' contains '2024 RAW'", text.contains("2024 RAW"))
                assertFalse("Glossary '${entry.id}' contains '!'", text.contains("!"))
                assertFalse("Glossary '${entry.id}' contains em dash", text.contains("—"))
                assertFalse("Glossary '${entry.id}' contains en dash", text.contains("–"))
            }
        }
        pack.arenaSpells.values.forEach { sp ->
            assertFalse("Spell '${sp.id}' contains '2024 RAW'", sp.summary.contains("2024 RAW"))
            assertFalse("Spell '${sp.id}' contains '!'", sp.summary.contains("!"))
            assertFalse("Spell '${sp.id}' contains em dash", sp.summary.contains("—"))
            assertFalse("Spell '${sp.id}' contains en dash", sp.summary.contains("–"))
        }

        val representedMasteries = pack.weapons.values.map { it.mastery }.toSet()
        assertEquals(WeaponMastery.entries.toSet(), representedMasteries)

        val lifeDomain = pack.classes.getValue("srd:class.cleric").subclasses.first { it.id == "srd:subclass.life_domain" }
        assertEquals(
            listOf("srd:spell.mass_healing_word", "srd:spell.revivify"),
            lifeDomain.alwaysPreparedSpellsByLevel[5],
        )
    }

    @Test
    fun `wave A classes, 9 species, grappler feat, and full SRD 5_2_1 equipment match official stats`() {
        val barbarian = pack.classes.getValue("srd:class.barbarian")
        assertEquals(12, barbarian.hitDie)
        assertEquals(7, barbarian.fixedHpPerLevel)
        assertEquals(listOf(Ability.STR, Ability.CON), barbarian.savingThrows)
        assertEquals(listOf(ArmorCategory.LIGHT, ArmorCategory.MEDIUM, ArmorCategory.SHIELD), barbarian.armorTraining)
        assertEquals(mapOf(1 to 2, 2 to 2, 3 to 2, 4 to 3, 5 to 3), barbarian.weaponMasteryCountByLevel.filterKeys { it <= 5 })
        assertEquals(4, barbarian.weaponMasteryCountByLevel[10])
        assertEquals(4, barbarian.weaponMasteryCountByLevel[20])
        assertNull(barbarian.spellcastingAbility)
        assertEquals("srd:subclass.berserker", barbarian.subclasses.single().id)

        val paladin = pack.classes.getValue("srd:class.paladin")
        assertEquals(10, paladin.hitDie)
        assertEquals(6, paladin.fixedHpPerLevel)
        assertEquals(listOf(Ability.WIS, Ability.CHA), paladin.savingThrows)
        assertEquals(Ability.CHA, paladin.spellcastingAbility)
        assertEquals(mapOf(1 to 2), paladin.spellSlotsByLevel[1])
        assertEquals(mapOf(1 to 4, 2 to 2), paladin.spellSlotsByLevel[5])
        val devotion = paladin.subclasses.single { it.id == "srd:subclass.devotion" }
        assertEquals(listOf("srd:spell.protection_from_evil_and_good", "srd:spell.shield_of_faith"), devotion.alwaysPreparedSpellsByLevel[3])
        assertEquals(listOf("srd:spell.aid", "srd:spell.zone_of_truth"), devotion.alwaysPreparedSpellsByLevel[5])

        val ranger = pack.classes.getValue("srd:class.ranger")
        assertEquals(10, ranger.hitDie)
        assertEquals(6, ranger.fixedHpPerLevel)
        assertEquals(listOf(Ability.STR, Ability.DEX), ranger.savingThrows)
        assertEquals(3, ranger.skillChoiceCount)
        assertEquals(Ability.WIS, ranger.spellcastingAbility)
        assertEquals(mapOf(1 to 2), ranger.spellSlotsByLevel[1])
        assertEquals(mapOf(1 to 4, 2 to 2), ranger.spellSlotsByLevel[5])
        assertEquals("srd:subclass.hunter", ranger.subclasses.single().id)

        val monk = pack.classes.getValue("srd:class.monk")
        assertEquals(8, monk.hitDie)
        assertEquals(5, monk.fixedHpPerLevel)
        assertEquals(listOf(Ability.STR, Ability.DEX), monk.savingThrows)
        assertTrue(monk.armorTraining.isEmpty())
        assertEquals(listOf("SIMPLE", "MARTIAL_LIGHT"), monk.weaponProficiencies)
        assertEquals("srd:subclass.open_hand", monk.subclasses.single().id)

        val dragonborn = pack.species.getValue("srd:species.dragonborn")
        assertEquals(CreatureSize.MEDIUM, dragonborn.size)
        assertEquals(30, dragonborn.speedFt)
        assertEquals(60, dragonborn.darkvisionFt)

        val gnome = pack.species.getValue("srd:species.gnome")
        assertEquals(CreatureSize.SMALL, gnome.size)
        assertEquals(30, gnome.speedFt)
        assertEquals(60, gnome.darkvisionFt)

        val goliath = pack.species.getValue("srd:species.goliath")
        assertEquals(CreatureSize.MEDIUM, goliath.size)
        assertEquals(35, goliath.speedFt)
        assertEquals(0, goliath.darkvisionFt)

        val halfling = pack.species.getValue("srd:species.halfling")
        assertEquals(CreatureSize.SMALL, halfling.size)
        assertEquals(30, halfling.speedFt)
        assertEquals(0, halfling.darkvisionFt)

        val tiefling = pack.species.getValue("srd:species.tiefling")
        assertEquals(CreatureSize.MEDIUM, tiefling.size)
        assertEquals(30, tiefling.speedFt)
        assertEquals(60, tiefling.darkvisionFt)

        val lineageChecks = listOf(
            "srd:species.elf" to "drow",
            "srd:species.elf" to "high_elf",
            "srd:species.elf" to "wood_elf",
            "srd:species.gnome" to "forest_gnome",
            "srd:species.gnome" to "rock_gnome",
            "srd:species.tiefling" to "abyssal",
            "srd:species.tiefling" to "chthonic",
            "srd:species.tiefling" to "infernal",
        )
        lineageChecks.forEach { (speciesId, lineageId) ->
            val innate = SpeciesRules.innateSpellsAtLevel(speciesId, lineageId, level = 5)
            assertTrue("Expected innate spells for $speciesId/$lineageId", innate.isNotEmpty())
            innate.forEach { spellId ->
                assertTrue("Missing innate spell $spellId for $speciesId/$lineageId", spellId in pack.spells)
            }
        }

        val grappler = pack.feats.getValue("srd:feat.grappler")
        assertEquals("GENERAL", grappler.category)
        assertEquals("feat_grappler", grappler.hookId)
        assertFalse(grappler.repeatable)

        pack.weapons.values.forEach { weapon ->
            DiceExpr.parse(weapon.damageDice)
            weapon.versatileDice?.let { DiceExpr.parse(it) }
        }
        assertEquals(WeaponMastery.VEX, pack.weapons.getValue("srd:weapon.handaxe").mastery)
        assertEquals("2d6", pack.weapons.getValue("srd:weapon.maul").damageDice)
        assertEquals(WeaponMastery.TOPPLE, pack.weapons.getValue("srd:weapon.maul").mastery)
        assertEquals(WeaponMastery.PUSH, pack.weapons.getValue("srd:weapon.pike").mastery)
        assertEquals(WeaponMastery.GRAZE, pack.weapons.getValue("srd:weapon.glaive").mastery)
        assertEquals(WeaponMastery.CLEAVE, pack.weapons.getValue("srd:weapon.halberd").mastery)
        assertEquals("1d10", pack.weapons.getValue("srd:weapon.heavy_crossbow").damageDice)
        assertEquals(WeaponMastery.PUSH, pack.weapons.getValue("srd:weapon.heavy_crossbow").mastery)
        assertEquals("1", pack.weapons.getValue("srd:weapon.blowgun").damageDice)

        assertEquals(11, pack.armor.getValue("srd:armor.padded_armor").baseAc)
        assertTrue(pack.armor.getValue("srd:armor.padded_armor").stealthDisadvantage)
        assertEquals(12, pack.armor.getValue("srd:armor.hide_armor").baseAc)
        assertEquals(2, pack.armor.getValue("srd:armor.hide_armor").maxDexBonus)
        assertEquals(15, pack.armor.getValue("srd:armor.half_plate").baseAc)
        assertEquals(14, pack.armor.getValue("srd:armor.ring_mail").baseAc)
        assertNull(pack.armor.getValue("srd:armor.ring_mail").minStrength)
        assertEquals(17, pack.armor.getValue("srd:armor.splint_armor").baseAc)
        assertEquals(15, pack.armor.getValue("srd:armor.splint_armor").minStrength)
        assertEquals(18, pack.armor.getValue("srd:armor.plate_armor").baseAc)
        assertEquals(15, pack.armor.getValue("srd:armor.plate_armor").minStrength)
    }

    @Test
    fun `spells match verified SRD 5_2_1 schools, dice, casting time, and upcasting`() {
        val potion = pack.consumables.getValue("srd:item.potion_of_healing")
        assertEquals(ActionType.BONUS_ACTION, potion.actionType)

        val cureWounds = pack.spells.getValue("srd:spell.cure_wounds")
        assertEquals(SpellSchool.ABJURATION, cureWounds.school)
        assertEquals("2d8", (cureWounds.effects.first() as HealEffect).dice)
        assertEquals("2d8", (cureWounds.effects.first() as HealEffect).upcastDicePerSlot)

        val healingWord = pack.spells.getValue("srd:spell.healing_word")
        assertEquals("2d4", (healingWord.effects.first() as HealEffect).upcastDicePerSlot)

        val burningHands = pack.spells.getValue("srd:spell.burning_hands")
        assertEquals("1d6", (burningHands.effects.first() as DamageEffect).upcastDicePerSlot)

        val thunderwave = pack.spells.getValue("srd:spell.thunderwave")
        assertEquals("1d8", (thunderwave.effects.first() as DamageEffect).upcastDicePerSlot)

        val guidingBolt = pack.spells.getValue("srd:spell.guiding_bolt")
        assertEquals("1d6", (guidingBolt.effects.first() as DamageEffect).upcastDicePerSlot)

        val spiritualWeapon = pack.spells.getValue("srd:spell.spiritual_weapon")
        assertTrue(spiritualWeapon.concentration)
        assertEquals("1d8", (spiritualWeapon.effects.first() as DamageEffect).upcastDicePerSlot)

        val lesserRestoration = pack.spells.getValue("srd:spell.lesser_restoration")
        assertEquals(ActionType.BONUS_ACTION, lesserRestoration.castingTime)

        val lv3ArenaSpells = pack.arenaSpells.values.filter { it.level == 3 }
        assertTrue("Expected at least 10 Lv 3 arena spells, got ${lv3ArenaSpells.size}", lv3ArenaSpells.size >= 10)

        val fireball = pack.spells.getValue("srd:spell.fireball")
        assertEquals(SpellSchool.EVOCATION, fireball.school)
        assertEquals(Ability.DEX, fireball.resolution.ability)
        val fbDmg = fireball.effects.first() as DamageEffect
        assertEquals("8d6", fbDmg.dice)
        assertEquals(DamageType.FIRE, fbDmg.damageType)
        assertTrue(fbDmg.halfOnSave)
        assertEquals("1d6", fbDmg.upcastDicePerSlot)

        val lightningBolt = pack.spells.getValue("srd:spell.lightning_bolt")
        assertEquals(SpellSchool.EVOCATION, lightningBolt.school)
        val lbDmg = lightningBolt.effects.first() as DamageEffect
        assertEquals("8d6", lbDmg.dice)
        assertEquals(DamageType.LIGHTNING, lbDmg.damageType)
        assertTrue(lbDmg.halfOnSave)
        assertEquals("1d6", lbDmg.upcastDicePerSlot)

        val haste = pack.spells.getValue("srd:spell.haste")
        assertEquals(SpellSchool.TRANSMUTATION, haste.school)
        assertTrue(haste.concentration)
        assertEquals("haste_buff", (haste.effects.first() as RuleHookEffect).hookId)

        val slow = pack.spells.getValue("srd:spell.slow")
        assertEquals(SpellSchool.TRANSMUTATION, slow.school)
        assertTrue(slow.concentration)
        assertEquals(Ability.WIS, slow.resolution.ability)
        assertEquals("slow_debuff", (slow.effects.first() as RuleHookEffect).hookId)

        val vampiricTouch = pack.spells.getValue("srd:spell.vampiric_touch")
        assertEquals(SpellSchool.NECROMANCY, vampiricTouch.school)
        assertTrue(vampiricTouch.concentration)
        val vtDmg = vampiricTouch.effects.filterIsInstance<DamageEffect>().single()
        assertEquals("3d6", vtDmg.dice)
        assertEquals(DamageType.NECROTIC, vtDmg.damageType)
        assertEquals("1d6", vtDmg.upcastDicePerSlot)
        assertTrue(vampiricTouch.effects.any { it is RuleHookEffect && it.hookId == "vampiric_touch" })

        val spiritGuardians = pack.spells.getValue("srd:spell.spirit_guardians")
        assertEquals(SpellSchool.CONJURATION, spiritGuardians.school)
        assertTrue(spiritGuardians.concentration)
        assertEquals("spirit_guardians_aura", (spiritGuardians.effects.first() as RuleHookEffect).hookId)

        val massHealingWord = pack.spells.getValue("srd:spell.mass_healing_word")
        assertEquals(SpellSchool.ABJURATION, massHealingWord.school)
        assertEquals(ActionType.BONUS_ACTION, massHealingWord.castingTime)
        val mhwHeal = massHealingWord.effects.first() as HealEffect
        assertEquals("2d4", mhwHeal.dice)
        assertTrue(mhwHeal.addAbilityMod)
        assertEquals("1d4", mhwHeal.upcastDicePerSlot)

        val revivify = pack.spells.getValue("srd:spell.revivify")
        assertEquals(SpellSchool.NECROMANCY, revivify.school)
        assertEquals("DEAD_ALLY", revivify.targetType)
        assertEquals("revivify", (revivify.effects.first() as RuleHookEffect).hookId)

        val beaconOfHope = pack.spells.getValue("srd:spell.beacon_of_hope")
        assertEquals(SpellSchool.ABJURATION, beaconOfHope.school)
        assertTrue(beaconOfHope.concentration)
        assertEquals("beacon_of_hope", (beaconOfHope.effects.first() as RuleHookEffect).hookId)

        val protectionFromEnergy = pack.spells.getValue("srd:spell.protection_from_energy")
        assertEquals(SpellSchool.ABJURATION, protectionFromEnergy.school)
        assertTrue(protectionFromEnergy.concentration)
        assertEquals(
            listOf("srd:class.cleric", "srd:class.druid", "srd:class.ranger", "srd:class.sorcerer", "srd:class.wizard"),
            protectionFromEnergy.classes,
        )
        assertEquals("protection_from_energy", (protectionFromEnergy.effects.first() as RuleHookEffect).hookId)

        val divineSmite = pack.spells.getValue("srd:spell.divine_smite")
        assertEquals(SpellSchool.EVOCATION, divineSmite.school)
        assertEquals(ActionType.BONUS_ACTION, divineSmite.castingTime)
        assertFalse(divineSmite.concentration)
        assertEquals("2d8", (divineSmite.effects.first() as DamageEffect).dice)
        assertEquals(DamageType.RADIANT, (divineSmite.effects.first() as DamageEffect).damageType)
        assertEquals("1d8", (divineSmite.effects.first() as DamageEffect).upcastDicePerSlot)

        val divineFavor = pack.spells.getValue("srd:spell.divine_favor")
        assertEquals(ActionType.BONUS_ACTION, divineFavor.castingTime)
        assertFalse(divineFavor.concentration)
        assertEquals("divine_favor", (divineFavor.effects.first() as RuleHookEffect).hookId)

        val searingSmite = pack.spells.getValue("srd:spell.searing_smite")
        assertEquals(ActionType.BONUS_ACTION, searingSmite.castingTime)
        assertFalse(searingSmite.concentration)
        assertEquals("1d6", (searingSmite.effects.first() as DamageEffect).dice)

        val magicWeapon = pack.spells.getValue("srd:spell.magic_weapon")
        assertEquals(2, magicWeapon.level)
        assertEquals(ActionType.BONUS_ACTION, magicWeapon.castingTime)
        assertFalse(magicWeapon.concentration)
        assertTrue("srd:class.paladin" in magicWeapon.classes && "srd:class.ranger" in magicWeapon.classes)

        val huntersMark = pack.spells.getValue("srd:spell.hunters_mark")
        assertEquals(SpellSchool.DIVINATION, huntersMark.school)
        assertEquals(ActionType.BONUS_ACTION, huntersMark.castingTime)
        assertTrue(huntersMark.concentration)
        assertEquals("hunters_mark", (huntersMark.effects.first() as RuleHookEffect).hookId)

        val jump = pack.spells.getValue("srd:spell.jump")
        assertEquals(ActionType.BONUS_ACTION, jump.castingTime)
        assertFalse(jump.concentration)

        val poisonSpray = pack.spells.getValue("srd:spell.poison_spray")
        assertEquals(0, poisonSpray.level)
        assertEquals("SPELL_ATTACK", poisonSpray.resolution.kind)
        assertEquals("RANGED", poisonSpray.resolution.range)
        assertEquals("1d12", (poisonSpray.effects.first() as DamageEffect).dice)

        val chillTouch = pack.spells.getValue("srd:spell.chill_touch")
        assertEquals(0, chillTouch.level)
        assertEquals("SPELL_ATTACK", chillTouch.resolution.kind)
        assertEquals("MELEE", chillTouch.resolution.range)
        assertEquals("1d10", (chillTouch.effects.first() as DamageEffect).dice)

        val falseLife = pack.spells.getValue("srd:spell.false_life")
        val flHeal = falseLife.effects.first() as HealEffect
        assertEquals("2d4", flHeal.dice)
        assertEquals(4, flHeal.flatBonus)
        assertTrue(flHeal.targetTempHp)

        val hellishRebuke = pack.spells.getValue("srd:spell.hellish_rebuke")
        assertEquals(ActionType.REACTION, hellishRebuke.castingTime)
        assertEquals(Ability.DEX, hellishRebuke.resolution.ability)
        assertEquals("2d10", (hellishRebuke.effects.first() as DamageEffect).dice)
        assertEquals("1d10", (hellishRebuke.effects.first() as DamageEffect).upcastDicePerSlot)

        val rayOfSickness = pack.spells.getValue("srd:spell.ray_of_sickness")
        assertEquals("SPELL_ATTACK", rayOfSickness.resolution.kind)
        assertEquals("2d8", (rayOfSickness.effects.filterIsInstance<DamageEffect>().single()).dice)
        assertEquals(Condition.POISONED, (rayOfSickness.effects.filterIsInstance<ApplyConditionEffect>().single()).condition)

        val rayOfEnfeeblement = pack.spells.getValue("srd:spell.ray_of_enfeeblement")
        assertEquals(2, rayOfEnfeeblement.level)
        assertEquals(Ability.CON, rayOfEnfeeblement.resolution.ability)
        assertTrue(rayOfEnfeeblement.concentration)

        assertTrue(pack.spells.values.all { it.description.isNotBlank() && it.description != it.name && it.castingTimeText.isNotBlank() })
        assertTrue(pack.spells.values.all { it.durationText.length <= 60 })
        assertTrue(pack.gear.values.none { "|" in it.name || "#" in it.name })
        assertTrue(pack.monsters.getValue("srd:monster.aboleth").actionEntries.isNotEmpty())
        assertTrue(pack.monsters.values.count { it.actionEntries.isEmpty() } <= 1)
        assertEquals(9, pack.spells.getValue("srd:spell.wish").level)
        assertEquals(5, pack.spells.getValue("srd:spell.dispel_evil_and_good").level)
        assertEquals(5, pack.spells.getValue("srd:spell.wall_of_force").level)
        assertTrue(pack.spells.getValue("srd:spell.eldritch_blast").isCombatExecutable)
        assertTrue(pack.spells.getValue("srd:spell.vicious_mockery").isCombatExecutable)
        assertTrue(pack.spells.getValue("srd:spell.acid_splash").isCombatExecutable)
        assertTrue(pack.spells.getValue("srd:spell.shillelagh").isCombatExecutable)

        assertTrue(pack.magicItems.values.all { it.description.isNotBlank() && it.rarity.isNotBlank() })
        assertEquals("Uncommon", pack.magicItems.getValue("srd:magic_item.adamantine_armor").rarity)
        assertEquals("Uncommon", pack.magicItems.getValue("srd:magic_item.bag_of_holding").rarity)

        pack.classes.values.forEach { cls ->
            assertEquals("Expected 20 feature levels for ${cls.id}", 20, cls.featuresByLevel.size)
            assertTrue("Expected subclass for ${cls.id}", cls.subclasses.isNotEmpty())
        }
        listOf("srd:class.bard", "srd:class.cleric", "srd:class.druid", "srd:class.sorcerer", "srd:class.wizard").forEach { cid ->
            val cls = pack.classes.getValue(cid)
            assertEquals(mapOf(1 to 4, 2 to 3, 3 to 2), cls.spellSlotsByLevel[5])
            assertEquals(
                mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 3, 5 to 3, 6 to 2, 7 to 2, 8 to 1, 9 to 1),
                cls.spellSlotsByLevel[20],
            )
        }
        listOf("srd:class.paladin", "srd:class.ranger").forEach { cid ->
            val cls = pack.classes.getValue(cid)
            assertEquals(mapOf(1 to 4, 2 to 2), cls.spellSlotsByLevel[5])
            assertEquals(mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 3, 5 to 2), cls.spellSlotsByLevel[20])
        }
        val warlock = pack.classes.getValue("srd:class.warlock")
        assertEquals(mapOf(1 to 1), warlock.spellSlotsByLevel[1])
        assertEquals(mapOf(3 to 2), warlock.spellSlotsByLevel[5])
        assertEquals(mapOf(5 to 4), warlock.spellSlotsByLevel[20])

        val aboleth = pack.monsters.getValue("srd:monster.aboleth")
        assertEquals(17, aboleth.ac)
        assertEquals(150, aboleth.hpAverage)
        assertEquals("10", aboleth.cr)
        assertFalse(aboleth.isCombatExecutable)

        val tarrasque = pack.monsters.getValue("srd:monster.tarrasque")
        assertEquals(25, tarrasque.ac)
        assertEquals(697, tarrasque.hpAverage)
        assertEquals("30", tarrasque.cr)

        val boar = pack.monsters.getValue("srd:monster.boar")
        assertEquals(11, boar.ac)
        assertEquals(13, boar.hpAverage)
        assertTrue(boar.isCombatExecutable)

        val whiteWyrm = pack.monsters.getValue("srd:monster.white_dragon_wyrmling")
        assertEquals(16, whiteWyrm.ac)
        assertEquals(32, whiteWyrm.hpAverage)
        assertEquals("2", whiteWyrm.cr)

        assertEquals(12, pack.monsters.getValue("srd:monster.swarm_of_bats").ac)
        assertEquals(11, pack.monsters.getValue("srd:monster.riding_horse").ac)
        assertEquals(18, pack.monsters.getValue("srd:monster.adult_bronze_dragon").ac)
        assertEquals(12, pack.monsters.getValue("srd:monster.tough").ac)
        assertTrue(pack.arenaMonsters.values.all { it.actions.isNotEmpty() })

        listOf(
            "srd:spell.command",
            "srd:spell.heroism",
            "srd:spell.protection_from_evil_and_good",
            "srd:spell.find_steed",
            "srd:spell.zone_of_truth",
            "srd:spell.ensnaring_strike",
            "srd:spell.entangle",
            "srd:spell.goodberry",
            "srd:spell.fog_cloud",
            "srd:spell.longstrider",
            "srd:spell.pass_without_trace",
            "srd:spell.spike_growth",
            "srd:spell.silence",
            "srd:spell.faerie_fire",
            "srd:spell.darkness",
            "srd:spell.thaumaturgy",
            "srd:spell.prestidigitation",
        ).forEach { id ->
            assertTrue("Missing expected SRD 5.2.1 spell $id", id in pack.spells)
        }
    }

    @Test
    fun `monsters match verified SRD 5_2_1 stats, CR 3 to 5 bestiary, and traits`() {
        val goblinWarrior = pack.monsters.getValue("srd:monster.goblin_warrior")
        assertEquals(CreatureType.FEY, goblinWarrior.creatureType)
        assertEquals(15, goblinWarrior.ac)
        assertEquals(10, goblinWarrior.hpAverage)
        assertEquals(50, goblinWarrior.xp)
        assertTrue(goblinWarrior.traits.any { it.id == "nimble_escape" })

        listOf("srd:monster.goblin_minion", "srd:monster.goblin_warrior", "srd:monster.goblin_boss").forEach { id ->
            assertTrue("$id should have nimble_escape", pack.monsters.getValue(id).traits.any { it.id == "nimble_escape" })
        }
        listOf("srd:monster.kobold_warrior", "srd:monster.giant_rat", "srd:monster.wolf", "srd:monster.hobgoblin_warrior").forEach { id ->
            assertTrue("$id should have pack_tactics", pack.monsters.getValue(id).traits.any { it.id == "pack_tactics" })
        }
        assertEquals(5, pack.monsters.getValue("srd:monster.giant_spider").actions.first { it.id == "web" }.rechargeMin)

        val knight = pack.monsters.getValue("srd:monster.knight")
        assertEquals(18, knight.ac)
        assertEquals(52, knight.hpAverage)
        assertEquals("8d8+16", knight.hpDice)
        assertEquals("3", knight.cr)
        assertEquals(700, knight.xp)
        assertEquals(2, knight.multiattackCount)
        assertTrue(Condition.FRIGHTENED in knight.conditionImmunities)

        val manticore = pack.monsters.getValue("srd:monster.manticore")
        assertEquals(14, manticore.ac)
        assertEquals(68, manticore.hpAverage)
        assertEquals("8d10+24", manticore.hpDice)
        assertEquals("3", manticore.cr)
        assertEquals(700, manticore.xp)
        assertEquals(3, manticore.multiattackCount)

        val wight = pack.monsters.getValue("srd:monster.wight")
        assertEquals(14, wight.ac)
        assertEquals(82, wight.hpAverage)
        assertEquals("11d8+33", wight.hpDice)
        assertEquals("3", wight.cr)
        assertEquals(700, wight.xp)
        assertTrue(DamageType.NECROTIC in wight.damageResistances)
        assertTrue(DamageType.POISON in wight.damageImmunities)

        val ettin = pack.monsters.getValue("srd:monster.ettin")
        assertEquals(12, ettin.ac)
        assertEquals(85, ettin.hpAverage)
        assertEquals("10d10+30", ettin.hpDice)
        assertEquals("4", ettin.cr)
        assertEquals(1100, ettin.xp)
        assertEquals(2, ettin.multiattackCount)

        val wyrmling = pack.monsters.getValue("srd:monster.red_dragon_wyrmling")
        assertEquals(17, wyrmling.ac)
        assertEquals(75, wyrmling.hpAverage)
        assertEquals("10d8+30", wyrmling.hpDice)
        assertEquals("4", wyrmling.cr)
        assertEquals(1100, wyrmling.xp)
        assertTrue(DamageType.FIRE in wyrmling.damageImmunities)
        assertTrue(wyrmling.traits.any { it.id == "breath_recharge" })
        val breath = wyrmling.actions.first { it.id == "fire_breath" }
        assertEquals(13, breath.saveDc)
        assertEquals(5, breath.rechargeMin)
        assertEquals("7d6", (breath.effects.first() as DamageEffect).dice)

        val guardCaptain = pack.monsters.getValue("srd:monster.guard_captain")
        assertEquals(18, guardCaptain.ac)
        assertEquals(75, guardCaptain.hpAverage)
        assertEquals("10d8+30", guardCaptain.hpDice)
        assertEquals("4", guardCaptain.cr)
        assertEquals(1100, guardCaptain.xp)
        assertEquals(2, guardCaptain.multiattackCount)

        val troll = pack.monsters.getValue("srd:monster.troll")
        assertEquals(15, troll.ac)
        assertEquals(94, troll.hpAverage)
        assertEquals("9d10+45", troll.hpDice)
        assertEquals("5", troll.cr)
        assertEquals(1800, troll.xp)
        assertEquals(3, troll.proficiencyBonus)
        assertEquals(3, troll.multiattackCount)
        val regen = troll.traits.first { it.id == "regeneration" }
        assertEquals("15", regen.params["amount"])
        assertEquals("FIRE,ACID", regen.params["blockedBy"])

        val wraith = pack.monsters.getValue("srd:monster.wraith")
        assertEquals(13, wraith.ac)
        assertEquals(67, wraith.hpAverage)
        assertEquals("9d8+27", wraith.hpDice)
        assertEquals("5", wraith.cr)
        assertEquals(1800, wraith.xp)
        assertEquals(3, wraith.proficiencyBonus)
        assertTrue(DamageType.NECROTIC in wraith.damageImmunities)
        assertTrue(DamageType.SLASHING in wraith.damageResistances)
        assertEquals("4d8", (wraith.actions.first { it.id == "life_drain" }.effects.first() as DamageEffect).dice)
    }

    @Test
    fun `dungeon events cover required skills, loot tables are valid, and new glossary entries exist`() {
        val coveredSkills = pack.encounters.dungeonEvents.flatMap { it.options }.map { it.skill }.toSet()
        val requiredSkills = setOf(
            Skill.PERCEPTION,
            Skill.INVESTIGATION,
            Skill.STEALTH,
            Skill.SURVIVAL,
            Skill.MEDICINE,
            Skill.PERSUASION,
            Skill.INSIGHT,
        )
        assertTrue("Missing skills: ${requiredSkills - coveredSkills}", coveredSkills.containsAll(requiredSkills))

        val tier1 = pack.encounters.lootTables.first { it.id == "srd:loot.floor_tier_1" }
        val tier2 = pack.encounters.lootTables.first { it.id == "srd:loot.floor_tier_2" }
        assertEquals(1, tier1.minFloor)
        assertEquals(2, tier1.maxFloor)
        assertEquals(3, tier2.minFloor)
        assertTrue(tier2.maxFloor >= 5)
        pack.encounters.lootTables.forEach { table ->
            assertTrue(table.entries.isNotEmpty())
            table.entries.forEach { entry ->
                assertTrue(entry.weight > 0)
                assertTrue(entry.quantity > 0)
                assertTrue("Invalid loot item ${entry.itemId}", pack.hasItem(entry.itemId))
            }
        }

        val requiredGlossaryIds = listOf(
            "srd:glossary.extra_attack",
            "srd:glossary.asi",
            "srd:glossary.death_saving_throws",
            "srd:glossary.channel_divinity",
            "srd:glossary.turn_undead",
            "srd:glossary.cunning_strike",
            "srd:glossary.uncanny_dodge",
            "srd:glossary.steady_aim",
            "srd:glossary.hide",
            "srd:glossary.upcasting",
            "srd:glossary.regeneration",
            "srd:glossary.unarmed_strike",
            "srd:glossary.grappled",
            "srd:glossary.stunned",
            "srd:glossary.charmed",
            "srd:glossary.frightened",
            "srd:glossary.damage_resistance",
            "srd:glossary.rage",
            "srd:glossary.reckless_attack",
            "srd:glossary.unarmored_defense",
            "srd:glossary.lay_on_hands",
            "srd:glossary.divine_smite",
            "srd:glossary.sacred_weapon",
            "srd:glossary.hunters_mark",
            "srd:glossary.hunters_prey",
            "srd:glossary.martial_arts",
            "srd:glossary.focus_points",
            "srd:glossary.deflect_attacks",
            "srd:glossary.stunning_strike",
            "srd:glossary.breath_weapon",
            "srd:glossary.elven_lineage",
            "srd:glossary.gnomish_cunning",
            "srd:glossary.giant_ancestry",
            "srd:glossary.halfling_luck",
            "srd:glossary.fiendish_legacy",
        )
        val bannedJargon = listOf("hookId", "CombatState", "ViewModel", "srd:")
        requiredGlossaryIds.forEach { id ->
            val entry = pack.glossary[id]
            assertNotNull("Missing glossary entry $id", entry)
            assertTrue(entry!!.shortTooltip.isNotBlank())
            assertTrue(entry.srdReference.contains("SRD 5.2.1"))
            bannedJargon.forEach { token ->
                assertFalse("Glossary entry $id contains dev jargon '$token'", entry.shortTooltip.contains(token))
                assertFalse("Glossary tip $id contains dev jargon '$token'", entry.tabletopTip.contains(token))
            }
        }
    }

    @Test
    fun `EncounterGenerator produces valid SRD encounters for Lv 1 to 5 Solo and 4-Hero parties`() {
        val roller = DiceRoller(seed = 2026L)
        var sawCr3To5Monster = false

        for (level in 1..5) {
            for (partySize in listOf(1, 4)) {
                for (difficulty in EncounterDifficulty.entries) {
                    repeat(5) {
                        val enc = EncounterGenerator.generate(level, partySize, difficulty, pack, roller)
                        assertTrue(enc.monsterIds.isNotEmpty())
                        assertTrue(enc.monsterIds.size <= if (partySize == 1) 3 else 6)
                        assertTrue(enc.actualXp > 0)
                        assertTrue("Actual XP ${enc.actualXp} exceeded budget ${enc.targetXpBudget}", enc.actualXp <= enc.targetXpBudget)
                        enc.monsterIds.forEach { mId ->
                            val mon = pack.monsters[mId]
                            assertNotNull("Unknown generated monster $mId", mon)
                            if (mon!!.xp >= 700) sawCr3To5Monster = true
                        }
                    }
                }
            }
        }
        assertTrue("Expected CR 3-5 monsters to appear across Lv 1-5 encounter simulations", sawCr3To5Monster)
    }

    @Test
    fun `classpath pack Lv 3 AoE spells and CR 5 Troll Regeneration run natively in ZoneCombatEngine`() {
        var elowen = CharacterBuilder.fromPregen("srd:pregen.elowen_wizard", pack)
        repeat(4) { elowen = elowen.levelUp(pack) }
        elowen = elowen.copy(preparedSpellIds = elowen.preparedSpellIds + setOf("srd:spell.fireball", "srd:spell.lightning_bolt"))

        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 77L))
        val terrain = pack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.NEAR)
        var state = engine.startCombat(listOf(elowen), listOf("srd:monster.troll", "srd:monster.wight"), terrain).state
        val trollId = state.enemies.first { it.monsterId == "srd:monster.troll" }.id
        val wightId = state.enemies.first { it.monsterId == "srd:monster.wight" }.id
        state = state.copy(turnOrder = listOf(elowen.id, trollId, wightId), turnIndex = 0)

        val fb = engine.execute(state, CombatCommand.CastSpell(elowen.id, "srd:spell.fireball", slotLevel = 3, targetId = trollId))
        assertNull(fb.rejectedReason)
        val trollHpAfterFire = fb.state.combatants.getValue(trollId).currentHp
        assertTrue(trollHpAfterFire < 94)
        assertTrue(fb.state.combatants.getValue(wightId).currentHp < 82)
        assertTrue(fb.state.combatants.getValue(trollId).regenerationBlockedUntilNextTurn)

        val toTrollTurn = engine.execute(fb.state, CombatCommand.EndTurn(elowen.id))
        assertEquals(trollHpAfterFire, toTrollTurn.state.combatants.getValue(trollId).currentHp)
    }

    @Test
    fun `validator rejects broken foreign keys across backgrounds and loot tables`() {
        val brokenBg = pack.backgrounds.getValue("srd:background.soldier").copy(originFeatId = "srd:feat.nonexistent")
        val brokenLoot = pack.encounters.lootTables.first().copy(
            entries = listOf(LootEntryDef(itemId = "srd:item.nonexistent", weight = 1, quantity = 1)),
        )
        val brokenPack = pack.copy(
            backgrounds = pack.backgrounds + (brokenBg.id to brokenBg),
            encounters = pack.encounters.copy(lootTables = listOf(brokenLoot)),
        )

        val errors = ContentPackValidator.validate(brokenPack)
        assertTrue(errors.any { it.message.contains("srd:feat.nonexistent") })
        assertTrue(errors.any { it.message.contains("srd:item.nonexistent") })
    }

    @Test
    fun `wave A classes and 5 new species run Lv 1 to 5 solo and 4-hero simulations natively against core pack`() {
        val buildSpecs = listOf(
            HeroSpec("Krag", "srd:class.barbarian", "srd:species.goliath", "STONES_ENDURANCE", Ability.WIS, "srd:background.soldier"),
            HeroSpec("Vael", "srd:class.paladin", "srd:species.dragonborn", "red", Ability.CHA, "srd:background.soldier"),
            HeroSpec("Nyx", "srd:class.ranger", "srd:species.tiefling", "infernal", Ability.WIS, "srd:background.criminal"),
            HeroSpec("Pip", "srd:class.monk", "srd:species.halfling", null, Ability.WIS, "srd:background.criminal"),
            HeroSpec("Bimble", "srd:class.fighter", "srd:species.gnome", "forest_gnome", Ability.INT, "srd:background.soldier"),
        )

        buildSpecs.forEachIndexed { idx, spec ->
            var hero = createHeroFromPack(spec)
            for (level in 1..5) {
                if (level > 1) {
                    val choices = when {
                        level == 3 && spec.classId == "srd:class.ranger" ->
                            LevelUpChoices(chosenHunterPrey = HunterPreyChoice.COLOSSUS_SLAYER)
                        level == 4 && spec.speciesId == "srd:species.gnome" ->
                            LevelUpChoices(chosenFeatId = "srd:feat.grappler", chosenFeatAbilityBonus = Ability.STR)
                        else -> null
                    }
                    hero = hero.levelUp(pack, choices = choices)
                }
                assertEquals(level, hero.level)
                if (level >= 4 && spec.speciesId == "srd:species.gnome") {
                    assertTrue("srd:feat.grappler" in hero.featIds)
                }
                val simRoller = DiceRoller(seed = 4000L + idx * 100L + level)
                val enc = EncounterGenerator.generate(level, partySize = 1, EncounterDifficulty.LOW, pack, simRoller)
                val finalState = simulateCombat(listOf(hero.copy(autoAlly = true)), enc.monsterIds, simRoller)
                assertTrue(finalState.round >= 1)
                assertTrue(finalState.combatants.containsKey(hero.id))
            }
        }

        var waveAParty = buildSpecs.take(4).map { createHeroFromPack(it).copy(autoAlly = true) }
        for (level in 1..5) {
            if (level > 1) {
                waveAParty = waveAParty.map { h ->
                    val choices = if (level == 3 && h.classId == "srd:class.ranger") {
                        LevelUpChoices(chosenHunterPrey = HunterPreyChoice.COLOSSUS_SLAYER)
                    } else null
                    h.levelUp(pack, choices = choices).copy(autoAlly = true)
                }
            }
            val simRoller = DiceRoller(seed = 9000L + level)
            val enc = EncounterGenerator.generate(level, partySize = 4, EncounterDifficulty.MODERATE, pack, simRoller)
            val finalState = simulateCombat(waveAParty, enc.monsterIds, simRoller)
            assertTrue(finalState.round >= 1)
            assertEquals(4, finalState.partyMembers.size)
            assertNull("Simulation must resolve any pending interrupt cleanly", finalState.pendingPrompt)
        }

        val waveBParty = listOf(
            HeroSpec("LyraB", "srd:class.bard", "srd:species.human", null, Ability.CHA, "srd:background.acolyte"),
            HeroSpec("VexS", "srd:class.sorcerer", "srd:species.tiefling", "infernal", Ability.CHA, "srd:background.sage"),
            HeroSpec("MorgW", "srd:class.warlock", "srd:species.elf", "drow", Ability.CHA, "srd:background.criminal"),
            HeroSpec("FernD", "srd:class.druid", "srd:species.dwarf", null, Ability.WIS, "srd:background.acolyte"),
        )
        waveBParty.forEachIndexed { idx, spec ->
            var hero = createHeroFromPack(spec)
            for (level in 1..5) {
                if (level > 1) {
                    val choices = if (level == 3 && spec.classId == "srd:class.druid") {
                        LevelUpChoices(chosenLandTerrain = LandTerrainType.ARID)
                    } else null
                    hero = hero.levelUp(pack, choices = choices)
                }
                val simRoller = DiceRoller(seed = 12000L + idx * 100L + level)
                val enc = EncounterGenerator.generate(level, partySize = 1, EncounterDifficulty.LOW, pack, simRoller)
                val finalState = simulateCombat(listOf(hero.copy(autoAlly = true)), enc.monsterIds, simRoller)
                assertTrue(finalState.round >= 1)
                assertNull("Wave B solo simulation must resolve pending interrupt", finalState.pendingPrompt)
            }
        }
        var bTeam = waveBParty.map { createHeroFromPack(it).copy(autoAlly = true) }
        for (level in 1..5) {
            if (level > 1) {
                bTeam = bTeam.map { h ->
                    val choices = if (level == 3 && h.classId == "srd:class.druid") {
                        LevelUpChoices(chosenLandTerrain = LandTerrainType.TEMPERATE)
                    } else null
                    h.levelUp(pack, choices = choices).copy(autoAlly = true)
                }
            }
            val simRoller = DiceRoller(seed = 15000L + level)
            val enc = EncounterGenerator.generate(level, partySize = 4, EncounterDifficulty.MODERATE, pack, simRoller)
            val finalState = simulateCombat(bTeam, enc.monsterIds, simRoller)
            assertTrue(finalState.round >= 1)
            assertEquals(4, finalState.partyMembers.size)
            assertNull("Wave B 4-hero simulation must resolve pending interrupt", finalState.pendingPrompt)
        }
    }

    private data class HeroSpec(
        val name: String,
        val classId: String,
        val speciesId: String,
        val lineageId: String?,
        val spellAbility: Ability,
        val backgroundId: String,
    )

    private fun createHeroFromPack(spec: HeroSpec): CharacterSheet {
        val bg = pack.backgrounds.getValue(spec.backgroundId)
        val baseAbilities = CharacterBuilder.recommendedAssignment(spec.classId, CharacterBuilder.STANDARD_ARRAY)
        val bonuses = mapOf(bg.abilityScoreOptions[0] to 2, bg.abilityScoreOptions[1] to 1)
        return CharacterBuilder.createCustom(
            name = spec.name,
            classId = spec.classId,
            speciesId = spec.speciesId,
            backgroundId = bg.id,
            baseAbilities = baseAbilities,
            backgroundBonuses = bonuses,
            pack = pack,
            instanceId = "sim_${spec.name.lowercase()}",
            speciesLineageId = spec.lineageId,
            speciesSpellAbility = spec.spellAbility,
        )
    }

    private fun simulateCombat(
        party: List<CharacterSheet>,
        monsterIds: List<String>,
        roller: DiceRoller,
        maxSteps: Int = 80,
    ): CombatState {
        val engine = ZoneCombatEngine(pack, roller)
        val terrain = pack.encounters.terrainPresets.first()
        var state = engine.startCombat(party, monsterIds, terrain).state
        var steps = 0

        while (state.status == CombatStatus.ACTIVE && steps < maxSteps) {
            steps++
            val prompt = state.pendingPrompt
            if (prompt != null) {
                val cmd = when (prompt) {
                    is InterruptPrompt.ShieldReactionPrompt -> CombatCommand.RespondShieldReaction(prompt.defenderId, castShield = true)
                    is InterruptPrompt.HeroicInspirationPrompt -> CombatCommand.RespondHeroicInspiration(prompt.actorId, useInspiration = true)
                    is InterruptPrompt.UncannyDodgePrompt -> CombatCommand.RespondUncannyDodge(prompt.defenderId, useUncannyDodge = true)
                    is InterruptPrompt.StonesEndurancePrompt -> CombatCommand.RespondStonesEndurance(prompt.defenderId, useStonesEndurance = true)
                    is InterruptPrompt.StormsThunderPrompt -> CombatCommand.RespondStormsThunder(prompt.defenderId, useStormsThunder = true)
                    is InterruptPrompt.HellishRebukePrompt -> CombatCommand.RespondHellishRebuke(
                        defenderId = prompt.defenderId,
                        castHellishRebuke = true,
                        slotLevel = if (prompt.hasInnateFreeCast) 0 else prompt.availableSlotLevels.first(),
                    )
                    is InterruptPrompt.DivineSmitePrompt -> CombatCommand.RespondDivineSmite(
                        actorId = prompt.actorId,
                        useSmite = true,
                        slotLevel = if (prompt.hasFreeCast) 0 else prompt.availableSlotLevels.first(),
                    )
                    is InterruptPrompt.DeflectAttacksPrompt -> CombatCommand.RespondDeflectAttacks(
                        defenderId = prompt.defenderId,
                        useDeflect = true,
                        redirectIfZero = prompt.canRedirectWithFocus,
                    )
                    is InterruptPrompt.StunningStrikePrompt -> CombatCommand.RespondStunningStrike(
                        actorId = prompt.actorId,
                        useStunningStrike = true,
                    )
                    is InterruptPrompt.CuttingWordsPrompt -> CombatCommand.RespondCuttingWords(
                        bardId = prompt.bardId,
                        useCuttingWords = true,
                    )
                    is InterruptPrompt.BardicInspirationPrompt -> CombatCommand.RespondBardicInspiration(
                        actorId = prompt.actorId,
                        useInspiration = true,
                    )
                }
                val res = engine.execute(state, cmd)
                assertNull("Interrupt command rejected: ${res.rejectedReason}", res.rejectedReason)
                state = res.state
                continue
            }

            val active = state.activeActor
            val res = if (active.faction == Faction.ENEMY) {
                engine.executeEnemyTurn(state)
            } else {
                engine.executeAllyTurn(state)
            }
            assertNull("Turn step rejected: ${res.rejectedReason}", res.rejectedReason)
            state = res.state
        }
        while (state.pendingPrompt != null) {
            val decline = when (val prompt = state.pendingPrompt!!) {
                is InterruptPrompt.ShieldReactionPrompt -> CombatCommand.RespondShieldReaction(prompt.defenderId, castShield = false)
                is InterruptPrompt.HeroicInspirationPrompt -> CombatCommand.RespondHeroicInspiration(prompt.actorId, useInspiration = false)
                is InterruptPrompt.UncannyDodgePrompt -> CombatCommand.RespondUncannyDodge(prompt.defenderId, useUncannyDodge = false)
                is InterruptPrompt.StonesEndurancePrompt -> CombatCommand.RespondStonesEndurance(prompt.defenderId, useStonesEndurance = false)
                is InterruptPrompt.StormsThunderPrompt -> CombatCommand.RespondStormsThunder(prompt.defenderId, useStormsThunder = false)
                is InterruptPrompt.HellishRebukePrompt -> CombatCommand.RespondHellishRebuke(prompt.defenderId, castHellishRebuke = false)
                is InterruptPrompt.DivineSmitePrompt -> CombatCommand.RespondDivineSmite(prompt.actorId, useSmite = false)
                is InterruptPrompt.DeflectAttacksPrompt -> CombatCommand.RespondDeflectAttacks(prompt.defenderId, useDeflect = false)
                is InterruptPrompt.StunningStrikePrompt -> CombatCommand.RespondStunningStrike(prompt.actorId, useStunningStrike = false)
                is InterruptPrompt.CuttingWordsPrompt -> CombatCommand.RespondCuttingWords(prompt.bardId, useCuttingWords = false)
                is InterruptPrompt.BardicInspirationPrompt -> CombatCommand.RespondBardicInspiration(prompt.actorId, useInspiration = false)
            }
            state = engine.execute(state, decline).state
        }
        return state
    }
}
