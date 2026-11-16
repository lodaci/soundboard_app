package it.lodaci.soundboard

import it.lodaci.soundboard.data.AppDatabase
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Room all'apertura confronta le tabelle create dalle migrazioni con lo schema delle entità:
 * se non coincidono l'app va in crash. Qui confrontiamo l'SQL della migrazione 2→3 con
 * lo schema esportato da Room durante la compilazione (app/schemas/.../3.json).
 */
class MigrationSchemaTest {
    private fun schema(version: Int): JSONObject {
        val f = File("schemas/it.lodaci.soundboard.data.AppDatabase/$version.json")
        assertTrue("Schema Room non trovato: ${f.absolutePath}", f.exists())
        return JSONObject(f.readText()).getJSONObject("database")
    }

    @Test
    fun migration2to3MatchesRoomSchema() {
        val entities = schema(3).getJSONArray("entities")
        val expected = mutableListOf<String>()
        for (i in 0 until entities.length()) {
            val e = entities.getJSONObject(i)
            val table = e.getString("tableName")
            if (table !in setOf("playlists", "playlist_items")) continue
            expected += e.getString("createSql").replace("\${TABLE_NAME}", table)
            val indices = e.optJSONArray("indices")
            for (j in 0 until (indices?.length() ?: 0)) {
                expected += indices!!.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table)
            }
        }
        assertEquals(expected.sorted(), AppDatabase.MIGRATION_2_3_SQL.sorted())
    }
}
