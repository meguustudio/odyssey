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

class WaveAViewModelTest {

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
    fun `all four wave A pregens launch with expected lineage and class resources`() {
        val repo = newRepo()
        val vm = OdysseyViewModel(pack, repo, fixedSeed = 1L)

        vm.startNewRun("srd:pregen.bram_barbarian")
        val bram = vm.uiState.value.leadHero!!
        assertEquals("Bram", bram.name)
        assertEquals("STONES_ENDURANCE", bram.speciesLineageId)
        assertEquals(2, bram.rageUsesRemaining)

        vm.startNewRun("srd:pregen.sora_paladin")
        val sora = vm.uiState.value.leadHero!!
        assertEquals("Sora", sora.name)
        assertEquals("gold", sora.speciesLineageId)
        assertEquals(5, sora.layOnHandsPool)
        assertTrue(DamageType.FIRE in sora.effectiveDamageResistances(pack))

        vm.startNewRun("srd:pregen.maren_ranger")
        val maren = vm.uiState.value.leadHero!!
        assertEquals("Maren", maren.name)
        assertEquals("infernal", maren.speciesLineageId)
        assertEquals(Ability.WIS, maren.speciesSpellAbility)
        assertEquals(2, maren.favoredEnemyFreeCasts)
        assertTrue("srd:spell.hunters_mark" in maren.preparedSpellIds)

        vm.startNewRun("srd:pregen.perrin_monk")
        val perrin = vm.uiState.value.leadHero!!
        assertEquals("Perrin", perrin.name)
        assertEquals("srd:species.halfling", perrin.speciesId)
    }

    @Test
    fun `custom tiefling ranger with lineage starting spells and lv2 to lv4 choices persists`() {
        val repo = newRepo()
        val vm = OdysseyViewModel(pack, repo, fixedSeed = 7L)

        vm.startCustomRun(
            name = "Vex",
            classId = "srd:class.ranger",
            speciesId = "srd:species.tiefling",
            backgroundId = "srd:background.criminal",
            baseAbilities = mapOf(
                Ability.STR to 10,
                Ability.DEX to 15,
                Ability.CON to 13,
                Ability.INT to 12,
                Ability.WIS to 14,
                Ability.CHA to 8,
            ),
            backgroundBonuses = mapOf(Ability.DEX to 2, Ability.CON to 1),
            fightingStyleId = null,
            speciesLineageId = "infernal",
            speciesSpellAbility = Ability.WIS,
            startingPreparedSpellIds = setOf("srd:spell.cure_wounds", "srd:spell.fog_cloud"),
        )

        val lead = vm.uiState.value.leadHero!!
        assertEquals("infernal", lead.speciesLineageId)
        assertEquals(Ability.WIS, lead.speciesSpellAbility)
        assertTrue("srd:spell.hunters_mark" in lead.preparedSpellIds)
        assertTrue("srd:spell.cure_wounds" in lead.preparedSpellIds)
        assertTrue("srd:spell.fog_cloud" in lead.preparedSpellIds)

        repo.saveSlot(
            1,
            SavedRunSnapshot(
                slotId = 1,
                party = listOf(lead.copy(xp = 3000)),
                floorNumber = 1,
                activeScreenName = OdysseyScreen.CAMP_HUB.name,
            ),
        )
        vm.resumeSlot(1)

        vm.levelUpHero(
            lead.id,
            LevelUpChoices(
                useFixedHp = true,
                chosenFightingStyleId = "srd:feat.archery",
                chosenExpertiseSkill = Skill.STEALTH,
            ),
        )
        assertTrue("srd:feat.archery" in vm.uiState.value.leadHero!!.featIds)
        assertTrue(Skill.STEALTH in vm.uiState.value.leadHero!!.skillExpertise)

        vm.levelUpHero(
            lead.id,
            LevelUpChoices(
                useFixedHp = true,
                chosenSubclassId = "srd:subclass.hunter",
                chosenHunterPrey = HunterPreyChoice.HORDE_BREAKER,
            ),
        )
        assertEquals(HunterPreyChoice.HORDE_BREAKER, vm.uiState.value.leadHero!!.rangerHunterPreyChoice)

        val dexBefore = vm.uiState.value.leadHero!!.abilityScore(Ability.DEX)
        vm.levelUpHero(
            lead.id,
            LevelUpChoices(
                useFixedHp = true,
                chosenFeatId = "srd:feat.grappler",
                chosenFeatAbilityBonus = Ability.DEX,
            ),
        )
        assertTrue("srd:feat.grappler" in vm.uiState.value.leadHero!!.featIds)
        assertEquals(dexBefore + 1, vm.uiState.value.leadHero!!.abilityScore(Ability.DEX))

        vm.shortRestBetweenRooms(
            hitDiceByHeroId = emptyMap(),
            hunterPreyByHeroId = mapOf(lead.id to HunterPreyChoice.COLOSSUS_SLAYER),
        )
        assertEquals(HunterPreyChoice.COLOSSUS_SLAYER, vm.uiState.value.leadHero!!.rangerHunterPreyChoice)
    }

