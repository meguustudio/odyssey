package tech.meguustudio.odyssey.engine.pack

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import tech.meguustudio.odyssey.engine.rules.*

@Serializable
enum class PackType {
    CORE_RULESET,
    HOMEBREW_EXPANSION,
    LOCALE_OVERLAY,
    STORY_CAMPAIGN,
}

@Serializable
data class PackManifest(
    val schemaVersion: String = "2.0",
    val packId: String,
    val packType: PackType,
    val name: String,
    val version: String,
    val author: String,
    val license: String,
    val attribution: String,
    val rulesetVersion: String = "srd-5.2.1",
    val locale: String = "en",
    val dependencies: List<String> = emptyList(),
    val files: Map<String, String> = emptyMap(),
)

@Serializable
sealed interface EffectSpec

@Serializable
@SerialName("DAMAGE")
data class DamageEffect(
    val dice: String,
    val damageType: DamageType,
    val flatBonus: Int = 0,
    val addAbilityMod: Boolean = false,
    val halfOnSave: Boolean = false,
    val cantripScales: Boolean = false,
    val upcastDicePerSlot: String? = null,
    val bonusDiceIfAdvantage: String? = null,
) : EffectSpec

@Serializable
@SerialName("HEAL")
data class HealEffect(
    val dice: String,
    val flatBonus: Int = 0,
    val addAbilityMod: Boolean = false,
    val upcastDicePerSlot: String? = null,
    val targetTempHp: Boolean = false,
) : EffectSpec

@Serializable
@SerialName("APPLY_CONDITION")
data class ApplyConditionEffect(
    val condition: Condition,
    val durationTurns: Int = 1,
    val saveAbility: Ability? = null,
    val saveDc: Int? = null,
    val repeatSaveAbility: Ability? = null,
) : EffectSpec

@Serializable
@SerialName("REMOVE_CONDITION")
data class RemoveConditionEffect(
    val conditions: List<Condition>,
) : EffectSpec

@Serializable
@SerialName("MODIFY_AC")
data class ModifyAcEffect(
    val mode: String,
    val value: Int,
    val formula: String? = null,
    val durationTurns: Int = 1,
) : EffectSpec

@Serializable
@SerialName("MODIFY_ROLL")
data class ModifyRollEffect(
    val appliesTo: String,
    val bonusDice: String? = null,
    val flatBonus: Int = 0,
    val advantageState: String? = null,
    val uses: Int? = null,
    val durationTurns: Int = 1,
) : EffectSpec

@Serializable
@SerialName("MOVE_ZONE")
data class MoveZoneEffect(
    val direction: String,
    val zoneDelta: Int = 1,
    val provokesOA: Boolean = false,
    val onlyOnFailedSave: Boolean = false,
) : EffectSpec

@Serializable
@SerialName("RESOURCE_MOD")
data class ResourceModEffect(
    val resourceId: String,
    val delta: Int,
) : EffectSpec

@Serializable
@SerialName("RULE_HOOK")
data class RuleHookEffect(
    val hookId: String,
    val params: Map<String, String> = emptyMap(),
) : EffectSpec

@Serializable
data class NamedTextEntry(
    val id: String = "",
    val name: String,
    val description: String,
)

@Serializable
data class FeatureDescriptionDef(
    val id: String,
    val name: String,
    val level: Int,
    val description: String,
)

@Serializable
data class SubclassDef(
    val id: String,
    val name: String,
    val unlockLevel: Int = 3,
    val description: String = "",
    val featuresByLevel: Map<Int, List<String>> = emptyMap(),
    val featureDescriptions: Map<String, FeatureDescriptionDef> = emptyMap(),
    val alwaysPreparedSpellsByLevel: Map<Int, List<String>> = emptyMap(),
)

