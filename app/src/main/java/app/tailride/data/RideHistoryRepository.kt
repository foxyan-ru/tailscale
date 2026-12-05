package app.tailride.data

import app.tailride.core.RideResult
import app.tailride.data.db.RideHistoryDao
import app.tailride.data.db.RideHistoryEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RideHistoryRepository(private val dao: RideHistoryDao) {

  val history: Flow<List<RideResult>> =
    dao.observeAll().map { entities -> entities.map { it.toRideResult() } }

  suspend fun saveRide(result: RideResult) {
    dao.insert(RideHistoryEntity.fromRideResult(result))
  }

  suspend fun getRide(rideId: String): RideResult? = dao.getById(rideId)?.toRideResult()

  suspend fun sealRide(rideId: String, signature: String) {
    dao.updateSealedSignature(rideId, signature)
  }
}
