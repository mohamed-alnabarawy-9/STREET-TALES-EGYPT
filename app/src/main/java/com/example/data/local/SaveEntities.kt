package com.example.data.local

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

@Entity(tableName = "player_save")
data class SaveGameEntity(
    @PrimaryKey val slotId: Int = 1,
    val playerName: String,
    val outfitStyle: String,
    val topColorHex: Int,
    val pantsColorHex: Int,
    val skinToneHex: Int,
    val hairColorHex: Int = 0xFF1D1814.toInt(),
    val hairStyleIndex: Int = 0,
    val shoeColorHex: Int = 0xFFECEFF1.toInt(),
    val capColorHex: Int = 0xFFC62828.toInt(),
    val accessory: String = "none",
    val hasCap: Boolean,
    val hasEnteredName: Boolean = false,
    val age: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val isInsideHome: Boolean,
    val isInsideCafe: Boolean = false,
    val cash: Int,
    val reputation: Int,
    val fatigue: Float,
    val currentVehicleId: String?,
    val ownedVehicleIdsCsv: String,
    val ownedClothingIdsCsv: String = "outfit_starter_overalls,outfit_casual_tee",
    val activeJobType: String? = null,
    val vehicleStateCsv: String = "",
    val ownedPropertyIdsCsv: String,
    val hiredWorkersMapCsv: String,
    val ownedFurnitureCsv: String,
    val day: Int,
    val month: Int,
    val year: Int,
    val dayOfWeekIndex: Int,
    val hour: Float,
    val totalDaysElapsed: Int,
    val ramadanOverride: Int, // -1 auto, 0 off, 1 on
    val partnerNpcId: String?,
    val isMarried: Boolean,
    val childrenCsv: String,
    val wantedStatus: String = "CLEAR",
    val isDetained: Boolean = false,
    val detentionReason: String = "",
    val detentionCrimeType: String? = null,
    val detentionEvidence: String = "",
    val detentionRemainingSec: Float = 0f,
    val detentionTotalSec: Float = 0f,
    val detentionFine: Int = 0,
    val detentionReportId: String? = null,
    val savedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "npc_state")
data class NpcStateEntity(
    @PrimaryKey val npcId: String,
    val friendship: Int,
    val trust: Int,
    val respect: Int,
    val affection: Int,
    val mood: String,
    val knowsPlayerName: Boolean,
    val age: Int,
    val refusesTrade: Boolean = false,
    val memoriesSerialized: String
)

@Entity(tableName = "police_reports")
data class PoliceReportEntity(
    @PrimaryKey val id: String,
    val crimeType: String,
    val summary: String,
    val reporterId: String?,
    val reporterName: String,
    val targetNpcId: String?,
    val x: Float,
    val z: Float,
    val dayStamp: Int,
    val timeLabel: String,
    val source: String,
    val identifiedPlayer: Boolean,
    val status: String
)

@Entity(tableName = "cctv_recordings")
data class CctvRecordingEntity(
    @PrimaryKey val id: String,
    val cameraId: String,
    val cameraLabel: String,
    val crimeType: String,
    val targetNpcId: String?,
    val x: Float,
    val z: Float,
    val dayStamp: Int,
    val timeLabel: String,
    val playerClarity: Float,
    val reviewCountdownSec: Float,
    val reviewed: Boolean,
    val identifiedPlayer: Boolean
)

@Entity(tableName = "phone_messages")
data class MessageEntity(
    @PrimaryKey val id: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val timeLabel: String,
    val isFromPlayer: Boolean,
    val isRead: Boolean,
    val actionHint: String?,
    val timestampMs: Long
)

@Entity(tableName = "game_settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    val graphicsQuality: String,
    val masterVolume: Float,
    val vehicleVolume: Float,
    val ambientVolume: Float,
    val cameraSensitivity: Float,
    val invertY: Boolean,
    val muted: Boolean
)

@Dao
interface GameSaveDao {
    @Query("SELECT * FROM player_save WHERE slotId = 1")
    suspend fun loadSave(): SaveGameEntity?

    @Query("SELECT COUNT(*) FROM player_save WHERE slotId = 1")
    fun observeHasSave(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePlayer(entity: SaveGameEntity)

    @Query("SELECT * FROM npc_state")
    suspend fun loadAllNpcs(): List<NpcStateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveNpcs(list: List<NpcStateEntity>)

    @Query("SELECT * FROM police_reports")
    suspend fun loadReports(): List<PoliceReportEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveReports(list: List<PoliceReportEntity>)

    @Query("DELETE FROM police_reports")
    suspend fun clearReports()

    @Query("SELECT * FROM cctv_recordings")
    suspend fun loadRecordings(): List<CctvRecordingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveRecordings(list: List<CctvRecordingEntity>)

    @Query("DELETE FROM cctv_recordings")
    suspend fun clearRecordings()

    @Query("SELECT * FROM phone_messages ORDER BY timestampMs DESC LIMIT 60")
    suspend fun loadMessages(): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMessages(list: List<MessageEntity>)

    @Query("SELECT * FROM game_settings WHERE id = 1")
    suspend fun loadSettings(): SettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(entity: SettingsEntity)

    @Query("DELETE FROM player_save")
    suspend fun clearPlayerSave()

    @Query("DELETE FROM npc_state")
    suspend fun clearNpcs()

    @Query("DELETE FROM phone_messages")
    suspend fun clearMessages()
}

@Database(
    entities = [
        SaveGameEntity::class,
        NpcStateEntity::class,
        MessageEntity::class,
        SettingsEntity::class,
        PoliceReportEntity::class,
        CctvRecordingEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class HekayatDatabase : RoomDatabase() {
    abstract fun saveDao(): GameSaveDao

    companion object {
        @Volatile
        private var INSTANCE: HekayatDatabase? = null

        fun getInstance(context: Context): HekayatDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HekayatDatabase::class.java,
                    "hekayat_share_local.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
