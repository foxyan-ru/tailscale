package app.tailride.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [RideHistoryEntity::class], version = 1, exportSchema = false)
abstract class TailrideDatabase : RoomDatabase() {
  abstract fun rideHistoryDao(): RideHistoryDao

  companion object {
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
              .build()
              .also { instance = it }
        }
  }
}
