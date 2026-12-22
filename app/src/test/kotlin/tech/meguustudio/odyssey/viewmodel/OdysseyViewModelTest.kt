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
import tech.meguustudio.odyssey.ui.components.computeTurnCoachHint
import java.io.File

class OdysseyViewModelTest {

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

    @Test
    fun `save and resume across 3 independent slots persists hero floor and difficulty`() {
        val repo = newRepo()
        val vm = OdysseyViewModel(pack, repo, fixedSeed = 42L)

        vm.selectSlot(1)
        vm.setDifficulty(GameDifficulty.EXPLORER)
        vm.startNewRun("srd:pregen.kael_fighter")
        vm.returnToCampAfterFloorClear()

        vm.returnToHeroSelect()
        vm.selectSlot(2)
        vm.setDifficulty(GameDifficulty.BALANCED)
        vm.startNewRun("srd:pregen.lyra_rogue")

        vm.returnToHeroSelect()
        vm.selectSlot(3)
        vm.setDifficulty(GameDifficulty.TACTICIAN)
        vm.startNewRun("srd:pregen.elowen_wizard")

        val reloaded = OdysseyViewModel(pack, repo, fixedSeed = 42L)
        reloaded.resumeSlot(1)
        assertEquals("Kael", reloaded.uiState.value.leadHero?.name)
        assertEquals(2, reloaded.uiState.value.floorNumber)
        assertEquals(GameDifficulty.EXPLORER, reloaded.uiState.value.difficulty)

        reloaded.resumeSlot(2)
        assertEquals("Lyra", reloaded.uiState.value.leadHero?.name)
        assertEquals(1, reloaded.uiState.value.floorNumber)
        assertEquals(GameDifficulty.BALANCED, reloaded.uiState.value.difficulty)

        reloaded.resumeSlot(3)
        assertEquals("Elowen", reloaded.uiState.value.leadHero?.name)
        assertEquals(GameDifficulty.TACTICIAN, reloaded.uiState.value.difficulty)
    }

