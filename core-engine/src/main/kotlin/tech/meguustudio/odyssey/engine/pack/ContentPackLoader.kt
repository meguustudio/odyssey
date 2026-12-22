package tech.meguustudio.odyssey.engine.pack

import kotlinx.serialization.json.Json

data class ValidationError(
    val source: String,
    val message: String,
)

object ContentPackLoader {
    const val SUPPORTED_SCHEMA_VERSION = "2.0"

    val json: Json = Json {
        ignoreUnknownKeys = false
        isLenient = false
        classDiscriminator = "type"
    }

    fun decodeManifest(manifestRaw: String): PackManifest =
        json.decodeFromString<PackManifest>(manifestRaw)

    fun loadFromJsonMap(files: Map<String, String>): ContentPack {
        val manifestRaw = files["manifest.json"]
            ?: throw IllegalArgumentException("Missing required manifest.json in content pack")
        val manifest = decodeManifest(manifestRaw)

        fun requireFile(key: String): String {
            val path = manifest.files[key]
                ?: throw IllegalArgumentException("Manifest missing file mapping for '$key'")
            return files[path]
                ?: throw IllegalArgumentException("Content pack missing file '$path' (mapped from '$key')")
        }

        val classes = json.decodeFromString<List<ClassDef>>(requireFile("classes")).associateBy { it.id }
        val species = json.decodeFromString<List<SpeciesDef>>(requireFile("species")).associateBy { it.id }
        val backgrounds = json.decodeFromString<List<BackgroundDef>>(requireFile("backgrounds")).associateBy { it.id }
        val feats = json.decodeFromString<List<FeatDef>>(requireFile("feats")).associateBy { it.id }
        val equipment = json.decodeFromString<EquipmentCatalog>(requireFile("equipment"))
        val magicItems = json.decodeFromString<List<MagicItemDef>>(requireFile("magicItems")).associateBy { it.id }
        val spells = json.decodeFromString<List<SpellDef>>(requireFile("spells")).associateBy { it.id }
        val monsters = json.decodeFromString<List<MonsterDef>>(requireFile("monsters")).associateBy { it.id }
        val glossary = json.decodeFromString<List<GlossaryEntry>>(requireFile("glossary")).associateBy { it.id }
        val encounters = json.decodeFromString<EncounterCatalog>(requireFile("encounters"))

        return ContentPack(
            manifest = manifest,
            classes = classes,
            species = species,
            backgrounds = backgrounds,
            feats = feats,
            weapons = equipment.weapons.associateBy { it.id },
            armor = equipment.armor.associateBy { it.id },
            consumables = equipment.consumables.associateBy { it.id },
            gear = equipment.gear.associateBy { it.id },
            tools = equipment.tools.associateBy { it.id },
            magicItems = magicItems,
            spells = spells,
            monsters = monsters,
            glossary = glossary,
            encounters = encounters,
        )
    }

