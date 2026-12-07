
package com.alexender.fileconverter.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface ConversionDao {

    @Insert
    fun insertConversion(
        record: ConversionRecord
    ): Long

    @Query(
        """
        SELECT * FROM conversion_history
        ORDER BY created_at DESC, id DESC
        """
    )
    fun getAllConversions(): List<ConversionRecord>

    @Query("DELETE FROM conversion_history")
    fun clearHistory(): Int
}
