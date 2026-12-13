package org.kaziprst.bready.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import org.kaziprst.bready.data.local.dao.RecipeDao
import org.kaziprst.bready.data.local.entity.Ingredient
import org.kaziprst.bready.data.local.entity.Recipe
import org.kaziprst.bready.data.local.entity.ScheduleStep

@Database(
    entities = [
        Recipe::class,
        Ingredient::class,
        ScheduleStep::class
    ],
    version = 1,
    exportSchema = true
)
abstract class BreadyDatabase : RoomDatabase() {

    abstract fun recipeDao(): RecipeDao

    companion object {
        private const val DATABASE_NAME = "bready.db"

        @Volatile
        private var INSTANCE: BreadyDatabase? = null

        fun getInstance(context: Context): BreadyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): BreadyDatabase {
            return Room.databaseBuilder(
                appContext,
                BreadyDatabase::class.java,
                DATABASE_NAME
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        DatabaseSeeder.resetAppliedSeeds(appContext)
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        DatabaseSeeder.seedMissing(db, appContext)
                    }
                })
                .build()
        }
    }
}
