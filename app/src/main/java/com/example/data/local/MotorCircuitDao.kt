package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.MotorCircuit
import kotlinx.coroutines.flow.Flow

@Dao
interface MotorCircuitDao {

    @Query("SELECT * FROM motor_circuits GROUP BY circuitId, panelNo ORDER BY slNo ASC, id ASC")
    fun getAllCircuits(): Flow<List<MotorCircuit>>

    @Query("""
        SELECT * FROM motor_circuits 
        WHERE circuitId LIKE '%' || :query || '%' 
           OR panelNo LIKE '%' || :query || '%' 
           OR motorDescription LIKE '%' || :query || '%' 
           OR starterType LIKE '%' || :query || '%' 
           OR powerRating LIKE '%' || :query || '%'
           OR voltage LIKE '%' || :query || '%'
           OR ratedCurrent LIKE '%' || :query || '%'
           OR rpm LIKE '%' || :query || '%'
        GROUP BY circuitId, panelNo
        ORDER BY slNo ASC
    """)
    fun searchCircuits(query: String): Flow<List<MotorCircuit>>

    @Query("SELECT * FROM motor_circuits WHERE id = :id LIMIT 1")
    fun getCircuitById(id: Int): Flow<MotorCircuit?>

    @Query("SELECT * FROM motor_circuits WHERE panelNo = :panelNo GROUP BY circuitId, panelNo ORDER BY panelSide ASC, slNo ASC")
    fun getCircuitsByPanel(panelNo: String): Flow<List<MotorCircuit>>

    @Query("SELECT * FROM motor_circuits WHERE isFavorite = 1 GROUP BY circuitId, panelNo ORDER BY slNo ASC")
    fun getFavoriteCircuits(): Flow<List<MotorCircuit>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(circuits: List<MotorCircuit>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(circuit: MotorCircuit): Long

    @Update
    suspend fun update(circuit: MotorCircuit)

    @Delete
    suspend fun delete(circuit: MotorCircuit)

    @Query("UPDATE motor_circuits SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: Int, isFavorite: Boolean)

    @Query("UPDATE motor_circuits SET userNotes = :notes, lastUpdated = :timestamp WHERE id = :id")
    suspend fun updateUserNotes(id: Int, notes: String, timestamp: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM motor_circuits")
    suspend fun getCount(): Int

    @Query("SELECT * FROM motor_circuits GROUP BY circuitId, panelNo ORDER BY slNo ASC, id ASC")
    suspend fun getAllCircuitsSnapshot(): List<MotorCircuit>

    @Query("DELETE FROM motor_circuits WHERE id NOT IN (SELECT MIN(id) FROM motor_circuits GROUP BY circuitId, panelNo)")
    suspend fun removeDuplicates()
}
