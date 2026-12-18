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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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

/** Money you paid for someone else and want back. settledTs == null means still owed. */
@Entity(tableName = "loans")
data class Loan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val paise: Long,
    val note: String = "",
    val createdTs: Long,
    val dueTs: Long? = null,
    val settledTs: Long? = null,
)

@Dao
interface TxnDao {
    @Insert suspend fun insert(t: Txn)
    @Delete suspend fun delete(t: Txn)

    @Query("SELECT * FROM txns ORDER BY ts DESC")
    fun all(): Flow<List<Txn>>

    @Query("SELECT COALESCE(SUM(paise), 0) FROM txns")
    suspend fun balance(): Long

    /** Real spending only: balance corrections and money lent to others don't count. */
    @Query("SELECT COALESCE(SUM(-paise), 0) FROM txns WHERE paise < 0 AND category NOT IN ('Adjust', 'Lent') AND ts >= :from")
    suspend fun spentSince(from: Long): Long
}

@Dao
interface LoanDao {
    @Insert suspend fun insert(l: Loan): Long

    @Query("SELECT * FROM loans ORDER BY createdTs DESC")
    fun all(): Flow<List<Loan>>

    @Query("SELECT * FROM loans WHERE id = :id")
    suspend fun get(id: Long): Loan?

    @Query("UPDATE loans SET settledTs = :ts WHERE id = :id")
    suspend fun settle(id: Long, ts: Long)

    @Query("SELECT COALESCE(SUM(paise), 0) FROM loans WHERE settledTs IS NULL")
    suspend fun owedTotal(): Long
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `loans` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`paise` INTEGER NOT NULL, " +
                "`note` TEXT NOT NULL, " +
                "`createdTs` INTEGER NOT NULL, " +
                "`dueTs` INTEGER, " +
                "`settledTs` INTEGER)"
        )
    }
}

@Database(entities = [Txn::class, Loan::class], version = 2, exportSchema = false)
abstract class KharchaDb : RoomDatabase() {
    abstract fun dao(): TxnDao
    abstract fun loans(): LoanDao

    companion object {
        @Volatile private var inst: KharchaDb? = null

        fun get(c: Context): KharchaDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, KharchaDb::class.java, "kharcha.db")
                .addMigrations(MIGRATION_1_2)
                .build().also { inst = it }
        }
    }
}
