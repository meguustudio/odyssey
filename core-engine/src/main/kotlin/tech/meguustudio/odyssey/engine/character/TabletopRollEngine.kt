package tech.meguustudio.odyssey.engine.character

import kotlinx.serialization.Serializable
import tech.meguustudio.odyssey.engine.dice.AdvantageState
import tech.meguustudio.odyssey.engine.dice.D20Outcome
import tech.meguustudio.odyssey.engine.dice.D20RollBreakdown
import tech.meguustudio.odyssey.engine.dice.D20TestKind
import tech.meguustudio.odyssey.engine.dice.DiceRollResult
import tech.meguustudio.odyssey.engine.dice.DiceRoller
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.MonsterDef
import tech.meguustudio.odyssey.engine.rules.Ability
import tech.meguustudio.odyssey.engine.rules.DeathSaveOutcome
import tech.meguustudio.odyssey.engine.rules.Skill
import tech.meguustudio.odyssey.engine.rules.displayName

@Serializable
data class TabletopRollRecord(
    val label: String,
    val category: String,
    val total: Int,
    val breakdown: String,
    val d20: D20RollBreakdown? = null,
    val dice: DiceRollResult? = null,
    val timestampEpochMs: Long = 0L,
)

class TabletopRollEngine(
    private val roller: DiceRoller = DiceRoller(),
) {
    fun rollAbilityCheck(
        sheet: CharacterSheet,
        ability: Ability,
        advantageSources: Int = 0,
        disadvantageSources: Int = 0,
        dc: Int = 0,
        timestampEpochMs: Long = 0L,
    ): TabletopRollRecord {
        val label = "${ability.name} Check"
        val mod = sheet.abilityMod(ability)
        val roll = roller.rollD20Test(
            label = label,
            kind = D20TestKind.ABILITY_CHECK,
            modifier = mod,
            targetNumber = dc,
            advantageSources = advantageSources,
            disadvantageSources = disadvantageSources,
            exhaustionLevel = sheet.exhaustionLevel,
            halflingLuck = sheet.speciesId == "srd:species.halfling",
        )
        return TabletopRollRecord(
            label = label,
            category = "CHECK",
            total = roll.total,
            breakdown = formatD20(roll, showTarget = dc > 0),
            d20 = roll,
            timestampEpochMs = timestampEpochMs,
        )
    }

    fun rollSkillCheck(
        sheet: CharacterSheet,
        skill: Skill,
        advantageSources: Int = 0,
        disadvantageSources: Int = 0,
        dc: Int = 0,
        timestampEpochMs: Long = 0L,
    ): TabletopRollRecord {
        val label = "${skill.displayName()} (${skill.ability.name})"
        val mod = sheet.skillBonus(skill)
        val roll = roller.rollD20Test(
            label = label,
            kind = D20TestKind.ABILITY_CHECK,
            modifier = mod,
            targetNumber = dc,
            advantageSources = advantageSources,
            disadvantageSources = disadvantageSources,
            exhaustionLevel = sheet.exhaustionLevel,
            halflingLuck = sheet.speciesId == "srd:species.halfling",
        )
        return TabletopRollRecord(
            label = label,
            category = "SKILL",
            total = roll.total,
            breakdown = formatD20(roll, showTarget = dc > 0),
            d20 = roll,
            timestampEpochMs = timestampEpochMs,
        )
    }

    fun rollSavingThrow(
        sheet: CharacterSheet,
        ability: Ability,
        pack: ContentPack,
        advantageSources: Int = 0,
        disadvantageSources: Int = 0,
        dc: Int = 0,
        timestampEpochMs: Long = 0L,
    ): TabletopRollRecord {
        val label = "${ability.name} Save"
        val mod = sheet.savingThrowBonus(ability, pack)
        val roll = roller.rollD20Test(
            label = label,
            kind = D20TestKind.SAVING_THROW,
            modifier = mod,
            targetNumber = dc,
            advantageSources = advantageSources,
            disadvantageSources = disadvantageSources,
            exhaustionLevel = sheet.exhaustionLevel,
            halflingLuck = sheet.speciesId == "srd:species.halfling",
        )
        return TabletopRollRecord(
            label = label,
            category = "SAVE",
            total = roll.total,
            breakdown = formatD20(roll, showTarget = dc > 0),
            d20 = roll,
            timestampEpochMs = timestampEpochMs,
        )
    }

    fun rollInitiative(
        sheet: CharacterSheet,
        advantageSources: Int = 0,
        disadvantageSources: Int = 0,
        timestampEpochMs: Long = 0L,
    ): TabletopRollRecord {
        val label = "${sheet.name} Initiative"
        val roll = roller.rollD20Test(
            label = label,
            kind = D20TestKind.ABILITY_CHECK,
            modifier = sheet.initiativeBonus(),
            targetNumber = 0,
            advantageSources = advantageSources,
            disadvantageSources = disadvantageSources,
            exhaustionLevel = sheet.exhaustionLevel,
            halflingLuck = sheet.speciesId == "srd:species.halfling",
        )
        return TabletopRollRecord(
            label = label,
            category = "INITIATIVE",
            total = roll.total,
            breakdown = formatD20(roll, showTarget = false),
            d20 = roll,
            timestampEpochMs = timestampEpochMs,
        )
    }

    fun rollDeathSave(
        sheet: CharacterSheet,
        timestampEpochMs: Long = 0L,
    ): Pair<TabletopRollRecord, DeathSaveOutcome> {
        val roll = roller.rollD20Test(
            label = "Death Save",
            kind = D20TestKind.SAVING_THROW,
            modifier = 0,
            targetNumber = 10,
            halflingLuck = sheet.speciesId == "srd:species.halfling",
        )
        val (_, outcome) = sheet.recordDeathSave(roll.chosenD20)
        val record = TabletopRollRecord(
            label = "Death Save",
            category = "DEATH_SAVE",
            total = roll.chosenD20,
            breakdown = "Death Save: d20 [${roll.chosenD20}] → ${outcome.name.replace('_', ' ')}",
            d20 = roll,
            timestampEpochMs = timestampEpochMs,
        )
        return record to outcome
    }

    fun rollWeaponAttack(
        sheet: CharacterSheet,
        weaponId: String,
        pack: ContentPack,
        targetAc: Int = 0,
        advantageSources: Int = 0,
        disadvantageSources: Int = 0,
        versatile: Boolean = false,
        timestampEpochMs: Long = 0L,
    ): Pair<TabletopRollRecord, TabletopRollRecord> {
        val weapon = pack.weapons.getValue(weaponId)
        val ability = sheet.weaponAttackAbility(weaponId, pack)
        val toHit = sheet.weaponAttackBonus(weaponId, pack)
        val critThreshold = championCritThreshold(sheet)
        val attackRoll = roller.rollD20Test(
            label = "${weapon.name} Attack",
            kind = D20TestKind.ATTACK_ROLL,
            modifier = toHit,
            targetNumber = targetAc,
            advantageSources = advantageSources,
            disadvantageSources = disadvantageSources,
            exhaustionLevel = sheet.exhaustionLevel,
            critThreshold = critThreshold,
            halflingLuck = sheet.speciesId == "srd:species.halfling",
        )
        val dmgExpr = if (versatile && weapon.versatileDice != null) weapon.versatileDice else weapon.damageDice
        val dmgBonus = sheet.abilityMod(ability)
        val damage = roller.rollExpression(
            expr = dmgExpr,
            extraFlatBonus = dmgBonus,
            criticalHit = attackRoll.isCriticalHit,
        )
        val attackRec = TabletopRollRecord(
            label = "${weapon.name} Attack",
            category = "ATTACK",
            total = attackRoll.total,
            breakdown = formatD20(attackRoll, showTarget = targetAc > 0),
            d20 = attackRoll,
            timestampEpochMs = timestampEpochMs,
        )
        val dmgRec = TabletopRollRecord(
            label = "${weapon.name} Damage",
            category = "DAMAGE",
            total = damage.total,
            breakdown = "${weapon.name} Damage (${weapon.damageType.displayName()}): ${damage.formatMath()}",
            dice = damage,
            timestampEpochMs = timestampEpochMs,
        )
        return attackRec to dmgRec
    }

    fun rollCustomWeaponAttack(
        sheet: CharacterSheet,
        weapon: CustomWeaponEntry,
        targetAc: Int = 0,
        advantageSources: Int = 0,
        disadvantageSources: Int = 0,
        timestampEpochMs: Long = 0L,
    ): Pair<TabletopRollRecord, TabletopRollRecord> {
        val toHit = sheet.customWeaponAttackBonus(weapon)
        val attackRoll = roller.rollD20Test(
            label = "${weapon.name} Attack",
            kind = D20TestKind.ATTACK_ROLL,
            modifier = toHit,
            targetNumber = targetAc,
            advantageSources = advantageSources,
            disadvantageSources = disadvantageSources,
            exhaustionLevel = sheet.exhaustionLevel,
            critThreshold = championCritThreshold(sheet),
            halflingLuck = sheet.speciesId == "srd:species.halfling",
        )
        val dmgBonus = (weapon.attackAbility?.let { sheet.abilityMod(it) } ?: 0) + weapon.flatDamageBonus
        val damage = roller.rollExpression(
            expr = weapon.damageDice,
            extraFlatBonus = dmgBonus,
            criticalHit = attackRoll.isCriticalHit,
        )
        val attackRec = TabletopRollRecord(
            label = "${weapon.name} Attack",
            category = "ATTACK",
            total = attackRoll.total,
            breakdown = formatD20(attackRoll, showTarget = targetAc > 0),
            d20 = attackRoll,
            timestampEpochMs = timestampEpochMs,
        )
        val dmgRec = TabletopRollRecord(
            label = "${weapon.name} Damage",
            category = "DAMAGE",
            total = damage.total,
            breakdown = "${weapon.name} Damage (${weapon.damageType.displayName()}): ${damage.formatMath()}",
            dice = damage,
            timestampEpochMs = timestampEpochMs,
        )
        return attackRec to dmgRec
    }

    fun rollCustomExpression(
        label: String,
        expression: String,
        bonus: Int = 0,
        timestampEpochMs: Long = 0L,
    ): TabletopRollRecord {
        val result = roller.rollExpression(expr = expression, extraFlatBonus = bonus)
        return TabletopRollRecord(
            label = label,
            category = "CUSTOM",
            total = result.total,
            breakdown = "$label: ${result.formatMath()}",
            dice = result,
            timestampEpochMs = timestampEpochMs,
        )
    }

    fun rollMonsterAttack(
        monster: MonsterDef,
        actionLabel: String,
        toHitBonus: Int,
        damageDice: String? = null,
        targetAc: Int = 0,
        advantageSources: Int = 0,
        disadvantageSources: Int = 0,
        timestampEpochMs: Long = 0L,
    ): Pair<TabletopRollRecord, TabletopRollRecord?> {
        val label = "${monster.name} — $actionLabel"
        val attackRoll = roller.rollD20Test(
            label = label,
            kind = D20TestKind.ATTACK_ROLL,
            modifier = toHitBonus,
            targetNumber = targetAc,
            advantageSources = advantageSources,
            disadvantageSources = disadvantageSources,
        )
        val attackRec = TabletopRollRecord(
            label = label,
            category = "MONSTER_ATTACK",
            total = attackRoll.total,
            breakdown = formatD20(attackRoll, showTarget = targetAc > 0),
            d20 = attackRoll,
            timestampEpochMs = timestampEpochMs,
        )
        val dmgRec = damageDice?.takeIf { it.isNotBlank() }?.let { expr ->
            val damage = roller.rollExpression(expr = expr, criticalHit = attackRoll.isCriticalHit)
            TabletopRollRecord(
                label = "${monster.name} — $actionLabel Damage",
                category = "MONSTER_DAMAGE",
                total = damage.total,
                breakdown = "${monster.name} $actionLabel Damage: ${damage.formatMath()}",
                dice = damage,
                timestampEpochMs = timestampEpochMs,
            )
        }
        return attackRec to dmgRec
    }

    private fun championCritThreshold(sheet: CharacterSheet): Int = when {
        sheet.classId == "srd:class.fighter" && sheet.subclassId == "srd:subclass.champion" && sheet.level >= 15 -> 18
        sheet.classId == "srd:class.fighter" && sheet.subclassId == "srd:subclass.champion" && sheet.level >= 3 -> 19
        else -> 20
    }

    private fun formatD20(roll: D20RollBreakdown, showTarget: Boolean): String {
        if (showTarget) return roll.formatMath()
        val rollTag = when (roll.advantageState) {
            AdvantageState.STRAIGHT -> if (roll.rawRolls.size > 1) "d20 ${roll.rawRolls} → [${roll.chosenD20}]" else "d20 [${roll.chosenD20}]"
            AdvantageState.ADVANTAGE -> "2d20kh1 ${roll.rawRolls} → [${roll.chosenD20}]"
            AdvantageState.DISADVANTAGE -> "2d20kl1 ${roll.rawRolls} → [${roll.chosenD20}]"
        }
        val modTag = if (roll.modifier >= 0) "+${roll.modifier}" else "${roll.modifier}"
        val exhTag = if (roll.exhaustionPenalty > 0) " - Exhaustion [${roll.exhaustionPenalty}]" else ""
        val critTag = when (roll.outcome) {
            D20Outcome.CRIT_HIT -> " [NAT ${roll.chosenD20}]"
            D20Outcome.CRIT_MISS -> " [NAT 1]"
            else -> ""
        }
        val luckTag = if (roll.rerolledWithHalflingLuck) " [Halfling Luck]" else ""
        return "${roll.label}: $rollTag ($modTag)$exhTag = ${roll.total}$critTag$luckTag"
    }
}
