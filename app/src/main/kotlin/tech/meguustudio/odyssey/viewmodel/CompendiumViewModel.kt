package tech.meguustudio.odyssey.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import tech.meguustudio.odyssey.data.AppPreferencesRepository
import tech.meguustudio.odyssey.engine.compendium.CompendiumCategory
import tech.meguustudio.odyssey.engine.compendium.CompendiumEquipmentItem
import tech.meguustudio.odyssey.engine.compendium.CompendiumSearchIndex
import tech.meguustudio.odyssey.engine.compendium.EquipmentFilter
import tech.meguustudio.odyssey.engine.compendium.EquipmentKind
import tech.meguustudio.odyssey.engine.compendium.GlossaryFilter
import tech.meguustudio.odyssey.engine.compendium.MagicItemFilter
import tech.meguustudio.odyssey.engine.compendium.MonsterFilter
import tech.meguustudio.odyssey.engine.compendium.SpellFilter
import tech.meguustudio.odyssey.engine.pack.BackgroundDef
import tech.meguustudio.odyssey.engine.pack.ClassDef
import tech.meguustudio.odyssey.engine.pack.FeatDef
import tech.meguustudio.odyssey.engine.pack.GlossaryEntry
import tech.meguustudio.odyssey.engine.pack.MagicItemDef
import tech.meguustudio.odyssey.engine.pack.MergedContentPack
import tech.meguustudio.odyssey.engine.pack.MonsterDef
import tech.meguustudio.odyssey.engine.pack.SpeciesDef
import tech.meguustudio.odyssey.engine.pack.SpellDef
import tech.meguustudio.odyssey.engine.rules.CreatureSize
import tech.meguustudio.odyssey.engine.rules.CreatureType
import tech.meguustudio.odyssey.engine.rules.SpellSchool

enum class MonsterCrBand(val minCr: Double?, val maxCr: Double?) {
    LOW(0.0, 0.5),
    TIER_1(1.0, 4.0),
    TIER_2(5.0, 10.0),
    TIER_3(11.0, 16.0),
    TIER_4(17.0, null),
}

data class CompendiumRowItem(
    val category: CompendiumCategory,
    val id: String,
    val name: String,
    val subtitle: String,
    val bookmarkKey: String,
    val isBookmarked: Boolean,
    val sourcePackId: String?,
    val isCustomPack: Boolean,
)

sealed interface CompendiumDetailSelection {
    val category: CompendiumCategory
    val id: String
    val bookmarkKey: String
    val sourcePackId: String?
    val isCustomPack: Boolean

    data class Spell(val def: SpellDef, override val sourcePackId: String?, override val isCustomPack: Boolean) : CompendiumDetailSelection {
        override val category = CompendiumCategory.SPELLS
        override val id = def.id
        override val bookmarkKey = CompendiumViewModel.bookmarkKey(category, id)
    }

    data class Monster(val def: MonsterDef, override val sourcePackId: String?, override val isCustomPack: Boolean) : CompendiumDetailSelection {
        override val category = CompendiumCategory.MONSTERS
        override val id = def.id
        override val bookmarkKey = CompendiumViewModel.bookmarkKey(category, id)
    }

    data class MagicItem(val def: MagicItemDef, override val sourcePackId: String?, override val isCustomPack: Boolean) : CompendiumDetailSelection {
        override val category = CompendiumCategory.MAGIC_ITEMS
        override val id = def.id
        override val bookmarkKey = CompendiumViewModel.bookmarkKey(category, id)
    }

    data class Equipment(val item: CompendiumEquipmentItem, override val sourcePackId: String?, override val isCustomPack: Boolean) : CompendiumDetailSelection {
        override val category = CompendiumCategory.EQUIPMENT
        override val id = item.id
        override val bookmarkKey = CompendiumViewModel.bookmarkKey(category, id)
    }

