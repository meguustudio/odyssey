package tech.meguustudio.odyssey

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tech.meguustudio.odyssey.data.AndroidPackLoader
import tech.meguustudio.odyssey.data.AppPreferences
import tech.meguustudio.odyssey.data.AppPreferencesRepository
import tech.meguustudio.odyssey.data.InstalledPackRecord
import tech.meguustudio.odyssey.data.InstalledPackRepository
import tech.meguustudio.odyssey.data.LocalSaveRepository
import tech.meguustudio.odyssey.data.PackImportError
import tech.meguustudio.odyssey.data.PackImportResult
import tech.meguustudio.odyssey.data.PocketDmRepository
import tech.meguustudio.odyssey.data.ResumeKind
import tech.meguustudio.odyssey.data.TabletopCharacterRepository
import tech.meguustudio.odyssey.data.totalCompendiumEntries
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.MergedContentPack
import tech.meguustudio.odyssey.engine.rules.SoloDeathRule
import tech.meguustudio.odyssey.ui.components.CharacterSheetDrawerContent
import tech.meguustudio.odyssey.ui.components.CodexBottomSheet
import tech.meguustudio.odyssey.ui.screens.BetweenRoomsScreen
import tech.meguustudio.odyssey.ui.screens.CampHubScreen
import tech.meguustudio.odyssey.ui.screens.CharacterCreatorScreen
import tech.meguustudio.odyssey.ui.screens.CharactersListScreen
import tech.meguustudio.odyssey.ui.screens.CombatScreen
import tech.meguustudio.odyssey.ui.screens.CompendiumScreen
import tech.meguustudio.odyssey.ui.screens.DiceLogBottomSheet
import tech.meguustudio.odyssey.ui.screens.DmEncounterTrackerScreen
import tech.meguustudio.odyssey.ui.screens.DungeonEventScreen
import tech.meguustudio.odyssey.ui.screens.GlossaryBottomSheet
import tech.meguustudio.odyssey.ui.screens.HeroSelectScreen
import tech.meguustudio.odyssey.ui.screens.HubDelveResume
import tech.meguustudio.odyssey.ui.screens.HubResumeTarget
import tech.meguustudio.odyssey.ui.screens.LandingHubScreen
import tech.meguustudio.odyssey.ui.screens.LiveCharacterSheetScreen
import tech.meguustudio.odyssey.ui.screens.OutcomeScreen
import tech.meguustudio.odyssey.ui.screens.PackBannerMessage
import tech.meguustudio.odyssey.ui.screens.PocketDmScreen
import tech.meguustudio.odyssey.ui.screens.SettingsAndPacksScreen
import tech.meguustudio.odyssey.ui.screens.TabletopCharacterBuilderScreen
import tech.meguustudio.odyssey.ui.theme.LocalGrimoireColors
import tech.meguustudio.odyssey.ui.theme.OdysseyTheme
import tech.meguustudio.odyssey.viewmodel.CompendiumViewModel
import tech.meguustudio.odyssey.viewmodel.ModeBCharactersViewModel
import tech.meguustudio.odyssey.viewmodel.OdysseyScreen
import tech.meguustudio.odyssey.viewmodel.OdysseyViewModel
import tech.meguustudio.odyssey.viewmodel.PocketDmViewModel

private enum class AppRoute {
    LANDING_HUB,
    COMPENDIUM,
    SETTINGS_PACKS,
    ARENA,
    CHARACTERS_LIST,
    CHARACTER_BUILDER,
    CHARACTER_SHEET,
    POCKET_DM_LIST,
    POCKET_DM_TRACKER,
}