    fun loadPartialFromJsonMap(files: Map<String, String>): PartialContentPack {
        val manifestRaw = files["manifest.json"]
            ?: throw IllegalArgumentException("Missing required manifest.json in content pack")
        val manifest = decodeManifest(manifestRaw)

        fun optionalFile(key: String): String? {
            val path = manifest.files[key] ?: return null
            return files[path]
                ?: throw IllegalArgumentException("Content pack missing file '$path' (mapped from '$key')")
        }

        val classes = optionalFile("classes")?.let {
            json.decodeFromString<List<ClassDef>>(it).associateBy { def -> def.id }
        }.orEmpty()
        val species = optionalFile("species")?.let {
            json.decodeFromString<List<SpeciesDef>>(it).associateBy { def -> def.id }
        }.orEmpty()
        val backgrounds = optionalFile("backgrounds")?.let {
            json.decodeFromString<List<BackgroundDef>>(it).associateBy { def -> def.id }
        }.orEmpty()
        val feats = optionalFile("feats")?.let {
            json.decodeFromString<List<FeatDef>>(it).associateBy { def -> def.id }
        }.orEmpty()
        val equipment = optionalFile("equipment")?.let {
            json.decodeFromString<EquipmentCatalog>(it)
        } ?: EquipmentCatalog()
        val magicItems = optionalFile("magicItems")?.let {
            json.decodeFromString<List<MagicItemDef>>(it).associateBy { def -> def.id }
        }.orEmpty()
        val spells = optionalFile("spells")?.let {
            json.decodeFromString<List<SpellDef>>(it).associateBy { def -> def.id }
        }.orEmpty()
        val monsters = optionalFile("monsters")?.let {
            json.decodeFromString<List<MonsterDef>>(it).associateBy { def -> def.id }
        }.orEmpty()
        val glossary = optionalFile("glossary")?.let {
            json.decodeFromString<List<GlossaryEntry>>(it).associateBy { def -> def.id }
        }.orEmpty()
        val encounters = optionalFile("encounters")?.let {
            json.decodeFromString<EncounterCatalog>(it)
        } ?: EncounterCatalog()

        return PartialContentPack(
            manifest = manifest,
            classes = classes,
            species = species,
            backgrounds = backgrounds,
            feats = feats,
            weapons = equipment.weapons.associateBy { it.id },
            armor = equipment.armor.associateBy { it.id },
            consumables = equipment.consumables.associateBy { it.id },
            gear = equipment.gear.associateBy { it.id },
            tools = equipment.tools.associateBy { it.id },
            magicItems = magicItems,
            spells = spells,
            monsters = monsters,
            glossary = glossary,
            encounters = encounters,
        )
    }

    fun loadLocaleOverlayFromJsonMap(files: Map<String, String>): LocaleOverlayPack {
        val manifestRaw = files["manifest.json"]
            ?: throw IllegalArgumentException("Missing required manifest.json in locale overlay pack")
        val manifest = decodeManifest(manifestRaw)

        fun optionalFile(key: String): String? {
            val path = manifest.files[key] ?: return null
            return files[path]
                ?: throw IllegalArgumentException("Locale overlay missing file '$path' (mapped from '$key')")
        }

        return LocaleOverlayPack(
            manifest = manifest,
            classes = optionalFile("classes")?.let { json.decodeFromString<Map<String, TextOverlay>>(it) }.orEmpty(),
            species = optionalFile("species")?.let { json.decodeFromString<Map<String, TextOverlay>>(it) }.orEmpty(),
            backgrounds = optionalFile("backgrounds")?.let { json.decodeFromString<Map<String, TextOverlay>>(it) }.orEmpty(),
            feats = optionalFile("feats")?.let { json.decodeFromString<Map<String, TextOverlay>>(it) }.orEmpty(),
            equipment = optionalFile("equipment")?.let { json.decodeFromString<EquipmentOverlay>(it) } ?: EquipmentOverlay(),
            magicItems = optionalFile("magicItems")?.let { json.decodeFromString<Map<String, TextOverlay>>(it) }.orEmpty(),
            spells = optionalFile("spells")?.let { json.decodeFromString<Map<String, TextOverlay>>(it) }.orEmpty(),
            monsters = optionalFile("monsters")?.let { json.decodeFromString<Map<String, TextOverlay>>(it) }.orEmpty(),
            glossary = optionalFile("glossary")?.let { json.decodeFromString<Map<String, TextOverlay>>(it) }.orEmpty(),
        )
    }

    fun loadFromClasspath(packId: String, classLoader: ClassLoader = ContentPackLoader::class.java.classLoader): ContentPack {
        fun readResource(fileName: String): String {
            val fullPath = "$packId/$fileName"
            val stream = classLoader.getResourceAsStream(fullPath)
                ?: throw IllegalArgumentException("Classpath resource not found: $fullPath")
            return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        }

        val manifestRaw = readResource("manifest.json")
        val manifest = decodeManifest(manifestRaw)
        val fileMap = buildMap {
            put("manifest.json", manifestRaw)
            manifest.files.values.forEach { fileName ->
                put(fileName, readResource(fileName))
            }
        }
        return loadFromJsonMap(fileMap)
    }
}

