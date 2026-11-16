package it.lodaci.soundboard.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.Transaction
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE")
    fun observeAll(): Flow<List<Track>>

    @Query("SELECT * FROM tracks WHERE id = :id")
    suspend fun get(id: Long): Track?

    @Insert
    suspend fun insert(track: Track): Long

    @Update
    suspend fun update(track: Track)

    @Delete
    suspend fun delete(track: Track)
}

@Dao
interface BoardDao {
    @Query("SELECT * FROM boards ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<Board>>

    @Query("SELECT COUNT(*) FROM boards")
    suspend fun count(): Int

    @Insert
    suspend fun insert(board: Board): Long

    @Update
    suspend fun update(board: Board)

    @Delete
    suspend fun delete(board: Board)
}

@Dao
interface PadDao {
    @Query("SELECT * FROM pads WHERE boardId = :boardId")
    fun observeForBoard(boardId: Long): Flow<List<Pad>>

    @Upsert
    suspend fun upsert(pad: Pad)

    @Query("DELETE FROM pads WHERE boardId = :boardId AND position = :position")
    suspend fun clear(boardId: Long, position: Int)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
    fun observePlaylists(): Flow<List<SavedPlaylist>>

    @Query("SELECT * FROM playlist_items ORDER BY playlistId, position")
    fun observeItems(): Flow<List<PlaylistItem>>

    @Query("SELECT * FROM playlists WHERE url = :url")
    suspend fun findByUrl(url: String): SavedPlaylist?

    @Insert
    suspend fun insert(playlist: SavedPlaylist): Long

    @Update
    suspend fun update(playlist: SavedPlaylist)

    @Query("UPDATE playlists SET expanded = :expanded WHERE id = :id")
    suspend fun setExpanded(id: Long, expanded: Boolean)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun clearItems(playlistId: Long)

    @Insert
    suspend fun insertItems(items: List<PlaylistItem>)

    @Transaction
    suspend fun replaceItems(playlistId: Long, items: List<PlaylistItem>) {
        clearItems(playlistId)
        insertItems(items)
    }
}

@Database(
    entities = [Track::class, Board::class, Pad::class, SavedPlaylist::class, PlaylistItem::class],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun boardDao(): BoardDao
    abstract fun padDao(): PadDao
    abstract fun playlistDao(): PlaylistDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "soundboard.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()

        /** v2: crediti (autore, licenza, pagina d'origine) per i suoni degli archivi online */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN author TEXT")
                db.execSQL("ALTER TABLE tracks ADD COLUMN license TEXT")
                db.execSQL("ALTER TABLE tracks ADD COLUMN sourceUrl TEXT")
            }
        }

        /** SQL identico a quello generato da Room (verificato da MigrationSchemaTest con lo schema esportato). */
        val MIGRATION_2_3_SQL = listOf(
            "CREATE TABLE IF NOT EXISTS `playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `url` TEXT NOT NULL, " +
                "`title` TEXT NOT NULL, `expanded` INTEGER NOT NULL, `itemCount` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_playlists_url` ON `playlists` (`url`)",
            "CREATE TABLE IF NOT EXISTS `playlist_items` (`playlistId` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                "`videoUrl` TEXT NOT NULL, `title` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, " +
                "PRIMARY KEY(`playlistId`, `position`), FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
        )

        /** v3: playlist YouTube salvate */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_2_3_SQL.forEach { db.execSQL(it) }
            }
        }
    }
}
