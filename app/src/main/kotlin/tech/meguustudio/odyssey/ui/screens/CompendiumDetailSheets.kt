package tech.meguustudio.odyssey.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import tech.meguustudio.odyssey.R
import tech.meguustudio.odyssey.engine.compendium.CompendiumEquipmentItem
import tech.meguustudio.odyssey.engine.pack.BackgroundDef
import tech.meguustudio.odyssey.engine.pack.ClassDef
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.FeatDef
import tech.meguustudio.odyssey.engine.pack.GlossaryEntry
import tech.meguustudio.odyssey.engine.pack.MagicItemDef
import tech.meguustudio.odyssey.engine.pack.MonsterDef
import tech.meguustudio.odyssey.engine.pack.SpeciesDef
import tech.meguustudio.odyssey.engine.pack.SpellDef
import tech.meguustudio.odyssey.engine.pack.StatBlockEntry
import tech.meguustudio.odyssey.engine.rules.Ability
import tech.meguustudio.odyssey.ui.theme.GrimoireTypeTokens
import tech.meguustudio.odyssey.ui.theme.LocalGrimoireColors
import tech.meguustudio.odyssey.viewmodel.CompendiumDetailSelection
import tech.meguustudio.odyssey.viewmodel.CompendiumViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompendiumDetailSheet(
    selection: CompendiumDetailSelection,
    pack: ContentPack,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.parchmentSurface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
        ) {
            when (selection) {
                is CompendiumDetailSelection.Spell -> SpellDetailBody(
                    spell = selection.def,
                    pack = pack,
                    isBookmarked = isBookmarked,
                    onToggleBookmark = onToggleBookmark,
                )
                is CompendiumDetailSelection.Monster -> MonsterDetailBody(
                    monster = selection.def,
                    isBookmarked = isBookmarked,
                    onToggleBookmark = onToggleBookmark,
                )
                is CompendiumDetailSelection.MagicItem -> MagicItemDetailBody(
                    item = selection.def,
                    isBookmarked = isBookmarked,
                    onToggleBookmark = onToggleBookmark,
                )
                is CompendiumDetailSelection.Equipment -> EquipmentDetailBody(
                    item = selection.item,
                    isBookmarked = isBookmarked,
                    onToggleBookmark = onToggleBookmark,
                )
                is CompendiumDetailSelection.CharClass -> ClassDetailBody(
                    cls = selection.def,
                    isBookmarked = isBookmarked,
                    onToggleBookmark = onToggleBookmark,
                )
                is CompendiumDetailSelection.Species -> SpeciesDetailBody(
                    species = selection.def,
                    isBookmarked = isBookmarked,
                    onToggleBookmark = onToggleBookmark,
                )
                is CompendiumDetailSelection.Background -> BackgroundDetailBody(
                    bg = selection.def,
                    pack = pack,
                    isBookmarked = isBookmarked,
                    onToggleBookmark = onToggleBookmark,
                )
                is CompendiumDetailSelection.Feat -> FeatDetailBody(
                    feat = selection.def,
                    isBookmarked = isBookmarked,
                    onToggleBookmark = onToggleBookmark,
                )
                is CompendiumDetailSelection.Glossary -> GlossaryDetailBody(
                    entry = selection.def,
                    isBookmarked = isBookmarked,
                    onToggleBookmark = onToggleBookmark,
                )
            }

            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
            Spacer(Modifier.height(8.dp))
            val sourceText = if (selection.isCustomPack && selection.sourcePackId != null) {
                stringResource(R.string.compendium_detail_source, selection.sourcePackId!!)
            } else {
                stringResource(R.string.compendium_detail_source_core)
            }
            Text(
                text = sourceText,
                style = GrimoireTypeTokens.UiCaption,
                color = colors.mutedInk,
            )
        }
    }
}

