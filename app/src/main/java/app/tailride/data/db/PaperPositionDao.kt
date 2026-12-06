package app.tailride.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PaperPositionDao {
  @Query("SELECT * FROM paper_positions ORDER BY createdAtUnix DESC")
  fun observeAll(): Flow<List<PaperPositionEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(position: PaperPositionEntity)
}
