package tech.meguustudio.odyssey.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.meguustudio.odyssey.R
import tech.meguustudio.odyssey.data.LocalSaveRepository
import tech.meguustudio.odyssey.engine.character.TabletopCharacterRecord
import tech.meguustudio.odyssey.engine.dm.DmEncounter
import tech.meguustudio.odyssey.engine.dm.DmEncounterBudget
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.save.SavedRunSnapshot
import tech.meguustudio.odyssey.ui.theme.GrimoireTypeTokens
import tech.meguustudio.odyssey.ui.theme.LocalGrimoireColors
import tech.meguustudio.odyssey.viewmodel.CompendiumViewModel

data class HubDelveResume(
    val slotId: Int,
    val snapshot: SavedRunSnapshot,
)

sealed interface HubResumeTarget {
    data class Character(val record: TabletopCharacterRecord) : HubResumeTarget
    data class Encounter(val encounter: DmEncounter, val budget: DmEncounterBudget) : HubResumeTarget
    data class Delve(val resume: HubDelveResume) : HubResumeTarget
}

@Composable
fun LandingHubScreen(
    pack: ContentPack,
    compendiumCount: Int,
    activePackCount: Int,
    resumeTarget: HubResumeTarget?,
    characterCount: Int,
    encounterCount: Int,
    occupiedDelveSlots: Int,
    onOpenSettings: () -> Unit,
    onResumeCharacter: (String) -> Unit,
    onResumeEncounter: (String) -> Unit,
    onResumeDelve: (Int) -> Unit,
    onCreateFirstCharacter: () -> Unit,
    onOpenCharacters: () -> Unit,
    onOpenCompendium: () -> Unit,
    onOpenPocketDm: () -> Unit,
    onOpenDelveArena: () -> Unit,
) {
    val colors = LocalGrimoireColors.current

    Scaffold(
        containerColor = colors.inkBg,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 28.dp),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_odyssey_emblem),
                            contentDescription = null,
                            tint = colors.brassGold,
                            modifier = Modifier.size(26.dp),
                        )
                        Text(
                            text = stringResource(R.string.hub_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.parchmentText,
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.hub_settings),
                            tint = colors.mutedInk,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            item {
                Spacer(Modifier.height(14.dp))
                QuickResumeSurface(
                    pack = pack,
                    resumeTarget = resumeTarget,
                    onResumeCharacter = onResumeCharacter,
                    onResumeEncounter = onResumeEncounter,
                    onResumeDelve = onResumeDelve,
                    onCreateFirstCharacter = onCreateFirstCharacter,
                )
            }

            item {
                Spacer(Modifier.height(24.dp))
                HubModuleRow(
                    iconRes = R.drawable.ic_hero_sheet,
                    title = stringResource(R.string.hub_module_characters),
                    subtitle = stringResource(R.string.hub_module_characters_desc),
                    countText = characterCount.takeIf { it > 0 }?.toString(),
                    onClick = onOpenCharacters,
                )
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                HubModuleRow(
                    iconRes = R.drawable.ic_book_codex,
                    title = stringResource(R.string.hub_module_compendium),
                    subtitle = stringResource(R.string.hub_module_compendium_desc),
                    countText = compendiumCount.toString(),
                    onClick = onOpenCompendium,
                )
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                HubModuleRow(
                    iconRes = R.drawable.ic_dm_crown,
                    title = stringResource(R.string.hub_module_dm),
                    subtitle = stringResource(R.string.hub_module_dm_desc),
                    countText = encounterCount.takeIf { it > 0 }?.toString(),
                    onClick = onOpenPocketDm,
                )
                HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                HubModuleRow(
                    iconRes = R.drawable.ic_sword,
                    title = stringResource(R.string.hub_module_arena),
                    subtitle = stringResource(R.string.hub_module_arena_desc),
                    countText = occupiedDelveSlots.takeIf { it > 0 }?.toString(),
                    onClick = onOpenDelveArena,
                )
            }

            item {
                Spacer(Modifier.height(28.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onOpenSettings),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.hub_footer_packs,
                            activePackCount,
                            activePackCount,
                        ),
                        style = GrimoireTypeTokens.UiCaption,
                        color = colors.mutedInk,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickResumeSurface(
    pack: ContentPack,
    resumeTarget: HubResumeTarget?,
    onResumeCharacter: (String) -> Unit,
    onResumeEncounter: (String) -> Unit,
    onResumeDelve: (Int) -> Unit,
    onCreateFirstCharacter: () -> Unit,
) {
    val colors = LocalGrimoireColors.current

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.parchmentSurface,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            when (resumeTarget) {
                is HubResumeTarget.Character -> {
                    val sheet = resumeTarget.record.sheet
                    val className = pack.classes[sheet.classId]?.name
                        ?: CompendiumViewModel.formatTitleCase(sheet.classId.substringAfterLast('.'))
                    val speciesName = pack.species[sheet.speciesId]?.name ?: ""
                    val ac = runCatching { sheet.armorClass(pack) }.getOrDefault(10)

                    ResumeHeaderRow(sheet.name, stringResource(R.string.hub_resume_tag_character))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            R.string.hub_resume_character_subtitle,
                            sheet.level,
                            speciesName,
                            className,
                        ).replace("  ", " "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.hub_resume_character_meta,
                            sheet.currentHp,
                            sheet.maxHp,
                            ac,
                            sheet.proficiencyBonus,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.parchmentText,
                    )
                    Spacer(Modifier.height(16.dp))
                    ResumePrimaryButton(stringResource(R.string.hub_resume_cta_character)) {
                        onResumeCharacter(resumeTarget.record.id)
                    }
                }

                is HubResumeTarget.Encounter -> {
                    val enc = resumeTarget.encounter
                    ResumeHeaderRow(enc.name, stringResource(R.string.hub_resume_tag_encounter))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.hub_resume_encounter_subtitle, enc.round),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedInk,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.hub_resume_encounter_meta,
                            enc.combatants.size,
                            resumeTarget.budget.totalMonsterXp,
                            resumeTarget.budget.ratingLabel,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.parchmentText,
                    )
                    Spacer(Modifier.height(16.dp))
                    ResumePrimaryButton(stringResource(R.string.hub_resume_cta_encounter)) {
                        onResumeEncounter(enc.id)
                    }
                }

                is HubResumeTarget.Delve -> {
                    val snap = resumeTarget.resume.snapshot
                    val lead = snap.party.first()
                    val className = pack.classes[lead.classId]?.name
                        ?: CompendiumViewModel.formatTitleCase(lead.classId.substringAfterLast('.'))
                    val speciesName = pack.species[lead.speciesId]?.name ?: ""

                    ResumeHeaderRow(lead.name, stringResource(R.string.hub_resume_tag_delve))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            R.string.hub_resume_delve_subtitle,
                            lead.level,
                            speciesName.ifBlank { className },
                            if (speciesName.isBlank()) snap.difficulty.displayName else className,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.hub_resume_delve_meta,
                            snap.floorNumber,
                            snap.party.size,
                            LocalSaveRepository.SLOT_COUNT + 1,
                            lead.goldGp,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.parchmentText,
                    )
                    Spacer(Modifier.height(16.dp))
                    ResumePrimaryButton(stringResource(R.string.hub_resume_cta_delve)) {
                        onResumeDelve(resumeTarget.resume.slotId)
                    }
                }

                null -> {
                    Text(
                        text = stringResource(R.string.hub_resume_empty_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.parchmentText,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.hub_resume_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedInk,
                    )
                    Spacer(Modifier.height(16.dp))
                    ResumePrimaryButton(
                        label = stringResource(R.string.hub_resume_empty_cta),
                        onClick = onCreateFirstCharacter,
                    )
                }
            }
        }
    }
}

@Composable
private fun ResumeHeaderRow(title: String, tag: String) {
    val colors = LocalGrimoireColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.parchmentText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = tag,
            style = GrimoireTypeTokens.UiCaption,
            color = colors.mutedInk,
        )
    }
}

@Composable
private fun ResumePrimaryButton(label: String, onClick: () -> Unit) {
    val colors = LocalGrimoireColors.current
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.brassGold,
            contentColor = colors.onBrass,
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun HubModuleRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    countText: String?,
    onClick: () -> Unit,
) {
    val colors = LocalGrimoireColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = colors.parchmentText,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.parchmentText,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedInk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (countText != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = countText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = colors.mutedInk,
            )
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.disabledInk,
            modifier = Modifier.size(20.dp),
        )
    }
}