@Serializable
data class ClassDef(
    val id: String,
    val name: String,
    val hitDie: Int,
    val fixedHpPerLevel: Int,
    val primaryAbilities: List<Ability>,
    val savingThrows: List<Ability>,
    val armorTraining: List<ArmorCategory> = emptyList(),
    val weaponProficiencies: List<String> = emptyList(),
    val skillChoiceCount: Int = 2,
    val skillPool: List<Skill> = emptyList(),
    val weaponMasteryCountByLevel: Map<Int, Int> = emptyMap(),
    val spellcastingAbility: Ability? = null,
    val spellSlotsByLevel: Map<Int, Map<Int, Int>> = emptyMap(),
    val cantripsKnownByLevel: Map<Int, Int> = emptyMap(),
    val preparedSpellsByLevel: Map<Int, Int> = emptyMap(),
    val classTableColumns: Map<String, Map<Int, String>> = emptyMap(),
    val featuresByLevel: Map<Int, List<String>> = emptyMap(),
    val featureDescriptions: Map<String, FeatureDescriptionDef> = emptyMap(),
    val subclasses: List<SubclassDef> = emptyList(),
    val startingEquipmentIds: List<String> = emptyList(),
    val description: String = "",
    val isArenaSupported: Boolean = false,
    val glossaryRefs: List<String> = emptyList(),
)

@Serializable
data class SpeciesLineageDef(
    val id: String,
    val name: String,
    val description: String = "",
)

@Serializable
data class SpeciesDef(
    val id: String,
    val name: String,
    val creatureType: CreatureType = CreatureType.HUMANOID,
    val size: CreatureSize = CreatureSize.MEDIUM,
    val speedFt: Int = 30,
    val darkvisionFt: Int = 0,
    val hpBonusPerLevel: Int = 0,
    val damageResistances: List<DamageType> = emptyList(),
    val traitIds: List<String> = emptyList(),
    val traits: List<NamedTextEntry> = emptyList(),
    val lineages: List<SpeciesLineageDef> = emptyList(),
    val summary: String = "",
    val glossaryRefs: List<String> = emptyList(),
)

@Serializable
data class BackgroundDef(
    val id: String,
    val name: String,
    val abilityScoreOptions: List<Ability>,
    val originFeatId: String,
    val skillProficiencies: List<Skill>,
    val toolProficiency: String = "",
    val startingEquipmentIds: List<String> = emptyList(),
    val startingGoldGp: Int = 0,
    val equipmentSummary: String = "",
    val description: String = "",
)

@Serializable
data class FeatDef(
    val id: String,
    val name: String,
    val category: String,
    val prerequisite: String = "",
    val repeatable: Boolean = false,
    val hookId: String = "",
    val summary: String = "",
    val description: String = "",
)

@Serializable
data class WeaponDef(
    val id: String,
    val name: String,
    val category: WeaponCategory,
    val attackRange: AttackRange,
    val maxZone: Zone,
    val damageDice: String,
    val versatileDice: String? = null,
    val damageType: DamageType,
    val properties: List<WeaponProperty> = emptyList(),
    val mastery: WeaponMastery,
    val costGp: Double = 0.0,
    val weightLb: Double = 0.0,
    val glossaryRefs: List<String> = emptyList(),
)

@Serializable
data class ArmorDef(
    val id: String,
    val name: String,
    val category: ArmorCategory,
    val baseAc: Int,
    val maxDexBonus: Int? = null,
    val minStrength: Int? = null,
    val stealthDisadvantage: Boolean = false,
    val costGp: Double = 0.0,
    val weightLb: Double = 0.0,
)

@Serializable
data class ConsumableDef(
    val id: String,
    val name: String,
    val actionType: ActionType,
    val costGp: Double = 0.0,
    val effects: List<EffectSpec> = emptyList(),
    val summary: String = "",
    val glossaryRefs: List<String> = emptyList(),
)

@Serializable
data class GearDef(
    val id: String,
    val name: String,
    val costGp: Double = 0.0,
    val costText: String = "",
    val weightLb: Double = 0.0,
    val weightText: String = "",
    val description: String = "",
)

