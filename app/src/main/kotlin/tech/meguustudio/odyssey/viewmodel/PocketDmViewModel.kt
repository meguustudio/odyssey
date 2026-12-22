package tech.meguustudio.odyssey.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import tech.meguustudio.odyssey.data.PocketDmRepository
import tech.meguustudio.odyssey.engine.character.TabletopCharacterRecord
import tech.meguustudio.odyssey.engine.character.TabletopRollEngine
import tech.meguustudio.odyssey.engine.character.TabletopRollRecord
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.dm.DmCombatantSide
import tech.meguustudio.odyssey.engine.dm.DmEncounter
import tech.meguustudio.odyssey.engine.dm.DmEncounterBudget
import tech.meguustudio.odyssey.engine.dm.PocketDmEngine
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.MonsterDef
import tech.meguustudio.odyssey.engine.rules.Ability
import tech.meguustudio.odyssey.engine.rules.Condition
import kotlin.random.Random

data class DmConcentrationPrompt(
    val combatantName: String,
    val damageTaken: Int,
    val dc: Int,
    val spellName: String,
)

data class PocketDmUiState(
    val pack: ContentPack,
    val encounters: List<DmEncounter> = emptyList(),
    val selectedEncounterId: String? = null,
    val characterLevelsById: Map<String, Int> = emptyMap(),
    val diceLog: List<TabletopRollRecord> = emptyList(),
    val concentrationPrompt: DmConcentrationPrompt? = null,
    val lastError: String? = null,
) {
    val selectedEncounter: DmEncounter?
        get() = encounters.firstOrNull { it.id == selectedEncounterId }

    val selectedBudget: DmEncounterBudget?
        get() = selectedEncounter?.let { PocketDmEngine.calculateBudget(it, characterLevelsById) }

    val latestRoll: TabletopRollRecord?
        get() = diceLog.firstOrNull()
}

