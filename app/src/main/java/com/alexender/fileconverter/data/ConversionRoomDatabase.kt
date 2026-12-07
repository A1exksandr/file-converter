
package com.alexender.fileconverter.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ConversionRecord::class],
    version = 2,
    exportSchema = false
)
abstract class ConversionRoomDatabase : RoomDatabase() {

    abstract fun conversionDao(): ConversionDao

    companion object {

        private const val DATABASE_NAME = "convectorfiles.db"

        private val MIGRATION_1_2 = object : Migration(1, 2) {

            override fun migrate(db: SupportSQLiteDatabase) {

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS conversion_history_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        file_name TEXT NOT NULL,
                        conversion_type TEXT NOT NULL,
                        output_uri TEXT NOT NULL,
                        size_bytes INTEGER NOT NULL,
                        created_at INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    INSERT INTO conversion_history_new
                    (id, file_name, conversion_type,
                     output_uri, size_bytes, created_at)
                    SELECT
                        id, file_name, conversion_type,
                        output_uri, size_bytes, created_at
                    FROM conversion_history
                    """.trimIndent()
                )

                db.execSQL(
                    "DROP TABLE conversion_history"
                )

                db.execSQL(
                    """
                    ALTER TABLE conversion_history_new
                    RENAME TO conversion_history
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: ConversionRoomDatabase? = null

        fun getInstance(
            context: Context
        ): ConversionRoomDatabase {

            return INSTANCE ?: synchronized(this) {

                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ConversionRoomDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
