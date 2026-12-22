package tech.meguustudio.odyssey.viewmodel

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tech.meguustudio.odyssey.data.PocketDmRepository
import tech.meguustudio.odyssey.data.TabletopCharacterRepository
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.dm.DmCombatantSide
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.rules.Ability
import tech.meguustudio.odyssey.engine.rules.Condition
import tech.meguustudio.odyssey.engine.rules.EncounterDifficulty
import java.io.File

class PocketDmViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val corePack: ContentPack by lazy {
        val dir = listOf(
            File("content-packs/pack_srd_5_2_1_core"),
            File("../content-packs/pack_srd_5_2_1_core"),
        ).first { it.isDirectory }
        val files = dir.listFiles { f -> f.isFile && f.extension == "json" }
            ?.associate { it.name to it.readText(Charsets.UTF_8) }
            .orEmpty()
        ContentPackLoader.loadFromJsonMap(files)
    }

    @Test
    fun `creates encounter adds heroes and monsters rolls initiative and tracks turns`() {
        val dmDir = tempFolder.newFolder()
        val dmRepo = PocketDmRepository(dmDir)
        var now = 10_000L
        val dmVm = PocketDmViewModel(corePack, dmRepo, fixedSeed = 123L, clockMs = { now++ })
        val charVm = ModeBCharactersViewModel(corePack, TabletopCharacterRepository(tempFolder.newFolder()), fixedSeed = 12L)

        val hero = charVm.createCharacter(
            CharacterCreationDraft(
                name = "Lina",
                classId = "srd:class.paladin",
                targetLevel = 3,
                speciesId = "srd:species.human",
                backgroundId = "srd:background.soldier",
                baseAbilities = CharacterBuilder.recommendedAssignment("srd:class.paladin", CharacterBuilder.STANDARD_ARRAY),
                backgroundBonuses = mapOf(Ability.STR to 2, Ability.CON to 1),
            ),
        )
        val goblin = corePack.monsters.values.first { it.name.equals("Goblin Warrior", ignoreCase = true) || it.name.contains("Goblin", ignoreCase = true) }

        val enc = dmVm.createEncounter("Road ambush")
        dmVm.addPartyHero(enc.id, hero)
        dmVm.addMonster(enc.id, goblin, rollHp = false)
        dmVm.addMonster(enc.id, goblin, rollHp = false)
        dmVm.addCustomCombatant(enc.id, "Guard Captain", DmCombatantSide.NPC, maxHp = 28, ac = 15, initiativeBonus = 1, xp = 0)

        var state = dmVm.uiState.value.selectedEncounter!!
        assertEquals(4, state.combatants.size)
        dmVm.rollAllInitiatives(enc.id)
        dmVm.startEncounter(enc.id)
        state = dmVm.uiState.value.selectedEncounter!!
        assertTrue(state.started)
        assertEquals(1, state.round)
        assertEquals(0, state.activeIndex)

        repeat(4) { dmVm.nextTurn(enc.id) }
        state = dmVm.uiState.value.selectedEncounter!!
        assertEquals(2, state.round)
        assertEquals(0, state.activeIndex)

        dmVm.previousTurn(enc.id)
        state = dmVm.uiState.value.selectedEncounter!!
        assertEquals(1, state.round)
        assertEquals(3, state.activeIndex)

        val reloaded = PocketDmRepository(dmDir).loadAll()
        assertEquals(1, reloaded.size)
        assertEquals("Road ambush", reloaded.first().name)
        assertEquals(4, reloaded.first().combatants.size)
    }

    @Test
    fun `damage absorbs temp hp prompts concentration dc and rolls monster actions`() {
        val dmVm = PocketDmViewModel(corePack, PocketDmRepository(tempFolder.newFolder()), fixedSeed = 55L)
        val charVm = ModeBCharactersViewModel(corePack, TabletopCharacterRepository(tempFolder.newFolder()), fixedSeed = 22L)
        val wizard = charVm.createCharacter(
            CharacterCreationDraft(
                name = "Alden",
                classId = "srd:class.wizard",
                targetLevel = 5,
                speciesId = "srd:species.human",
                backgroundId = "srd:background.sage",
                baseAbilities = CharacterBuilder.recommendedAssignment("srd:class.wizard", CharacterBuilder.STANDARD_ARRAY),
                backgroundBonuses = mapOf(Ability.INT to 2, Ability.CON to 1),
            ),
        )
        val enc = dmVm.createEncounter("Tower skirmish")
        dmVm.addPartyHero(enc.id, wizard)
        val heroCombatant = dmVm.uiState.value.selectedEncounter!!.combatants.first()

        dmVm.setConcentration(enc.id, heroCombatant.id, "Haste")
        dmVm.setTempHp(enc.id, heroCombatant.id, 4)
        dmVm.applyDamage(enc.id, heroCombatant.id, 28)

        val prompt = dmVm.uiState.value.concentrationPrompt
        assertNotNull(prompt)
        assertEquals("Haste", prompt!!.spellName)
        assertEquals(24, prompt.damageTaken)
        assertEquals(12, prompt.dc)

        dmVm.dismissConcentrationPrompt()
        assertNull(dmVm.uiState.value.concentrationPrompt)

        dmVm.toggleCondition(enc.id, heroCombatant.id, Condition.POISONED)
        assertTrue(Condition.POISONED in dmVm.uiState.value.selectedEncounter!!.combatants.first().conditions)

        val ogre = corePack.monsters.values.first { it.name.equals("Ogre", ignoreCase = true) }
        dmVm.addMonster(enc.id, ogre)
        val budget = dmVm.uiState.value.selectedBudget!!
        assertEquals(ogre.xp, budget.totalMonsterXp)
        assertNull(budget.difficulty)
        assertEquals("Trivial", budget.ratingLabel)

        dmVm.addMonster(enc.id, ogre)
        val moderateBudget = dmVm.uiState.value.selectedBudget!!
        assertEquals(ogre.xp * 2, moderateBudget.totalMonsterXp)
        assertEquals(EncounterDifficulty.MODERATE, moderateBudget.difficulty)

        val abilityRoll = dmVm.rollMonsterAbility(ogre, Ability.STR)
        assertTrue(abilityRoll.breakdown.contains("Ogre STR"))
        val firstAction = ogre.actionEntries.first()
        val actionRoll = dmVm.rollMonsterActionText(ogre, firstAction.name, firstAction.text)
        assertTrue(actionRoll.breakdown.contains("Ogre"))
    }
}
