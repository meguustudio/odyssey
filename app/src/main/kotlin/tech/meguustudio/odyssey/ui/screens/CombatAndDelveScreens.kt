package tech.meguustudio.odyssey.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.meguustudio.odyssey.R
import tech.meguustudio.odyssey.engine.combat.*
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.DungeonEventOptionDef
import tech.meguustudio.odyssey.engine.pack.GlossaryEntry
import tech.meguustudio.odyssey.engine.rules.*
import tech.meguustudio.odyssey.ui.components.TurnCoachBanner
import tech.meguustudio.odyssey.ui.components.computeTurnCoachHint
import tech.meguustudio.odyssey.ui.components.formatGlossaryCategory
import tech.meguustudio.odyssey.ui.theme.GrimoireColors
import tech.meguustudio.odyssey.ui.theme.GrimoireTypeTokens
import tech.meguustudio.odyssey.viewmodel.ActionTab
import tech.meguustudio.odyssey.viewmodel.OdysseyUiState

@Composable
fun CombatScreen(
    state: OdysseyUiState,
    onOpenDrawer: () -> Unit,
    onOpenCodex: () -> Unit,
    onToggleCoach: () -> Unit,
    onSelectTarget: (String) -> Unit,
    onSelectAllyTarget: (String) -> Unit,
    onSelectCleaveTarget: (String?) -> Unit,
    onSelectCunningStrike: (CunningStrikeOption) -> Unit,
    onSelectSpellSlotLevel: (Int?) -> Unit,
    onSelectTab: (ActionTab) -> Unit,
    onToggleUnarmedStrip: () -> Unit,
    onSelectUnarmedMode: (UnarmedStrikeMode) -> Unit,
    onTogglePunchAndGrab: () -> Unit,
    onSelectOpenHandTechnique: (OpenHandTechnique) -> Unit,
    onSetMonkFocusEnhanced: (Boolean) -> Unit,
    onToggleGiantAncestryOnHit: () -> Unit,
    onToggleLayOnHandsStrip: () -> Unit,
    onSelectMetamagic: (MetamagicOption?) -> Unit = {},
    onToggleWildShapeStrip: () -> Unit = {},
    onToggleBardicInspirationStrip: () -> Unit = {},
    onToggleFontOfMagicStrip: () -> Unit = {},
    onToggleLandsAidStrip: () -> Unit = {},
    onCommand: (CombatCommand) -> Unit,
    onOpenGlossary: (String) -> Unit,
    onOpenDiceLog: () -> Unit,
) {
    val combat = state.combatState ?: return
    val pack = state.pack
    val actor = combat.activeActor
    val actorSheet = actor.sheet
    val listState = rememberLazyListState()
    val visibleEntries = remember(state.journal) { state.journal.takeLast(40) }

    LaunchedEffect(visibleEntries.size) {
        if (visibleEntries.isNotEmpty()) {
            listState.animateScrollToItem(visibleEntries.lastIndex)
        }
    }

    Scaffold(
        containerColor = GrimoireColors.InkBg,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = GrimoireColors.ParchmentSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(52.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = "Fl ${state.floorNumber} · Rm ${state.roomNumber} · Rd ${combat.round}",
                                style = MaterialTheme.typography.titleMedium,
                                color = GrimoireColors.BrassGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (actor.isDying) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_skull),
                                        contentDescription = stringResource(R.string.arena_combat_dying),
                                        tint = GrimoireColors.CrimsonHp,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "${actor.name} · 0/${actor.maxHp} · ${stringResource(R.string.arena_combat_dying)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GrimoireColors.CrimsonHp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .clickable { onOpenGlossary("srd:glossary.death_saving_throws") },
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_heart),
                                        contentDescription = stringResource(R.string.sheet_hp_label),
                                        tint = if (actor.isBloodied) GrimoireColors.CrimsonHp else GrimoireColors.EmeraldHeal,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    val tempSuffix = if (actor.tempHp > 0) "+${actor.tempHp}" else ""
                                    Text(
                                        text = "${actor.name} ${actor.currentHp}$tempSuffix/${actor.maxHp}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (actor.isBloodied) GrimoireColors.CrimsonHp else GrimoireColors.ParchmentText,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .clickable { onOpenGlossary("srd:glossary.hp") },
                                    )
                                    Icon(
                                        painter = painterResource(R.drawable.ic_shield),
                                        contentDescription = stringResource(R.string.sheet_ac_label),
                                        tint = GrimoireColors.BrassGold,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "AC ${actor.effectiveAc}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GrimoireColors.BrassGold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.clickable { onOpenGlossary("srd:glossary.ac") },
                                    )
                                }
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = onToggleCoach,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 0.dp, minHeight = 36.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.arena_coach),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (state.turnCoachEnabled) GrimoireColors.EmeraldHeal else GrimoireColors.MutedInk,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            IconButton(
                                onClick = onOpenCodex,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_book_codex),
                                    contentDescription = stringResource(R.string.arena_combat_rules_codex),
                                    tint = GrimoireColors.MutedInk,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            TextButton(
                                onClick = onOpenDrawer,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 0.dp, minHeight = 36.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.arena_sheet),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GrimoireColors.BrassGold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = GrimoireColors.DividerLine)

                state.latestRollEvent?.let { latest ->
                    val (pillBg, pillAccent) = when {
                        combat.pendingPrompt is InterruptPrompt.ShieldReactionPrompt ||
                            combat.pendingPrompt is InterruptPrompt.DivineSmitePrompt ||
                            combat.pendingPrompt is InterruptPrompt.HellishRebukePrompt ||
                            combat.pendingPrompt is InterruptPrompt.CuttingWordsPrompt ->
                            GrimoireColors.ArcaneTint to GrimoireColors.ArcaneBlue
                        combat.pendingPrompt is InterruptPrompt.UncannyDodgePrompt ||
                            combat.pendingPrompt is InterruptPrompt.DeflectAttacksPrompt ||
                            combat.pendingPrompt is InterruptPrompt.StonesEndurancePrompt ||
                            combat.pendingPrompt is InterruptPrompt.StormsThunderPrompt ->
                            GrimoireColors.AmberTint to GrimoireColors.AmberWarn
                        combat.pendingPrompt is InterruptPrompt.HeroicInspirationPrompt ||
                            combat.pendingPrompt is InterruptPrompt.StunningStrikePrompt ||
                            combat.pendingPrompt is InterruptPrompt.BardicInspirationPrompt ->
                            GrimoireColors.BrassTint to GrimoireColors.BrassGold
                        actor.isDying -> GrimoireColors.CrimsonTint to GrimoireColors.CrimsonHp
                        else -> GrimoireColors.VellumCard to GrimoireColors.BrassGold
                    }
                    Surface(
                        color = pillBg,
                        onClick = onOpenDiceLog,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_d20),
                                    contentDescription = "Dice Log",
                                    tint = pillAccent,
                                    modifier = Modifier.size(14.dp),
                                )
                                val mathText = latest.roll?.formatMath() ?: latest.damageRoll?.formatMath() ?: ""
                                Text(
                                    text = mathText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = pillAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "Log",
                                style = GrimoireTypeTokens.UiCaption,
                                color = GrimoireColors.MutedInk,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                    HorizontalDivider(color = GrimoireColors.DividerLine)
                }
            }
        },
        bottomBar = {
            Column(modifier = Modifier.navigationBarsPadding()) {
                val pending = combat.pendingPrompt
                if (state.turnCoachEnabled && actor.faction == Faction.PARTY && pending == null && !actor.isDying) {
                    computeTurnCoachHint(state, actor, pack)?.let { hint ->
                        TurnCoachBanner(hint = hint, onTapLearn = onOpenGlossary)
                    }
                }

                when (pending) {
                    is InterruptPrompt.ShieldReactionPrompt -> ShieldReactionBar(
                        prompt = pending,
                        onRespond = { cast -> onCommand(CombatCommand.RespondShieldReaction(pending.defenderId, cast)) },
                    )
                    is InterruptPrompt.HeroicInspirationPrompt -> HeroicInspirationBar(
                        prompt = pending,
                        onRespond = { use -> onCommand(CombatCommand.RespondHeroicInspiration(pending.actorId, use)) },
                    )
                    is InterruptPrompt.UncannyDodgePrompt -> UncannyDodgeBar(
                        prompt = pending,
                        onRespond = { use -> onCommand(CombatCommand.RespondUncannyDodge(pending.defenderId, use)) },
                    )
                    is InterruptPrompt.StonesEndurancePrompt -> {
                        val conMod = combat.combatants[pending.defenderId]?.abilityMod(Ability.CON) ?: 0
                        val usesLeft = combat.combatants[pending.defenderId]?.sheet?.speciesTraitUsesRemaining ?: 0
                        StonesEnduranceBar(
                            prompt = pending,
                            conMod = conMod,
                            usesLeft = usesLeft,
                            onRespond = { use -> onCommand(CombatCommand.RespondStonesEndurance(pending.defenderId, use)) },
                        )
                    }
                    is InterruptPrompt.StormsThunderPrompt -> {
                        val attackerName = combat.combatants[pending.attackerId]?.name ?: "Attacker"
                        val usesLeft = combat.combatants[pending.defenderId]?.sheet?.speciesTraitUsesRemaining ?: 0
                        StormsThunderBar(
                            prompt = pending,
                            attackerName = attackerName,
                            usesLeft = usesLeft,
                            onRespond = { use -> onCommand(CombatCommand.RespondStormsThunder(pending.defenderId, use)) },
                        )
                    }
                    is InterruptPrompt.HellishRebukePrompt -> {
                        val attackerName = combat.combatants[pending.attackerId]?.name ?: "Attacker"
                        val dc = combat.combatants[pending.defenderId]?.sheet?.let { s ->
                            maxOf(s.speciesSpellSaveDc(), s.spellSaveDc(pack) ?: 0)
                        } ?: 12
                        HellishRebukeBar(
                            prompt = pending,
                            attackerName = attackerName,
                            saveDc = dc,
                            onRespond = { cast, slotLevel ->
                                onCommand(CombatCommand.RespondHellishRebuke(pending.defenderId, cast, slotLevel))
                            },
                        )
                    }
                    is InterruptPrompt.DivineSmitePrompt -> {
                        val targetName = combat.combatants[pending.targetId]?.name ?: "Target"
                        DivineSmiteBar(
                            prompt = pending,
                            targetName = targetName,
                            onRespond = { use, slotLevel ->
                                onCommand(CombatCommand.RespondDivineSmite(pending.actorId, use, slotLevel))
                            },
                        )
                    }
                    is InterruptPrompt.DeflectAttacksPrompt -> {
                        val defender = combat.combatants[pending.defenderId]
                        val bonus = (defender?.abilityMod(Ability.DEX) ?: 0) + (defender?.sheet?.level ?: 3)
                        DeflectAttacksBar(
                            prompt = pending,
                            flatBonus = bonus,
                            onRespond = { use, redirect ->
                                onCommand(
                                    CombatCommand.RespondDeflectAttacks(
                                        defenderId = pending.defenderId,
                                        useDeflect = use,
                                        redirectIfZero = redirect,
                                        redirectTargetId = if (redirect) pending.attackerId else null,
                                    )
                                )
                            },
                        )
                    }
                    is InterruptPrompt.StunningStrikePrompt -> {
                        val targetName = combat.combatants[pending.targetId]?.name ?: "Target"
                        val dc = combat.combatants[pending.actorId]?.sheet?.monkFocusSaveDc() ?: 13
                        StunningStrikeBar(
                            prompt = pending,
                            targetName = targetName,
                            saveDc = dc,
                            onRespond = { use -> onCommand(CombatCommand.RespondStunningStrike(pending.actorId, use)) },
                        )
                    }
                    is InterruptPrompt.CuttingWordsPrompt -> {
                        val defenderName = combat.combatants[pending.defenderId]?.name ?: "Ally"
                        val bardLevel = combat.combatants[pending.bardId]?.sheet?.level ?: 3
                        val dieExpr = SrdMath.bardicInspirationDie(bardLevel)
                        CuttingWordsBar(
                            prompt = pending,
                            defenderName = defenderName,
                            dieExpr = dieExpr,
                            onRespond = { use -> onCommand(CombatCommand.RespondCuttingWords(pending.bardId, use)) },
                        )
                    }
                    is InterruptPrompt.BardicInspirationPrompt -> {
                        val targetAc = combat.combatants[pending.targetId]?.effectiveAc ?: 0
                        BardicInspirationBar(
                            prompt = pending,
                            targetAc = targetAc,
                            onRespond = { use -> onCommand(CombatCommand.RespondBardicInspiration(pending.actorId, use)) },
                        )
                    }
                    null -> {
                        if (actor.faction == Faction.PARTY && actor.isDying) {
                            DeathSaveBar(
                                actor = actor,
                                onRollDeathSave = { onCommand(CombatCommand.RollDeathSave(actor.id)) },
                                onOpenGlossary = onOpenGlossary,
                            )
                        } else if (actor.faction == Faction.PARTY && actorSheet != null) {
                            ActionDock(
                                state = state,
                                actor = actor,
                                onSelectCleaveTarget = onSelectCleaveTarget,
                                onSelectCunningStrike = onSelectCunningStrike,
                                onSelectSpellSlotLevel = onSelectSpellSlotLevel,
                                onSelectTab = onSelectTab,
                                onToggleUnarmedStrip = onToggleUnarmedStrip,
                                onSelectUnarmedMode = onSelectUnarmedMode,
                                onTogglePunchAndGrab = onTogglePunchAndGrab,
                                onSelectOpenHandTechnique = onSelectOpenHandTechnique,
                                onSetMonkFocusEnhanced = onSetMonkFocusEnhanced,
                                onToggleGiantAncestryOnHit = onToggleGiantAncestryOnHit,
                                onToggleLayOnHandsStrip = onToggleLayOnHandsStrip,
                                onSelectMetamagic = onSelectMetamagic,
                                onToggleWildShapeStrip = onToggleWildShapeStrip,
                                onToggleBardicInspirationStrip = onToggleBardicInspirationStrip,
                                onToggleFontOfMagicStrip = onToggleFontOfMagicStrip,
                                onToggleLandsAidStrip = onToggleLandsAidStrip,
                                onCommand = onCommand,
                                onOpenGlossary = onOpenGlossary,
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            MergedContextAndPartyStrip(
                state = state,
                combat = combat,
                actor = actor,
                onSelectAllyTarget = onSelectAllyTarget,
                onOpenGlossary = onOpenGlossary,
            )

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(combat.enemies, key = { it.id }) { enemy ->
                    val selected = enemy.id == state.selectedTargetId
                    val isCleaveSecond = enemy.id == state.selectedCleaveTargetId
                    val isMarked = actor.huntersMarkTargetId == enemy.id
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) GrimoireColors.VellumCard else GrimoireColors.ParchmentSurface,
                        border = if (selected && enemy.isAlive) {
                            BorderStroke(1.5.dp, GrimoireColors.BrassGold)
                        } else if (isCleaveSecond && enemy.isAlive) {
                            BorderStroke(1.dp, GrimoireColors.EmeraldHeal)
                        } else {
                            null
                        },
                        onClick = { if (enemy.isAlive) onSelectTarget(enemy.id) },
                    ) {
                        Column(
                            modifier = Modifier
                                .width(144.dp)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = enemy.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (enemy.isAlive) GrimoireColors.ParchmentText else GrimoireColors.MutedInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isCleaveSecond) {
                                    Text(
                                        text = "Cleave",
                                        style = GrimoireTypeTokens.UiCaption,
                                        color = GrimoireColors.EmeraldHeal,
                                        modifier = Modifier.padding(start = 4.dp),
                                    )
                                }
                            }
                            Text(
                                text = "${enemy.zone.displayName()} · AC ${enemy.effectiveAc}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) GrimoireColors.BrassGold else GrimoireColors.MutedInk,
                                maxLines = 1,
                                modifier = Modifier.clickable { onOpenGlossary("srd:glossary.zones") },
                            )
                            LinearProgressIndicator(
                                progress = { (enemy.currentHp.toFloat() / enemy.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = if (enemy.isAlive) GrimoireColors.CrimsonHp else GrimoireColors.DividerLine,
                                trackColor = GrimoireColors.DividerLine,
                            )
                            val statusText = if (!enemy.isAlive) {
                                "Defeated"
                            } else {
                                buildString {
                                    append("${enemy.currentHp}/${enemy.maxHp}")
                                    when {
                                        Condition.STUNNED in enemy.conditions -> append(" · Stunned")
                                        enemy.grappledByActorId != null -> append(" · Grappled")
                                        isMarked -> append(" · Marked")
                                        enemy.isBloodied -> append(" · Bloodied")
                                        enemy.conditions.isNotEmpty() -> append(" · ${enemy.conditions.first().displayName()}")
                                    }
                                }
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = GrimoireColors.MutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            state.statusBanner?.let { banner ->
                Surface(
                    color = GrimoireColors.CrimsonTint,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 3.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = banner,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = GrimoireColors.ParchmentText,
                    )
                }
            }

            HorizontalDivider(color = GrimoireColors.DividerLine, modifier = Modifier.padding(vertical = 2.dp))

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(visibleEntries) { index, entry ->
                    JournalEntryItem(
                        entry = entry,
                        pack = pack,
                        showGlossaryByDefault = index >= visibleEntries.size - 2,
                        onOpenGlossary = onOpenGlossary,
                    )
                }
            }
        }
    }
}

@Composable
private fun MergedContextAndPartyStrip(
    state: OdysseyUiState,
    combat: CombatState,
    actor: Combatant,
    onSelectAllyTarget: (String) -> Unit,
    onOpenGlossary: (String) -> Unit,
) {
    val resumeCtx = when (val p = combat.pendingPrompt) {
        is InterruptPrompt.ShieldReactionPrompt -> p.resumeContext
        is InterruptPrompt.UncannyDodgePrompt -> p.resumeContext
        is InterruptPrompt.StonesEndurancePrompt -> p.resumeContext
        is InterruptPrompt.StormsThunderPrompt -> p.resumeContext
        is InterruptPrompt.HellishRebukePrompt -> p.resumeContext
        is InterruptPrompt.DeflectAttacksPrompt -> p.resumeContext
        else -> null
    }
    val torchLit = state.currentTerrain?.terrainTags?.contains(TerrainTag.DIM_LIGHT_OR_DARKNESS) == true &&
        TerrainTag.DIM_LIGHT_OR_DARKNESS !in combat.terrainTags
    val showPartyStrip = combat.partyMembers.size >= 2
    val hasBuffs = actor.concentration != null ||
        actor.conditions.isNotEmpty() ||
        actor.hasted ||
        actor.slowSpellActive ||
        actor.blessed ||
        actor.hidden ||
        actor.economy.steadyAimActive ||
        actor.spiritGuardiansActive ||
        actor.beaconOfHopeActive ||
        actor.raging ||
        actor.recklessAttackActive ||
        actor.sacredWeaponId != null ||
        actor.divineFavorActive ||
        actor.huntersMarkTargetId != null ||
        actor.speciesFlightActive ||
        actor.largeFormActive ||
        actor.grappledByActorId != null ||
        actor.bardicInspirationDie != null ||
        actor.innateSorceryActive ||
        actor.activeWildShapeBeastId != null ||
        actor.hexTargetId != null

    if (resumeCtx == null && !showPartyStrip && !hasBuffs && combat.terrainTags.isEmpty() && !torchLit) {
        return
    }

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 28.dp)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (resumeCtx != null) {
            item {
                ContextPill(
                    text = "Multiattack: ${resumeCtx.remainingAttacksAfterThis} left",
                    bg = GrimoireColors.AmberTint,
                    fg = GrimoireColors.AmberWarn,
                    numeric = false,
                )
            }
        }

        if (showPartyStrip) {
            items(combat.partyMembers, key = { it.id }) { member ->
                val isSelectedAlly = member.id == state.selectedAllyTargetId
                val isTurn = member.id == actor.id
                val tag = when {
                    member.isDead -> "Dead"
                    member.isDying -> "Dying"
                    member.concentration != null -> "Conc"
                    member.autoAlly -> "Auto"
                    else -> null
                }
                val fg = when {
                    member.isDead || member.isDying -> GrimoireColors.CrimsonHp
                    isSelectedAlly -> GrimoireColors.BrassGold
                    member.autoAlly -> GrimoireColors.EmeraldHeal
                    else -> GrimoireColors.ParchmentText
                }
                val bg = when {
                    member.isDead || member.isDying -> GrimoireColors.CrimsonTint
                    isSelectedAlly -> GrimoireColors.BrassTint
                    isTurn -> GrimoireColors.VellumElevated
                    else -> GrimoireColors.VellumCard
                }
                val label = buildString {
                    append(member.name.substringBefore(' '))
                    append(" ${member.currentHp}/${member.maxHp}")
                    if (tag != null) append(" · $tag")
                }
                ContextPill(
                    text = label,
                    bg = bg,
                    fg = fg,
                    numeric = true,
                    onClick = { onSelectAllyTarget(member.id) },
                )
            }
        }

        if (actor.raging) {
            item {
                ContextPill("Raging", GrimoireColors.CrimsonTint, GrimoireColors.CrimsonHp, numeric = false) {
                    onOpenGlossary("srd:glossary.damage_resistance")
                }
            }
        }
        if (actor.recklessAttackActive) {
            item {
                ContextPill("Reckless", GrimoireColors.AmberTint, GrimoireColors.AmberWarn, numeric = false) {
                    onOpenGlossary("srd:glossary.d20_test")
                }
            }
        }
        if (actor.sacredWeaponId != null) {
            item {
                ContextPill("Sacred Weapon", GrimoireColors.BrassTint, GrimoireColors.BrassGold, numeric = false) {
                    onOpenGlossary("srd:glossary.channel_divinity")
                }
            }
        }
        if (actor.divineFavorActive) {
            item {
                ContextPill("Divine Favor", GrimoireColors.BrassTint, GrimoireColors.BrassGold, numeric = false) {
                    onOpenGlossary("srd:glossary.spell_slot")
                }
            }
        }
        actor.huntersMarkTargetId?.let { targetId ->
            combat.combatants[targetId]?.takeIf { it.isAlive }?.let { foe ->
                item {
                    ContextPill("Marked: ${foe.name}", GrimoireColors.EmeraldTint, GrimoireColors.EmeraldHeal, numeric = false) {
                        onOpenGlossary("srd:glossary.concentration")
                    }
                }
            }
        }
        if (actor.speciesFlightActive) {
            item {
                ContextPill("Flight", GrimoireColors.ArcaneTint, GrimoireColors.ArcaneBlue, numeric = false)
            }
        }
        if (actor.largeFormActive) {
            item {
                ContextPill("Large", GrimoireColors.BrassTint, GrimoireColors.BrassGold, numeric = false)
            }
        }
        if (actor.grappledByActorId != null) {
            item {
                ContextPill("Grappled", GrimoireColors.CrimsonTint, GrimoireColors.CrimsonHp, numeric = false) {
                    onOpenGlossary("srd:glossary.grappled")
                }
            }
        }
        actor.bardicInspirationDie?.let { die ->
            item {
                ContextPill("BI $die", GrimoireColors.BrassTint, GrimoireColors.BrassGold, numeric = false) {
                    onOpenGlossary("srd:glossary.bonus_action")
                }
            }
        }
        if (actor.innateSorceryActive) {
            item {
                ContextPill("Innate Sorcery", GrimoireColors.ArcaneTint, GrimoireColors.ArcaneBlue, numeric = false)
            }
        }
        actor.activeWildShapeBeastId?.let { beastId ->
            val beastName = state.pack.monsters[beastId]?.name ?: "Beast"
            item {
                ContextPill("$beastName · ${actor.tempHp} THP", GrimoireColors.EmeraldTint, GrimoireColors.EmeraldHeal, numeric = false)
            }
        }
        actor.hexTargetId?.let { hexId ->
            combat.combatants[hexId]?.takeIf { it.isAlive }?.let { foe ->
                item {
                    ContextPill("Hex: ${foe.name}", GrimoireColors.ArcaneTint, GrimoireColors.ArcaneBlue, numeric = false)
                }
            }
        }

        actor.concentration?.let { conc ->
            val spellName = state.pack.spells[conc.spellId]?.name ?: conc.spellId.substringAfterLast('.')
            item {
                ContextPill(
                    text = "Conc: $spellName",
                    bg = GrimoireColors.ArcaneTint,
                    fg = GrimoireColors.ArcaneBlue,
                    numeric = false,
                    onClick = { onOpenGlossary("srd:glossary.concentration") },
                )
            }
        }

        if (Condition.PRONE in actor.conditions) {
            item {
                ContextPill("Prone", GrimoireColors.CrimsonTint, GrimoireColors.CrimsonHp, numeric = false) {
                    onOpenGlossary("srd:glossary.prone")
                }
            }
        }
        if (actor.hidden) {
            item {
                ContextPill("Hidden", GrimoireColors.EmeraldTint, GrimoireColors.EmeraldHeal, numeric = false) {
                    onOpenGlossary("srd:glossary.hide")
                }
            }
        }
        if (actor.economy.steadyAimActive) {
            item {
                ContextPill("Steady Aim", GrimoireColors.BrassTint, GrimoireColors.BrassGold, numeric = false) {
                    onOpenGlossary("srd:glossary.steady_aim")
                }
            }
        }
        if (actor.hasted) {
            item {
                ContextPill("Hasted", GrimoireColors.ArcaneTint, GrimoireColors.ArcaneBlue, numeric = false) {
                    onOpenGlossary("srd:glossary.action")
                }
            }
        }
        if (actor.slowSpellActive) {
            item {
                ContextPill("Slowed", GrimoireColors.AmberTint, GrimoireColors.AmberWarn, numeric = false) {
                    onOpenGlossary("srd:glossary.action_economy")
                }
            }
        }
        if (actor.blessed) {
            item {
                ContextPill("Bless +1d4", GrimoireColors.BrassTint, GrimoireColors.BrassGold, numeric = true) {
                    onOpenGlossary("srd:glossary.d20_test")
                }
            }
        }
        if (actor.spiritGuardiansActive) {
            item {
                ContextPill("Spirit Guardians", GrimoireColors.ArcaneTint, GrimoireColors.ArcaneBlue, numeric = false) {
                    onOpenGlossary("srd:glossary.concentration")
                }
            }
        }
        if (actor.beaconOfHopeActive) {
            item {
                ContextPill("Beacon", GrimoireColors.EmeraldTint, GrimoireColors.EmeraldHeal, numeric = false) {
                    onOpenGlossary("srd:glossary.concentration")
                }
            }
        }
        items(actor.conditions.filter { it != Condition.PRONE && it != Condition.GRAPPLED }) { cond ->
            val ref = when (cond) {
                Condition.POISONED -> "srd:glossary.poisoned"
                Condition.RESTRAINED -> "srd:glossary.restrained"
                Condition.PARALYZED -> "srd:glossary.paralyzed"
                Condition.INCAPACITATED -> "srd:glossary.incapacitated"
                Condition.UNCONSCIOUS -> "srd:glossary.unconscious"
                Condition.STUNNED -> "srd:glossary.stunned"
                else -> "srd:glossary.d20_test"
            }
            ContextPill(cond.displayName(), GrimoireColors.AmberTint, GrimoireColors.AmberWarn, numeric = false) {
                onOpenGlossary(ref)
            }
        }

        items(combat.terrainTags.toList()) { tag ->
            val (label, ref) = when (tag) {
                TerrainTag.HALF_COVER -> "Half cover" to "srd:glossary.terrain_half_cover"
                TerrainTag.DIM_LIGHT_OR_DARKNESS -> "Darkness" to "srd:glossary.terrain_darkness"
                TerrainTag.DIFFICULT_TERRAIN -> "Difficult terrain" to "srd:glossary.zones"
            }
            ContextPill(label, GrimoireColors.VellumCard, GrimoireColors.MutedInk, numeric = false) {
                onOpenGlossary(ref)
            }
        }

        if (torchLit) {
            item {
                ContextPill("Torch lit", GrimoireColors.EmeraldTint, GrimoireColors.EmeraldHeal, numeric = false) {
                    onOpenGlossary("srd:glossary.terrain_darkness")
                }
            }
        }
    }
}

@Composable
private fun ContextPill(
    text: String,
    bg: Color,
    fg: Color,
    numeric: Boolean,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg,
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    ) {
        Text(
            text = text,
            style = if (numeric) MaterialTheme.typography.labelSmall else GrimoireTypeTokens.UiCaption,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun JournalEntryItem(
    entry: CombatEvent,
    pack: ContentPack,
    showGlossaryByDefault: Boolean,
    onOpenGlossary: (String) -> Unit,
) {
    var expandedGlossary by remember(entry) { mutableStateOf(false) }
    val showGlossary = showGlossaryByDefault || expandedGlossary

    when (entry.tone) {
        CombatEventTone.ROUND_DIVIDER -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = GrimoireColors.DividerLine)
                Text(
                    text = entry.narrative,
                    style = GrimoireTypeTokens.UiCaption,
                    color = GrimoireColors.BrassGold,
                    maxLines = 1,
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = GrimoireColors.DividerLine)
            }
        }

        CombatEventTone.COLLAPSE, CombatEventTone.THREAT, CombatEventTone.CRIT_MOMENT -> {
            val (bg, accent, iconRes) = when (entry.tone) {
                CombatEventTone.COLLAPSE -> Triple(GrimoireColors.CrimsonTint, GrimoireColors.CrimsonHp, R.drawable.ic_skull)
                CombatEventTone.THREAT -> Triple(GrimoireColors.AmberTint, GrimoireColors.AmberWarn, R.drawable.ic_react_arc)
                else -> Triple(GrimoireColors.BrassTint, GrimoireColors.BrassGold, R.drawable.ic_star_ba)
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = bg,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (entry.glossaryRefs.isNotEmpty() && !showGlossaryByDefault) {
                            Modifier.clickable { expandedGlossary = !expandedGlossary }
                        } else {
                            Modifier
                        }
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier
                                .padding(top = 3.dp)
                                .size(14.dp),
                        )
                        Text(
                            text = entry.narrative,
                            style = MaterialTheme.typography.bodyLarge,
                            color = GrimoireColors.ParchmentText,
                        )
                    }
                    JournalMathAndGlossaryRow(entry, pack, showGlossary, onOpenGlossary)
                }
            }
        }

        CombatEventTone.STANDARD, CombatEventTone.RECOVERY, CombatEventTone.MAGIC -> {
            val barColor = when (entry.tone) {
                CombatEventTone.RECOVERY -> GrimoireColors.EmeraldHeal
                CombatEventTone.MAGIC -> GrimoireColors.ArcaneBlue
                else -> GrimoireColors.BrassGold
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (entry.glossaryRefs.isNotEmpty() && !showGlossaryByDefault) {
                            Modifier.clickable { expandedGlossary = !expandedGlossary }
                        } else {
                            Modifier
                        }
                    )
                    .drawBehind {
                        val radius = 1.5.dp.toPx()
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset.Zero,
                            size = Size(2.5.dp.toPx(), size.height),
                            cornerRadius = CornerRadius(radius, radius),
                        )
                    }
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = entry.narrative,
                    style = MaterialTheme.typography.bodyLarge,
                    color = GrimoireColors.ParchmentText,
                )
                JournalMathAndGlossaryRow(entry, pack, showGlossary, onOpenGlossary)
            }
        }
    }
}

