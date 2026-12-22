package tech.meguustudio.odyssey.engine.compendium

import tech.meguustudio.odyssey.engine.pack.ArmorDef
import tech.meguustudio.odyssey.engine.pack.BackgroundDef
import tech.meguustudio.odyssey.engine.pack.ClassDef
import tech.meguustudio.odyssey.engine.pack.ConsumableDef
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.FeatDef
import tech.meguustudio.odyssey.engine.pack.GearDef
import tech.meguustudio.odyssey.engine.pack.GlossaryEntry
import tech.meguustudio.odyssey.engine.pack.MagicItemDef
import tech.meguustudio.odyssey.engine.pack.MonsterDef
import tech.meguustudio.odyssey.engine.pack.SpeciesDef
import tech.meguustudio.odyssey.engine.pack.SpellDef
import tech.meguustudio.odyssey.engine.pack.ToolDef
import tech.meguustudio.odyssey.engine.pack.WeaponDef
import tech.meguustudio.odyssey.engine.rules.CreatureSize
import tech.meguustudio.odyssey.engine.rules.CreatureType
import tech.meguustudio.odyssey.engine.rules.SpellSchool
import tech.meguustudio.odyssey.engine.rules.SrdMath

enum class CompendiumCategory {
    ALL,
    SPELLS,
    MONSTERS,
    MAGIC_ITEMS,
    EQUIPMENT,
    CLASSES,
    SPECIES,
    BACKGROUNDS,
    FEATS,
    GLOSSARY,
}

enum class EquipmentKind {
    ALL,
    WEAPONS,
    ARMOR,
    CONSUMABLES,
    GEAR,
    TOOLS,
}

data class SpellFilter(
    val query: String = "",
    val level: Int? = null,
    val school: SpellSchool? = null,
    val classId: String? = null,
    val ritualOnly: Boolean = false,
    val concentrationOnly: Boolean = false,
    val combatReadyOnly: Boolean = false,
)

data class MonsterFilter(
    val query: String = "",
    val minCr: Double? = null,
    val maxCr: Double? = null,
    val creatureType: CreatureType? = null,
    val size: CreatureSize? = null,
    val animalsOnly: Boolean = false,
    val combatReadyOnly: Boolean = false,
)

data class MagicItemFilter(
    val query: String = "",
    val rarity: String? = null,
    val category: String? = null,
    val requiresAttunement: Boolean? = null,
)

data class EquipmentFilter(
    val query: String = "",
    val kind: EquipmentKind = EquipmentKind.ALL,
)

data class GlossaryFilter(
    val query: String = "",
    val category: String? = null,
)

data class CompendiumEquipmentItem(
    val id: String,
    val name: String,
    val kind: EquipmentKind,
    val subtitle: String,
    val weapon: WeaponDef? = null,
    val armor: ArmorDef? = null,
    val consumable: ConsumableDef? = null,
    val gear: GearDef? = null,
    val tool: ToolDef? = null,
)

data class CompendiumSearchHit(
    val category: CompendiumCategory,
    val id: String,
    val name: String,
    val subtitle: String,
)

