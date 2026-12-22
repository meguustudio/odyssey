package tech.meguustudio.odyssey.engine

import org.junit.Assert.*
import org.junit.Test
import tech.meguustudio.odyssey.engine.pack.*
import tech.meguustudio.odyssey.engine.rules.*

class ContentPackMergerTest {

    private val corePack = ContentPackLoader.loadFromClasspath("pack_srd_5_2_1_core")

    @Test
    fun `partial homebrew expansion merges tabletop-only spell, monster, and magic item cleanly`() {
        val manifestJson = """
            {
              "schemaVersion": "2.0",
              "packId": "pack_homebrew_ember",
              "packType": "HOMEBREW_EXPANSION",
              "rulesetVersion": "srd-5.2.1",
              "locale": "en",
              "name": "Ember Homebrew",
              "version": "1.0.0",
              "author": "Test",
              "license": "CC-BY-4.0",
              "attribution": "Custom",
              "files": {
                "spells": "spells.json",
                "monsters": "monsters.json",
                "magicItems": "magic_items.json"
              }
            }
        """.trimIndent()

        val spellsJson = """
            [
              {
                "id": "ember:spell.ash_veil",
                "name": "Ash Veil",
                "level": 2,
                "school": "ILLUSION",
                "classes": ["srd:class.wizard", "srd:class.sorcerer"],
                "castingTimeText": "Action",
                "rangeText": "30 feet",
                "componentsText": "V, S",
                "durationText": "1 minute",
                "description": "Swirling ash lightly obscures a 10-foot cube.",
                "summary": "Create a swirling veil of ash."
              }
            ]
        """.trimIndent()

        val monstersJson = """
            [
              {
                "id": "ember:monster.cinder_hound",
                "name": "Cinder Hound",
                "size": "MEDIUM",
                "creatureType": "ELEMENTAL",
                "ac": 14,
                "hpAverage": 27,
                "hpDice": "5d8+5",
                "speedFt": 40,
                "abilities": { "STR": 14, "DEX": 15, "CON": 12, "INT": 4, "WIS": 12, "CHA": 6 },
                "cr": "1",
                "xp": 200,
                "actionEntries": [{ "name": "Bite", "text": "Melee Attack Roll: +4, reach 5 ft. Hit: 7 (1d8+2) Piercing plus 3 (1d6) Fire damage." }]
              }
            ]
        """.trimIndent()

        val magicItemsJson = """
            [
              {
                "id": "ember:magic_item.ember_signet",
                "name": "Ember Signet",
                "category": "Ring",
                "itemType": "Ring, Uncommon",
                "rarity": "Uncommon",
                "requiresAttunement": true,
                "description": "Grants warmth in freezing weather."
              }
            ]
        """.trimIndent()

        val partial = ContentPackLoader.loadPartialFromJsonMap(
            mapOf(
                "manifest.json" to manifestJson,
                "spells.json" to spellsJson,
                "monsters.json" to monstersJson,
                "magic_items.json" to magicItemsJson,
            ),
        )

        val result = ContentPackMerger.merge(corePack, expansions = listOf(partial))
        assertTrue("Expected zero merge errors, got ${result.errors}", result.errors.isEmpty())
        val merged = result.merged!!

        assertTrue("ember:spell.ash_veil" in merged.content.spells)
        assertFalse(merged.content.spells.getValue("ember:spell.ash_veil").isCombatExecutable)
        assertTrue("ember:monster.cinder_hound" in merged.content.monsters)
        assertFalse(merged.content.monsters.getValue("ember:monster.cinder_hound").isCombatExecutable)
        assertFalse("ember:monster.cinder_hound" in merged.content.arenaMonsters)
        assertTrue("ember:magic_item.ember_signet" in merged.content.magicItems)

        assertEquals("pack_homebrew_ember", merged.sourcePackFor("spell", "ember:spell.ash_veil"))
        assertEquals("pack_srd_5_2_1_core", merged.sourcePackFor("spell", "srd:spell.fireball"))
        assertEquals(listOf("pack_srd_5_2_1_core", "pack_homebrew_ember"), merged.appliedPacks.map { it.packId })
    }

    @Test
    fun `expansion overrides existing entity deterministically in pack order`() {
        fun makePack(packId: String, summary: String): PartialContentPack = ContentPackLoader.loadPartialFromJsonMap(
            mapOf(
                "manifest.json" to """
                    {
                      "schemaVersion": "2.0",
                      "packId": "$packId",
                      "packType": "HOMEBREW_EXPANSION",
                      "rulesetVersion": "srd-5.2.1",
                      "locale": "en",
                      "name": "$packId",
                      "version": "1.0.0",
                      "author": "Test",
                      "license": "CC-BY-4.0",
                      "attribution": "Custom",
                      "files": { "feats": "feats.json" }
                    }
                """.trimIndent(),
                "feats.json" to """
                    [
                      {
                        "id": "srd:feat.alert",
                        "name": "Alert",
                        "category": "ORIGIN",
                        "summary": "$summary"
                      }
                    ]
                """.trimIndent(),
            ),
        )

        val result = ContentPackMerger.merge(
            corePack,
            expansions = listOf(makePack("pack_a", "Override A"), makePack("pack_b", "Override B")),
        )
        assertTrue(result.errors.isEmpty())
        val merged = result.merged!!
        assertEquals("Override B", merged.content.feats.getValue("srd:feat.alert").summary)
        assertEquals("pack_b", merged.sourcePackFor("feat", "srd:feat.alert"))
    }

