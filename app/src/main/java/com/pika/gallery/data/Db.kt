package com.pika.gallery.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val mediaId: Long,
    val dateModified: Long,
    val lat: Double?,
    val lng: Double?,
    val make: String?,
    val model: String?,
    val placeKey: String?,
    /** Date taken read from the file itself (EXIF / video metadata), epoch ms. */
    val taken: Long? = null,
)

data class MetaStamp(val mediaId: Long, val dateModified: Long)

@Entity(tableName = "places")
data class PlaceEntity(@PrimaryKey val key: String, val name: String, val subtitle: String?)

@Entity(tableName = "sync_folders")
data class SyncFolderEntity(
    @PrimaryKey val bucketId: Long,
    val name: String,
    val enabled: Boolean,
    val driveFolderId: String?,
    val lastSync: Long,
)

@Entity(tableName = "uploads")
data class UploadEntity(
    @PrimaryKey val mediaId: Long,
    val bucketId: Long,
    val driveFileId: String,
    val size: Long,
    val uploadedAt: Long,
)

data class BucketCount(val bucketId: Long, val count: Int)

@Dao
interface MetaDao {
    @Query("SELECT * FROM meta")
    fun observeAll(): Flow<List<MetaEntity>>

    @Query("SELECT mediaId, dateModified FROM meta")
    suspend fun stamps(): List<MetaStamp>

    @Upsert
    suspend fun upsert(items: List<MetaEntity>)

    @Query("DELETE FROM meta WHERE mediaId IN (:ids)")
    suspend fun delete(ids: List<Long>)

    @Query("DELETE FROM meta")
    suspend fun clear()

    @Query("SELECT mediaId FROM meta WHERE lat IS NULL")
    suspend fun idsWithoutLocation(): List<Long>

    @Query("SELECT mediaId FROM meta WHERE taken IS NULL")
    suspend fun idsWithoutTaken(): List<Long>

    @Query("SELECT DISTINCT placeKey FROM meta WHERE placeKey IS NOT NULL AND placeKey NOT IN (SELECT `key` FROM places)")
    suspend fun unresolvedPlaceKeys(): List<String>
}

@Dao
interface PlaceDao {
    @Query("SELECT * FROM places")
    fun observeAll(): Flow<List<PlaceEntity>>

    @Upsert
    suspend fun upsert(place: PlaceEntity)
}

@Dao
interface SyncDao {
    @Query("SELECT * FROM sync_folders")
    fun observeFolders(): Flow<List<SyncFolderEntity>>

    @Query("SELECT * FROM sync_folders")
    suspend fun folders(): List<SyncFolderEntity>

    @Upsert
    suspend fun upsertFolder(folder: SyncFolderEntity)

    @Query("UPDATE sync_folders SET driveFolderId = :driveId WHERE bucketId = :bucketId")
    suspend fun setDriveFolder(bucketId: Long, driveId: String?)

    @Query("UPDATE sync_folders SET lastSync = :time WHERE bucketId = :bucketId")
    suspend fun setLastSync(bucketId: Long, time: Long)

    @Query("UPDATE sync_folders SET driveFolderId = NULL")
    suspend fun resetDriveFolders()

    @Query("SELECT bucketId, COUNT(*) AS count FROM uploads GROUP BY bucketId")
    fun observeUploadCounts(): Flow<List<BucketCount>>

    @Query("SELECT mediaId FROM uploads")
    suspend fun uploadedIds(): List<Long>

    @Query("SELECT * FROM uploads")
    suspend fun allUploads(): List<UploadEntity>

    @Query("DELETE FROM uploads WHERE mediaId IN (:ids)")
    suspend fun deleteUploads(ids: List<Long>)

    @Query("SELECT driveFileId FROM uploads")
    suspend fun linkedDriveIds(): List<String>

    @Upsert
    suspend fun insertUpload(upload: UploadEntity)

    @Query("DELETE FROM uploads")
    suspend fun clearUploads()
}

@Database(
    entities = [MetaEntity::class, PlaceEntity::class, SyncFolderEntity::class, UploadEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun meta(): MetaDao
    abstract fun places(): PlaceDao
    abstract fun sync(): SyncDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "pika.db")
                .addMigrations(object : androidx.room.migration.Migration(1, 2) {
                    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL("ALTER TABLE meta ADD COLUMN taken INTEGER")
                    }
                })
                .fallbackToDestructiveMigration()
                .build()
    }
}