class CompendiumSearchIndex(
    private val pack: ContentPack,
) {
    private val spellsSorted: List<SpellDef> =
        pack.spells.values.sortedWith(compareBy<SpellDef> { it.level }.thenBy { it.name.lowercase() })

    private val monstersWithCr: List<Pair<MonsterDef, Double>> =
        pack.monsters.values
            .map { it to SrdMath.parseChallengeRating(it.cr) }
            .sortedWith(compareBy<Pair<MonsterDef, Double>> { it.second }.thenBy { it.first.name.lowercase() })

    private val magicItemsSorted: List<MagicItemDef> =
        pack.magicItems.values.sortedBy { it.name.lowercase() }

    private val equipmentItems: List<CompendiumEquipmentItem> = buildList {
        pack.weapons.values.forEach {
            add(CompendiumEquipmentItem(it.id, it.name, EquipmentKind.WEAPONS, "${it.damageDice} ${it.damageType.name.lowercase()}", weapon = it))
        }
        pack.armor.values.forEach {
            add(CompendiumEquipmentItem(it.id, it.name, EquipmentKind.ARMOR, "AC ${it.baseAc} • ${it.category.name.lowercase()}", armor = it))
        }
        pack.consumables.values.forEach {
            add(CompendiumEquipmentItem(it.id, it.name, EquipmentKind.CONSUMABLES, it.summary.ifBlank { "Consumable" }, consumable = it))
        }
        pack.gear.values.forEach {
            add(CompendiumEquipmentItem(it.id, it.name, EquipmentKind.GEAR, it.costText.ifBlank { "Adventuring Gear" }, gear = it))
        }
        pack.tools.values.forEach {
            add(CompendiumEquipmentItem(it.id, it.name, EquipmentKind.TOOLS, it.category.ifBlank { "Tool" }, tool = it))
        }
    }.sortedBy { it.name.lowercase() }

    private val classesSorted: List<ClassDef> = pack.classes.values.sortedBy { it.name.lowercase() }
    private val speciesSorted: List<SpeciesDef> = pack.species.values.sortedBy { it.name.lowercase() }
    private val backgroundsSorted: List<BackgroundDef> = pack.backgrounds.values.sortedBy { it.name.lowercase() }
    private val featsSorted: List<FeatDef> = pack.feats.values.sortedBy { it.name.lowercase() }
    private val glossarySorted: List<GlossaryEntry> = pack.glossary.values.sortedBy { it.term.lowercase() }

    fun searchSpells(filter: SpellFilter = SpellFilter()): List<SpellDef> {
        val q = filter.query.trim().lowercase()
        return spellsSorted.filter { sp ->
            (filter.level == null || sp.level == filter.level) &&
                (filter.school == null || sp.school == filter.school) &&
                (filter.classId == null || filter.classId in sp.classes) &&
                (!filter.ritualOnly || sp.ritual) &&
                (!filter.concentrationOnly || sp.concentration) &&
                (!filter.combatReadyOnly || sp.isCombatExecutable) &&
                (q.isEmpty() || sp.name.lowercase().contains(q) || sp.description.lowercase().contains(q) || sp.summary.lowercase().contains(q))
        }.let { list -> if (q.isEmpty()) list else rankByNameMatch(list, q) { it.name } }
    }

    fun searchMonsters(filter: MonsterFilter = MonsterFilter()): List<MonsterDef> {
        val q = filter.query.trim().lowercase()
        return monstersWithCr.filter { (m, cr) ->
            (filter.minCr == null || cr >= filter.minCr) &&
                (filter.maxCr == null || cr <= filter.maxCr) &&
                (filter.creatureType == null || m.creatureType == filter.creatureType) &&
                (filter.size == null || m.size == filter.size) &&
                (!filter.animalsOnly || m.isAnimal) &&
                (!filter.combatReadyOnly || m.isCombatExecutable) &&
                (q.isEmpty() || m.name.lowercase().contains(q) || m.subtype.lowercase().contains(q) || m.creatureType.name.lowercase().contains(q))
        }.map { it.first }
            .let { list -> if (q.isEmpty()) list else rankByNameMatch(list, q) { it.name } }
    }

    fun searchMagicItems(filter: MagicItemFilter = MagicItemFilter()): List<MagicItemDef> {
        val q = filter.query.trim().lowercase()
        val rarityFilter = filter.rarity?.trim()?.lowercase()
        val catFilter = filter.category?.trim()?.lowercase()
        return magicItemsSorted.filter { item ->
            (rarityFilter.isNullOrEmpty() || item.rarity.lowercase() == rarityFilter) &&
                (catFilter.isNullOrEmpty() || item.category.lowercase().contains(catFilter)) &&
                (filter.requiresAttunement == null || item.requiresAttunement == filter.requiresAttunement) &&
                (q.isEmpty() || item.name.lowercase().contains(q) || item.description.lowercase().contains(q) || item.category.lowercase().contains(q))
        }.let { list -> if (q.isEmpty()) list else rankByNameMatch(list, q) { it.name } }
    }

    fun searchEquipment(filter: EquipmentFilter = EquipmentFilter()): List<CompendiumEquipmentItem> {
        val q = filter.query.trim().lowercase()
        return equipmentItems.filter { item ->
            (filter.kind == EquipmentKind.ALL || item.kind == filter.kind) &&
                (q.isEmpty() || item.name.lowercase().contains(q) || item.subtitle.lowercase().contains(q))
        }.let { list -> if (q.isEmpty()) list else rankByNameMatch(list, q) { it.name } }
    }

    fun searchClasses(query: String = ""): List<ClassDef> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return classesSorted
        return rankByNameMatch(
            classesSorted.filter { it.name.lowercase().contains(q) || it.description.lowercase().contains(q) },
            q,
        ) { it.name }
    }

    fun searchSpecies(query: String = ""): List<SpeciesDef> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return speciesSorted
        return rankByNameMatch(
            speciesSorted.filter { it.name.lowercase().contains(q) || it.summary.lowercase().contains(q) },
            q,
        ) { it.name }
    }

    fun searchBackgrounds(query: String = ""): List<BackgroundDef> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return backgroundsSorted
        return rankByNameMatch(
            backgroundsSorted.filter { it.name.lowercase().contains(q) || it.description.lowercase().contains(q) },
            q,
        ) { it.name }
    }

    fun searchFeats(query: String = "", category: String? = null): List<FeatDef> {
        val q = query.trim().lowercase()
        val cat = category?.trim()?.uppercase()
        return featsSorted.filter { f ->
            (cat.isNullOrEmpty() || f.category.uppercase() == cat) &&
                (q.isEmpty() || f.name.lowercase().contains(q) || f.description.lowercase().contains(q) || f.summary.lowercase().contains(q))
        }.let { list -> if (q.isEmpty()) list else rankByNameMatch(list, q) { it.name } }
    }

    fun searchGlossary(filter: GlossaryFilter = GlossaryFilter()): List<GlossaryEntry> {
        val q = filter.query.trim().lowercase()
        val cat = filter.category?.trim()?.uppercase()
        return glossarySorted.filter { g ->
            (cat.isNullOrEmpty() || g.category.uppercase() == cat) &&
                (q.isEmpty() || g.term.lowercase().contains(q) || g.shortTooltip.lowercase().contains(q) || g.description.lowercase().contains(q))
        }.let { list -> if (q.isEmpty()) list else rankByNameMatch(list, q) { it.term } }
    }

    fun searchAll(query: String, limit: Int = 60): List<CompendiumSearchHit> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val hits = buildList {
            classesSorted.filter { it.name.lowercase().contains(q) }.forEach {
                add(CompendiumSearchHit(CompendiumCategory.CLASSES, it.id, it.name, "Class • d${it.hitDie}"))
            }
            speciesSorted.filter { it.name.lowercase().contains(q) }.forEach {
                add(CompendiumSearchHit(CompendiumCategory.SPECIES, it.id, it.name, "Species • ${it.speedFt} ft"))
            }
            backgroundsSorted.filter { it.name.lowercase().contains(q) }.forEach {
                add(CompendiumSearchHit(CompendiumCategory.BACKGROUNDS, it.id, it.name, "Background"))
            }
            featsSorted.filter { it.name.lowercase().contains(q) }.forEach {
                add(CompendiumSearchHit(CompendiumCategory.FEATS, it.id, it.name, "Feat • ${it.category}"))
            }
            spellsSorted.filter { it.name.lowercase().contains(q) }.forEach {
                val lvLabel = if (it.level == 0) "Cantrip" else "Level ${it.level}"
                add(CompendiumSearchHit(CompendiumCategory.SPELLS, it.id, it.name, "$lvLabel • ${it.school.name.lowercase().replaceFirstChar(Char::uppercase)}"))
            }
            monstersWithCr.filter { (m, _) -> m.name.lowercase().contains(q) }.forEach { (m, _) ->
                add(CompendiumSearchHit(CompendiumCategory.MONSTERS, m.id, m.name, "CR ${m.cr} • ${m.creatureType.name.lowercase().replaceFirstChar(Char::uppercase)}"))
            }
            magicItemsSorted.filter { it.name.lowercase().contains(q) }.forEach {
                add(CompendiumSearchHit(CompendiumCategory.MAGIC_ITEMS, it.id, it.name, "${it.rarity} • ${it.category}"))
            }
            equipmentItems.filter { it.name.lowercase().contains(q) }.forEach {
                add(CompendiumSearchHit(CompendiumCategory.EQUIPMENT, it.id, it.name, it.subtitle))
            }
            glossarySorted.filter { it.term.lowercase().contains(q) }.forEach {
                add(CompendiumSearchHit(CompendiumCategory.GLOSSARY, it.id, it.term, "Rules • ${it.category}"))
            }
        }
        return rankByNameMatch(hits, q) { it.name }.take(limit)
    }

    private fun <T> rankByNameMatch(items: List<T>, queryLower: String, nameOf: (T) -> String): List<T> =
        items.sortedWith(
            compareBy<T> {
                val lower = nameOf(it).lowercase()
                when {
                    lower == queryLower -> 0
                    lower.startsWith(queryLower) -> 1
                    lower.contains(queryLower) -> 2
                    else -> 3
                }
            }.thenBy { nameOf(it).lowercase() },
        )
}
