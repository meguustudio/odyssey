package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.compendium.*
import tech.meguustudio.odyssey.engine.pack.*
import tech.meguustudio.odyssey.engine.rules.*

class CompendiumSearchIndexTest {

    private val pack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")
    private val index = CompendiumSearchIndex(pack)

    @Test
    fun `filters spells by level, school, class, ritual, and concentration`() {
        val wizLv3Evoc = index.searchSpells(
            SpellFilter(level = 3, school = SpellSchool.EVOCATION, classId = "srd:class.wizard"),
        )
        assertTrue(wizLv3Evoc.any { it.id == "srd:spell.fireball" })
        assertTrue(wizLv3Evoc.all { it.level == 3 && it.school == SpellSchool.EVOCATION && "srd:class.wizard" in it.classes })

        val rituals = index.searchSpells(SpellFilter(ritualOnly = true))
        assertTrue(rituals.isNotEmpty())
        assertTrue(rituals.all { it.ritual })

        val conc = index.searchSpells(SpellFilter(concentrationOnly = true))
        assertTrue(conc.isNotEmpty())
        assertTrue(conc.all { it.concentration })
    }

    @Test
    fun `filters monsters by CR range, type, size, and animals`() {
        val dragons = index.searchMonsters(
            MonsterFilter(creatureType = CreatureType.DRAGON, minCr = 10.0),
        )
        assertTrue(dragons.isNotEmpty())
        assertTrue(dragons.all { it.creatureType == CreatureType.DRAGON && SrdMath.parseChallengeRating(it.cr) >= 10.0 })

        val tinyBeasts = index.searchMonsters(
            MonsterFilter(creatureType = CreatureType.BEAST, size = CreatureSize.TINY),
        )
        assertTrue(tinyBeasts.isNotEmpty())
        assertTrue(tinyBeasts.all { it.size == CreatureSize.TINY && it.creatureType == CreatureType.BEAST })

        val animals = index.searchMonsters(MonsterFilter(animalsOnly = true))
        assertTrue(animals.isNotEmpty())
        assertTrue(animals.all { it.isAnimal })
    }

    @Test
    fun `filters magic items, equipment, classes, species, backgrounds, feats, and glossary`() {
        val rareAttuned = index.searchMagicItems(MagicItemFilter(rarity = "Rare", requiresAttunement = true))
        assertTrue(rareAttuned.isNotEmpty())
        assertTrue(rareAttuned.all { it.rarity.equals("Rare", ignoreCase = true) && it.requiresAttunement })

        assertTrue(index.searchEquipment(EquipmentFilter(kind = EquipmentKind.WEAPONS)).size >= 38)
        assertTrue(index.searchEquipment(EquipmentFilter(kind = EquipmentKind.ARMOR)).size >= 13)
        assertTrue(index.searchEquipment(EquipmentFilter(kind = EquipmentKind.GEAR)).size >= 100)
        assertTrue(index.searchEquipment(EquipmentFilter(kind = EquipmentKind.TOOLS)).size >= 25)

        assertEquals(12, index.searchClasses().size)
        assertEquals(9, index.searchSpecies().size)
        assertEquals(4, index.searchBackgrounds().size)
        assertTrue(index.searchFeats(category = "EPIC_BOON").size >= 7)
        assertTrue(index.searchGlossary(GlossaryFilter(category = "CONDITION")).isNotEmpty())

        val hits = index.searchAll("Fire")
        assertTrue(hits.any { it.category == CompendiumCategory.SPELLS && it.name == "Fireball" })
    }

    @Test
    fun `indexes merged homebrew entities seamlessly`() {
        val homebrew = PartialContentPack(
            manifest = PackManifest(
                packId = "homebrew.test",
                packType = PackType.HOMEBREW_EXPANSION,
                name = "Test Homebrew",
                version = "1.0.0",
                author = "isostra",
                license = "CC-BY-4.0",
                attribution = "Test",
            ),
            spells = mapOf(
                "hb:spell.star_flare" to SpellDef(
                    id = "hb:spell.star_flare",
                    name = "Star Flare",
                    level = 2,
                    school = SpellSchool.EVOCATION,
                    classes = listOf("srd:class.wizard"),
                    description = "A burst of starlight.",
                ),
            ),
        )
        val mergeResult = ContentPackMerger.merge(pack, listOf(homebrew))
        assertTrue(mergeResult.errors.isEmpty())
        val mergedIndex = CompendiumSearchIndex(mergeResult.merged!!.content)
        val result = mergedIndex.searchSpells(SpellFilter(query = "Star Flare"))
        assertEquals(listOf("hb:spell.star_flare"), result.map { it.id })
    }
}
