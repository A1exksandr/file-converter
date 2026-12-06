package com.alexender.fileconverter.data

data class ConversionRecord(
    val id: Long = 0,
    val fileName: String,
    val conversionType: String,
    val outputUri: String,
    val sizeBytes: Long,
    val createdAt: Long
)