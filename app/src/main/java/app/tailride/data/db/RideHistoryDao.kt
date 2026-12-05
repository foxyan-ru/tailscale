package app.tailride.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RideHistoryDao {
  @Query("SELECT * FROM ride_history ORDER BY createdAt DESC")
  fun observeAll(): Flow<List<RideHistoryEntity>>

  @Query("SELECT * FROM ride_history WHERE rideId = :rideId LIMIT 1")
  suspend fun getById(rideId: String): RideHistoryEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: RideHistoryEntity)

  @Query("UPDATE ride_history SET sealedSignature = :signature WHERE rideId = :rideId")
  suspend fun updateSealedSignature(rideId: String, signature: String)
}