@Serializable
data class ToolDef(
    val id: String,
    val name: String,
    val category: String = "",
    val ability: Ability? = null,
    val costGp: Double = 0.0,
    val costText: String = "",
    val weightLb: Double = 0.0,
    val weightText: String = "",
    val utilize: String = "",
    val craft: String = "",
    val variants: String = "",
    val description: String = "",
)

@Serializable
data class EquipmentCatalog(
    val weapons: List<WeaponDef> = emptyList(),
    val armor: List<ArmorDef> = emptyList(),
    val consumables: List<ConsumableDef> = emptyList(),
    val gear: List<GearDef> = emptyList(),
    val tools: List<ToolDef> = emptyList(),
)

@Serializable
data class MagicItemDef(
    val id: String,
    val name: String,
    val category: String,
    val itemType: String = "",
    val rarity: String,
    val requiresAttunement: Boolean = false,
    val attunementNote: String = "",
    val description: String = "",
    val glossaryRefs: List<String> = emptyList(),
)

@Serializable
data class SpellResolution(
    val kind: String,
    val range: String? = null,
    val ability: Ability? = null,
    val ignoresCover: Boolean = false,
    val rayCount: Int = 1,
)

@Serializable
data class SpellCombatSpec(
    val castingTime: ActionType,
    val rangeZone: String,
    val targetType: String,
    val targetCreatureTypes: List<CreatureType> = emptyList(),
    val resolution: SpellResolution,
    val effects: List<EffectSpec> = emptyList(),
)

@Serializable
data class SpellDef(
    val id: String,
    val name: String,
    val level: Int,
    val school: SpellSchool,
    val classes: List<String>,
    val castingTimeText: String = "",
    val rangeText: String = "",
    val componentsText: String = "",
    val durationText: String = "",
    val concentration: Boolean = false,
    val ritual: Boolean = false,
    val description: String = "",
    val higherLevelText: String = "",
    val summary: String = "",
    val glossaryRefs: List<String> = emptyList(),
    val combatSpec: SpellCombatSpec? = null,
) {
    val isCombatExecutable: Boolean get() = combatSpec != null
    val castingTime: ActionType get() = combatSpec?.castingTime ?: ActionType.ACTION
    val rangeZone: String get() = combatSpec?.rangeZone ?: "NEAR"
    val targetType: String get() = combatSpec?.targetType ?: "SINGLE_ENEMY"
    val targetCreatureTypes: List<CreatureType> get() = combatSpec?.targetCreatureTypes ?: emptyList()
    val resolution: SpellResolution get() = combatSpec?.resolution ?: SpellResolution(kind = "AUTOMATIC")
    val effects: List<EffectSpec> get() = combatSpec?.effects ?: emptyList()
}

@Serializable
data class MonsterTraitDef(
    val id: String,
    val name: String = "",
    val params: Map<String, String> = emptyMap(),
)

@Serializable
data class MonsterActionDef(
    val id: String,
    val name: String,
    val attackType: String,
    val rangeZone: Zone,
    val toHitBonus: Int = 0,
    val saveAbility: Ability? = null,
    val saveDc: Int? = null,
    val targetType: String = "SINGLE",
    val rechargeMin: Int? = null,
    val effects: List<EffectSpec> = emptyList(),
)

@Serializable
data class StatBlockEntry(
    val name: String,
    val text: String,
)

@Serializable
data class MonsterCombatSpec(
    val multiattackCount: Int = 1,
    val aiArchetype: AiArchetype = AiArchetype.BRUTE,
    val traits: List<MonsterTraitDef> = emptyList(),
    val actions: List<MonsterActionDef> = emptyList(),
)