@Composable
private fun DetailHeader(
    title: String,
    subtitle: String,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.parchmentText,
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedInk,
                )
            }
        }
        IconButton(onClick = onToggleBookmark) {
            Icon(
                painter = painterResource(R.drawable.ic_book_codex),
                contentDescription = stringResource(
                    if (isBookmarked) R.string.common_remove_bookmark else R.string.common_bookmark,
                ),
                tint = if (isBookmarked) colors.brassGold else colors.mutedInk,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SpellDetailBody(
    spell: SpellDef,
    pack: ContentPack,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val schoolName = CompendiumViewModel.formatTitleCase(spell.school.name)
    val levelLabel = if (spell.level == 0) "$schoolName cantrip" else "Level ${spell.level} $schoolName"
    val subtitle = if (spell.ritual) "$levelLabel · Ritual" else levelLabel

    DetailHeader(spell.name, subtitle, isBookmarked, onToggleBookmark)
    Spacer(Modifier.height(14.dp))

    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
    Row(modifier = Modifier.fillMaxWidth()) {
        SpecCell(
            label = stringResource(R.string.compendium_detail_casting_time),
            value = spell.castingTimeText.ifBlank { CompendiumViewModel.formatTitleCase(spell.castingTime.name) },
            modifier = Modifier.weight(1f),
        )
        VerticalDivider(color = colors.dividerLine, thickness = 1.dp, modifier = Modifier.height(54.dp))
        SpecCell(
            label = stringResource(R.string.compendium_detail_range),
            value = spell.rangeText.ifBlank { CompendiumViewModel.formatTitleCase(spell.rangeZone) },
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        )
    }
    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
    Row(modifier = Modifier.fillMaxWidth()) {
        SpecCell(
            label = stringResource(R.string.compendium_detail_components),
            value = spell.componentsText.ifBlank { "-" },
            modifier = Modifier.weight(1f),
        )
        VerticalDivider(color = colors.dividerLine, thickness = 1.dp, modifier = Modifier.height(54.dp))
        SpecCell(
            label = stringResource(R.string.compendium_detail_duration),
            value = spell.durationText.ifBlank { "-" },
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        )
    }
    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)

    Spacer(Modifier.height(16.dp))
    Text(
        text = spell.description.ifBlank { spell.summary },
        style = MaterialTheme.typography.bodyLarge,
        color = colors.parchmentText,
    )

    if (spell.higherLevelText.isNotBlank()) {
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.compendium_detail_higher_levels),
            style = MaterialTheme.typography.labelLarge,
            color = colors.brassGold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = spell.higherLevelText,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.parchmentText,
        )
    }

    if (spell.classes.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        val classNames = spell.classes.map { id ->
            pack.classes[id]?.name ?: CompendiumViewModel.formatTitleCase(id.substringAfterLast('.'))
        }.joinToString(", ")
        InlineKeyValue(stringResource(R.string.compendium_detail_classes), classNames)
    }
}

@Composable
private fun SpecCell(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = LocalGrimoireColors.current
    Column(modifier = modifier.padding(vertical = 8.dp)) {
        Text(
            text = label,
            style = GrimoireTypeTokens.UiCaption,
            color = colors.mutedInk,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = colors.parchmentText,
        )
    }
}

