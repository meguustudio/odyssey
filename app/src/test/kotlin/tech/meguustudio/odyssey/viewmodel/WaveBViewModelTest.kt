package tech.meguustudio.odyssey.viewmodel

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tech.meguustudio.odyssey.data.LocalSaveRepository
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.character.LevelUpChoices
import tech.meguustudio.odyssey.engine.character.TabletopCharacterRecord
import tech.meguustudio.odyssey.engine.combat.*
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.rules.*
import tech.meguustudio.odyssey.engine.save.SavedRunSnapshot
import java.io.File

class WaveBViewModelTest {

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
    fun `all twelve pregen heroes launch cleanly including wave B roster`() {
        assertEquals(12, pack.encounters.pregenHeroes.size)
        val repo = newRepo()
        val vm = OdysseyViewModel(pack, repo, fixedSeed = 11L)

        pack.encounters.pregenHeroes.forEach { pregen ->
            vm.startNewRun(pregen.id)
            val hero = vm.uiState.value.leadHero!!
            assertEquals(pregen.name, hero.name)
            assertEquals(pregen.classId, hero.classId)
            assertEquals(1, hero.level)
        }

        vm.startNewRun("srd:pregen.nadia_bard")
        val nadia = vm.uiState.value.leadHero!!
        assertEquals("forest_gnome", nadia.speciesLineageId)
        assertEquals(Ability.CHA, nadia.speciesSpellAbility)
        assertTrue(nadia.bardicInspirationRemaining >= 3)

        vm.startNewRun("srd:pregen.vesper_sorcerer")
        val vesper = vm.uiState.value.leadHero!!
        assertEquals("silver", vesper.speciesLineageId)
        assertEquals(2, vesper.innateSorceryUsesRemaining)

        vm.startNewRun("srd:pregen.corvus_warlock")
        val corvus = vm.uiState.value.leadHero!!
        assertEquals("abyssal", corvus.speciesLineageId)
        assertEquals(1, corvus.pactSlotsRemaining)

        vm.startNewRun("srd:pregen.rowan_druid")
        val rowan = vm.uiState.value.leadHero!!
        assertEquals("srd:species.dwarf", rowan.speciesId)
        assertTrue("srd:spell.shillelagh" in rowan.preparedSpellIds)
    }

    @Test
    fun `random hero generator produces valid lv1 heroes across seeds`() {
        val repo = newRepo()
        val seenClasses = mutableSetOf<String>()
        for (seed in 1L..25L) {
            val vm = OdysseyViewModel(pack, repo, fixedSeed = seed * 37L)
            vm.rollRandomHero()
            val hero = vm.uiState.value.leadHero!!
            assertEquals(1, hero.level)
            assertTrue(hero.name.isNotBlank())
            assertTrue(hero.classId in pack.classes)
            assertTrue(hero.speciesId in pack.species)
            assertTrue(hero.backgroundId in pack.backgrounds)
            assertTrue(hero.maxHp >= 1)
            assertEquals(hero.maxHp, hero.currentHp)
            seenClasses += hero.classId
        }
        assertTrue(seenClasses.size >= 4)
    }

    @Test
    fun `test drive clones lv3 tabletop wave B hero without mutating source`() {
        val repo = newRepo()
        val vm = OdysseyViewModel(pack, repo, fixedSeed = 5L)

        var druid = CharacterBuilder.fromPregen("srd:pregen.rowan_druid", pack, instanceId = "tbl_druid")
            .copy(xp = 900)
            .levelUp(pack)
            .levelUp(pack, chosenSubclassId = "srd:subclass.land")
        druid = druid.copy(currentHp = druid.maxHp - 7, wildShapeUsesRemaining = 0)
        val record = TabletopCharacterRecord(
            id = druid.id,
            updatedAtEpochMs = 1000L,
            sheet = druid,
        )

        val launched = vm.launchTestDriveHero(record)
        assertTrue(launched)
        val clone = vm.uiState.value.leadHero!!
        assertEquals("hero_lead", clone.id)
        assertEquals(clone.maxHp, clone.currentHp)
        assertTrue(clone.wildShapeUsesRemaining > 0)

        assertEquals(druid.maxHp - 7, record.sheet.currentHp)
        assertEquals(0, record.sheet.wildShapeUsesRemaining)
    }