    @Test
    fun `locale overlay replaces only provided text fields and preserves mechanics`() {
        val overlay = ContentPackLoader.loadLocaleOverlayFromJsonMap(
            mapOf(
                "manifest.json" to """
                    {
                      "schemaVersion": "2.0",
                      "packId": "pack_locale_id",
                      "packType": "LOCALE_OVERLAY",
                      "rulesetVersion": "srd-5.2.1",
                      "locale": "id",
                      "name": "Bahasa Indonesia Overlay",
                      "version": "1.0.0",
                      "author": "Test",
                      "license": "CC-BY-4.0",
                      "attribution": "Localized",
                      "files": {
                        "spells": "spells.json",
                        "glossary": "glossary.json"
                      }
                    }
                """.trimIndent(),
                "spells.json" to """
                    {
                      "srd:spell.fireball": {
                        "name": "Bola Api",
                        "summary": "Ledakan api 8d6 di area target."
                      }
                    }
                """.trimIndent(),
                "glossary.json" to """
                    {
                      "srd:glossary.concentration": {
                        "term": "Konsentrasi"
                      }
                    }
                """.trimIndent(),
            ),
        )

        val baseFireball = corePack.spells.getValue("srd:spell.fireball")
        val baseGlossary = corePack.glossary.getValue("srd:glossary.concentration")

        val result = ContentPackMerger.merge(corePack, overlays = listOf(overlay))
        assertTrue("Expected zero overlay errors, got ${result.errors}", result.errors.isEmpty())
        val merged = result.merged!!

        val fireball = merged.content.spells.getValue("srd:spell.fireball")
        assertEquals("id", merged.content.manifest.locale)
        assertEquals("Bola Api", fireball.name)
        assertEquals("Ledakan api 8d6 di area target.", fireball.summary)
        assertEquals(baseFireball.level, fireball.level)
        assertEquals(baseFireball.combatSpec, fireball.combatSpec)
        assertEquals(baseFireball.description, fireball.description)

        val glossary = merged.content.glossary.getValue("srd:glossary.concentration")
        assertEquals("Konsentrasi", glossary.term)
        assertEquals(baseGlossary.shortTooltip, glossary.shortTooltip)
    }

    @Test
    fun `merger rejects incompatible rulesetVersion and dangling foreign keys`() {
        val wrongRuleset = ContentPackLoader.loadPartialFromJsonMap(
            mapOf(
                "manifest.json" to """
                    {
                      "schemaVersion": "2.0",
                      "packId": "pack_srd_5_1_brew",
                      "packType": "HOMEBREW_EXPANSION",
                      "rulesetVersion": "srd-5.1",
                      "locale": "en",
                      "name": "2014 Homebrew",
                      "version": "1.0.0",
                      "author": "Test",
                      "license": "CC-BY-4.0",
                      "attribution": "Custom",
                      "files": {}
                    }
                """.trimIndent(),
            ),
        )
        val rulesetRes = ContentPackMerger.merge(corePack, expansions = listOf(wrongRuleset))
        assertNull(rulesetRes.merged)
        assertTrue(rulesetRes.errors.any { it.message.contains("rulesetVersion") })

        val badSpell = ContentPackLoader.loadPartialFromJsonMap(
            mapOf(
                "manifest.json" to """
                    {
                      "schemaVersion": "2.0",
                      "packId": "pack_bad_fk",
                      "packType": "HOMEBREW_EXPANSION",
                      "rulesetVersion": "srd-5.2.1",
                      "locale": "en",
                      "name": "Bad FK",
                      "version": "1.0.0",
                      "author": "Test",
                      "license": "CC-BY-4.0",
                      "attribution": "Custom",
                      "files": { "spells": "spells.json" }
                    }
                """.trimIndent(),
                "spells.json" to """
                    [
                      {
                        "id": "bad:spell.orphan",
                        "name": "Orphan Spell",
                        "level": 1,
                        "school": "EVOCATION",
                        "classes": ["srd:class.nonexistent"],
                        "description": "References missing class."
                      }
                    ]
                """.trimIndent(),
            ),
        )
        val fkRes = ContentPackMerger.merge(corePack, expansions = listOf(badSpell))
        assertNull(fkRes.merged)
        assertTrue(fkRes.errors.any { it.message.contains("srd:class.nonexistent") })
    }

    @Test
    fun `validator rejects monster combatSpec with empty actions`() {
        val badMonster = corePack.monsters.getValue("srd:monster.goblin_warrior").copy(
            combatSpec = MonsterCombatSpec(actions = emptyList()),
        )
        val broken = corePack.copy(monsters = corePack.monsters + (badMonster.id to badMonster))
        val errors = ContentPackValidator.validate(broken)
        assertTrue(errors.any { it.source == "srd:monster.goblin_warrior" && it.message.contains("action") })
    }
}
