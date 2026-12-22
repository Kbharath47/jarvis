package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user" or "jarvis"
    val content: String,
    val actionBadge: String? = null,
    val imageUri: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "protocols")
data class ProtocolEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subtitle: String,
    val commandPrompt: String,
    val iconName: String = "bolt",
    val isCustom: Boolean = false,
)

@Entity(tableName = "activity_events")
data class ActivityEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,     // MEDIA, COMMS, SYSTEM, NAVIGATION, SECURITY, ASSISTANT
    val label: String,        // e.g., "YouTube", "WhatsApp", "Torch ON"
    val hourOfDay: Int,       // 0-23 for real daily life cycle pattern learning
    val timeBucket: String,   // MORNING, AFTERNOON, EVENING, NIGHT
    val timestampMs: Long = System.currentTimeMillis(),
)

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestampMs ASC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}

@Dao
interface ProtocolDao {
    @Query("SELECT * FROM protocols ORDER BY id ASC")
    fun observeAll(): Flow<List<ProtocolEntity>>

    @Query("SELECT COUNT(*) FROM protocols")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(protocol: ProtocolEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(protocols: List<ProtocolEntity>)

    @Delete
    suspend fun delete(protocol: ProtocolEntity)
}

@Dao
interface ActivityEventDao {
    @Query("SELECT * FROM activity_events ORDER BY timestampMs DESC LIMIT 120")
    fun observeRecent(): Flow<List<ActivityEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: ActivityEventEntity): Long

    @Query("DELETE FROM activity_events")
    suspend fun clearAll()
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS activity_events (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                category TEXT NOT NULL,
                label TEXT NOT NULL,
                hourOfDay INTEGER NOT NULL,
                timeBucket TEXT NOT NULL,
                timestampMs INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}

@Database(
    entities = [ChatMessageEntity::class, ProtocolEntity::class, ActivityEventEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class JarvisDatabase : RoomDatabase() {
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun protocolDao(): ProtocolDao
    abstract fun activityEventDao(): ActivityEventDao

    companion object {
        @Volatile
        private var INSTANCE: JarvisDatabase? = null

        fun getInstance(context: Context): JarvisDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    JarvisDatabase::class.java,
                    "jarvis_hud.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

val DEFAULT_STARK_PROTOCOLS = listOf(
    ProtocolEntity(
        title = "Morning Briefing",
        subtitle = "Full diagnostics, routine & battery report",
        commandPrompt = "Give me a crisp J.A.R.V.I.S. morning status briefing using my current phone telemetry.",
        iconName = "wb_sunny",
    ),
    ProtocolEntity(
        title = "WhatsApp Launch",
        subtitle = "Open WhatsApp comms channel",
        commandPrompt = "Open WhatsApp",
        iconName = "chat",
    ),
    ProtocolEntity(
        title = "Tactical Torch",
        subtitle = "Toggle rear LED flashlight beam",
        commandPrompt = "Turn on the flashlight torch right now.",
        iconName = "flashlight",
    ),
    ProtocolEntity(
        title = "Night Stealth",
        subtitle = "Silence media & switch off torch",
        commandPrompt = "Mute audio volume and turn off the flashlight.",
        iconName = "nights_stay",
    ),
    ProtocolEntity(
        title = "Clean Sweep Radar",
        subtitle = "Scan live overhead OpenSky airspace",
        commandPrompt = "Refresh the flight radar and report sky scan status.",
        iconName = "radar",
    ),
    ProtocolEntity(
        title = "Code Black Drill",
        subtitle = "Engage anti-theft crimson lockout",
        commandPrompt = "Activate Code Black security lockout protocol.",
        iconName = "shield",
    ),
)
