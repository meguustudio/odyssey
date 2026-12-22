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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import tech.meguustudio.odyssey.engine.dm.DmEncounter
import tech.meguustudio.odyssey.engine.dm.DmEncounterBudget
import tech.meguustudio.odyssey.engine.rules.EncounterDifficulty
import tech.meguustudio.odyssey.ui.theme.LocalGrimoireColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PocketDmScreen(
    encounters: List<DmEncounter>,
    budgetFor: (DmEncounter) -> DmEncounterBudget,
    onBack: () -> Unit,
    onOpenCompendium: () -> Unit,
    onCreateEncounter: (String) -> Unit,
    onOpenEncounter: (String) -> Unit,
    onDeleteEncounter: (String) -> Unit,
) {
    val colors = LocalGrimoireColors.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<DmEncounter?>(null) }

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
                        text = stringResource(R.string.dm_title),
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
            Surface(color = colors.parchmentSurface, tonalElevation = 0.dp) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        Button(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.brassGold,
                                contentColor = colors.onBrass,
                            ),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.dm_new_encounter),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        if (encounters.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 24.dp, vertical = 40.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.dm_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.parchmentText,
                )
                Text(
                    text = stringResource(R.string.dm_empty_encounters),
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
                itemsIndexed(encounters, key = { _, e -> e.id }) { idx, enc ->
                    val budget = budgetFor(enc)
                    val diffColor = when (budget.difficulty) {
                        EncounterDifficulty.LOW -> colors.emeraldHeal
                        EncounterDifficulty.MODERATE -> colors.brassGold
                        EncounterDifficulty.HIGH -> colors.crimsonHp
                        null -> colors.mutedInk
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 72.dp)
                            .clickable { onOpenEncounter(enc.id) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = enc.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.parchmentText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${enc.combatants.size} combatants · Round ${enc.round} · ${budget.totalMonsterXp} XP",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedInk,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = budget.ratingLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = diffColor,
                        )
                        IconButton(onClick = { pendingDelete = enc }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.common_delete),
                                tint = colors.mutedInk,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (idx < encounters.lastIndex) {
                        HorizontalDivider(color = colors.dividerLine, thickness = 1.dp)
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = colors.parchmentSurface,
            title = { Text(stringResource(R.string.dm_new_encounter), color = colors.parchmentText) },
            text = {
                GrimoireTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.dm_encounter_name),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreateEncounter(name.ifBlank { "New encounter" })
                        showCreateDialog = false
                    },
                ) {
                    Text(stringResource(R.string.common_add), color = colors.brassGold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(stringResource(R.string.common_cancel), color = colors.mutedInk)
                }
            },
        )
    }

    pendingDelete?.let { enc ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.parchmentSurface,
            title = { Text(stringResource(R.string.dm_delete_title, enc.name), color = colors.parchmentText) },
            text = { Text(stringResource(R.string.dm_delete_body), style = MaterialTheme.typography.bodyMedium, color = colors.mutedInk) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteEncounter(enc.id)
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
