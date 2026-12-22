package tech.meguustudio.odyssey.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.meguustudio.odyssey.R
import tech.meguustudio.odyssey.data.LocalSaveRepository
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.rules.GameDifficulty
import tech.meguustudio.odyssey.engine.save.SavedRunSnapshot
import tech.meguustudio.odyssey.ui.components.CodexContent
import tech.meguustudio.odyssey.ui.theme.GrimoireColors
import tech.meguustudio.odyssey.ui.theme.GrimoireTypeTokens
import tech.meguustudio.odyssey.viewmodel.HomeTab
import tech.meguustudio.odyssey.viewmodel.OdysseyUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HeroSelectScreen(
    state: OdysseyUiState,
    onSelectHomeTab: (HomeTab) -> Unit,
    onSelectSlot: (Int) -> Unit,
    onResumeSlot: (Int) -> Unit,
    onDeleteSlot: (Int) -> Unit,
    onSelectDifficulty: (GameDifficulty) -> Unit,
    onOpenCharacterCreator: () -> Unit,
    onRollRandomHero: () -> Unit = {},
    onStartRun: (String) -> Unit,
    onOpenCodex: () -> Unit,
    onOpenCredits: () -> Unit,
    onBackToHub: (() -> Unit)? = null,
) {
    var pendingDeleteSlot by remember { mutableStateOf<Int?>(null) }
    var showSlotsSheet by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = GrimoireColors.InkBg,
        bottomBar = {
            NavigationBar(
                containerColor = GrimoireColors.ParchmentSurface,
                tonalElevation = 0.dp,
            ) {
                listOf(
                    Triple(HomeTab.DELVE, stringResource(R.string.arena_nav_delve), R.drawable.ic_sword),
                    Triple(HomeTab.LIBRARY, stringResource(R.string.arena_nav_library), R.drawable.ic_book_codex),
                    Triple(HomeTab.HEROES, stringResource(R.string.arena_nav_heroes), R.drawable.ic_hero_sheet),
                ).forEach { (tab, label, iconRes) ->
                    val selected = state.homeTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { onSelectHomeTab(tab) },
                        icon = {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = label,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = GrimoireColors.BrassGold,
                            selectedTextColor = GrimoireColors.BrassGold,
                            indicatorColor = GrimoireColors.BrassTint,
                            unselectedIconColor = GrimoireColors.MutedInk,
                            unselectedTextColor = GrimoireColors.MutedInk,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (state.homeTab) {
                HomeTab.DELVE -> DelveHomeTab(
                    state = state,
                    onOpenSlotsSheet = { showSlotsSheet = true },
                    onResumeSlot = onResumeSlot,
                    onSelectDifficulty = onSelectDifficulty,
                    onOpenCharacterCreator = onOpenCharacterCreator,
                    onRollRandomHero = onRollRandomHero,
                    onStartRun = onStartRun,
                    onOpenCodex = onOpenCodex,
                    onOpenCredits = onOpenCredits,
                    onBackToHub = onBackToHub,
                )

                HomeTab.LIBRARY -> LibraryTab(state = state)

                HomeTab.HEROES -> HeroesRosterTab(
                    state = state,
                    onResumeSlot = onResumeSlot,
                    onOpenCharacterCreator = onOpenCharacterCreator,
                )
            }
        }
    }

    if (showSlotsSheet) {
        SavedRunsBottomSheet(
            state = state,
            onDismiss = { showSlotsSheet = false },
            onSelectSlot = { slotId ->
                onSelectSlot(slotId)
                showSlotsSheet = false
            },
            onResumeSlot = { slotId ->
                showSlotsSheet = false
                onResumeSlot(slotId)
            },
            onRequestDeleteSlot = { slotId ->
                showSlotsSheet = false
                pendingDeleteSlot = slotId
            },
        )
    }

    pendingDeleteSlot?.let { slotToDelete ->
        val snap = state.saveSlots[slotToDelete]
        val heroName = snap?.party?.firstOrNull()?.name ?: "this run"
        AlertDialog(
            onDismissRequest = { pendingDeleteSlot = null },
            containerColor = GrimoireColors.ParchmentSurface,
            title = {
                Text(
                    text = stringResource(R.string.arena_delete_slot_title, slotToDelete),
                    style = MaterialTheme.typography.headlineSmall,
                    color = GrimoireColors.CrimsonHp,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.arena_delete_slot_body, heroName, snap?.floorNumber ?: 1),
                    style = MaterialTheme.typography.bodyMedium,
                    color = GrimoireColors.ParchmentText,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSlot(slotToDelete)
                        pendingDeleteSlot = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GrimoireColors.CrimsonHp,
                        contentColor = GrimoireColors.OnCrimson,
                    ),
                ) {
                    Text(stringResource(R.string.arena_delete_run))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSlot = null }) {
                    Text(stringResource(R.string.common_cancel), color = GrimoireColors.MutedInk)
                }
            },
        )
    }
}

