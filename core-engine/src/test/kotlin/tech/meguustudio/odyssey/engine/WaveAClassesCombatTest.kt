package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.character.CharacterSheet
import tech.meguustudio.odyssey.engine.character.LevelUpChoices
import tech.meguustudio.odyssey.engine.combat.*
import tech.meguustudio.odyssey.engine.dice.AdvantageState
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.*
import tech.meguustudio.odyssey.engine.rules.*

internal object WaveATestFixtures {
    private val basePack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")

    val pack: ContentPack = basePack.copy(
        classes = basePack.classes + listOf(
            ClassDef(
                id = "srd:class.barbarian",
                name = "Barbarian",
                hitDie = 12,
                fixedHpPerLevel = 7,
                primaryAbilities = listOf(Ability.STR),
                savingThrows = listOf(Ability.STR, Ability.CON),
                armorTraining = listOf(ArmorCategory.LIGHT, ArmorCategory.MEDIUM, ArmorCategory.SHIELD),
                weaponProficiencies = listOf("SIMPLE", "MARTIAL"),
                skillChoiceCount = 2,
                skillPool = listOf(Skill.ANIMAL_HANDLING, Skill.ATHLETICS, Skill.INTIMIDATION, Skill.NATURE, Skill.PERCEPTION, Skill.SURVIVAL),
                weaponMasteryCountByLevel = mapOf(1 to 2, 2 to 2, 3 to 2, 4 to 3, 5 to 3),
                subclasses = listOf(SubclassDef(id = "srd:subclass.berserker", name = "Path of the Berserker")),
                startingEquipmentIds = listOf("srd:weapon.greatsword", "srd:weapon.javelin"),
            ),
            ClassDef(
                id = "srd:class.paladin",
                name = "Paladin",
                hitDie = 10,
                fixedHpPerLevel = 6,
                primaryAbilities = listOf(Ability.STR, Ability.CHA),
                savingThrows = listOf(Ability.WIS, Ability.CHA),
                armorTraining = listOf(ArmorCategory.LIGHT, ArmorCategory.MEDIUM, ArmorCategory.HEAVY, ArmorCategory.SHIELD),
                weaponProficiencies = listOf("SIMPLE", "MARTIAL"),
                skillChoiceCount = 2,
                skillPool = listOf(Skill.ATHLETICS, Skill.INSIGHT, Skill.INTIMIDATION, Skill.MEDICINE, Skill.PERSUASION, Skill.RELIGION),
                weaponMasteryCountByLevel = mapOf(1 to 2, 2 to 2, 3 to 2, 4 to 2, 5 to 2),
                spellcastingAbility = Ability.CHA,
                spellSlotsByLevel = (1..5).associateWith { SrdMath.halfCasterSpellSlots(it) },
                subclasses = listOf(
                    SubclassDef(
                        id = "srd:subclass.devotion",
                        name = "Oath of Devotion",
                        alwaysPreparedSpellsByLevel = mapOf(3 to listOf("srd:spell.shield_of_faith"), 5 to listOf("srd:spell.aid")),
                    ),
                ),
                startingEquipmentIds = listOf("srd:armor.chain_mail", "srd:armor.shield", "srd:weapon.longsword"),
            ),
            ClassDef(
                id = "srd:class.ranger",
                name = "Ranger",
                hitDie = 10,
                fixedHpPerLevel = 6,
                primaryAbilities = listOf(Ability.DEX, Ability.WIS),
                savingThrows = listOf(Ability.STR, Ability.DEX),
                armorTraining = listOf(ArmorCategory.LIGHT, ArmorCategory.MEDIUM, ArmorCategory.SHIELD),
                weaponProficiencies = listOf("SIMPLE", "MARTIAL"),
                skillChoiceCount = 3,
                skillPool = listOf(Skill.ANIMAL_HANDLING, Skill.ATHLETICS, Skill.INSIGHT, Skill.INVESTIGATION, Skill.NATURE, Skill.PERCEPTION, Skill.STEALTH, Skill.SURVIVAL),
                weaponMasteryCountByLevel = mapOf(1 to 2, 2 to 2, 3 to 2, 4 to 2, 5 to 2),
                spellcastingAbility = Ability.WIS,
                spellSlotsByLevel = (1..5).associateWith { SrdMath.halfCasterSpellSlots(it) },
                subclasses = listOf(SubclassDef(id = "srd:subclass.hunter", name = "Hunter")),
                startingEquipmentIds = listOf("srd:armor.leather_armor", "srd:weapon.shortsword", "srd:weapon.shortbow"),
            ),
            ClassDef(
                id = "srd:class.monk",
                name = "Monk",
                hitDie = 8,
                fixedHpPerLevel = 5,
                primaryAbilities = listOf(Ability.DEX, Ability.WIS),
                savingThrows = listOf(Ability.STR, Ability.DEX),
                armorTraining = emptyList(),
                weaponProficiencies = listOf("SIMPLE", "MARTIAL_LIGHT"),
                skillChoiceCount = 2,
                skillPool = listOf(Skill.ACROBATICS, Skill.ATHLETICS, Skill.HISTORY, Skill.INSIGHT, Skill.RELIGION, Skill.STEALTH),
                subclasses = listOf(SubclassDef(id = "srd:subclass.open_hand", name = "Warrior of the Open Hand")),
                startingEquipmentIds = listOf("srd:weapon.dagger", "srd:weapon.quarterstaff"),
            ),
        ).associateBy { it.id },
        spells = basePack.spells + listOf(
            SpellDef(
                id = "srd:spell.divine_smite",
                name = "Divine Smite",
                level = 1,
                school = SpellSchool.EVOCATION,
                classes = listOf("srd:class.paladin"),
                combatSpec = SpellCombatSpec(
                    castingTime = ActionType.BONUS_ACTION,
                    rangeZone = "SELF",
                    targetType = "SELF",
                    resolution = SpellResolution("AUTOMATIC"),
                    effects = emptyList(),
                ),
            ),
            SpellDef(
                id = "srd:spell.divine_favor",
                name = "Divine Favor",
                level = 1,
                school = SpellSchool.TRANSMUTATION,
                classes = listOf("srd:class.paladin"),
                combatSpec = SpellCombatSpec(
                    castingTime = ActionType.BONUS_ACTION,
                    rangeZone = "SELF",
                    targetType = "SELF",
                    resolution = SpellResolution("AUTOMATIC"),
                    effects = listOf(RuleHookEffect("divine_favor")),
                ),
            ),
            SpellDef(
                id = "srd:spell.find_steed",
                name = "Find Steed",
                level = 2,
                school = SpellSchool.CONJURATION,
                classes = listOf("srd:class.paladin"),
                combatSpec = SpellCombatSpec(
                    castingTime = ActionType.ACTION,
                    rangeZone = "SELF",
                    targetType = "SELF",
                    resolution = SpellResolution("AUTOMATIC"),
                    effects = emptyList(),
                ),
            ),
            SpellDef(
                id = "srd:spell.hunters_mark",
                name = "Hunter's Mark",
                level = 1,
                school = SpellSchool.DIVINATION,
                classes = listOf("srd:class.ranger"),
                concentration = true,
                combatSpec = SpellCombatSpec(
                    castingTime = ActionType.BONUS_ACTION,
                    rangeZone = "FAR",
                    targetType = "SINGLE_ENEMY",
                    resolution = SpellResolution("AUTOMATIC"),
                    effects = listOf(RuleHookEffect("hunters_mark")),
                ),
            ),
        ).associateBy { it.id },
        monsters = basePack.monsters + (
            "srd:monster.test_fiend" to MonsterDef(
                id = "srd:monster.test_fiend",
                name = "Test Fiend",
                size = CreatureSize.MEDIUM,
                creatureType = CreatureType.FIEND,
                ac = 5,
                hpAverage = 120,
                hpDice = "12d8+24",
                abilities = mapOf(Ability.STR to 14, Ability.DEX to 12, Ability.CON to 14, Ability.INT to 10, Ability.WIS to 10, Ability.CHA to 10),
                damageResistances = listOf(DamageType.FIRE),
                cr = "2",
                xp = 450,
                combatSpec = MonsterCombatSpec(
                    actions = listOf(
                        MonsterActionDef(
                            id = "claw",
                            name = "Claw",
                            attackType = "MELEE_WEAPON",
                            rangeZone = Zone.ENGAGED,
                            toHitBonus = 6,
                            effects = listOf(DamageEffect("1d6", DamageType.SLASHING, flatBonus = 2)),
                        ),
                    ),
                ),
            )
        ) + (
            "srd:monster.test_multiattacker" to MonsterDef(
                id = "srd:monster.test_multiattacker",
                name = "Test Multiattacker",
                size = CreatureSize.MEDIUM,
                creatureType = CreatureType.HUMANOID,
                ac = 10,
                hpAverage = 80,
                hpDice = "10d8+10",
                abilities = mapOf(Ability.STR to 14, Ability.DEX to 12, Ability.CON to 12, Ability.INT to 10, Ability.WIS to 10, Ability.CHA to 10),
                cr = "3",
                xp = 700,
                combatSpec = MonsterCombatSpec(
                    multiattackCount = 2,
                    actions = listOf(
                        MonsterActionDef(
                            id = "slash",
                            name = "Blade Slash",
                            attackType = "MELEE_WEAPON",
                            rangeZone = Zone.ENGAGED,
                            toHitBonus = 10,
                            effects = listOf(DamageEffect("1d4", DamageType.SLASHING, flatBonus = 1)),
                        ),
                    ),
                ),
            )
        ),
    )

