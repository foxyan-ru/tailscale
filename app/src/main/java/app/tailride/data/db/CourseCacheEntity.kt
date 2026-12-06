package app.tailride.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "course_cache")
data class CourseCacheEntity(
  @PrimaryKey val cacheKey: String,
  val assetKey: String,
  val rangeCode: String,
  val payloadJson: String,
  val cachedAtMs: Long,
  val dateLabel: String,
) {
  companion object {
    fun makeKey(assetKey: String, rangeCode: String): String = "${assetKey}_${rangeCode}"
  }
}