@Composable
private fun JournalMathAndGlossaryRow(
    entry: CombatEvent,
    pack: ContentPack,
    showGlossary: Boolean,
    onOpenGlossary: (String) -> Unit,
) {
    if (entry.roll != null || entry.damageRoll != null) {
        val compact = listOfNotNull(
            entry.roll?.formatMath(),
            entry.damageRoll?.let { "DMG ${it.formatMath()}" },
        ).joinToString("  ·  ")
        Text(
            text = compact,
            style = MaterialTheme.typography.labelSmall,
            color = GrimoireColors.MutedInk,
        )
    }
    if (showGlossary && entry.glossaryRefs.isNotEmpty()) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            entry.glossaryRefs.distinct().forEach { ref ->
                val term = pack.glossary[ref]?.term ?: ref.substringAfterLast('.')
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = GrimoireColors.VellumElevated,
                    onClick = { onOpenGlossary(ref) },
                ) {
                    Text(
                        text = term,
                        style = GrimoireTypeTokens.UiCaption,
                        color = GrimoireColors.BrassGold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ShieldReactionBar(
    prompt: InterruptPrompt.ShieldReactionPrompt,
    onRespond: (Boolean) -> Unit,
) {
    val totalDmg = prompt.pendingDamage + prompt.extraDamageChunks.sumOf { it.amount }
    val multiNote = prompt.resumeContext?.let {
        " (${it.remainingAttacksAfterThis} strikes left)"
    }.orEmpty()
    InterruptContainer(
        bg = GrimoireColors.ArcaneTint,
        accent = GrimoireColors.ArcaneBlue,
        iconRes = R.drawable.ic_shield,
        title = "Shield",
        timing = "Reaction",
        body = "${prompt.attackName} rolled ${prompt.incomingAttackTotal} vs AC ${prompt.currentAc} ($totalDmg ${prompt.damageType.displayName()}). Raise AC to ${prompt.currentAc + 5} to block?$multiNote",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onRespond(true) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GrimoireColors.ArcaneBlue, contentColor = GrimoireColors.InkBg),
            ) { Text("Cast Shield (1 slot)") }
            OutlinedButton(
                onClick = { onRespond(false) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            ) { Text("Take hit") }
        }
    }
}

@Composable
private fun HeroicInspirationBar(
    prompt: InterruptPrompt.HeroicInspirationPrompt,
    onRespond: (Boolean) -> Unit,
) {
    InterruptContainer(
        bg = GrimoireColors.BrassTint,
        accent = GrimoireColors.BrassGold,
        iconRes = R.drawable.ic_star_ba,
        title = "Heroic Inspiration",
        timing = "Reroll",
        body = "Attack rolled ${prompt.previousRoll.total} vs AC ${prompt.previousRoll.targetNumber} (d20 ${prompt.previousRoll.chosenD20}). Spend Heroic Inspiration to reroll?",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onRespond(true) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            ) { Text("Reroll d20") }
            OutlinedButton(
                onClick = { onRespond(false) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            ) { Text("Keep roll") }
        }
    }
}

