package tech.meguustudio.odyssey.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import tech.meguustudio.odyssey.data.TabletopCharacterRepository
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.character.CharacterSheet
import tech.meguustudio.odyssey.engine.character.CurrencyPouch
import tech.meguustudio.odyssey.engine.character.CustomFeatureEntry
import tech.meguustudio.odyssey.engine.character.CustomSpellEntry
import tech.meguustudio.odyssey.engine.character.CustomWeaponEntry
import tech.meguustudio.odyssey.engine.character.LevelUpChoices
import tech.meguustudio.odyssey.engine.character.TabletopCharacterRecord
import tech.meguustudio.odyssey.engine.character.TabletopRollEngine
import tech.meguustudio.odyssey.engine.character.TabletopRollRecord
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.rules.Ability
import tech.meguustudio.odyssey.engine.rules.Condition
import tech.meguustudio.odyssey.engine.rules.EldritchInvocation
import tech.meguustudio.odyssey.engine.rules.HunterPreyChoice
import tech.meguustudio.odyssey.engine.rules.LandTerrainType
import tech.meguustudio.odyssey.engine.rules.MetamagicOption
import tech.meguustudio.odyssey.engine.rules.PrimalOrderChoice
import tech.meguustudio.odyssey.engine.rules.Skill
import tech.meguustudio.odyssey.engine.rules.SrdMath
import kotlin.random.Random

data class CharacterAsiMilestoneChoice(
    val asiAbility: Ability? = null,
    val featId: String? = null,
)

data class CharacterCreationDraft(
    val name: String,
    val classId: String,
    val targetLevel: Int = 1,
    val subclassId: String? = null,
    val speciesId: String,
    val speciesLineageId: String? = null,
    val speciesSpellAbility: Ability? = null,
    val backgroundId: String,
    val baseAbilities: Map<Ability, Int>,
    val backgroundBonuses: Map<Ability, Int>,
    val chosenSkillProficiencies: Set<Skill> = emptySet(),
    val fightingStyleId: String? = null,
    val metamagicChoices: Set<MetamagicOption> = emptySet(),
    val invocationChoices: Set<EldritchInvocation> = emptySet(),
    val primalOrderChoice: PrimalOrderChoice = PrimalOrderChoice.MAGICIAN,
    val landTerrainChoice: LandTerrainType = LandTerrainType.ARID,
    val hunterPreyChoice: HunterPreyChoice = HunterPreyChoice.COLOSSUS_SLAYER,
    val milestoneChoices: Map<Int, CharacterAsiMilestoneChoice> = emptyMap(),
    val startingPreparedSpellIds: Set<String>? = null,
    val notes: String = "",
)

data class ModeBCharactersUiState(
    val pack: ContentPack,
    val characters: List<TabletopCharacterRecord> = emptyList(),
    val selectedCharacterId: String? = null,
    val diceLog: List<TabletopRollRecord> = emptyList(),
    val lastError: String? = null,
) {
    val selectedCharacter: TabletopCharacterRecord?
        get() = characters.firstOrNull { it.id == selectedCharacterId }

    val latestRoll: TabletopRollRecord?
        get() = diceLog.firstOrNull()
}