@Composable
private fun DelveHomeTab(
    state: OdysseyUiState,
    onOpenSlotsSheet: () -> Unit,
    onResumeSlot: (Int) -> Unit,
    onSelectDifficulty: (GameDifficulty) -> Unit,
    onOpenCharacterCreator: () -> Unit,
    onRollRandomHero: () -> Unit = {},
    onStartRun: (String) -> Unit,
    onOpenCodex: () -> Unit,
    onOpenCredits: () -> Unit,
    onBackToHub: (() -> Unit)? = null,
) {
    val pack = state.pack
    val activeSlotId = state.saveSlots[state.activeSlotId]?.let { state.activeSlotId }
        ?: state.saveSlots.entries.firstOrNull { it.value != null }?.key
    val activeSlotEntry = activeSlotId?.let { id ->
        state.saveSlots[id]?.takeIf { it.party.isNotEmpty() }?.let { id to it }
    }
    val hasActiveRun = activeSlotEntry != null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 28.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onBackToHub != null) {
                        IconButton(onClick = onBackToHub) {
                            Icon(
                                painter = painterResource(R.drawable.ic_d20),
                                contentDescription = stringResource(R.string.arena_back_home),
                                tint = GrimoireColors.BrassGold,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_d20),
                            contentDescription = stringResource(R.string.app_name),
                            tint = GrimoireColors.BrassGold,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.arena_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = GrimoireColors.BrassGold,
                    )
                }
                TextButton(onClick = onOpenCodex) {
                    Icon(
                        painter = painterResource(R.drawable.ic_book_codex),
                        contentDescription = null,
                        tint = GrimoireColors.MutedInk,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.arena_codex),
                        style = MaterialTheme.typography.labelLarge,
                        color = GrimoireColors.ParchmentText,
                    )
                }
            }
        }

        state.statusBanner?.let { banner ->
            item {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = banner,
                    style = MaterialTheme.typography.bodyMedium,
                    color = GrimoireColors.BrassGold,
                )
            }
        }

        if (activeSlotEntry != null) {
            val (slotId, validActiveRun) = activeSlotEntry
            val lead = validActiveRun.party.first()
            val cls = pack.classes[lead.classId]
            val subName = lead.subclassId?.let { sid -> cls?.subclasses?.find { it.id == sid }?.name }

            item {
                val phaseLabel = if (validActiveRun.activeScreenName == "COMBAT") {
                    stringResource(R.string.arena_phase_combat)
                } else {
                    stringResource(R.string.arena_phase_camp)
                }
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.arena_continue),
                        style = MaterialTheme.typography.headlineSmall,
                        color = GrimoireColors.ParchmentText,
                    )
                    TextButton(onClick = onOpenSlotsSheet) {
                        Text(
                            text = stringResource(R.string.arena_slots),
                            style = MaterialTheme.typography.labelLarge,
                            color = GrimoireColors.MutedInk,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GrimoireColors.ParchmentSurface,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = "${lead.name} · Lv ${lead.level} ${cls?.name.orEmpty()}${if (subName != null) " ($subName)" else ""}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GrimoireColors.ParchmentText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Floor ${validActiveRun.floorNumber} · Party ${validActiveRun.party.size}/4 · ${lead.goldGp} GP · ${validActiveRun.difficulty.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GrimoireColors.MutedInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = phaseLabel,
                                style = GrimoireTypeTokens.UiCaption,
                                color = GrimoireColors.EmeraldHeal,
                                maxLines = 1,
                            )
                        }

                        Button(
                            onClick = { onResumeSlot(slotId) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.arena_resume_delve),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(if (hasActiveRun) 12.dp else 20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (hasActiveRun) {
                    FilledTonalButton(
                        onClick = onOpenCharacterCreator,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = GrimoireColors.VellumElevated,
                            contentColor = GrimoireColors.ParchmentText,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.arena_build_custom_hero),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Button(
                        onClick = onOpenCharacterCreator,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.arena_build_custom_hero),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                OutlinedButton(
                    onClick = onRollRandomHero,
                    border = BorderStroke(1.dp, GrimoireColors.BorderSubtle),
                    modifier = Modifier
                        .weight(0.85f)
                        .heightIn(min = if (hasActiveRun) 48.dp else 50.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_d20),
                        contentDescription = null,
                        tint = GrimoireColors.BrassGold,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.arena_roll_random_hero),
                        style = MaterialTheme.typography.labelLarge,
                        color = GrimoireColors.ParchmentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.arena_saves_to_slot, state.targetNewRunSlotId),
                    style = GrimoireTypeTokens.UiCaption,
                    color = GrimoireColors.MutedInk,
                )
                if (!hasActiveRun) {
                    Text(
                        text = stringResource(R.string.arena_saved_runs),
                        style = GrimoireTypeTokens.UiCaption,
                        color = GrimoireColors.MutedInk,
                        modifier = Modifier.clickable(onClick = onOpenSlotsSheet),
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.arena_difficulty),
                style = MaterialTheme.typography.headlineSmall,
                color = GrimoireColors.ParchmentText,
            )
            Spacer(Modifier.height(8.dp))
            val selectedDiffIdx = GameDifficulty.entries.indexOf(state.difficulty)
            TabRow(
                selectedTabIndex = selectedDiffIdx,
                containerColor = GrimoireColors.InkBg,
                contentColor = GrimoireColors.BrassGold,
                indicator = { tabPositions ->
                    if (selectedDiffIdx in tabPositions.indices) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedDiffIdx]),
                            color = GrimoireColors.BrassGold,
                            height = 2.dp,
                        )
                    }
                },
                divider = { HorizontalDivider(color = GrimoireColors.DividerLine) },
            ) {
                GameDifficulty.entries.forEach { diff ->
                    val selected = state.difficulty == diff
                    Tab(
                        selected = selected,
                        onClick = { onSelectDifficulty(diff) },
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .padding(horizontal = 4.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = diff.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) GrimoireColors.BrassGold else GrimoireColors.MutedInk,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = state.difficulty.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = GrimoireColors.MutedInk,
            )
        }

        item {
            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.arena_quick_start_heroes),
                style = MaterialTheme.typography.headlineSmall,
                color = GrimoireColors.ParchmentText,
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(pack.encounters.pregenHeroes, key = { it.id }) { pregen ->
                    val preview = CharacterBuilder.fromPregen(pregen.id, pack)
                    val displayHp = (preview.maxHp * state.difficulty.heroHpMultiplier).roundToInt()
                    val cls = pack.classes.getValue(pregen.classId)
                    val sp = pack.species.getValue(pregen.speciesId)
                    val bg = pack.backgrounds.getValue(pregen.backgroundId)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GrimoireColors.VellumCard,
                        onClick = { onStartRun(pregen.id) },
                        modifier = Modifier.width(204.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painter = painterResource(classIconRes(cls.id)),
                                    contentDescription = cls.name,
                                    tint = GrimoireColors.BrassGold,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "HP $displayHp · AC ${preview.armorClass(pack)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GrimoireColors.ParchmentText,
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = pregen.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GrimoireColors.ParchmentText,
                                    maxLines = 1,
                                )
                                Text(
                                    text = "${cls.name} · ${sp.name} · ${bg.name}",
                                    style = GrimoireTypeTokens.UiCaption,
                                    color = GrimoireColors.MutedInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = pregenHook(cls.id),
                                style = MaterialTheme.typography.bodyMedium,
                                color = GrimoireColors.MutedInk,
                                minLines = 2,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = onOpenCredits) {
                    Text(
                        text = stringResource(R.string.arena_about_licenses),
                        style = MaterialTheme.typography.labelMedium,
                        color = GrimoireColors.MutedInk,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavedRunsBottomSheet(
    state: OdysseyUiState,
    onDismiss: () -> Unit,
    onSelectSlot: (Int) -> Unit,
    onResumeSlot: (Int) -> Unit,
    onRequestDeleteSlot: (Int) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = GrimoireColors.ParchmentSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.arena_saved_runs),
                style = MaterialTheme.typography.headlineSmall,
                color = GrimoireColors.ParchmentText,
            )
            Spacer(Modifier.height(8.dp))
            (1..LocalSaveRepository.SLOT_COUNT).forEachIndexed { idx, slotId ->
                if (idx > 0) {
                    HorizontalDivider(color = GrimoireColors.DividerLine)
                }
                val snap = state.saveSlots[slotId]
                val lead = snap?.party?.firstOrNull()
                if (snap == null || lead == null) {
                    val isTarget = state.targetNewRunSlotId == slotId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectSlot(slotId) }
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.arena_slot_empty, slotId),
                                style = MaterialTheme.typography.titleMedium,
                                color = GrimoireColors.ParchmentText,
                            )
                            Text(
                                text = stringResource(R.string.arena_slot_available),
                                style = MaterialTheme.typography.bodyMedium,
                                color = GrimoireColors.MutedInk,
                            )
                        }
                        Text(
                            text = if (isTarget) stringResource(R.string.arena_slot_target) else stringResource(R.string.arena_slot_select),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isTarget) GrimoireColors.BrassGold else GrimoireColors.MutedInk,
                        )
                    }
                } else {
                    val cls = state.pack.classes[lead.classId]
                    val phase = if (snap.activeScreenName == "COMBAT") {
                        stringResource(R.string.arena_phase_combat)
                    } else {
                        stringResource(R.string.arena_phase_camp)
                    }
                    val timeText = remember(snap.savedAtEpochMs) {
                        if (snap.savedAtEpochMs > 0L) {
                            SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(snap.savedAtEpochMs))
                        } else {
                            "Saved"
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${lead.name} · Lv ${lead.level} ${cls?.name.orEmpty()}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GrimoireColors.ParchmentText,
                                )
                                Text(
                                    text = "Slot $slotId · Floor ${snap.floorNumber} · Party ${snap.party.size}/4 · ${lead.goldGp} GP · ${snap.difficulty.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GrimoireColors.MutedInk,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(phase, style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.EmeraldHeal)
                                Text(timeText, style = MaterialTheme.typography.labelSmall, color = GrimoireColors.MutedInk)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { onRequestDeleteSlot(slotId) }) {
                                Text(stringResource(R.string.common_delete), style = MaterialTheme.typography.labelLarge, color = GrimoireColors.CrimsonHp)
                            }
                            FilledTonalButton(
                                onClick = { onResumeSlot(slotId) },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = GrimoireColors.BrassTint,
                                    contentColor = GrimoireColors.BrassGold,
                                ),
                            ) {
                                Text(stringResource(R.string.arena_resume), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryTab(state: OdysseyUiState) {
    val pack = state.pack
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.arena_library_title),
            style = MaterialTheme.typography.headlineSmall,
            color = GrimoireColors.ParchmentText,
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_pack_box),
                    contentDescription = "Core Pack",
                    tint = GrimoireColors.EmeraldHeal,
                    modifier = Modifier.size(20.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${pack.manifest.name} (${pack.manifest.version})",
                        style = MaterialTheme.typography.titleMedium,
                        color = GrimoireColors.ParchmentText,
                    )
                    Text(
                        text = "${pack.classes.size} classes · ${pack.species.size} species · ${pack.spells.size} spells · ${pack.glossary.size} rules",
                        style = MaterialTheme.typography.labelSmall,
                        color = GrimoireColors.MutedInk,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = GrimoireColors.DividerLine)
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Custom packs (.odysseypack)",
                style = MaterialTheme.typography.labelLarge,
                color = GrimoireColors.ParchmentText,
            )
            Text(
                text = stringResource(R.string.arena_library_custom_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = GrimoireColors.MutedInk,
            )
            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = GrimoireColors.DividerLine)
        }

        CodexContent(
            pack = pack,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun HeroesRosterTab(
    state: OdysseyUiState,
    onResumeSlot: (Int) -> Unit,
    onOpenCharacterCreator: () -> Unit,
) {
    val occupied = state.saveSlots.entries.filter { it.value?.party?.isNotEmpty() == true }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(vertical = 20.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.arena_heroes_title),
                style = MaterialTheme.typography.headlineSmall,
                color = GrimoireColors.ParchmentText,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.arena_heroes_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = GrimoireColors.MutedInk,
            )
            Spacer(Modifier.height(16.dp))
        }

        if (occupied.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.arena_heroes_empty),
                    style = MaterialTheme.typography.titleMedium,
                    color = GrimoireColors.ParchmentText,
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onOpenCharacterCreator,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(stringResource(R.string.arena_build_custom_hero), style = MaterialTheme.typography.labelLarge)
                }
            }
        } else {
            items(occupied, key = { it.key }) { (slotId, snap) ->
                val snapshot = snap ?: return@items
                val lead = snapshot.party.first()
                val cls = state.pack.classes[lead.classId]
                val sp = state.pack.species[lead.speciesId]
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onResumeSlot(slotId) }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = lead.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = GrimoireColors.ParchmentText,
                            )
                            Text(
                                text = "Lv ${lead.level} ${cls?.name.orEmpty()} · ${sp?.name.orEmpty()} · Floor ${snapshot.floorNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = GrimoireColors.MutedInk,
                            )
                        }
                        Text(
                            text = stringResource(R.string.arena_heroes_open),
                            style = MaterialTheme.typography.labelLarge,
                            color = GrimoireColors.BrassGold,
                        )
                    }
                    HorizontalDivider(color = GrimoireColors.DividerLine)
                }
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.arena_heroes_tabletop_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = GrimoireColors.MutedInk,
            )
        }
    }
}

