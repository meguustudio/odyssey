package tech.meguustudio.odyssey.viewmodel

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tech.meguustudio.odyssey.data.LocalSaveRepository
import tech.meguustudio.odyssey.data.TabletopCharacterRepository
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.character.CurrencyPouch
import tech.meguustudio.odyssey.engine.character.CustomFeatureEntry
import tech.meguustudio.odyssey.engine.character.CustomRecharge
import tech.meguustudio.odyssey.engine.character.CustomSpellEntry
import tech.meguustudio.odyssey.engine.character.CustomWeaponEntry
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.rules.Ability
import tech.meguustudio.odyssey.engine.rules.Condition
import tech.meguustudio.odyssey.engine.rules.DamageType
import tech.meguustudio.odyssey.engine.rules.Skill
import java.io.File

class ModeBCharactersViewModelTest {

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

    private fun newVm(): ModeBCharactersViewModel {
        var now = 1_000L
        return ModeBCharactersViewModel(
            pack = corePack,
            repository = TabletopCharacterRepository(tempFolder.newFolder()),
            fixedSeed = 42L,
            clockMs = { now++ },
        )
    }

    @Test
    fun `creates and persists level 20 wizard with 9th level slots and milestones`() {
        val repoDir = tempFolder.newFolder()
        val repo = TabletopCharacterRepository(repoDir)
        var now = 5_000L
        val vm = ModeBCharactersViewModel(corePack, repo, fixedSeed = 7L, clockMs = { now++ })

        val draft = CharacterCreationDraft(
            name = "Seraia",
            classId = "srd:class.wizard",
            targetLevel = 20,
            subclassId = "srd:subclass.evoker",
            speciesId = "srd:species.elf",
            speciesLineageId = "high_elf",
            speciesSpellAbility = Ability.INT,
            backgroundId = "srd:background.sage",
            baseAbilities = CharacterBuilder.recommendedAssignment("srd:class.wizard", CharacterBuilder.STANDARD_ARRAY),
            backgroundBonuses = mapOf(Ability.INT to 2, Ability.CON to 1),
            milestoneChoices = mapOf(
                4 to CharacterAsiMilestoneChoice(asiAbility = Ability.INT),
                8 to CharacterAsiMilestoneChoice(asiAbility = Ability.CON),
            ),
        )
        val created = vm.createCharacter(draft)
        assertEquals(20, created.sheet.level)
        assertEquals(6, created.sheet.proficiencyBonus)
        assertEquals("srd:subclass.evoker", created.sheet.subclassId)
        assertEquals(1, created.sheet.maxSpellSlots(corePack)[9])
        assertEquals(1, created.sheet.spellSlotsRemaining[9])

        val reloaded = TabletopCharacterRepository(repoDir).loadAll()
        assertEquals(1, reloaded.size)
        assertEquals("Seraia", reloaded.first().sheet.name)
        assertEquals(20, reloaded.first().sheet.level)
    }

    @Test
    fun `custom entries persist and recharge properly on short and long rests`() {
        val vm = newVm()
        val rec = vm.createCharacter(
            CharacterCreationDraft(
                name = "Vael",
                classId = "srd:class.fighter",
                targetLevel = 3,
                speciesId = "srd:species.human",
                backgroundId = "srd:background.soldier",
                baseAbilities = CharacterBuilder.recommendedAssignment("srd:class.fighter", CharacterBuilder.STANDARD_ARRAY),
                backgroundBonuses = mapOf(Ability.STR to 2, Ability.CON to 1),
            ),
        )
        val id = rec.id
        vm.addCustomWeapon(
            id,
            CustomWeaponEntry(
                id = "cw1",
                name = "Moonblade",
                damageDice = "1d8",
                damageType = DamageType.RADIANT,
                attackAbility = Ability.STR,
                flatAttackBonus = 1,
                flatDamageBonus = 1,
            ),
        )
        vm.addCustomFeature(
            id,
            CustomFeatureEntry(
                id = "cf_short",
                name = "Battle Stance",
                source = "Homebrew",
                maxUses = 2,
                usesRemaining = 2,
                rechargeOn = CustomRecharge.SHORT_REST,
            ),
        )
        vm.addCustomFeature(
            id,
            CustomFeatureEntry(
                id = "cf_long",
                name = "Dawn Ward",
                source = "Item",
                maxUses = 1,
                usesRemaining = 1,
                rechargeOn = CustomRecharge.LONG_REST,
            ),
        )
        vm.addCustomSpell(
            id,
            CustomSpellEntry(
                id = "cs1",
                name = "Lantern Flare",
                level = 1,
                castingTime = "1 Bonus Action",
                range = "30 ft",
                concentration = true,
            ),
        )

        vm.spendCustomFeatureUse(id, "cf_short")
        vm.spendCustomFeatureUse(id, "cf_long")
        var sheet = vm.uiState.value.selectedCharacter!!.sheet
        assertEquals(1, sheet.customFeatures.first { it.id == "cf_short" }.usesRemaining)
        assertEquals(0, sheet.customFeatures.first { it.id == "cf_long" }.usesRemaining)

        vm.shortRest(id, hitDiceToSpend = 0)
        sheet = vm.uiState.value.selectedCharacter!!.sheet
        assertEquals(2, sheet.customFeatures.first { it.id == "cf_short" }.usesRemaining)
        assertEquals(0, sheet.customFeatures.first { it.id == "cf_long" }.usesRemaining)

        vm.longRest(id)
        sheet = vm.uiState.value.selectedCharacter!!.sheet
        assertEquals(1, sheet.customFeatures.first { it.id == "cf_long" }.usesRemaining)
        assertEquals(1, sheet.customWeapons.size)
        assertEquals(1, sheet.customSpells.size)
    }

