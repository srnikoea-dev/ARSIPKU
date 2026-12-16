package com.arsipguru.app

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Folder bertingkat: parentId == null berarti folder utama. */
@Entity(
    tableName = "folders",
    foreignKeys = [ForeignKey(
        entity = Folder::class,
        parentColumns = ["id"],
        childColumns = ["parentId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("parentId")]
)
data class Folder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val parentId: Long? = null,
    val name: String,
    val color: Long,
    val emoji: String,
    val locked: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "documents",
    foreignKeys = [ForeignKey(
        entity = Folder::class,
        parentColumns = ["id"],
        childColumns = ["folderId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("folderId")]
)
data class Doc(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val fileName: String,   // nama file di penyimpanan internal aplikasi
    val mime: String,
    val sizeBytes: Long,
    val folderId: Long,
    val createdAt: Long
)

@Dao
interface ArchiveDao {
    @Query("SELECT * FROM folders ORDER BY sortOrder, id")
    fun folders(): Flow<List<Folder>>

    @Query("SELECT * FROM documents ORDER BY createdAt DESC")
    fun documents(): Flow<List<Doc>>

    @Query("SELECT COUNT(*) FROM folders")
    suspend fun folderCount(): Int

    @Insert suspend fun insertFolder(f: Folder): Long
    @Update suspend fun updateFolder(f: Folder)
    @Delete suspend fun deleteFolder(f: Folder)

    @Query("UPDATE folders SET locked = 0")
    suspend fun unlockAll()

    @Insert suspend fun insertDoc(d: Doc): Long
    @Update suspend fun updateDoc(d: Doc)
    @Delete suspend fun deleteDocs(docs: List<Doc>)
}

@Database(entities = [Folder::class, Doc::class], version = 2, exportSchema = false)
abstract class ArchiveDb : RoomDatabase() {
    abstract fun dao(): ArchiveDao

    companion object {
        @Volatile private var instance: ArchiveDb? = null
        fun get(context: Context): ArchiveDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, ArchiveDb::class.java, "arsip.db")
                .fallbackToDestructiveMigration()
                .build().also { instance = it }
        }
    }
}