object ContentPackValidator {
    private const val SUPPORTED_SCHEMA = ContentPackLoader.SUPPORTED_SCHEMA_VERSION
    private val VALID_RANGE_ZONES = setOf("SELF", "ENGAGED", "NEAR", "FAR")
    private val VALID_SPELL_RESOLUTIONS = setOf("AUTOMATIC", "SPELL_ATTACK", "SAVING_THROW")

    fun validate(pack: ContentPack): List<ValidationError> {
        val errors = mutableListOf<ValidationError>()
        validateManifest(pack.manifest, expectedRuleset = null, errors = errors)

        if (pack.manifest.packType == PackType.CORE_RULESET && !pack.manifest.attribution.contains("SRD 5.2.1")) {
            errors += ValidationError("manifest", "Core SRD pack must preserve verbatim SRD 5.2.1 CC-BY-4.0 attribution")
        }

        validateEntries(
            classes = pack.classes,
            species = pack.species,
            backgrounds = pack.backgrounds,
            feats = pack.feats,
            weapons = pack.weapons,
            armor = pack.armor,
            consumables = pack.consumables,
            magicItems = pack.magicItems,
            spells = pack.spells,
            monsters = pack.monsters,
            glossary = pack.glossary,
            encounters = pack.encounters,
            hasClass = { it in pack.classes },
            hasSpecies = { it in pack.species },
            hasBackground = { it in pack.backgrounds },
            hasFeat = { it in pack.feats },
            hasItem = pack::hasItem,
            hasWeapon = { it in pack.weapons },
            hasSpell = { it in pack.spells },
            hasGlossary = { it in pack.glossary },
            errors = errors,
        )
        return errors
    }

    fun validatePartial(partial: PartialContentPack, basePack: ContentPack): List<ValidationError> {
        val errors = mutableListOf<ValidationError>()
        validateManifest(partial.manifest, expectedRuleset = basePack.manifest.rulesetVersion, errors = errors)

        if (partial.manifest.packType == PackType.CORE_RULESET) {
            errors += ValidationError("manifest", "Partial pack cannot declare packType CORE_RULESET")
        }
        if (partial.manifest.packType == PackType.LOCALE_OVERLAY) {
            errors += ValidationError("manifest", "Use loadLocaleOverlayFromJsonMap for LOCALE_OVERLAY packs")
        }

        val knownClasses = basePack.classes.keys + partial.classes.keys
        val knownSpecies = basePack.species.keys + partial.species.keys
        val knownBackgrounds = basePack.backgrounds.keys + partial.backgrounds.keys
        val knownFeats = basePack.feats.keys + partial.feats.keys
        val knownWeapons = basePack.weapons.keys + partial.weapons.keys
        val knownItems = buildSet {
            addAll(basePack.weapons.keys); addAll(partial.weapons.keys)
            addAll(basePack.armor.keys); addAll(partial.armor.keys)
            addAll(basePack.consumables.keys); addAll(partial.consumables.keys)
            addAll(basePack.gear.keys); addAll(partial.gear.keys)
            addAll(basePack.tools.keys); addAll(partial.tools.keys)
            addAll(basePack.magicItems.keys); addAll(partial.magicItems.keys)
        }
        val knownSpells = basePack.spells.keys + partial.spells.keys
        val knownGlossary = basePack.glossary.keys + partial.glossary.keys

        validateEntries(
            classes = partial.classes,
            species = partial.species,
            backgrounds = partial.backgrounds,
            feats = partial.feats,
            weapons = partial.weapons,
            armor = partial.armor,
            consumables = partial.consumables,
            magicItems = partial.magicItems,
            spells = partial.spells,
            monsters = partial.monsters,
            glossary = partial.glossary,
            encounters = partial.encounters,
            hasClass = { it in knownClasses },
            hasSpecies = { it in knownSpecies },
            hasBackground = { it in knownBackgrounds },
            hasFeat = { it in knownFeats },
            hasItem = { it in knownItems },
            hasWeapon = { it in knownWeapons },
            hasSpell = { it in knownSpells },
            hasGlossary = { it in knownGlossary },
            errors = errors,
        )
        return errors
    }

