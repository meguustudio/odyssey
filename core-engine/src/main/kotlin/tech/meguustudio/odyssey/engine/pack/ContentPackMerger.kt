package tech.meguustudio.odyssey.engine.pack

data class PackMergeResult(
    val merged: MergedContentPack?,
    val errors: List<ValidationError>,
)

object ContentPackMerger {
    /**
     * Merges a core ruleset with expansion/campaign packs followed by locale overlays.
     * Expansions override or add entries by ID; overlays only replace non-null text fields.
     */
    fun merge(
        basePack: ContentPack,
        expansions: List<PartialContentPack> = emptyList(),
        overlays: List<LocaleOverlayPack> = emptyList(),
    ): PackMergeResult {
        val errors = mutableListOf<ValidationError>()
        errors += ContentPackValidator.validate(basePack)
        if (errors.isNotEmpty()) return PackMergeResult(null, errors)

        val classes = basePack.classes.toMutableMap()
        val species = basePack.species.toMutableMap()
        val backgrounds = basePack.backgrounds.toMutableMap()
        val feats = basePack.feats.toMutableMap()
        val weapons = basePack.weapons.toMutableMap()
        val armor = basePack.armor.toMutableMap()
        val consumables = basePack.consumables.toMutableMap()
        val gear = basePack.gear.toMutableMap()
        val tools = basePack.tools.toMutableMap()
        val magicItems = basePack.magicItems.toMutableMap()
        val spells = basePack.spells.toMutableMap()
        val monsters = basePack.monsters.toMutableMap()
        val glossary = basePack.glossary.toMutableMap()
        var encounters = basePack.encounters

        val provenance = mutableMapOf<String, String>()
        val appliedPacks = mutableListOf(basePack.manifest)

        fun record(category: String, id: String, packId: String) {
            provenance["$category:$id"] = packId
        }

        val baseId = basePack.manifest.packId
        classes.keys.forEach { record("class", it, baseId) }
        species.keys.forEach { record("species", it, baseId) }
        backgrounds.keys.forEach { record("background", it, baseId) }
        feats.keys.forEach { record("feat", it, baseId) }
        weapons.keys.forEach { record("weapon", it, baseId) }
        armor.keys.forEach { record("armor", it, baseId) }
        consumables.keys.forEach { record("consumable", it, baseId) }
        gear.keys.forEach { record("gear", it, baseId) }
        tools.keys.forEach { record("tool", it, baseId) }
        magicItems.keys.forEach { record("magicItem", it, baseId) }
        spells.keys.forEach { record("spell", it, baseId) }
        monsters.keys.forEach { record("monster", it, baseId) }
        glossary.keys.forEach { record("glossary", it, baseId) }

        fun snapshotPack(): ContentPack = ContentPack(
            manifest = basePack.manifest,
            classes = classes,
            species = species,
            backgrounds = backgrounds,
            feats = feats,
            weapons = weapons,
            armor = armor,
            consumables = consumables,
            gear = gear,
            tools = tools,
            magicItems = magicItems,
            spells = spells,
            monsters = monsters,
            glossary = glossary,
            encounters = encounters,
        )

        expansions.forEach { partial ->
            val currentSnapshot = snapshotPack()
            val packErrors = ContentPackValidator.validatePartial(partial, currentSnapshot)
            if (packErrors.isNotEmpty()) {
                errors += packErrors.map { ValidationError("${partial.manifest.packId}:${it.source}", it.message) }
                return@forEach
            }

            val packId = partial.manifest.packId
            partial.classes.forEach { (id, def) -> classes[id] = def; record("class", id, packId) }
            partial.species.forEach { (id, def) -> species[id] = def; record("species", id, packId) }
            partial.backgrounds.forEach { (id, def) -> backgrounds[id] = def; record("background", id, packId) }
            partial.feats.forEach { (id, def) -> feats[id] = def; record("feat", id, packId) }
            partial.weapons.forEach { (id, def) -> weapons[id] = def; record("weapon", id, packId) }
            partial.armor.forEach { (id, def) -> armor[id] = def; record("armor", id, packId) }
            partial.consumables.forEach { (id, def) -> consumables[id] = def; record("consumable", id, packId) }
            partial.gear.forEach { (id, def) -> gear[id] = def; record("gear", id, packId) }
            partial.tools.forEach { (id, def) -> tools[id] = def; record("tool", id, packId) }
            partial.magicItems.forEach { (id, def) -> magicItems[id] = def; record("magicItem", id, packId) }
            partial.spells.forEach { (id, def) -> spells[id] = def; record("spell", id, packId) }
            partial.monsters.forEach { (id, def) -> monsters[id] = def; record("monster", id, packId) }
            partial.glossary.forEach { (id, def) -> glossary[id] = def; record("glossary", id, packId) }

            encounters = mergeEncounters(encounters, partial.encounters)
            appliedPacks += partial.manifest
        }

        if (errors.isNotEmpty()) return PackMergeResult(null, errors)

        overlays.forEach { overlay ->
            val currentSnapshot = snapshotPack()
            val overlayErrors = ContentPackValidator.validateLocaleOverlay(overlay, currentSnapshot)
            if (overlayErrors.isNotEmpty()) {
                errors += overlayErrors.map { ValidationError("${overlay.manifest.packId}:${it.source}", it.message) }
                return@forEach
            }

            overlay.classes.forEach { (id, text) ->
                classes[id]?.let { cls ->
                    classes[id] = cls.copy(
                        name = text.name ?: cls.name,
                        description = text.description ?: cls.description,
                    )
                }
            }
            overlay.species.forEach { (id, text) ->
                species[id]?.let { sp ->
                    species[id] = sp.copy(
                        name = text.name ?: sp.name,
                        summary = text.summary ?: sp.summary,
                    )
                }
            }
            overlay.backgrounds.forEach { (id, text) ->
                backgrounds[id]?.let { bg ->
                    backgrounds[id] = bg.copy(
                        name = text.name ?: bg.name,
                        equipmentSummary = text.equipmentSummary ?: bg.equipmentSummary,
                        description = text.description ?: bg.description,
                    )
                }
            }
            overlay.feats.forEach { (id, text) ->
                feats[id]?.let { feat ->
                    feats[id] = feat.copy(
                        name = text.name ?: feat.name,
                        prerequisite = text.prerequisite ?: feat.prerequisite,
                        summary = text.summary ?: feat.summary,
                        description = text.description ?: feat.description,
                    )
                }
            }
            overlay.equipment.weapons.forEach { (id, text) ->
                weapons[id]?.let { w -> weapons[id] = w.copy(name = text.name ?: w.name) }
            }
            overlay.equipment.armor.forEach { (id, text) ->
                armor[id]?.let { a -> armor[id] = a.copy(name = text.name ?: a.name) }
            }
            overlay.equipment.consumables.forEach { (id, text) ->
                consumables[id]?.let { c ->
                    consumables[id] = c.copy(
                        name = text.name ?: c.name,
                        summary = text.summary ?: c.summary,
                    )
                }
            }
            overlay.equipment.gear.forEach { (id, text) ->
                gear[id]?.let { g ->
                    gear[id] = g.copy(
                        name = text.name ?: g.name,
                        description = text.description ?: g.description,
                    )
                }
            }
            overlay.equipment.tools.forEach { (id, text) ->
                tools[id]?.let { t ->
                    tools[id] = t.copy(
                        name = text.name ?: t.name,
                        description = text.description ?: t.description,
                    )
                }
            }
            overlay.magicItems.forEach { (id, text) ->
                magicItems[id]?.let { item ->
                    magicItems[id] = item.copy(
                        name = text.name ?: item.name,
                        description = text.description ?: item.description,
                    )
                }
            }
            overlay.spells.forEach { (id, text) ->
                spells[id]?.let { sp ->
                    spells[id] = sp.copy(
                        name = text.name ?: sp.name,
                        castingTimeText = text.castingTimeText ?: sp.castingTimeText,
                        rangeText = text.rangeText ?: sp.rangeText,
                        componentsText = text.componentsText ?: sp.componentsText,
                        durationText = text.durationText ?: sp.durationText,
                        description = text.description ?: sp.description,
                        higherLevelText = text.higherLevelText ?: sp.higherLevelText,
                        summary = text.summary ?: sp.summary,
                    )
                }
            }
            overlay.monsters.forEach { (id, text) ->
                monsters[id]?.let { mon ->
                    monsters[id] = mon.copy(name = text.name ?: mon.name)
                }
            }
            overlay.glossary.forEach { (id, text) ->
                glossary[id]?.let { entry ->
                    glossary[id] = entry.copy(
                        term = text.term ?: text.name ?: entry.term,
                        shortTooltip = text.shortTooltip ?: entry.shortTooltip,
                        tabletopTip = text.tabletopTip ?: entry.tabletopTip,
                        description = text.description ?: entry.description,
                        srdReference = text.srdReference ?: entry.srdReference,
                    )
                }
            }

            appliedPacks += overlay.manifest
        }

        if (errors.isNotEmpty()) return PackMergeResult(null, errors)

        val effectiveManifest = overlays.lastOrNull()?.let {
            basePack.manifest.copy(locale = it.manifest.locale)
        } ?: basePack.manifest

        val mergedContent = ContentPack(
            manifest = effectiveManifest,
            classes = classes.toMap(),
            species = species.toMap(),
            backgrounds = backgrounds.toMap(),
            feats = feats.toMap(),
            weapons = weapons.toMap(),
            armor = armor.toMap(),
            consumables = consumables.toMap(),
            gear = gear.toMap(),
            tools = tools.toMap(),
            magicItems = magicItems.toMap(),
            spells = spells.toMap(),
            monsters = monsters.toMap(),
            glossary = glossary.toMap(),
            encounters = encounters,
        )

        return PackMergeResult(
            merged = MergedContentPack(
                content = mergedContent,
                appliedPacks = appliedPacks,
                provenance = provenance.toMap(),
            ),
            errors = emptyList(),
        )
    }

    private fun mergeEncounters(base: EncounterCatalog, extra: EncounterCatalog): EncounterCatalog {
        fun <T> mergeById(orig: List<T>, incoming: List<T>, idOf: (T) -> String): List<T> {
            if (incoming.isEmpty()) return orig
            val map = LinkedHashMap<String, T>(orig.size + incoming.size)
            orig.forEach { map[idOf(it)] = it }
            incoming.forEach { map[idOf(it)] = it }
            return map.values.toList()
        }

        return EncounterCatalog(
            terrainPresets = mergeById(base.terrainPresets, extra.terrainPresets) { it.id },
            dungeonEvents = mergeById(base.dungeonEvents, extra.dungeonEvents) { it.id },
            pregenHeroes = mergeById(base.pregenHeroes, extra.pregenHeroes) { it.id },
            lootTables = mergeById(base.lootTables, extra.lootTables) { it.id },
        )
    }
}