    @Test
    fun `wave A combat commands rage lay on hands unarmed grapple and monk flurry run through viewModel`() {
        val repo = newRepo()
        val bram = CharacterBuilder.fromPregen("srd:pregen.bram_barbarian", pack, instanceId = "hero_bram")
        val sora = CharacterBuilder.fromPregen("srd:pregen.sora_paladin", pack, instanceId = "hero_sora")
            .copy(currentHp = 6)
        val perrin = CharacterBuilder.fromPregen("srd:pregen.perrin_monk", pack, instanceId = "hero_perrin")
            .copy(xp = 300).levelUp(pack)

        val bramC = Combatant(
            id = bram.id, name = bram.name, faction = Faction.PARTY, zone = Zone.ENGAGED,
            currentHp = bram.maxHp, maxHp = bram.maxHp, ac = bram.armorClass(pack),
            abilities = bram.abilityScores, sheet = bram,
        )
        val soraC = Combatant(
            id = sora.id, name = sora.name, faction = Faction.PARTY, zone = Zone.ENGAGED,
            currentHp = sora.currentHp, maxHp = sora.maxHp, ac = sora.armorClass(pack),
            abilities = sora.abilityScores, sheet = sora,
        )
        val perrinC = Combatant(
            id = perrin.id, name = perrin.name, faction = Faction.PARTY, zone = Zone.ENGAGED,
            currentHp = perrin.maxHp, maxHp = perrin.maxHp, ac = perrin.armorClass(pack),
            abilities = perrin.abilityScores, sheet = perrin,
        )
        val orc = Combatant(
            id = "enemy_1", name = "Goblin", faction = Faction.ENEMY, zone = Zone.ENGAGED,
            currentHp = 40, maxHp = 40, ac = 10,
            abilities = mapOf(Ability.STR to 8, Ability.DEX to 8),
            monsterId = "srd:monster.goblin",
        )
        val combat = CombatState(
            turnOrder = listOf(bramC.id, soraC.id, perrinC.id, orc.id),
            turnIndex = 0,
            combatants = listOf(bramC, soraC, perrinC, orc).associateBy { it.id },
        )
        repo.saveSlot(
            1,
            SavedRunSnapshot(
                slotId = 1,
                party = listOf(bram, sora, perrin),
                floorNumber = 1,
                roomNumber = 1,
                activeScreenName = OdysseyScreen.COMBAT.name,
                combatState = combat,
            ),
        )

        val vm = OdysseyViewModel(pack, repo, fixedSeed = 3L)
        vm.resumeSlot(1)

        vm.submitCommand(CombatCommand.EnterRage(bramC.id))
        assertTrue(vm.uiState.value.combatState!!.combatants.getValue(bramC.id).raging)

        vm.toggleUnarmedStrip()
        assertTrue(vm.uiState.value.unarmedStripArmed)
        vm.selectUnarmedMode(UnarmedStrikeMode.GRAPPLE)
        vm.submitCommand(CombatCommand.UnarmedStrike(bramC.id, orc.id, UnarmedStrikeMode.GRAPPLE))
        vm.submitCommand(CombatCommand.EndTurn(bramC.id))

        assertEquals(soraC.id, vm.uiState.value.combatState!!.activeActorId)
        vm.submitCommand(CombatCommand.LayOnHands(soraC.id, soraC.id, LayOnHandsMode.HEAL, 5))
        assertEquals(sora.currentHp + 5, vm.uiState.value.combatState!!.combatants.getValue(soraC.id).currentHp)
        vm.submitCommand(CombatCommand.EndTurn(soraC.id))

        assertEquals(perrinC.id, vm.uiState.value.combatState!!.activeActorId)
        vm.submitCommand(CombatCommand.MonkFocusAction(perrinC.id, MonkFocusActionMode.FLURRY_OF_BLOWS, orc.id))
        val pending = vm.uiState.value.combatState?.pendingPrompt
        if (pending is InterruptPrompt.StunningStrikePrompt) {
            vm.submitCommand(CombatCommand.RespondStunningStrike(pending.actorId, useStunningStrike = false))
        }
        val focusAfter = vm.uiState.value.combatState?.combatants?.getValue(perrinC.id)?.sheet?.focusPointsRemaining
        assertEquals(1, focusAfter)
    }

    @Test
    fun `legacy v031 save json without tone deserializes cleanly via repository`() {
        val dir = tempFolder.newFolder()
        val repo = LocalSaveRepository(dir)
        val kael = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack, instanceId = "hero_lead")
        val legacyFile = File(dir, "slot_1.json")
        val json = SavedRunSnapshot.encode(
            SavedRunSnapshot(
                slotId = 1,
                party = listOf(kael),
                floorNumber = 1,
                activeScreenName = OdysseyScreen.CAMP_HUB.name,
                journalTail = listOf(CombatEvent(narrative = "Legacy camp log.")),
            )
        ).replace("\"tone\":\"STANDARD\",", "").replace(",\"tone\":\"STANDARD\"", "")
        legacyFile.writeText(json, Charsets.UTF_8)

        val vm = OdysseyViewModel(pack, repo, fixedSeed = 9L)
        vm.resumeSlot(1)
        assertEquals("Kael", vm.uiState.value.leadHero?.name)
        assertEquals(CombatEventTone.STANDARD, vm.uiState.value.journal.single().tone)
    }
}
