package com.alexender.fileconverter.adapters

import android.graphics.BitmapFactory
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.recyclerview.widget.RecyclerView
import com.alexender.fileconverter.R
import com.alexender.fileconverter.model.SelectedImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ImageAdapter(
    private val images: MutableList<SelectedImage>,
    private val onDeleteClick: (Int) -> Unit,
    private val onRotateClick: (Int) -> Unit,
    private val scope: LifecycleCoroutineScope
) : RecyclerView.Adapter<ImageAdapter.ImageViewHolder>() {

    class ImageViewHolder(
        view: View
    ) : RecyclerView.ViewHolder(view) {

        var previewJob: Job?= null

        val imagePreview: ImageView =
            view.findViewById(
                R.id.imagePreview
            )

        val imageName: TextView =
            view.findViewById(
                R.id.imageName
            )

        val rotateButton: Button =
            view.findViewById(
                R.id.rotateButton
            )

        val deleteButton: ImageButton =
            view.findViewById(
                R.id.deleteButton
            )
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): ImageViewHolder {

        val view =
            LayoutInflater
                .from(parent.context)
                .inflate(
                    R.layout.item_image,
                    parent,
                    false
                )

        return ImageViewHolder(view)
    }

    override fun onBindViewHolder(
        holder: ImageViewHolder,
        position: Int
    ) {

        val image =
            images[position]

        val imageUri = image.uri

        holder.imagePreview
            .setImageURI(image.uri)

        holder.imagePreview.rotation =
            image.rotation.toFloat()

        holder.imageName.text =
            image.uri.lastPathSegment
                ?: "Изображение"

        holder.rotateButton
            .setOnClickListener {

                val currentPosition =
                    holder.bindingAdapterPosition

                if (
                    currentPosition !=
                    RecyclerView.NO_POSITION
                ) {

                    onRotateClick(
                        currentPosition
                    )
                }
            }

        holder.deleteButton
            .setOnClickListener {

                val currentPosition =
                    holder.bindingAdapterPosition

                if (
                    currentPosition !=
                    RecyclerView.NO_POSITION
                ) {

                    onDeleteClick(
                        currentPosition
                    )
                }
            }

        holder.previewJob?.cancel()
        holder.imagePreview.setImageDrawable(null)

        holder.previewJob = scope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                val resolver = holder.itemView.context.contentResolver

                val options = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }

                resolver.openInputStream(image.uri)?.use {
                    BitmapFactory.decodeStream(it, null, options)
                }

                var sample = 1

                while (
                    options.outWidth / sample > 200 ||
                    options.outHeight / sample > 200
                ) {
                    sample *= 2
                }

                val decorateOptions = BitmapFactory.Options().apply {
                    inSampleSize = sample
                }

                resolver.openInputStream(image.uri)?.use {
                    BitmapFactory.decodeStream(it, null, decorateOptions)
                }
            }
            holder.imagePreview.setImageBitmap(bitmap)
        }
    }

    override fun getItemCount(): Int {
        return images.size
    }

    override fun onViewRecycled(holder: ImageViewHolder) {
        holder.previewJob?.cancel()
        holder.previewJob = null
        holder.imagePreview.setImageDrawable(null)
        super.onViewRecycled(holder)
    }
}