    fun makeHero(
        id: String,
        classId: String,
        level: Int = 1,
        speciesId: String = "srd:species.human",
        baseAbilities: Map<Ability, Int> = mapOf(
            Ability.STR to 16,
            Ability.DEX to 16,
            Ability.CON to 14,
            Ability.INT to 10,
            Ability.WIS to 14,
            Ability.CHA to 14,
        ),
        hunterPrey: HunterPreyChoice = HunterPreyChoice.COLOSSUS_SLAYER,
    ): CharacterSheet {
        val bg = pack.backgrounds.getValue("srd:background.soldier")
        var hero = CharacterBuilder.createCustom(
            name = id,
            classId = classId,
            speciesId = speciesId,
            backgroundId = bg.id,
            baseAbilities = baseAbilities,
            backgroundBonuses = mapOf(bg.abilityScoreOptions.first() to 1),
            pack = pack,
            instanceId = id,
        )
        while (hero.level < level) {
            val choices = if (hero.level + 1 == 3 && classId == "srd:class.ranger") {
                LevelUpChoices(chosenHunterPrey = hunterPrey)
            } else null
            hero = hero.levelUp(pack, choices = choices)
        }
        return hero
    }

    fun engagedTerrain(): TerrainPresetDef =
        pack.encounters.terrainPresets.first().copy(startingEnemyZone = Zone.ENGAGED, terrainTags = emptyList())