private data class BootstrapPayload(
    val corePack: ContentPack,
    val mergedPack: MergedContentPack,
    val installedPacks: List<InstalledPackRecord>,
    val preferences: AppPreferences,
    val saveRepo: LocalSaveRepository,
    val packRepo: InstalledPackRepository,
    val prefsRepo: AppPreferencesRepository,
    val characterRepo: TabletopCharacterRepository,
    val dmRepo: PocketDmRepository,
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appVersionName = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName
        }.getOrNull() ?: "0.4.0-beta"

        setContent {
            val prefsRepo = remember { AppPreferencesRepository(applicationContext) }
            var appPrefs by remember { mutableStateOf(prefsRepo.load()) }
            var bootstrap by remember { mutableStateOf<BootstrapPayload?>(null) }

            LaunchedEffect(Unit) {
                val loaded = withContext(Dispatchers.IO) {
                    val corePack = AndroidPackLoader.loadCorePack(applicationContext)
                    val packRepo = InstalledPackRepository(applicationContext)
                    val mergeOutcome = packRepo.buildMergedPack(corePack)
                    val saveRepo = LocalSaveRepository(applicationContext)
                    val characterRepo = TabletopCharacterRepository(applicationContext)
                    val dmRepo = PocketDmRepository(applicationContext)
                    BootstrapPayload(
                        corePack = corePack,
                        mergedPack = mergeOutcome.mergedPack,
                        installedPacks = mergeOutcome.installedRecords,
                        preferences = prefsRepo.load(),
                        saveRepo = saveRepo,
                        packRepo = packRepo,
                        prefsRepo = prefsRepo,
                        characterRepo = characterRepo,
                        dmRepo = dmRepo,
                    )
                }
                appPrefs = loaded.preferences
                bootstrap = loaded
            }

            OdysseyTheme(themePreference = appPrefs.themePreference) {
                val colors = LocalGrimoireColors.current
                val payload = bootstrap
                if (payload == null) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = colors.inkBg,
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = colors.brassGold,
                                    strokeWidth = 2.5.dp,
                                )
                                Text(
                                    text = stringResource(R.string.common_loading),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.mutedInk,
                                )
                            }
                        }
                    }
                } else {
                    OdysseyAppRoot(
                        payload = payload,
                        appVersionName = appVersionName,
                        appPrefs = appPrefs,
                        onPrefsChanged = { updated -> appPrefs = updated },
                    )
                }
            }
        }
    }
}

