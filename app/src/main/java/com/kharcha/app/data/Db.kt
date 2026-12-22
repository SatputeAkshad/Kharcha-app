package com.kharcha.app.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * paise < 0 = expense, paise > 0 = income.
 *
 * The last four fields exist for online sync: [uid] is a unique id that is the same on every device,
 * [updatedAt] decides which copy wins when two devices edit the same row, [deleted] keeps a "tombstone"
 * so a deletion reaches other devices, and [dirty] means "changed here, not uploaded yet".
 */
@Entity(tableName = "txns", indices = [Index(value = ["uid"], unique = true)])
data class Txn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val paise: Long,
    val category: String,
    val note: String = "",
    val ts: Long,
    val uid: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deleted: Boolean = false,
    val dirty: Boolean = true,
    /** True when the entry is cash in hand, which has its own balance. */
    @ColumnInfo(defaultValue = "0") val cash: Boolean = false,
)

/** Money you paid for someone else and want back. settledTs == null means still owed. */
@Entity(tableName = "loans", indices = [Index(value = ["uid"], unique = true)])
data class Loan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val paise: Long,
    val note: String = "",
    val createdTs: Long,
    val dueTs: Long? = null,
    val settledTs: Long? = null,
    val uid: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deleted: Boolean = false,
    val dirty: Boolean = true,
    /** Phone number of the person, so a reminder message can be sent to them. May be empty. */
    @ColumnInfo(defaultValue = "''") val phone: String = "",
)

@Dao
interface TxnDao {
    @Insert suspend fun insert(t: Txn): Long
    @Update suspend fun update(t: Txn)

    /** Deleting is a flag, not a real delete, so the deletion can be synced to other devices. */
    @Query("UPDATE txns SET deleted = 1, dirty = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Long, now: Long)

    @Query("SELECT * FROM txns WHERE deleted = 0 ORDER BY ts DESC")
    fun all(): Flow<List<Txn>>

    /** Bank / UPI balance: everything that is not cash. */
    @Query("SELECT COALESCE(SUM(paise), 0) FROM txns WHERE deleted = 0 AND cash = 0")
    suspend fun balance(): Long

    @Query("SELECT COALESCE(SUM(paise), 0) FROM txns WHERE deleted = 0 AND cash = 1")
    suspend fun cashBalance(): Long

    /** Real spending only: balance corrections and money lent to others don't count. */
    @Query("SELECT COALESCE(SUM(-paise), 0) FROM txns WHERE deleted = 0 AND paise < 0 AND category NOT IN ('Adjust', 'Lent') AND ts >= :from")
    suspend fun spentSince(from: Long): Long

    @Query("SELECT * FROM txns WHERE dirty = 1")
    suspend fun dirtyRows(): List<Txn>

    /** Marks a row uploaded, unless it was edited again while the upload was running. */
    @Query("UPDATE txns SET dirty = 0 WHERE uid = :uid AND updatedAt = :updatedAt")
    suspend fun markClean(uid: String, updatedAt: Long)

    @Query("SELECT * FROM txns WHERE uid = :uid LIMIT 1")
    suspend fun byUid(uid: String): Txn?
}

@Dao
interface LoanDao {
    @Insert suspend fun insert(l: Loan): Long
    @Update suspend fun update(l: Loan)

    @Query("SELECT * FROM loans WHERE deleted = 0 ORDER BY createdTs DESC")
    fun all(): Flow<List<Loan>>

    @Query("SELECT * FROM loans WHERE id = :id")
    suspend fun get(id: Long): Loan?

    @Query("UPDATE loans SET settledTs = :ts, dirty = 1, updatedAt = :ts WHERE id = :id")
    suspend fun settle(id: Long, ts: Long)

    @Query("SELECT COALESCE(SUM(paise), 0) FROM loans WHERE settledTs IS NULL AND deleted = 0")
    suspend fun owedTotal(): Long

    @Query("SELECT * FROM loans WHERE dirty = 1")
    suspend fun dirtyRows(): List<Loan>

    @Query("UPDATE loans SET dirty = 0 WHERE uid = :uid AND updatedAt = :updatedAt")
    suspend fun markClean(uid: String, updatedAt: Long)

    @Query("SELECT * FROM loans WHERE uid = :uid LIMIT 1")
    suspend fun byUid(uid: String): Loan?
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

/** Adds the sync columns. Every existing row gets its own unique id and is marked "not uploaded yet". */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE `txns_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `paise` INTEGER NOT NULL, `category` TEXT NOT NULL, " +
                "`note` TEXT NOT NULL, `ts` INTEGER NOT NULL, `uid` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                "`deleted` INTEGER NOT NULL, `dirty` INTEGER NOT NULL)"
        )
        db.execSQL(
            "INSERT INTO `txns_new` (id, paise, category, note, ts, uid, updatedAt, deleted, dirty) " +
                "SELECT id, paise, category, note, ts, lower(hex(randomblob(16))), ts, 0, 1 FROM `txns`"
        )
        db.execSQL("DROP TABLE `txns`")
        db.execSQL("ALTER TABLE `txns_new` RENAME TO `txns`")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_txns_uid` ON `txns` (`uid`)")

        db.execSQL(
            "CREATE TABLE `loans_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `paise` INTEGER NOT NULL, " +
                "`note` TEXT NOT NULL, `createdTs` INTEGER NOT NULL, `dueTs` INTEGER, `settledTs` INTEGER, " +
                "`uid` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `dirty` INTEGER NOT NULL)"
        )
        db.execSQL(
            "INSERT INTO `loans_new` (id, name, paise, note, createdTs, dueTs, settledTs, uid, updatedAt, deleted, dirty) " +
                "SELECT id, name, paise, note, createdTs, dueTs, settledTs, lower(hex(randomblob(16))), " +
                "COALESCE(settledTs, createdTs), 0, 1 FROM `loans`"
        )
        db.execSQL("DROP TABLE `loans`")
        db.execSQL("ALTER TABLE `loans_new` RENAME TO `loans`")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_loans_uid` ON `loans` (`uid`)")
    }
}

/** Adds the cash flag. Every existing entry stays in the main (bank / UPI) balance. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `txns` ADD COLUMN `cash` INTEGER NOT NULL DEFAULT 0")
    }
}

/** Adds the phone number to loans. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `loans` ADD COLUMN `phone` TEXT NOT NULL DEFAULT ''")
    }
}

@Database(entities = [Txn::class, Loan::class], version = 5, exportSchema = false)
abstract class KharchaDb : RoomDatabase() {
    abstract fun dao(): TxnDao
    abstract fun loans(): LoanDao

    companion object {
        @Volatile private var inst: KharchaDb? = null

        fun get(c: Context): KharchaDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, KharchaDb::class.java, "kharcha.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build().also { inst = it }
        }
    }
}