@Composable
private fun MonsterDetailBody(
    monster: MonsterDef,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val subtypeText = if (monster.subtype.isNotBlank()) " (${monster.subtype})" else ""
    val alignText = if (monster.alignment.isNotBlank()) ", ${monster.alignment}" else ""
    val subtitle = "${CompendiumViewModel.formatTitleCase(monster.size.name)} ${CompendiumViewModel.formatTitleCase(monster.creatureType.name)}$subtypeText$alignText"

    DetailHeader(monster.name, subtitle, isBookmarked, onToggleBookmark)
    Spacer(Modifier.height(12.dp))
    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
    Spacer(Modifier.height(10.dp))

    val acLine = if (monster.acNote.isNotBlank()) "${monster.ac} (${monster.acNote})" else "${monster.ac}"
    Text(
        text = "AC $acLine · HP ${monster.hpAverage} (${monster.hpDice}) · CR ${monster.cr} (${monster.xp} XP)",
        style = MaterialTheme.typography.labelSmall,
        color = colors.parchmentText,
    )
    if (monster.speedText.isNotBlank()) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Speed ${monster.speedText}",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedInk,
        )
    }

    Spacer(Modifier.height(12.dp))
    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
    ) {
        Ability.entries.forEach { ability ->
            val score = monster.abilities[ability] ?: 10
            val mod = Ability.modifier(score)
            val modStr = if (mod >= 0) "+$mod" else "$mod"
            val saveVal = monster.savingThrows[ability]
            val saveStr = saveVal?.let { if (it >= 0) "+$it" else "$it" } ?: modStr
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = ability.name,
                    style = GrimoireTypeTokens.MicroBadge,
                    color = colors.mutedInk,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$score",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.parchmentText,
                )
                Text(
                    text = modStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.parchmentText,
                    textAlign = TextAlign.Center,
                )
                if (saveVal != null) {
                    Text(
                        text = "S $saveStr",
                        style = GrimoireTypeTokens.MicroBadge,
                        color = colors.brassGold,
                    )
                }
            }
        }
    }
    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
    Spacer(Modifier.height(10.dp))

    if (monster.skills.isNotEmpty()) {
        val text = monster.skills.entries.joinToString(", ") { (skill, bonus) ->
            "${CompendiumViewModel.formatTitleCase(skill.name)} ${if (bonus >= 0) "+$bonus" else "$bonus"}"
        }
        InlineKeyValue(stringResource(R.string.compendium_detail_skills), text)
    }
    if (monster.damageVulnerabilities.isNotEmpty()) {
        InlineKeyValue(
            stringResource(R.string.compendium_detail_vulnerabilities),
            monster.damageVulnerabilities.joinToString(", ") { CompendiumViewModel.formatTitleCase(it.name) },
        )
    }
    if (monster.damageResistances.isNotEmpty()) {
        InlineKeyValue(
            stringResource(R.string.compendium_detail_resistances),
            monster.damageResistances.joinToString(", ") { CompendiumViewModel.formatTitleCase(it.name) },
        )
    }
    if (monster.damageImmunities.isNotEmpty()) {
        InlineKeyValue(
            stringResource(R.string.compendium_detail_immunities),
            monster.damageImmunities.joinToString(", ") { CompendiumViewModel.formatTitleCase(it.name) },
        )
    }
    if (monster.conditionImmunities.isNotEmpty()) {
        InlineKeyValue(
            stringResource(R.string.compendium_detail_cond_immunities),
            monster.conditionImmunities.joinToString(", ") { CompendiumViewModel.formatTitleCase(it.name) },
        )
    }
    if (monster.gearText.isNotBlank()) InlineKeyValue(stringResource(R.string.compendium_detail_gear), monster.gearText)
    if (monster.sensesText.isNotBlank()) InlineKeyValue(stringResource(R.string.compendium_detail_senses), monster.sensesText)
    if (monster.languages.isNotBlank()) InlineKeyValue(stringResource(R.string.compendium_detail_languages), monster.languages)
    if (monster.habitat.isNotBlank()) InlineKeyValue(stringResource(R.string.compendium_detail_habitat), monster.habitat)
    if (monster.treasure.isNotBlank()) InlineKeyValue(stringResource(R.string.compendium_detail_treasure), monster.treasure)

    StatBlockSection(stringResource(R.string.compendium_detail_traits), monster.traitEntries)
    StatBlockSection(stringResource(R.string.compendium_detail_actions), monster.actionEntries)
    StatBlockSection(stringResource(R.string.compendium_detail_bonus_actions), monster.bonusActionEntries)
    StatBlockSection(stringResource(R.string.compendium_detail_reactions), monster.reactionEntries)
    if (monster.legendaryActionEntries.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.compendium_detail_legendary_actions),
            style = MaterialTheme.typography.titleMedium,
            color = colors.brassGold,
        )
        HorizontalDivider(color = colors.dividerLine, thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))
        if (monster.legendaryActionHeader.isNotBlank()) {
            Text(
                text = monster.legendaryActionHeader,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedInk,
            )
            Spacer(Modifier.height(6.dp))
        }
        monster.legendaryActionEntries.forEach { entry ->
            StatBlockEntryRow(entry)
        }
    }
}

@Composable
private fun StatBlockSection(title: String, entries: List<StatBlockEntry>) {
    if (entries.isEmpty()) return
    val colors = LocalGrimoireColors.current
    Spacer(Modifier.height(16.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = colors.brassGold,
    )
    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))
    entries.forEach { entry -> StatBlockEntryRow(entry) }
}