@Composable
private fun OdysseyAppRoot(
    payload: BootstrapPayload,
    appVersionName: String,
    appPrefs: AppPreferences,
    onPrefsChanged: (AppPreferences) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val colors = LocalGrimoireColors.current
    val context = androidx.compose.ui.platform.LocalContext.current

    var route by remember { mutableStateOf(AppRoute.LANDING_HUB) }
    var compendiumReturnRoute by remember { mutableStateOf(AppRoute.LANDING_HUB) }
    var mergedPack by remember { mutableStateOf(payload.mergedPack) }
    var installedPacks by remember { mutableStateOf(payload.installedPacks) }
    var isImporting by remember { mutableStateOf(false) }
    var packBanner by remember { mutableStateOf<PackBannerMessage?>(null) }

    val arenaViewModel = remember {
        OdysseyViewModel(payload.mergedPack.content, payload.saveRepo)
    }
    val compendiumViewModel = remember {
        CompendiumViewModel(payload.mergedPack, payload.prefsRepo, appPrefs.bookmarkedEntryKeys)
    }
    val charactersViewModel = remember {
        ModeBCharactersViewModel(payload.mergedPack.content, payload.characterRepo)
    }
    val dmViewModel = remember {
        PocketDmViewModel(payload.mergedPack.content, payload.dmRepo)
    }

    val arenaState by arenaViewModel.uiState.collectAsStateWithLifecycle()
    val compendiumState by compendiumViewModel.uiState.collectAsStateWithLifecycle()
    val charactersState by charactersViewModel.uiState.collectAsStateWithLifecycle()
    val dmState by dmViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(charactersState.characters) {
        dmViewModel.updateCharacterLevels(charactersState.characters)
    }

    fun recordResume(kind: ResumeKind, id: String?) {
        scope.launch {
            val updated = withContext(Dispatchers.IO) {
                payload.prefsRepo.updateResumeTarget(kind, id)
            }
            onPrefsChanged(updated)
        }
    }

    fun openCompendiumFrom(origin: AppRoute) {
        compendiumReturnRoute = origin
        route = AppRoute.COMPENDIUM
    }

    fun refreshMergedPack() {
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                payload.packRepo.buildMergedPack(payload.corePack)
            }
            mergedPack = outcome.mergedPack
            installedPacks = outcome.installedRecords
            compendiumViewModel.updateMergedPack(outcome.mergedPack)
            arenaViewModel.updatePack(outcome.mergedPack.content)
            charactersViewModel.updatePack(outcome.mergedPack.content)
            dmViewModel.updatePack(outcome.mergedPack.content)
        }
    }

    val importErrorUnsafePath = stringResource(R.string.packs_error_unsafe_path)
    val importErrorSizeLimit = stringResource(R.string.packs_error_size_limit)
    val importErrorMissingManifest = stringResource(R.string.packs_error_missing_manifest)
    val importErrorInvalidJson = stringResource(R.string.packs_error_invalid_json)
    val importSuccessFmt = context.resources

    val openPackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isImporting = true
        packBanner = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val stream = context.contentResolver.openInputStream(uri)
                    ?: return@withContext PackImportResult.Failure(PackImportError.InvalidPack("Could not open archive."))
                stream.use { payload.packRepo.importFromStream(it, payload.corePack) }
            }
            isImporting = false
            when (result) {
                is PackImportResult.Success -> {
                    packBanner = PackBannerMessage(
                        text = importSuccessFmt.getString(
                            R.string.packs_import_success,
                            result.record.name,
                            result.record.entryCount,
                        ),
                        isError = false,
                    )
                    refreshMergedPack()
                }
                is PackImportResult.Failure -> {
                    val errorText = when (val err = result.error) {
                        PackImportError.UnsafePath -> importErrorUnsafePath
                        PackImportError.SizeLimitExceeded -> importErrorSizeLimit
                        PackImportError.MissingManifest -> importErrorMissingManifest
                        PackImportError.InvalidJson -> importErrorInvalidJson
                        is PackImportError.RulesetMismatch -> importSuccessFmt.getString(
                            R.string.packs_error_ruleset_mismatch,
                            err.packRuleset,
                            err.expectedRuleset,
                        )
                        is PackImportError.InvalidPack -> importSuccessFmt.getString(
                            R.string.packs_error_invalid_pack,
                            err.reason,
                        )
                    }
                    packBanner = PackBannerMessage(text = errorText, isError = true)
                }
            }
        }
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)

    BackHandler(enabled = route != AppRoute.LANDING_HUB && route != AppRoute.ARENA) {
        route = when (route) {
            AppRoute.COMPENDIUM -> compendiumReturnRoute
            AppRoute.CHARACTER_BUILDER, AppRoute.CHARACTER_SHEET -> AppRoute.CHARACTERS_LIST
            AppRoute.POCKET_DM_TRACKER -> AppRoute.POCKET_DM_LIST
            else -> AppRoute.LANDING_HUB
        }
    }

    when (route) {
        AppRoute.LANDING_HUB -> {
            val occupied = arenaState.saveSlots.entries.filter { it.value?.party?.isNotEmpty() == true }
            val fallbackDelve = occupied.firstOrNull()?.let { (id, snap) -> snap?.let { HubDelveResume(id, it) } }
            val preferredResume: HubResumeTarget? = when (appPrefs.lastResumeKind) {
                ResumeKind.CHARACTER -> appPrefs.lastResumeId?.let { id ->
                    charactersState.characters.firstOrNull { it.id == id }?.let { HubResumeTarget.Character(it) }
                }
                ResumeKind.ENCOUNTER -> appPrefs.lastResumeId?.let { id ->
                    dmState.encounters.firstOrNull { it.id == id }?.let {
                        HubResumeTarget.Encounter(it, dmViewModel.budgetFor(it))
                    }
                }
                ResumeKind.DELVE -> appPrefs.lastResumeId?.toIntOrNull()?.let { id ->
                    arenaState.saveSlots[id]?.takeIf { it.party.isNotEmpty() }?.let {
                        HubResumeTarget.Delve(HubDelveResume(id, it))
                    }
                }
                ResumeKind.NONE -> null
            } ?: charactersState.characters.firstOrNull()?.let { HubResumeTarget.Character(it) }
                ?: dmState.encounters.firstOrNull()?.let { HubResumeTarget.Encounter(it, dmViewModel.budgetFor(it)) }
                ?: fallbackDelve?.let { HubResumeTarget.Delve(it) }

            LandingHubScreen(
                pack = mergedPack.content,
                compendiumCount = mergedPack.content.totalCompendiumEntries(),
                activePackCount = mergedPack.appliedPacks.size,
                resumeTarget = preferredResume,
                characterCount = charactersState.characters.size,
                encounterCount = dmState.encounters.size,
                occupiedDelveSlots = occupied.size,
                onOpenSettings = { route = AppRoute.SETTINGS_PACKS },
                onResumeCharacter = { id ->
                    charactersViewModel.selectCharacter(id)
                    recordResume(ResumeKind.CHARACTER, id)
                    route = AppRoute.CHARACTER_SHEET
                },
                onResumeEncounter = { id ->
                    dmViewModel.selectEncounter(id)
                    recordResume(ResumeKind.ENCOUNTER, id)
                    route = AppRoute.POCKET_DM_TRACKER
                },
                onResumeDelve = { slotId ->
                    arenaViewModel.resumeSlot(slotId)
                    recordResume(ResumeKind.DELVE, slotId.toString())
                    route = AppRoute.ARENA
                },
                onCreateFirstCharacter = { route = AppRoute.CHARACTER_BUILDER },
                onOpenCharacters = { route = AppRoute.CHARACTERS_LIST },
                onOpenCompendium = { openCompendiumFrom(AppRoute.LANDING_HUB) },
                onOpenPocketDm = { route = AppRoute.POCKET_DM_LIST },
                onOpenDelveArena = { route = AppRoute.ARENA },
            )
        }

        AppRoute.COMPENDIUM -> {
            CompendiumScreen(
                state = compendiumState,
                onBack = { route = compendiumReturnRoute },
                onQueryChange = compendiumViewModel::setQuery,
                onSelectCategory = compendiumViewModel::selectCategory,
                onToggleBookmarksOnly = compendiumViewModel::toggleBookmarksOnly,
                onSetSpellLevel = compendiumViewModel::setSpellLevel,
                onSetSpellSchool = compendiumViewModel::setSpellSchool,
                onSetSpellClass = compendiumViewModel::setSpellClass,
                onToggleSpellRitual = compendiumViewModel::toggleSpellRitual,
                onToggleSpellConcentration = compendiumViewModel::toggleSpellConcentration,
                onSetMonsterCrBand = compendiumViewModel::setMonsterCrBand,
                onSetMonsterType = compendiumViewModel::setMonsterType,
                onSetMonsterSize = compendiumViewModel::setMonsterSize,
                onToggleMonsterAnimals = compendiumViewModel::toggleMonsterAnimalsOnly,
                onSetMagicItemRarity = compendiumViewModel::setMagicItemRarity,
                onSetMagicItemAttunement = compendiumViewModel::setMagicItemAttunement,
                onSetEquipmentKind = compendiumViewModel::setEquipmentKind,
                onSetGlossaryCategory = compendiumViewModel::setGlossaryCategory,
                onClearFilters = compendiumViewModel::clearFilters,
                onOpenDetail = compendiumViewModel::openDetail,
                onDismissDetail = compendiumViewModel::dismissDetail,
                onToggleBookmark = { cat, id ->
                    compendiumViewModel.toggleBookmark(cat, id)
                    onPrefsChanged(appPrefs.copy(bookmarkedEntryKeys = compendiumViewModel.uiState.value.bookmarkedKeys))
                },
            )
        }

        AppRoute.SETTINGS_PACKS -> {
            SettingsAndPacksScreen(
                appVersionName = appVersionName,
                themePreference = appPrefs.themePreference,
                coreManifest = payload.corePack.manifest,
                coreEntryCount = payload.corePack.totalCompendiumEntries(),
                installedPacks = installedPacks,
                isImporting = isImporting,
                bannerMessage = packBanner,
                onBack = { route = AppRoute.LANDING_HUB },
                onSelectTheme = { pref ->
                    val updated = payload.prefsRepo.updateThemePreference(pref)
                    onPrefsChanged(updated)
                },
                onImportPackClick = {
                    openPackLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                },
                onTogglePack = { packId, enabled ->
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            payload.packRepo.setPackEnabled(packId, enabled)
                        }
                        refreshMergedPack()
                    }
                },
                onRemovePack = { packId ->
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            payload.packRepo.removePack(packId)
                        }
                        refreshMergedPack()
                    }
                },
                onDismissBanner = { packBanner = null },
            )
        }

        AppRoute.CHARACTERS_LIST -> {
            CharactersListScreen(
                pack = mergedPack.content,
                characters = charactersState.characters,
                onBack = { route = AppRoute.LANDING_HUB },
                onCreateNew = { route = AppRoute.CHARACTER_BUILDER },
                onOpenCharacter = { id ->
                    charactersViewModel.selectCharacter(id)
                    recordResume(ResumeKind.CHARACTER, id)
                    route = AppRoute.CHARACTER_SHEET
                },
                onDuplicateCharacter = { id -> charactersViewModel.duplicateCharacter(id) },
                onDeleteCharacter = { id -> charactersViewModel.deleteCharacter(id) },
                onOpenCompendium = { openCompendiumFrom(AppRoute.CHARACTERS_LIST) },
            )
        }

        AppRoute.CHARACTER_BUILDER -> {
            TabletopCharacterBuilderScreen(
                pack = mergedPack.content,
                onRollAbilities = charactersViewModel::rollAbilityArray,
                onCancel = { route = AppRoute.CHARACTERS_LIST },
                onCreate = { draft ->
                    val created = charactersViewModel.createCharacter(draft)
                    recordResume(ResumeKind.CHARACTER, created.id)
                    route = AppRoute.CHARACTER_SHEET
                },
            )
        }

        AppRoute.CHARACTER_SHEET -> {
            val activeRecord = charactersState.selectedCharacter
            if (activeRecord == null) {
                LaunchedEffect(Unit) { route = AppRoute.CHARACTERS_LIST }
            } else {
                val id = activeRecord.id
                LiveCharacterSheetScreen(
                    pack = mergedPack.content,
                    record = activeRecord,
                    diceLog = charactersState.diceLog,
                    errorMessage = charactersState.lastError,
                    onDismissError = charactersViewModel::clearError,
                    onBack = { route = AppRoute.CHARACTERS_LIST },
                    onOpenCompendium = { openCompendiumFrom(AppRoute.CHARACTER_SHEET) },
                    onTestDriveArena = { rec ->
                        if (arenaViewModel.launchTestDriveHero(rec)) {
                            route = AppRoute.ARENA
                        }
                    },
                    onDeleteCharacter = { charId ->
                        charactersViewModel.deleteCharacter(charId)
                        route = AppRoute.CHARACTERS_LIST
                    },
                    onApplyDamage = { charactersViewModel.applyDamage(id, it) },
                    onApplyHealing = { charactersViewModel.applyHealing(id, it) },
                    onSetTempHp = { charactersViewModel.setTempHp(id, it) },
                    onToggleCondition = { charactersViewModel.toggleCondition(id, it) },
                    onToggleInspiration = { charactersViewModel.toggleHeroicInspiration(id) },
                    onSetExhaustion = { charactersViewModel.setExhaustionLevel(id, it) },
                    onAdjustSpellSlot = { lvl, delta -> charactersViewModel.adjustSpellSlot(id, lvl, delta) },
                    onTogglePreparedSpell = { spId -> charactersViewModel.togglePreparedSpell(id, spId) },
                    onAdjustResource = { key, delta, max -> charactersViewModel.adjustNamedResource(id, key, delta, max) },
                    onAddCustomWeapon = { charactersViewModel.addCustomWeapon(id, it) },
                    onRemoveCustomWeapon = { charactersViewModel.removeCustomWeapon(id, it) },
                    onAddCustomFeature = { charactersViewModel.addCustomFeature(id, it) },
                    onRemoveCustomFeature = { charactersViewModel.removeCustomFeature(id, it) },
                    onSpendCustomFeature = { charactersViewModel.spendCustomFeatureUse(id, it) },
                    onRestoreCustomFeature = { charactersViewModel.restoreCustomFeatureUse(id, it) },
                    onAddCustomSpell = { charactersViewModel.addCustomSpell(id, it) },
                    onRemoveCustomSpell = { charactersViewModel.removeCustomSpell(id, it) },
                    onUpdateCurrency = { charactersViewModel.updateCurrency(id, it) },
                    onToggleAttunement = { charactersViewModel.toggleAttunement(id, it) },
                    onAddInventoryItem = { charactersViewModel.addInventoryItem(id, it) },
                    onAdjustInventoryQty = { itemId, delta -> charactersViewModel.adjustInventoryQty(id, itemId, delta) },
                    onEquipWeapon = { wId, off -> charactersViewModel.equipWeapon(id, wId, off) },
                    onEquipArmor = { arId -> charactersViewModel.equipArmor(id, arId) },
                    onToggleShield = { equip -> charactersViewModel.toggleShield(id, equip) },
                    onUpdateNotes = { notes -> charactersViewModel.updateNotes(id, notes) },
                    onShortRest = { dice -> charactersViewModel.shortRest(id, dice) },
                    onLongRest = { charactersViewModel.longRest(id) },
                    onLevelUp = { choices -> charactersViewModel.levelUp(id, choices) },
                    onRollAbility = { charactersViewModel.rollAbilityCheck(id, it) },
                    onRollSave = { charactersViewModel.rollSavingThrow(id, it) },
                    onRollSkill = { charactersViewModel.rollSkillCheck(id, it) },
                    onRollInitiative = { charactersViewModel.rollInitiative(id) },
                    onRollDeathSave = { charactersViewModel.rollDeathSave(id) },
                    onRollWeapon = { charactersViewModel.rollWeaponAttack(id, it) },
                    onRollCustomWeapon = { charactersViewModel.rollCustomWeaponAttack(id, it) },
                    onRollCustomDice = { expr -> charactersViewModel.rollCustomExpression(expr) },
                    onClearDiceLog = charactersViewModel::clearDiceLog,
                )
            }
        }

        AppRoute.POCKET_DM_LIST -> {
            PocketDmScreen(
                encounters = dmState.encounters,
                budgetFor = dmViewModel::budgetFor,
                onBack = { route = AppRoute.LANDING_HUB },
                onOpenCompendium = { openCompendiumFrom(AppRoute.POCKET_DM_LIST) },
                onCreateEncounter = { name ->
                    val created = dmViewModel.createEncounter(name)
                    recordResume(ResumeKind.ENCOUNTER, created.id)
                    route = AppRoute.POCKET_DM_TRACKER
                },
                onOpenEncounter = { id ->
                    dmViewModel.selectEncounter(id)
                    recordResume(ResumeKind.ENCOUNTER, id)
                    route = AppRoute.POCKET_DM_TRACKER
                },
                onDeleteEncounter = { id -> dmViewModel.deleteEncounter(id) },
            )
        }

        AppRoute.POCKET_DM_TRACKER -> {
            val activeEncounter = dmState.selectedEncounter
            val activeBudget = dmState.selectedBudget
            if (activeEncounter == null || activeBudget == null) {
                LaunchedEffect(Unit) { route = AppRoute.POCKET_DM_LIST }
            } else {
                val encId = activeEncounter.id
                DmEncounterTrackerScreen(
                    pack = mergedPack.content,
                    encounter = activeEncounter,
                    budget = activeBudget,
                    partyCharacters = charactersState.characters,
                    diceLog = dmState.diceLog,
                    concentrationPrompt = dmState.concentrationPrompt,
                    onDismissConcentration = dmViewModel::dismissConcentrationPrompt,
                    onBack = { route = AppRoute.POCKET_DM_LIST },
                    onOpenCompendium = { openCompendiumFrom(AppRoute.POCKET_DM_TRACKER) },
                    onAddPartyHero = { dmViewModel.addPartyHero(encId, it) },
                    onAddMonster = { m, rollHp -> dmViewModel.addMonster(encId, m, rollHp) },
                    onAddCustomCombatant = { name, side, hp, ac, init, xp ->
                        dmViewModel.addCustomCombatant(encId, name, side, hp, ac, init, xp)
                    },
                    onRemoveCombatant = { dmViewModel.removeCombatant(encId, it) },
                    onSetInitiative = { cId, init -> dmViewModel.setInitiative(encId, cId, init) },
                    onRollAllInitiatives = { dmViewModel.rollAllInitiatives(encId) },
                    onSortInitiative = { dmViewModel.sortByInitiative(encId) },
                    onStartEncounter = { dmViewModel.startEncounter(encId) },
                    onNextTurn = { dmViewModel.nextTurn(encId) },
                    onPreviousTurn = { dmViewModel.previousTurn(encId) },
                    onApplyDamage = { cId, dmg -> dmViewModel.applyDamage(encId, cId, dmg) },
                    onApplyHealing = { cId, heal -> dmViewModel.applyHealing(encId, cId, heal) },
                    onSetTempHp = { cId, thp -> dmViewModel.setTempHp(encId, cId, thp) },
                    onToggleCondition = { cId, cond -> dmViewModel.toggleCondition(encId, cId, cond) },
                    onSetConcentration = { cId, sp -> dmViewModel.setConcentration(encId, cId, sp) },
                    onRollMonsterAbility = dmViewModel::rollMonsterAbility,
                    onRollMonsterAction = dmViewModel::rollMonsterActionText,
                    onRollCustomDice = { expr -> dmViewModel.rollCustomExpression(expr) },
                    onClearDiceLog = dmViewModel::clearDiceLog,
                )
            }
        }

        AppRoute.ARENA -> {
            BackHandler(enabled = drawerState.isOpen) {
                scope.launch { drawerState.close() }
            }
            BackHandler(enabled = !drawerState.isOpen && arenaState.screen == OdysseyScreen.HERO_SELECT) {
                route = AppRoute.LANDING_HUB
            }

            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = arenaState.leadHero != null &&
                    arenaState.screen != OdysseyScreen.HERO_SELECT &&
                    arenaState.screen != OdysseyScreen.CHARACTER_CREATOR,
                drawerContent = {
                    CharacterSheetDrawerContent(
                        state = arenaState,
                        onSelectHero = arenaViewModel::selectDrawerHero,
                        onOpenGlossary = arenaViewModel::openGlossary,
                        onOpenCodex = {
                            scope.launch { drawerState.close() }
                            arenaViewModel.setCodexVisible(true)
                        },
                        onOpenCredits = { arenaViewModel.setCreditsVisible(true) },
                    )
                },
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = colors.inkBg,
                ) {
                    when (arenaState.screen) {
                        OdysseyScreen.HERO_SELECT -> HeroSelectScreen(
                            state = arenaState,
                            onSelectHomeTab = arenaViewModel::selectHomeTab,
                            onSelectSlot = arenaViewModel::selectSlot,
                            onResumeSlot = { slotId ->
                                arenaViewModel.resumeSlot(slotId)
                                scope.launch {
                                    val updated = withContext(Dispatchers.IO) {
                                        payload.prefsRepo.updateResumeTarget(ResumeKind.DELVE, slotId.toString())
                                    }
                                    onPrefsChanged(updated)
                                }
                            },
                            onDeleteSlot = arenaViewModel::deleteSlot,
                            onSelectDifficulty = arenaViewModel::setDifficulty,
                            onOpenCharacterCreator = arenaViewModel::openCharacterCreator,
                            onRollRandomHero = arenaViewModel::rollRandomHero,
                            onStartRun = arenaViewModel::startNewRun,
                            onOpenCodex = { arenaViewModel.setCodexVisible(true) },
                            onOpenCredits = { arenaViewModel.setCreditsVisible(true) },
                            onBackToHub = { route = AppRoute.LANDING_HUB },
                        )

                        OdysseyScreen.CHARACTER_CREATOR -> CharacterCreatorScreen(
                            state = arenaState,
                            onBack = arenaViewModel::returnToHeroSelect,
                            onOpenGlossary = arenaViewModel::openGlossary,
                            onFinish = arenaViewModel::startCustomRun,
                        )

                        OdysseyScreen.CAMP_HUB -> CampHubScreen(
                            state = arenaState,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onOpenCodex = { arenaViewModel.setCodexVisible(true) },
                            onReturnToSlots = arenaViewModel::returnToHeroSelect,
                            onDescend = arenaViewModel::descendToFloor,
                            onLongRest = arenaViewModel::longRestAtCamp,
                            onOpenLevelUpModal = arenaViewModel::openLevelUpModal,
                            onCloseLevelUpModal = arenaViewModel::closeLevelUpModal,
                            onConfirmLevelUp = arenaViewModel::levelUpHero,
                            onOpenShop = { arenaViewModel.setShopVisible(true) },
                            onCloseShop = { arenaViewModel.setShopVisible(false) },
                            onSelectShopHero = arenaViewModel::selectShopHero,
                            onBuyConsumable = arenaViewModel::buyConsumable,
                            onBuyWeapon = arenaViewModel::buyWeapon,
                            onBuyArmor = arenaViewModel::buyArmor,
                            onBuyShield = arenaViewModel::buyShield,
                            onEquipWeapon = arenaViewModel::equipWeapon,
                            onEquipArmor = arenaViewModel::equipArmor,
                            onToggleShield = arenaViewModel::toggleShield,
                            onOpenSpellPrep = arenaViewModel::openSpellPrepSheet,
                            onCloseSpellPrep = arenaViewModel::closeSpellPrepSheet,
                            onSelectSpellPrepMode = arenaViewModel::setSpellPrepMode,
                            onSelectSpellPrepHero = arenaViewModel::selectSpellPrepHero,
                            onSaveSpells = arenaViewModel::prepareSpells,
                            onSaveMasteries = arenaViewModel::swapMasteriesOnLongRest,
                            onRecruitCompanion = arenaViewModel::recruitCompanion,
                            onDismissCompanion = arenaViewModel::dismissCompanion,
                            onToggleAutoAlly = arenaViewModel::toggleAutoAlly,
                        )

                        OdysseyScreen.COMBAT -> CombatScreen(
                            state = arenaState,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onOpenCodex = { arenaViewModel.setCodexVisible(true) },
                            onToggleCoach = arenaViewModel::toggleTurnCoach,
                            onSelectTarget = arenaViewModel::selectTarget,
                            onSelectAllyTarget = arenaViewModel::selectAllyTarget,
                            onSelectCleaveTarget = arenaViewModel::selectCleaveTarget,
                            onSelectCunningStrike = arenaViewModel::selectCunningStrike,
                            onSelectSpellSlotLevel = arenaViewModel::selectSpellSlotLevel,
                            onSelectTab = arenaViewModel::selectActionTab,
                            onToggleUnarmedStrip = arenaViewModel::toggleUnarmedStrip,
                            onSelectUnarmedMode = arenaViewModel::selectUnarmedMode,
                            onTogglePunchAndGrab = arenaViewModel::togglePunchAndGrab,
                            onSelectOpenHandTechnique = arenaViewModel::selectOpenHandTechnique,
                            onSetMonkFocusEnhanced = arenaViewModel::setMonkFocusEnhanced,
                            onToggleGiantAncestryOnHit = arenaViewModel::toggleGiantAncestryOnHit,
                            onToggleLayOnHandsStrip = arenaViewModel::toggleLayOnHandsStrip,
                            onSelectMetamagic = arenaViewModel::selectMetamagic,
                            onToggleWildShapeStrip = arenaViewModel::toggleWildShapeStrip,
                            onToggleBardicInspirationStrip = arenaViewModel::toggleBardicInspirationStrip,
                            onToggleFontOfMagicStrip = arenaViewModel::toggleFontOfMagicStrip,
                            onToggleLandsAidStrip = arenaViewModel::toggleLandsAidStrip,
                            onCommand = arenaViewModel::submitCommand,
                            onOpenGlossary = arenaViewModel::openGlossary,
                            onOpenDiceLog = { arenaViewModel.setDiceLogVisible(true) },
                        )

                        OdysseyScreen.BETWEEN_ROOMS -> BetweenRoomsScreen(
                            state = arenaState,
                            onShortRest = arenaViewModel::shortRestBetweenRooms,
                            onArcaneRecovery = arenaViewModel::useArcaneRecovery,
                            onProceed = arenaViewModel::proceedToNextRoom,
                        )

                        OdysseyScreen.DUNGEON_EVENT -> DungeonEventScreen(
                            state = arenaState,
                            onChooseOption = arenaViewModel::resolveDungeonEvent,
                            onContinue = arenaViewModel::proceedToNextRoom,
                        )

                        OdysseyScreen.FLOOR_CLEARED -> OutcomeScreen(
                            title = stringResource(R.string.arena_outcome_floor_cleared_title, arenaState.floorNumber),
                            subtitle = stringResource(R.string.arena_outcome_floor_cleared_body),
                            buttonLabel = stringResource(R.string.arena_outcome_return_camp),
                            isVictory = true,
                            lootSummary = arenaState.lastFloorLootSummary,
                            onContinue = arenaViewModel::returnToCampAfterFloorClear,
                        )

                        OdysseyScreen.DEFEAT -> OutcomeScreen(
                            title = if (arenaState.soloDeathRule == SoloDeathRule.IRONMAN_RAW) {
                                stringResource(R.string.arena_outcome_fallen_title)
                            } else {
                                stringResource(R.string.arena_outcome_retreat_title)
                            },
                            subtitle = if (arenaState.soloDeathRule == SoloDeathRule.IRONMAN_RAW) {
                                stringResource(R.string.arena_outcome_fallen_body, arenaState.floorNumber)
                            } else {
                                stringResource(R.string.arena_outcome_retreat_body)
                            },
                            buttonLabel = if (arenaState.soloDeathRule == SoloDeathRule.IRONMAN_RAW) {
                                stringResource(R.string.arena_outcome_new_run)
                            } else {
                                stringResource(R.string.arena_outcome_return_camp)
                            },
                            isVictory = false,
                            onContinue = arenaViewModel::returnToCampAfterRetreat,
                        )
                    }
                }
            }

            arenaState.activeGlossary?.let { entry ->
                GlossaryBottomSheet(entry = entry, onDismiss = arenaViewModel::closeGlossary)
            }

            if (arenaState.showCodexSheet) {
                CodexBottomSheet(
                    pack = arenaState.pack,
                    onDismiss = { arenaViewModel.setCodexVisible(false) },
                )
            }

            if (arenaState.showDiceLogSheet) {
                DiceLogBottomSheet(
                    journal = arenaState.journal,
                    onDismiss = { arenaViewModel.setDiceLogVisible(false) },
                )
            }

            if (arenaState.showCreditsDialog) {
                AlertDialog(
                    onDismissRequest = { arenaViewModel.setCreditsVisible(false) },
                    containerColor = colors.parchmentSurface,
                    title = { Text(stringResource(R.string.about_title), color = colors.brassGold) },
                    text = {
                        Text(
                            text = stringResource(R.string.about_identity, appVersionName) + "\n\n" +
                                stringResource(R.string.about_licenses) + "\n\n" +
                                arenaState.pack.manifest.attribution,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.parchmentText,
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { arenaViewModel.setCreditsVisible(false) }) {
                            Text(stringResource(R.string.common_close))
                        }
                    },
                )
            }
        }
    }
}
