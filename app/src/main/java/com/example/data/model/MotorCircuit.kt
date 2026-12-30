package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "motor_circuits",
    indices = [Index(value = ["circuitId", "panelNo"], unique = true)]
)
data class MotorCircuit(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val slNo: Int,
    val panelNo: String,          // e.g. "Panel-01", "Panel-29"
    val panelSide: String,        // "Front Side", "Back Side"
    val circuitId: String,        // e.g. "P362M", "J361AM", "V812M"
    val motorDescription: String, // e.g. "Cloudy w.w. transfer pump"
    val locationArea: String = "",
    val powerRating: String = "", // e.g. "7.5 KW / 10 HP", "110KW"
    val ratedCurrent: String = "",// e.g. "15 A", "45 A"
    val voltage: String = "",     // e.g. "400 V", "500 V"
    val rpm: String = "",         // e.g. "1480 RPM", "2950 RPM"
    val starterType: String = "", // "Star-Delta", "DOL", "VFD", "Soft Starter"
    val remarks: String = "",
    val userNotes: String = "",   // Custom technician maintenance notes
    val isFavorite: Boolean = false,
    val lastUpdated: Long = System.currentTimeMillis()
)