class ModeBCharactersViewModel(
    private var pack: ContentPack,
    private val repository: TabletopCharacterRepository,
    private val fixedSeed: Long? = null,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private var roller = DiceRoller(fixedSeed ?: clockMs())
    private var rollEngine = TabletopRollEngine(roller)
    private var idSequence = 0

    private val _uiState = MutableStateFlow(
        ModeBCharactersUiState(
            pack = pack,
            characters = repository.loadAll(),
        ),
    )
    val uiState: StateFlow<ModeBCharactersUiState> = _uiState.asStateFlow()

    fun updatePack(newPack: ContentPack) {
        pack = newPack
        _uiState.update { it.copy(pack = newPack) }
    }

    fun selectCharacter(id: String?) {
        _uiState.update { it.copy(selectedCharacterId = id, lastError = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(lastError = null) }
    }

    fun clearDiceLog() {
        _uiState.update { it.copy(diceLog = emptyList()) }
    }

    fun rollAbilityArray(): List<Int> = CharacterBuilder.rollAbilityArray(roller)

    fun createCharacter(draft: CharacterCreationDraft): TabletopCharacterRecord {
        val targetLevel = draft.targetLevel.coerceIn(1, CharacterSheet.TABLETOP_MAX_LEVEL)
        val recordId = generateId("char")
        val initialClass = pack.classes[draft.classId] ?: pack.classes.values.first()
        val subclassUnlockLevel = initialClass.subclasses.firstOrNull()?.unlockLevel ?: 3

        var sheet = CharacterBuilder.createCustom(
            name = draft.name,
            classId = initialClass.id,
            speciesId = draft.speciesId,
            backgroundId = draft.backgroundId,
            baseAbilities = draft.baseAbilities,
            backgroundBonuses = draft.backgroundBonuses,
            pack = pack,
            fightingStyleId = draft.fightingStyleId,
            chosenSkillProficiencies = draft.chosenSkillProficiencies.takeIf { it.isNotEmpty() },
            instanceId = recordId,
            speciesLineageId = draft.speciesLineageId,
            speciesSpellAbility = draft.speciesSpellAbility,
            startingPreparedSpellIds = draft.startingPreparedSpellIds,
            invocationChoices = draft.invocationChoices,
            landTerrainChoice = draft.landTerrainChoice,
            primalOrderChoice = draft.primalOrderChoice,
        )

        if (targetLevel > 1) {
            for (nextLevel in 2..targetLevel) {
                val milestone = draft.milestoneChoices[nextLevel]
                val asiBonuses = if (milestone?.featId == null && milestone?.asiAbility != null) {
                    mapOf(milestone.asiAbility to 2)
                } else {
                    emptyMap()
                }
                val chosenSubclass = if (nextLevel == subclassUnlockLevel) {
                    draft.subclassId ?: initialClass.subclasses.firstOrNull()?.id
                } else {
                    null
                }
                val chosenStyle = if (nextLevel == 2 && initialClass.id in setOf("srd:class.paladin", "srd:class.ranger")) {
                    draft.fightingStyleId
                } else {
                    null
                }
                val choices = LevelUpChoices(
                    useFixedHp = true,
                    chosenSubclassId = chosenSubclass,
                    asiBonuses = asiBonuses,
                    chosenFeatId = milestone?.featId,
                    chosenFightingStyleId = chosenStyle,
                    chosenHunterPrey = if (nextLevel == 3 && initialClass.id == "srd:class.ranger") draft.hunterPreyChoice else null,
                    chosenMetamagic = if (nextLevel == 2 && initialClass.id == "srd:class.sorcerer") draft.metamagicChoices else emptySet(),
                    chosenInvocations = if (initialClass.id == "srd:class.warlock") draft.invocationChoices else emptySet(),
                    chosenLandTerrain = if (nextLevel == 3 && initialClass.id == "srd:class.druid") draft.landTerrainChoice else null,
                    chosenPrimalOrder = if (nextLevel == 1 && initialClass.id == "srd:class.druid") draft.primalOrderChoice else null,
                )
                sheet = sheet.levelUp(
                    pack = pack,
                    useFixedHp = true,
                    chosenSubclassId = chosenSubclass,
                    choices = choices,
                    maxLevel = CharacterSheet.TABLETOP_MAX_LEVEL,
                )
            }
            sheet = sheet.copy(xp = SrdMath.xpThresholdForLevel(targetLevel))
        }

        if (draft.startingPreparedSpellIds != null && initialClass.spellcastingAbility != null) {
            val maxLvl = sheet.maxCastableSpellLevel(pack)
            val validPrepared = draft.startingPreparedSpellIds.filter { id ->
                val sp = pack.spells[id]
                sp != null && initialClass.id in sp.classes && sp.level <= maxLvl
            }.toSet()
            val alwaysPrepared = sheet.alwaysPreparedSubclassSpells(pack) + sheet.alwaysPreparedFeatureSpells(pack)
            sheet = sheet.copy(
                knownSpellIds = sheet.knownSpellIds + validPrepared,
                preparedSpellIds = validPrepared + alwaysPrepared,
            )
        }

        val record = TabletopCharacterRecord(
            id = recordId,
            rulesetVersion = pack.manifest.rulesetVersion,
            updatedAtEpochMs = clockMs(),
            notes = draft.notes,
            sheet = sheet,
        )
        val updated = repository.upsert(record)
        _uiState.update {
            it.copy(characters = updated, selectedCharacterId = record.id, lastError = null)
        }
        return record
    }

    fun duplicateCharacter(id: String): TabletopCharacterRecord? {
        val original = _uiState.value.characters.firstOrNull { it.id == id } ?: return null
        val newId = generateId("char")
        val copyRecord = original.copy(
            id = newId,
            updatedAtEpochMs = clockMs(),
            sheet = original.sheet.copy(
                id = newId,
                name = "${original.sheet.name} (Copy)",
            ),
        )
        val updated = repository.upsert(copyRecord)
        _uiState.update { it.copy(characters = updated, lastError = null) }
        return copyRecord
    }

    fun deleteCharacter(id: String) {
        val updated = repository.delete(id)
        _uiState.update { state ->
            state.copy(
                characters = updated,
                selectedCharacterId = if (state.selectedCharacterId == id) null else state.selectedCharacterId,
                lastError = null,
            )
        }
    }

    fun updateIdentity(id: String, name: String, notes: String) {
        mutateCharacter(id) { rec ->
            rec.copy(
                notes = notes,
                sheet = rec.sheet.copy(name = name.trim().ifEmpty { rec.sheet.name }),
            )
        }
    }

    fun updateNotes(id: String, notes: String) {
        mutateCharacter(id) { rec -> rec.copy(notes = notes) }
    }

    fun applyDamage(id: String, rawAmount: Int) {
        val amount = rawAmount.coerceAtLeast(0)
        mutateSheet(id) { sheet ->
            val absorbed = minOf(sheet.tempHp, amount)
            val remaining = amount - absorbed
            val nextHp = (sheet.currentHp - remaining).coerceAtLeast(0)
            sheet.copy(
                currentHp = nextHp,
                tempHp = sheet.tempHp - absorbed,
            )
        }
    }

    fun applyHealing(id: String, rawAmount: Int) {
        val amount = rawAmount.coerceAtLeast(0)
        mutateSheet(id) { sheet ->
            val nextHp = (sheet.currentHp + amount).coerceAtMost(sheet.maxHp)
            if (sheet.currentHp == 0 && nextHp > 0) {
                sheet.copy(
                    currentHp = nextHp,
                    deathSaveSuccesses = 0,
                    deathSaveFailures = 0,
                    activeConditions = sheet.activeConditions - Condition.UNCONSCIOUS,
                )
            } else {
                sheet.copy(currentHp = nextHp)
            }
        }
    }

    fun setTempHp(id: String, tempHp: Int) {
        mutateSheet(id) { it.copy(tempHp = tempHp.coerceAtLeast(0)) }
    }

    fun toggleCondition(id: String, condition: Condition) {
        mutateSheet(id) { sheet ->
            val next = if (condition in sheet.activeConditions) {
                sheet.activeConditions - condition
            } else {
                sheet.activeConditions + condition
            }
            sheet.copy(activeConditions = next)
        }
    }

    fun toggleHeroicInspiration(id: String) {
        mutateSheet(id) { it.copy(heroicInspiration = !it.heroicInspiration) }
    }

    fun setExhaustionLevel(id: String, level: Int) {
        mutateSheet(id) { it.copy(exhaustionLevel = level.coerceIn(0, 6)) }
    }

    fun adjustSpellSlot(id: String, slotLevel: Int, delta: Int) {
        mutateSheet(id) { sheet ->
            val max = sheet.maxSpellSlots(pack)[slotLevel] ?: 0
            val cur = sheet.spellSlotsRemaining[slotLevel] ?: 0
            val next = (cur + delta).coerceIn(0, max)
            val updatedSlots = sheet.spellSlotsRemaining + (slotLevel to next)
            val nextPact = if (sheet.classId == "srd:class.warlock") updatedSlots.values.sum() else sheet.pactSlotsRemaining
            sheet.copy(spellSlotsRemaining = updatedSlots, pactSlotsRemaining = nextPact)
        }
    }

    fun togglePreparedSpell(id: String, spellId: String) {
        mutateSheet(id) { sheet ->
            val always = sheet.alwaysPreparedSubclassSpells(pack) + sheet.alwaysPreparedFeatureSpells(pack)
            if (spellId in always) return@mutateSheet sheet
            val next = if (spellId in sheet.preparedSpellIds) {
                sheet.preparedSpellIds - spellId
            } else {
                sheet.preparedSpellIds + spellId
            }
            sheet.copy(
                knownSpellIds = sheet.knownSpellIds + spellId,
                preparedSpellIds = next,
            )
        }
    }

    fun adjustNamedResource(id: String, key: String, delta: Int, maxValue: Int) {
        mutateSheet(id) { sheet ->
            when (key) {
                "rage" -> sheet.copy(rageUsesRemaining = (sheet.rageUsesRemaining + delta).coerceIn(0, maxValue))
                "focus" -> sheet.copy(focusPointsRemaining = (sheet.focusPointsRemaining + delta).coerceIn(0, maxValue))
                "lay_on_hands" -> sheet.copy(layOnHandsPool = (sheet.layOnHandsPool + delta).coerceIn(0, maxValue))
                "favored_enemy" -> sheet.copy(favoredEnemyFreeCasts = (sheet.favoredEnemyFreeCasts + delta).coerceIn(0, maxValue))
                "bardic_inspiration" -> sheet.copy(bardicInspirationRemaining = (sheet.bardicInspirationRemaining + delta).coerceIn(0, maxValue))
                "sorcery_points" -> sheet.copy(sorceryPointsRemaining = (sheet.sorceryPointsRemaining + delta).coerceIn(0, maxValue))
                "innate_sorcery" -> sheet.copy(innateSorceryUsesRemaining = (sheet.innateSorceryUsesRemaining + delta).coerceIn(0, maxValue))
                "wild_shape" -> sheet.copy(wildShapeUsesRemaining = (sheet.wildShapeUsesRemaining + delta).coerceIn(0, maxValue))
                "species_trait" -> sheet.copy(speciesTraitUsesRemaining = (sheet.speciesTraitUsesRemaining + delta).coerceIn(0, maxValue))
                "large_form" -> sheet.copy(largeFormUsesRemaining = (sheet.largeFormUsesRemaining + delta).coerceIn(0, maxValue))
                else -> {
                    val cur = sheet.featureUsesRemaining[key] ?: 0
                    val next = (cur + delta).coerceIn(0, maxValue)
                    sheet.copy(featureUsesRemaining = sheet.featureUsesRemaining + (key to next))
                }
            }
        }
    }

    fun addCustomWeapon(id: String, entry: CustomWeaponEntry) {
        val clean = entry.copy(
            id = entry.id.ifBlank { generateId("cwpn") },
            name = entry.name.trim(),
            damageDice = entry.damageDice.trim().ifEmpty { "1d6" },
        )
        mutateSheet(id) { it.addCustomWeapon(clean) }
    }

    fun removeCustomWeapon(id: String, entryId: String) {
        mutateSheet(id) { it.removeCustomWeapon(entryId) }
    }

    fun addCustomFeature(id: String, entry: CustomFeatureEntry) {
        val safeMax = entry.maxUses.coerceAtLeast(0)
        val clean = entry.copy(
            id = entry.id.ifBlank { generateId("cfeat") },
            name = entry.name.trim(),
            source = entry.source.trim().ifEmpty { "Custom" },
            maxUses = safeMax,
            usesRemaining = if (safeMax > 0) entry.usesRemaining.coerceIn(0, safeMax) else 0,
        )
        mutateSheet(id) { it.addCustomFeature(clean) }
    }

    fun removeCustomFeature(id: String, entryId: String) {
        mutateSheet(id) { it.removeCustomFeature(entryId) }
    }

    fun spendCustomFeatureUse(id: String, entryId: String) {
        mutateSheet(id) { it.spendCustomFeatureUse(entryId) }
    }

    fun restoreCustomFeatureUse(id: String, entryId: String) {
        mutateSheet(id) { it.restoreCustomFeatureUse(entryId) }
    }

    fun addCustomSpell(id: String, entry: CustomSpellEntry) {
        val clean = entry.copy(
            id = entry.id.ifBlank { generateId("cspl") },
            name = entry.name.trim(),
            level = entry.level.coerceIn(0, 9),
            castingTime = entry.castingTime.trim().ifEmpty { "1 Action" },
            range = entry.range.trim().ifEmpty { "Self" },
        )
        mutateSheet(id) { it.addCustomSpell(clean) }
    }

    fun removeCustomSpell(id: String, entryId: String) {
        mutateSheet(id) { it.removeCustomSpell(entryId) }
    }

    fun updateCurrency(id: String, pouch: CurrencyPouch) {
        mutateSheet(id) { it.withCurrency(pouch) }
    }

    fun toggleAttunement(id: String, itemId: String) {
        val record = _uiState.value.characters.firstOrNull { it.id == id } ?: return
        runCatching {
            val nextSheet = if (itemId in record.sheet.attunedItemIds) {
                record.sheet.unattuneItem(itemId)
            } else {
                record.sheet.attuneItem(itemId)
            }
            saveRecord(record.copy(sheet = nextSheet, updatedAtEpochMs = clockMs()))
        }.onFailure { err ->
            _uiState.update { it.copy(lastError = err.message ?: "Maximum of 3 attuned items reached.") }
        }
    }

    fun addInventoryItem(id: String, itemId: String, qty: Int = 1) {
        mutateSheet(id) { sheet ->
            when {
                itemId in pack.weapons -> sheet.copy(ownedWeaponIds = sheet.effectiveOwnedWeaponIds() + itemId)
                pack.armor[itemId]?.category == tech.meguustudio.odyssey.engine.rules.ArmorCategory.SHIELD ->
                    sheet.copy(ownsShield = true)
                itemId in pack.armor -> sheet.copy(ownedArmorIds = sheet.effectiveOwnedArmorIds() + itemId)
                else -> {
                    val cur = sheet.inventory[itemId] ?: 0
                    sheet.copy(inventory = sheet.inventory + (itemId to (cur + qty).coerceAtLeast(1)))
                }
            }
        }
    }

    fun adjustInventoryQty(id: String, itemId: String, delta: Int) {
        mutateSheet(id) { sheet ->
            val nextQty = (sheet.inventory[itemId] ?: 0) + delta
            val updated = if (nextQty <= 0) sheet.inventory - itemId else sheet.inventory + (itemId to nextQty)
            val nextAttuned = if (nextQty <= 0) sheet.attunedItemIds - itemId else sheet.attunedItemIds
            sheet.copy(inventory = updated, attunedItemIds = nextAttuned)
        }
    }

    fun equipWeapon(id: String, weaponId: String, offhand: Boolean = false) {
        val record = _uiState.value.characters.firstOrNull { it.id == id } ?: return
        runCatching {
            val next = record.sheet.equipWeapon(weaponId, offhand, pack)
            saveRecord(record.copy(sheet = next, updatedAtEpochMs = clockMs()))
        }.onFailure { err ->
            _uiState.update { it.copy(lastError = err.message) }
        }
    }

    fun equipArmor(id: String, armorId: String?) {
        val record = _uiState.value.characters.firstOrNull { it.id == id } ?: return
        runCatching {
            val next = record.sheet.equipArmor(armorId, pack)
            saveRecord(record.copy(sheet = next, updatedAtEpochMs = clockMs()))
        }.onFailure { err ->
            _uiState.update { it.copy(lastError = err.message) }
        }
    }

    fun toggleShield(id: String, equip: Boolean) {
        val record = _uiState.value.characters.firstOrNull { it.id == id } ?: return
        runCatching {
            val next = record.sheet.toggleShield(equip, pack)
            saveRecord(record.copy(sheet = next, updatedAtEpochMs = clockMs()))
        }.onFailure { err ->
            _uiState.update { it.copy(lastError = err.message) }
        }
    }

    fun shortRest(id: String, hitDiceToSpend: Int) {
        mutateSheet(id) { sheet ->
            sheet.shortRest(hitDiceToSpend = hitDiceToSpend, roller = roller, pack = pack)
        }
    }

    fun longRest(id: String) {
        mutateSheet(id) { sheet -> sheet.longRest(pack = pack) }
    }

    fun levelUp(id: String, choices: LevelUpChoices) {
        val record = _uiState.value.characters.firstOrNull { it.id == id } ?: return
        if (record.sheet.level >= CharacterSheet.TABLETOP_MAX_LEVEL) return
        val nextSheet = record.sheet.levelUp(
            pack = pack,
            useFixedHp = choices.useFixedHp,
            roller = if (choices.useFixedHp) null else roller,
            chosenSubclassId = choices.chosenSubclassId,
            choices = choices,
            maxLevel = CharacterSheet.TABLETOP_MAX_LEVEL,
        )
        val xpMin = SrdMath.xpThresholdForLevel(nextSheet.level)
        saveRecord(
            record.copy(
                sheet = nextSheet.copy(xp = maxOf(nextSheet.xp, xpMin)),
                updatedAtEpochMs = clockMs(),
            ),
        )
    }

    fun rollAbilityCheck(id: String, ability: Ability): TabletopRollRecord? {
        val rec = _uiState.value.characters.firstOrNull { it.id == id } ?: return null
        val roll = rollEngine.rollAbilityCheck(rec.sheet, ability, timestampEpochMs = clockMs())
        prependRoll(roll)
        return roll
    }

    fun rollSavingThrow(id: String, ability: Ability): TabletopRollRecord? {
        val rec = _uiState.value.characters.firstOrNull { it.id == id } ?: return null
        val roll = rollEngine.rollSavingThrow(rec.sheet, ability, pack, timestampEpochMs = clockMs())
        prependRoll(roll)
        return roll
    }

    fun rollSkillCheck(id: String, skill: Skill): TabletopRollRecord? {
        val rec = _uiState.value.characters.firstOrNull { it.id == id } ?: return null
        val roll = rollEngine.rollSkillCheck(rec.sheet, skill, timestampEpochMs = clockMs())
        prependRoll(roll)
        return roll
    }

    fun rollInitiative(id: String): TabletopRollRecord? {
        val rec = _uiState.value.characters.firstOrNull { it.id == id } ?: return null
        val roll = rollEngine.rollInitiative(rec.sheet, timestampEpochMs = clockMs())
        prependRoll(roll)
        return roll
    }

    fun rollDeathSave(id: String): TabletopRollRecord? {
        val rec = _uiState.value.characters.firstOrNull { it.id == id } ?: return null
        val (rollRec, _) = rollEngine.rollDeathSave(rec.sheet, timestampEpochMs = clockMs())
        val d20Value = rollRec.d20?.chosenD20 ?: 10
        val (updatedSheet, _) = rec.sheet.recordDeathSave(d20Value)
        saveRecord(rec.copy(sheet = updatedSheet, updatedAtEpochMs = clockMs()))
        prependRoll(rollRec)
        return rollRec
    }

    fun rollWeaponAttack(id: String, weaponId: String): Pair<TabletopRollRecord, TabletopRollRecord>? {
        val rec = _uiState.value.characters.firstOrNull { it.id == id } ?: return null
        if (weaponId !in pack.weapons) return null
        val pair = rollEngine.rollWeaponAttack(rec.sheet, weaponId, pack, timestampEpochMs = clockMs())
        prependRoll(pair.second)
        prependRoll(pair.first)
        return pair
    }

    fun rollCustomWeaponAttack(id: String, weapon: CustomWeaponEntry): Pair<TabletopRollRecord, TabletopRollRecord>? {
        val rec = _uiState.value.characters.firstOrNull { it.id == id } ?: return null
        val result = runCatching {
            rollEngine.rollCustomWeaponAttack(rec.sheet, weapon, timestampEpochMs = clockMs())
        }.getOrElse { err ->
            _uiState.update { it.copy(lastError = err.message ?: "Invalid damage dice expression.") }
            return null
        }
        prependRoll(result.second)
        prependRoll(result.first)
        return result
    }

    fun rollCustomExpression(expression: String, label: String = "Custom roll"): TabletopRollRecord? {
        val trimmed = expression.trim()
        if (trimmed.isEmpty()) return null
        val result = runCatching {
            rollEngine.rollCustomExpression(label, trimmed, timestampEpochMs = clockMs())
        }.getOrElse {
            _uiState.update { it.copy(lastError = "Use dice format like 1d20+5 or 2d6+3.") }
            return null
        }
        prependRoll(result)
        return result
    }

    private fun prependRoll(roll: TabletopRollRecord) {
        _uiState.update { state ->
            state.copy(diceLog = (listOf(roll) + state.diceLog).take(60), lastError = null)
        }
    }

    private fun mutateSheet(id: String, transform: (CharacterSheet) -> CharacterSheet) {
        mutateCharacter(id) { rec -> rec.copy(sheet = transform(rec.sheet)) }
    }

    private fun mutateCharacter(id: String, transform: (TabletopCharacterRecord) -> TabletopCharacterRecord) {
        val current = _uiState.value.characters.firstOrNull { it.id == id } ?: return
        val updated = transform(current).copy(updatedAtEpochMs = clockMs())
        saveRecord(updated)
    }

    private fun saveRecord(record: TabletopCharacterRecord) {
        val updatedList = repository.upsert(record)
        _uiState.update { it.copy(characters = updatedList, lastError = null) }
    }

    private fun generateId(prefix: String): String {
        idSequence += 1
        val rand = Random.nextInt(1000, 9999)
        return "${prefix}_${clockMs()}_${idSequence}_$rand"
    }
}
