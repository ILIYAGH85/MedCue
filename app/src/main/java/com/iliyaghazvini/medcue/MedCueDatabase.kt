package com.iliyaghazvini.medcue

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicineDao {
    @Query("SELECT * FROM medicines ORDER BY nextDoseAt ASC")
    fun observeMedicines(): Flow<List<Medicine>>
    @Query("SELECT * FROM medicines WHERE enabled = 1 ORDER BY nextDoseAt ASC")
    suspend fun activeMedicines(): List<Medicine>
    @Insert
    suspend fun insert(medicine: Medicine): Long
    @Query("DELETE FROM medicines WHERE id = :id")
    suspend fun delete(id: Long)
    @Query("UPDATE medicines SET nextDoseAt = :nextAt WHERE id = :id")
    suspend fun updateNextDose(id: Long, nextAt: Long)
    @Insert
    suspend fun insertLog(log: DoseLog)
    @Query("SELECT * FROM dose_logs ORDER BY takenAt DESC LIMIT 100")
    fun observeLogs(): Flow<List<DoseLog>>
}

@Database(entities = [Medicine::class, DoseLog::class], version = 2, exportSchema = false)
abstract class MedCueDatabase : RoomDatabase() {
    abstract fun medicineDao(): MedicineDao
    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medicines ADD COLUMN colorHex TEXT NOT NULL DEFAULT '#176B5B'")
            }
        }
        @Volatile private var INSTANCE: MedCueDatabase? = null
        fun get(context: Context): MedCueDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, MedCueDatabase::class.java, "medcue.db")
                .addMigrations(MIGRATION_1_2)
                .build().also { INSTANCE = it }
        }
    }
}