@Serializable
data class MonsterDef(
    val id: String,
    val name: String,
    val size: CreatureSize,
    val creatureType: CreatureType,
    val subtype: String = "",
    val alignment: String = "",
    val ac: Int,
    val acNote: String = "",
    val initiativeBonus: Int = 0,
    val hpAverage: Int,
    val hpDice: String,
    val speedFt: Int = 30,
    val speedText: String = "",
    val abilities: Map<Ability, Int>,
    val savingThrows: Map<Ability, Int> = emptyMap(),
    val skills: Map<Skill, Int> = emptyMap(),
    val damageResistances: List<DamageType> = emptyList(),
    val damageVulnerabilities: List<DamageType> = emptyList(),
    val damageImmunities: List<DamageType> = emptyList(),
    val conditionImmunities: List<Condition> = emptyList(),
    val gearText: String = "",
    val sensesText: String = "",
    val passivePerception: Int = 10,
    val languages: String = "",
    val cr: String,
    val xp: Int,
    val proficiencyBonus: Int = 2,
    val habitat: String = "",
    val treasure: String = "",
    val isAnimal: Boolean = false,
    val traitEntries: List<StatBlockEntry> = emptyList(),
    val actionEntries: List<StatBlockEntry> = emptyList(),
    val bonusActionEntries: List<StatBlockEntry> = emptyList(),
    val reactionEntries: List<StatBlockEntry> = emptyList(),
    val legendaryActionHeader: String = "",
    val legendaryActionEntries: List<StatBlockEntry> = emptyList(),
    val combatSpec: MonsterCombatSpec? = null,
) {
    val isCombatExecutable: Boolean get() = combatSpec != null
    val multiattackCount: Int get() = combatSpec?.multiattackCount ?: 1
    val aiArchetype: AiArchetype get() = combatSpec?.aiArchetype ?: AiArchetype.BRUTE
    val traits: List<MonsterTraitDef> get() = combatSpec?.traits ?: emptyList()
    val actions: List<MonsterActionDef> get() = combatSpec?.actions ?: emptyList()
}

@Serializable
data class GlossaryEntry(
    val id: String,
    val term: String,
    val category: String,
    val shortTooltip: String,
    val tabletopTip: String = "",
    val description: String = "",
    val srdReference: String = "",
)

@Serializable
data class TerrainPresetDef(
    val id: String,
    val name: String,
    val flavorText: String,
    val terrainTags: List<TerrainTag> = emptyList(),
    val startingEnemyZone: Zone = Zone.NEAR,
)

@Serializable
data class DungeonEventOptionDef(
    val id: String,
    val label: String,
    val skill: Skill,
    val dc: Int,
    val successGold: Int = 0,
    val successXp: Int = 0,
    val successItemId: String? = null,
    val grantsHeroicInspiration: Boolean = false,
    val failureDamageDice: String? = null,
    val failureDamageType: DamageType? = null,
)

@Serializable
data class DungeonEventDef(
    val id: String,
    val title: String,
    val promptText: String,
    val options: List<DungeonEventOptionDef>,
)

@Serializable
data class PregenHeroDef(
    val id: String,
    val name: String,
    val classId: String,
    val speciesId: String,
    val backgroundId: String,
    val baseAbilities: Map<Ability, Int>,
    val backgroundBonuses: Map<Ability, Int>,
    val fightingStyleId: String? = null,
    val activeMasteryWeapons: List<String> = emptyList(),
    val preparedSpellIds: List<String> = emptyList(),
    val speciesLineageId: String? = null,
    val speciesSpellAbility: Ability? = null,
)

@Serializable
data class LootEntryDef(
    val itemId: String,
    val weight: Int = 1,
    val quantity: Int = 1,
)

@Serializable
data class LootTableDef(
    val id: String,
    val minFloor: Int = 1,
    val maxFloor: Int = 99,
    val goldDice: String = "2d6",
    val guaranteedGold: Int = 0,
    val entries: List<LootEntryDef> = emptyList(),
)

@Serializable
data class EncounterCatalog(
    val terrainPresets: List<TerrainPresetDef> = emptyList(),
    val dungeonEvents: List<DungeonEventDef> = emptyList(),
    val pregenHeroes: List<PregenHeroDef> = emptyList(),
    val lootTables: List<LootTableDef> = emptyList(),
)