@Composable
private fun StatBlockEntryRow(entry: StatBlockEntry) {
    val colors = LocalGrimoireColors.current
    Column(modifier = Modifier.padding(vertical = 5.dp)) {
        Text(
            text = entry.name,
            style = MaterialTheme.typography.labelLarge,
            color = colors.parchmentText,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = entry.text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.parchmentText,
        )
    }
}

@Composable
private fun MagicItemDetailBody(
    item: MagicItemDef,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val subtitle = buildList {
        add(item.category)
        if (item.itemType.isNotBlank()) add(item.itemType)
        add(item.rarity)
    }.joinToString(" · ")
    DetailHeader(item.name, subtitle, isBookmarked, onToggleBookmark)
    Spacer(Modifier.height(12.dp))
    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
    Spacer(Modifier.height(10.dp))
    if (item.requiresAttunement) {
        InlineKeyValue(
            stringResource(R.string.compendium_detail_attunement),
            item.attunementNote.ifBlank { stringResource(R.string.compendium_filter_attune_yes) },
        )
        Spacer(Modifier.height(8.dp))
    }
    Text(
        text = item.description,
        style = MaterialTheme.typography.bodyLarge,
        color = colors.parchmentText,
    )
}

@Composable
private fun EquipmentDetailBody(
    item: CompendiumEquipmentItem,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    DetailHeader(item.name, item.subtitle, isBookmarked, onToggleBookmark)
    Spacer(Modifier.height(12.dp))
    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
    Spacer(Modifier.height(10.dp))

    item.weapon?.let { w ->
        val dmgText = buildString {
            append("${w.damageDice} ${CompendiumViewModel.formatTitleCase(w.damageType.name)}")
            if (w.versatileDice != null) append(" (Versatile ${w.versatileDice})")
        }
        InlineKeyValue(stringResource(R.string.compendium_detail_damage), dmgText)
        InlineKeyValue(stringResource(R.string.compendium_detail_mastery), CompendiumViewModel.formatTitleCase(w.mastery.name))
        if (w.properties.isNotEmpty()) {
            InlineKeyValue(
                stringResource(R.string.compendium_detail_properties),
                w.properties.joinToString(", ") { CompendiumViewModel.formatTitleCase(it.name) },
            )
        }
        InlineKeyValue(stringResource(R.string.compendium_detail_cost), "${w.costGp} GP")
        InlineKeyValue(stringResource(R.string.compendium_detail_weight), "${w.weightLb} lb")
    }
    item.armor?.let { a ->
        val acText = when (a.maxDexBonus) {
            null -> "${a.baseAc} + DEX"
            0 -> "${a.baseAc}"
            else -> "${a.baseAc} + DEX (max ${a.maxDexBonus})"
        }
        InlineKeyValue(stringResource(R.string.compendium_detail_ac), acText)
        InlineKeyValue(stringResource(R.string.compendium_detail_category), CompendiumViewModel.formatTitleCase(a.category.name))
        InlineKeyValue(stringResource(R.string.compendium_detail_cost), "${a.costGp} GP")
        InlineKeyValue(stringResource(R.string.compendium_detail_weight), "${a.weightLb} lb")
    }
    item.consumable?.let { c ->
        InlineKeyValue(stringResource(R.string.compendium_detail_cost), "${c.costGp} GP")
        if (c.summary.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(text = c.summary, style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
        }
    }
    item.gear?.let { g ->
        if (g.costText.isNotBlank()) InlineKeyValue(stringResource(R.string.compendium_detail_cost), g.costText)
        if (g.weightText.isNotBlank()) InlineKeyValue(stringResource(R.string.compendium_detail_weight), g.weightText)
        if (g.description.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(text = g.description, style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
        }
    }
    item.tool?.let { t ->
        if (t.costText.isNotBlank()) InlineKeyValue(stringResource(R.string.compendium_detail_cost), t.costText)
        if (t.weightText.isNotBlank()) InlineKeyValue(stringResource(R.string.compendium_detail_weight), t.weightText)
        if (t.utilize.isNotBlank()) InlineKeyValue(stringResource(R.string.compendium_detail_utilize), t.utilize)
        if (t.craft.isNotBlank()) InlineKeyValue(stringResource(R.string.compendium_detail_craft), t.craft)
        if (t.variants.isNotBlank()) InlineKeyValue(stringResource(R.string.compendium_detail_variants), t.variants)
        if (t.description.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(text = t.description, style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
        }
    }
}

@Composable
private fun ClassDetailBody(
    cls: ClassDef,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val saves = cls.savingThrows.joinToString(", ") { it.name }
    DetailHeader(cls.name, "d${cls.hitDie} Hit Die · Saves: $saves", isBookmarked, onToggleBookmark)
    Spacer(Modifier.height(12.dp))
    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
    Spacer(Modifier.height(10.dp))

    InlineKeyValue(
        stringResource(R.string.compendium_detail_primary_ability),
        cls.primaryAbilities.joinToString(" or ") { it.name },
    )
    if (cls.armorTraining.isNotEmpty()) {
        InlineKeyValue(
            stringResource(R.string.compendium_detail_armor_training),
            cls.armorTraining.joinToString(", ") { CompendiumViewModel.formatTitleCase(it.name) },
        )
    }
    if (cls.weaponProficiencies.isNotEmpty()) {
        InlineKeyValue(
            stringResource(R.string.compendium_detail_weapons),
            cls.weaponProficiencies.joinToString(", "),
        )
    }

    if (cls.description.isNotBlank()) {
        Spacer(Modifier.height(10.dp))
        Text(text = cls.description, style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
    }

    val featuresSorted = cls.featureDescriptions.values.sortedWith(compareBy({ it.level }, { it.name }))
    if (featuresSorted.isNotEmpty()) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.compendium_detail_progression),
            style = MaterialTheme.typography.titleMedium,
            color = colors.brassGold,
        )
        HorizontalDivider(color = colors.dividerLine, thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))
        featuresSorted.forEach { feat ->
            Column(modifier = Modifier.padding(vertical = 5.dp)) {
                Text(
                    text = "Lv ${feat.level} · ${feat.name}",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.parchmentText,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = feat.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedInk,
                )
            }
        }
    }

    if (cls.spellSlotsByLevel.isNotEmpty()) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.compendium_detail_spell_slots),
            style = MaterialTheme.typography.titleMedium,
            color = colors.brassGold,
        )
        HorizontalDivider(color = colors.dividerLine, thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))
        cls.spellSlotsByLevel.entries.sortedBy { it.key }.forEach { (charLv, slots) ->
            val slotSummary = slots.entries.sortedBy { it.key }.joinToString(" · ") { "L${it.key}:${it.value}" }
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(
                    text = "Lv $charLv",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedInk,
                    modifier = Modifier.width(44.dp),
                )
                Text(
                    text = slotSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.parchmentText,
                )
            }
        }
    }

    if (cls.subclasses.isNotEmpty()) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.compendium_detail_subclasses),
            style = MaterialTheme.typography.titleMedium,
            color = colors.brassGold,
        )
        HorizontalDivider(color = colors.dividerLine, thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))
        cls.subclasses.forEach { sub ->
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                Text(
                    text = sub.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.parchmentText,
                )
                if (sub.description.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(text = sub.description, style = MaterialTheme.typography.bodyMedium, color = colors.mutedInk)
                }
                sub.featureDescriptions.values.sortedBy { it.level }.forEach { sf ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Lv ${sf.level} · ${sf.name}: ${sf.description}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.parchmentText,
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeciesDetailBody(
    species: SpeciesDef,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val subtitle = buildList {
        add(CompendiumViewModel.formatTitleCase(species.size.name))
        add("${species.speedFt} ft")
        if (species.darkvisionFt > 0) add("Darkvision ${species.darkvisionFt} ft")
    }.joinToString(" · ")
    DetailHeader(species.name, subtitle, isBookmarked, onToggleBookmark)
    Spacer(Modifier.height(12.dp))
    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
    if (species.summary.isNotBlank()) {
        Spacer(Modifier.height(10.dp))
        Text(text = species.summary, style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
    }
    if (species.traits.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.compendium_detail_traits),
            style = MaterialTheme.typography.titleMedium,
            color = colors.brassGold,
        )
        HorizontalDivider(color = colors.dividerLine, thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))
        species.traits.forEach { tr ->
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Text(text = tr.name, style = MaterialTheme.typography.labelLarge, color = colors.parchmentText)
                Text(text = tr.description, style = MaterialTheme.typography.bodyMedium, color = colors.parchmentText)
            }
        }
    }
    if (species.lineages.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.compendium_detail_lineages),
            style = MaterialTheme.typography.titleMedium,
            color = colors.brassGold,
        )
        HorizontalDivider(color = colors.dividerLine, thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))
        species.lineages.forEach { lin ->
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Text(text = lin.name, style = MaterialTheme.typography.labelLarge, color = colors.parchmentText)
                if (lin.description.isNotBlank()) {
                    Text(text = lin.description, style = MaterialTheme.typography.bodyMedium, color = colors.mutedInk)
                }
            }
        }
    }
}

