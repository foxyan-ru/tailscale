package app.tailride.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [RideHistoryEntity::class, CourseCacheEntity::class, PaperPositionEntity::class],
  version = 6,
  exportSchema = false,
)
abstract class TailrideDatabase : RoomDatabase() {
  abstract fun rideHistoryDao(): RideHistoryDao

  abstract fun courseCacheDao(): CourseCacheDao

  abstract fun paperPositionDao(): PaperPositionDao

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
            "ALTER TABLE `ride_history` ADD COLUMN `worstFromStartPct` REAL DEFAULT NULL",
          )
        }
      }

    val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `paper_positions` (
              `positionId` TEXT NOT NULL,
              `assetKey` TEXT NOT NULL,
              `assetName` TEXT NOT NULL,
              `assetSymbol` TEXT NOT NULL,
              `usdAmount` REAL NOT NULL,
              `entryPriceUsd` REAL NOT NULL,
              `quantity` REAL NOT NULL,
              `courseHash` TEXT NOT NULL,
              `signature` TEXT NOT NULL,
              `createdAtUnix` INTEGER NOT NULL,
              PRIMARY KEY(`positionId`)
            )
            """.trimIndent(),
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_paper_positions_assetKey` ON `paper_positions` (`assetKey`)")
          db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_paper_positions_signature` ON `paper_positions` (`signature`)")
        }
      }

    val MIGRATION_4_5 =
      object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE `paper_positions` RENAME TO `paper_positions_old`")
          db.execSQL(
            """
            CREATE TABLE `paper_positions` (
              `positionId` TEXT NOT NULL,
              `assetKey` TEXT NOT NULL,
              `assetName` TEXT NOT NULL,
              `assetSymbol` TEXT NOT NULL,
              `usdAmount` REAL NOT NULL,
              `entryPriceUsd` REAL NOT NULL,
              `quantity` REAL NOT NULL,
              `courseHash` TEXT NOT NULL,
              `signature` TEXT,
              `createdAtUnix` INTEGER NOT NULL,
              PRIMARY KEY(`positionId`)
            )
            """.trimIndent(),
          )
          db.execSQL(
            """
            INSERT INTO `paper_positions` (
              `positionId`, `assetKey`, `assetName`, `assetSymbol`,
              `usdAmount`, `entryPriceUsd`, `quantity`, `courseHash`,
              `signature`, `createdAtUnix`
            )
            SELECT
              `positionId`, `assetKey`, `assetName`, `assetSymbol`,
              `usdAmount`, `entryPriceUsd`, `quantity`, `courseHash`,
              `signature`, `createdAtUnix`
            FROM `paper_positions_old`
            """.trimIndent(),
          )
          db.execSQL("DROP TABLE `paper_positions_old`")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_paper_positions_assetKey` ON `paper_positions` (`assetKey`)")
          db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_paper_positions_signature` ON `paper_positions` (`signature`)")
        }
      }

    val MIGRATION_5_6 =
      object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
          // Existing records contain the old ridden-only stats and cannot be recomputed
          // without their original price-bin snapshots.
          db.execSQL(
            "ALTER TABLE `ride_history` ADD COLUMN `fullRangeStats` INTEGER NOT NULL DEFAULT 0",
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
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
              .build()
              .also { instance = it }
        }
  }
}