class PocketDmViewModel(
    private var pack: ContentPack,
    private val repository: PocketDmRepository,
    private val fixedSeed: Long? = null,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private var roller = DiceRoller(fixedSeed ?: clockMs())
    private var rollEngine = TabletopRollEngine(roller)
    private var idSequence = 0

    private val _uiState = MutableStateFlow(
        PocketDmUiState(
            pack = pack,
            encounters = repository.loadAll(),
        ),
    )
    val uiState: StateFlow<PocketDmUiState> = _uiState.asStateFlow()

    fun updatePack(newPack: ContentPack) {
        pack = newPack
        _uiState.update { it.copy(pack = newPack) }
    }

    fun updateCharacterLevels(characters: List<TabletopCharacterRecord>) {
        val levels = characters.associate { it.id to it.sheet.level }
        _uiState.update { it.copy(characterLevelsById = levels) }
    }

    fun selectEncounter(id: String?) {
        _uiState.update { it.copy(selectedEncounterId = id, concentrationPrompt = null, lastError = null) }
    }

    fun dismissConcentrationPrompt() {
        _uiState.update { it.copy(concentrationPrompt = null) }
    }

    fun clearDiceLog() {
        _uiState.update { it.copy(diceLog = emptyList()) }
    }

    fun clearError() {
        _uiState.update { it.copy(lastError = null) }
    }

    fun createEncounter(name: String): DmEncounter {
        val encounter = DmEncounter(
            id = generateId("enc"),
            name = name.trim().ifEmpty { "Encounter" },
            rulesetVersion = pack.manifest.rulesetVersion,
            updatedAtEpochMs = clockMs(),
        )
        val updated = repository.upsert(encounter)
        _uiState.update {
            it.copy(encounters = updated, selectedEncounterId = encounter.id, lastError = null)
        }
        return encounter
    }

    fun renameEncounter(id: String, newName: String) {
        mutateEncounter(id) { it.copy(name = newName.trim().ifEmpty { it.name }) }
    }

    fun deleteEncounter(id: String) {
        val updated = repository.delete(id)
        _uiState.update { state ->
            state.copy(
                encounters = updated,
                selectedEncounterId = if (state.selectedEncounterId == id) null else state.selectedEncounterId,
                concentrationPrompt = null,
            )
        }
    }

    fun budgetFor(encounter: DmEncounter): DmEncounterBudget =
        PocketDmEngine.calculateBudget(encounter, _uiState.value.characterLevelsById)

    fun addPartyHero(encounterId: String, record: TabletopCharacterRecord) {
        mutateEncounter(encounterId) { enc ->
            PocketDmEngine.addCharacter(enc, record, pack)
        }
        _uiState.update { state ->
            state.copy(characterLevelsById = state.characterLevelsById + (record.id to record.sheet.level))
        }
    }

    fun addMonster(encounterId: String, monster: MonsterDef, rollHp: Boolean = false) {
        mutateEncounter(encounterId) { enc ->
            PocketDmEngine.addMonster(enc, monster, rollHp = rollHp, roller = roller)
        }
    }

    fun addCustomCombatant(
        encounterId: String,
        name: String,
        side: DmCombatantSide,
        maxHp: Int,
        ac: Int,
        initiativeBonus: Int,
        xp: Int,
        notes: String = "",
    ) {
        mutateEncounter(encounterId) { enc ->
            PocketDmEngine.addCustomCombatant(enc, name, side, maxHp, ac, initiativeBonus, xp, notes)
        }
    }

    fun removeCombatant(encounterId: String, combatantId: String) {
        mutateEncounter(encounterId) { enc -> PocketDmEngine.removeCombatant(enc, combatantId) }
    }

    fun setInitiative(encounterId: String, combatantId: String, initiative: Int) {
        mutateEncounter(encounterId) { enc -> PocketDmEngine.setInitiative(enc, combatantId, initiative) }
    }

    fun rollAllInitiatives(encounterId: String, monstersOnly: Boolean = false) {
        mutateEncounter(encounterId) { enc ->
            PocketDmEngine.rollAllInitiatives(enc, roller = roller, monstersOnly = monstersOnly)
        }
    }

    fun sortByInitiative(encounterId: String) {
        mutateEncounter(encounterId) { enc -> PocketDmEngine.sortByInitiative(enc) }
    }

    fun startEncounter(encounterId: String) {
        mutateEncounter(encounterId) { enc -> PocketDmEngine.startEncounter(enc) }
    }

    fun nextTurn(encounterId: String) {
        mutateEncounter(encounterId) { enc -> PocketDmEngine.nextTurn(enc) }
    }

    fun previousTurn(encounterId: String) {
        mutateEncounter(encounterId) { enc -> PocketDmEngine.previousTurn(enc) }
    }

    fun resetEncounter(encounterId: String) {
        mutateEncounter(encounterId) { enc -> PocketDmEngine.resetEncounter(enc) }
    }

    fun applyDamage(encounterId: String, combatantId: String, amount: Int) {
        val encounter = _uiState.value.encounters.firstOrNull { it.id == encounterId } ?: return
        val target = encounter.combatants.firstOrNull { it.id == combatantId } ?: return
        val spellName = target.concentratingOn
        val result = PocketDmEngine.applyDamage(encounter, combatantId, amount)
        val prompt = if (result.concentrationCheckDc != null && spellName != null) {
            DmConcentrationPrompt(
                combatantName = target.name,
                damageTaken = result.damageAppliedToHp,
                dc = result.concentrationCheckDc!!,
                spellName = spellName,
            )
        } else {
            null
        }
        saveEncounter(result.encounter.copy(updatedAtEpochMs = clockMs()), prompt)
    }

    fun applyHealing(encounterId: String, combatantId: String, amount: Int) {
        mutateEncounter(encounterId) { enc -> PocketDmEngine.applyHealing(enc, combatantId, amount) }
    }

    fun setTempHp(encounterId: String, combatantId: String, tempHp: Int) {
        mutateEncounter(encounterId) { enc -> PocketDmEngine.setTempHp(enc, combatantId, tempHp) }
    }

    fun toggleCondition(encounterId: String, combatantId: String, condition: Condition) {
        mutateEncounter(encounterId) { enc -> PocketDmEngine.toggleCondition(enc, combatantId, condition) }
    }

    fun setConcentration(encounterId: String, combatantId: String, spellName: String?) {
        mutateEncounter(encounterId) { enc -> PocketDmEngine.setConcentration(enc, combatantId, spellName) }
    }

    fun rollMonsterAbility(monster: MonsterDef, ability: Ability): TabletopRollRecord {
        val score = monster.abilities[ability] ?: 10
        val mod = Ability.modifier(score)
        val saveBonus = monster.savingThrows[ability]
        val bonus = saveBonus ?: mod
        val label = if (saveBonus != null) "${monster.name} ${ability.name} Save" else "${monster.name} ${ability.name} Check"
        val rec = rollEngine.rollCustomExpression(label, "1d20", bonus = bonus, timestampEpochMs = clockMs())
        prependRoll(rec)
        return rec
    }

    fun rollMonsterActionText(monster: MonsterDef, actionName: String, actionText: String): TabletopRollRecord {
        val hitMatch = TO_HIT_REGEX.find(actionText)
        val dmgMatch = DAMAGE_DICE_REGEX.find(actionText)
        val toHit = hitMatch?.groupValues?.get(1)?.toIntOrNull()
        val dmgDice = dmgMatch?.groupValues?.get(1)?.replace(" ", "")
        return if (toHit != null) {
            val (attackRec, dmgRec) = rollEngine.rollMonsterAttack(
                monster = monster,
                actionLabel = actionName,
                toHitBonus = toHit,
                damageDice = dmgDice,
                timestampEpochMs = clockMs(),
            )
            if (dmgRec != null) prependRoll(dmgRec)
            prependRoll(attackRec)
            attackRec
        } else if (dmgDice != null) {
            val rec = rollEngine.rollCustomExpression(
                label = "${monster.name} $actionName",
                expression = dmgDice,
                timestampEpochMs = clockMs(),
            )
            prependRoll(rec)
            rec
        } else {
            val rec = rollEngine.rollCustomExpression(
                label = "${monster.name} $actionName",
                expression = "1d20",
                timestampEpochMs = clockMs(),
            )
            prependRoll(rec)
            rec
        }
    }

    fun rollCustomExpression(expression: String, label: String = "DM roll"): TabletopRollRecord? {
        val trimmed = expression.trim()
        if (trimmed.isEmpty()) return null
        val rec = runCatching {
            rollEngine.rollCustomExpression(label, trimmed, timestampEpochMs = clockMs())
        }.getOrElse {
            _uiState.update { it.copy(lastError = "Use dice format like 1d20+5 or 2d6+3.") }
            return null
        }
        prependRoll(rec)
        return rec
    }

    private fun prependRoll(roll: TabletopRollRecord) {
        _uiState.update { state ->
            state.copy(diceLog = (listOf(roll) + state.diceLog).take(60), lastError = null)
        }
    }

    private fun mutateEncounter(id: String, transform: (DmEncounter) -> DmEncounter) {
        val current = _uiState.value.encounters.firstOrNull { it.id == id } ?: return
        val updated = transform(current).copy(updatedAtEpochMs = clockMs())
        saveEncounter(updated, concentrationPrompt = _uiState.value.concentrationPrompt)
    }

    private fun saveEncounter(encounter: DmEncounter, concentrationPrompt: DmConcentrationPrompt?) {
        val updatedList = repository.upsert(encounter)
        _uiState.update {
            it.copy(
                encounters = updatedList,
                concentrationPrompt = concentrationPrompt,
                lastError = null,
            )
        }
    }

    private fun generateId(prefix: String): String {
        idSequence += 1
        val rand = Random.nextInt(1000, 9999)
        return "${prefix}_${clockMs()}_${idSequence}_$rand"
    }

    private companion object {
        val TO_HIT_REGEX = Regex("""([+-]\d+)\s+to\s+hit""", RegexOption.IGNORE_CASE)
        val DAMAGE_DICE_REGEX = Regex("""\((\d+d\d+(?:\s*[+-]\s*\d+)?)\)""")
    }
}
