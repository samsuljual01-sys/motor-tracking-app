package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.initial.InitialMotorData
import com.example.data.model.MotorCircuit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(entities = [MotorCircuit::class], version = 4, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun motorCircuitDao(): MotorCircuitDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private const val PREFS_NAME = "motor_circuit_seed_prefs"
        private const val KEY_SEED_VERSION = "seed_data_version"
        const val CURRENT_SEED_VERSION = 2

        fun getDatabase(context: Context, scope: CoroutineScope = CoroutineScope(Dispatchers.IO)): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val appContext = context.applicationContext
                val instance = Room.databaseBuilder(
                    appContext,
                    AppDatabase::class.java,
                    "pm4_motor_circuits.db"
                )
                    .build()
                INSTANCE = instance

                // Thread-safe initialization and safe versioned merge (preserves notes & favorites)
                scope.launch(Dispatchers.IO) {
                    val dao = instance.motorCircuitDao()
                    val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    val savedSeedVersion = prefs.getInt(KEY_SEED_VERSION, 0)

                    if (dao.getCount() == 0) {
                        dao.insertAll(InitialMotorData.circuits)
                        prefs.edit().putInt(KEY_SEED_VERSION, CURRENT_SEED_VERSION).apply()
                    } else {
                        dao.removeDuplicates()
                        if (savedSeedVersion < CURRENT_SEED_VERSION) {
                            com.example.data.repository.MotorCircuitRepository(dao)
                                .mergeSyncedCircuits(InitialMotorData.circuits)
                            prefs.edit().putInt(KEY_SEED_VERSION, CURRENT_SEED_VERSION).apply()
                        }
                    }
                }

                instance
            }
        }
    }
}