    fun combatState(
        hero: CharacterSheet,
        enemies: List<Combatant>,
    ): CombatState {
        val heroCombatant = Combatant(
            id = hero.id,
            name = hero.name,
            faction = Faction.PARTY,
            zone = Zone.ENGAGED,
            currentHp = hero.currentHp,
            maxHp = hero.maxHp,
            ac = hero.armorClass(pack),
            speedFt = hero.effectiveSpeedFt(pack),
            abilities = hero.abilityScores,
            proficiencyBonus = hero.proficiencyBonus,
            autoAlly = hero.autoAlly,
            sheet = hero,
        )
        return CombatState(
            turnOrder = listOf(hero.id) + enemies.map { it.id },
            combatants = (listOf(heroCombatant) + enemies).associateBy { it.id },
        )
    }
}

class WaveAClassesCombatTest {
    private val pack = WaveATestFixtures.pack

    @Test
    fun `barbarian unarmored defense, speed, rage resistance, reckless frenzy, danger sense, maintenance and expiry work RAW`() {
        val barbLv1 = WaveATestFixtures.makeHero("grog1", "srd:class.barbarian", level = 1)
        assertEquals(10 + barbLv1.abilityMod(Ability.DEX) + barbLv1.abilityMod(Ability.CON), barbLv1.armorClass(pack))
        assertEquals(10 + barbLv1.abilityMod(Ability.DEX) + barbLv1.abilityMod(Ability.CON) + 2, barbLv1.copy(equippedShield = true).armorClass(pack))
        assertEquals(2, barbLv1.rageUsesRemaining)

        val barbLv5 = WaveATestFixtures.makeHero("grog5", "srd:class.barbarian", level = 5)
        assertEquals("srd:subclass.berserker", barbLv5.subclassId)
        assertEquals(3, barbLv5.rageUsesRemaining)
        assertEquals(40, barbLv5.effectiveSpeedFt(pack))
        assertTrue(barbLv5.skillProficiencies.size >= 4)

        val shortRested = barbLv5.copy(rageUsesRemaining = 1).shortRest(0, DiceRoller(1L), pack)
        assertEquals(2, shortRested.rageUsesRemaining)
        assertEquals(3, shortRested.longRest(pack).rageUsesRemaining)

        val foe = Combatant(
            id = "e1",
            name = "Ogre",
            faction = Faction.ENEMY,
            zone = Zone.ENGAGED,
            currentHp = 200,
            maxHp = 200,
            ac = 5,
            abilities = mapOf(Ability.STR to 14, Ability.DEX to 8, Ability.CON to 14, Ability.INT to 6, Ability.WIS to 8, Ability.CHA to 6),
            monsterId = "srd:monster.ogre",
        )
        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 7L))
        val s0 = WaveATestFixtures.combatState(barbLv5, listOf(foe))

        val raged = engine.execute(s0, CombatCommand.EnterRage(barbLv5.id))
        assertNull(raged.rejectedReason)
        val rageActor = raged.state.combatants.getValue(barbLv5.id)
        assertTrue(rageActor.raging)
        assertEquals(2, rageActor.sheet!!.rageUsesRemaining)
        assertTrue(DamageType.SLASHING in rageActor.effectiveResistances)

        val dexSave = engine.rollCombatantSave(rageActor, Ability.DEX, 12, "Danger Sense DEX")
        val strSave = engine.rollCombatantSave(rageActor, Ability.STR, 12, "Rage STR")
        assertEquals(AdvantageState.ADVANTAGE, dexSave.advantageState)
        assertEquals(AdvantageState.ADVANTAGE, strSave.advantageState)

        val (afterHit, _) = engine.applyDamageInState(raged.state, barbLv5.id, 10, DamageType.SLASHING, "Club")
        assertEquals(barbLv5.currentHp - 5, afterHit.combatants.getValue(barbLv5.id).currentHp)

        val spellBlocked = engine.execute(raged.state, CombatCommand.CastSpell(barbLv5.id, "srd:spell.divine_favor"))
        assertNotNull(spellBlocked.rejectedReason)

        val reckless = engine.execute(raged.state, CombatCommand.RecklessAttack(barbLv5.id))
        assertNull(reckless.rejectedReason)
        assertTrue(reckless.state.combatants.getValue(barbLv5.id).recklessAttackActive)

        val atk1 = engine.execute(reckless.state, CombatCommand.WeaponAttack(barbLv5.id, foe.id, "srd:weapon.greatsword"))
        assertNull(atk1.rejectedReason)
        assertEquals(AdvantageState.ADVANTAGE, atk1.events.first { it.roll != null }.roll!!.advantageState)
        assertTrue(atk1.events.first().narrative.contains("Rage"))
        assertTrue(atk1.events.first().narrative.contains("Frenzy"))
        assertEquals(1, atk1.state.combatants.getValue(barbLv5.id).economy.attacksRemainingInAction)

        val atk2 = engine.execute(atk1.state, CombatCommand.WeaponAttack(barbLv5.id, foe.id, "srd:weapon.greatsword"))
        assertNull(atk2.rejectedReason)
        assertFalse(atk2.events.first().narrative.contains("Frenzy"))
        assertEquals(0, atk2.state.combatants.getValue(barbLv5.id).economy.attacksRemainingInAction)

        val endRound1 = engine.execute(atk2.state, CombatCommand.EndTurn(barbLv5.id))
        assertTrue(endRound1.state.combatants.getValue(barbLv5.id).raging)

        val backToBarb = endRound1.state.copy(
            turnIndex = 0,
            combatants = endRound1.state.combatants + (
                barbLv5.id to endRound1.state.combatants.getValue(barbLv5.id).copy(
                    economy = TurnEconomy(),
                    rageJustEnteredThisTurn = false,
                    rageExtendedThisTurn = false,
                )
            ),
        )
        val idleExpired = engine.execute(backToBarb, CombatCommand.EndTurn(barbLv5.id))
        assertFalse(idleExpired.state.combatants.getValue(barbLv5.id).raging)

        val incapped = handleIncapacitationSideEffects(
            raged.state.combatants + (barbLv5.id to rageActor.copy(conditions = setOf(Condition.STUNNED))),
            barbLv5.id,
            mutableListOf(),
        )
        assertFalse(incapped.getValue(barbLv5.id).raging)
    }

    @Test
    fun `paladin half-caster spells, lay on hands heal and cleanse, and sacred weapon work RAW`() {
        val palLv1 = WaveATestFixtures.makeHero("uth1", "srd:class.paladin", level = 1)
        assertEquals(mapOf(1 to 2), palLv1.maxSpellSlots(pack))
        assertEquals(5, palLv1.layOnHandsPool)

        val palLv5 = WaveATestFixtures.makeHero("uth5", "srd:class.paladin", level = 5).copy(currentHp = 20)
        assertEquals(mapOf(1 to 4, 2 to 2), palLv5.maxSpellSlots(pack))
        assertEquals(25, palLv5.layOnHandsPool)
        assertTrue("srd:spell.divine_smite" in palLv5.preparedSpellIds)
        assertTrue("srd:spell.find_steed" in palLv5.preparedSpellIds)
        assertEquals(2, palLv5.featureUsesRemaining["channel_divinity"])

        val foe = Combatant(
            id = "e1",
            name = "Fiend",
            faction = Faction.ENEMY,
            zone = Zone.ENGAGED,
            currentHp = 120,
            maxHp = 120,
            ac = 10,
            abilities = mapOf(Ability.STR to 14, Ability.DEX to 12, Ability.CON to 14, Ability.INT to 10, Ability.WIS to 10, Ability.CHA to 10),
            monsterId = "srd:monster.test_fiend",
        )
        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 3L))
        var state = WaveATestFixtures.combatState(palLv5, listOf(foe))
        state = state.copy(
            combatants = state.combatants + (
                palLv5.id to state.combatants.getValue(palLv5.id).copy(conditions = setOf(Condition.POISONED))
            ),
        )

        val cleansed = engine.execute(state, CombatCommand.LayOnHands(palLv5.id, palLv5.id, LayOnHandsMode.CLEANSE_POISONED))
        assertNull(cleansed.rejectedReason)
        assertFalse(Condition.POISONED in cleansed.state.combatants.getValue(palLv5.id).conditions)
        assertEquals(20, cleansed.state.combatants.getValue(palLv5.id).sheet!!.layOnHandsPool)

        val resetBa = cleansed.state.copy(
            combatants = cleansed.state.combatants + (palLv5.id to cleansed.state.combatants.getValue(palLv5.id).copy(economy = TurnEconomy())),
        )
        val healed = engine.execute(resetBa, CombatCommand.LayOnHands(palLv5.id, palLv5.id, LayOnHandsMode.HEAL, amount = 10))
        assertNull(healed.rejectedReason)
        assertEquals(30, healed.state.combatants.getValue(palLv5.id).currentHp)
        assertEquals(10, healed.state.combatants.getValue(palLv5.id).sheet!!.layOnHandsPool)

        val sacred = engine.execute(healed.state, CombatCommand.ChannelDivinity(palLv5.id, ChannelDivinityMode.SACRED_WEAPON, useRadiantDamage = true))
        assertNull(sacred.rejectedReason)
        assertEquals(palLv5.mainWeaponId, sacred.state.combatants.getValue(palLv5.id).sacredWeaponId)
        assertTrue(sacred.state.combatants.getValue(palLv5.id).sacredWeaponRadiant)
        assertEquals(1, sacred.state.combatants.getValue(palLv5.id).sheet!!.featureUsesRemaining["channel_divinity"])

        val hit = generateSequence(1L) { it + 1L }
            .map { seed ->
                ZoneCombatEngine(pack, DiceRoller(seed)).execute(
                    sacred.state,
                    CombatCommand.WeaponAttack(palLv5.id, foe.id, palLv5.mainWeaponId!!),
                )
            }
            .first { it.events.any { ev -> ev.narrative.contains("Radiant", ignoreCase = true) } }
        assertNull(hit.rejectedReason)
        assertTrue(hit.events.any { it.narrative.contains("Radiant", ignoreCase = true) })
        assertEquals(1, hit.state.combatants.getValue(palLv5.id).economy.attacksRemainingInAction)
    }

    @Test
    fun `ranger favored enemy, hunters mark transfer, hunters lore, colossus slayer and horde breaker work RAW`() {
        val rangerLv1 = WaveATestFixtures.makeHero("strider1", "srd:class.ranger", level = 1)
        assertEquals(mapOf(1 to 2), rangerLv1.maxSpellSlots(pack))
        assertEquals(2, rangerLv1.favoredEnemyFreeCasts)
        assertTrue("srd:spell.hunters_mark" in rangerLv1.preparedSpellIds)

        val rangerLv5 = WaveATestFixtures.makeHero("strider5", "srd:class.ranger", level = 5, hunterPrey = HunterPreyChoice.COLOSSUS_SLAYER)
        assertEquals(3, rangerLv5.favoredEnemyFreeCasts)
        assertEquals(1, rangerLv5.skillExpertise.size)

        val fiend = Combatant(
            id = "e1",
            name = "Test Fiend",
            faction = Faction.ENEMY,
            zone = Zone.ENGAGED,
            currentHp = 60,
            maxHp = 60,
            ac = 5,
            abilities = mapOf(Ability.STR to 12, Ability.DEX to 12, Ability.CON to 12, Ability.INT to 10, Ability.WIS to 10, Ability.CHA to 10),
            damageResistances = setOf(DamageType.FIRE),
            monsterId = "srd:monster.test_fiend",
        )
        val secondFoe = fiend.copy(id = "e2", name = "Fiend #2", currentHp = 40, maxHp = 40)
        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 13L))
        val s0 = WaveATestFixtures.combatState(rangerLv5, listOf(fiend, secondFoe))

        val mark = engine.execute(s0, CombatCommand.CastSpell(rangerLv5.id, "srd:spell.hunters_mark", slotLevel = 0, targetId = fiend.id))
        assertNull(mark.rejectedReason)
        assertEquals(2, mark.state.combatants.getValue(rangerLv5.id).sheet!!.favoredEnemyFreeCasts)
        assertFalse(mark.state.combatants.getValue(rangerLv5.id).economy.slottedSpellCastThisTurn)
        assertTrue(mark.events.first().narrative.contains("Hunter's Lore"))
        assertTrue(mark.events.first().narrative.contains("Fire", ignoreCase = true))

        val hit1 = engine.execute(mark.state, CombatCommand.WeaponAttack(rangerLv5.id, fiend.id, "srd:weapon.shortsword"))
        assertNull(hit1.rejectedReason)
        assertFalse(hit1.events.first().narrative.contains("Colossus Slayer"))
        assertTrue(hit1.events.any { it.narrative.contains("Hunter's Mark") && it.narrative.contains("Force", ignoreCase = true) })
        assertEquals(1, hit1.state.combatants.getValue(rangerLv5.id).economy.attacksRemainingInAction)

        val hit2 = engine.execute(hit1.state, CombatCommand.WeaponAttack(rangerLv5.id, fiend.id, "srd:weapon.shortsword"))
        assertNull(hit2.rejectedReason)
        assertTrue(hit2.events.first().narrative.contains("Colossus Slayer"))

        val killedState = hit2.state.copy(
            combatants = hit2.state.combatants + (
                fiend.id to hit2.state.combatants.getValue(fiend.id).copy(currentHp = 0)
            ) + (
                rangerLv5.id to hit2.state.combatants.getValue(rangerLv5.id).copy(economy = TurnEconomy())
            ),
        )
        val transferred = engine.execute(killedState, CombatCommand.TransferHuntersMark(rangerLv5.id, secondFoe.id))
        assertNull(transferred.rejectedReason)
        assertEquals(secondFoe.id, transferred.state.combatants.getValue(rangerLv5.id).huntersMarkTargetId)

        val hbRanger = rangerLv5.shortRest(0, DiceRoller(1L), pack, newHunterPreyChoice = HunterPreyChoice.HORDE_BREAKER)
        assertEquals(HunterPreyChoice.HORDE_BREAKER, hbRanger.rangerHunterPreyChoice)
        val hbState = WaveATestFixtures.combatState(hbRanger, listOf(fiend, secondFoe))
        val hbFirst = engine.execute(hbState, CombatCommand.WeaponAttack(hbRanger.id, fiend.id, "srd:weapon.shortsword"))
        assertNull(hbFirst.rejectedReason)
        val hbRejectSame = engine.execute(hbFirst.state, CombatCommand.HordeBreakerAttack(hbRanger.id, fiend.id))
        assertNotNull(hbRejectSame.rejectedReason)
        val hbSecond = engine.execute(hbFirst.state, CombatCommand.HordeBreakerAttack(hbRanger.id, secondFoe.id))
        assertNull(hbSecond.rejectedReason)
        assertTrue(hbSecond.state.combatants.getValue(hbRanger.id).economy.hordeBreakerUsedThisTurn)
    }

    @Test
    fun `monk unarmored defense, martial arts die scaling, focus actions, open hand techniques, and uncanny metabolism work RAW`() {
        val monkLv1 = WaveATestFixtures.makeHero("lee1", "srd:class.monk", level = 1)
        assertEquals(10 + monkLv1.abilityMod(Ability.DEX) + monkLv1.abilityMod(Ability.WIS), monkLv1.armorClass(pack))
        assertEquals(Ability.DEX, monkLv1.unarmedStrikeAbility(pack))
        assertEquals("1d6", SrdMath.monkMartialArtsDie(monkLv1.level))

        val monkLv5 = WaveATestFixtures.makeHero("lee5", "srd:class.monk", level = 5).copy(mainWeaponId = null, offhandWeaponId = null, currentHp = 20)
        assertEquals(5, monkLv5.focusPointsRemaining)
        assertEquals(40, monkLv5.effectiveSpeedFt(pack))
        assertEquals("1d8", SrdMath.monkMartialArtsDie(monkLv5.level))

        val spentFocus = monkLv5.copy(focusPointsRemaining = 0).shortRest(0, DiceRoller(1L), pack)
        assertEquals(5, spentFocus.focusPointsRemaining)

        val foe = Combatant(
            id = "e1",
            name = "Bandit",
            faction = Faction.ENEMY,
            zone = Zone.ENGAGED,
            currentHp = 80,
            maxHp = 80,
            ac = 5,
            abilities = mapOf(Ability.STR to 6, Ability.DEX to 6, Ability.CON to 10, Ability.INT to 8, Ability.WIS to 8, Ability.CHA to 8),
            monsterId = "srd:monster.bandit",
        )
        val engine = ZoneCombatEngine(pack, DiceRoller(seed = 17L))
        var state = WaveATestFixtures.combatState(monkLv5.copy(focusPointsRemaining = 2), listOf(foe))

        val metab = engine.execute(state, CombatCommand.UncannyMetabolism(monkLv5.id))
        assertNull(metab.rejectedReason)
        assertEquals(5, metab.state.combatants.getValue(monkLv5.id).sheet!!.focusPointsRemaining)
        assertTrue(metab.state.combatants.getValue(monkLv5.id).currentHp > 20)
        state = metab.state

        val patient = engine.execute(state, CombatCommand.MonkFocusAction(monkLv5.id, MonkFocusActionMode.PATIENT_DEFENSE_FOCUS))
        assertNull(patient.rejectedReason)
        assertTrue(patient.state.combatants.getValue(monkLv5.id).economy.disengagedThisTurn)
        assertTrue(patient.state.combatants.getValue(monkLv5.id).economy.dodgingUntilNextTurn)
        assertEquals(4, patient.state.combatants.getValue(monkLv5.id).sheet!!.focusPointsRemaining)

        val step = engine.execute(
            state.copy(combatants = state.combatants + (monkLv5.id to state.combatants.getValue(monkLv5.id).copy(economy = TurnEconomy(moveAvailable = false)))),
            CombatCommand.MonkFocusAction(monkLv5.id, MonkFocusActionMode.STEP_OF_THE_WIND_FREE),
        )
        assertNull(step.rejectedReason)
        assertTrue(step.state.combatants.getValue(monkLv5.id).economy.moveAvailable)
        assertEquals(5, step.state.combatants.getValue(monkLv5.id).sheet!!.focusPointsRemaining)

        val bonusStrike = engine.execute(state, CombatCommand.BonusUnarmedStrike(monkLv5.id, foe.id, UnarmedStrikeMode.DAMAGE))
        assertNull(bonusStrike.rejectedReason)
        assertEquals("1d8", bonusStrike.events.first { it.damageRoll != null }.damageRoll!!.expression)

        val pushFlurry = generateSequence(1L) { it + 1L }
            .map { seed ->
                ZoneCombatEngine(pack, DiceRoller(seed)).execute(
                    state,
                    CombatCommand.MonkFocusAction(monkLv5.id, MonkFocusActionMode.FLURRY_OF_BLOWS, targetId = foe.id, openHandTechnique = OpenHandTechnique.PUSH),
                )
            }
            .first {
                val resState = if (it.state.pendingPrompt is InterruptPrompt.StunningStrikePrompt) {
                    ZoneCombatEngine(pack, DiceRoller(1L)).execute(it.state, CombatCommand.RespondStunningStrike(monkLv5.id, useStunningStrike = false)).state
                } else it.state
                resState.combatants.getValue(foe.id).zone == Zone.NEAR
            }
        assertEquals(4, pushFlurry.state.combatants.getValue(monkLv5.id).sheet!!.focusPointsRemaining)

        val addleRes = engine.execute(
            state,
            CombatCommand.MonkFocusAction(monkLv5.id, MonkFocusActionMode.FLURRY_OF_BLOWS, targetId = foe.id, openHandTechnique = OpenHandTechnique.ADDLE),
        )
        val afterAddle = if (addleRes.state.pendingPrompt is InterruptPrompt.StunningStrikePrompt) {
            engine.execute(addleRes.state, CombatCommand.RespondStunningStrike(monkLv5.id, useStunningStrike = false)).state
        } else addleRes.state
        assertTrue(afterAddle.combatants.getValue(foe.id).cannotMakeOpportunityAttacks)
    }
}
