package za.co.hbit.codedeck.history

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import za.co.hbit.codedeck.parse.CodeFormat
import za.co.hbit.codedeck.parse.parseContent

@Entity(tableName = "history")
data class HistoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val format: String,
    val type: String,
    val raw: String,
    val favourite: Boolean = false,
    val source: String,
)

@Dao
abstract class HistoryDao {
    @Query("SELECT * FROM history ORDER BY timestamp DESC, id DESC")
    abstract fun observeAll(): Flow<List<HistoryEntry>>

    @Query("SELECT * FROM history ORDER BY timestamp DESC, id DESC LIMIT 1")
    abstract suspend fun newest(): HistoryEntry?

    @Insert
    abstract suspend fun insert(entry: HistoryEntry): Long

    @Query("UPDATE history SET favourite = :favourite WHERE id = :id")
    abstract suspend fun setFavourite(id: Long, favourite: Boolean)

    @Query("DELETE FROM history WHERE id = :id")
    abstract suspend fun delete(id: Long)

    @Query("DELETE FROM history")
    abstract suspend fun clear()

    /** Adds a scan, unless it only repeats the newest row. Returns the row's id either way. */
    @Transaction
    open suspend fun record(format: CodeFormat, raw: String, source: Source, now: Long): Long {
        val last = newest()
        if (last != null && isRepeat(last.format, last.raw, last.timestamp, format.name, raw, now)) return last.id
        return insert(
            HistoryEntry(
                timestamp = now,
                format = format.name,
                type = parseContent(raw, format).type.csv,
                raw = raw,
                source = source.key,
            ),
        )
    }
}

@Database(entities = [HistoryEntry::class], version = 1)
abstract class HistoryDb : RoomDatabase() {
    abstract fun dao(): HistoryDao

    companion object {
        @Volatile private var instance: HistoryDb? = null

        fun get(context: Context): HistoryDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, HistoryDb::class.java, "history.db")
                .build().also { instance = it }
        }
    }
}
