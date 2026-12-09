package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(
  tableName = "coop_records",
  primaryKeys = ["coopId", "collection", "id"],
  indices = [Index(value = ["coopId", "collection"])],
)
data class CoopRecordEntity(
  val coopId: String,
  val collection: String,
  val id: String,
  val updatedAtMs: Long,
  val payloadJson: String,
)

@Entity(tableName = "app_prefs")
data class AppPrefEntity(
  @PrimaryKey val key: String,
  val value: String,
)

@Dao
interface CoopDao {
  @Query("SELECT * FROM coop_records WHERE coopId = :coopId AND collection = :collection ORDER BY updatedAtMs ASC")
  fun observeRecords(coopId: String, collection: String): Flow<List<CoopRecordEntity>>

  @Query("SELECT * FROM coop_records WHERE coopId = :coopId AND collection = :collection AND id = :id LIMIT 1")
  suspend fun getRecord(coopId: String, collection: String, id: String): CoopRecordEntity?

  @Query("SELECT * FROM coop_records WHERE coopId = :coopId AND collection = :collection")
  suspend fun listRecords(coopId: String, collection: String): List<CoopRecordEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertRecord(record: CoopRecordEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertRecords(records: List<CoopRecordEntity>)

  @Query("DELETE FROM coop_records WHERE coopId = :coopId AND collection = :collection AND id = :id")
  suspend fun deleteRecord(coopId: String, collection: String, id: String)

  @Query("SELECT value FROM app_prefs WHERE `key` = :key LIMIT 1")
  fun observePref(key: String): Flow<String?>

  @Query("SELECT value FROM app_prefs WHERE `key` = :key LIMIT 1")
  suspend fun getPref(key: String): String?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun setPref(pref: AppPrefEntity)
}

@Database(
  entities = [CoopRecordEntity::class, AppPrefEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class CoopDatabase : RoomDatabase() {
  abstract fun coopDao(): CoopDao

  companion object {
    @Volatile
    private var INSTANCE: CoopDatabase? = null

    fun getInstance(context: Context): CoopDatabase =
      INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          CoopDatabase::class.java,
          "melek_duit_koperasi.db",
        ).build().also { INSTANCE = it }
      }

    fun createInMemory(context: Context): CoopDatabase =
      Room.inMemoryDatabaseBuilder(context.applicationContext, CoopDatabase::class.java)
        .allowMainThreadQueries()
        .build()
  }
}
