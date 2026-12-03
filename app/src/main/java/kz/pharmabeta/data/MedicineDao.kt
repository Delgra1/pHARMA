package kz.pharmabeta.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicineDao {
    @Query("""SELECT * FROM medicines
        WHERE name LIKE '%' || :query || '%'
        OR activeIngredient LIKE '%' || :query || '%'
        OR category LIKE '%' || :query || '%'
        ORDER BY name COLLATE NOCASE""")
    fun search(query: String): Flow<List<Medicine>>

    @Query("SELECT COUNT(*) FROM medicines")
    suspend fun count(): Int

    @Query("SELECT * FROM medicines WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): Medicine?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: Medicine): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<Medicine>)

    @Update
    suspend fun update(item: Medicine)

    @Delete
    suspend fun delete(item: Medicine)
}
