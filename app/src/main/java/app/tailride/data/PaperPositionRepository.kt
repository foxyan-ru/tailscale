package app.tailride.data

import app.tailride.core.PaperPosition
import app.tailride.data.db.PaperPositionDao
import app.tailride.data.db.PaperPositionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PaperPositionRepository(private val dao: PaperPositionDao) {
  val positions: Flow<List<PaperPosition>> =
    dao.observeAll().map { rows -> rows.map { it.toDomain() } }

  suspend fun save(position: PaperPosition) {
    dao.insert(PaperPositionEntity.fromDomain(position))
  }
}
