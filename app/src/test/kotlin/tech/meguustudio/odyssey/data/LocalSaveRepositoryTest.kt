package tech.meguustudio.odyssey.data

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tech.meguustudio.odyssey.engine.character.CharacterBuilder
import tech.meguustudio.odyssey.engine.pack.ContentPack
import tech.meguustudio.odyssey.engine.pack.ContentPackLoader
import tech.meguustudio.odyssey.engine.rules.GameDifficulty
import tech.meguustudio.odyssey.engine.save.SavedRunSnapshot
import java.io.File

class LocalSaveRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val pack: ContentPack by lazy {
        val dir = listOf(
            File("content-packs/pack_srd_5_2_1_core"),
            File("../content-packs/pack_srd_5_2_1_core"),
        ).first { it.isDirectory }
        val files = dir.listFiles { f -> f.isFile && f.extension == "json" }
            ?.associate { it.name to it.readText(Charsets.UTF_8) }
            .orEmpty()
        ContentPackLoader.loadFromJsonMap(files)
    }

    @Test
    fun `saves loads and deletes across 3 independent slots`() {
        val dir = tempFolder.newFolder("saves_multi")
        val repo = LocalSaveRepository(dir)

        val hero1 = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack)
        val hero2 = CharacterBuilder.fromPregen("srd:pregen.lyra_rogue", pack)
        val hero3 = CharacterBuilder.fromPregen("srd:pregen.elowen_wizard", pack)

        repo.saveSlot(1, SavedRunSnapshot(slotId = 1, difficulty = GameDifficulty.EXPLORER, party = listOf(hero1), floorNumber = 2))
        repo.saveSlot(2, SavedRunSnapshot(slotId = 2, difficulty = GameDifficulty.BALANCED, party = listOf(hero2), floorNumber = 3))
        repo.saveSlot(3, SavedRunSnapshot(slotId = 3, difficulty = GameDifficulty.TACTICIAN, party = listOf(hero3), floorNumber = 4))

        val all = repo.loadAllSlots()
        assertEquals(3, all.size)
        assertEquals("Kael", all[1]?.party?.first()?.name)
        assertEquals(2, all[1]?.floorNumber)
        assertEquals("Lyra", all[2]?.party?.first()?.name)
        assertEquals(3, all[2]?.floorNumber)
        assertEquals("Elowen", all[3]?.party?.first()?.name)
        assertEquals(4, all[3]?.floorNumber)

        repo.deleteSlot(2)
        val afterDelete = repo.loadAllSlots()
        assertNotNull(afterDelete[1])
        assertNull(afterDelete[2])
        assertNotNull(afterDelete[3])
    }

    @Test
    fun `legacy odyssey_save_v1 json auto-migrates to slot 1 with v2 ownership backfill`() {
        val dir = tempFolder.newFolder("saves_v1")
        val legacyFile = File(dir, "odyssey_save_v1.json")
        legacyFile.writeText(
            """
            {
              "schemaVersion": 1,
              "savedAtEpochMs": 1764400000000,
              "difficulty": "BALANCED",
              "turnCoachEnabled": true,
              "party": [
                {
                  "id": "srd:pregen.kael_fighter",
                  "name": "Kael",
                  "level": 2,
                  "xp": 350,
                  "classId": "srd:class.fighter",
                  "speciesId": "srd:species.human",
                  "backgroundId": "srd:background.soldier",
                  "abilityScores": {"STR": 17, "DEX": 12, "CON": 15, "INT": 10, "WIS": 13, "CHA": 8},
                  "skillProficiencies": ["ATHLETICS", "INTIMIDATION", "PERCEPTION"],
                  "featIds": ["srd:feat.savage_attacker", "srd:feat.defense", "srd:feat.skilled"],
                  "equippedArmorId": "srd:armor.chain_mail",
                  "equippedShield": true,
                  "mainWeaponId": "srd:weapon.longsword",
                  "activeMasteryWeaponIds": ["srd:weapon.longsword"],
                  "preparedSpellIds": [],
                  "currentHp": 18,
                  "maxHp": 20,
                  "hitDiceRemaining": 2,
                  "goldGp": 75
                }
              ],
              "floorNumber": 2,
              "roomNumber": 1,
              "activeScreenName": "CAMP_HUB"
            }
            """.trimIndent(),
            Charsets.UTF_8,
        )

        val repo = LocalSaveRepository(dir)
        val all = repo.loadAllSlots()
        val slot1 = all[1]

        assertNotNull(slot1)
        assertEquals(SavedRunSnapshot.CURRENT_SCHEMA_VERSION, slot1!!.schemaVersion)
        assertEquals(1, slot1.slotId)
        assertEquals("Kael", slot1.party.first().name)
        assertTrue("srd:weapon.longsword" in slot1.party.first().ownedWeaponIds)
        assertTrue("srd:armor.chain_mail" in slot1.party.first().ownedArmorIds)
        assertTrue(slot1.party.first().ownsShield)
        assertFalse(legacyFile.exists())
        assertTrue(File(dir, "slot_1.json").exists())
        assertNull(all[2])
        assertNull(all[3])
    }

    @Test
    fun `legacy active_run json migrates into empty slot 1 and never overwrites existing slot 1`() {
        val dir = tempFolder.newFolder("saves_active_run")
        val legacyActive = File(dir, "active_run.json")
        val heroLegacy = CharacterBuilder.fromPregen("srd:pregen.thorin_cleric", pack)
        legacyActive.writeText(
            SavedRunSnapshot.encode(
                SavedRunSnapshot(
                    schemaVersion = 1,
                    party = listOf(heroLegacy),
                    floorNumber = 1,
                ),
            ),
            Charsets.UTF_8,
        )

        val repo1 = LocalSaveRepository(dir)
        assertEquals("Thorin", repo1.loadSlot(1)?.party?.first()?.name)
        assertFalse(legacyActive.exists())

        val heroNew = CharacterBuilder.fromPregen("srd:pregen.kael_fighter", pack)
        repo1.saveSlot(1, SavedRunSnapshot(slotId = 1, party = listOf(heroNew), floorNumber = 5))

        legacyActive.writeText(
            SavedRunSnapshot.encode(
                SavedRunSnapshot(schemaVersion = 1, party = listOf(heroLegacy), floorNumber = 1),
            ),
            Charsets.UTF_8,
        )
        val repo2 = LocalSaveRepository(dir)
        assertEquals("Kael", repo2.loadSlot(1)?.party?.first()?.name)
        assertEquals(5, repo2.loadSlot(1)?.floorNumber)
    }
}
