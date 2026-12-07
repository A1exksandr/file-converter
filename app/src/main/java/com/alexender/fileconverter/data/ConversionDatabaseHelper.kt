
package com.alexender.fileconverter.data

import android.content.Context

class ConversionDatabaseHelper private constructor(
    context: Context
) {

    private val dao = ConversionRoomDatabase
        .getInstance(context)
        .conversionDao()

    companion object {

        @Volatile
        private var INSTANCE: ConversionDatabaseHelper? = null

        fun getInstance(
            context: Context
        ): ConversionDatabaseHelper {

            return INSTANCE ?: synchronized(this) {

                INSTANCE ?: ConversionDatabaseHelper(
                    context.applicationContext
                ).also { INSTANCE = it }
            }
        }
    }

    fun insertConversion(
        record: ConversionRecord
    ): Long {
        return dao.insertConversion(record)
    }

    fun getAllConversions(): List<ConversionRecord> {
        return dao.getAllConversions()
    }

    fun clearHistory(): Int {
        return dao.clearHistory()
    }
}
