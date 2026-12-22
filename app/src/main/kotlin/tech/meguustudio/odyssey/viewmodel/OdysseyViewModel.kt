package tech.meguustudio.odyssey.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import tech.meguustudio.odyssey.data.LocalSaveRepository
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.character.CharacterSheet
import tech.meguustudio.odyssey.engine.character.LevelUpChoices
import tech.meguustudio.odyssey.engine.character.TabletopCharacterRecord
import tech.meguustudio.odyssey.engine.combat.*
import tech.meguustudio.odyssey.engine.dice.D20TestKind
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.*
import tech.meguustudio.odyssey.engine.rules.*
import tech.meguustudio.odyssey.engine.save.SavedRunSnapshot
import kotlin.math.roundToInt

enum class OdysseyScreen {
    HERO_SELECT,
    CHARACTER_CREATOR,
    CAMP_HUB,
    COMBAT,
    BETWEEN_ROOMS,
    DUNGEON_EVENT,
    FLOOR_CLEARED,
    DEFEAT,
}

enum class ActionTab { ATTACK, MAGIC, TACTICS }

enum class HomeTab { DELVE, LIBRARY, HEROES }

enum class CampPrepMode { SPELLS, MASTERIES }

data class OdysseyUiState(
    val pack: ContentPack,
    val screen: OdysseyScreen = OdysseyScreen.HERO_SELECT,
    val saveSlots: Map<Int, SavedRunSnapshot?> = emptyMap(),
    val activeSlotId: Int = 1,
    val homeTab: HomeTab = HomeTab.DELVE,
    val difficulty: GameDifficulty = GameDifficulty.EXPLORER,
    val turnCoachEnabled: Boolean = true,
    val party: List<CharacterSheet> = emptyList(),
    val floorNumber: Int = 1,
    val roomNumber: Int = 1,
    val shortRestsUsedThisFloor: Int = 0,
    val currentTerrain: TerrainPresetDef? = null,
    val combatState: CombatState? = null,
    val selectedTargetId: String? = null,
    val selectedAllyTargetId: String? = null,
    val selectedCleaveTargetId: String? = null,
    val selectedCunningStrike: CunningStrikeOption = CunningStrikeOption.NONE,
    val selectedSpellSlotLevel: Int? = null,
    val selectedActionTab: ActionTab = ActionTab.ATTACK,
    val unarmedStripArmed: Boolean = false,
    val selectedUnarmedMode: UnarmedStrikeMode = UnarmedStrikeMode.DAMAGE,
    val punchAndGrabEnabled: Boolean = false,
    val selectedOpenHandTechnique: OpenHandTechnique = OpenHandTechnique.NONE,
    val monkFocusEnhanced: Boolean = false,
    val useGiantAncestryOnHit: Boolean = false,
    val layOnHandsStripArmed: Boolean = false,
    val selectedMetamagic: MetamagicOption? = null,
    val wildShapeStripArmed: Boolean = false,
    val bardicInspirationStripArmed: Boolean = false,
    val fontOfMagicStripArmed: Boolean = false,
    val landsAidStripArmed: Boolean = false,
    val journal: List<CombatEvent> = emptyList(),
    val activeDungeonEvent: DungeonEventDef? = null,
    val eventResolved: Boolean = false,
    val activeGlossary: GlossaryEntry? = null,
    val showCodexSheet: Boolean = false,
    val showDiceLogSheet: Boolean = false,
    val showShopSheet: Boolean = false,
    val shopHeroId: String? = null,
    val levelUpTargetHeroId: String? = null,
    val showSpellPrepSheet: Boolean = false,
    val spellPrepHeroId: String? = null,
    val spellPrepMode: CampPrepMode = CampPrepMode.SPELLS,
    val drawerHeroId: String? = null,
    val lastFloorLootSummary: List<String> = emptyList(),
    val showCreditsDialog: Boolean = false,
    val statusBanner: String? = null,
) {
    val soloDeathRule: SoloDeathRule get() = difficulty.soloDeathRule
    val leadHero: CharacterSheet? get() = party.firstOrNull()
    val latestRollEvent: CombatEvent? get() = journal.lastOrNull { it.roll != null || it.damageRoll != null }
    val anyHeroCanLevelUp: Boolean get() = party.any { it.canLevelUp() }
    val targetNewRunSlotId: Int
        get() = if (saveSlots[activeSlotId] == null) {
            activeSlotId
        } else {
            (1..LocalSaveRepository.SLOT_COUNT).firstOrNull { saveSlots[it] == null } ?: activeSlotId
        }
}

