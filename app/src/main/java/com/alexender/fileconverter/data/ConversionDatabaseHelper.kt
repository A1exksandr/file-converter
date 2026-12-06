package com.alexender.fileconverter.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class ConversionDatabaseHelper private constructor(
    context: Context
) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    companion object {
        private const val DATABASE_NAME = "convectorfiles.db"
        private const val DATABASE_VERSION = 1

        private const val TABLE_HISTORY = "conversion_history"

        private const val COLUMN_ID = "id"
        private const val COLUMN_FILE_NAME = "file_name"
        private const val COLUMN_CONVERSION_TYPE = "conversion_type"
        private const val COLUMN_OUTPUT_URI = "output_uri"
        private const val COLUMN_SIZE_BYTES = "size_bytes"
        private const val COLUMN_CREATED_AT = "created_at"

        @Volatile
        private var INSTANCE: ConversionDatabaseHelper? = null

        fun getInstance(
            context: Context
        ): ConversionDatabaseHelper {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ConversionDatabaseHelper(
                    context.applicationContext
                ).also {
                    INSTANCE = it
                }
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_HISTORY (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_FILE_NAME TEXT NOT NULL,
                $COLUMN_CONVERSION_TYPE TEXT NOT NULL,
                $COLUMN_OUTPUT_URI TEXT NOT NULL,
                $COLUMN_SIZE_BYTES INTEGER NOT NULL,
                $COLUMN_CREATED_AT INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        // Пока используется первая версия схемы.
        // Миграции добавим при изменении структуры таблицы.
    }

    /**
     * INSERT
     *
     * Добавляет запись об успешном преобразовании.
     *
     * Возвращает ID новой записи.
     */
    fun insertConversion(
        record: ConversionRecord
    ): Long {

        val values = ContentValues().apply {
            put(COLUMN_FILE_NAME, record.fileName)
            put(COLUMN_CONVERSION_TYPE, record.conversionType)
            put(COLUMN_OUTPUT_URI, record.outputUri)
            put(COLUMN_SIZE_BYTES, record.sizeBytes)
            put(COLUMN_CREATED_AT, record.createdAt)
        }

        return writableDatabase.insertOrThrow(
            TABLE_HISTORY,
            null,
            values
        )
    }

    /**
     * SELECT
     *
     * Возвращает историю преобразований.
     * Сначала новые записи, затем старые.
     */
    fun getAllConversions(): List<ConversionRecord> {

        val history = mutableListOf<ConversionRecord>()

        val cursor = readableDatabase.query(
            TABLE_HISTORY,
            null,
            null,
            null,
            null,
            null,
            "$COLUMN_CREATED_AT DESC, $COLUMN_ID DESC"
        )

        cursor.use {
            val idIndex =
                it.getColumnIndexOrThrow(COLUMN_ID)

            val fileNameIndex =
                it.getColumnIndexOrThrow(COLUMN_FILE_NAME)

            val typeIndex =
                it.getColumnIndexOrThrow(COLUMN_CONVERSION_TYPE)

            val uriIndex =
                it.getColumnIndexOrThrow(COLUMN_OUTPUT_URI)

            val sizeIndex =
                it.getColumnIndexOrThrow(COLUMN_SIZE_BYTES)

            val dateIndex =
                it.getColumnIndexOrThrow(COLUMN_CREATED_AT)

            while (it.moveToNext()) {
                history.add(
                    ConversionRecord(
                        id = it.getLong(idIndex),
                        fileName = it.getString(fileNameIndex),
                        conversionType = it.getString(typeIndex),
                        outputUri = it.getString(uriIndex),
                        sizeBytes = it.getLong(sizeIndex),
                        createdAt = it.getLong(dateIndex)
                    )
                )
            }
        }

        return history
    }

    /**
     * DELETE
     *
     * Удаляет все записи истории.
     * Физические PDF и изображения не удаляются.
     *
     * Возвращает количество удалённых записей.
     */
    fun clearHistory(): Int {

        return writableDatabase.delete(
            TABLE_HISTORY,
            null,
            null
        )
    }
}