    fun validateLocaleOverlay(overlay: LocaleOverlayPack, basePack: ContentPack): List<ValidationError> {
        val errors = mutableListOf<ValidationError>()
        validateManifest(overlay.manifest, expectedRuleset = basePack.manifest.rulesetVersion, errors = errors)
        if (overlay.manifest.packType != PackType.LOCALE_OVERLAY) {
            errors += ValidationError("manifest", "Locale overlay must declare packType LOCALE_OVERLAY")
        }
        return errors
    }

    private fun validateManifest(
        manifest: PackManifest,
        expectedRuleset: String?,
        errors: MutableList<ValidationError>,
    ) {
        if (manifest.schemaVersion != SUPPORTED_SCHEMA) {
            errors += ValidationError("manifest", "Unsupported schemaVersion '${manifest.schemaVersion}' (expected $SUPPORTED_SCHEMA)")
        }
        if (manifest.rulesetVersion.isBlank()) {
            errors += ValidationError("manifest", "rulesetVersion must not be blank")
        }
        if (expectedRuleset != null && manifest.rulesetVersion != expectedRuleset) {
            errors += ValidationError(
                "manifest",
                "Incompatible rulesetVersion '${manifest.rulesetVersion}' (expected '$expectedRuleset')",
            )
        }
        if (manifest.locale.isBlank()) {
            errors += ValidationError("manifest", "locale must not be blank")
        }
    }

