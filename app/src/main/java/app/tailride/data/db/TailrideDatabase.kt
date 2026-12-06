package app.tailride.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [RideHistoryEntity::class, CourseCacheEntity::class],
  version = 3,
  exportSchema = false,
)
abstract class TailrideDatabase : RoomDatabase() {
  abstract fun rideHistoryDao(): RideHistoryDao

  abstract fun courseCacheDao(): CourseCacheDao

  companion object {
    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `course_cache` (
              `cacheKey` TEXT NOT NULL,
              `assetKey` TEXT NOT NULL,
              `rangeCode` TEXT NOT NULL,
              `payloadJson` TEXT NOT NULL,
              `cachedAtMs` INTEGER NOT NULL,
              `dateLabel` TEXT NOT NULL,
              PRIMARY KEY(`cacheKey`)
            )
            """.trimIndent(),
          )
        }
      }

    val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE `ride_history` ADD COLUMN `worstFromStartPct` REAL NOT NULL DEFAULT 0.0",
          )
        }
      }

    @Volatile private var instance: TailrideDatabase? = null

    fun getInstance(context: Context): TailrideDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                TailrideDatabase::class.java,
                "tailride.db",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
              .build()
              .also { instance = it }
        }
  }
}