    @Test
    fun `auto ally companion turns execute seamlessly without deadlocking`() {
        val repo = newRepo()
        val vm = OdysseyViewModel(pack, repo, fixedSeed = 7L)

        vm.setDifficulty(GameDifficulty.BALANCED)
        vm.startNewRun("srd:pregen.kael_fighter")
        vm.recruitCompanion("srd:pregen.thorin_cleric")
        val allyId = vm.uiState.value.party[1].id
        vm.toggleAutoAlly(allyId, true)
        assertTrue(vm.uiState.value.party[1].autoAlly)

        vm.descendToFloor()

        var guard = 0
        while (guard < 30) {
            guard++
            val st = vm.uiState.value
            if (st.screen != OdysseyScreen.COMBAT) break
            val combat = st.combatState ?: break
            when (val pending = combat.pendingPrompt) {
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
                    val actor = combat.activeActor
                    assertFalse("Active manual turn should never belong to an Auto-Ally", actor.autoAlly)
                    if (actor.isDying) {
                        vm.submitCommand(CombatCommand.RollDeathSave(actor.id))
                    } else {
                        vm.submitCommand(CombatCommand.EndTurn(actor.id))
                    }
                }
            }
        }
        assertTrue(guard <= 30)
        assertTrue(vm.uiState.value.journal.size >= 3)
    }

    @Test
    fun `level up camp gear equip spell prep and mastery swap persist cleanly`() {
        val repo = newRepo()
        val fighter = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack, instanceId = "hero_lead")
            .copy(xp = 300, goldGp = 200)
        val wizard = CharacterBuilder.fromPregen("srd:pregen.elowen_wizard", pack, instanceId = "comp_wizard")
            .copy(xp = 300)
        repo.saveSlot(
            1,
            SavedRunSnapshot(
                slotId = 1,
                party = listOf(fighter, wizard),
                floorNumber = 2,
                activeScreenName = OdysseyScreen.CAMP_HUB.name,
            ),
        )

        val vm = OdysseyViewModel(pack, repo, fixedSeed = 99L)
        vm.resumeSlot(1)

        vm.levelUpHero("hero_lead", LevelUpChoices(useFixedHp = true))
        assertEquals(2, vm.uiState.value.party[0].level)

        vm.levelUpHero("comp_wizard", LevelUpChoices(useFixedHp = true, newlyLearnedSpellIds = setOf("srd:spell.burning_hands")))
        assertEquals(2, vm.uiState.value.party[1].level)

        vm.buyWeapon("srd:weapon.dagger", "hero_lead")
        vm.equipWeapon("hero_lead", "srd:weapon.dagger", offhand = false)
        assertEquals("srd:weapon.dagger", vm.uiState.value.party[0].mainWeaponId)

        vm.swapMasteriesOnLongRest("hero_lead", setOf("srd:weapon.dagger", "srd:weapon.longsword"))
        assertEquals(setOf("srd:weapon.dagger", "srd:weapon.longsword"), vm.uiState.value.party[0].activeMasteryWeaponIds)

        val wizardPrep = setOf("srd:spell.fire_bolt", "srd:spell.shield", "srd:spell.magic_missile", "srd:spell.burning_hands", "srd:spell.mage_armor")
        vm.prepareSpells("comp_wizard", wizardPrep)
        assertEquals(wizardPrep, vm.uiState.value.party[1].preparedSpellIds)

        val vmReloaded = OdysseyViewModel(pack, repo, fixedSeed = 99L)
        vmReloaded.resumeSlot(1)
        assertEquals(2, vmReloaded.uiState.value.party[0].level)
        assertEquals("srd:weapon.dagger", vmReloaded.uiState.value.party[0].mainWeaponId)
        assertEquals(wizardPrep, vmReloaded.uiState.value.party[1].preparedSpellIds)
    }

    @Test
    fun `between rooms hit dice stepper and wizard arcane recovery update party state`() {
        val repo = newRepo()
        val wizardBase = CharacterBuilder.fromPregen("srd:pregen.elowen_wizard", pack, instanceId = "hero_lead")
            .copy(xp = 900)
            .levelUp(pack)
            .levelUp(pack)
        val damagedWizard = wizardBase.copy(
            currentHp = 5,
            spellSlotsRemaining = mapOf(1 to 1, 2 to 0),
        )
        repo.saveSlot(
            1,
            SavedRunSnapshot(
                slotId = 1,
                party = listOf(damagedWizard),
                floorNumber = 2,
                roomNumber = 1,
                activeScreenName = OdysseyScreen.BETWEEN_ROOMS.name,
            ),
        )

        val vm = OdysseyViewModel(pack, repo, fixedSeed = 11L)
        vm.resumeSlot(1)
        assertEquals(OdysseyScreen.BETWEEN_ROOMS, vm.uiState.value.screen)

        vm.shortRestBetweenRooms(mapOf("hero_lead" to 2))
        val afterRest = vm.uiState.value.leadHero!!
        assertEquals(1, afterRest.hitDiceRemaining)
        assertTrue(afterRest.currentHp > 5)
        assertEquals(1, vm.uiState.value.shortRestsUsedThisFloor)

        vm.useArcaneRecovery("hero_lead", listOf(2))
        val afterRecovery = vm.uiState.value.leadHero!!
        assertEquals(1, afterRecovery.spellSlotsRemaining[2])
        assertEquals(0, afterRecovery.featureUsesRemaining["arcane_recovery"])
    }

    @Test
    fun `turn coach covers prone stand up darkness torch extra attack and death saves`() {
        val repo = newRepo()
        val humanFighter = CharacterBuilder.createCustom(
            name = "Aldric",
            classId = "srd:class.fighter",
            speciesId = "srd:species.human",
            backgroundId = "srd:background.soldier",
            baseAbilities = mapOf(
                Ability.STR to 16,
                Ability.DEX to 12,
                Ability.CON to 14,
                Ability.INT to 10,
                Ability.WIS to 12,
                Ability.CHA to 8,
            ),
            backgroundBonuses = mapOf(Ability.STR to 2, Ability.CON to 1),
            pack = pack,
            instanceId = "hero_lead",
        )
        val goblin = Combatant(
            id = "enemy_1",
            name = "Goblin",
            faction = Faction.ENEMY,
            zone = Zone.ENGAGED,
            currentHp = 7,
            maxHp = 7,
            ac = 13,
            abilities = mapOf(Ability.DEX to 14),
            monsterId = "srd:monster.goblin",
        )

        fun buildActor(
            hp: Int = humanFighter.maxHp,
            conditions: Set<Condition> = emptySet(),
            economy: TurnEconomy = TurnEconomy(),
        ): Combatant = Combatant(
            id = humanFighter.id,
            name = humanFighter.name,
            faction = Faction.PARTY,
            zone = Zone.ENGAGED,
            currentHp = hp,
            maxHp = humanFighter.maxHp,
            ac = humanFighter.armorClass(pack),
            abilities = humanFighter.abilityScores,
            hasDarkvision = false,
            conditions = conditions,
            economy = economy,
            sheet = humanFighter,
        )

        val proneActor = buildActor(conditions = setOf(Condition.PRONE))
        val proneState = OdysseyUiState(
            pack = pack,
            combatState = CombatState(
                turnOrder = listOf(proneActor.id, goblin.id),
                combatants = mapOf(proneActor.id to proneActor, goblin.id to goblin),
            ),
        )
        assertEquals("You are Prone", computeTurnCoachHint(proneState, proneActor, pack)?.title)

        val darkActor = buildActor()
        val darkState = OdysseyUiState(
            pack = pack,
            combatState = CombatState(
                turnOrder = listOf(darkActor.id, goblin.id),
                combatants = mapOf(darkActor.id to darkActor, goblin.id to goblin),
                terrainTags = setOf(TerrainTag.DIM_LIGHT_OR_DARKNESS),
            ),
        )
        assertEquals("Room is dark", computeTurnCoachHint(darkState, darkActor, pack)?.title)

        val extraActor = buildActor(economy = TurnEconomy(actionsRemaining = 0, attacksRemainingInAction = 1))
        val extraState = OdysseyUiState(
            pack = pack,
            combatState = CombatState(
                turnOrder = listOf(extraActor.id, goblin.id),
                combatants = mapOf(extraActor.id to extraActor, goblin.id to goblin),
            ),
        )
        assertEquals("Extra Attack ready", computeTurnCoachHint(extraState, extraActor, pack)?.title)

        val dyingActor = buildActor(hp = 0)
        val dyingState = OdysseyUiState(
            pack = pack,
            combatState = CombatState(
                turnOrder = listOf(dyingActor.id, goblin.id),
                combatants = mapOf(dyingActor.id to dyingActor, goblin.id to goblin),
                soloDeathRule = SoloDeathRule.IRONMAN_RAW,
            ),
        )
        assertNull(computeTurnCoachHint(dyingState, dyingActor, pack))

        val grappledActor = buildActor().copy(grappledByActorId = goblin.id)
        val grappledState = OdysseyUiState(
            pack = pack,
            combatState = CombatState(
                turnOrder = listOf(grappledActor.id, goblin.id),
                combatants = mapOf(grappledActor.id to grappledActor, goblin.id to goblin),
            ),
        )
        assertEquals("You are Grappled", computeTurnCoachHint(grappledState, grappledActor, pack)?.title)

        val bram = CharacterBuilder.fromPregen("srd:pregen.bram_barbarian", pack, instanceId = "hero_bram")
        val bramActor = Combatant(
            id = bram.id, name = bram.name, faction = Faction.PARTY, zone = Zone.ENGAGED,
            currentHp = bram.maxHp, maxHp = bram.maxHp, ac = bram.armorClass(pack),
            abilities = bram.abilityScores, sheet = bram,
        )
        val bramState = OdysseyUiState(
            pack = pack,
            combatState = CombatState(
                turnOrder = listOf(bramActor.id, goblin.id),
                combatants = mapOf(bramActor.id to bramActor, goblin.id to goblin),
            ),
        )
        assertEquals("Start Rage first", computeTurnCoachHint(bramState, bramActor, pack)?.title)

        val maren = CharacterBuilder.fromPregen("srd:pregen.maren_ranger", pack, instanceId = "hero_maren")
        val marenActor = Combatant(
            id = maren.id, name = maren.name, faction = Faction.PARTY, zone = Zone.ENGAGED,
            currentHp = maren.maxHp, maxHp = maren.maxHp, ac = maren.armorClass(pack),
            abilities = maren.abilityScores, sheet = maren,
        )
        val marenState = OdysseyUiState(
            pack = pack,
            combatState = CombatState(
                turnOrder = listOf(marenActor.id, goblin.id),
                combatants = mapOf(marenActor.id to marenActor, goblin.id to goblin),
            ),
        )
        assertEquals("Mark your quarry", computeTurnCoachHint(marenState, marenActor, pack)?.title)

        val perrinLv2 = CharacterBuilder.fromPregen("srd:pregen.perrin_monk", pack, instanceId = "hero_perrin")
            .copy(xp = 300).levelUp(pack)
        val perrinActor = Combatant(
            id = perrinLv2.id, name = perrinLv2.name, faction = Faction.PARTY, zone = Zone.ENGAGED,
            currentHp = perrinLv2.maxHp, maxHp = perrinLv2.maxHp, ac = perrinLv2.armorClass(pack),
            abilities = perrinLv2.abilityScores, sheet = perrinLv2,
        )
        val perrinState = OdysseyUiState(
            pack = pack,
            combatState = CombatState(
                turnOrder = listOf(perrinActor.id, goblin.id),
                combatants = mapOf(perrinActor.id to perrinActor, goblin.id to goblin),
            ),
        )
        assertEquals("Flurry of Blows ready", computeTurnCoachHint(perrinState, perrinActor, pack)?.title)
    }
}
