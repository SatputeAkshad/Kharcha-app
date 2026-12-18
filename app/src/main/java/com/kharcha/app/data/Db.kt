package com.kharcha.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** paise < 0 = expense, paise > 0 = income. */
@Entity(tableName = "txns")
data class Txn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val paise: Long,
    val category: String,
    val note: String = "",
    val ts: Long,
)

@Dao
interface TxnDao {
    @Insert suspend fun insert(t: Txn)
    @Delete suspend fun delete(t: Txn)

    @Query("SELECT * FROM txns ORDER BY ts DESC")
    fun all(): Flow<List<Txn>>

    @Query("SELECT COALESCE(SUM(paise), 0) FROM txns")
    suspend fun balance(): Long

    @Query("SELECT COALESCE(SUM(-paise), 0) FROM txns WHERE paise < 0 AND ts >= :from")
    suspend fun spentSince(from: Long): Long
}

@Database(entities = [Txn::class], version = 1, exportSchema = false)
abstract class KharchaDb : RoomDatabase() {
    abstract fun dao(): TxnDao

    companion object {
        @Volatile private var inst: KharchaDb? = null

        fun get(c: Context): KharchaDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, KharchaDb::class.java, "kharcha.db")
                .build().also { inst = it }
        }
    }
}
