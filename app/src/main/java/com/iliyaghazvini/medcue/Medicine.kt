package com.iliyaghazvini.medcue

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "medicines")
data class Medicine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dosage: String,
    val intervalHours: Int,
    val nextDoseAt: Long,
    val enabled: Boolean = true,
    val colorHex: String = "#176B5B"
)

@Entity(tableName = "dose_logs")
data class DoseLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicineId: Long,
    val medicineName: String,
    val dosage: String,
    val scheduledAt: Long,
    val takenAt: Long,
    val status: String
)