internal fun classIconRes(classId: String): Int = when (classId) {
    "srd:class.barbarian" -> R.drawable.ic_rage_flame
    "srd:class.bard" -> R.drawable.ic_bard_lute
    "srd:class.druid" -> R.drawable.ic_wild_shape
    "srd:class.paladin" -> R.drawable.ic_smite_burst
    "srd:class.ranger" -> R.drawable.ic_hunter_mark
    "srd:class.monk" -> R.drawable.ic_focus_lotus
    "srd:class.cleric", "srd:class.wizard", "srd:class.sorcerer", "srd:class.warlock" -> R.drawable.ic_spark
    else -> R.drawable.ic_sword
}

internal fun pregenHook(classId: String): String = when (classId) {
    "srd:class.fighter" -> "AC 19, Second Wind, 3 Weapon Masteries"
    "srd:class.rogue" -> "Vex and Nick dual blades, Sneak Attack, Alert"
    "srd:class.cleric" -> "Cure Wounds, Bonus Action Healing Word, Bless"
    "srd:class.wizard" -> "Fire Bolt, Magic Missile, Shield Reaction"
    "srd:class.barbarian" -> "Rage damage resistance, Greataxe Cleave, d12 HP"
    "srd:class.paladin" -> "Lay on Hands, Fire Breath, Lv 1 Paladin spells"
    "srd:class.ranger" -> "Hunter's Mark, Longbow Slow, Shortsword Vex"
    "srd:class.monk" -> "Unarmed Martial Arts, Bonus Strike, Halfling Luck"
    "srd:class.bard" -> "Bardic Inspiration d6, Vicious Mockery, Healing Word"
    "srd:class.sorcerer" -> "Innate Sorcery, Chromatic Orb, Magic Missile"
    "srd:class.warlock" -> "Eldritch Blast, Hex, Short-Rest Pact Magic"
    "srd:class.druid" -> "Shillelagh, Entangle, Cure Wounds, Primal Order"
    else -> "Ready for Floor 1"
}