@Composable
private fun BackgroundDetailBody(
    bg: BackgroundDef,
    pack: ContentPack,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val abilities = bg.abilityScoreOptions.joinToString(", ") { it.name }
    DetailHeader(bg.name, "Abilities: $abilities", isBookmarked, onToggleBookmark)
    Spacer(Modifier.height(12.dp))
    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
    Spacer(Modifier.height(10.dp))
    val featName = pack.feats[bg.originFeatId]?.name ?: CompendiumViewModel.formatTitleCase(bg.originFeatId.substringAfterLast('.'))
    InlineKeyValue(stringResource(R.string.compendium_detail_origin_feat), featName)
    if (bg.skillProficiencies.isNotEmpty()) {
        InlineKeyValue(
            stringResource(R.string.compendium_detail_skills),
            bg.skillProficiencies.joinToString(", ") { CompendiumViewModel.formatTitleCase(it.name) },
        )
    }
    if (bg.toolProficiency.isNotBlank()) InlineKeyValue(stringResource(R.string.compendium_detail_tool_prof), bg.toolProficiency)
    if (bg.startingGoldGp > 0) InlineKeyValue(stringResource(R.string.compendium_detail_starting_gold), "${bg.startingGoldGp} GP")
    if (bg.equipmentSummary.isNotBlank()) InlineKeyValue(stringResource(R.string.compendium_detail_gear), bg.equipmentSummary)
    if (bg.description.isNotBlank()) {
        Spacer(Modifier.height(10.dp))
        Text(text = bg.description, style = MaterialTheme.typography.bodyLarge, color = colors.parchmentText)
    }
}