class OdysseyViewModel(
    private var pack: ContentPack,
    private val saveRepo: LocalSaveRepository,
    private val fixedSeed: Long? = null,
) : ViewModel() {

    private fun nextSeed(): Long = fixedSeed ?: System.currentTimeMillis()

    private var roller = DiceRoller(nextSeed())
    private var engine = ZoneCombatEngine(pack, roller)

    fun updatePack(newPack: ContentPack) {
        pack = newPack
        engine = ZoneCombatEngine(newPack, roller)
        _uiState.update { it.copy(pack = newPack) }
    }

    private val _uiState = MutableStateFlow(
        run {
            val slots = saveRepo.loadAllSlots()
            val firstOccupied = slots.entries.firstOrNull { it.value != null }?.key ?: 1
            OdysseyUiState(
                pack = pack,
                saveSlots = slots,
                activeSlotId = firstOccupied,
            )
        }
    )
    val uiState: StateFlow<OdysseyUiState> = _uiState.asStateFlow()

    fun selectHomeTab(tab: HomeTab) {
        _uiState.update { it.copy(homeTab = tab) }
    }

    fun selectSlot(slotId: Int) {
        if (slotId !in 1..LocalSaveRepository.SLOT_COUNT) return
        _uiState.update { it.copy(activeSlotId = slotId) }
    }

    fun deleteSlot(slotId: Int) {
        if (slotId !in 1..LocalSaveRepository.SLOT_COUNT) return
        saveRepo.deleteSlot(slotId)
        val refreshed = saveRepo.loadAllSlots()
        _uiState.update {
            it.copy(
                saveSlots = refreshed,
                activeSlotId = slotId,
                statusBanner = "Deleted Save Slot $slotId.",
            )
        }
    }

    fun setDifficulty(difficulty: GameDifficulty) {
        _uiState.update {
            it.copy(
                difficulty = difficulty,
                turnCoachEnabled = difficulty.defaultTurnCoachEnabled,
            )
        }
    }

    fun toggleTurnCoach() {
        _uiState.update { it.copy(turnCoachEnabled = !it.turnCoachEnabled) }
        persistCurrentRun()
    }

    fun openCharacterCreator() {
        _uiState.update { it.copy(screen = OdysseyScreen.CHARACTER_CREATOR, statusBanner = null) }
    }

    fun returnToHeroSelect() {
        persistCurrentRun()
        _uiState.update {
            it.copy(
                screen = OdysseyScreen.HERO_SELECT,
                homeTab = HomeTab.DELVE,
                saveSlots = saveRepo.loadAllSlots(),
                showShopSheet = false,
                showSpellPrepSheet = false,
                levelUpTargetHeroId = null,
                statusBanner = null,
            )
        }
    }

    fun resumeSlot(slotId: Int) {
        val snap = saveRepo.loadSlot(slotId) ?: _uiState.value.saveSlots[slotId] ?: return
        roller = DiceRoller(nextSeed())
        engine = ZoneCombatEngine(pack, roller)
        val restoredScreen = runCatching { OdysseyScreen.valueOf(snap.activeScreenName) }
            .getOrDefault(OdysseyScreen.CAMP_HUB)
            .let { sc ->
                if (sc == OdysseyScreen.COMBAT && snap.combatState == null) OdysseyScreen.CAMP_HUB
                else if (sc == OdysseyScreen.HERO_SELECT || sc == OdysseyScreen.CHARACTER_CREATOR) OdysseyScreen.CAMP_HUB
                else sc
            }
        val restoredTerrain = snap.activeTerrainId?.let { id -> pack.encounters.terrainPresets.find { it.id == id } }
        val restoredEvent = snap.activeDungeonEventId?.let { id -> pack.encounters.dungeonEvents.find { it.id == id } }
        val firstEnemy = snap.combatState?.enemies?.firstOrNull { it.isAlive }?.id
        val leadId = snap.party.firstOrNull()?.id

        _uiState.update {
            it.copy(
                screen = restoredScreen,
                activeSlotId = slotId,
                difficulty = snap.difficulty,
                turnCoachEnabled = snap.turnCoachEnabled,
                party = snap.party,
                floorNumber = snap.floorNumber,
                roomNumber = snap.roomNumber,
                shortRestsUsedThisFloor = snap.shortRestsUsedThisFloor,
                currentTerrain = restoredTerrain,
                combatState = snap.combatState,
                selectedTargetId = firstEnemy,
                selectedAllyTargetId = null,
                selectedCleaveTargetId = null,
                selectedCunningStrike = CunningStrikeOption.NONE,
                selectedSpellSlotLevel = null,
                unarmedStripArmed = false,
                selectedUnarmedMode = UnarmedStrikeMode.DAMAGE,
                punchAndGrabEnabled = false,
                selectedOpenHandTechnique = OpenHandTechnique.NONE,
                monkFocusEnhanced = false,
                useGiantAncestryOnHit = false,
                layOnHandsStripArmed = false,
                selectedMetamagic = null,
                wildShapeStripArmed = false,
                bardicInspirationStripArmed = false,
                fontOfMagicStripArmed = false,
                landsAidStripArmed = false,
                activeDungeonEvent = restoredEvent,
                eventResolved = snap.eventResolved,
                journal = snap.journalTail,
                shopHeroId = leadId,
                drawerHeroId = leadId,
                lastFloorLootSummary = emptyList(),
                statusBanner = "Resumed Slot $slotId · Floor ${snap.floorNumber}.",
            )
        }
        if (restoredScreen == OdysseyScreen.COMBAT && snap.combatState?.pendingPrompt == null) {
            advanceAiTurnsIfNeeded()
        }
    }

    private fun applyDifficultyHp(sheet: CharacterSheet, difficulty: GameDifficulty): CharacterSheet {
        if (difficulty.heroHpMultiplier == 1.0) return sheet
        val boosted = (sheet.maxHp * difficulty.heroHpMultiplier).roundToInt().coerceAtLeast(sheet.maxHp)
        val delta = boosted - sheet.maxHp
        return sheet.copy(maxHp = boosted, currentHp = sheet.currentHp + delta)
    }

    fun startNewRun(pregenId: String) {
        val raw = CharacterBuilder.fromPregen(pregenId, pack, instanceId = "hero_lead")
        launchRunWithHero(raw)
    }

    fun launchTestDriveHero(record: TabletopCharacterRecord): Boolean {
        if (!record.canTestDriveInArena) return false
        val isolated = record.toArenaTestDriveClone(
            cloneId = "hero_lead",
            resetResources = true,
            pack = pack,
        )
        launchRunWithHero(isolated)
        return true
    }

    fun startCustomRun(
        name: String,
        classId: String,
        speciesId: String,
        backgroundId: String,
        baseAbilities: Map<Ability, Int>,
        backgroundBonuses: Map<Ability, Int>,
        fightingStyleId: String?,
        speciesLineageId: String? = null,
        speciesSpellAbility: Ability? = null,
        startingPreparedSpellIds: Set<String>? = null,
        invocationChoices: Set<EldritchInvocation> = emptySet(),
        landTerrainChoice: LandTerrainType = LandTerrainType.ARID,
        primalOrderChoice: PrimalOrderChoice = PrimalOrderChoice.MAGICIAN,
    ) {
        val raw = CharacterBuilder.createCustom(
            name = name,
            classId = classId,
            speciesId = speciesId,
            backgroundId = backgroundId,
            baseAbilities = baseAbilities,
            backgroundBonuses = backgroundBonuses,
            pack = pack,
            fightingStyleId = fightingStyleId,
            instanceId = "hero_lead",
            speciesLineageId = speciesLineageId,
            speciesSpellAbility = speciesSpellAbility,
            startingPreparedSpellIds = startingPreparedSpellIds,
            invocationChoices = invocationChoices,
            landTerrainChoice = landTerrainChoice,
            primalOrderChoice = primalOrderChoice,
        )
        launchRunWithHero(raw)
    }

    fun rollRandomHero() {
        val classes = pack.arenaClasses.values.toList().ifEmpty { pack.classes.values.toList() }
        val speciesList = pack.species.values.toList()
        val backgrounds = pack.backgrounds.values.toList()
        if (classes.isEmpty() || speciesList.isEmpty() || backgrounds.isEmpty()) return

        val pickedClass = classes[roller.rollDie(classes.size) - 1]
        val pickedSpecies = speciesList[roller.rollDie(speciesList.size) - 1]
        val pickedBg = backgrounds[roller.rollDie(backgrounds.size) - 1]

        val lineageOptions = when (pickedSpecies.id) {
            "srd:species.dragonborn" -> listOf("brass", "gold", "red", "silver", "white", "black", "copper", "blue", "bronze", "green")
            "srd:species.elf" -> listOf("drow", "high_elf", "wood_elf")
            "srd:species.gnome" -> listOf("forest_gnome", "rock_gnome")
            "srd:species.goliath" -> listOf("CLOUDS_JAUNT", "FIRES_BURN", "FROSTS_CHILL", "HILLS_TUMBLE", "STONES_ENDURANCE", "STORMS_THUNDER")
            "srd:species.tiefling" -> listOf("abyssal", "chthonic", "infernal")
            else -> emptyList()
        }
        val pickedLineage = if (lineageOptions.isNotEmpty()) {
            lineageOptions[roller.rollDie(lineageOptions.size) - 1]
        } else {
            null
        }
        val spellAbility = if (pickedSpecies.id in setOf("srd:species.elf", "srd:species.gnome", "srd:species.tiefling")) {
            when (pickedClass.spellcastingAbility) {
                Ability.INT, Ability.WIS, Ability.CHA -> pickedClass.spellcastingAbility
                else -> listOf(Ability.INT, Ability.WIS, Ability.CHA)[roller.rollDie(3) - 1]
            }
        } else {
            null
        }

        val abilityOptions = pickedBg.abilityScoreOptions
        val primary = pickedClass.primaryAbilities.firstOrNull()
        val plusTwo = if (primary != null && primary in abilityOptions) {
            primary
        } else {
            abilityOptions[roller.rollDie(abilityOptions.size) - 1]
        }
        val remainingOptions = abilityOptions.filter { it != plusTwo }
        val plusOne = remainingOptions[roller.rollDie(remainingOptions.size) - 1]
        val bgBonuses = mapOf(plusTwo to 2, plusOne to 1)

        val rolledArray = CharacterBuilder.rollAbilityArray(roller)
        val baseAbilities = CharacterBuilder.recommendedAssignment(pickedClass.id, rolledArray)

        val fightingStyleId = if (pickedClass.id == "srd:class.fighter") {
            val styles = pack.feats.values.filter { it.category == "FIGHTING_STYLE" }
            if (styles.isNotEmpty()) styles[roller.rollDie(styles.size) - 1].id else "srd:feat.defense"
        } else {
            null
        }

        val startingSpells = if (pickedClass.spellcastingAbility != null) {
            val cantripLimit = pickedClass.cantripsKnownByLevel[1] ?: 0
            val lv1Limit = SrdMath.preparedSpellLimit(pickedClass.id, 1)
            val cantrips = pack.spells.values
                .filter { pickedClass.id in it.classes && it.level == 0 && it.combatSpec != null }
                .sortedBy { it.id }
            val lv1 = pack.spells.values
                .filter { pickedClass.id in it.classes && it.level == 1 && it.combatSpec != null && it.id != "srd:spell.hunters_mark" }
                .sortedBy { it.id }
            val pickedCantrips = cantrips.shuffled(java.util.Random(roller.rollDie(100_000).toLong())).take(cantripLimit)
            val pickedLv1 = lv1.shuffled(java.util.Random(roller.rollDie(100_000).toLong())).take(lv1Limit)
            (pickedCantrips + pickedLv1).map { it.id }.toSet()
        } else {
            null
        }

        val invocations = if (pickedClass.id == "srd:class.warlock") {
            val all = EldritchInvocation.entries
            setOf(all[roller.rollDie(all.size) - 1])
        } else {
            emptySet()
        }
        val primalOrder = if (pickedClass.id == "srd:class.druid") {
            PrimalOrderChoice.entries[roller.rollDie(PrimalOrderChoice.entries.size) - 1]
        } else {
            PrimalOrderChoice.MAGICIAN
        }
        val landTerrain = if (pickedClass.id == "srd:class.druid") {
            LandTerrainType.entries[roller.rollDie(LandTerrainType.entries.size) - 1]
        } else {
            LandTerrainType.ARID
        }
        val heroName = RANDOM_HERO_NAMES[roller.rollDie(RANDOM_HERO_NAMES.size) - 1]

        val raw = CharacterBuilder.createCustom(
            name = heroName,
            classId = pickedClass.id,
            speciesId = pickedSpecies.id,
            backgroundId = pickedBg.id,
            baseAbilities = baseAbilities,
            backgroundBonuses = bgBonuses,
            pack = pack,
            fightingStyleId = fightingStyleId,
            instanceId = "hero_lead",
            speciesLineageId = pickedLineage,
            speciesSpellAbility = spellAbility,
            startingPreparedSpellIds = startingSpells,
            invocationChoices = invocations,
            landTerrainChoice = landTerrain,
            primalOrderChoice = primalOrder,
        )
        launchRunWithHero(raw)
    }

    private fun launchRunWithHero(rawHero: CharacterSheet) {
        roller = DiceRoller(nextSeed())
        engine = ZoneCombatEngine(pack, roller)
        val st = _uiState.value
        val diff = st.difficulty
        val slotId = st.targetNewRunSlotId
        val hero = applyDifficultyHp(rawHero, diff)
        _uiState.update {
            it.copy(
                screen = OdysseyScreen.CAMP_HUB,
                activeSlotId = slotId,
                party = listOf(hero),
                floorNumber = 1,
                roomNumber = 1,
                shortRestsUsedThisFloor = 0,
                combatState = null,
                activeDungeonEvent = null,
                eventResolved = false,
                shopHeroId = hero.id,
                drawerHeroId = hero.id,
                levelUpTargetHeroId = null,
                showShopSheet = false,
                showSpellPrepSheet = false,
                lastFloorLootSummary = emptyList(),
                journal = listOf(
                    CombatEvent(
                        narrative = "${hero.name} enters camp on Slot $slotId (${diff.displayName}). Progress saves automatically.",
                        glossaryRefs = listOf("srd:glossary.d20_test", "srd:glossary.action_economy", "srd:glossary.zones"),
                    )
                ),
                statusBanner = null,
            )
        }
        persistCurrentRun()
    }

    fun recruitCompanion(pregenId: String) {
        val current = _uiState.value
        if (current.party.size >= 4) {
            setBanner("Party is full (max 4 adventurers).")
            return
        }
        val leadLevel = current.leadHero?.level ?: 1
        val leadXp = current.leadHero?.xp ?: 0
        val slug = pregenId.substringAfterLast('.')
        var suffix = 1
        while (current.party.any { it.id == "comp_${suffix}_$slug" }) {
            suffix++
        }
        var comp = CharacterBuilder.fromPregen(
            pregenId = pregenId,
            pack = pack,
            instanceId = "comp_${suffix}_$slug",
        ).copy(xp = leadXp)
        while (comp.level < leadLevel) {
            comp = comp.levelUp(pack)
        }
        comp = applyDifficultyHp(comp, current.difficulty)
        _uiState.update {
            it.copy(
                party = it.party + comp,
                statusBanner = "${comp.name} joined your party (${it.party.size + 1}/4).",
            )
        }
        persistCurrentRun()
    }

    fun dismissCompanion(companionId: String) {
        _uiState.update { state ->
            val filtered = state.party.filterNot { it.id == companionId && it.id != state.leadHero?.id }
            val fallbackId = filtered.firstOrNull()?.id
            state.copy(
                party = filtered,
                shopHeroId = if (state.shopHeroId == companionId) fallbackId else state.shopHeroId,
                drawerHeroId = if (state.drawerHeroId == companionId) fallbackId else state.drawerHeroId,
                spellPrepHeroId = if (state.spellPrepHeroId == companionId) fallbackId else state.spellPrepHeroId,
                statusBanner = "Companion returned to the tavern.",
            )
        }
        persistCurrentRun()
    }

    fun toggleAutoAlly(heroId: String, enabled: Boolean) {
        _uiState.update { state ->
            val leadId = state.leadHero?.id
            if (heroId == leadId) return@update state
            val updated = state.party.map { hero ->
                if (hero.id == heroId) hero.copy(autoAlly = enabled) else hero
            }
            val targetName = updated.find { it.id == heroId }?.name ?: "Companion"
            state.copy(
                party = updated,
                statusBanner = "$targetName set to ${if (enabled) "Auto" else "Manual"}.",
            )
        }
        persistCurrentRun()
    }

    fun longRestAtCamp() {
        _uiState.update { state ->
            val rested = state.party.map { it.longRest(pack) }
            state.copy(
                party = rested,
                shortRestsUsedThisFloor = 0,
                statusBanner = "Long Rest complete. HP, Hit Dice, and Spell Slots are restored.",
            )
        }
        persistCurrentRun()
    }

    fun openLevelUpModal(heroId: String? = null) {
        val st = _uiState.value
        val target = heroId?.let { id -> st.party.find { it.id == id && it.canLevelUp() } }
            ?: st.party.firstOrNull { it.canLevelUp() }
        if (target == null) {
            setBanner("No party member has enough XP to level up yet.")
            return
        }
        _uiState.update { it.copy(levelUpTargetHeroId = target.id) }
    }

    fun closeLevelUpModal() {
        _uiState.update { it.copy(levelUpTargetHeroId = null) }
    }

    fun levelUpHero(heroId: String, choices: LevelUpChoices) {
        val st = _uiState.value
        val hero = st.party.find { it.id == heroId } ?: return
        if (!hero.canLevelUp()) {
            setBanner("${hero.name} does not have enough XP to level up yet.")
            return
        }
        val extraHpScale = st.difficulty.heroHpMultiplier
        val result = runCatching {
            val beforeMax = hero.maxHp
            val upgraded = hero.levelUp(
                pack = pack,
                useFixedHp = choices.useFixedHp,
                roller = if (choices.useFixedHp) null else roller,
                chosenSubclassId = choices.chosenSubclassId,
                choices = choices,
            )
            if (extraHpScale > 1.0) {
                val rawGain = upgraded.maxHp - beforeMax
                val bonus = ((rawGain * extraHpScale).roundToInt() - rawGain).coerceAtLeast(0)
                upgraded.copy(maxHp = upgraded.maxHp + bonus, currentHp = upgraded.currentHp + bonus)
            } else {
                upgraded
            }
        }
        val leveled = result.getOrElse { err ->
            setBanner(err.message ?: "Level-up validation failed.")
            return
        }

        val updatedParty = st.party.map { if (it.id == heroId) leveled else it }
        val nextReady = updatedParty.firstOrNull { it.canLevelUp() }?.id
        val subName = leveled.subclassId?.let { sid ->
            pack.classes[leveled.classId]?.subclasses?.find { it.id == sid }?.name
        }
        val subNote = if (leveled.level == 3 && subName != null) " ($subName)" else ""

        _uiState.update {
            it.copy(
                party = updatedParty,
                levelUpTargetHeroId = nextReady,
                statusBanner = "${leveled.name} reached Level ${leveled.level}$subNote.",
            )
        }
        persistCurrentRun()
    }

    fun openSpellPrepSheet(mode: CampPrepMode, heroId: String? = null) {
        val st = _uiState.value
        val resolvedId = heroId ?: when (mode) {
            CampPrepMode.SPELLS -> st.party.firstOrNull { SrdMath.preparedSpellLimit(it.classId, it.level) > 0 }?.id
            CampPrepMode.MASTERIES -> st.party.firstOrNull {
                (pack.classes[it.classId]?.weaponMasteryCountByLevel?.get(it.level) ?: 0) > 0
            }?.id
        } ?: st.leadHero?.id
        _uiState.update {
            it.copy(
                showSpellPrepSheet = true,
                spellPrepMode = mode,
                spellPrepHeroId = resolvedId,
            )
        }
    }

    fun closeSpellPrepSheet() {
        _uiState.update { it.copy(showSpellPrepSheet = false) }
    }

    fun selectSpellPrepHero(heroId: String) {
        _uiState.update { it.copy(spellPrepHeroId = heroId) }
    }

    fun setSpellPrepMode(mode: CampPrepMode) {
        _uiState.update { it.copy(spellPrepMode = mode) }
    }

    fun prepareSpells(heroId: String, newPreparedIds: Set<String>) {
        val st = _uiState.value
        val hero = st.party.find { it.id == heroId } ?: return
        val updated = runCatching { hero.prepareSpells(newPreparedIds, pack) }.getOrElse { err ->
            setBanner(err.message ?: "Unable to prepare spells.")
            return
        }
        _uiState.update { state ->
            state.copy(
                party = state.party.map { if (it.id == heroId) updated else it },
                showSpellPrepSheet = false,
                statusBanner = "${updated.name} updated prepared spells.",
            )
        }
        persistCurrentRun()
    }

    fun swapMasteriesOnLongRest(heroId: String, newMasteryWeaponIds: Set<String>) {
        val st = _uiState.value
        val hero = st.party.find { it.id == heroId } ?: return
        val cls = pack.classes.getValue(hero.classId)
        val maxMasteries = cls.weaponMasteryCountByLevel[hero.level] ?: 0
        if (maxMasteries <= 0) {
            setBanner("${hero.name} does not have Weapon Mastery.")
            return
        }
        if (newMasteryWeaponIds.size > maxMasteries) {
            setBanner("Select up to $maxMasteries Weapon Masteries.")
            return
        }
        val updated = hero.longRest(pack, newMasteryWeaponIds = newMasteryWeaponIds)
        _uiState.update { state ->
            state.copy(
                party = state.party.map { if (it.id == heroId) updated else it },
                shortRestsUsedThisFloor = 0,
                showSpellPrepSheet = false,
                statusBanner = "${updated.name} completed a Long Rest and swapped Weapon Masteries.",
            )
        }
        persistCurrentRun()
    }

    fun selectShopHero(heroId: String) {
        _uiState.update { it.copy(shopHeroId = heroId) }
    }

    fun buyConsumable(itemId: String, targetHeroId: String? = null) {
        val item = pack.consumables[itemId] ?: return
        val cost = item.costGp.toInt().coerceAtLeast(1)
        val st = _uiState.value
        val lead = st.leadHero ?: return
        val recipientId = targetHeroId ?: st.shopHeroId ?: lead.id
        if (lead.goldGp < cost) {
            setBanner("Not enough gold. Needs $cost GP.")
            return
        }
        val updatedParty = st.party.map { hero ->
            var next = hero
            if (hero.id == lead.id) {
                next = next.copy(goldGp = next.goldGp - cost)
            }
            if (hero.id == recipientId) {
                next = next.copy(inventory = next.inventory + (itemId to ((next.inventory[itemId] ?: 0) + 1)))
            }
            next
        }
        val recipientName = updatedParty.find { it.id == recipientId }?.name ?: lead.name
        _uiState.update {
            it.copy(
                party = updatedParty,
                statusBanner = "Purchased ${item.name} for $recipientName ($cost GP).",
            )
        }
        persistCurrentRun()
    }

    fun buyWeapon(weaponId: String, targetHeroId: String? = null) {
        val weapon = pack.weapons[weaponId] ?: return
        val cost = weapon.costGp.toInt().coerceAtLeast(1)
        val st = _uiState.value
        val lead = st.leadHero ?: return
        val recipientId = targetHeroId ?: st.shopHeroId ?: lead.id
        val recipient = st.party.find { it.id == recipientId } ?: lead
        if (weaponId in recipient.effectiveOwnedWeaponIds()) {
            setBanner("${recipient.name} already owns ${weapon.name}.")
            return
        }
        if (lead.goldGp < cost) {
            setBanner("Not enough gold. Needs $cost GP.")
            return
        }
        val updatedParty = st.party.map { hero ->
            var next = hero
            if (hero.id == lead.id) {
                next = next.copy(goldGp = next.goldGp - cost)
            }
            if (hero.id == recipientId) {
                val newOwned = next.effectiveOwnedWeaponIds() + weaponId
                next = if (next.mainWeaponId == null) {
                    next.copy(ownedWeaponIds = newOwned, mainWeaponId = weaponId)
                } else {
                    next.copy(ownedWeaponIds = newOwned)
                }
            }
            next
        }
        _uiState.update {
            it.copy(
                party = updatedParty,
                statusBanner = "Purchased ${weapon.name} for ${recipient.name} ($cost GP).",
            )
        }
        persistCurrentRun()
    }

    fun buyArmor(armorId: String, targetHeroId: String? = null) {
        val armor = pack.armor[armorId] ?: return
        if (armor.category == ArmorCategory.SHIELD) {
            buyShield(targetHeroId)
            return
        }
        val cost = armor.costGp.toInt().coerceAtLeast(1)
        val st = _uiState.value
        val lead = st.leadHero ?: return
        val recipientId = targetHeroId ?: st.shopHeroId ?: lead.id
        val recipient = st.party.find { it.id == recipientId } ?: lead
        if (armorId in recipient.effectiveOwnedArmorIds()) {
            setBanner("${recipient.name} already owns ${armor.name}.")
            return
        }
        if (lead.goldGp < cost) {
            setBanner("Not enough gold. Needs $cost GP.")
            return
        }
        val updatedParty = st.party.map { hero ->
            var next = hero
            if (hero.id == lead.id) {
                next = next.copy(goldGp = next.goldGp - cost)
            }
            if (hero.id == recipientId) {
                val newOwned = next.effectiveOwnedArmorIds() + armorId
                next = if (next.equippedArmorId == null) {
                    next.copy(ownedArmorIds = newOwned, equippedArmorId = armorId)
                } else {
                    next.copy(ownedArmorIds = newOwned)
                }
            }
            next
        }
        _uiState.update {
            it.copy(
                party = updatedParty,
                statusBanner = "Purchased ${armor.name} for ${recipient.name} ($cost GP).",
            )
        }
        persistCurrentRun()
    }

    fun buyShield(targetHeroId: String? = null) {
        val shield = pack.armor["srd:armor.shield"] ?: return
        val cost = shield.costGp.toInt().coerceAtLeast(1)
        val st = _uiState.value
        val lead = st.leadHero ?: return
        val recipientId = targetHeroId ?: st.shopHeroId ?: lead.id
        val recipient = st.party.find { it.id == recipientId } ?: lead
        if (recipient.effectiveOwnsShield()) {
            setBanner("${recipient.name} already owns a Shield.")
            return
        }
        if (lead.goldGp < cost) {
            setBanner("Not enough gold. Needs $cost GP.")
            return
        }
        val updatedParty = st.party.map { hero ->
            var next = hero
            if (hero.id == lead.id) {
                next = next.copy(goldGp = next.goldGp - cost)
            }
            if (hero.id == recipientId) {
                next = next.copy(ownsShield = true)
            }
            next
        }
        _uiState.update {
            it.copy(
                party = updatedParty,
                statusBanner = "Purchased Shield for ${recipient.name} ($cost GP).",
            )
        }
        persistCurrentRun()
    }

    fun equipWeapon(heroId: String, weaponId: String, offhand: Boolean = false) {
        val st = _uiState.value
        val hero = st.party.find { it.id == heroId } ?: return
        val updated = runCatching { hero.equipWeapon(weaponId, offhand, pack) }.getOrElse { err ->
            setBanner(err.message ?: "Unable to equip weapon.")
            return
        }
        val weaponName = pack.weapons[weaponId]?.name ?: weaponId
        _uiState.update { state ->
            state.copy(
                party = state.party.map { if (it.id == heroId) updated else it },
                statusBanner = "${updated.name} equipped $weaponName (${if (offhand) "Offhand" else "Main Hand"}).",
            )
        }
        persistCurrentRun()
    }

    fun equipArmor(heroId: String, armorId: String?) {
        val st = _uiState.value
        val hero = st.party.find { it.id == heroId } ?: return
        val updated = runCatching { hero.equipArmor(armorId, pack) }.getOrElse { err ->
            setBanner(err.message ?: "Unable to change armor.")
            return
        }
        val armorName = armorId?.let { pack.armor[it]?.name } ?: "Unarmored"
        _uiState.update { state ->
            state.copy(
                party = state.party.map { if (it.id == heroId) updated else it },
                statusBanner = "${updated.name} equipped $armorName (AC ${updated.armorClass(pack)}).",
            )
        }
        persistCurrentRun()
    }

    fun toggleShield(heroId: String, equip: Boolean) {
        val st = _uiState.value
        val hero = st.party.find { it.id == heroId } ?: return
        val updated = runCatching { hero.toggleShield(equip, pack) }.getOrElse { err ->
            setBanner(err.message ?: "Unable to toggle shield.")
            return
        }
        _uiState.update { state ->
            state.copy(
                party = state.party.map { if (it.id == heroId) updated else it },
                statusBanner = "${updated.name} ${if (equip) "equipped" else "unequipped"} Shield (AC ${updated.armorClass(pack)}).",
            )
        }
        persistCurrentRun()
    }

    fun selectDrawerHero(heroId: String) {
        _uiState.update { it.copy(drawerHeroId = heroId) }
    }

    fun descendToFloor() {
        _uiState.update {
            it.copy(
                roomNumber = 1,
                shortRestsUsedThisFloor = 0,
                lastFloorLootSummary = emptyList(),
                statusBanner = null,
            )
        }
        startCombatRoom(EncounterDifficulty.LOW)
    }

    fun proceedToNextRoom() {
        val st = _uiState.value
        val nextRoom = st.roomNumber + 1
        _uiState.update { it.copy(roomNumber = nextRoom, statusBanner = null) }

        when (nextRoom) {
            2 -> {
                val events = pack.encounters.dungeonEvents
                if (st.floorNumber % 2 == 1 && events.isNotEmpty()) {
                    val chosen = events[(st.floorNumber / 2) % events.size]
                    _uiState.update {
                        it.copy(
                            screen = OdysseyScreen.DUNGEON_EVENT,
                            activeDungeonEvent = chosen,
                            eventResolved = false,
                            journal = it.journal + CombatEvent("Floor ${st.floorNumber} · Room 2: ${chosen.title}. ${chosen.promptText}"),
                        )
                    }
                    persistCurrentRun()
                } else {
                    startCombatRoom(EncounterDifficulty.MODERATE)
                }
            }
            3 -> startCombatRoom(EncounterDifficulty.HIGH)
            else -> returnToCampAfterFloorClear()
        }
    }

    fun resolveDungeonEvent(option: DungeonEventOptionDef) {
        val st = _uiState.value
        val lead = st.leadHero ?: return
        if (st.eventResolved) return

        val roll = roller.rollD20Test(
            label = "${lead.name} ${option.skill.displayName()}",
            kind = D20TestKind.ABILITY_CHECK,
            modifier = lead.skillBonus(option.skill),
            targetNumber = option.dc,
            exhaustionLevel = lead.exhaustionLevel,
            halflingLuck = lead.speciesId == "srd:species.halfling",
        )

        var updatedLead = lead
        val eventLog: CombatEvent
        if (roll.isSuccess) {
            val rewardItemId = option.successItemId
            var inv = updatedLead.inventory
            var ownedWeapons = updatedLead.ownedWeaponIds
            if (rewardItemId != null) {
                when {
                    rewardItemId in pack.consumables -> {
                        inv = inv + (rewardItemId to ((inv[rewardItemId] ?: 0) + 1))
                    }
                    rewardItemId in pack.weapons -> {
                        ownedWeapons = updatedLead.effectiveOwnedWeaponIds() + rewardItemId
                    }
                }
            }
            updatedLead = updatedLead.copy(
                goldGp = updatedLead.goldGp + option.successGold,
                xp = updatedLead.xp + option.successXp,
                inventory = inv,
                ownedWeaponIds = ownedWeapons,
                heroicInspiration = updatedLead.heroicInspiration || option.grantsHeroicInspiration,
            )
            val bonusParts = buildList {
                if (option.successGold > 0) add("+${option.successGold} GP")
                if (option.successXp > 0) add("+${option.successXp} XP")
                if (rewardItemId != null) {
                    val itemName = pack.consumables[rewardItemId]?.name
                        ?: pack.weapons[rewardItemId]?.name
                        ?: rewardItemId
                    add("+$itemName")
                }
                if (option.grantsHeroicInspiration) add("+Heroic Inspiration")
            }.joinToString(", ")
            eventLog = CombatEvent(
                narrative = "Success. ${lead.name} overcomes the challenge ($bonusParts).",
                roll = roll,
                glossaryRefs = listOf("srd:glossary.d20_test"),
                tone = CombatEventTone.CRIT_MOMENT,
            )
        } else {
            val dmgRoll = option.failureDamageDice?.let { roller.rollExpression(it) }
            val dmg = dmgRoll?.total ?: 0
            val newHp = (updatedLead.currentHp - dmg).coerceAtLeast(1)
            updatedLead = updatedLead.copy(currentHp = newHp)
            eventLog = CombatEvent(
                narrative = "Failed. A trap springs and ${lead.name} takes $dmg ${(option.failureDamageType ?: DamageType.BLUDGEONING).displayName()} damage ($newHp/${updatedLead.maxHp} HP).",
                roll = roll,
                damageRoll = dmgRoll,
                glossaryRefs = listOf("srd:glossary.d20_test"),
                tone = CombatEventTone.THREAT,
            )
        }

        _uiState.update {
            it.copy(
                party = listOf(updatedLead) + it.party.drop(1),
                eventResolved = true,
                journal = it.journal + eventLog,
            )
        }
        persistCurrentRun()
    }

    fun shortRestBetweenRooms(
        hitDiceByHeroId: Map<String, Int> = emptyMap(),
        hunterPreyByHeroId: Map<String, HunterPreyChoice> = emptyMap(),
    ) {
        val st = _uiState.value
        if (st.shortRestsUsedThisFloor >= 2) {
            setBanner("Maximum 2 Short Rests per floor reached.")
            return
        }
        var totalDiceSpent = 0
        var totalHealed = 0
        val rested = st.party.map { hero ->
            val requested = hitDiceByHeroId[hero.id]
                ?: if (hero.currentHp < hero.maxHp && hero.hitDiceRemaining > 0) 1 else 0
            val spend = requested.coerceIn(0, hero.hitDiceRemaining)
            totalDiceSpent += spend
            val after = hero.shortRest(
                hitDiceToSpend = spend,
                roller = roller,
                pack = pack,
                newHunterPreyChoice = hunterPreyByHeroId[hero.id],
            )
            totalHealed += (after.currentHp - hero.currentHp).coerceAtLeast(0)
            after
        }
        val healDetail = if (totalDiceSpent > 0) {
            "spent $totalDiceSpent Hit ${if (totalDiceSpent == 1) "Die" else "Dice"} (+$totalHealed HP)"
        } else {
            "short-rest features refreshed"
        }
        _uiState.update {
            it.copy(
                party = rested,
                shortRestsUsedThisFloor = it.shortRestsUsedThisFloor + 1,
                journal = it.journal + CombatEvent(
                    narrative = "Short Rest complete: $healDetail.",
                    glossaryRefs = listOf("srd:glossary.short_rest", "srd:glossary.hit_dice"),
                    tone = CombatEventTone.RECOVERY,
                ),
                statusBanner = "Short Rest complete (${it.shortRestsUsedThisFloor + 1}/2 used this floor): $healDetail.",
            )
        }
        persistCurrentRun()
    }

    fun useArcaneRecovery(heroId: String, slotLevelsToRecover: List<Int>) {
        val st = _uiState.value
        val hero = st.party.find { it.id == heroId } ?: return
        val updated = runCatching { hero.arcaneRecovery(slotLevelsToRecover, pack) }.getOrElse { err ->
            setBanner(err.message ?: "Unable to use Arcane Recovery.")
            return
        }
        val summary = slotLevelsToRecover.sorted().joinToString(", ") { "Lv$it" }
        _uiState.update { state ->
            state.copy(
                party = state.party.map { if (it.id == heroId) updated else it },
                journal = state.journal + CombatEvent(
                    narrative = "${updated.name} uses Arcane Recovery to restore spell slots ($summary).",
                    glossaryRefs = listOf("srd:glossary.short_rest", "srd:glossary.spell_slot"),
                    tone = CombatEventTone.RECOVERY,
                ),
                statusBanner = "${updated.name} recovered spell slots ($summary) via Arcane Recovery.",
            )
        }
        persistCurrentRun()
    }

    private fun startCombatRoom(difficulty: EncounterDifficulty) {
        val st = _uiState.value
        val leadLevel = st.leadHero?.level ?: 1
        val generated = EncounterGenerator.generate(
            partyLevel = leadLevel,
            partySize = st.party.size,
            difficulty = difficulty,
            pack = pack,
            roller = roller,
            budgetMultiplier = st.difficulty.encounterBudgetMultiplier,
        )
        val started = engine.startCombat(
            party = st.party,
            monsterIds = generated.monsterIds,
            terrainPreset = generated.terrainPreset,
            soloDeathRule = st.soloDeathRule,
        )

        val introEvent = CombatEvent(
            narrative = "Floor ${st.floorNumber} · Room ${st.roomNumber}: ${generated.terrainPreset.name}. ${generated.terrainPreset.flavorText}",
            glossaryRefs = listOf("srd:glossary.zones", "srd:glossary.initiative"),
        )

        val firstEnemyId = started.state.enemies.firstOrNull { it.isAlive }?.id
        _uiState.update {
            it.copy(
                screen = OdysseyScreen.COMBAT,
                currentTerrain = generated.terrainPreset,
                combatState = started.state,
                selectedTargetId = firstEnemyId,
                selectedAllyTargetId = null,
                selectedCleaveTargetId = null,
                selectedCunningStrike = CunningStrikeOption.NONE,
                selectedSpellSlotLevel = null,
                selectedActionTab = ActionTab.ATTACK,
                unarmedStripArmed = false,
                selectedUnarmedMode = UnarmedStrikeMode.DAMAGE,
                punchAndGrabEnabled = false,
                selectedOpenHandTechnique = OpenHandTechnique.NONE,
                monkFocusEnhanced = false,
                useGiantAncestryOnHit = false,
                layOnHandsStripArmed = false,
                selectedMetamagic = null,
                wildShapeStripArmed = false,
                bardicInspirationStripArmed = false,
                fontOfMagicStripArmed = false,
                landsAidStripArmed = false,
                journal = it.journal + introEvent + started.events,
                statusBanner = null,
            )
        }
        advanceAiTurnsIfNeeded()
        if (_uiState.value.screen == OdysseyScreen.COMBAT) {
            persistCurrentRun()
        }
    }

    fun selectTarget(enemyId: String) {
        _uiState.update {
            it.copy(
                selectedTargetId = enemyId,
                selectedCleaveTargetId = if (it.selectedCleaveTargetId == enemyId) null else it.selectedCleaveTargetId,
            )
        }
    }

    fun selectAllyTarget(heroId: String) {
        _uiState.update { it.copy(selectedAllyTargetId = heroId) }
    }

    fun selectCleaveTarget(enemyId: String?) {
        _uiState.update { it.copy(selectedCleaveTargetId = enemyId) }
    }

    fun selectCunningStrike(option: CunningStrikeOption) {
        _uiState.update { it.copy(selectedCunningStrike = option) }
    }

    fun selectSpellSlotLevel(slotLevel: Int?) {
        _uiState.update { it.copy(selectedSpellSlotLevel = slotLevel) }
    }

    fun selectActionTab(tab: ActionTab) {
        _uiState.update {
            it.copy(
                selectedActionTab = tab,
                unarmedStripArmed = if (tab == ActionTab.ATTACK) it.unarmedStripArmed else false,
                layOnHandsStripArmed = if (tab == ActionTab.TACTICS) it.layOnHandsStripArmed else false,
                wildShapeStripArmed = if (tab == ActionTab.TACTICS) it.wildShapeStripArmed else false,
                bardicInspirationStripArmed = if (tab == ActionTab.TACTICS) it.bardicInspirationStripArmed else false,
                fontOfMagicStripArmed = if (tab == ActionTab.TACTICS) it.fontOfMagicStripArmed else false,
                landsAidStripArmed = if (tab == ActionTab.TACTICS) it.landsAidStripArmed else false,
            )
        }
    }

    fun selectMetamagic(option: MetamagicOption?) {
        _uiState.update {
            it.copy(selectedMetamagic = if (it.selectedMetamagic == option) null else option)
        }
    }

    fun toggleWildShapeStrip() {
        _uiState.update {
            it.copy(
                wildShapeStripArmed = !it.wildShapeStripArmed,
                layOnHandsStripArmed = false,
                bardicInspirationStripArmed = false,
                fontOfMagicStripArmed = false,
                landsAidStripArmed = false,
            )
        }
    }

    fun toggleBardicInspirationStrip() {
        _uiState.update {
            it.copy(
                bardicInspirationStripArmed = !it.bardicInspirationStripArmed,
                layOnHandsStripArmed = false,
                wildShapeStripArmed = false,
                fontOfMagicStripArmed = false,
                landsAidStripArmed = false,
            )
        }
    }

    fun toggleFontOfMagicStrip() {
        _uiState.update {
            it.copy(
                fontOfMagicStripArmed = !it.fontOfMagicStripArmed,
                layOnHandsStripArmed = false,
                wildShapeStripArmed = false,
                bardicInspirationStripArmed = false,
                landsAidStripArmed = false,
            )
        }
    }

    fun toggleLandsAidStrip() {
        _uiState.update {
            it.copy(
                landsAidStripArmed = !it.landsAidStripArmed,
                layOnHandsStripArmed = false,
                wildShapeStripArmed = false,
                bardicInspirationStripArmed = false,
                fontOfMagicStripArmed = false,
            )
        }
    }

    fun toggleUnarmedStrip() {
        _uiState.update { it.copy(unarmedStripArmed = !it.unarmedStripArmed) }
    }

    fun selectUnarmedMode(mode: UnarmedStrikeMode) {
        _uiState.update { it.copy(selectedUnarmedMode = mode) }
    }

    fun togglePunchAndGrab() {
        _uiState.update { it.copy(punchAndGrabEnabled = !it.punchAndGrabEnabled) }
    }

    fun selectOpenHandTechnique(technique: OpenHandTechnique) {
        _uiState.update { it.copy(selectedOpenHandTechnique = technique) }
    }

    fun setMonkFocusEnhanced(enhanced: Boolean) {
        _uiState.update { it.copy(monkFocusEnhanced = enhanced) }
    }

    fun toggleGiantAncestryOnHit() {
        _uiState.update { it.copy(useGiantAncestryOnHit = !it.useGiantAncestryOnHit) }
    }

    fun toggleLayOnHandsStrip() {
        _uiState.update {
            it.copy(
                layOnHandsStripArmed = !it.layOnHandsStripArmed,
                wildShapeStripArmed = false,
                bardicInspirationStripArmed = false,
                fontOfMagicStripArmed = false,
                landsAidStripArmed = false,
            )
        }
    }

    fun submitCommand(command: CombatCommand) {
        val st = _uiState.value
        val combat = st.combatState ?: return
        val res = engine.execute(combat, command)
        val rejected = res.rejectedReason
        if (rejected != null) {
            setBanner(rejected)
            return
        }
        applyCombatResolution(res)
    }

    private fun applyCombatResolution(res: ResolutionResult) {
        val prevState = _uiState.value
        val prevActorId = prevState.combatState?.activeActorId
        val nextCombat = res.state
        val currentTarget = prevState.selectedTargetId
        val validTarget = if (currentTarget != null && nextCombat.combatants[currentTarget]?.isAlive == true) {
            currentTarget
        } else {
            nextCombat.enemies.firstOrNull { it.isAlive }?.id
        }
        val actorChanged = nextCombat.activeActorId != prevActorId
        val validCleave = if (actorChanged) {
            null
        } else {
            prevState.selectedCleaveTargetId?.takeIf { cid ->
                cid != validTarget &&
                    nextCombat.combatants[cid]?.isAlive == true &&
                    nextCombat.combatants[cid]?.zone == Zone.ENGAGED
            }
        }
        val validAlly = prevState.selectedAllyTargetId?.takeIf { it in nextCombat.combatants }
        val validCunning = if (actorChanged || nextCombat.activeActor.economy.sneakAttackUsedThisTurn) {
            CunningStrikeOption.NONE
        } else {
            prevState.selectedCunningStrike
        }
        val validSlot = if (actorChanged) {
            null
        } else {
            prevState.selectedSpellSlotLevel?.takeIf { lvl ->
                lvl == 0 || (nextCombat.activeActor.sheet?.spellSlotsRemaining?.get(lvl) ?: 0) > 0
            }
        }
        val nextActorSheet = nextCombat.activeActor.sheet
        val nextHasSpells = nextActorSheet != null && (
            nextActorSheet.preparedSpellIds.isNotEmpty() || nextActorSheet.innateSpeciesSpellIds().isNotEmpty()
            )
        val validTab = if (prevState.selectedActionTab == ActionTab.MAGIC && !nextHasSpells) {
            ActionTab.ATTACK
        } else {
            prevState.selectedActionTab
        }

        _uiState.update {
            it.copy(
                combatState = nextCombat,
                selectedTargetId = validTarget,
                selectedAllyTargetId = validAlly,
                selectedCleaveTargetId = validCleave,
                selectedCunningStrike = validCunning,
                selectedSpellSlotLevel = validSlot,
                selectedActionTab = validTab,
                unarmedStripArmed = if (actorChanged) false else it.unarmedStripArmed,
                selectedUnarmedMode = if (actorChanged) UnarmedStrikeMode.DAMAGE else it.selectedUnarmedMode,
                punchAndGrabEnabled = if (actorChanged) false else it.punchAndGrabEnabled,
                selectedOpenHandTechnique = if (actorChanged) OpenHandTechnique.NONE else it.selectedOpenHandTechnique,
                monkFocusEnhanced = if (actorChanged) false else it.monkFocusEnhanced,
                useGiantAncestryOnHit = if (actorChanged || (nextActorSheet?.speciesTraitUsesRemaining ?: 0) <= 0) false else it.useGiantAncestryOnHit,
                layOnHandsStripArmed = if (actorChanged) false else it.layOnHandsStripArmed,
                selectedMetamagic = if (actorChanged || nextActorSheet == null || (it.selectedMetamagic != null && nextActorSheet.sorceryPointsRemaining < it.selectedMetamagic.sorceryPointCost)) null else it.selectedMetamagic,
                wildShapeStripArmed = if (actorChanged || nextCombat.activeActor.activeWildShapeBeastId != null) false else it.wildShapeStripArmed,
                bardicInspirationStripArmed = if (actorChanged || (nextActorSheet?.bardicInspirationRemaining ?: 0) <= 0) false else it.bardicInspirationStripArmed,
                fontOfMagicStripArmed = if (actorChanged) false else it.fontOfMagicStripArmed,
                landsAidStripArmed = if (actorChanged || (nextActorSheet?.wildShapeUsesRemaining ?: 0) <= 0) false else it.landsAidStripArmed,
                journal = it.journal + res.events,
                statusBanner = null,
            )
        }

        when (nextCombat.status) {
            CombatStatus.VICTORY -> handleCombatVictory(nextCombat)
            CombatStatus.DEFEAT_RETREAT, CombatStatus.DEFEAT_IRONMAN -> handleCombatDefeat(nextCombat)
            CombatStatus.ACTIVE -> {
                if (nextCombat.pendingPrompt == null) {
                    advanceAiTurnsIfNeeded()
                }
                if (_uiState.value.screen == OdysseyScreen.COMBAT) {
                    persistCurrentRun()
                }
            }
        }
    }

    private fun advanceAiTurnsIfNeeded() {
        var safety = 0
        while (safety < 24) {
            safety++
            val combat = _uiState.value.combatState ?: return
            if (combat.status != CombatStatus.ACTIVE || combat.pendingPrompt != null) return
            val actor = combat.activeActor
            if (actor.faction == Faction.PARTY && !actor.autoAlly) return

            val res = if (actor.faction == Faction.PARTY) {
                engine.executeAllyTurn(combat)
            } else {
                engine.executeEnemyTurn(combat)
            }
            if (res.rejectedReason != null && res.state == combat) return

            val next = res.state
            val currentTarget = _uiState.value.selectedTargetId
            val validTarget = if (currentTarget != null && next.combatants[currentTarget]?.isAlive == true) {
                currentTarget
            } else {
                next.enemies.firstOrNull { it.isAlive }?.id
            }
            _uiState.update {
                it.copy(
                    combatState = next,
                    selectedTargetId = validTarget,
                    selectedCleaveTargetId = null,
                    selectedCunningStrike = CunningStrikeOption.NONE,
                    selectedSpellSlotLevel = null,
                    journal = it.journal + res.events,
                )
            }
            when (next.status) {
                CombatStatus.VICTORY -> {
                    handleCombatVictory(next)
                    return
                }
                CombatStatus.DEFEAT_RETREAT, CombatStatus.DEFEAT_IRONMAN -> {
                    handleCombatDefeat(next)
                    return
                }
                CombatStatus.ACTIVE -> {
                    if (next.pendingPrompt != null) return
                }
            }
        }
    }

    private fun handleCombatVictory(combat: CombatState) {
        val st = _uiState.value
        val xpPerHero = (combat.totalXpEarned / st.party.size.coerceAtLeast(1)).coerceAtLeast(25)
        val goldDrop = (15 + st.floorNumber * 10 + roller.rollDie(12))

        val isFloorClear = st.roomNumber >= 3
        val lootSummary = mutableListOf<String>()
        var bonusLootGold = 0
        var droppedEntry: LootEntryDef? = null

        if (isFloorClear) {
            val table = pack.encounters.lootTables
                .filter { st.floorNumber in it.minFloor..it.maxFloor }
                .lastOrNull()
                ?: pack.encounters.lootTables.firstOrNull()
            if (table != null) {
                val rolledGold = roller.rollExpression(table.goldDice).total
                bonusLootGold = table.guaranteedGold + rolledGold
                lootSummary += "Floor Chest Gold: +$bonusLootGold GP"
                val totalWeight = table.entries.sumOf { it.weight.coerceAtLeast(1) }
                if (totalWeight > 0) {
                    var rollPick = roller.rollDie(totalWeight)
                    for (entry in table.entries) {
                        rollPick -= entry.weight.coerceAtLeast(1)
                        if (rollPick <= 0) {
                            droppedEntry = entry
                            break
                        }
                    }
                }
            }
        }

        val syncedParty = st.party.mapIndexed { idx, oldSheet ->
            val c = combat.combatants[oldSheet.id]
            val synced = c?.sheet ?: oldSheet
            var updated = synced.copy(
                currentHp = (c?.currentHp ?: synced.currentHp).coerceAtLeast(1),
                tempHp = c?.tempHp ?: 0,
                xp = synced.xp + xpPerHero,
                goldGp = if (idx == 0) synced.goldGp + goldDrop + bonusLootGold else synced.goldGp,
            )
            if (idx == 0 && droppedEntry != null) {
                val entry = droppedEntry!!
                val itemId = entry.itemId
                when {
                    itemId in pack.consumables -> {
                        val name = pack.consumables.getValue(itemId).name
                        updated = updated.copy(
                            inventory = updated.inventory + (itemId to ((updated.inventory[itemId] ?: 0) + entry.quantity)),
                        )
                        lootSummary += if (entry.quantity > 1) "$name x${entry.quantity}" else name
                    }
                    itemId in pack.weapons -> {
                        val name = pack.weapons.getValue(itemId).name
                        updated = updated.copy(ownedWeaponIds = updated.effectiveOwnedWeaponIds() + itemId)
                        lootSummary += "$name (Gear Bag)"
                    }
                    itemId == "srd:armor.shield" -> {
                        updated = updated.copy(ownsShield = true)
                        lootSummary += "Shield (Gear Bag)"
                    }
                    itemId in pack.armor -> {
                        val name = pack.armor.getValue(itemId).name
                        updated = updated.copy(ownedArmorIds = updated.effectiveOwnedArmorIds() + itemId)
                        lootSummary += "$name (Gear Bag)"
                    }
                }
            }
            updated
        }

        val eventsToAdd = buildList {
            add(CombatEvent(narrative = "Room cleared. Earned +$xpPerHero XP and +$goldDrop GP.", tone = CombatEventTone.CRIT_MOMENT))
            if (lootSummary.isNotEmpty()) {
                add(CombatEvent(narrative = "Floor loot: ${lootSummary.joinToString(" · ")}."))
            }
        }

        val nextScreen = if (isFloorClear) OdysseyScreen.FLOOR_CLEARED else OdysseyScreen.BETWEEN_ROOMS
        _uiState.update {
            it.copy(
                party = syncedParty,
                combatState = null,
                screen = nextScreen,
                lastFloorLootSummary = lootSummary,
                journal = it.journal + eventsToAdd,
                statusBanner = if (syncedParty.any { h -> h.canLevelUp() }) "Level up available at camp." else null,
            )
        }
        persistCurrentRun()
    }

    private fun handleCombatDefeat(combat: CombatState) {
        val st = _uiState.value
        val isIronman = combat.status == CombatStatus.DEFEAT_IRONMAN
        val syncedParty = st.party.map { oldSheet ->
            val c = combat.combatants[oldSheet.id]
            val synced = c?.sheet ?: oldSheet
            synced.copy(currentHp = if (isIronman) 0 else synced.maxHp)
        }
        val msg = if (isIronman) {
            "Party fallen on Floor ${st.floorNumber} under Tactician ironman rules."
        } else {
            "Your party escaped back to camp. You keep all XP, levels, and gear."
        }
        _uiState.update {
            it.copy(
                party = syncedParty,
                combatState = null,
                screen = OdysseyScreen.DEFEAT,
                lastFloorLootSummary = emptyList(),
                journal = it.journal + CombatEvent(msg, tone = CombatEventTone.COLLAPSE),
            )
        }
        if (isIronman) {
            saveRepo.deleteSlot(st.activeSlotId)
            _uiState.update { it.copy(saveSlots = saveRepo.loadAllSlots()) }
        } else {
            persistCurrentRun()
        }
    }

    fun returnToCampAfterFloorClear() {
        _uiState.update {
            it.copy(
                screen = OdysseyScreen.CAMP_HUB,
                floorNumber = it.floorNumber + 1,
                roomNumber = 1,
                shortRestsUsedThisFloor = 0,
                combatState = null,
                lastFloorLootSummary = emptyList(),
                statusBanner = "Floor ${it.floorNumber} cleared. Rest, trade, or level up before Floor ${it.floorNumber + 1}.",
            )
        }
        persistCurrentRun()
    }

    fun returnToCampAfterRetreat() {
        val st = _uiState.value
        if (st.soloDeathRule == SoloDeathRule.IRONMAN_RAW) {
            saveRepo.deleteSlot(st.activeSlotId)
            _uiState.update {
                it.copy(
                    screen = OdysseyScreen.HERO_SELECT,
                    saveSlots = saveRepo.loadAllSlots(),
                    combatState = null,
                    lastFloorLootSummary = emptyList(),
                )
            }
            return
        }
        val rested = st.party.map { it.longRest(pack) }
        _uiState.update {
            it.copy(
                party = rested,
                screen = OdysseyScreen.CAMP_HUB,
                roomNumber = 1,
                shortRestsUsedThisFloor = 0,
                combatState = null,
                lastFloorLootSummary = emptyList(),
                statusBanner = "Recovered at Camp. Ready to retry Floor ${it.floorNumber}.",
            )
        }
        persistCurrentRun()
    }

    private fun persistCurrentRun() {
        val st = _uiState.value
        if (st.party.isEmpty() ||
            st.screen == OdysseyScreen.HERO_SELECT ||
            st.screen == OdysseyScreen.CHARACTER_CREATOR ||
            (st.screen == OdysseyScreen.DEFEAT && st.soloDeathRule == SoloDeathRule.IRONMAN_RAW)
        ) return
        val snapshot = SavedRunSnapshot(
            schemaVersion = SavedRunSnapshot.CURRENT_SCHEMA_VERSION,
            slotId = st.activeSlotId,
            savedAtEpochMs = System.currentTimeMillis(),
            difficulty = st.difficulty,
            turnCoachEnabled = st.turnCoachEnabled,
            party = st.party,
            floorNumber = st.floorNumber,
            roomNumber = st.roomNumber,
            shortRestsUsedThisFloor = st.shortRestsUsedThisFloor,
            activeScreenName = st.screen.name,
            activeTerrainId = st.currentTerrain?.id,
            activeDungeonEventId = st.activeDungeonEvent?.id,
            eventResolved = st.eventResolved,
            combatState = st.combatState,
            journalTail = st.journal.takeLast(30),
        )
        saveRepo.saveSlot(st.activeSlotId, snapshot)
        _uiState.update { it.copy(saveSlots = saveRepo.loadAllSlots()) }
    }

    fun openGlossary(termId: String) {
        val entry = pack.glossary[termId] ?: return
        _uiState.update {
            it.copy(
                activeGlossary = entry,
                showCodexSheet = false,
                showDiceLogSheet = false,
            )
        }
    }

    fun closeGlossary() = _uiState.update { it.copy(activeGlossary = null) }
    fun setCodexVisible(visible: Boolean) = _uiState.update {
        if (visible) {
            it.copy(showCodexSheet = true, activeGlossary = null, showDiceLogSheet = false)
        } else {
            it.copy(showCodexSheet = false)
        }
    }

    fun setDiceLogVisible(visible: Boolean) = _uiState.update {
        if (visible) {
            it.copy(showDiceLogSheet = true, activeGlossary = null, showCodexSheet = false)
        } else {
            it.copy(showDiceLogSheet = false)
        }
    }
    fun setShopVisible(visible: Boolean) = _uiState.update {
        it.copy(
            showShopSheet = visible,
            shopHeroId = it.shopHeroId ?: it.leadHero?.id,
        )
    }

    fun setCreditsVisible(visible: Boolean) = _uiState.update { it.copy(showCreditsDialog = visible) }

    private fun setBanner(msg: String) = _uiState.update { it.copy(statusBanner = msg) }

    companion object {
        private val RANDOM_HERO_NAMES = listOf(
            "Alden", "Brenna", "Cael", "Daria", "Eamon", "Fiora",
            "Garrick", "Hana", "Ivar", "Juno", "Kira", "Lorian",
            "Mira", "Nolan", "Orin", "Petra", "Quinn", "Rhea",
            "Soren", "Tamsin", "Ulric", "Vera", "Wren", "Zane",
        )
    }

    class Factory(
        private val pack: ContentPack,
        private val saveRepo: LocalSaveRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = OdysseyViewModel(pack, saveRepo) as T
    }
}
