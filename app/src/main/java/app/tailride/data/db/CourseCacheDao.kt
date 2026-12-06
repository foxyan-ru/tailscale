package app.tailride.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface CourseCacheDao {
  @Query("SELECT * FROM course_cache WHERE cacheKey = :cacheKey LIMIT 1")
  suspend fun get(cacheKey: String): CourseCacheEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: CourseCacheEntity)
}