@Serializable
data class TextOverlay(
    val name: String? = null,
    val title: String? = null,
    val term: String? = null,
    val summary: String? = null,
    val description: String? = null,
    val shortTooltip: String? = null,
    val tabletopTip: String? = null,
    val higherLevelText: String? = null,
    val prerequisite: String? = null,
    val castingTimeText: String? = null,
    val rangeText: String? = null,
    val componentsText: String? = null,
    val durationText: String? = null,
    val equipmentSummary: String? = null,
    val srdReference: String? = null,
    val flavorText: String? = null,
    val promptText: String? = null,
)

@Serializable
data class EquipmentOverlay(
    val weapons: Map<String, TextOverlay> = emptyMap(),
    val armor: Map<String, TextOverlay> = emptyMap(),
    val consumables: Map<String, TextOverlay> = emptyMap(),
    val gear: Map<String, TextOverlay> = emptyMap(),
    val tools: Map<String, TextOverlay> = emptyMap(),
)

data class LocaleOverlayPack(
    val manifest: PackManifest,
    val classes: Map<String, TextOverlay> = emptyMap(),
    val species: Map<String, TextOverlay> = emptyMap(),
    val backgrounds: Map<String, TextOverlay> = emptyMap(),
    val feats: Map<String, TextOverlay> = emptyMap(),
    val equipment: EquipmentOverlay = EquipmentOverlay(),
    val magicItems: Map<String, TextOverlay> = emptyMap(),
    val spells: Map<String, TextOverlay> = emptyMap(),
    val monsters: Map<String, TextOverlay> = emptyMap(),
    val glossary: Map<String, TextOverlay> = emptyMap(),
)

data class PartialContentPack(
    val manifest: PackManifest,
    val classes: Map<String, ClassDef> = emptyMap(),
    val species: Map<String, SpeciesDef> = emptyMap(),
    val backgrounds: Map<String, BackgroundDef> = emptyMap(),
    val feats: Map<String, FeatDef> = emptyMap(),
    val weapons: Map<String, WeaponDef> = emptyMap(),
    val armor: Map<String, ArmorDef> = emptyMap(),
    val consumables: Map<String, ConsumableDef> = emptyMap(),
    val gear: Map<String, GearDef> = emptyMap(),
    val tools: Map<String, ToolDef> = emptyMap(),
    val magicItems: Map<String, MagicItemDef> = emptyMap(),
    val spells: Map<String, SpellDef> = emptyMap(),
    val monsters: Map<String, MonsterDef> = emptyMap(),
    val glossary: Map<String, GlossaryEntry> = emptyMap(),
    val encounters: EncounterCatalog = EncounterCatalog(),
)

data class ContentPack(
    val manifest: PackManifest,
    val classes: Map<String, ClassDef>,
    val species: Map<String, SpeciesDef>,
    val backgrounds: Map<String, BackgroundDef>,
    val feats: Map<String, FeatDef>,
    val weapons: Map<String, WeaponDef>,
    val armor: Map<String, ArmorDef>,
    val consumables: Map<String, ConsumableDef>,
    val gear: Map<String, GearDef> = emptyMap(),
    val tools: Map<String, ToolDef> = emptyMap(),
    val magicItems: Map<String, MagicItemDef> = emptyMap(),
    val spells: Map<String, SpellDef>,
    val monsters: Map<String, MonsterDef>,
    val glossary: Map<String, GlossaryEntry>,
    val encounters: EncounterCatalog,
) {
    val arenaClasses: Map<String, ClassDef> get() = classes.filterValues { it.isArenaSupported }
    val arenaMonsters: Map<String, MonsterDef> get() = monsters.filterValues { it.isCombatExecutable }
    val arenaSpells: Map<String, SpellDef> get() = spells.filterValues { it.isCombatExecutable }

    fun hasItem(id: String): Boolean =
        id in weapons || id in armor || id in consumables || id in gear || id in tools || id in magicItems
}

data class MergedContentPack(
    val content: ContentPack,
    val appliedPacks: List<PackManifest>,
    val provenance: Map<String, String>,
) {
    fun sourcePackFor(category: String, entityId: String): String? = provenance["$category:$entityId"]
}
