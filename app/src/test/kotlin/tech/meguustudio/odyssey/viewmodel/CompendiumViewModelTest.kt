package tech.meguustudio.odyssey.viewmodel

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tech.meguustudio.odyssey.data.AppPreferencesRepository
import tech.meguustudio.odyssey.engine.compendium.CompendiumCategory
import tech.meguustudio.odyssey.engine.compendium.EquipmentKind
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.pack.ContentPackMerger
import tech.meguustudio.odyssey.engine.pack.MergedContentPack
import tech.meguustudio.odyssey.engine.pack.PackManifest
import tech.meguustudio.odyssey.engine.pack.PackType
import tech.meguustudio.odyssey.engine.pack.PartialContentPack
import tech.meguustudio.odyssey.engine.pack.SpellDef
import tech.meguustudio.odyssey.engine.rules.CreatureType
import tech.meguustudio.odyssey.engine.rules.SpellSchool
import java.io.File

class CompendiumViewModelTest {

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

    private fun mergedCore(): MergedContentPack =
        ContentPackMerger.merge(corePack).merged!!

    @Test
    fun `category counts match full SRD 5_2_1 pack and global search ranks exact match first`() {
        val vm = CompendiumViewModel(mergedCore())
        val counts = vm.uiState.value.categoryCounts
        assertEquals(339, counts[CompendiumCategory.SPELLS])
        assertEquals(330, counts[CompendiumCategory.MONSTERS])
        assertEquals(258, counts[CompendiumCategory.MAGIC_ITEMS])
        assertEquals(12, counts[CompendiumCategory.CLASSES])
        assertEquals(9, counts[CompendiumCategory.SPECIES])
        assertEquals(218, counts[CompendiumCategory.GLOSSARY])

        vm.setQuery("fireball")
        val hits = vm.uiState.value.results
        assertTrue(hits.isNotEmpty())
        assertEquals("Fireball", hits.first().name)
        assertEquals(CompendiumCategory.SPELLS, hits.first().category)
    }

    @Test
    fun `filters spells monsters magic items and equipment accurately`() {
        val vm = CompendiumViewModel(mergedCore())

        vm.selectCategory(CompendiumCategory.SPELLS)
        vm.setSpellLevel(3)
        vm.setSpellSchool(SpellSchool.EVOCATION)
        vm.toggleSpellConcentration()
        val spells = vm.uiState.value.results
        assertTrue(spells.all { it.category == CompendiumCategory.SPELLS && it.subtitle.contains("Level 3") && it.subtitle.contains("Evocation") && it.subtitle.contains("Conc.") })

        vm.clearFilters()
        vm.selectCategory(CompendiumCategory.MONSTERS)
        vm.setMonsterCrBand(MonsterCrBand.LOW)
        vm.toggleMonsterAnimalsOnly()
        val animals = vm.uiState.value.results
        assertTrue(animals.isNotEmpty())
        assertTrue(animals.all { it.category == CompendiumCategory.MONSTERS && corePack.monsters[it.id]?.isAnimal == true })

        vm.clearFilters()
        vm.selectCategory(CompendiumCategory.MONSTERS)
        vm.setMonsterType(CreatureType.DRAGON)
        assertTrue(vm.uiState.value.results.isNotEmpty())

        vm.clearFilters()
        vm.selectCategory(CompendiumCategory.MAGIC_ITEMS)
        vm.setMagicItemRarity("Rare")
        vm.setMagicItemAttunement(true)
        assertTrue(vm.uiState.value.results.isNotEmpty())
        assertTrue(vm.uiState.value.results.all { it.subtitle.contains("Rare") && it.subtitle.contains("Attunement") })

        vm.clearFilters()
        vm.selectCategory(CompendiumCategory.EQUIPMENT)
        vm.setEquipmentKind(EquipmentKind.WEAPONS)
        assertEquals(38, vm.uiState.value.results.size)
    }

    @Test
    fun `bookmarks persist via preferences repo and custom pack provenance flags properly`() {
        val prefs = AppPreferencesRepository(tempFolder.newFolder("prefs"))
        val customSpell = SpellDef(
            id = "ember:spell.ash_veil",
            name = "Ash Veil",
            level = 2,
            school = SpellSchool.ILLUSION,
            classes = listOf("srd:class.wizard"),
            castingTimeText = "1 Action",
            rangeText = "30 feet",
            componentsText = "V, S",
            durationText = "Instantaneous",
            description = "A cloud of embers.",
        )
        val mergedWithCustom = ContentPackMerger.merge(
            corePack,
            expansions = listOf(
                PartialContentPack(
                    manifest = PackManifest(
                        packId = "pack_ember",
                        packType = PackType.HOMEBREW_EXPANSION,
                        name = "Ember",
                        version = "1.0.0",
                        author = "Test",
                        license = "CC-BY-4.0",
                        attribution = "Test",
                    ),
                    spells = mapOf(customSpell.id to customSpell),
                ),
            ),
        ).merged!!

        val vm = CompendiumViewModel(mergedWithCustom, prefsRepo = prefs)
        vm.selectCategory(CompendiumCategory.SPELLS)
        vm.setQuery("Ash Veil")
        val row = vm.uiState.value.results.single()
        assertTrue(row.isCustomPack)
        assertEquals("pack_ember", row.sourcePackId)

        vm.toggleBookmark(CompendiumCategory.SPELLS, customSpell.id)
        vm.openDetail(CompendiumCategory.SPELLS, customSpell.id)
        assertTrue(vm.uiState.value.selectedDetail is CompendiumDetailSelection.Spell)

        val reloaded = CompendiumViewModel(mergedWithCustom, prefsRepo = prefs)
        reloaded.toggleBookmarksOnly()
        assertEquals(1, reloaded.uiState.value.results.size)
        assertEquals("Ash Veil", reloaded.uiState.value.results.first().name)
    }
}