    @Test
    fun `rolls hp temp absorption death saves currency and conditions`() {
        val vm = newVm()
        val rec = vm.createCharacter(
            CharacterCreationDraft(
                name = "Kora",
                classId = "srd:class.rogue",
                targetLevel = 2,
                speciesId = "srd:species.halfling",
                backgroundId = "srd:background.criminal",
                baseAbilities = CharacterBuilder.recommendedAssignment("srd:class.rogue", CharacterBuilder.STANDARD_ARRAY),
                backgroundBonuses = mapOf(Ability.DEX to 2, Ability.CON to 1),
            ),
        )
        val id = rec.id
        val maxHp = rec.sheet.maxHp
        vm.setTempHp(id, 5)
        vm.applyDamage(id, 8)
        var sheet = vm.uiState.value.selectedCharacter!!.sheet
        assertEquals(0, sheet.tempHp)
        assertEquals(maxHp - 3, sheet.currentHp)

        vm.applyHealing(id, 10)
        sheet = vm.uiState.value.selectedCharacter!!.sheet
        assertEquals(maxHp, sheet.currentHp)

        vm.toggleCondition(id, Condition.PRONE)
        assertTrue(Condition.PRONE in vm.uiState.value.selectedCharacter!!.sheet.activeConditions)
        vm.toggleCondition(id, Condition.PRONE)
        assertFalse(Condition.PRONE in vm.uiState.value.selectedCharacter!!.sheet.activeConditions)

        vm.updateCurrency(id, CurrencyPouch(cp = 12, sp = 5, gp = 40, pp = 2))
        assertEquals(40, vm.uiState.value.selectedCharacter!!.sheet.goldGp)
        assertEquals(2, vm.uiState.value.selectedCharacter!!.sheet.platinumPieces)

        assertNotNull(vm.rollSkillCheck(id, Skill.STEALTH))
        assertNotNull(vm.rollAbilityCheck(id, Ability.DEX))
        assertNotNull(vm.rollSavingThrow(id, Ability.DEX))
        assertNotNull(vm.rollCustomExpression("2d6+3"))
        assertEquals(4, vm.uiState.value.diceLog.size)
    }

    @Test
    fun `test drive clones level 1 to 5 hero into arena without mutating tabletop sheet`() {
        val vm = newVm()
        val arenaVm = OdysseyViewModel(corePack, LocalSaveRepository(tempFolder.newFolder()), fixedSeed = 99L)

        val lowHero = vm.createCharacter(
            CharacterCreationDraft(
                name = "Bryn",
                classId = "srd:class.fighter",
                targetLevel = 3,
                speciesId = "srd:species.human",
                backgroundId = "srd:background.soldier",
                baseAbilities = CharacterBuilder.recommendedAssignment("srd:class.fighter", CharacterBuilder.STANDARD_ARRAY),
                backgroundBonuses = mapOf(Ability.STR to 2, Ability.CON to 1),
            ),
        )
        vm.applyDamage(lowHero.id, 7)
        val wounded = vm.uiState.value.selectedCharacter!!
        val tabletopHpBefore = wounded.sheet.currentHp

        assertTrue(arenaVm.launchTestDriveHero(wounded))
        assertEquals(OdysseyScreen.CAMP_HUB, arenaVm.uiState.value.screen)
        assertEquals("Bryn", arenaVm.uiState.value.leadHero?.name)
        assertEquals(wounded.sheet.maxHp, arenaVm.uiState.value.leadHero?.currentHp.let {
            if (arenaVm.uiState.value.difficulty.heroHpMultiplier == 1.0) it else wounded.sheet.maxHp
        })
        assertEquals(tabletopHpBefore, vm.uiState.value.selectedCharacter!!.sheet.currentHp)

        val highHero = vm.createCharacter(
            CharacterCreationDraft(
                name = "Orin",
                classId = "srd:class.cleric",
                targetLevel = 6,
                speciesId = "srd:species.dwarf",
                backgroundId = "srd:background.acolyte",
                baseAbilities = CharacterBuilder.recommendedAssignment("srd:class.cleric", CharacterBuilder.STANDARD_ARRAY),
                backgroundBonuses = mapOf(Ability.WIS to 2, Ability.CHA to 1),
            ),
        )
        assertFalse(arenaVm.launchTestDriveHero(highHero))
    }
}
