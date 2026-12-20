package com.clonehub.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * One row per clone the user asked CloneHub to create.
 *
 * With the work-profile architecture there is at most one real clone per
 * package (the copy inside the managed profile), so [packageName] is the
 * primary key. The record is bookkeeping only: the actual isolated app and
 * its data live in the work profile and are owned by Android, not by us.
 */
@Entity(tableName = "clones")
data class CloneRecord(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    /** User-visible instance name, e.g. "WhatsApp — Clone 1". */
    val instanceName: String,
    /** PENDING = enable request sent, ACTIVE = seen in work profile,
     *  MISSING = record exists but app not found in work profile. */
    val status: String,
    val createdAtMillis: Long,
    val lastLaunchedAtMillis: Long = 0L
) {
    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_MISSING = "MISSING"
    }
}

@Dao
interface CloneDao {
    @Query("SELECT * FROM clones ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<CloneRecord>>

    @Query("SELECT * FROM clones WHERE packageName = :packageName")
    suspend fun find(packageName: String): CloneRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: CloneRecord)

    @Update
    suspend fun update(record: CloneRecord)

    @Query("DELETE FROM clones WHERE packageName = :packageName")
    suspend fun delete(packageName: String)
}

@Database(entities = [CloneRecord::class], version = 1, exportSchema = false)
abstract class CloneHubDatabase : RoomDatabase() {
    abstract fun cloneDao(): CloneDao
}