@Composable
private fun UncannyDodgeBar(
    prompt: InterruptPrompt.UncannyDodgePrompt,
    onRespond: (Boolean) -> Unit,
) {
    val fullTotal = prompt.incomingDamage + prompt.extraDamageChunks.sumOf { it.amount }
    val halvedTotal = (prompt.incomingDamage / 2) + prompt.extraDamageChunks.sumOf { it.amount / 2 }
    val multiNote = prompt.resumeContext?.let {
        " (${it.remainingAttacksAfterThis} strikes left)"
    }.orEmpty()
    InterruptContainer(
        bg = GrimoireColors.AmberTint,
        accent = GrimoireColors.AmberWarn,
        iconRes = R.drawable.ic_react_arc,
        title = "Uncanny Dodge",
        timing = "Reaction",
        body = "${prompt.attackName} hits for $fullTotal ${prompt.damageType.displayName()}. Spend your Reaction to halve it to $halvedTotal?$multiNote",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onRespond(true) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GrimoireColors.AmberWarn, contentColor = GrimoireColors.InkBg),
            ) { Text("Halve damage") }
            OutlinedButton(
                onClick = { onRespond(false) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            ) { Text("Take hit") }
        }
    }
}

@Composable
private fun StonesEnduranceBar(
    prompt: InterruptPrompt.StonesEndurancePrompt,
    conMod: Int,
    usesLeft: Int,
    onRespond: (Boolean) -> Unit,
) {
    val totalDmg = prompt.incomingDamage + prompt.extraDamageChunks.sumOf { it.amount }
    val modStr = if (conMod >= 0) "+ $conMod" else "- ${-conMod}"
    InterruptContainer(
        bg = GrimoireColors.AmberTint,
        accent = GrimoireColors.AmberWarn,
        iconRes = R.drawable.ic_shield,
        title = "Stone's Endurance",
        timing = "Reaction",
        body = "${prompt.attackName} deals $totalDmg ${prompt.damageType.displayName()}. Roll 1d12 $modStr to reduce damage ($usesLeft left).",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onRespond(true) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GrimoireColors.AmberWarn, contentColor = GrimoireColors.InkBg),
            ) { Text("Reduce damage") }
            OutlinedButton(
                onClick = { onRespond(false) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            ) { Text("Take hit") }
        }
    }
}

@Composable
private fun StormsThunderBar(
    prompt: InterruptPrompt.StormsThunderPrompt,
    attackerName: String,
    usesLeft: Int,
    onRespond: (Boolean) -> Unit,
) {
    InterruptContainer(
        bg = GrimoireColors.AmberTint,
        accent = GrimoireColors.AmberWarn,
        iconRes = R.drawable.ic_bolt,
        title = "Storm's Thunder",
        timing = "Reaction",
        body = "$attackerName dealt ${prompt.damageTaken} damage. Strike back for 1d8 Thunder ($usesLeft left).",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onRespond(true) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GrimoireColors.AmberWarn, contentColor = GrimoireColors.InkBg),
            ) { Text("Deal 1d8 Thunder") }
            OutlinedButton(
                onClick = { onRespond(false) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            ) { Text("Skip") }
        }
    }
}

@Composable
private fun HellishRebukeBar(
    prompt: InterruptPrompt.HellishRebukePrompt,
    attackerName: String,
    saveDc: Int,
    onRespond: (Boolean, Int) -> Unit,
) {
    val options = remember(prompt) {
        buildList {
            if (prompt.hasInnateFreeCast) add(0)
            addAll(prompt.availableSlotLevels.sorted())
        }
    }
    var selectedSlot by remember(prompt) { mutableIntStateOf(options.firstOrNull() ?: 0) }
    InterruptContainer(
        bg = GrimoireColors.ArcaneTint,
        accent = GrimoireColors.ArcaneBlue,
        iconRes = R.drawable.ic_rage_flame,
        title = "Hellish Rebuke",
        timing = "Reaction",
        body = "$attackerName dealt ${prompt.damageTaken} damage. Retaliate with Fire (DEX save DC $saveDc)?",
    ) {
        if (options.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { slot ->
                    val label = if (slot == 0) "Free 2d10" else "Lv$slot (${slot + 1}d10)"
                    ModifierChip(
                        label = label,
                        selected = selectedSlot == slot,
                        selectedColor = GrimoireColors.ArcaneBlue,
                        selectedBg = GrimoireColors.VellumElevated,
                        onClick = { selectedSlot = slot },
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onRespond(true, selectedSlot) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GrimoireColors.ArcaneBlue, contentColor = GrimoireColors.InkBg),
            ) { Text("Rebuke") }
            OutlinedButton(
                onClick = { onRespond(false, 0) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            ) { Text("Skip") }
        }
    }
}

@Composable
private fun DivineSmiteBar(
    prompt: InterruptPrompt.DivineSmitePrompt,
    targetName: String,
    onRespond: (Boolean, Int) -> Unit,
) {
    val options = remember(prompt) {
        buildList {
            if (prompt.hasFreeCast) add(0)
            addAll(prompt.availableSlotLevels.sorted())
        }
    }
    var selectedSlot by remember(prompt) { mutableIntStateOf(options.firstOrNull() ?: 0) }
    val critNote = if (prompt.isCriticalHit) " (Critical Hit)" else ""
    val fiendNote = if (prompt.targetIsFiendOrUndead) " +1d8 vs Fiend or Undead." else ""
    InterruptContainer(
        bg = GrimoireColors.ArcaneTint,
        accent = GrimoireColors.ArcaneBlue,
        iconRes = R.drawable.ic_smite_burst,
        title = "Divine Smite",
        timing = "After hit",
        body = "Hit $targetName$critNote. Add Radiant damage as a Bonus Action?$fiendNote",
    ) {
        if (options.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { slot ->
                    val label = if (slot == 0) "Free" else "Lv$slot +${slot + 1}d8"
                    ModifierChip(
                        label = label,
                        selected = selectedSlot == slot,
                        selectedColor = GrimoireColors.ArcaneBlue,
                        selectedBg = GrimoireColors.VellumElevated,
                        onClick = { selectedSlot = slot },
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onRespond(true, selectedSlot) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GrimoireColors.ArcaneBlue, contentColor = GrimoireColors.InkBg),
            ) { Text("Smite") }
            OutlinedButton(
                onClick = { onRespond(false, 0) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            ) { Text("Skip") }
        }
    }
}

@Composable
private fun DeflectAttacksBar(
    prompt: InterruptPrompt.DeflectAttacksPrompt,
    flatBonus: Int,
    onRespond: (Boolean, Boolean) -> Unit,
) {
    var redirect by remember(prompt) { mutableStateOf(false) }
    val totalDmg = prompt.incomingDamage + prompt.extraDamageChunks.sumOf { it.amount }
    InterruptContainer(
        bg = GrimoireColors.AmberTint,
        accent = GrimoireColors.AmberWarn,
        iconRes = R.drawable.ic_focus_lotus,
        title = "Deflect Attacks",
        timing = "Reaction",
        body = "${prompt.attackName} deals $totalDmg ${prompt.damageType.displayName()}. Reduce by 1d10 + $flatBonus.",
    ) {
        if (prompt.canRedirectWithFocus) {
            ModifierChip(
                label = "Redirect if 0 (1 Focus)",
                selected = redirect,
                selectedColor = GrimoireColors.BrassGold,
                selectedBg = GrimoireColors.BrassTint,
                onClick = { redirect = !redirect },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onRespond(true, redirect) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GrimoireColors.AmberWarn, contentColor = GrimoireColors.InkBg),
            ) { Text("Deflect") }
            OutlinedButton(
                onClick = { onRespond(false, false) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            ) { Text("Take hit") }
        }
    }
}

@Composable
private fun StunningStrikeBar(
    prompt: InterruptPrompt.StunningStrikePrompt,
    targetName: String,
    saveDc: Int,
    onRespond: (Boolean) -> Unit,
) {
    InterruptContainer(
        bg = GrimoireColors.BrassTint,
        accent = GrimoireColors.BrassGold,
        iconRes = R.drawable.ic_focus_lotus,
        title = "Stunning Strike",
        timing = "After hit",
        body = "Hit $targetName. Spend 1 Focus for a CON save (DC $saveDc) or Stunned until your next turn.",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onRespond(true) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            ) { Text("Stun (1 Focus)") }
            OutlinedButton(
                onClick = { onRespond(false) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            ) { Text("Skip") }
        }
    }
}

@Composable
private fun CuttingWordsBar(
    prompt: InterruptPrompt.CuttingWordsPrompt,
    defenderName: String,
    dieExpr: String,
    onRespond: (Boolean) -> Unit,
) {
    InterruptContainer(
        bg = GrimoireColors.ArcaneTint,
        accent = GrimoireColors.ArcaneBlue,
        iconRes = R.drawable.ic_bard_lute,
        title = stringResource(R.string.arena_interrupt_cutting_words_title),
        timing = "Reaction",
        body = stringResource(
            R.string.arena_interrupt_cutting_words_body,
            prompt.attackName,
            prompt.incomingAttackTotal,
            defenderName,
            prompt.currentAc,
            prompt.pendingDamage,
            prompt.damageType.displayName(),
            dieExpr,
        ),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onRespond(true) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = GrimoireColors.ArcaneBlue,
                    contentColor = GrimoireColors.OnArcane,
                ),
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            ) { Text(stringResource(R.string.arena_interrupt_cutting_words_cta)) }
            OutlinedButton(
                onClick = { onRespond(false) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            ) { Text(stringResource(R.string.arena_interrupt_skip)) }
        }
    }
}

@Composable
private fun BardicInspirationBar(
    prompt: InterruptPrompt.BardicInspirationPrompt,
    targetAc: Int,
    onRespond: (Boolean) -> Unit,
) {
    InterruptContainer(
        bg = GrimoireColors.BrassTint,
        accent = GrimoireColors.BrassGold,
        iconRes = R.drawable.ic_bard_lute,
        title = stringResource(R.string.arena_interrupt_bi_title),
        timing = "Boost roll",
        body = stringResource(
            R.string.arena_interrupt_bi_body,
            prompt.previousRoll.total,
            targetAc,
            prompt.dieExpr,
        ),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onRespond(true) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = GrimoireColors.BrassGold,
                    contentColor = GrimoireColors.OnBrass,
                ),
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            ) { Text(stringResource(R.string.arena_interrupt_bi_cta, prompt.dieExpr)) }
            OutlinedButton(
                onClick = { onRespond(false) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            ) { Text(stringResource(R.string.arena_interrupt_keep_roll)) }
        }
    }
}

