package org.kaziprst.bready.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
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
    version = 3,
    exportSchema = true
)
abstract class BreadyDatabase : RoomDatabase() {

    abstract fun recipeDao(): RecipeDao

    companion object {
        private const val DATABASE_NAME = "bready.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recipes ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
                val orderedIds = mutableListOf<Long>()
                db.query("SELECT id FROM recipes ORDER BY updatedAt DESC, id DESC").use { cursor ->
                    while (cursor.moveToNext()) {
                        orderedIds.add(cursor.getLong(0))
                    }
                }
                orderedIds.forEachIndexed { index, id ->
                    db.execSQL("UPDATE recipes SET sortOrder = ? WHERE id = ?", arrayOf<Any>(index, id))
                }
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recipes ADD COLUMN sharedBy TEXT")
            }
        }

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
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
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
