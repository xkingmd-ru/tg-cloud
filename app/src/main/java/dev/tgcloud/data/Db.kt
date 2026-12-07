package dev.tgcloud.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "files")
data class FileEntity(
    @PrimaryKey val messageId: Long,
    val fileId: Int,            // TDLib remote file id (for downloadFile)
    val name: String,
    val size: Long,
    val mime: String,
    val date: Long,             // epoch ms
    val tags: String = "",      // comma-separated; simulates folders
    val description: String = "",
    val localPath: String? = null
)

@Dao
interface FileDao {
    @Query("SELECT * FROM files WHERE name LIKE '%' || :q || '%' OR tags LIKE '%' || :q || '%'")
    fun search(q: String): Flow<List<FileEntity>>

    @Query("SELECT * FROM files WHERE messageId = :id")
    suspend fun get(id: Long): FileEntity?

    @Upsert suspend fun upsert(f: FileEntity)

    @Query("DELETE FROM files WHERE messageId = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE files SET tags = :tags, description = :descr WHERE messageId = :id")
    suspend fun setMeta(id: Long, tags: String, descr: String)

    @Query("UPDATE files SET localPath = :path WHERE messageId = :id")
    suspend fun setLocal(id: Long, path: String?)
}

@Database(entities = [FileEntity::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() { abstract fun dao(): FileDao }

interface FileRepo {
    fun observe(q: String): Flow<List<FileEntity>>
    suspend fun get(id: Long): FileEntity?
    suspend fun save(f: FileEntity)
    suspend fun remove(id: Long)
    suspend fun setMeta(id: Long, tags: String, descr: String)
    suspend fun setLocal(id: Long, path: String?)
}

class RoomFileRepo(private val dao: FileDao) : FileRepo {
    override fun observe(q: String) = dao.search(q)
    override suspend fun get(id: Long) = dao.get(id)
    override suspend fun save(f: FileEntity) = dao.upsert(f)
    override suspend fun remove(id: Long) = dao.delete(id)
    override suspend fun setMeta(id: Long, tags: String, descr: String) = dao.setMeta(id, tags, descr)
    override suspend fun setLocal(id: Long, path: String?) = dao.setLocal(id, path)
}