@Composable
private fun InterruptContainer(
    bg: Color,
    accent: Color,
    iconRes: Int,
    title: String,
    timing: String,
    body: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        color = bg,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = accent,
                    )
                }
                Text(
                    text = timing,
                    style = GrimoireTypeTokens.UiCaption,
                    color = GrimoireColors.MutedInk,
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = GrimoireColors.ParchmentText,
            )
            content()
        }
    }
}

@Composable
private fun DeathSaveBar(
    actor: Combatant,
    onRollDeathSave: () -> Unit,
    onOpenGlossary: (String) -> Unit,
) {
    Surface(
        color = GrimoireColors.CrimsonTint,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_skull),
                        contentDescription = "Death Saving Throw",
                        tint = GrimoireColors.CrimsonHp,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Death Saving Throw · ${actor.name}",
                        style = MaterialTheme.typography.titleMedium,
                        color = GrimoireColors.CrimsonHp,
                    )
                }
                TextButton(
                    onClick = { onOpenGlossary("srd:glossary.death_saving_throws") },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 32.dp),
                ) {
                    Text("Rules", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.MutedInk)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DeathSavePipRow("Pass", actor.deathSaveSuccesses, GrimoireColors.EmeraldHeal)
                DeathSavePipRow("Fail", actor.deathSaveFailures, GrimoireColors.CrimsonHp)
            }

            val beaconNote = if (actor.beaconOfHopeActive) " Advantage active." else ""
            Text(
                text = "Roll d20: 10+ passes, 9 or less fails. Nat 20 restores 1 HP; Nat 1 counts as 2 fails.$beaconNote",
                style = MaterialTheme.typography.bodyMedium,
                color = GrimoireColors.ParchmentText,
            )

            Button(
                onClick = onRollDeathSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GrimoireColors.CrimsonHp,
                    contentColor = GrimoireColors.OnCrimson,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text("Roll Death Save", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DeathSavePipRow(
    label: String,
    count: Int,
    activeColor: Color,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = GrimoireTypeTokens.UiCaption, color = activeColor)
        repeat(3) { idx ->
            val filled = idx < count
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(if (filled) activeColor else GrimoireColors.InkBg),
            ) {
                if (!filled) {
                    Surface(
                        shape = CircleShape,
                        color = GrimoireColors.InkBg,
                        border = BorderStroke(1.dp, activeColor.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxSize(),
                    ) {}
                }
            }
        }
    }
}