    data class CharClass(val def: ClassDef, override val sourcePackId: String?, override val isCustomPack: Boolean) : CompendiumDetailSelection {
        override val category = CompendiumCategory.CLASSES
        override val id = def.id
        override val bookmarkKey = CompendiumViewModel.bookmarkKey(category, id)
    }

    data class Species(val def: SpeciesDef, override val sourcePackId: String?, override val isCustomPack: Boolean) : CompendiumDetailSelection {
        override val category = CompendiumCategory.SPECIES
        override val id = def.id
        override val bookmarkKey = CompendiumViewModel.bookmarkKey(category, id)
    }

    data class Background(val def: BackgroundDef, override val sourcePackId: String?, override val isCustomPack: Boolean) : CompendiumDetailSelection {
        override val category = CompendiumCategory.BACKGROUNDS
        override val id = def.id
        override val bookmarkKey = CompendiumViewModel.bookmarkKey(category, id)
    }

    data class Feat(val def: FeatDef, override val sourcePackId: String?, override val isCustomPack: Boolean) : CompendiumDetailSelection {
        override val category = CompendiumCategory.FEATS
        override val id = def.id
        override val bookmarkKey = CompendiumViewModel.bookmarkKey(category, id)
    }

    data class Glossary(val def: GlossaryEntry, override val sourcePackId: String?, override val isCustomPack: Boolean) : CompendiumDetailSelection {
        override val category = CompendiumCategory.GLOSSARY
        override val id = def.id
        override val bookmarkKey = CompendiumViewModel.bookmarkKey(category, id)
    }
}

data class CompendiumUiState(
    val mergedPack: MergedContentPack,
    val query: String = "",
    val category: CompendiumCategory = CompendiumCategory.ALL,
    val bookmarksOnly: Boolean = false,
    val bookmarkedKeys: Set<String> = emptySet(),
    val spellFilter: SpellFilter = SpellFilter(),
    val monsterFilter: MonsterFilter = MonsterFilter(),
    val monsterCrBand: MonsterCrBand? = null,
    val magicItemFilter: MagicItemFilter = MagicItemFilter(),
    val equipmentFilter: EquipmentFilter = EquipmentFilter(),
    val glossaryFilter: GlossaryFilter = GlossaryFilter(),
    val results: List<CompendiumRowItem> = emptyList(),
    val selectedDetail: CompendiumDetailSelection? = null,
    val categoryCounts: Map<CompendiumCategory, Int> = emptyMap(),
    val availableRarities: List<String> = emptyList(),
    val availableGlossaryCategories: List<String> = emptyList(),
    val availableClasses: List<Pair<String, String>> = emptyList(),
) {
    val hasActiveFilters: Boolean
        get() = query.isNotBlank() ||
            bookmarksOnly ||
            spellFilter.level != null ||
            spellFilter.school != null ||
            spellFilter.classId != null ||
            spellFilter.ritualOnly ||
            spellFilter.concentrationOnly ||
            monsterCrBand != null ||
            monsterFilter.creatureType != null ||
            monsterFilter.size != null ||
            monsterFilter.animalsOnly ||
            magicItemFilter.rarity != null ||
            magicItemFilter.requiresAttunement != null ||
            equipmentFilter.kind != EquipmentKind.ALL ||
            glossaryFilter.category != null
}