    private fun validateEntries(
        classes: Map<String, ClassDef>,
        species: Map<String, SpeciesDef>,
        backgrounds: Map<String, BackgroundDef>,
        feats: Map<String, FeatDef>,
        weapons: Map<String, WeaponDef>,
        armor: Map<String, ArmorDef>,
        consumables: Map<String, ConsumableDef>,
        magicItems: Map<String, MagicItemDef>,
        spells: Map<String, SpellDef>,
        monsters: Map<String, MonsterDef>,
        glossary: Map<String, GlossaryEntry>,
        encounters: EncounterCatalog,
        hasClass: (String) -> Boolean,
        hasSpecies: (String) -> Boolean,
        hasBackground: (String) -> Boolean,
        hasFeat: (String) -> Boolean,
        hasItem: (String) -> Boolean,
        hasWeapon: (String) -> Boolean,
        hasSpell: (String) -> Boolean,
        hasGlossary: (String) -> Boolean,
        errors: MutableList<ValidationError>,
    ) {
        fun checkGlossary(owner: String, refs: List<String>) {
            refs.forEach { ref ->
                if (!hasGlossary(ref)) {
                    errors += ValidationError(owner, "Dangling glossaryRef '$ref'")
                }
            }
        }

        classes.values.forEach { cls ->
            cls.startingEquipmentIds.forEach { itemId ->
                if (!hasItem(itemId)) {
                    errors += ValidationError(cls.id, "Unknown starting equipment '$itemId'")
                }
            }
            cls.subclasses.forEach { sub ->
                sub.alwaysPreparedSpellsByLevel.values.flatten().forEach { spellId ->
                    if (!hasSpell(spellId)) {
                        errors += ValidationError(sub.id, "Unknown always-prepared spell '$spellId'")
                    }
                }
            }
            checkGlossary(cls.id, cls.glossaryRefs)
        }

        species.values.forEach { sp -> checkGlossary(sp.id, sp.glossaryRefs) }

        backgrounds.values.forEach { bg ->
            if (!hasFeat(bg.originFeatId)) {
                errors += ValidationError(bg.id, "Unknown originFeatId '${bg.originFeatId}'")
            }
            bg.startingEquipmentIds.forEach { itemId ->
                if (!hasItem(itemId)) {
                    errors += ValidationError(bg.id, "Unknown starting equipment '$itemId'")
                }
            }
        }

        feats.values.forEach { f ->
            if (f.name.isBlank()) errors += ValidationError(f.id, "Feat name must not be blank")
        }

        weapons.values.forEach { w -> checkGlossary(w.id, w.glossaryRefs) }
        armor.values.forEach { a ->
            if (a.baseAc <= 0) errors += ValidationError(a.id, "Armor baseAc must be positive")
        }
        consumables.values.forEach { c -> checkGlossary(c.id, c.glossaryRefs) }
        magicItems.values.forEach { item ->
            if (item.rarity.isBlank()) errors += ValidationError(item.id, "Magic item rarity must not be blank")
            checkGlossary(item.id, item.glossaryRefs)
        }

        spells.values.forEach { sp ->
            if (sp.level !in 0..9) {
                errors += ValidationError(sp.id, "Spell level ${sp.level} out of range 0..9")
            }
            sp.classes.forEach { clsId ->
                if (!hasClass(clsId)) {
                    errors += ValidationError(sp.id, "Spell references unknown class '$clsId'")
                }
            }
            sp.combatSpec?.let { spec ->
                if (spec.rangeZone !in VALID_RANGE_ZONES) {
                    errors += ValidationError(sp.id, "Invalid combatSpec rangeZone '${spec.rangeZone}'")
                }
                if (spec.resolution.kind !in VALID_SPELL_RESOLUTIONS) {
                    errors += ValidationError(sp.id, "Invalid combatSpec resolution kind '${spec.resolution.kind}'")
                }
                if (spec.resolution.kind == "SAVING_THROW" && spec.resolution.ability == null) {
                    errors += ValidationError(sp.id, "SAVING_THROW spell combatSpec missing resolution.ability")
                }
            }
            checkGlossary(sp.id, sp.glossaryRefs)
        }

        monsters.values.forEach { mon ->
            if (mon.ac <= 0) errors += ValidationError(mon.id, "Monster AC must be positive")
            if (mon.hpAverage <= 0) errors += ValidationError(mon.id, "Monster hpAverage must be positive")
            if (mon.cr.isBlank()) errors += ValidationError(mon.id, "Monster CR must not be blank")
            mon.combatSpec?.let { spec ->
                if (spec.actions.isEmpty()) {
                    errors += ValidationError(mon.id, "Monster combatSpec must declare at least one action")
                }
            }
        }

        glossary.values.forEach { entry ->
            if (entry.term.isBlank()) errors += ValidationError(entry.id, "Glossary term must not be blank")
        }

        encounters.dungeonEvents.forEach { ev ->
            ev.options.forEach { opt ->
                if (opt.successItemId != null && !hasItem(opt.successItemId)) {
                    errors += ValidationError(ev.id, "Dungeon event option '${opt.id}' references unknown item '${opt.successItemId}'")
                }
            }
        }

        encounters.lootTables.forEach { table ->
            table.entries.forEach { entry ->
                if (!hasItem(entry.itemId)) {
                    errors += ValidationError(table.id, "Loot table '${table.id}' references unknown item '${entry.itemId}'")
                }
            }
        }

        encounters.pregenHeroes.forEach { pregen ->
            if (!hasClass(pregen.classId)) errors += ValidationError(pregen.id, "Unknown classId '${pregen.classId}'")
            if (!hasSpecies(pregen.speciesId)) errors += ValidationError(pregen.id, "Unknown speciesId '${pregen.speciesId}'")
            if (!hasBackground(pregen.backgroundId)) errors += ValidationError(pregen.id, "Unknown backgroundId '${pregen.backgroundId}'")
            if (pregen.fightingStyleId != null && !hasFeat(pregen.fightingStyleId)) {
                errors += ValidationError(pregen.id, "Unknown fightingStyleId '${pregen.fightingStyleId}'")
            }
            pregen.activeMasteryWeapons.forEach { wId ->
                if (!hasWeapon(wId)) errors += ValidationError(pregen.id, "Unknown mastery weapon '$wId'")
            }
            pregen.preparedSpellIds.forEach { sId ->
                if (!hasSpell(sId)) errors += ValidationError(pregen.id, "Unknown prepared spell '$sId'")
            }
        }
    }
}
