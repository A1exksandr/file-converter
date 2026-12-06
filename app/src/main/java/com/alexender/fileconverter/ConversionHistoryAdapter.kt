
package com.alexender.fileconverter.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.alexender.fileconverter.R
import com.alexender.fileconverter.data.ConversionRecord
import java.text.DateFormat
import java.util.Date
import java.util.Locale

class ConversionHistoryAdapter :
    ListAdapter<
            ConversionRecord,
            ConversionHistoryAdapter.HistoryViewHolder
            >(HistoryDiffCallback()) {

    class HistoryViewHolder(
        itemView: View
    ) : RecyclerView.ViewHolder(itemView) {

        val fileName: TextView =
            itemView.findViewById(R.id.historyFileName)

        val conversionType: TextView =
            itemView.findViewById(R.id.historyConversionType)

        val fileSize: TextView =
            itemView.findViewById(R.id.historyFileSize)

        val date: TextView =
            itemView.findViewById(R.id.historyDate)
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): HistoryViewHolder {

        val view = LayoutInflater
            .from(parent.context)
            .inflate(
                R.layout.item_conversion_history,
                parent,
                false
            )

        return HistoryViewHolder(view)
    }

    override fun onBindViewHolder(
        holder: HistoryViewHolder,
        position: Int
    ) {
        val record = getItem(position)
        val context = holder.itemView.context

        holder.fileName.text = record.fileName

        holder.conversionType.text = when (
            record.conversionType
        ) {
            "IMAGE_TO_PDF" ->
                context.getString(R.string.image_to_pdf)

            "PDF_TO_IMAGE" ->
                context.getString(R.string.pdf_to_images)

            else -> record.conversionType
        }

        val sizeMb =
            record.sizeBytes / 1024.0 / 1024.0

        holder.fileSize.text = if (record.sizeBytes > 0) {
            context.getString(
                R.string.history_size_mb,
                sizeMb
            )
        } else {
            context.getString(R.string.history_size_unknown)
        }

        val dateFormatter =
            DateFormat.getDateTimeInstance(
                DateFormat.SHORT,
                DateFormat.SHORT,
                Locale.getDefault()
            )

        holder.date.text = dateFormatter.format(
            Date(record.createdAt)
        )
    }

    private class HistoryDiffCallback :
        DiffUtil.ItemCallback<ConversionRecord>() {

        override fun areItemsTheSame(
            oldItem: ConversionRecord,
            newItem: ConversionRecord
        ): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(
            oldItem: ConversionRecord,
            newItem: ConversionRecord
        ): Boolean {
            return oldItem == newItem
        }
    }
}
