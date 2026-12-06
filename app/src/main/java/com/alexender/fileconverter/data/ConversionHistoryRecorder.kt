package com.alexender.fileconverter.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ConversionHistoryRecorder(
    context: Context
) {

    private val appContext =
        context.applicationContext

    private val database by lazy {
        ConversionDatabaseHelper.getInstance(appContext)
    }

    /**
     * Сохраняет историю после успешного
     * преобразования изображений в PDF.
     *
     * Вызывается из coroutine.
     */
    suspend fun recordPdf(
        fileName: String,
        outputUri: Uri,
        sizeBytes: Long
    ) {
        withContext(Dispatchers.IO) {
            insertSafely(
                ConversionRecord(
                    fileName = fileName,
                    conversionType = "IMAGE_TO_PDF",
                    outputUri = outputUri.toString(),
                    sizeBytes = sizeBytes,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    /**
     * Сохраняет историю после успешного
     * преобразования PDF в изображение.
     *
     * Вызывать из фонового потока.
     */
    fun recordImage(
        fileName: String,
        outputUri: Uri
    ) {

        val sizeBytes = getFileSize(outputUri)

        insertSafely(
            ConversionRecord(
                fileName = fileName,
                conversionType = "PDF_TO_IMAGE",
                outputUri = outputUri.toString(),
                sizeBytes = sizeBytes,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    /**
     * Определяет размер созданного файла.
     */
    private fun getFileSize(
        uri: Uri
    ): Long {

        return try {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->

                val index =
                    cursor.getColumnIndex(
                        OpenableColumns.SIZE
                    )

                if (
                    index >= 0 &&
                    cursor.moveToFirst() &&
                    !cursor.isNull(index)
                ) {
                    cursor.getLong(index)
                } else {
                    0L
                }
            } ?: 0L

        } catch (e: Exception) {

            Log.w(
                "Convectorfiles",
                "Не удалось определить размер файла",
                e
            )

            0L
        }
    }

    /**
     * Добавляет запись в SQLite.
     *
     * Если база недоступна, ошибка фиксируется
     * в Logcat, но уже созданный файл сохраняется.
     */
    private fun insertSafely(
        record: ConversionRecord
    ) {
        try {
            val id = database.insertConversion(record)

            Log.d(
                "Convectorfiles",
                "Запись истории сохранена. ID=$id"
            )

        } catch (e: Exception) {

            Log.e(
                "Convectorfiles",
                "Не удалось сохранить запись истории",
                e
            )
        }
    }
}