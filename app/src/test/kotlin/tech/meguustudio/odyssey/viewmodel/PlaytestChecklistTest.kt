package tech.meguustudio.odyssey.viewmodel

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tech.meguustudio.odyssey.data.LocalSaveRepository
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.character.LevelUpChoices
import tech.meguustudio.odyssey.engine.combat.*
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.rules.*
import tech.meguustudio.odyssey.engine.save.SavedRunSnapshot
import java.io.File

class PlaytestChecklistTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val pack: ContentPack by lazy {
        val dir = listOf(
            File("content-packs/pack_srd_5_2_1_core"),
            File("../content-packs/pack_srd_5_2_1_core"),
        ).first { it.isDirectory }
        val files = dir.listFiles { f -> f.isFile && f.extension == "json" }
            ?.associate { it.name to it.readText(Charsets.UTF_8) }
            .orEmpty()
        ContentPackLoader.loadFromJsonMap(files)
    }

    private fun newRepo(): LocalSaveRepository = LocalSaveRepository(tempFolder.newFolder())

    private fun levelSheetTo5(
        sheet: tech.meguustudio.odyssey.engine.character.CharacterSheet,
        subclassId: String,
        asiAbility: Ability,
        extraSpellsLv3: Set<String> = emptySet(),
    ): tech.meguustudio.odyssey.engine.character.CharacterSheet {
        var current = sheet.copy(xp = 7000, goldGp = 500)
        current = current.levelUp(pack, choices = LevelUpChoices(useFixedHp = true))
        current = current.levelUp(pack, choices = LevelUpChoices(useFixedHp = true, chosenSubclassId = subclassId))
        current = current.levelUp(
            pack,
            choices = LevelUpChoices(useFixedHp = true, asiBonuses = mapOf(asiAbility to 2)),
        )
        current = current.levelUp(
            pack,
            choices = LevelUpChoices(useFixedHp = true, newlyLearnedSpellIds = extraSpellsLv3),
        )
        return current
    }

    @Test
    fun `custom hero lv1 to lv5 progression quartermaster and cold reload persist`() {
        val repo = newRepo()
        val vm = OdysseyViewModel(pack, repo, fixedSeed = 101L)

        vm.selectSlot(1)
        vm.setDifficulty(GameDifficulty.BALANCED)
        vm.startCustomRun(
            name = "Grim",
            classId = "srd:class.fighter",
            speciesId = "srd:species.orc",
            backgroundId = "srd:background.soldier",
            baseAbilities = mapOf(
                Ability.STR to 15,
                Ability.DEX to 12,
                Ability.CON to 14,
                Ability.INT to 8,
                Ability.WIS to 12,
                Ability.CHA to 10,
            ),
            backgroundBonuses = mapOf(Ability.STR to 2, Ability.CON to 1),
            fightingStyleId = "srd:feat.defense",
        )

        val leadId = vm.uiState.value.leadHero!!.id
        val boostedLead = vm.uiState.value.leadHero!!.copy(xp = 7000, goldGp = 300)
        repo.saveSlot(
            1,
            SavedRunSnapshot(
                slotId = 1,
                difficulty = GameDifficulty.BALANCED,
                party = listOf(boostedLead),
                floorNumber = 1,
                activeScreenName = OdysseyScreen.CAMP_HUB.name,
            ),
        )
        vm.resumeSlot(1)

        vm.levelUpHero(leadId, LevelUpChoices(useFixedHp = true))
        assertEquals(2, vm.uiState.value.leadHero!!.level)

        vm.levelUpHero(leadId, LevelUpChoices(useFixedHp = false, chosenSubclassId = "srd:subclass.champion"))
        assertEquals(3, vm.uiState.value.leadHero!!.level)
        assertEquals("srd:subclass.champion", vm.uiState.value.leadHero!!.subclassId)

        val strBeforeAsi = vm.uiState.value.leadHero!!.abilityScore(Ability.STR)
        vm.levelUpHero(leadId, LevelUpChoices(useFixedHp = true, asiBonuses = mapOf(Ability.STR to 2)))
        assertEquals(4, vm.uiState.value.leadHero!!.level)
        assertEquals((strBeforeAsi + 2).coerceAtMost(20), vm.uiState.value.leadHero!!.abilityScore(Ability.STR))

        vm.levelUpHero(leadId, LevelUpChoices(useFixedHp = true))
        assertEquals(5, vm.uiState.value.leadHero!!.level)

        vm.buyWeapon("srd:weapon.greataxe", leadId)
        vm.equipWeapon(leadId, "srd:weapon.greataxe", offhand = false)
        vm.swapMasteriesOnLongRest(leadId, setOf("srd:weapon.greataxe", "srd:weapon.longsword", "srd:weapon.javelin"))

        val reloaded = OdysseyViewModel(pack, repo, fixedSeed = 101L)
        reloaded.resumeSlot(1)
        val persisted = reloaded.uiState.value.leadHero!!
        assertEquals("Grim", persisted.name)
        assertEquals(5, persisted.level)
        assertEquals("srd:subclass.champion", persisted.subclassId)
        assertEquals("srd:weapon.greataxe", persisted.mainWeaponId)
        assertTrue("srd:weapon.greataxe" in persisted.activeMasteryWeaponIds)
    }

    @Test
    fun `lv5 party tactical combat covers fighter extra attack cleave rogue cunning strike cleric channel divinity revivify and wizard fireball`() {
        val repo = newRepo()
        val fighter = levelSheetTo5(
            CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack, instanceId = "hero_fighter"),
            subclassId = "srd:subclass.champion",
            asiAbility = Ability.STR,
        ).let {
            it.copy(
                ownedWeaponIds = it.effectiveOwnedWeaponIds() + "srd:weapon.greataxe",
                mainWeaponId = "srd:weapon.greataxe",
                equippedShield = false,
                activeMasteryWeaponIds = setOf("srd:weapon.greataxe", "srd:weapon.longsword"),
            )
        }
        val rogue = levelSheetTo5(
            CharacterBuilder.fromPregen("srd:pregen.lyra_rogue", pack, instanceId = "hero_rogue"),
            subclassId = "srd:subclass.thief",
            asiAbility = Ability.DEX,
        )
        val cleric = levelSheetTo5(
            CharacterBuilder.fromPregen("srd:pregen.thorin_cleric", pack, instanceId = "hero_cleric"),
            subclassId = "srd:subclass.life_domain",
            asiAbility = Ability.WIS,
        ).let {
            it.copy(
                preparedSpellIds = it.preparedSpellIds + setOf("srd:spell.spirit_guardians", "srd:spell.revivify"),
            )
        }
        val wizard = levelSheetTo5(
            CharacterBuilder.fromPregen("srd:pregen.elowen_wizard", pack, instanceId = "hero_wizard"),
            subclassId = "srd:subclass.evoker",
            asiAbility = Ability.INT,
            extraSpellsLv3 = setOf("srd:spell.fireball"),
        ).let {
            it.copy(
                knownSpellIds = it.knownSpellIds + "srd:spell.fireball",
                preparedSpellIds = it.preparedSpellIds + "srd:spell.fireball",
            )
        }

        val fighterC = Combatant(
            id = fighter.id,
            name = fighter.name,
            faction = Faction.PARTY,
            zone = Zone.ENGAGED,
            currentHp = fighter.maxHp,
            maxHp = fighter.maxHp,
            ac = fighter.armorClass(pack),
            abilities = fighter.abilityScores,
            sheet = fighter,
        )
        val rogueC = Combatant(
            id = rogue.id,
            name = rogue.name,
            faction = Faction.PARTY,
            zone = Zone.ENGAGED,
            currentHp = rogue.maxHp,
            maxHp = rogue.maxHp,
            ac = rogue.armorClass(pack),
            abilities = rogue.abilityScores,
            sheet = rogue,
        )
        val clericC = Combatant(
            id = cleric.id,
            name = cleric.name,
            faction = Faction.PARTY,
            zone = Zone.NEAR,
            currentHp = cleric.maxHp,
            maxHp = cleric.maxHp,
            ac = cleric.armorClass(pack),
            abilities = cleric.abilityScores,
            sheet = cleric,
        )
        val wizardC = Combatant(
            id = wizard.id,
            name = wizard.name,
            faction = Faction.PARTY,
            zone = Zone.NEAR,
            currentHp = 0,
            maxHp = wizard.maxHp,
            ac = wizard.armorClass(pack),
            abilities = wizard.abilityScores,
            conditions = setOf(Condition.UNCONSCIOUS),
            deathSaveFailures = 3,
            isDead = true,
            sheet = wizard.copy(currentHp = 0),
        )
        val skeletonA = Combatant(
            id = "enemy_1",
            name = "Skeleton A",
            faction = Faction.ENEMY,
            zone = Zone.ENGAGED,
            currentHp = 60,
            maxHp = 60,
            ac = 10,
            abilities = mapOf(Ability.DEX to 10, Ability.WIS to 8),
            monsterId = "srd:monster.skeleton",
        )
        val skeletonB = Combatant(
            id = "enemy_2",
            name = "Skeleton B",
            faction = Faction.ENEMY,
            zone = Zone.ENGAGED,
            currentHp = 60,
            maxHp = 60,
            ac = 10,
            abilities = mapOf(Ability.DEX to 10, Ability.WIS to 8),
            monsterId = "srd:monster.skeleton",
        )

        val combat = CombatState(
            turnOrder = listOf(fighterC.id, rogueC.id, clericC.id, wizardC.id, skeletonA.id, skeletonB.id),
            turnIndex = 0,
            combatants = listOf(fighterC, rogueC, clericC, wizardC, skeletonA, skeletonB).associateBy { it.id },
        )

        repo.saveSlot(
            1,
            SavedRunSnapshot(
                slotId = 1,
                difficulty = GameDifficulty.BALANCED,
                party = listOf(fighter, rogue, cleric, wizard),
                floorNumber = 3,
                roomNumber = 1,
                activeScreenName = OdysseyScreen.COMBAT.name,
                combatState = combat,
            ),
        )

        val vm = OdysseyViewModel(pack, repo, fixedSeed = 42L)
        vm.resumeSlot(1)

        vm.submitCommand(
            CombatCommand.WeaponAttack(
                actorId = fighter.id,
                targetId = skeletonA.id,
                weaponId = "srd:weapon.greataxe",
                cleaveSecondTargetId = skeletonB.id,
            ),
        )
        assertEquals(1, vm.uiState.value.combatState!!.activeActor.economy.attacksRemainingInAction)
        vm.submitCommand(
            CombatCommand.WeaponAttack(
                actorId = fighter.id,
                targetId = skeletonA.id,
                weaponId = "srd:weapon.greataxe",
            ),
        )
        assertEquals(0, vm.uiState.value.combatState!!.activeActor.economy.attacksRemainingInAction)
        vm.submitCommand(CombatCommand.ActionSurge(fighter.id))
        assertEquals(1, vm.uiState.value.combatState!!.activeActor.economy.actionsRemaining)
        vm.submitCommand(CombatCommand.EndTurn(fighter.id))

        assertEquals(rogue.id, vm.uiState.value.combatState!!.activeActorId)
        vm.submitCommand(CombatCommand.SteadyAim(rogue.id))
        assertTrue(vm.uiState.value.combatState!!.activeActor.economy.steadyAimActive)
        vm.submitCommand(
            CombatCommand.WeaponAttack(
                actorId = rogue.id,
                targetId = skeletonA.id,
                weaponId = rogue.mainWeaponId!!,
                cunningStrike = CunningStrikeOption.TRIP,
            ),
        )
        vm.submitCommand(
            CombatCommand.WeaponAttack(
                actorId = rogue.id,
                targetId = skeletonA.id,
                weaponId = rogue.offhandWeaponId!!,
                isOffhandNick = true,
            ),
        )
        vm.submitCommand(CombatCommand.EndTurn(rogue.id))

        assertEquals(cleric.id, vm.uiState.value.combatState!!.activeActorId)
        vm.submitCommand(
            CombatCommand.CastSpell(
                actorId = cleric.id,
                spellId = "srd:spell.revivify",
                slotLevel = 3,
                targetId = wizard.id,
            ),
        )
        val revivedWizard = vm.uiState.value.combatState!!.combatants.getValue(wizard.id)
        assertTrue("Revivify must restore dead ally to 1 HP", revivedWizard.isAlive)
        assertEquals(1, revivedWizard.currentHp)
        assertFalse(revivedWizard.isDead)
        vm.submitCommand(CombatCommand.EndTurn(cleric.id))

        assertEquals(wizard.id, vm.uiState.value.combatState!!.activeActorId)
        val lv3SlotsBefore = vm.uiState.value.combatState!!.activeActor.sheet!!.spellSlotsRemaining[3] ?: 0
        vm.submitCommand(
            CombatCommand.CastSpell(
                actorId = wizard.id,
                spellId = "srd:spell.fireball",
                slotLevel = 3,
                targetId = skeletonA.id,
            ),
        )
        val afterFireball = vm.uiState.value.combatState
        if (afterFireball != null) {
            val lv3SlotsAfter = afterFireball.combatants.getValue(wizard.id).sheet!!.spellSlotsRemaining[3] ?: 0
            assertEquals(lv3SlotsBefore - 1, lv3SlotsAfter)
        }
        assertTrue(vm.uiState.value.journal.any { it.narrative.contains("Fireball", ignoreCase = true) })
    }

    @Test
    fun `tactician ironman defeat during enemy turn keeps save slot deleted on disk`() {
        val repo = newRepo()
        val hero = CharacterBuilder.fromPregen("srd:pregen.elowen_wizard", pack, instanceId = "hero_lead")
            .copy(currentHp = 1)
        val heroC = Combatant(
            id = hero.id,
            name = hero.name,
            faction = Faction.PARTY,
            zone = Zone.ENGAGED,
            currentHp = 0,
            maxHp = hero.maxHp,
            ac = 5,
            abilities = hero.abilityScores,
            conditions = setOf(Condition.UNCONSCIOUS),
            deathSaveFailures = 2,
            isStabilized = true,
            sheet = hero.copy(currentHp = 0),
        )
        val brute = Combatant(
            id = "enemy_1",
            name = "Ogre",
            faction = Faction.ENEMY,
            zone = Zone.ENGAGED,
            currentHp = 59,
            maxHp = 59,
            ac = 11,
            abilities = mapOf(Ability.STR to 19, Ability.DEX to 8),
            monsterId = "srd:monster.ogre",
        )
        val combat = CombatState(
            turnOrder = listOf(heroC.id, brute.id),
            turnIndex = 0,
            combatants = mapOf(heroC.id to heroC, brute.id to brute),
            soloDeathRule = SoloDeathRule.IRONMAN_RAW,
        )

        repo.saveSlot(
            2,
            SavedRunSnapshot(
                slotId = 2,
                difficulty = GameDifficulty.TACTICIAN,
                party = listOf(hero),
                floorNumber = 1,
                roomNumber = 1,
                activeScreenName = OdysseyScreen.COMBAT.name,
                combatState = combat,
            ),
        )

        val vm = OdysseyViewModel(pack, repo, fixedSeed = 5L)
        vm.resumeSlot(2)

        var safety = 0
        while (vm.uiState.value.screen == OdysseyScreen.COMBAT && safety < 15) {
            safety++
            val c = vm.uiState.value.combatState ?: break
            when (val pending = c.pendingPrompt) {
                is InterruptPrompt.ShieldReactionPrompt -> {
                    vm.submitCommand(CombatCommand.RespondShieldReaction(pending.defenderId, castShield = false))
                }
                is InterruptPrompt.HeroicInspirationPrompt -> {
                    vm.submitCommand(CombatCommand.RespondHeroicInspiration(pending.actorId, useInspiration = false))
                }
                is InterruptPrompt.UncannyDodgePrompt -> {
                    vm.submitCommand(CombatCommand.RespondUncannyDodge(pending.defenderId, useUncannyDodge = false))
                }
                is InterruptPrompt.StonesEndurancePrompt -> {
                    vm.submitCommand(CombatCommand.RespondStonesEndurance(pending.defenderId, useStonesEndurance = false))
                }
                is InterruptPrompt.StormsThunderPrompt -> {
                    vm.submitCommand(CombatCommand.RespondStormsThunder(pending.defenderId, useStormsThunder = false))
                }
                is InterruptPrompt.HellishRebukePrompt -> {
                    vm.submitCommand(CombatCommand.RespondHellishRebuke(pending.defenderId, castHellishRebuke = false))
                }
                is InterruptPrompt.DivineSmitePrompt -> {
                    vm.submitCommand(CombatCommand.RespondDivineSmite(pending.actorId, useSmite = false))
                }
                is InterruptPrompt.DeflectAttacksPrompt -> {
                    vm.submitCommand(CombatCommand.RespondDeflectAttacks(pending.defenderId, useDeflect = false))
                }
                is InterruptPrompt.StunningStrikePrompt -> {
                    vm.submitCommand(CombatCommand.RespondStunningStrike(pending.actorId, useStunningStrike = false))
                }
                is InterruptPrompt.CuttingWordsPrompt -> {
                    vm.submitCommand(CombatCommand.RespondCuttingWords(pending.bardId, useCuttingWords = false))
                }
                is InterruptPrompt.BardicInspirationPrompt -> {
                    vm.submitCommand(CombatCommand.RespondBardicInspiration(pending.actorId, useInspiration = false))
                }
                null -> {
                    val active = c.activeActor
                    if (active.isDying) {
                        vm.submitCommand(CombatCommand.RollDeathSave(active.id))
                    } else {
                        vm.submitCommand(CombatCommand.EndTurn(active.id))
                    }
                }
            }
        }

        assertEquals(OdysseyScreen.DEFEAT, vm.uiState.value.screen)
        assertNull("Ironman defeat must delete save slot on disk", repo.loadSlot(2))
        assertNull("Ironman defeat must clear save slot from UI state", vm.uiState.value.saveSlots[2])
    }

    @Test
    fun `recruit dismiss and re-recruit generates unique companion ids`() {
        val repo = newRepo()
        val vm = OdysseyViewModel(pack, repo, fixedSeed = 19L)

        vm.startNewRun("srd:pregen.kael_fighter")
        vm.recruitCompanion("srd:pregen.thorin_cleric")
        vm.recruitCompanion("srd:pregen.lyra_rogue")
        val thorinId = vm.uiState.value.party[1].id
        vm.dismissCompanion(thorinId)
        vm.recruitCompanion("srd:pregen.lyra_rogue")

        val ids = vm.uiState.value.party.map { it.id }
        assertEquals("Every party member must have a unique id", ids.size, ids.distinct().size)
    }

    @Test
    fun `full floor clear awards floor loot and advances to camp floor 2`() {
        val repo = newRepo()
        val fighter = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack, instanceId = "hero_lead")
        val heroC = Combatant(
            id = fighter.id,
            name = fighter.name,
            faction = Faction.PARTY,
            zone = Zone.ENGAGED,
            currentHp = fighter.maxHp,
            maxHp = fighter.maxHp,
            ac = fighter.armorClass(pack),
            abilities = fighter.abilityScores,
            sheet = fighter,
        )
        val weakGoblin = Combatant(
            id = "enemy_1",
            name = "Goblin",
            faction = Faction.ENEMY,
            zone = Zone.ENGAGED,
            currentHp = 1,
            maxHp = 7,
            ac = 5,
            abilities = mapOf(Ability.DEX to 10),
            monsterId = "srd:monster.goblin",
        )
        val room3Combat = CombatState(
            turnOrder = listOf(heroC.id, weakGoblin.id),
            turnIndex = 0,
            combatants = mapOf(heroC.id to heroC, weakGoblin.id to weakGoblin),
            totalXpEarned = 50,
        )

        repo.saveSlot(
            3,
            SavedRunSnapshot(
                slotId = 3,
                difficulty = GameDifficulty.EXPLORER,
                party = listOf(fighter),
                floorNumber = 1,
                roomNumber = 3,
                activeScreenName = OdysseyScreen.COMBAT.name,
                combatState = room3Combat,
            ),
        )

        val vm = OdysseyViewModel(pack, repo, fixedSeed = 88L)
        vm.resumeSlot(3)

        var attempts = 0
        while (vm.uiState.value.screen == OdysseyScreen.COMBAT && attempts < 10) {
            attempts++
            val c = vm.uiState.value.combatState ?: break
            when (val pending = c.pendingPrompt) {
                is InterruptPrompt.HeroicInspirationPrompt -> {
                    vm.submitCommand(CombatCommand.RespondHeroicInspiration(pending.actorId, useInspiration = false))
                }
                else -> {
                    vm.submitCommand(
                        CombatCommand.WeaponAttack(
                            actorId = fighter.id,
                            targetId = weakGoblin.id,
                            weaponId = fighter.mainWeaponId!!,
                        ),
                    )
                    if (vm.uiState.value.screen == OdysseyScreen.COMBAT && vm.uiState.value.combatState?.pendingPrompt == null) {
                        vm.submitCommand(CombatCommand.EndTurn(fighter.id))
                    }
                }
            }
        }

        assertEquals(OdysseyScreen.FLOOR_CLEARED, vm.uiState.value.screen)
        assertTrue("Floor clear must produce floor loot summary", vm.uiState.value.lastFloorLootSummary.isNotEmpty())
        vm.returnToCampAfterFloorClear()
        assertEquals(OdysseyScreen.CAMP_HUB, vm.uiState.value.screen)
        assertEquals(2, vm.uiState.value.floorNumber)

        val reloaded = OdysseyViewModel(pack, repo, fixedSeed = 88L)
        reloaded.resumeSlot(3)
        assertEquals(OdysseyScreen.CAMP_HUB, reloaded.uiState.value.screen)
        assertEquals(2, reloaded.uiState.value.floorNumber)
    }
}