class CompendiumViewModel(
    initialMergedPack: MergedContentPack,
    private val prefsRepo: AppPreferencesRepository? = null,
    initialBookmarks: Set<String> = prefsRepo?.load()?.bookmarkedEntryKeys.orEmpty(),
) : ViewModel() {

    companion object {
        fun bookmarkKey(category: CompendiumCategory, id: String): String = "${category.name}:$id"

        fun formatTitleCase(raw: String): String =
            raw.replace('_', ' ').lowercase().split(' ').joinToString(" ") { part ->
                part.replaceFirstChar { it.uppercase() }
            }
    }

    private var mergedPack: MergedContentPack = initialMergedPack
    private var searchIndex: CompendiumSearchIndex = CompendiumSearchIndex(initialMergedPack.content)

    private val _uiState = MutableStateFlow(
        recompute(
            CompendiumUiState(
                mergedPack = initialMergedPack,
                bookmarkedKeys = initialBookmarks,
            ),
        ),
    )
    val uiState: StateFlow<CompendiumUiState> = _uiState.asStateFlow()

    fun updateMergedPack(newMergedPack: MergedContentPack) {
        mergedPack = newMergedPack
        searchIndex = CompendiumSearchIndex(newMergedPack.content)
        _uiState.update { current ->
            val updatedDetail = current.selectedDetail?.let { sel ->
                resolveDetail(sel.category, sel.id)
            }
            recompute(current.copy(mergedPack = newMergedPack, selectedDetail = updatedDetail))
        }
    }

    fun setQuery(query: String) {
        _uiState.update { recompute(it.copy(query = query)) }
    }

    fun selectCategory(category: CompendiumCategory) {
        _uiState.update { recompute(it.copy(category = category)) }
    }

    fun toggleBookmarksOnly() {
        _uiState.update { recompute(it.copy(bookmarksOnly = !it.bookmarksOnly)) }
    }

    fun setSpellLevel(level: Int?) {
        _uiState.update { recompute(it.copy(spellFilter = it.spellFilter.copy(level = level))) }
    }

    fun setSpellSchool(school: SpellSchool?) {
        _uiState.update { recompute(it.copy(spellFilter = it.spellFilter.copy(school = school))) }
    }

    fun setSpellClass(classId: String?) {
        _uiState.update { recompute(it.copy(spellFilter = it.spellFilter.copy(classId = classId))) }
    }

    fun toggleSpellRitual() {
        _uiState.update { recompute(it.copy(spellFilter = it.spellFilter.copy(ritualOnly = !it.spellFilter.ritualOnly))) }
    }

    fun toggleSpellConcentration() {
        _uiState.update {
            recompute(it.copy(spellFilter = it.spellFilter.copy(concentrationOnly = !it.spellFilter.concentrationOnly)))
        }
    }

    fun setMonsterCrBand(band: MonsterCrBand?) {
        _uiState.update {
            recompute(
                it.copy(
                    monsterCrBand = band,
                    monsterFilter = it.monsterFilter.copy(minCr = band?.minCr, maxCr = band?.maxCr),
                ),
            )
        }
    }

    fun setMonsterType(type: CreatureType?) {
        _uiState.update { recompute(it.copy(monsterFilter = it.monsterFilter.copy(creatureType = type))) }
    }

    fun setMonsterSize(size: CreatureSize?) {
        _uiState.update { recompute(it.copy(monsterFilter = it.monsterFilter.copy(size = size))) }
    }

    fun toggleMonsterAnimalsOnly() {
        _uiState.update {
            recompute(it.copy(monsterFilter = it.monsterFilter.copy(animalsOnly = !it.monsterFilter.animalsOnly)))
        }
    }

    fun setMagicItemRarity(rarity: String?) {
        _uiState.update { recompute(it.copy(magicItemFilter = it.magicItemFilter.copy(rarity = rarity))) }
    }

    fun setMagicItemAttunement(requires: Boolean?) {
        _uiState.update { recompute(it.copy(magicItemFilter = it.magicItemFilter.copy(requiresAttunement = requires))) }
    }

    fun setEquipmentKind(kind: EquipmentKind) {
        _uiState.update { recompute(it.copy(equipmentFilter = it.equipmentFilter.copy(kind = kind))) }
    }

    fun setGlossaryCategory(category: String?) {
        _uiState.update { recompute(it.copy(glossaryFilter = it.glossaryFilter.copy(category = category))) }
    }

    fun clearFilters() {
        _uiState.update {
            recompute(
                it.copy(
                    query = "",
                    bookmarksOnly = false,
                    spellFilter = SpellFilter(),
                    monsterFilter = MonsterFilter(),
                    monsterCrBand = null,
                    magicItemFilter = MagicItemFilter(),
                    equipmentFilter = EquipmentFilter(),
                    glossaryFilter = GlossaryFilter(),
                ),
            )
        }
    }

    fun openDetail(category: CompendiumCategory, id: String) {
        val detail = resolveDetail(category, id)
        _uiState.update { it.copy(selectedDetail = detail) }
    }

    fun dismissDetail() {
        _uiState.update { it.copy(selectedDetail = null) }
    }

    fun toggleBookmark(category: CompendiumCategory, id: String) {
        val key = bookmarkKey(category, id)
        val updatedKeys = if (prefsRepo != null) {
            prefsRepo.toggleBookmark(key).bookmarkedEntryKeys
        } else {
            val current = _uiState.value.bookmarkedKeys
            if (key in current) current - key else current + key
        }
        _uiState.update { recompute(it.copy(bookmarkedKeys = updatedKeys)) }
    }

    private fun recompute(state: CompendiumUiState): CompendiumUiState {
        val pack = mergedPack.content
        val corePackId = pack.manifest.packId
        val bookmarks = state.bookmarkedKeys

        fun makeRow(
            cat: CompendiumCategory,
            provCategory: String,
            id: String,
            name: String,
            subtitle: String,
        ): CompendiumRowItem {
            val key = bookmarkKey(cat, id)
            val src = mergedPack.sourcePackFor(provCategory, id) ?: corePackId
            return CompendiumRowItem(
                category = cat,
                id = id,
                name = name,
                subtitle = subtitle,
                bookmarkKey = key,
                isBookmarked = key in bookmarks,
                sourcePackId = src,
                isCustomPack = src != corePackId,
            )
        }

        val equipTotal = pack.weapons.size + pack.armor.size + pack.consumables.size + pack.gear.size + pack.tools.size
        val counts = linkedMapOf(
            CompendiumCategory.SPELLS to pack.spells.size,
            CompendiumCategory.MONSTERS to pack.monsters.size,
            CompendiumCategory.MAGIC_ITEMS to pack.magicItems.size,
            CompendiumCategory.EQUIPMENT to equipTotal,
            CompendiumCategory.CLASSES to pack.classes.size,
            CompendiumCategory.SPECIES to pack.species.size,
            CompendiumCategory.BACKGROUNDS to pack.backgrounds.size,
            CompendiumCategory.FEATS to pack.feats.size,
            CompendiumCategory.GLOSSARY to pack.glossary.size,
        )

        val rawRows = when {
            state.category == CompendiumCategory.ALL && state.query.isBlank() && !state.bookmarksOnly -> emptyList()
            state.category == CompendiumCategory.ALL && state.query.isBlank() && state.bookmarksOnly -> {
                bookmarks.mapNotNull { key ->
                    val sep = key.indexOf(':')
                    if (sep <= 0) return@mapNotNull null
                    val cat = runCatching { CompendiumCategory.valueOf(key.substring(0, sep)) }.getOrNull() ?: return@mapNotNull null
                    val id = key.substring(sep + 1)
                    buildRowForEntity(cat, id, corePackId, bookmarks)
                }.sortedBy { it.name.lowercase() }
            }
            state.category == CompendiumCategory.ALL -> {
                searchIndex.searchAll(state.query, limit = 120).mapNotNull { hit ->
                    val row = buildRowForEntity(hit.category, hit.id, corePackId, bookmarks)
                    if (state.bookmarksOnly && row?.isBookmarked != true) null else row
                }
            }
            state.category == CompendiumCategory.SPELLS -> {
                searchIndex.searchSpells(state.spellFilter.copy(query = state.query)).map { sp ->
                    makeRow(CompendiumCategory.SPELLS, "spell", sp.id, sp.name, formatSpellSubtitle(sp))
                }
            }
            state.category == CompendiumCategory.MONSTERS -> {
                searchIndex.searchMonsters(state.monsterFilter.copy(query = state.query)).map { m ->
                    makeRow(CompendiumCategory.MONSTERS, "monster", m.id, m.name, formatMonsterSubtitle(m))
                }
            }
            state.category == CompendiumCategory.MAGIC_ITEMS -> {
                searchIndex.searchMagicItems(state.magicItemFilter.copy(query = state.query)).map { item ->
                    makeRow(CompendiumCategory.MAGIC_ITEMS, "magicItem", item.id, item.name, formatMagicItemSubtitle(item))
                }
            }
            state.category == CompendiumCategory.EQUIPMENT -> {
                searchIndex.searchEquipment(state.equipmentFilter.copy(query = state.query)).map { item ->
                    val provCat = when (item.kind) {
                        EquipmentKind.WEAPONS -> "weapon"
                        EquipmentKind.ARMOR -> "armor"
                        EquipmentKind.CONSUMABLES -> "consumable"
                        EquipmentKind.GEAR -> "gear"
                        EquipmentKind.TOOLS -> "tool"
                        EquipmentKind.ALL -> "gear"
                    }
                    makeRow(CompendiumCategory.EQUIPMENT, provCat, item.id, item.name, formatEquipmentSubtitle(item))
                }
            }
            state.category == CompendiumCategory.CLASSES -> {
                searchIndex.searchClasses(state.query).map { cls ->
                    val saves = cls.savingThrows.joinToString("/") { it.name }
                    makeRow(CompendiumCategory.CLASSES, "class", cls.id, cls.name, "d${cls.hitDie} Hit Die · Saves: $saves")
                }
            }
            state.category == CompendiumCategory.SPECIES -> {
                searchIndex.searchSpecies(state.query).map { sp ->
                    val dv = if (sp.darkvisionFt > 0) " · Darkvision ${sp.darkvisionFt} ft" else ""
                    makeRow(CompendiumCategory.SPECIES, "species", sp.id, sp.name, "${formatTitleCase(sp.size.name)} · ${sp.speedFt} ft$dv")
                }
            }
            state.category == CompendiumCategory.BACKGROUNDS -> {
                searchIndex.searchBackgrounds(state.query).map { bg ->
                    val abilities = bg.abilityScoreOptions.joinToString(", ") { it.name }
                    makeRow(CompendiumCategory.BACKGROUNDS, "background", bg.id, bg.name, "Abilities: $abilities")
                }
            }
            state.category == CompendiumCategory.FEATS -> {
                searchIndex.searchFeats(state.query).map { f ->
                    val pre = if (f.prerequisite.isNotBlank()) " · ${f.prerequisite}" else ""
                    makeRow(CompendiumCategory.FEATS, "feat", f.id, f.name, "${formatTitleCase(f.category)}$pre")
                }
            }
            state.category == CompendiumCategory.GLOSSARY -> {
                searchIndex.searchGlossary(state.glossaryFilter.copy(query = state.query)).map { g ->
                    makeRow(CompendiumCategory.GLOSSARY, "glossary", g.id, g.term, formatTitleCase(g.category))
                }
            }
            else -> emptyList()
        }

        val finalRows = if (state.bookmarksOnly && state.category != CompendiumCategory.ALL) {
            rawRows.filter { it.isBookmarked }
        } else {
            rawRows
        }

        val rarityOrder = listOf("Common", "Uncommon", "Rare", "Very Rare", "Legendary", "Artifact", "Varies")
        val rarities = pack.magicItems.values.map { it.rarity }.distinct()
            .sortedBy { r -> rarityOrder.indexOfFirst { it.equals(r, ignoreCase = true) }.let { if (it < 0) 99 else it } }

        val glossaryCats = pack.glossary.values.map { it.category }.distinct().sorted()
        val classesList = pack.classes.values.sortedBy { it.name.lowercase() }.map { it.id to it.name }

        return state.copy(
            results = finalRows,
            categoryCounts = counts,
            availableRarities = rarities,
            availableGlossaryCategories = glossaryCats,
            availableClasses = classesList,
        )
    }

    private fun buildRowForEntity(
        cat: CompendiumCategory,
        id: String,
        corePackId: String,
        bookmarks: Set<String>,
    ): CompendiumRowItem? {
        val pack = mergedPack.content
        val key = bookmarkKey(cat, id)
        fun packSrc(provCat: String): Pair<String, Boolean> {
            val src = mergedPack.sourcePackFor(provCat, id) ?: corePackId
            return src to (src != corePackId)
        }
        return when (cat) {
            CompendiumCategory.SPELLS -> pack.spells[id]?.let { sp ->
                val (src, custom) = packSrc("spell")
                CompendiumRowItem(cat, id, sp.name, formatSpellSubtitle(sp), key, key in bookmarks, src, custom)
            }
            CompendiumCategory.MONSTERS -> pack.monsters[id]?.let { m ->
                val (src, custom) = packSrc("monster")
                CompendiumRowItem(cat, id, m.name, formatMonsterSubtitle(m), key, key in bookmarks, src, custom)
            }
            CompendiumCategory.MAGIC_ITEMS -> pack.magicItems[id]?.let { item ->
                val (src, custom) = packSrc("magicItem")
                CompendiumRowItem(cat, id, item.name, formatMagicItemSubtitle(item), key, key in bookmarks, src, custom)
            }
            CompendiumCategory.EQUIPMENT -> {
                val equipItem = searchIndex.searchEquipment(EquipmentFilter()).firstOrNull { it.id == id } ?: return null
                val provCat = when (equipItem.kind) {
                    EquipmentKind.WEAPONS -> "weapon"
                    EquipmentKind.ARMOR -> "armor"
                    EquipmentKind.CONSUMABLES -> "consumable"
                    EquipmentKind.GEAR -> "gear"
                    EquipmentKind.TOOLS -> "tool"
                    EquipmentKind.ALL -> "gear"
                }
                val (src, custom) = packSrc(provCat)
                CompendiumRowItem(cat, id, equipItem.name, formatEquipmentSubtitle(equipItem), key, key in bookmarks, src, custom)
            }
            CompendiumCategory.CLASSES -> pack.classes[id]?.let { cls ->
                val (src, custom) = packSrc("class")
                val saves = cls.savingThrows.joinToString("/") { it.name }
                CompendiumRowItem(cat, id, cls.name, "d${cls.hitDie} Hit Die · Saves: $saves", key, key in bookmarks, src, custom)
            }
            CompendiumCategory.SPECIES -> pack.species[id]?.let { sp ->
                val (src, custom) = packSrc("species")
                CompendiumRowItem(cat, id, sp.name, "${formatTitleCase(sp.size.name)} · ${sp.speedFt} ft", key, key in bookmarks, src, custom)
            }
            CompendiumCategory.BACKGROUNDS -> pack.backgrounds[id]?.let { bg ->
                val (src, custom) = packSrc("background")
                CompendiumRowItem(cat, id, bg.name, "Abilities: ${bg.abilityScoreOptions.joinToString(", ") { it.name }}", key, key in bookmarks, src, custom)
            }
            CompendiumCategory.FEATS -> pack.feats[id]?.let { f ->
                val (src, custom) = packSrc("feat")
                CompendiumRowItem(cat, id, f.name, formatTitleCase(f.category), key, key in bookmarks, src, custom)
            }
            CompendiumCategory.GLOSSARY -> pack.glossary[id]?.let { g ->
                val (src, custom) = packSrc("glossary")
                CompendiumRowItem(cat, id, g.term, formatTitleCase(g.category), key, key in bookmarks, src, custom)
            }
            CompendiumCategory.ALL -> null
        }
    }

    private fun resolveDetail(category: CompendiumCategory, id: String): CompendiumDetailSelection? {
        val pack = mergedPack.content
        val corePackId = pack.manifest.packId
        fun prov(cat: String): Pair<String, Boolean> {
            val src = mergedPack.sourcePackFor(cat, id) ?: corePackId
            return src to (src != corePackId)
        }
        return when (category) {
            CompendiumCategory.SPELLS -> pack.spells[id]?.let {
                val (src, custom) = prov("spell")
                CompendiumDetailSelection.Spell(it, src, custom)
            }
            CompendiumCategory.MONSTERS -> pack.monsters[id]?.let {
                val (src, custom) = prov("monster")
                CompendiumDetailSelection.Monster(it, src, custom)
            }
            CompendiumCategory.MAGIC_ITEMS -> pack.magicItems[id]?.let {
                val (src, custom) = prov("magicItem")
                CompendiumDetailSelection.MagicItem(it, src, custom)
            }
            CompendiumCategory.EQUIPMENT -> {
                val item = searchIndex.searchEquipment().firstOrNull { it.id == id } ?: return null
                val provCat = when (item.kind) {
                    EquipmentKind.WEAPONS -> "weapon"
                    EquipmentKind.ARMOR -> "armor"
                    EquipmentKind.CONSUMABLES -> "consumable"
                    EquipmentKind.GEAR -> "gear"
                    EquipmentKind.TOOLS -> "tool"
                    EquipmentKind.ALL -> "gear"
                }
                val (src, custom) = prov(provCat)
                CompendiumDetailSelection.Equipment(item, src, custom)
            }
            CompendiumCategory.CLASSES -> pack.classes[id]?.let {
                val (src, custom) = prov("class")
                CompendiumDetailSelection.CharClass(it, src, custom)
            }
            CompendiumCategory.SPECIES -> pack.species[id]?.let {
                val (src, custom) = prov("species")
                CompendiumDetailSelection.Species(it, src, custom)
            }
            CompendiumCategory.BACKGROUNDS -> pack.backgrounds[id]?.let {
                val (src, custom) = prov("background")
                CompendiumDetailSelection.Background(it, src, custom)
            }
            CompendiumCategory.FEATS -> pack.feats[id]?.let {
                val (src, custom) = prov("feat")
                CompendiumDetailSelection.Feat(it, src, custom)
            }
            CompendiumCategory.GLOSSARY -> pack.glossary[id]?.let {
                val (src, custom) = prov("glossary")
                CompendiumDetailSelection.Glossary(it, src, custom)
            }
            CompendiumCategory.ALL -> null
        }
    }

    private fun formatSpellSubtitle(sp: SpellDef): String {
        val levelText = if (sp.level == 0) "Cantrip" else "Level ${sp.level}"
        val schoolText = formatTitleCase(sp.school.name)
        val tags = buildList {
            if (sp.concentration) add("Conc.")
            if (sp.ritual) add("Ritual")
        }
        return (listOf(levelText, schoolText) + tags).joinToString(" · ")
    }

    private fun formatMonsterSubtitle(m: MonsterDef): String =
        "CR ${m.cr} · ${formatTitleCase(m.creatureType.name)} · AC ${m.ac} · HP ${m.hpAverage}"

    private fun formatMagicItemSubtitle(item: MagicItemDef): String {
        val attune = if (item.requiresAttunement) " · Attunement" else ""
        return "${item.rarity} · ${item.category}$attune"
    }

    private fun formatEquipmentSubtitle(item: CompendiumEquipmentItem): String = when {
        item.weapon != null -> "${item.weapon!!.damageDice} ${formatTitleCase(item.weapon!!.damageType.name)} · ${formatTitleCase(item.weapon!!.mastery.name)}"
        item.armor != null -> "AC ${item.armor!!.baseAc} · ${formatTitleCase(item.armor!!.category.name)}"
        item.consumable != null -> "Consumable"
        item.tool != null -> item.tool!!.category.ifBlank { "Tool" }
        item.gear != null -> item.gear!!.costText.ifBlank { "Adventuring gear" }
        else -> item.subtitle
    }
}