@Composable
private fun FeatDetailBody(
    feat: FeatDef,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    DetailHeader(feat.name, CompendiumViewModel.formatTitleCase(feat.category), isBookmarked, onToggleBookmark)
    Spacer(Modifier.height(12.dp))
    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
    Spacer(Modifier.height(10.dp))
    if (feat.prerequisite.isNotBlank()) {
        InlineKeyValue(stringResource(R.string.compendium_detail_prerequisite), feat.prerequisite)
    }
    if (feat.repeatable) {
        InlineKeyValue(stringResource(R.string.compendium_detail_repeatable), "Yes")
    }
    Spacer(Modifier.height(8.dp))
    Text(
        text = feat.description.ifBlank { feat.summary },
        style = MaterialTheme.typography.bodyLarge,
        color = colors.parchmentText,
    )
}

@Composable
private fun GlossaryDetailBody(
    entry: GlossaryEntry,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    DetailHeader(entry.term, CompendiumViewModel.formatTitleCase(entry.category), isBookmarked, onToggleBookmark)
    Spacer(Modifier.height(12.dp))
    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
    Spacer(Modifier.height(12.dp))
    Text(
        text = entry.shortTooltip,
        style = MaterialTheme.typography.bodyLarge,
        color = colors.parchmentText,
    )
    if (entry.description.isNotBlank() && entry.description != entry.shortTooltip) {
        Spacer(Modifier.height(10.dp))
        Text(
            text = entry.description,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedInk,
        )
    }
    if (entry.tabletopTip.isNotBlank()) {
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.compendium_detail_at_the_table),
            style = MaterialTheme.typography.labelLarge,
            color = colors.brassGold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = entry.tabletopTip,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.parchmentText,
        )
    }
}

@Composable
private fun InlineKeyValue(label: String, value: String) {
    val colors = LocalGrimoireColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
    ) {
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.labelLarge,
            color = colors.mutedInk,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.parchmentText,
            modifier = Modifier.weight(1f),
        )
    }
}
