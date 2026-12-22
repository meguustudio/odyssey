package tech.meguustudio.odyssey.engine.combat

import tech.meguustudio.odyssey.engine.pack.ApplyConditionEffect
import tech.meguustudio.odyssey.engine.pack.MonsterActionDef
import tech.meguustudio.odyssey.engine.pack.MonsterDef
import tech.meguustudio.odyssey.engine.rules.AiArchetype
import tech.meguustudio.odyssey.engine.rules.Zone

internal object MonsterAiPlanner {
    data class MonsterPlan(
        val moveDirection: Int,
        val usesNimbleEscapeDisengage: Boolean,
        val action: MonsterActionDef?,
    )

    fun choosePlan(
        state: CombatState,
        enemy: Combatant,
        mon: MonsterDef,
        availableActions: List<MonsterActionDef>,
        target: Combatant,
    ): MonsterPlan {
        val hasNimbleEscape = mon.traits.any { it.id == "nimble_escape" }
        val rangedAction = availableActions.firstOrNull { it.attackType == "RANGED_WEAPON" || it.rangeZone != Zone.ENGAGED }
        val meleeAction = availableActions.firstOrNull { it.rangeZone == Zone.ENGAGED && it.attackType != "SAVING_THROW" }
        val saveAction = availableActions.firstOrNull { it.attackType == "SAVING_THROW" }

        return when (mon.aiArchetype) {
            AiArchetype.SKIRMISHER -> {
                if (enemy.zone == Zone.ENGAGED && (enemy.isBloodied || hasNimbleEscape) && rangedAction != null && hasNimbleEscape) {
                    MonsterPlan(moveDirection = 1, usesNimbleEscapeDisengage = true, action = rangedAction)
                } else if (enemy.zone != Zone.ENGAGED && rangedAction != null && enemy.zone.withinRange(rangedAction.rangeZone)) {
                    MonsterPlan(moveDirection = 0, usesNimbleEscapeDisengage = false, action = rangedAction)
                } else {
                    val inRange = availableActions.firstOrNull { enemy.zone.withinRange(it.rangeZone) }
                    if (inRange != null) {
                        MonsterPlan(0, false, inRange)
                    } else {
                        MonsterPlan(-1, false, meleeAction ?: rangedAction)
                    }
                }
            }
            AiArchetype.AMBUSHER -> {
                if (saveAction != null && enemy.zone.withinRange(saveAction.rangeZone)) {
                    val condApplied = saveAction.effects.filterIsInstance<ApplyConditionEffect>().firstOrNull()?.condition
                    if (condApplied == null || condApplied !in target.conditions) {
                        return MonsterPlan(0, false, saveAction)
                    }
                }
                val preferCondAction = availableActions.firstOrNull { act ->
                    enemy.zone.withinRange(act.rangeZone) &&
                        act.effects.filterIsInstance<ApplyConditionEffect>().any { it.condition !in target.conditions }
                }
                if (preferCondAction != null) {
                    MonsterPlan(0, false, preferCondAction)
                } else {
                    val inRange = meleeAction?.takeIf { enemy.zone.withinRange(it.rangeZone) }
                        ?: availableActions.firstOrNull { enemy.zone.withinRange(it.rangeZone) }
                    if (inRange != null) MonsterPlan(0, false, inRange) else MonsterPlan(-1, false, meleeAction ?: availableActions.firstOrNull())
                }
            }
            AiArchetype.BRUTE, AiArchetype.PACK_HUNTER -> {
                val preferredMelee = meleeAction ?: availableActions.firstOrNull { it.attackType != "RANGED_WEAPON" }
                if (preferredMelee != null && !enemy.zone.withinRange(preferredMelee.rangeZone)) {
                    MonsterPlan(-1, false, preferredMelee)
                } else {
                    val inRange = preferredMelee ?: availableActions.firstOrNull { enemy.zone.withinRange(it.rangeZone) }
                    MonsterPlan(0, false, inRange)
                }
            }
        }
    }

    fun selectTarget(state: CombatState): Combatant? {
        val living = state.partyMembers.filter { it.isAlive }
        if (living.isNotEmpty()) return living.first()
        return state.partyMembers.firstOrNull { !it.isDead }
    }
}