@Composable
private fun ActionDock(
    state: OdysseyUiState,
    actor: Combatant,
    onSelectCleaveTarget: (String?) -> Unit,
    onSelectCunningStrike: (CunningStrikeOption) -> Unit,
    onSelectSpellSlotLevel: (Int?) -> Unit,
    onSelectTab: (ActionTab) -> Unit,
    onToggleUnarmedStrip: () -> Unit,
    onSelectUnarmedMode: (UnarmedStrikeMode) -> Unit,
    onTogglePunchAndGrab: () -> Unit,
    onSelectOpenHandTechnique: (OpenHandTechnique) -> Unit,
    onSetMonkFocusEnhanced: (Boolean) -> Unit,
    onToggleGiantAncestryOnHit: () -> Unit,
    onToggleLayOnHandsStrip: () -> Unit,
    onSelectMetamagic: (MetamagicOption?) -> Unit,
    onToggleWildShapeStrip: () -> Unit,
    onToggleBardicInspirationStrip: () -> Unit,
    onToggleFontOfMagicStrip: () -> Unit,
    onToggleLandsAidStrip: () -> Unit,
    onCommand: (CombatCommand) -> Unit,
    onOpenGlossary: (String) -> Unit,
) {
    val pack = state.pack
    val combat = state.combatState ?: return
    val sheet = actor.sheet ?: return
    val targetId = state.selectedTargetId ?: combat.enemies.firstOrNull { it.isAlive }?.id
    val isSlowBlocked = actor.slowSpellActive && actor.economy.actionOrBonusUsedUnderSlow
    val mainWeapon = sheet.mainWeaponId?.let { pack.weapons[it] }
    val engagedOthers = combat.enemies.filter { it.isAlive && it.zone == Zone.ENGAGED && it.id != targetId }
    val cleaveAvailable = mainWeapon != null &&
        mainWeapon.mastery == WeaponMastery.CLEAVE &&
        sheet.hasMasteryFor(mainWeapon.id) &&
        !actor.economy.cleaveUsedThisTurn &&
        engagedOthers.isNotEmpty()
    val effectiveCleaveTargetId = if (cleaveAvailable) {
        state.selectedCleaveTargetId?.takeIf { id -> engagedOthers.any { it.id == id } } ?: engagedOthers.first().id
    } else null
    val canCunningStrike = sheet.classId == "srd:class.rogue" &&
        sheet.level >= 5 &&
        !actor.economy.sneakAttackUsedThisTurn &&
        SrdMath.sneakAttackDiceCount(sheet.level) >= 2
    val effectiveCunningStrike = if (canCunningStrike) state.selectedCunningStrike else CunningStrikeOption.NONE
    val maxSlots = sheet.maxSpellSlots(pack)

    val castableSpells = remember(sheet.preparedSpellIds, sheet.speciesId, sheet.speciesLineageId, sheet.level) {
        (sheet.preparedSpellIds + sheet.innateSpeciesSpellIds())
            .filter { it != "srd:spell.divine_smite" }
            .mapNotNull { pack.spells[it] }
            .filter { it.castingTime == ActionType.ACTION || it.castingTime == ActionType.BONUS_ACTION }
            .sortedWith(compareBy({ it.level }, { it.name }))
    }
    val hasMagicTab = castableSpells.isNotEmpty() || actor.concentration?.spellId == "srd:spell.vampiric_touch"
    val availableTabs = remember(hasMagicTab) {
        if (hasMagicTab) listOf(ActionTab.ATTACK, ActionTab.MAGIC, ActionTab.TACTICS)
        else listOf(ActionTab.ATTACK, ActionTab.TACTICS)
    }
    val activeTab = if (state.selectedActionTab in availableTabs) state.selectedActionTab else ActionTab.ATTACK

    val giantBoon = if (sheet.speciesId == "srd:species.goliath" && sheet.speciesTraitUsesRemaining > 0) {
        SpeciesRules.giantAncestryBoon(sheet.speciesLineageId)?.takeIf {
            it == GiantAncestryBoon.FIRES_BURN || it == GiantAncestryBoon.FROSTS_CHILL || it == GiantAncestryBoon.HILLS_TUMBLE
        }
    } else null
    val isBarbarianRecklessEligible = sheet.classId == "srd:class.barbarian" &&
        sheet.level >= 2 &&
        !actor.economy.attackRollMadeThisTurn &&
        !actor.recklessAttackActive
    val isMonkOpenHandEligible = sheet.classId == "srd:class.monk" &&
        sheet.level >= 3 &&
        sheet.subclassId == "srd:subclass.warrior_of_the_open_hand" &&
        sheet.focusPointsRemaining > 0
    val turnReadyToEnd = actor.economy.actionsRemaining == 0 && actor.economy.attacksRemainingInAction == 0

    Surface(color = GrimoireColors.ParchmentSurface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (actor.economy.attacksRemainingInAction > 0) {
                        item {
                            InlineEconomyStat("ATK ${actor.economy.attacksRemainingInAction}", GrimoireColors.EmeraldHeal) {
                                onOpenGlossary("srd:glossary.extra_attack")
                            }
                        }
                    }
                    item {
                        val active = actor.economy.actionsRemaining > 0 && !isSlowBlocked
                        InlineEconomyStat("ACT ${actor.economy.actionsRemaining}", if (active) GrimoireColors.BrassGold else GrimoireColors.DisabledInk) {
                            onOpenGlossary("srd:glossary.action")
                        }
                    }
                    if (actor.economy.hasteActionAvailable) {
                        item {
                            InlineEconomyStat("Haste", if (!isSlowBlocked) GrimoireColors.ArcaneBlue else GrimoireColors.DisabledInk) {
                                onOpenGlossary("srd:glossary.action")
                            }
                        }
                    }
                    item {
                        val active = actor.economy.bonusActionsRemaining > 0 && !isSlowBlocked
                        InlineEconomyStat("BA ${actor.economy.bonusActionsRemaining}", if (active) GrimoireColors.BrassGold else GrimoireColors.DisabledInk) {
                            onOpenGlossary("srd:glossary.bonus_action")
                        }
                    }
                    item {
                        InlineEconomyStat("MOV", if (actor.economy.moveAvailable) GrimoireColors.ParchmentText else GrimoireColors.DisabledInk) {
                            onOpenGlossary("srd:glossary.zones")
                        }
                    }
                    item {
                        val active = actor.economy.reactionAvailable && !actor.slowSpellActive
                        InlineEconomyStat("RCT", if (active) GrimoireColors.ParchmentText else GrimoireColors.DisabledInk) {
                            onOpenGlossary("srd:glossary.reaction")
                        }
                    }
                    when (sheet.classId) {
                        "srd:class.barbarian" -> item {
                            val label = if (actor.raging) "Raging" else "Rage ${sheet.rageUsesRemaining}/${SrdMath.barbarianMaxRages(sheet.level)}"
                            val fg = if (actor.raging) GrimoireColors.CrimsonHp else GrimoireColors.AmberWarn
                            InlineEconomyStat(label, fg) { onOpenGlossary("srd:glossary.damage_resistance") }
                        }
                        "srd:class.monk" -> if (sheet.level >= 2) item {
                            InlineEconomyStat(
                                "Focus ${sheet.focusPointsRemaining}/${SrdMath.monkFocusPointsMax(sheet.level)}",
                                GrimoireColors.BrassGold,
                            ) { onOpenGlossary("srd:glossary.bonus_action") }
                        }
                        "srd:class.paladin" -> item {
                            InlineEconomyStat("LoH ${sheet.layOnHandsPool}", GrimoireColors.EmeraldHeal) {
                                onOpenGlossary("srd:glossary.bonus_action")
                            }
                        }
                        "srd:class.ranger" -> item {
                            InlineEconomyStat("Mark ${sheet.favoredEnemyFreeCasts}", GrimoireColors.EmeraldHeal) {
                                onOpenGlossary("srd:glossary.concentration")
                            }
                        }
                        "srd:class.fighter" -> item {
                            InlineEconomyStat("SW ${sheet.featureUsesRemaining["second_wind"] ?: 0}", GrimoireColors.EmeraldHeal) {
                                onOpenGlossary("srd:glossary.bonus_action")
                            }
                        }
                        "srd:class.cleric" -> if (sheet.level >= 2) item {
                            InlineEconomyStat("CD ${sheet.featureUsesRemaining["channel_divinity"] ?: 0}", GrimoireColors.ArcaneBlue) {
                                onOpenGlossary("srd:glossary.channel_divinity")
                            }
                        }
                        "srd:class.bard" -> item {
                            val maxBi = SrdMath.bardicInspirationMax(sheet.abilityMod(Ability.CHA))
                            val die = SrdMath.bardicInspirationDie(sheet.level)
                            InlineEconomyStat("BI ${sheet.bardicInspirationRemaining}/$maxBi ($die)", GrimoireColors.BrassGold) {
                                onOpenGlossary("srd:glossary.bonus_action")
                            }
                        }
                        "srd:class.sorcerer" -> if (sheet.level >= 2) item {
                            InlineEconomyStat("SP ${sheet.sorceryPointsRemaining}/${SrdMath.sorceryPointsMax(sheet.level)}", GrimoireColors.ArcaneBlue) {
                                onOpenGlossary("srd:glossary.spell_slot")
                            }
                        }
                        "srd:class.warlock" -> item {
                            val slotLvl = SrdMath.pactMagicSlots(sheet.level).keys.firstOrNull() ?: 1
                            InlineEconomyStat(
                                "Pact ${sheet.pactSlotsRemaining}/${SrdMath.pactMagicSlotCount(sheet.level)} (Lv$slotLvl)",
                                GrimoireColors.ArcaneBlue,
                            ) { onOpenGlossary("srd:glossary.short_rest") }
                        }
                        "srd:class.druid" -> if (sheet.level >= 2) item {
                            InlineEconomyStat("WS ${sheet.wildShapeUsesRemaining}/${SrdMath.wildShapeUsesMax(sheet.level)}", GrimoireColors.EmeraldHeal) {
                                onOpenGlossary("srd:glossary.bonus_action")
                            }
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (turnReadyToEnd) {
                    Button(
                        onClick = { onCommand(CombatCommand.EndTurn(actor.id)) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text(stringResource(R.string.arena_combat_end_turn), style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onCommand(CombatCommand.EndTurn(actor.id)) },
                        border = BorderStroke(1.dp, GrimoireColors.BorderSubtle),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text(stringResource(R.string.arena_combat_end_turn), style = MaterialTheme.typography.labelMedium, color = GrimoireColors.ParchmentText)
                    }
                }
            }

            val selectedIndex = availableTabs.indexOf(activeTab).coerceAtLeast(0)
            TabRow(
                selectedTabIndex = selectedIndex,
                containerColor = Color.Transparent,
                contentColor = GrimoireColors.BrassGold,
                indicator = { tabPositions ->
                    if (selectedIndex < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedIndex]),
                            height = 2.dp,
                            color = GrimoireColors.BrassGold,
                        )
                    }
                },
                divider = { HorizontalDivider(color = GrimoireColors.DividerLine) },
                modifier = Modifier.height(32.dp),
            ) {
                availableTabs.forEach { tab ->
                    val label = when (tab) {
                        ActionTab.ATTACK -> stringResource(R.string.arena_combat_tab_attack)
                        ActionTab.MAGIC -> stringResource(R.string.arena_combat_tab_magic)
                        ActionTab.TACTICS -> stringResource(R.string.arena_combat_tab_tactics)
                    }
                    Tab(
                        selected = activeTab == tab,
                        onClick = { onSelectTab(tab) },
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (activeTab == tab) GrimoireColors.BrassGold else GrimoireColors.MutedInk,
                        )
                    }
                }
            }

            when (activeTab) {
                ActionTab.ATTACK -> {
                    when {
                        state.unarmedStripArmed -> ModifierStripRow {
                            item { Text("Unarmed", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.BrassGold) }
                            listOf(
                                UnarmedStrikeMode.DAMAGE to "Damage",
                                UnarmedStrikeMode.GRAPPLE to "Grapple",
                                UnarmedStrikeMode.SHOVE_PRONE to "Shove Prone",
                                UnarmedStrikeMode.SHOVE_PUSH to "Push",
                            ).forEach { (mode, label) ->
                                item {
                                    ModifierChip(
                                        label = label,
                                        selected = state.selectedUnarmedMode == mode,
                                        selectedColor = GrimoireColors.BrassGold,
                                        selectedBg = GrimoireColors.BrassTint,
                                        onClick = { onSelectUnarmedMode(mode) },
                                    )
                                }
                            }
                            if ("srd:feat.grappler" in sheet.featIds && !actor.economy.grapplerPunchAndGrabUsedThisTurn) {
                                item {
                                    ModifierChip(
                                        label = "Punch & Grab",
                                        selected = state.punchAndGrabEnabled,
                                        selectedColor = GrimoireColors.EmeraldHeal,
                                        selectedBg = GrimoireColors.EmeraldTint,
                                        onClick = onTogglePunchAndGrab,
                                    )
                                }
                            }
                        }

                        isMonkOpenHandEligible -> ModifierStripRow {
                            item { Text("Open Hand", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.BrassGold) }
                            listOf(
                                OpenHandTechnique.NONE to "Normal",
                                OpenHandTechnique.ADDLE to "Addle",
                                OpenHandTechnique.PUSH to "Push",
                                OpenHandTechnique.TOPPLE to "Topple",
                            ).forEach { (tech, label) ->
                                item {
                                    ModifierChip(
                                        label = label,
                                        selected = state.selectedOpenHandTechnique == tech,
                                        selectedColor = GrimoireColors.BrassGold,
                                        selectedBg = GrimoireColors.BrassTint,
                                        onClick = { onSelectOpenHandTechnique(tech) },
                                    )
                                }
                            }
                        }

                        isBarbarianRecklessEligible -> ModifierStripRow {
                            item { Text("Reckless", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.AmberWarn) }
                            item {
                                ModifierChip(
                                    label = "Reckless Attack",
                                    selected = false,
                                    selectedColor = GrimoireColors.AmberWarn,
                                    selectedBg = GrimoireColors.AmberTint,
                                    onClick = { onCommand(CombatCommand.RecklessAttack(actor.id)) },
                                )
                            }
                            if (giantBoon != null) {
                                item {
                                    ModifierChip(
                                        label = "${formatLineageDisplay(giantBoon.name)} (${sheet.speciesTraitUsesRemaining})",
                                        selected = state.useGiantAncestryOnHit,
                                        selectedColor = GrimoireColors.BrassGold,
                                        selectedBg = GrimoireColors.BrassTint,
                                        onClick = onToggleGiantAncestryOnHit,
                                    )
                                }
                            }
                        }

                        cleaveAvailable -> ModifierStripRow {
                            item { Text("Cleave 2nd", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.EmeraldHeal) }
                            items(engagedOthers, key = { it.id }) { foe ->
                                ModifierChip(
                                    label = foe.name.substringBefore(' '),
                                    selected = foe.id == effectiveCleaveTargetId,
                                    selectedColor = GrimoireColors.EmeraldHeal,
                                    selectedBg = GrimoireColors.EmeraldTint,
                                    onClick = { onSelectCleaveTarget(foe.id) },
                                )
                            }
                        }

                        canCunningStrike -> ModifierStripRow {
                            item { Text("Cunning", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.AmberWarn) }
                            listOf(
                                CunningStrikeOption.NONE to "Normal",
                                CunningStrikeOption.TRIP to "Trip -1d6",
                                CunningStrikeOption.WITHDRAW to "Withdraw -1d6",
                            ).forEach { (opt, label) ->
                                item {
                                    ModifierChip(
                                        label = label,
                                        selected = effectiveCunningStrike == opt,
                                        selectedColor = GrimoireColors.AmberWarn,
                                        selectedBg = GrimoireColors.AmberTint,
                                        onClick = { onSelectCunningStrike(opt) },
                                    )
                                }
                            }
                        }

                        giantBoon != null -> ModifierStripRow {
                            item { Text("Giant boon", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.BrassGold) }
                            item {
                                ModifierChip(
                                    label = "Off",
                                    selected = !state.useGiantAncestryOnHit,
                                    selectedColor = GrimoireColors.MutedInk,
                                    selectedBg = GrimoireColors.VellumElevated,
                                    onClick = { if (state.useGiantAncestryOnHit) onToggleGiantAncestryOnHit() },
                                )
                            }
                            item {
                                ModifierChip(
                                    label = "${formatLineageDisplay(giantBoon.name)} (${sheet.speciesTraitUsesRemaining})",
                                    selected = state.useGiantAncestryOnHit,
                                    selectedColor = GrimoireColors.BrassGold,
                                    selectedBg = GrimoireColors.BrassTint,
                                    onClick = onToggleGiantAncestryOnHit,
                                )
                            }
                        }
                    }
                }

                ActionTab.MAGIC -> {
                    val showMetamagic = sheet.classId == "srd:class.sorcerer" &&
                        sheet.level >= 2 &&
                        sheet.metamagicChoices.isNotEmpty()
                    if (maxSlots.isNotEmpty() || showMetamagic) {
                        ModifierStripRow {
                            if (maxSlots.isNotEmpty()) {
                                item { Text("Slot", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.ArcaneBlue) }
                                item {
                                    ModifierChip(
                                        label = "Base",
                                        selected = state.selectedSpellSlotLevel == null,
                                        selectedColor = GrimoireColors.ArcaneBlue,
                                        selectedBg = GrimoireColors.ArcaneTint,
                                        onClick = { onSelectSpellSlotLevel(null) },
                                    )
                                }
                                items(maxSlots.keys.sorted()) { lvl ->
                                    val rem = sheet.spellSlotsRemaining[lvl] ?: 0
                                    ModifierChip(
                                        label = "Lv$lvl ($rem)",
                                        selected = state.selectedSpellSlotLevel == lvl,
                                        selectedColor = GrimoireColors.ArcaneBlue,
                                        selectedBg = GrimoireColors.ArcaneTint,
                                        enabled = rem > 0,
                                        onClick = { onSelectSpellSlotLevel(if (state.selectedSpellSlotLevel == lvl) null else lvl) },
                                    )
                                }
                            }
                            if (showMetamagic) {
                                item { Text("Meta", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.BrassGold) }
                                items(sheet.metamagicChoices.sortedBy { it.name }) { opt ->
                                    ModifierChip(
                                        label = "${opt.displayName} (${opt.sorceryPointCost})",
                                        selected = state.selectedMetamagic == opt,
                                        selectedColor = GrimoireColors.BrassGold,
                                        selectedBg = GrimoireColors.BrassTint,
                                        enabled = sheet.sorceryPointsRemaining >= opt.sorceryPointCost,
                                        onClick = { onSelectMetamagic(opt) },
                                    )
                                }
                            }
                        }
                    }
                }

                ActionTab.TACTICS -> {
                    val allyTarget = state.selectedAllyTargetId?.takeIf {
                        combat.combatants[it]?.let { c -> c.faction == Faction.PARTY && !c.isDead } == true
                    } ?: combat.partyMembers.filter { !it.isDead }.minByOrNull { it.currentHp }?.id ?: actor.id
                    when {
                        state.layOnHandsStripArmed && sheet.classId == "srd:class.paladin" -> ModifierStripRow {
                            item {
                                Text(
                                    text = "Lay on Hands (${sheet.layOnHandsPool})",
                                    style = GrimoireTypeTokens.UiCaption,
                                    color = GrimoireColors.EmeraldHeal,
                                )
                            }
                            listOf(5, 10, 15).forEach { amt ->
                                item {
                                    ModifierChip(
                                        label = "$amt HP",
                                        selected = false,
                                        selectedColor = GrimoireColors.EmeraldHeal,
                                        selectedBg = GrimoireColors.EmeraldTint,
                                        enabled = sheet.layOnHandsPool >= amt && actor.economy.bonusActionsRemaining > 0 && !isSlowBlocked,
                                        onClick = {
                                            onCommand(CombatCommand.LayOnHands(actor.id, allyTarget, LayOnHandsMode.HEAL, amt))
                                        },
                                    )
                                }
                            }
                            item {
                                ModifierChip(
                                    label = "Cleanse (5)",
                                    selected = false,
                                    selectedColor = GrimoireColors.EmeraldHeal,
                                    selectedBg = GrimoireColors.EmeraldTint,
                                    enabled = sheet.layOnHandsPool >= 5 && actor.economy.bonusActionsRemaining > 0 && !isSlowBlocked,
                                    onClick = {
                                        onCommand(CombatCommand.LayOnHands(actor.id, allyTarget, LayOnHandsMode.CLEANSE_POISONED, 5))
                                    },
                                )
                            }
                        }

                        sheet.classId == "srd:class.monk" && sheet.level >= 2 && sheet.focusPointsRemaining > 0 -> ModifierStripRow {
                            item { Text("Focus", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.BrassGold) }
                            item {
                                ModifierChip(
                                    label = "Free BA",
                                    selected = !state.monkFocusEnhanced,
                                    selectedColor = GrimoireColors.BrassGold,
                                    selectedBg = GrimoireColors.BrassTint,
                                    onClick = { onSetMonkFocusEnhanced(false) },
                                )
                            }
                            item {
                                ModifierChip(
                                    label = "1 Focus (+Dodge/+Disengage)",
                                    selected = state.monkFocusEnhanced,
                                    selectedColor = GrimoireColors.BrassGold,
                                    selectedBg = GrimoireColors.BrassTint,
                                    onClick = { onSetMonkFocusEnhanced(true) },
                                )
                            }
                        }

                        state.bardicInspirationStripArmed && sheet.classId == "srd:class.bard" -> ModifierStripRow {
                            val eligibleAllies = combat.partyMembers.filter { it.id != actor.id && it.isAlive }
                            item { Text("Inspire", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.BrassGold) }
                            if (eligibleAllies.isEmpty()) {
                                item {
                                    Text("No living allies", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.MutedInk)
                                }
                            } else {
                                items(eligibleAllies, key = { it.id }) { ally ->
                                    ModifierChip(
                                        label = ally.name.substringBefore(' '),
                                        selected = false,
                                        selectedColor = GrimoireColors.BrassGold,
                                        selectedBg = GrimoireColors.BrassTint,
                                        enabled = sheet.bardicInspirationRemaining > 0 && actor.economy.bonusActionsRemaining > 0 && !isSlowBlocked,
                                        onClick = { onCommand(CombatCommand.GrantBardicInspiration(actor.id, ally.id)) },
                                    )
                                }
                            }
                        }

                        state.fontOfMagicStripArmed && sheet.classId == "srd:class.sorcerer" -> ModifierStripRow {
                            item { Text("Font", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.ArcaneBlue) }
                            maxSlots.keys.sorted().forEach { lvl ->
                                val rem = sheet.spellSlotsRemaining[lvl] ?: 0
                                item {
                                    ModifierChip(
                                        label = "Lv$lvl -> +${lvl}SP",
                                        selected = false,
                                        selectedColor = GrimoireColors.ArcaneBlue,
                                        selectedBg = GrimoireColors.ArcaneTint,
                                        enabled = rem > 0,
                                        onClick = { onCommand(CombatCommand.FontOfMagicSlotToPoints(actor.id, lvl)) },
                                    )
                                }
                            }
                            listOf(1, 2, 3).forEach { lvl ->
                                val minLv = when (lvl) { 1 -> 2; 2 -> 3; else -> 5 }
                                val cost = SrdMath.sorceryPointSlotCost(lvl)
                                if (sheet.level >= minLv) {
                                    item {
                                        ModifierChip(
                                            label = "${cost}SP -> Lv$lvl",
                                            selected = false,
                                            selectedColor = GrimoireColors.BrassGold,
                                            selectedBg = GrimoireColors.BrassTint,
                                            enabled = sheet.sorceryPointsRemaining >= cost && actor.economy.bonusActionsRemaining > 0 && !isSlowBlocked,
                                            onClick = { onCommand(CombatCommand.FontOfMagicPointsToSlot(actor.id, lvl)) },
                                        )
                                    }
                                }
                            }
                        }

                        state.wildShapeStripArmed && sheet.classId == "srd:class.druid" -> ModifierStripRow {
                            val maxCr = SrdMath.wildShapeMaxCr(sheet.level)
                            val beasts = pack.monsters.values
                                .filter { it.creatureType == CreatureType.BEAST && it.combatSpec != null && SrdMath.parseChallengeRating(it.cr) <= maxCr }
                                .sortedBy { it.name }
                            item { Text("Beast", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.EmeraldHeal) }
                            items(beasts, key = { it.id }) { beast ->
                                ModifierChip(
                                    label = "${beast.name} (${beast.cr})",
                                    selected = false,
                                    selectedColor = GrimoireColors.EmeraldHeal,
                                    selectedBg = GrimoireColors.EmeraldTint,
                                    enabled = sheet.wildShapeUsesRemaining > 0 && actor.economy.bonusActionsRemaining > 0 && !isSlowBlocked,
                                    onClick = { onCommand(CombatCommand.WildShape(actor.id, beast.id)) },
                                )
                            }
                        }

                        state.landsAidStripArmed && sheet.classId == "srd:class.druid" -> ModifierStripRow {
                            val livingAllies = combat.partyMembers.filter { it.isAlive }
                            val livingFoes = combat.enemies.filter { it.isAlive }.map { it.id }
                            item { Text("Heal", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.EmeraldHeal) }
                            items(livingAllies, key = { it.id }) { ally ->
                                ModifierChip(
                                    label = ally.name.substringBefore(' '),
                                    selected = false,
                                    selectedColor = GrimoireColors.EmeraldHeal,
                                    selectedBg = GrimoireColors.EmeraldTint,
                                    enabled = sheet.wildShapeUsesRemaining > 0 && actor.economy.actionsRemaining > 0 && !isSlowBlocked && livingFoes.isNotEmpty(),
                                    onClick = { onCommand(CombatCommand.LandsAid(actor.id, livingFoes.take(3), ally.id)) },
                                )
                            }
                        }
                    }
                }
            }

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (activeTab) {
                    ActionTab.ATTACK -> {
                        val canAttack = !isSlowBlocked &&
                            (actor.economy.attacksRemainingInAction > 0 || actor.economy.actionsRemaining > 0 || actor.economy.hasteActionAvailable)
                        val wildBeast = actor.activeWildShapeBeastId?.let { pack.monsters[it] }
                        if (wildBeast != null && targetId != null) {
                            val beastAttacks = wildBeast.actions.filter { it.attackType != "SAVING_THROW" }
                            items(beastAttacks, key = { it.id }) { act ->
                                DockActionPill(
                                    label = act.name,
                                    tag = "ACT",
                                    iconRes = R.drawable.ic_wild_shape,
                                    enabled = canAttack,
                                    primary = true,
                                    onClick = { onCommand(CombatCommand.BeastAttack(actor.id, targetId, act.id)) },
                                )
                            }
                        }
                        if (mainWeapon != null && targetId != null && wildBeast == null) {
                            item {
                                DockActionPill(
                                    label = mainWeapon.name,
                                    tag = "ACT",
                                    iconRes = R.drawable.ic_sword,
                                    enabled = canAttack,
                                    primary = true,
                                    onClick = {
                                        onCommand(
                                            CombatCommand.WeaponAttack(
                                                actorId = actor.id,
                                                targetId = targetId,
                                                weaponId = mainWeapon.id,
                                                cleaveSecondTargetId = effectiveCleaveTargetId,
                                                cunningStrike = effectiveCunningStrike,
                                                useGiantAncestry = state.useGiantAncestryOnHit,
                                            )
                                        )
                                    },
                                )
                            }
                        }
                        val offId = sheet.offhandWeaponId
                        if (offId != null && targetId != null) {
                            val w = pack.weapons.getValue(offId)
                            if (w.mastery == WeaponMastery.NICK && sheet.hasMasteryFor(w.id)) {
                                item {
                                    DockActionPill(
                                        label = w.name,
                                        tag = "Nick",
                                        iconRes = R.drawable.ic_sword,
                                        enabled = !actor.economy.nickUsedThisTurn && !actor.slowSpellActive,
                                        onClick = {
                                            onCommand(
                                                CombatCommand.WeaponAttack(
                                                    actorId = actor.id,
                                                    targetId = targetId,
                                                    weaponId = w.id,
                                                    isOffhandNick = true,
                                                    cunningStrike = effectiveCunningStrike,
                                                    useGiantAncestry = state.useGiantAncestryOnHit,
                                                )
                                            )
                                        },
                                    )
                                }
                            }
                        }
                        if (targetId != null) {
                            val unarmedLabel = if (state.unarmedStripArmed) {
                                when (state.selectedUnarmedMode) {
                                    UnarmedStrikeMode.DAMAGE -> "Strike"
                                    UnarmedStrikeMode.GRAPPLE -> "Grapple"
                                    UnarmedStrikeMode.SHOVE_PRONE -> "Shove Prone"
                                    UnarmedStrikeMode.SHOVE_PUSH -> "Push"
                                }
                            } else {
                                "Unarmed"
                            }
                            item {
                                DockActionPill(
                                    label = unarmedLabel,
                                    tag = if (state.unarmedStripArmed) "ACT" else "Mode",
                                    iconRes = R.drawable.ic_fist_grapple,
                                    enabled = canAttack,
                                    primary = state.unarmedStripArmed,
                                    onClick = {
                                        if (!state.unarmedStripArmed) {
                                            onToggleUnarmedStrip()
                                        } else {
                                            onCommand(
                                                CombatCommand.UnarmedStrike(
                                                    actorId = actor.id,
                                                    targetId = targetId,
                                                    mode = state.selectedUnarmedMode,
                                                    punchAndGrab = state.punchAndGrabEnabled,
                                                    useGiantAncestry = state.useGiantAncestryOnHit,
                                                )
                                            )
                                        }
                                    },
                                )
                            }
                        }
                        if (sheet.speciesId == "srd:species.dragonborn") {
                            val uses = sheet.speciesTraitUsesRemaining
                            item {
                                DockActionPill(
                                    label = "Breath Weapon",
                                    tag = "1 Atk · $uses",
                                    iconRes = R.drawable.ic_rage_flame,
                                    enabled = canAttack && uses > 0,
                                    onClick = { onCommand(CombatCommand.BreathWeapon(actor.id)) },
                                )
                            }
                        }
                        if (sheet.classId == "srd:class.ranger" &&
                            sheet.level >= 3 &&
                            sheet.subclassId == "srd:subclass.hunter" &&
                            sheet.rangerHunterPreyChoice == HunterPreyChoice.HORDE_BREAKER &&
                            !actor.economy.hordeBreakerUsedThisTurn &&
                            actor.economy.hordeBreakerAnchorZone != null
                        ) {
                            val hbTarget = combat.enemies.firstOrNull {
                                it.isAlive &&
                                    it.id !in actor.economy.hordeBreakerAttackedTargetIds &&
                                    it.zone == actor.economy.hordeBreakerAnchorZone
                            }
                            if (hbTarget != null) {
                                item {
                                    DockActionPill(
                                        label = "Horde Breaker",
                                        tag = "Free",
                                        iconRes = R.drawable.ic_hunter_mark,
                                        primary = true,
                                        onClick = { onCommand(CombatCommand.HordeBreakerAttack(actor.id, hbTarget.id)) },
                                    )
                                }
                            }
                        }
                        if (sheet.classId == "srd:class.monk" && targetId != null) {
                            val hasBonus = !isSlowBlocked && actor.economy.bonusActionsRemaining > 0
                            if (sheet.level >= 2) {
                                item {
                                    DockActionPill(
                                        label = "Flurry of Blows",
                                        tag = "BA · 1F",
                                        iconRes = R.drawable.ic_focus_lotus,
                                        enabled = hasBonus && sheet.focusPointsRemaining > 0,
                                        onClick = {
                                            onCommand(
                                                CombatCommand.MonkFocusAction(
                                                    actorId = actor.id,
                                                    mode = MonkFocusActionMode.FLURRY_OF_BLOWS,
                                                    targetId = targetId,
                                                    openHandTechnique = if (isMonkOpenHandEligible) state.selectedOpenHandTechnique else OpenHandTechnique.NONE,
                                                )
                                            )
                                        },
                                    )
                                }
                            }
                            item {
                                DockActionPill(
                                    label = "Bonus Strike",
                                    tag = "BA",
                                    iconRes = R.drawable.ic_fist_grapple,
                                    enabled = hasBonus,
                                    onClick = {
                                        onCommand(
                                            CombatCommand.BonusUnarmedStrike(
                                                actorId = actor.id,
                                                targetId = targetId,
                                                mode = state.selectedUnarmedMode,
                                                punchAndGrab = state.punchAndGrabEnabled,
                                                useGiantAncestry = state.useGiantAncestryOnHit,
                                            )
                                        )
                                    },
                                )
                            }
                        }
                    }

                    ActionTab.MAGIC -> {
                        if (actor.concentration?.spellId == "srd:spell.vampiric_touch") {
                            item {
                                DockActionPill(
                                    label = "Vampiric Touch",
                                    tag = "Repeat",
                                    iconRes = R.drawable.ic_spark,
                                    enabled = actor.economy.actionsRemaining > 0 && !isSlowBlocked && targetId != null,
                                    primary = true,
                                    onClick = {
                                        onCommand(CombatCommand.CastSpell(actor.id, "srd:spell.vampiric_touch", 0, targetId))
                                    },
                                )
                            }
                        }
                        items(castableSpells, key = { it.id }) { spell ->
                            val isFavoredEnemyFree = spell.id == "srd:spell.hunters_mark" &&
                                sheet.classId == "srd:class.ranger" &&
                                sheet.favoredEnemyFreeCasts > 0 &&
                                state.selectedSpellSlotLevel == null
                            val isInnateFree = spell.level > 0 &&
                                (sheet.featureUsesRemaining[SpeciesRules.innateSpellUseKey(spell.id)] ?: 0) > 0 &&
                                state.selectedSpellSlotLevel == null
                            val useFreeCast = isFavoredEnemyFree || isInnateFree
                            val effectiveSlot = when {
                                spell.level == 0 -> 0
                                useFreeCast -> 0
                                else -> maxOf(spell.level, state.selectedSpellSlotLevel ?: spell.level)
                            }
                            val hasSlot = spell.level == 0 || useFreeCast ||
                                ((sheet.spellSlotsRemaining[effectiveSlot] ?: 0) > 0 && !actor.economy.slottedSpellCastThisTurn)
                            val hasEconomy = when (spell.castingTime) {
                                ActionType.ACTION -> actor.economy.actionsRemaining > 0 && !isSlowBlocked
                                ActionType.BONUS_ACTION -> actor.economy.bonusActionsRemaining > 0 && !isSlowBlocked
                                else -> false
                            }
                            val targetForSpell = when (spell.targetType) {
                                "SELF" -> actor.id
                                "DEAD_ALLY" -> state.selectedAllyTargetId?.takeIf {
                                    combat.combatants[it]?.let { c -> c.faction == Faction.PARTY && c.currentHp == 0 } == true
                                } ?: combat.partyMembers.firstOrNull { it.currentHp == 0 }?.id
                                "SINGLE_ALLY_OR_SELF" -> state.selectedAllyTargetId?.takeIf {
                                    combat.combatants[it]?.let { c -> c.faction == Faction.PARTY && !c.isDead } == true
                                } ?: combat.partyMembers.filter { !it.isDead }.minByOrNull { it.currentHp }?.id ?: actor.id
                                "ALL_ALLIES_UP_TO_3", "ALL_ALLIES" -> actor.id
                                "ALL_ENEMIES_IN_ZONE", "ALL_ENEMIES" -> if (combat.enemies.any { it.isAlive }) (targetId ?: actor.id) else null
                                else -> targetId
                            }
                            val tag = when {
                                spell.level == 0 -> if (spell.castingTime == ActionType.BONUS_ACTION) "BA" else "C"
                                useFreeCast -> "Free"
                                spell.castingTime == ActionType.BONUS_ACTION -> "BA · Lv$effectiveSlot"
                                else -> "Lv$effectiveSlot"
                            }
                            val iconRes = if (spell.id == "srd:spell.hunters_mark") R.drawable.ic_hunter_mark else R.drawable.ic_spark
                            DockActionPill(
                                label = spell.name,
                                tag = tag,
                                iconRes = iconRes,
                                enabled = hasSlot && hasEconomy && targetForSpell != null,
                                primary = spell.level >= 2,
                                onClick = {
                                    onCommand(
                                        CombatCommand.CastSpell(
                                            actorId = actor.id,
                                            spellId = spell.id,
                                            slotLevel = effectiveSlot,
                                            targetId = targetForSpell,
                                            metamagic = state.selectedMetamagic,
                                        )
                                    )
                                },
                            )
                        }
                    }

                    ActionTab.TACTICS -> {
                        val hasActionOrHaste = !isSlowBlocked && (actor.economy.actionsRemaining > 0 || actor.economy.hasteActionAvailable)
                        val hasBonus = !isSlowBlocked && actor.economy.bonusActionsRemaining > 0
                        val isRogueCunning = sheet.classId == "srd:class.rogue" && sheet.level >= 2

                        if (Condition.PRONE in actor.conditions) {
                            item {
                                DockActionPill(
                                    label = "Stand up",
                                    tag = "MOV",
                                    iconRes = R.drawable.ic_boot_move,
                                    enabled = actor.economy.moveAvailable,
                                    primary = true,
                                    onClick = { onCommand(CombatCommand.StandUp(actor.id)) },
                                )
                            }
                        }
                        if (actor.grappledByActorId != null) {
                            item {
                                DockActionPill(
                                    label = "Escape grapple",
                                    tag = "ACT",
                                    iconRes = R.drawable.ic_fist_grapple,
                                    enabled = actor.economy.actionsRemaining > 0 && !isSlowBlocked,
                                    primary = true,
                                    onClick = { onCommand(CombatCommand.EscapeGrapple(actor.id)) },
                                )
                            }
                        }
                        combat.enemies.firstOrNull { it.isAlive && it.grappledByActorId == actor.id }?.let { heldFoe ->
                            item {
                                DockActionPill(
                                    label = "Release grapple",
                                    tag = "Free",
                                    iconRes = R.drawable.ic_fist_grapple,
                                    onClick = { onCommand(CombatCommand.ReleaseGrapple(actor.id, heldFoe.id)) },
                                )
                            }
                        }
                        val torchCount = sheet.inventory["srd:item.torch"] ?: 0
                        if (TerrainTag.DIM_LIGHT_OR_DARKNESS in combat.terrainTags && torchCount > 0) {
                            item {
                                DockActionPill(
                                    label = "Light torch",
                                    tag = "ACT · $torchCount",
                                    iconRes = R.drawable.ic_torch,
                                    enabled = hasActionOrHaste,
                                    accentBg = GrimoireColors.AmberTint,
                                    accentFg = GrimoireColors.AmberWarn,
                                    onClick = { onCommand(CombatCommand.UseConsumable(actor.id, "srd:item.torch", actor.id)) },
                                )
                            }
                        }

                        if (sheet.classId == "srd:class.barbarian") {
                            if (!actor.raging) {
                                item {
                                    DockActionPill(
                                        label = "Rage",
                                        tag = "BA · ${sheet.rageUsesRemaining}",
                                        iconRes = R.drawable.ic_rage_flame,
                                        enabled = hasBonus && sheet.rageUsesRemaining > 0,
                                        primary = true,
                                        onClick = { onCommand(CombatCommand.EnterRage(actor.id)) },
                                    )
                                }
                            } else {
                                item {
                                    DockActionPill(
                                        label = "Extend Rage",
                                        tag = "BA",
                                        iconRes = R.drawable.ic_rage_flame,
                                        enabled = hasBonus && !actor.rageExtendedThisTurn,
                                        onClick = { onCommand(CombatCommand.ExtendRage(actor.id)) },
                                    )
                                }
                            }
                        }

                        if (sheet.classId == "srd:class.paladin") {
                            item {
                                DockActionPill(
                                    label = "Lay on Hands",
                                    tag = "BA · ${sheet.layOnHandsPool}",
                                    iconRes = R.drawable.ic_paladin_hand,
                                    enabled = hasBonus && sheet.layOnHandsPool > 0,
                                    primary = state.layOnHandsStripArmed,
                                    onClick = onToggleLayOnHandsStrip,
                                )
                            }
                            if (sheet.level >= 3 && sheet.subclassId == "srd:subclass.oath_of_devotion") {
                                val cdUses = sheet.featureUsesRemaining["channel_divinity"] ?: 0
                                item {
                                    DockActionPill(
                                        label = "Sacred Weapon",
                                        tag = "CD $cdUses",
                                        iconRes = R.drawable.ic_smite_burst,
                                        enabled = cdUses > 0 && actor.economy.actionsRemaining > 0 && !isSlowBlocked && actor.sacredWeaponId == null,
                                        onClick = {
                                            onCommand(CombatCommand.ChannelDivinity(actor.id, ChannelDivinityMode.SACRED_WEAPON, null))
                                        },
                                    )
                                }
                            }
                        }

                        if (sheet.classId == "srd:class.ranger") {
                            val markedDead = actor.huntersMarkTargetId != null &&
                                combat.combatants[actor.huntersMarkTargetId]?.isAlive != true
                            if (markedDead && targetId != null) {
                                item {
                                    DockActionPill(
                                        label = "Transfer Mark",
                                        tag = "BA",
                                        iconRes = R.drawable.ic_hunter_mark,
                                        enabled = hasBonus,
                                        primary = true,
                                        onClick = { onCommand(CombatCommand.TransferHuntersMark(actor.id, targetId)) },
                                    )
                                }
                            }
                        }

                        if (sheet.classId == "srd:class.monk" && sheet.level >= 2) {
                            val focusMode = state.monkFocusEnhanced && sheet.focusPointsRemaining > 0
                            item {
                                DockActionPill(
                                    label = "Patient Defense",
                                    tag = if (focusMode) "1F" else "BA",
                                    iconRes = R.drawable.ic_focus_lotus,
                                    enabled = hasBonus,
                                    onClick = {
                                        onCommand(
                                            CombatCommand.MonkFocusAction(
                                                actorId = actor.id,
                                                mode = if (focusMode) MonkFocusActionMode.PATIENT_DEFENSE_FOCUS else MonkFocusActionMode.PATIENT_DEFENSE_FREE,
                                            )
                                        )
                                    },
                                )
                            }
                            item {
                                DockActionPill(
                                    label = "Step of the Wind",
                                    tag = if (focusMode) "1F" else "BA",
                                    iconRes = R.drawable.ic_boot_move,
                                    enabled = hasBonus,
                                    onClick = {
                                        onCommand(
                                            CombatCommand.MonkFocusAction(
                                                actorId = actor.id,
                                                mode = if (focusMode) MonkFocusActionMode.STEP_OF_THE_WIND_FOCUS else MonkFocusActionMode.STEP_OF_THE_WIND_FREE,
                                            )
                                        )
                                    },
                                )
                            }
                            val umUses = sheet.featureUsesRemaining["uncanny_metabolism"] ?: 0
                            item {
                                DockActionPill(
                                    label = "Uncanny Metabolism",
                                    tag = "1/LR",
                                    iconRes = R.drawable.ic_focus_lotus,
                                    enabled = umUses > 0 && combat.round == 1,
                                    onClick = { onCommand(CombatCommand.UncannyMetabolism(actor.id)) },
                                )
                            }
                        }

                        if (sheet.classId == "srd:class.fighter") {
                            val swUses = sheet.featureUsesRemaining["second_wind"] ?: 0
                            item {
                                DockActionPill(
                                    label = "Second Wind",
                                    tag = "BA · $swUses",
                                    iconRes = R.drawable.ic_heart,
                                    enabled = hasBonus && swUses > 0,
                                    onClick = { onCommand(CombatCommand.SecondWind(actor.id)) },
                                )
                            }
                            if (sheet.level >= 2) {
                                val asUses = sheet.featureUsesRemaining["action_surge"] ?: 0
                                item {
                                    DockActionPill(
                                        label = "Action Surge",
                                        tag = "$asUses",
                                        iconRes = R.drawable.ic_bolt,
                                        enabled = asUses > 0,
                                        onClick = { onCommand(CombatCommand.ActionSurge(actor.id)) },
                                    )
                                }
                            }
                        }

                        if (sheet.classId == "srd:class.rogue" && sheet.level >= 3) {
                            item {
                                DockActionPill(
                                    label = "Steady Aim",
                                    tag = "BA",
                                    iconRes = R.drawable.ic_star_ba,
                                    enabled = hasBonus && !actor.economy.movedThisTurn && !actor.economy.steadyAimActive,
                                    onClick = { onCommand(CombatCommand.SteadyAim(actor.id)) },
                                )
                            }
                        }

                        if (sheet.classId == "srd:class.bard") {
                            item {
                                DockActionPill(
                                    label = stringResource(R.string.arena_waveb_bardic_inspiration),
                                    tag = "BA · ${sheet.bardicInspirationRemaining}",
                                    iconRes = R.drawable.ic_bard_lute,
                                    enabled = hasBonus && sheet.bardicInspirationRemaining > 0 && combat.partyMembers.any { it.id != actor.id && it.isAlive },
                                    primary = state.bardicInspirationStripArmed,
                                    onClick = onToggleBardicInspirationStrip,
                                )
                            }
                            if (sheet.level >= 5) {
                                val firstAvailableSlot = maxSlots.keys.sorted().firstOrNull { (sheet.spellSlotsRemaining[it] ?: 0) > 0 }
                                val maxBi = SrdMath.bardicInspirationMax(sheet.abilityMod(Ability.CHA))
                                item {
                                    DockActionPill(
                                        label = stringResource(R.string.arena_waveb_font_of_inspiration),
                                        tag = if (firstAvailableSlot != null) "Lv$firstAvailableSlot" else "Slot",
                                        iconRes = R.drawable.ic_spark,
                                        enabled = firstAvailableSlot != null && sheet.bardicInspirationRemaining < maxBi,
                                        onClick = { firstAvailableSlot?.let { onCommand(CombatCommand.FontOfInspirationRecover(actor.id, it)) } },
                                    )
                                }
                            }
                        }

                        if (sheet.classId == "srd:class.sorcerer") {
                            item {
                                DockActionPill(
                                    label = stringResource(R.string.arena_waveb_innate_sorcery),
                                    tag = "BA · ${sheet.innateSorceryUsesRemaining}",
                                    iconRes = R.drawable.ic_spark,
                                    enabled = hasBonus && sheet.innateSorceryUsesRemaining > 0 && !actor.innateSorceryActive,
                                    primary = !actor.innateSorceryActive && sheet.innateSorceryUsesRemaining > 0,
                                    onClick = { onCommand(CombatCommand.ActivateInnateSorcery(actor.id)) },
                                )
                            }
                            if (sheet.level >= 2) {
                                item {
                                    DockActionPill(
                                        label = stringResource(R.string.arena_waveb_font_of_magic),
                                        tag = "SP ${sheet.sorceryPointsRemaining}",
                                        iconRes = R.drawable.ic_spark,
                                        primary = state.fontOfMagicStripArmed,
                                        onClick = onToggleFontOfMagicStrip,
                                    )
                                }
                            }
                        }

                        if (sheet.classId == "srd:class.warlock") {
                            if (sheet.level >= 2) {
                                val mcUses = sheet.featureUsesRemaining["magical_cunning"] ?: 0
                                val maxPact = SrdMath.pactMagicSlotCount(sheet.level)
                                item {
                                    DockActionPill(
                                        label = stringResource(R.string.arena_waveb_magical_cunning),
                                        tag = "1/LR",
                                        iconRes = R.drawable.ic_spark,
                                        enabled = mcUses > 0 && sheet.pactSlotsRemaining < maxPact,
                                        onClick = { onCommand(CombatCommand.MagicalCunning(actor.id)) },
                                    )
                                }
                            }
                            if (EldritchInvocation.ARMOR_OF_SHADOWS in sheet.invocationChoices && !actor.mageArmorActive) {
                                item {
                                    DockActionPill(
                                        label = stringResource(R.string.arena_waveb_armor_of_shadows),
                                        tag = "ACT",
                                        iconRes = R.drawable.ic_shield,
                                        enabled = actor.economy.actionsRemaining > 0 && !isSlowBlocked,
                                        onClick = { onCommand(CombatCommand.CastArmorOfShadows(actor.id)) },
                                    )
                                }
                            }
                            val hexDead = actor.concentration?.spellId == "srd:spell.hex" &&
                                actor.hexTargetId?.let { combat.combatants[it]?.isAlive != true } == true
                            if (hexDead && targetId != null) {
                                item {
                                    DockActionPill(
                                        label = stringResource(R.string.arena_waveb_transfer_hex),
                                        tag = "BA",
                                        iconRes = R.drawable.ic_spark,
                                        enabled = hasBonus,
                                        primary = true,
                                        onClick = { onCommand(CombatCommand.TransferHex(actor.id, targetId)) },
                                    )
                                }
                            }
                        }

                        if (sheet.classId == "srd:class.druid" && sheet.level >= 2) {
                            if (actor.activeWildShapeBeastId == null) {
                                item {
                                    DockActionPill(
                                        label = stringResource(R.string.arena_waveb_wild_shape),
                                        tag = "BA · ${sheet.wildShapeUsesRemaining}",
                                        iconRes = R.drawable.ic_wild_shape,
                                        enabled = hasBonus && sheet.wildShapeUsesRemaining > 0,
                                        primary = state.wildShapeStripArmed,
                                        onClick = onToggleWildShapeStrip,
                                    )
                                }
                            } else {
                                item {
                                    DockActionPill(
                                        label = stringResource(R.string.arena_waveb_revert_form),
                                        tag = "BA",
                                        iconRes = R.drawable.ic_wild_shape,
                                        enabled = hasBonus,
                                        onClick = { onCommand(CombatCommand.RevertWildShape(actor.id)) },
                                    )
                                }
                            }
                            if (sheet.level >= 3 && sheet.subclassId == "srd:subclass.land") {
                                item {
                                    DockActionPill(
                                        label = stringResource(R.string.arena_waveb_lands_aid),
                                        tag = "ACT · WS",
                                        iconRes = R.drawable.ic_wild_shape,
                                        enabled = actor.economy.actionsRemaining > 0 && !isSlowBlocked && sheet.wildShapeUsesRemaining > 0,
                                        primary = state.landsAidStripArmed,
                                        onClick = onToggleLandsAidStrip,
                                    )
                                }
                            }
                            if (sheet.level >= 5) {
                                val firstSlot = maxSlots.keys.sorted().firstOrNull { (sheet.spellSlotsRemaining[it] ?: 0) > 0 }
                                val maxWs = SrdMath.wildShapeUsesMax(sheet.level)
                                item {
                                    DockActionPill(
                                        label = stringResource(R.string.arena_waveb_wild_resurgence),
                                        tag = if (firstSlot != null) "Lv$firstSlot" else "Slot",
                                        iconRes = R.drawable.ic_wild_shape,
                                        enabled = firstSlot != null && sheet.wildShapeUsesRemaining < maxWs && !actor.economy.wildResurgenceUsedThisTurn,
                                        onClick = { firstSlot?.let { onCommand(CombatCommand.WildResurgence(actor.id, slotToShape = true, slotLevel = it)) } },
                                    )
                                }
                            }
                        }

                        if (sheet.classId == "srd:class.cleric" && sheet.level >= 2) {
                            val cdUses = sheet.featureUsesRemaining["channel_divinity"] ?: 0
                            val cdEnabled = cdUses > 0 && actor.economy.actionsRemaining > 0 && !isSlowBlocked
                            val allyTarget = state.selectedAllyTargetId?.takeIf {
                                combat.combatants[it]?.let { c -> c.faction == Faction.PARTY && !c.isDead } == true
                            } ?: combat.partyMembers.filter { !it.isDead }.minByOrNull { it.currentHp }?.id ?: actor.id
                            item {
                                DockActionPill(
                                    label = "Divine Spark",
                                    tag = "CD $cdUses",
                                    iconRes = R.drawable.ic_heart,
                                    enabled = cdEnabled,
                                    onClick = { onCommand(CombatCommand.ChannelDivinity(actor.id, ChannelDivinityMode.DIVINE_SPARK_HEAL, allyTarget)) },
                                )
                            }
                            item {
                                DockActionPill(
                                    label = "Radiant Spark",
                                    tag = "CD $cdUses",
                                    iconRes = R.drawable.ic_smite_burst,
                                    enabled = cdEnabled && targetId != null,
                                    onClick = { onCommand(CombatCommand.ChannelDivinity(actor.id, ChannelDivinityMode.DIVINE_SPARK_RADIANT, targetId)) },
                                )
                            }
                            item {
                                DockActionPill(
                                    label = "Turn Undead",
                                    tag = "CD $cdUses",
                                    iconRes = R.drawable.ic_spark,
                                    enabled = cdEnabled,
                                    onClick = { onCommand(CombatCommand.ChannelDivinity(actor.id, ChannelDivinityMode.TURN_UNDEAD, null)) },
                                )
                            }
                            if (sheet.subclassId == "srd:subclass.life_domain" && sheet.level >= 3) {
                                item {
                                    DockActionPill(
                                        label = "Preserve Life",
                                        tag = "CD $cdUses",
                                        iconRes = R.drawable.ic_heart,
                                        enabled = cdEnabled && combat.partyMembers.any { it.isAlive && it.isBloodied },
                                        onClick = { onCommand(CombatCommand.ChannelDivinity(actor.id, ChannelDivinityMode.PRESERVE_LIFE, allyTarget)) },
                                    )
                                }
                            }
                        }

                        if (sheet.speciesId == "srd:species.dragonborn" && sheet.level >= 5) {
                            val uses = sheet.featureUsesRemaining["draconic_flight"] ?: 0
                            item {
                                DockActionPill(
                                    label = "Draconic Flight",
                                    tag = "BA · $uses",
                                    iconRes = R.drawable.ic_star_ba,
                                    enabled = hasBonus && uses > 0 && !actor.speciesFlightActive,
                                    onClick = { onCommand(CombatCommand.DraconicFlight(actor.id)) },
                                )
                            }
                        }
                        if (sheet.speciesId == "srd:species.goliath") {
                            if (sheet.level >= 5) {
                                item {
                                    DockActionPill(
                                        label = "Large Form",
                                        tag = "BA · ${sheet.largeFormUsesRemaining}",
                                        iconRes = R.drawable.ic_star_ba,
                                        enabled = hasBonus && sheet.largeFormUsesRemaining > 0 && !actor.largeFormActive,
                                        onClick = { onCommand(CombatCommand.LargeForm(actor.id)) },
                                    )
                                }
                            }
                            if (SpeciesRules.giantAncestryBoon(sheet.speciesLineageId) == GiantAncestryBoon.CLOUDS_JAUNT) {
                                item {
                                    DockActionPill(
                                        label = "Cloud's Jaunt",
                                        tag = "BA · ${sheet.speciesTraitUsesRemaining}",
                                        iconRes = R.drawable.ic_boot_move,
                                        enabled = hasBonus && sheet.speciesTraitUsesRemaining > 0,
                                        onClick = { onCommand(CombatCommand.CloudsJaunt(actor.id, towardEnemy = true)) },
                                    )
                                }
                            }
                        }
                        if (sheet.speciesId == "srd:species.orc") {
                            val arUses = sheet.featureUsesRemaining["adrenaline_rush"] ?: 0
                            item {
                                DockActionPill(
                                    label = "Adrenaline Rush",
                                    tag = "BA · $arUses",
                                    iconRes = R.drawable.ic_bolt,
                                    enabled = hasBonus && arUses > 0,
                                    onClick = { onCommand(CombatCommand.AdrenalineRush(actor.id)) },
                                )
                            }
                        }

                        item {
                            DockActionPill(
                                label = "Close in",
                                tag = "MOV",
                                iconRes = R.drawable.ic_boot_move,
                                enabled = actor.economy.moveAvailable && !actor.economy.steadyAimActive,
                                onClick = { onCommand(CombatCommand.MoveZone(actor.id, towardEnemy = true)) },
                            )
                        }
                        item {
                            DockActionPill(
                                label = "Fall back",
                                tag = "MOV",
                                iconRes = R.drawable.ic_boot_move,
                                enabled = actor.economy.moveAvailable && !actor.economy.steadyAimActive,
                                onClick = { onCommand(CombatCommand.MoveZone(actor.id, towardEnemy = false)) },
                            )
                        }
                        val potionCount = sheet.inventory["srd:item.potion_of_healing"] ?: 0
                        if (potionCount > 0) {
                            val potionTarget = state.selectedAllyTargetId?.takeIf {
                                combat.combatants[it]?.let { c -> c.faction == Faction.PARTY && !c.isDead } == true
                            } ?: combat.partyMembers.filter { !it.isDead && it.currentHp < it.maxHp }.minByOrNull { it.currentHp }?.id ?: actor.id
                            item {
                                DockActionPill(
                                    label = "Healing Potion",
                                    tag = "BA · $potionCount",
                                    iconRes = R.drawable.ic_heart,
                                    enabled = hasBonus,
                                    onClick = { onCommand(CombatCommand.UseConsumable(actor.id, "srd:item.potion_of_healing", potionTarget)) },
                                )
                            }
                        }
                        item {
                            DockActionPill(
                                label = "Hide",
                                tag = if (isRogueCunning) "BA" else "ACT",
                                iconRes = R.drawable.ic_auto_ally,
                                enabled = if (isRogueCunning) (hasBonus || hasActionOrHaste) else hasActionOrHaste,
                                onClick = { onCommand(CombatCommand.Hide(actor.id)) },
                            )
                        }
                        item {
                            DockActionPill(
                                label = "Disengage",
                                tag = if (isRogueCunning) "BA" else "ACT",
                                iconRes = R.drawable.ic_boot_move,
                                enabled = if (isRogueCunning) (hasBonus || hasActionOrHaste) else hasActionOrHaste,
                                onClick = { onCommand(CombatCommand.Disengage(actor.id)) },
                            )
                        }
                        item {
                            DockActionPill(
                                label = "Dash",
                                tag = if (isRogueCunning) "BA" else "ACT",
                                iconRes = R.drawable.ic_boot_move,
                                enabled = if (isRogueCunning) (hasBonus || hasActionOrHaste) else hasActionOrHaste,
                                onClick = { onCommand(CombatCommand.Dash(actor.id)) },
                            )
                        }
                        item {
                            DockActionPill(
                                label = "Dodge",
                                tag = "ACT",
                                iconRes = R.drawable.ic_shield,
                                enabled = hasActionOrHaste,
                                onClick = { onCommand(CombatCommand.Dodge(actor.id)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModifierStripRow(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun InlineEconomyStat(
    text: String,
    color: Color,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun ModifierChip(
    label: String,
    selected: Boolean,
    selectedColor: Color,
    selectedBg: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = when {
            !enabled -> GrimoireColors.InkBg
            selected -> selectedBg
            else -> GrimoireColors.VellumCard
        },
        modifier = if (enabled) Modifier.clickable(onClick = onClick) else Modifier,
    ) {
        Text(
            text = label,
            style = GrimoireTypeTokens.UiCaption,
            color = when {
                !enabled -> GrimoireColors.DisabledInk
                selected -> selectedColor
                else -> GrimoireColors.ParchmentText
            },
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun DockActionPill(
    label: String,
    tag: String,
    iconRes: Int,
    enabled: Boolean = true,
    primary: Boolean = false,
    accentBg: Color? = null,
    accentFg: Color? = null,
    onClick: () -> Unit,
) {
    val container = when {
        !enabled -> GrimoireColors.VellumCard
        accentBg != null -> accentBg
        primary -> GrimoireColors.BrassGold
        else -> GrimoireColors.VellumElevated
    }
    val content = when {
        !enabled -> GrimoireColors.DisabledInk
        accentFg != null -> accentFg
        primary -> GrimoireColors.OnBrass
        else -> GrimoireColors.ParchmentText
    }
    val tagColor = when {
        !enabled -> GrimoireColors.DisabledInk
        primary -> GrimoireColors.OnBrass.copy(alpha = 0.8f)
        accentFg != null -> accentFg.copy(alpha = 0.85f)
        else -> GrimoireColors.MutedInk
    }
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = container,
        modifier = Modifier
            .height(38.dp)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = content,
                maxLines = 1,
            )
            Text(
                text = tag,
                style = MaterialTheme.typography.labelSmall,
                color = tagColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun BetweenRoomsScreen(
    state: OdysseyUiState,
    onShortRest: (Map<String, Int>, Map<String, HunterPreyChoice>) -> Unit,
    onArcaneRecovery: (String, List<Int>) -> Unit,
    onProceed: () -> Unit,
) {
    val pack = state.pack
    val hitDiceChoices = remember(state.party, state.shortRestsUsedThisFloor) {
        mutableStateMapOf<String, Int>().apply {
            state.party.forEach { h ->
                this[h.id] = if (h.currentHp < h.maxHp && h.hitDiceRemaining > 0) 1 else 0
            }
        }
    }
    val hunterPreyChoices = remember(state.party, state.shortRestsUsedThisFloor) {
        mutableStateMapOf<String, HunterPreyChoice>().apply {
            state.party.filter { it.classId == "srd:class.ranger" && it.level >= 3 && it.subclassId == "srd:subclass.hunter" }
                .forEach { this[it.id] = it.rangerHunterPreyChoice }
        }
    }

    Scaffold(
        containerColor = GrimoireColors.InkBg,
        bottomBar = {
            Surface(color = GrimoireColors.ParchmentSurface) {
                Button(
                    onClick = onProceed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .height(50.dp),
                ) {
                    Text("Continue to Room ${state.roomNumber + 1}", fontWeight = FontWeight.Bold)
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Room ${state.roomNumber} cleared",
                style = MaterialTheme.typography.headlineLarge,
                color = GrimoireColors.BrassGold,
            )
            Text(
                text = "Floor ${state.floorNumber} · Short Rests ${state.shortRestsUsedThisFloor}/2 · ${state.leadHero?.goldGp ?: 0} GP",
                style = MaterialTheme.typography.labelSmall,
                color = GrimoireColors.MutedInk,
            )

            state.statusBanner?.let { banner ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = GrimoireColors.EmeraldTint,
                ) {
                    Text(
                        text = banner,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GrimoireColors.EmeraldHeal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = GrimoireColors.VellumCard,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Short Rest · Spend Hit Dice",
                        style = MaterialTheme.typography.titleMedium,
                        color = GrimoireColors.BrassGold,
                    )
                    state.party.forEach { hero ->
                        val spendCount = hitDiceChoices[hero.id] ?: 0
                        val cls = pack.classes[hero.classId]
                        val dieLabel = cls?.let { "d${it.hitDie}" } ?: "d8"
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${hero.name} (Lv ${hero.level})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = GrimoireColors.ParchmentText,
                                    )
                                    Text(
                                        text = "HP ${hero.currentHp}/${hero.maxHp} · Dice ${hero.hitDiceRemaining}/${hero.level} ($dieLabel)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (hero.currentHp < hero.maxHp) GrimoireColors.AmberWarn else GrimoireColors.MutedInk,
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StepperButton("-", spendCount > 0) {
                                        hitDiceChoices[hero.id] = (spendCount - 1).coerceAtLeast(0)
                                    }
                                    Text(
                                        text = "$spendCount",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GrimoireColors.BrassGold,
                                        modifier = Modifier.widthIn(min = 18.dp),
                                    )
                                    StepperButton("+", spendCount < hero.hitDiceRemaining) {
                                        hitDiceChoices[hero.id] = (spendCount + 1).coerceAtMost(hero.hitDiceRemaining)
                                    }
                                }
                            }
                            if (hero.id in hunterPreyChoices) {
                                val currentPrey = hunterPreyChoices[hero.id] ?: hero.rangerHunterPreyChoice
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Hunter's Prey", style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.MutedInk)
                                    ModifierChip(
                                        label = "Colossus Slayer",
                                        selected = currentPrey == HunterPreyChoice.COLOSSUS_SLAYER,
                                        selectedColor = GrimoireColors.BrassGold,
                                        selectedBg = GrimoireColors.BrassTint,
                                        onClick = { hunterPreyChoices[hero.id] = HunterPreyChoice.COLOSSUS_SLAYER },
                                    )
                                    ModifierChip(
                                        label = "Horde Breaker",
                                        selected = currentPrey == HunterPreyChoice.HORDE_BREAKER,
                                        selectedColor = GrimoireColors.BrassGold,
                                        selectedBg = GrimoireColors.BrassTint,
                                        onClick = { hunterPreyChoices[hero.id] = HunterPreyChoice.HORDE_BREAKER },
                                    )
                                }
                            }
                        }
                    }

                    val totalSelected = hitDiceChoices.values.sum()
                    val dieWord = if (totalSelected == 1) "die" else "dice"
                    FilledTonalButton(
                        onClick = { onShortRest(hitDiceChoices.toMap(), hunterPreyChoices.toMap()) },
                        enabled = state.shortRestsUsedThisFloor < 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text("Take Short Rest ($totalSelected $dieWord · ${state.shortRestsUsedThisFloor}/2 used)")
                    }
                }
            }

            state.party.filter { hero ->
                hero.classId == "srd:class.wizard" &&
                    (hero.featureUsesRemaining["arcane_recovery"] ?: 0) > 0 &&
                    hero.maxSpellSlots(pack).any { (lvl, max) -> (hero.spellSlotsRemaining[lvl] ?: 0) < max }
            }.forEach { wizard ->
                val maxLevels = SrdMath.arcaneRecoveryMaxSlotLevels(wizard.level)
                val maxSlots = wizard.maxSpellSlots(pack)
                val selectedCounts = remember(wizard.id, wizard.spellSlotsRemaining) {
                    mutableStateMapOf<Int, Int>().apply {
                        maxSlots.keys.forEach { this[it] = 0 }
                    }
                }
                val usedLevels = selectedCounts.entries.sumOf { (lvl, cnt) -> lvl * cnt }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GrimoireColors.ArcaneTint,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Arcane Recovery · ${wizard.name}",
                                style = MaterialTheme.typography.titleMedium,
                                color = GrimoireColors.ArcaneBlue,
                            )
                            Text(
                                text = "Budget $usedLevels/$maxLevels",
                                style = MaterialTheme.typography.labelSmall,
                                color = GrimoireColors.BrassGold,
                            )
                        }
                        maxSlots.keys.sorted().forEach { lvl ->
                            val cur = wizard.spellSlotsRemaining[lvl] ?: 0
                            val max = maxSlots[lvl] ?: 0
                            val missing = (max - cur).coerceAtLeast(0)
                            if (missing > 0) {
                                val chosen = selectedCounts[lvl] ?: 0
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Level $lvl Slots ($cur/$max)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = GrimoireColors.ParchmentText,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        StepperButton("-", chosen > 0) { selectedCounts[lvl] = (chosen - 1).coerceAtLeast(0) }
                                        Text(
                                            text = "$chosen",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GrimoireColors.ArcaneBlue,
                                            modifier = Modifier.widthIn(min = 18.dp),
                                        )
                                        StepperButton("+", chosen < missing && usedLevels + lvl <= maxLevels) {
                                            selectedCounts[lvl] = chosen + 1
                                        }
                                    }
                                }
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                val list = selectedCounts.entries
                                    .sortedBy { it.key }
                                    .flatMap { (lvl, cnt) -> List(cnt) { lvl } }
                                onArcaneRecovery(wizard.id, list)
                            },
                            enabled = usedLevels in 1..maxLevels,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Text("Recover slots ($usedLevels/$maxLevels)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepperButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (enabled) GrimoireColors.VellumElevated else GrimoireColors.InkBg,
        modifier = if (enabled) Modifier.clickable(onClick = onClick) else Modifier,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) GrimoireColors.BrassGold else GrimoireColors.DisabledInk,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
fun DungeonEventScreen(
    state: OdysseyUiState,
    onChooseOption: (DungeonEventOptionDef) -> Unit,
    onContinue: () -> Unit,
) {
    val event = state.activeDungeonEvent ?: return
    val lead = state.leadHero ?: return
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = "Floor ${state.floorNumber} · Event",
            style = GrimoireTypeTokens.UiCaption,
            color = GrimoireColors.MutedInk,
        )
        Text(event.title, style = MaterialTheme.typography.headlineLarge, color = GrimoireColors.BrassGold)
        Text(event.promptText, style = MaterialTheme.typography.bodyLarge)

        if (!state.eventResolved) {
            event.options.forEach { opt ->
                val bonus = lead.skillBonus(opt.skill)
                val sign = if (bonus >= 0) "+$bonus" else "$bonus"
                FilledTonalButton(
                    onClick = { onChooseOption(opt) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text("${opt.label} (${opt.skill.displayName()} $sign)")
                }
            }
        } else {
            val last = state.journal.lastOrNull()
            if (last != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GrimoireColors.VellumCard,
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(last.narrative, style = MaterialTheme.typography.bodyLarge)
                        last.roll?.let {
                            Text(it.formatMath(), style = MaterialTheme.typography.labelSmall, color = GrimoireColors.BrassGold)
                        }
                    }
                }
            }
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text("Enter Boss Room (Room 3)")
            }
        }
    }
}

@Composable
fun OutcomeScreen(
    title: String,
    subtitle: String,
    buttonLabel: String,
    isVictory: Boolean,
    lootSummary: List<String> = emptyList(),
    onContinue: () -> Unit,
) {
    val accent = if (isVictory) GrimoireColors.BrassGold else GrimoireColors.CrimsonHp
    val badgeBg = if (isVictory) GrimoireColors.BrassTint else GrimoireColors.CrimsonTint
    val iconRes = if (isVictory) R.drawable.ic_d20 else R.drawable.ic_skull
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = CircleShape,
            color = badgeBg,
            modifier = Modifier.size(56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = accent,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = GrimoireColors.ParchmentText,
        )
        if (lootSummary.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = badgeBg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Loot found",
                        style = MaterialTheme.typography.titleMedium,
                        color = accent,
                    )
                    lootSummary.forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium,
                            color = GrimoireColors.ParchmentText,
                        )
                    }
                }
            }
        }
        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text(buttonLabel, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlossaryBottomSheet(
    entry: GlossaryEntry,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = GrimoireColors.ParchmentSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = formatGlossaryCategory(entry.category),
                style = GrimoireTypeTokens.UiCaption,
                color = GrimoireColors.BrassGold,
            )
            Text(entry.term, style = MaterialTheme.typography.headlineSmall, color = GrimoireColors.ParchmentText)
            Text(entry.shortTooltip, style = MaterialTheme.typography.bodyLarge)
            if (entry.tabletopTip.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = GrimoireColors.VellumCard,
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("At the table", style = MaterialTheme.typography.labelMedium, color = GrimoireColors.BrassGold)
                        Text(entry.tabletopTip, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Text(entry.srdReference, style = GrimoireTypeTokens.UiCaption, color = GrimoireColors.MutedInk)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiceLogBottomSheet(
    journal: List<CombatEvent>,
    onDismiss: () -> Unit,
) {
    val rolls = journal.filter { it.roll != null || it.damageRoll != null }.reversed()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = GrimoireColors.ParchmentSurface,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text("Dice and math log", style = MaterialTheme.typography.headlineSmall, color = GrimoireColors.BrassGold)
            }
            if (rolls.isEmpty()) {
                item { Text("No dice rolled yet.", style = MaterialTheme.typography.bodyMedium, color = GrimoireColors.MutedInk) }
            }
            items(rolls) { ev ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = GrimoireColors.VellumCard,
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        ev.roll?.let {
                            Text(it.formatMath(), style = MaterialTheme.typography.labelSmall, color = GrimoireColors.BrassGold)
                        }
                        ev.damageRoll?.let {
                            Text("Damage: ${it.formatMath()}", style = MaterialTheme.typography.labelSmall, color = GrimoireColors.CrimsonHp)
                        }
                    }
                }
            }
        }
    }
}
