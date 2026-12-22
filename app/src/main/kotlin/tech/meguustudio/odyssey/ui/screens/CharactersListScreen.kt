package tech.meguustudio.odyssey.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.meguustudio.odyssey.R
import tech.meguustudio.odyssey.engine.character.TabletopCharacterRecord
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.ui.theme.LocalGrimoireColors
import tech.meguustudio.odyssey.viewmodel.CompendiumViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharactersListScreen(
    pack: ContentPack,
    characters: List<TabletopCharacterRecord>,
    onBack: () -> Unit,
    onCreateNew: () -> Unit,
    onOpenCharacter: (String) -> Unit,
    onDuplicateCharacter: (String) -> Unit,
    onDeleteCharacter: (String) -> Unit,
    onOpenCompendium: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    var pendingDelete by remember { mutableStateOf<TabletopCharacterRecord?>(null) }

    Scaffold(
        containerColor = colors.inkBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.parchmentSurface,
                    titleContentColor = colors.parchmentText,
                    navigationIconContentColor = colors.parchmentText,
                    actionIconContentColor = colors.parchmentText,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.sheet_roster_title),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                },
                actions = {
                    IconButton(onClick = onOpenCompendium) {
                        Icon(
                            painter = painterResource(R.drawable.ic_book_codex),
                            contentDescription = stringResource(R.string.compendium_title),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                color = colors.parchmentSurface,
                tonalElevation = 0.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        Button(
                            onClick = onCreateNew,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.brassGold,
                                contentColor = colors.onBrass,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.sheet_new_character),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        if (characters.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 24.dp, vertical = 40.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.sheet_roster_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.parchmentText,
                )
                Text(
                    text = stringResource(R.string.sheet_empty_roster),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.mutedInk,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
            ) {
                itemsIndexed(characters, key = { _, rec -> rec.id }) { index, record ->
                    CharacterRosterRow(
                        pack = pack,
                        record = record,
                        onClick = { onOpenCharacter(record.id) },
                        onDuplicate = { onDuplicateCharacter(record.id) },
                        onDelete = { pendingDelete = record },
                    )
                    if (index < characters.lastIndex) {
                        HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                    }
                }
            }
        }
    }

    pendingDelete?.let { record ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.parchmentSurface,
            title = {
                Text(
                    text = stringResource(R.string.sheet_delete_title, record.sheet.name),
                    color = colors.parchmentText,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.sheet_delete_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedInk,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCharacter(record.id)
                        pendingDelete = null
                    },
                ) {
                    Text(stringResource(R.string.common_delete), color = colors.crimsonHp)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.common_cancel), color = colors.mutedInk)
                }
            },
        )
    }
}

@Composable
private fun CharacterRosterRow(
    pack: ContentPack,
    record: TabletopCharacterRecord,
    onClick: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val sheet = record.sheet
    val cls = pack.classes[sheet.classId]
    val className = cls?.name ?: CompendiumViewModel.formatTitleCase(sheet.classId.substringAfterLast('.'))
    val speciesName = pack.species[sheet.speciesId]?.name ?: ""
    val subclassName = sheet.subclassId?.let { sid ->
        cls?.subclasses?.firstOrNull { it.id == sid }?.name
    }
    val subtitle = buildList {
        add("Lv ${sheet.level}")
        if (speciesName.isNotBlank()) add(speciesName)
        add(className)
        if (!subclassName.isNullOrBlank()) add(subclassName)
    }.joinToString(" · ")
    val ac = runCatching { sheet.armorClass(pack) }.getOrDefault(10)
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = sheet.name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.parchmentText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "HP ${sheet.currentHp}/${sheet.maxHp}",
                style = MaterialTheme.typography.labelSmall,
                color = if (sheet.currentHp <= sheet.maxHp / 2 && sheet.currentHp > 0) {
                    colors.amberWarn
                } else if (sheet.currentHp == 0) {
                    colors.crimsonHp
                } else {
                    colors.parchmentText
                },
            )
            Text(
                text = "AC $ac · PB +${sheet.proficiencyBonus}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedInk,
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.common_more),
                    tint = colors.mutedInk,
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = colors.vellumCard,
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.common_duplicate), color = colors.parchmentText) },
                    onClick = {
                        menuExpanded = false
                        onDuplicate()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.common_delete), color = colors.crimsonHp) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    },
                )
            }
        }
    }
}
