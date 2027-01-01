package com.azai.commander.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: String, // "USER" | "AZAI" | "SYSTEM"
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "action_logs")
data class ActionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val toolName: String,
    val detail: String,
    val status: String, // "OK" | "BLOCKED" | "ERROR"
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface AzaiDao {
    @Query("SELECT * FROM memories ORDER BY timestamp DESC")
    fun observeMemories(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentMemories(limit: Int = 80): List<MemoryEntity>

    @Query("SELECT * FROM memories WHERE content LIKE '%' || :query || '%' OR category LIKE '%' || :query || '%' ORDER BY timestamp DESC")
    suspend fun searchMemories(query: String): List<MemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: MemoryEntity): Long

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteMemory(id: Long)

    @Query("SELECT * FROM chat_messages ORDER BY timestamp DESC LIMIT 60")
    fun observeMessages(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentMessages(limit: Int = 12): List<ChatMessageEntity>

    @Insert
    suspend fun insertMessage(msg: ChatMessageEntity)

    @Query("DELETE FROM chat_messages")
    suspend fun clearMessages()

    @Query("SELECT * FROM action_logs ORDER BY timestamp DESC LIMIT 50")
    fun observeActionLogs(): Flow<List<ActionLogEntity>>

    @Insert
    suspend fun insertActionLog(log: ActionLogEntity)
}

@Database(
    entities = [MemoryEntity::class, ChatMessageEntity::class, ActionLogEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AzaiDatabase : RoomDatabase() {
    abstract fun dao(): AzaiDao

    companion object {
        fun create(context: Context): AzaiDatabase =
            Room.databaseBuilder(context, AzaiDatabase::class.java, "azai_memory.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
