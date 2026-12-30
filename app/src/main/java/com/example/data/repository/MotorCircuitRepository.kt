package com.example.data.repository

import com.example.data.initial.InitialMotorData
import com.example.data.local.MotorCircuitDao
import com.example.data.model.MotorCircuit
import kotlinx.coroutines.flow.Flow

class MotorCircuitRepository(private val dao: MotorCircuitDao) {

    val allCircuits: Flow<List<MotorCircuit>> = dao.getAllCircuits()
    val favoriteCircuits: Flow<List<MotorCircuit>> = dao.getFavoriteCircuits()

    fun searchCircuits(query: String): Flow<List<MotorCircuit>> {
        return if (query.isBlank()) {
            dao.getAllCircuits()
        } else {
            dao.searchCircuits(query.trim())
        }
    }

    fun getCircuitsByPanel(panelNo: String): Flow<List<MotorCircuit>> {
        return dao.getCircuitsByPanel(panelNo)
    }

    suspend fun saveCircuit(circuit: MotorCircuit): Long {
        return if (circuit.id == 0) {
            dao.insert(circuit)
        } else {
            dao.update(circuit)
            circuit.id.toLong()
        }
    }

    suspend fun deleteCircuit(circuit: MotorCircuit) {
        dao.delete(circuit)
    }

    suspend fun toggleFavorite(circuitId: Int, isFavorite: Boolean) {
        dao.setFavorite(circuitId, !isFavorite)
    }

    suspend fun updateNotes(circuitId: Int, notes: String) {
        dao.updateUserNotes(circuitId, notes)
    }

    suspend fun resetToDefault() {
        dao.insertAll(InitialMotorData.circuits)
    }

    suspend fun getAllCircuitsSnapshot(): List<MotorCircuit> {
        return dao.getAllCircuitsSnapshot()
    }

    /**
     * Merges remote master motor data into Room WITHOUT deleting user's
     * personal maintenance notes ([MotorCircuit.userNotes]), bookmarks
     * ([MotorCircuit.isFavorite]), or custom locally-added circuits.
     *
     * Returns Pair(updatedCount, addedCount).
     */
    suspend fun mergeSyncedCircuits(remoteCircuits: List<MotorCircuit>): Pair<Int, Int> {
        val existingList = dao.getAllCircuitsSnapshot()
        val existingByKey = existingList.associateBy {
            "${it.circuitId.trim().lowercase()}|${it.panelNo.trim().lowercase()}"
        }

        val toInsert = mutableListOf<MotorCircuit>()
        val toUpdate = mutableListOf<MotorCircuit>()

        remoteCircuits.forEach { remote ->
            val key = "${remote.circuitId.trim().lowercase()}|${remote.panelNo.trim().lowercase()}"
            val local = existingByKey[key]
            if (local == null) {
                toInsert.add(remote)
            } else {
                val hasChanges =
                    local.slNo != remote.slNo ||
                    local.panelSide != remote.panelSide ||
                    local.motorDescription != remote.motorDescription ||
                    local.powerRating != remote.powerRating ||
                    local.ratedCurrent != remote.ratedCurrent ||
                    local.voltage != remote.voltage ||
                    local.rpm != remote.rpm ||
                    local.starterType != remote.starterType ||
                    local.locationArea != remote.locationArea ||
                    local.remarks != remote.remarks

                if (hasChanges) {
                    toUpdate.add(
                        local.copy(
                            slNo = remote.slNo,
                            panelSide = remote.panelSide,
                            motorDescription = remote.motorDescription,
                            powerRating = remote.powerRating,
                            ratedCurrent = remote.ratedCurrent,
                            voltage = remote.voltage,
                            rpm = remote.rpm,
                            starterType = remote.starterType,
                            locationArea = remote.locationArea,
                            remarks = remote.remarks,
                            lastUpdated = remote.lastUpdated
                            // userNotes & isFavorite intentionally preserved!
                        )
                    )
                }
            }
        }

        if (toInsert.isNotEmpty()) {
            dao.insertAll(toInsert)
        }
        toUpdate.forEach { dao.update(it) }

        return Pair(toUpdate.size, toInsert.size)
    }
}