    @Test
    fun `wave B combat commands flow through viewModel and manage transient strips`() {
        val repo = newRepo()
        val nadia = CharacterBuilder.fromPregen("srd:pregen.nadia_bard", pack, instanceId = "hero_bard")
            .copy(xp = 900).levelUp(pack).levelUp(pack, chosenSubclassId = "srd:subclass.lore")
        val vesper = CharacterBuilder.fromPregen("srd:pregen.vesper_sorcerer", pack, instanceId = "hero_sorc")
            .copy(xp = 300)
            .levelUp(pack, choices = LevelUpChoices(chosenMetamagic = setOf(MetamagicOption.QUICKENED, MetamagicOption.EMPOWERED)))
        val rowan = CharacterBuilder.fromPregen("srd:pregen.rowan_druid", pack, instanceId = "hero_druid")
            .copy(xp = 300).levelUp(pack)

        val bardC = Combatant(
            id = nadia.id, name = nadia.name, faction = Faction.PARTY, zone = Zone.NEAR,
            currentHp = nadia.maxHp, maxHp = nadia.maxHp, ac = nadia.armorClass(pack),
            abilities = nadia.abilityScores, sheet = nadia,
        )
        val sorcC = Combatant(
            id = vesper.id, name = vesper.name, faction = Faction.PARTY, zone = Zone.NEAR,
            currentHp = vesper.maxHp, maxHp = vesper.maxHp, ac = vesper.armorClass(pack),
            abilities = vesper.abilityScores, sheet = vesper,
        )
        val druidC = Combatant(
            id = rowan.id, name = rowan.name, faction = Faction.PARTY, zone = Zone.ENGAGED,
            currentHp = rowan.maxHp, maxHp = rowan.maxHp, ac = rowan.armorClass(pack),
            abilities = rowan.abilityScores, sheet = rowan,
        )
        val foe = Combatant(
            id = "enemy_1", name = "Goblin", faction = Faction.ENEMY, zone = Zone.ENGAGED,
            currentHp = 40, maxHp = 40, ac = 10,
            abilities = mapOf(Ability.STR to 8, Ability.DEX to 8),
            monsterId = "srd:monster.goblin",
        )
        val combat = CombatState(
            turnOrder = listOf(bardC.id, sorcC.id, druidC.id, foe.id),
            turnIndex = 0,
            combatants = listOf(bardC, sorcC, druidC, foe).associateBy { it.id },
        )
        repo.saveSlot(
            1,
            SavedRunSnapshot(
                slotId = 1,
                party = listOf(nadia, vesper, rowan),
                floorNumber = 1,
                roomNumber = 1,
                activeScreenName = OdysseyScreen.COMBAT.name,
                combatState = combat,
            ),
        )

        val vm = OdysseyViewModel(pack, repo, fixedSeed = 42L)
        vm.resumeSlot(1)

        vm.toggleBardicInspirationStrip()
        assertTrue(vm.uiState.value.bardicInspirationStripArmed)
        vm.submitCommand(CombatCommand.GrantBardicInspiration(bardC.id, druidC.id))
        assertEquals("1d6", vm.uiState.value.combatState!!.combatants.getValue(druidC.id).bardicInspirationDie)
        vm.submitCommand(CombatCommand.EndTurn(bardC.id))

        assertEquals(sorcC.id, vm.uiState.value.combatState!!.activeActorId)
        vm.submitCommand(CombatCommand.ActivateInnateSorcery(sorcC.id))
        assertTrue(vm.uiState.value.combatState!!.combatants.getValue(sorcC.id).innateSorceryActive)
        vm.selectMetamagic(MetamagicOption.QUICKENED)
        assertEquals(MetamagicOption.QUICKENED, vm.uiState.value.selectedMetamagic)
        vm.submitCommand(CombatCommand.EndTurn(sorcC.id))
        assertNull(vm.uiState.value.selectedMetamagic)

        assertEquals(druidC.id, vm.uiState.value.combatState!!.activeActorId)
        vm.toggleWildShapeStrip()
        assertTrue(vm.uiState.value.wildShapeStripArmed)
        vm.submitCommand(CombatCommand.WildShape(druidC.id, "srd:monster.wolf"))
        assertFalse(vm.uiState.value.wildShapeStripArmed)
        assertEquals("srd:monster.wolf", vm.uiState.value.combatState!!.combatants.getValue(druidC.id).activeWildShapeBeastId)
    }

    @Test
    fun `wave B custom run supports warlock invocation and druid options`() {
        val repo = newRepo()
        val vm = OdysseyViewModel(pack, repo, fixedSeed = 19L)

        vm.startCustomRun(
            name = "Malakor",
            classId = "srd:class.warlock",
            speciesId = "srd:species.tiefling",
            backgroundId = "srd:background.criminal",
            baseAbilities = mapOf(
                Ability.STR to 8, Ability.DEX to 14, Ability.CON to 13,
                Ability.INT to 10, Ability.WIS to 12, Ability.CHA to 15,
            ),
            backgroundBonuses = mapOf(Ability.CON to 2, Ability.DEX to 1),
            fightingStyleId = null,
            speciesLineageId = "abyssal",
            speciesSpellAbility = Ability.CHA,
            startingPreparedSpellIds = setOf("srd:spell.eldritch_blast", "srd:spell.hex"),
            invocationChoices = setOf(EldritchInvocation.ARMOR_OF_SHADOWS),
        )
        val warlock = vm.uiState.value.leadHero!!
        assertTrue(EldritchInvocation.ARMOR_OF_SHADOWS in warlock.invocationChoices)

        vm.startCustomRun(
            name = "Tala",
            classId = "srd:class.druid",
            speciesId = "srd:species.dwarf",
            backgroundId = "srd:background.sage",
            baseAbilities = mapOf(
                Ability.STR to 10, Ability.DEX to 13, Ability.CON to 14,
                Ability.INT to 8, Ability.WIS to 15, Ability.CHA to 12,
            ),
            backgroundBonuses = mapOf(Ability.WIS to 2, Ability.CON to 1),
            fightingStyleId = null,
            startingPreparedSpellIds = setOf("srd:spell.shillelagh", "srd:spell.entangle"),
            landTerrainChoice = LandTerrainType.POLAR,
            primalOrderChoice = PrimalOrderChoice.WARDEN,
        )
        val druid = vm.uiState.value.leadHero!!
        assertEquals(LandTerrainType.POLAR, druid.landTerrainChoice)
        assertEquals(PrimalOrderChoice.WARDEN, druid.primalOrderChoice)
    }
}
