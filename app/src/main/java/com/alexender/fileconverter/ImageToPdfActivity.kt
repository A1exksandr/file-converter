package com.alexender.fileconverter

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.ViewGroup
import com.alexender.fileconverter.util.SystemBarsHelper
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.alexender.fileconverter.adapters.ImageAdapter
import com.alexender.fileconverter.model.SelectedImage
import com.alexender.fileconverter.viewmodel.ImageToPdfViewModel
import com.google.android.material.appbar.MaterialToolbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import com.alexender.fileconverter.data.ConversionHistoryRecorder
import com.alexender.fileconverter.camera.CameraCaptureManager

class ImageToPdfActivity : AppCompatActivity() {

    companion object {
        private const val PDF_CHANNEL_ID = "pdf_conversion"
        private const val PDF_NOTIFICATION_ID = 1001

        /*
         * Берём немного меньше 10 МБ,
         * чтобы не упереться ровно в лимит сервиса.
         */
        private const val TARGET_PDF_SIZE_BYTES =
            9_500_000L

        private const val BALANCED_MAX_SIZE =
            1800

        private const val MAXIMUM_MAX_SIZE =
            2500

        /*
         * Размеры, с которыми приложение будет
         * последовательно пробовать собрать PDF
         * в режиме "до 10 МБ".
         */
        private val SEND_MAX_SIZES =
            listOf(
                1800,
                1600,
                1400,
                1200,
                1000,
                800,
                650
            )
    }

    private enum class PageOrientation {
        AUTO,
        PORTRAIT,
        LANDSCAPE
    }

    private enum class PdfQualityMode {
        SEND_10_MB,
        BALANCED,
        MAXIMUM
    }

    private data class PdfBuildResult(
        val sizeBytes: Long,
        val maxImageSize: Int,
        val withinTarget: Boolean
    )

    private lateinit var selectImagesButton: Button
    private lateinit var selectedImagesText: TextView
    private lateinit var pdfNameEditText: EditText
    private lateinit var createPdfButton: Button

    private lateinit var orientationRadioGroup: RadioGroup
    private lateinit var qualityRadioGroup: RadioGroup

    private lateinit var progressContainer: View
    private lateinit var progressText: TextView
    private lateinit var pdfProgressBar: ProgressBar

    private lateinit var imagesRecyclerView: RecyclerView
    private lateinit var imageAdapter: ImageAdapter

    private val viewModel: ImageToPdfViewModel by viewModels()

    private lateinit var clearImageButton: Button
    private lateinit var cameraManager: CameraCaptureManager

    private val sessionPrefs by lazy {
        getSharedPreferences("convectorfiles_session", MODE_PRIVATE)
    }

    private fun saveSession() {
        // Persist image URIs, custom rotations and PDF settings.
        val imagesJson = JSONArray()
        viewModel.selectedImages.forEach { image ->
            imagesJson.put(JSONObject().apply {
                put("uri", image.uri.toString())
                put("rotation", image.rotation)
            })
        }
        sessionPrefs.edit()
            .putString("images", imagesJson.toString())
            .putString("pdfName", pdfNameEditText.text.toString())
            .putInt("orientation", orientationRadioGroup.checkedRadioButtonId)
            .putInt("quality", qualityRadioGroup.checkedRadioButtonId)
            .apply()
    }

    private fun restoreSession() {
        // ViewModel survives configuration changes. Do not duplicate its list.
        if (viewModel.selectedImages.isEmpty()) {
            val raw = sessionPrefs.getString("images", "[]") ?: "[]"
            try {
                val array = JSONArray(raw)
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    val uri = Uri.parse(item.getString("uri"))
                    // A persisted grant may be revoked if the source is removed.
                    val accessible = try {
                        contentResolver.openInputStream(uri)?.use { true } ?: false
                    } catch (_: Exception) {
                        false
                    }
                    if (accessible) {
                        viewModel.selectedImages.add(
                            SelectedImage(
                                uri = uri,
                                rotation = item.optInt("rotation", 0)
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                viewModel.clearImages()
            }
        }

        pdfNameEditText.setText(
            sessionPrefs.getString("pdfName", "Document") ?: "Document"
        )
        orientationRadioGroup.check(
            sessionPrefs.getInt("orientation", R.id.orientationAuto)
        )
        qualityRadioGroup.check(
            sessionPrefs.getInt("quality", R.id.qualitySend)
        )
    }

    override fun onPause() {
        if (::pdfNameEditText.isInitialized &&
            ::orientationRadioGroup.isInitialized &&
            ::qualityRadioGroup.isInitialized
        ) {
            saveSession()
        }
        super.onPause()
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {
            /*
             * Если уведомления запрещены,
             * создание PDF всё равно продолжается.
             */
        }

    private val selectImagesLauncher =
        registerForActivityResult(
            ActivityResultContracts.OpenMultipleDocuments()
        ) { uris ->
            if (uris.isNotEmpty()) {
                uris.forEach { uri ->
                    try {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    } catch (_: SecurityException) {
                        // Some document providers do not offer persistable grants.
                    }
                }
                viewModel.addImages(uris)
                imageAdapter.notifyDataSetChanged()
                updateImagesCount()
                updateRecyclerViewHeight()
                saveSession()
            }
        }

    private val savePdfLauncher =
        registerForActivityResult(
            ActivityResultContracts.CreateDocument(
                "application/pdf"
            )
        ) { uri ->

            if (uri != null) {
                createPdfInBackground(uri)
            }
        }

    override fun onCreate(
        savedInstanceState: Bundle?
    ) {
        super.onCreate(savedInstanceState)

        setContentView(
            R.layout.activity_image_to_pdf
        )

        createNotificationChannel()

        val toolbar =
            findViewById<MaterialToolbar>(
                R.id.toolbar
            )

        toolbar.setNavigationOnClickListener {
            finish()
        }
        val rootView = findViewById<ViewGroup>(
            android.R.id.content
        ).getChildAt(0)

        SystemBarsHelper.applyConverterInsets(rootView)

        selectImagesButton =
            findViewById(
                R.id.selectImagesButton
            )

        selectedImagesText =
            findViewById(
                R.id.selectedImagesText
            )

        pdfNameEditText =
            findViewById(
                R.id.pdfNameEditText
            )

        createPdfButton =
            findViewById(
                R.id.createPdfButton
            )

        orientationRadioGroup =
            findViewById(
                R.id.orientationRadioGroup
            )

        qualityRadioGroup =
            findViewById(
                R.id.qualityRadioGroup
            )

        progressContainer =
            findViewById(
                R.id.progressContainer
            )

        progressText =
            findViewById(
                R.id.progressText
            )

        pdfProgressBar =
            findViewById(
                R.id.pdfProgressBar
            )

        imagesRecyclerView =
            findViewById(
                R.id.imagesRecyclerView
            )

        restoreSession()
        setupRecyclerView()

        cameraManager = CameraCaptureManager(this) { uri ->

            viewModel.addImages(listOf(uri))

            imageAdapter.notifyDataSetChanged()
            updateImagesCount()
            updateRecyclerViewHeight()
            saveSession()
        }

        cameraManager.restoreState(savedInstanceState)

        findViewById<Button>(R.id.capturePhotoButton)
            .setOnClickListener {
                try {
                    cameraManager.takePhoto()
                } catch (e: Exception) {
                    Toast.makeText(
                        this,
                        R.string.camera_launch_error,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

        clearImageButton = findViewById(R.id.clearImagesButton)
        clearImageButton.setOnClickListener {
            viewModel.clearImages()
            imageAdapter.notifyDataSetChanged()
            updateImagesCount()
            updateRecyclerViewHeight()
            saveSession()
        }

        selectImagesButton.setOnClickListener {

            selectImagesLauncher.launch(
                arrayOf("image/*")
            )
        }

        createPdfButton.setOnClickListener {

            if (viewModel.selectedImages.isEmpty()) {

                Toast.makeText(
                    this,
                    "Сначала выберите изображения",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            val pdfName =
                pdfNameEditText
                    .text
                    .toString()
                    .trim()

            if (pdfName.isEmpty()) {

                Toast.makeText(
                    this,
                    "Введите имя PDF",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            savePdfLauncher.launch(
                "$pdfName.pdf"
            )
        }

        updateImagesCount()
        updateRecyclerViewHeight()
    }

    /*
     * ============================================================
     * RECYCLER VIEW
     * ============================================================
     */

    private fun setupRecyclerView() {

        imageAdapter =
            ImageAdapter(
                images =
                    viewModel.selectedImages,
                scope = lifecycleScope,

                onDeleteClick = { position ->

                    viewModel.removeImage(
                        position
                    )

                    imageAdapter.notifyItemRemoved(
                        position
                    )

                    updateImagesCount()
                    updateRecyclerViewHeight()
                    saveSession()
                },

                onRotateClick = { position ->

                    viewModel.rotateImage(
                        position
                    )

                    imageAdapter.notifyItemChanged(
                        position
                    )
                    saveSession()
                }
            )

        imagesRecyclerView.layoutManager =
            LinearLayoutManager(this)

        imagesRecyclerView.adapter =
            imageAdapter

        val itemTouchHelper =
            ItemTouchHelper(
                object :
                    ItemTouchHelper.SimpleCallback(
                        ItemTouchHelper.UP or
                                ItemTouchHelper.DOWN,
                        0
                    ) {

                    override fun onMove(
                        recyclerView: RecyclerView,
                        viewHolder: RecyclerView.ViewHolder,
                        target: RecyclerView.ViewHolder
                    ): Boolean {

                        val fromPosition =
                            viewHolder.bindingAdapterPosition

                        val toPosition =
                            target.bindingAdapterPosition

                        if (
                            fromPosition ==
                            RecyclerView.NO_POSITION ||
                            toPosition ==
                            RecyclerView.NO_POSITION
                        ) {
                            return false
                        }

                        viewModel.moveImage(
                            fromPosition,
                            toPosition
                        )

                        imageAdapter.notifyItemMoved(
                            fromPosition,
                            toPosition
                        )
                        saveSession()

                        return true
                    }

                    override fun onSwiped(
                        viewHolder: RecyclerView.ViewHolder,
                        direction: Int
                    ) {
                        // Свайп не используется.
                    }
                }
            )

        itemTouchHelper.attachToRecyclerView(
            imagesRecyclerView
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::cameraManager.isInitialized) {
            cameraManager.saveState(outState)
        }
        super.onSaveInstanceState(outState)
    }


    private fun updateRecyclerViewHeight() {

        val itemHeightDp = 80
        val maxHeightDp = 320

        val density =
            resources.displayMetrics.density

        val itemCount =
            viewModel.selectedImages.size

        val desiredHeightDp =
            itemHeightDp * itemCount

        val finalHeightDp =
            minOf(
                desiredHeightDp,
                maxHeightDp
            )

        val layoutParams =
            imagesRecyclerView.layoutParams

        layoutParams.height =
            (finalHeightDp * density)
                .toInt()

        imagesRecyclerView.layoutParams =
            layoutParams

        imagesRecyclerView.isNestedScrollingEnabled =
            itemCount > 4
    }

    private fun updateImagesCount() {

        selectedImagesText.text =
            if (
                viewModel.selectedImages.isEmpty()
            ) {

                "Изображения не выбраны"

            } else {

                "Выбрано изображений: " +
                        viewModel.selectedImages.size
            }
    }

    /*
     * ============================================================
     * НАСТРОЙКИ PDF
     * ============================================================
     */

    private fun getSelectedOrientation():
            PageOrientation {

        return when (
            orientationRadioGroup
                .checkedRadioButtonId
        ) {

            R.id.orientationPortrait ->
                PageOrientation.PORTRAIT

            R.id.orientationLandscape ->
                PageOrientation.LANDSCAPE

            else ->
                PageOrientation.AUTO
        }
    }

    private fun getSelectedQualityMode():
            PdfQualityMode {

        return when (
            qualityRadioGroup
                .checkedRadioButtonId
        ) {

            R.id.qualityBalanced ->
                PdfQualityMode.BALANCED

            R.id.qualityMaximum ->
                PdfQualityMode.MAXIMUM

            else ->
                PdfQualityMode.SEND_10_MB
        }
    }

    /*
     * ============================================================
     * ЗАГРУЗКА И ПОВОРОТ ИЗОБРАЖЕНИЙ
     * ============================================================
     */

    private fun decodeSampledBitmap(
        uri: Uri,
        maxSize: Int
    ): Bitmap? {

        val boundsOptions =
            BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }

        contentResolver
            .openInputStream(uri)
            ?.use { input ->

                BitmapFactory.decodeStream(
                    input,
                    null,
                    boundsOptions
                )
            }

        val originalWidth =
            boundsOptions.outWidth

        val originalHeight =
            boundsOptions.outHeight

        if (
            originalWidth <= 0 ||
            originalHeight <= 0
        ) {
            return null
        }

        /*
         * Сначала грубо уменьшаем изображение
         * средствами BitmapFactory.
         */
        var sampleSize = 1

        while (
            originalWidth / (sampleSize * 2) >=
            maxSize ||
            originalHeight / (sampleSize * 2) >=
            maxSize
        ) {
            sampleSize *= 2
        }

        val decodeOptions =
            BitmapFactory.Options().apply {

                inSampleSize =
                    sampleSize

                inPreferredConfig =
                    Bitmap.Config.ARGB_8888
            }

        val decodedBitmap =
            contentResolver
                .openInputStream(uri)
                ?.use { input ->

                    BitmapFactory.decodeStream(
                        input,
                        null,
                        decodeOptions
                    )
                }
                ?: return null

        val currentMax =
            maxOf(
                decodedBitmap.width,
                decodedBitmap.height
            )

        /*
         * Затем доводим размер точно до maxSize,
         * если изображение всё ещё слишком большое.
         */
        if (currentMax <= maxSize) {
            return decodedBitmap
        }

        val scale =
            maxSize.toFloat() /
                    currentMax.toFloat()

        val scaledWidth =
            (
                    decodedBitmap.width *
                            scale
                    )
                .toInt()
                .coerceAtLeast(1)

        val scaledHeight =
            (
                    decodedBitmap.height *
                            scale
                    )
                .toInt()
                .coerceAtLeast(1)

        val scaledBitmap =
            Bitmap.createScaledBitmap(
                decodedBitmap,
                scaledWidth,
                scaledHeight,
                true
            )

        if (
            scaledBitmap !==
            decodedBitmap
        ) {
            decodedBitmap.recycle()
        }

        return scaledBitmap
    }

    private fun loadBitmapWithCorrectOrientation(
        uri: Uri,
        manualRotation: Int,
        maxSize: Int
    ): Bitmap? {

        val bitmap =
            decodeSampledBitmap(
                uri = uri,
                maxSize = maxSize
            )
                ?: return null

        val exifRotation =
            try {

                contentResolver
                    .openInputStream(uri)
                    ?.use { input ->

                        ExifInterface(input)
                            .rotationDegrees
                    }
                    ?: 0

            } catch (_: Exception) {

                0
            }

        val totalRotation =
            (
                    exifRotation +
                            manualRotation
                    ) % 360

        if (totalRotation == 0) {
            return bitmap
        }

        val matrix =
            Matrix().apply {

                postRotate(
                    totalRotation.toFloat()
                )
            }

        val rotatedBitmap =
            Bitmap.createBitmap(
                bitmap,
                0,
                0,
                bitmap.width,
                bitmap.height,
                matrix,
                true
            )

        if (
            rotatedBitmap !==
            bitmap
        ) {
            bitmap.recycle()
        }

        return rotatedBitmap
    }

    /*
     * ============================================================
     * ЗАПУСК СОЗДАНИЯ PDF
     * ============================================================
     */

    private fun createPdfInBackground(
        outputUri: Uri
    ) {

        requestNotificationPermission()

        val imagesSnapshot =
            viewModel.selectedImages.map {
                it.copy()
            }

        val orientation =
            getSelectedOrientation()

        val qualityMode =
            getSelectedQualityMode()

        val total =
            imagesSnapshot.size

        progressContainer.visibility =
            View.VISIBLE

        pdfProgressBar.max =
            total

        pdfProgressBar.progress =
            0

        progressText.text =
            "Подготовка PDF..."

        createPdfButton.isEnabled =
            false

        selectImagesButton.isEnabled =
            false

        showProgressNotification(
            current = 0,
            total = total,
            stage = "Подготовка"
        )

        lifecycleScope.launch {

            try {

                val result =
                    createPdfForQuality(
                        outputUri =
                            outputUri,

                        images =
                            imagesSnapshot,

                        orientation =
                            orientation,

                        qualityMode =
                            qualityMode,

                        onStage = { stage ->

                            pdfProgressBar.progress =
                                0

                            progressText.text =
                                stage

                            showProgressNotification(
                                current = 0,
                                total = total,
                                stage = stage
                            )
                        },

                        onProgress = { current ->

                            pdfProgressBar.progress =
                                current

                            progressText.text =
                                "Создание PDF: " +
                                        "$current / $total"

                            showProgressNotification(
                                current = current,
                                total = total,
                                stage =
                                    "Создание PDF"
                            )
                        }
                    )

                ConversionHistoryRecorder(
                    applicationContext
                ).recordPdf(
                    fileName = pdfNameEditText.text.toString().trim() + ".pdf",
                    outputUri = outputUri,
                    sizeBytes = result.sizeBytes
                )

                val sizeMb =
                    result.sizeBytes /
                            1024.0 /
                            1024.0

                val sizeText =
                    String.format(
                        "%.1f МБ",
                        sizeMb
                    )

                if (
                    qualityMode ==
                    PdfQualityMode.SEND_10_MB &&
                    !result.withinTarget
                ) {

                    progressText.text =
                        "PDF создан: $sizeText"

                    Toast.makeText(
                        this@ImageToPdfActivity,
                        "PDF создан, но не удалось " +
                                "уложить его в 10 МБ. " +
                                "Размер: $sizeText",
                        Toast.LENGTH_LONG
                    ).show()

                } else {

                    progressText.text =
                        "PDF создан: $sizeText"

                    Toast.makeText(
                        this@ImageToPdfActivity,
                        "PDF успешно сохранён: " +
                                sizeText,
                        Toast.LENGTH_SHORT
                    ).show()
                }

                showFinishedNotification(
                    total = total,
                    sizeText = sizeText
                )

            } catch (e: Exception) {

                showErrorNotification()

                Toast.makeText(
                    this@ImageToPdfActivity,
                    "Ошибка создания PDF: " +
                            "${e.message}",
                    Toast.LENGTH_LONG
                ).show()

            } finally {

                createPdfButton.isEnabled =
                    true

                selectImagesButton.isEnabled =
                    true
            }
        }
    }

    /*
     * ============================================================
     * ВЫБОР КАЧЕСТВА
     * ============================================================
     */

    private suspend fun createPdfForQuality(
        outputUri: Uri,
        images: List<SelectedImage>,
        orientation: PageOrientation,
        qualityMode: PdfQualityMode,
        onStage: (String) -> Unit,
        onProgress: (Int) -> Unit
    ): PdfBuildResult {

        return when (qualityMode) {

            PdfQualityMode.SEND_10_MB -> {

                createPdfWithSizeLimit(
                    outputUri = outputUri,
                    images = images,
                    orientation = orientation,
                    onStage = onStage,
                    onProgress = onProgress
                )
            }

            PdfQualityMode.BALANCED -> {

                onStage(
                    "Создание PDF • баланс"
                )

                createPdfSinglePass(
                    outputUri =
                        outputUri,

                    images =
                        images,

                    orientation =
                        orientation,

                    maxSize =
                        BALANCED_MAX_SIZE,

                    onProgress =
                        onProgress
                )
            }

            PdfQualityMode.MAXIMUM -> {

                onStage(
                    "Создание PDF • максимальное качество"
                )

                createPdfSinglePass(
                    outputUri =
                        outputUri,

                    images =
                        images,

                    orientation =
                        orientation,

                    maxSize =
                        MAXIMUM_MAX_SIZE,

                    onProgress =
                        onProgress
                )
            }
        }
    }

    /*
     * ============================================================
     * РЕЖИМ ДО 10 МБ
     * ============================================================
     */

    private suspend fun createPdfWithSizeLimit(
        outputUri: Uri,
        images: List<SelectedImage>,
        orientation: PageOrientation,
        onStage: (String) -> Unit,
        onProgress: (Int) -> Unit
    ): PdfBuildResult {

        var lastResult:
                PdfBuildResult? = null

        for (
        (index, maxSize)
        in SEND_MAX_SIZES.withIndex()
        ) {

            onStage(
                if (index == 0) {
                    "Создание PDF • $maxSize px"
                } else {
                    "Оптимизация PDF • $maxSize px"
                }
            )

            val tempFile =
                File.createTempFile(
                    "convectorfiles_",
                    ".pdf",
                    cacheDir
                )

            try {

                generatePdfToFile(
                    file = tempFile,
                    images = images,
                    orientation = orientation,
                    maxSize = maxSize,
                    onProgress = onProgress
                )

                val size =
                    tempFile.length()

                val withinTarget =
                    size <=
                            TARGET_PDF_SIZE_BYTES

                lastResult =
                    PdfBuildResult(
                        sizeBytes = size,
                        maxImageSize =
                            maxSize,
                        withinTarget =
                            withinTarget
                    )

                /*
                 * Если попали в лимит
                 * или дошли до последнего качества —
                 * сохраняем этот вариант.
                 */
                if (
                    withinTarget ||
                    index ==
                    SEND_MAX_SIZES.lastIndex
                ) {

                    copyFileToOutput(
                        tempFile,
                        outputUri
                    )

                    return lastResult
                }

            } finally {

                tempFile.delete()
            }
        }

        throw IllegalStateException(
            "Не удалось создать PDF"
        )
    }

    /*
     * ============================================================
     * ОБЫЧНАЯ ГЕНЕРАЦИЯ PDF
     * ============================================================
     */

    private suspend fun createPdfSinglePass(
        outputUri: Uri,
        images: List<SelectedImage>,
        orientation: PageOrientation,
        maxSize: Int,
        onProgress: (Int) -> Unit
    ): PdfBuildResult {

        val tempFile =
            File.createTempFile(
                "convectorfiles_",
                ".pdf",
                cacheDir
            )

        try {

            generatePdfToFile(
                file = tempFile,
                images = images,
                orientation = orientation,
                maxSize = maxSize,
                onProgress = onProgress
            )

            val size =
                tempFile.length()

            copyFileToOutput(
                tempFile,
                outputUri
            )

            return PdfBuildResult(
                sizeBytes = size,
                maxImageSize = maxSize,
                withinTarget =
                    size <=
                            TARGET_PDF_SIZE_BYTES
            )

        } finally {

            tempFile.delete()
        }
    }

    /*
     * ============================================================
     * ФИЗИЧЕСКОЕ СОЗДАНИЕ PDF
     * ============================================================
     */

    private suspend fun generatePdfToFile(
        file: File,
        images: List<SelectedImage>,
        orientation: PageOrientation,
        maxSize: Int,
        onProgress: (Int) -> Unit
    ) {

        withContext(
            Dispatchers.IO
        ) {

            val pdfDocument =
                PdfDocument()

            try {

                var pageNumber = 1
                var processedCount = 0

                for (
                selectedImage
                in images
                ) {

                    val bitmap =
                        loadBitmapWithCorrectOrientation(
                            uri =
                                selectedImage.uri,

                            manualRotation =
                                selectedImage.rotation,

                            maxSize =
                                maxSize
                        )
                            ?: throw
                            IllegalStateException(
                                "Не удалось прочитать " +
                                        "изображение " +
                                        "$pageNumber"
                            )

                    try {

                        val pageWidth: Int
                        val pageHeight: Int

                        when (orientation) {

                            PageOrientation.AUTO -> {

                                pageWidth =
                                    bitmap.width

                                pageHeight =
                                    bitmap.height
                            }

                            PageOrientation.PORTRAIT -> {

                                pageWidth =
                                    minOf(
                                        bitmap.width,
                                        bitmap.height
                                    )

                                pageHeight =
                                    maxOf(
                                        bitmap.width,
                                        bitmap.height
                                    )
                            }

                            PageOrientation.LANDSCAPE -> {

                                pageWidth =
                                    maxOf(
                                        bitmap.width,
                                        bitmap.height
                                    )

                                pageHeight =
                                    minOf(
                                        bitmap.width,
                                        bitmap.height
                                    )
                            }
                        }

                        val pageInfo =
                            PdfDocument
                                .PageInfo
                                .Builder(
                                    pageWidth,
                                    pageHeight,
                                    pageNumber
                                )
                                .create()

                        val page =
                            pdfDocument.startPage(
                                pageInfo
                            )

                        page.canvas.drawColor(
                            Color.WHITE
                        )

                        val scale =
                            minOf(
                                pageWidth.toFloat() /
                                        bitmap.width,

                                pageHeight.toFloat() /
                                        bitmap.height
                            )

                        val imageWidth =
                            bitmap.width *
                                    scale

                        val imageHeight =
                            bitmap.height *
                                    scale

                        val left =
                            (
                                    pageWidth -
                                            imageWidth
                                    ) / 2f

                        val top =
                            (
                                    pageHeight -
                                            imageHeight
                                    ) / 2f

                        val destination =
                            RectF(
                                left,
                                top,
                                left +
                                        imageWidth,
                                top +
                                        imageHeight
                            )

                        page.canvas.drawBitmap(
                            bitmap,
                            null,
                            destination,
                            null
                        )

                        pdfDocument.finishPage(
                            page
                        )

                    } finally {

                        bitmap.recycle()
                    }

                    pageNumber++
                    processedCount++

                    withContext(
                        Dispatchers.Main
                    ) {

                        onProgress(
                            processedCount
                        )
                    }
                }

                file
                    .outputStream()
                    .use { output ->

                        pdfDocument.writeTo(
                            output
                        )

                        output.flush()
                    }

            } finally {

                pdfDocument.close()
            }
        }
    }

    private suspend fun copyFileToOutput(
        file: File,
        outputUri: Uri
    ) {

        withContext(
            Dispatchers.IO
        ) {

            contentResolver
                .openOutputStream(
                    outputUri,
                    "w"
                )
                ?.use { output ->

                    file.inputStream()
                        .use { input ->

                            input.copyTo(
                                output
                            )
                        }

                    output.flush()
                }
                ?: throw
                IllegalStateException(
                    "Не удалось сохранить PDF"
                )
        }
    }

    /*
     * ============================================================
     * УВЕДОМЛЕНИЯ
     * ============================================================
     */

    private fun createNotificationChannel() {

        if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.O
        ) {

            val channel =
                NotificationChannel(
                    PDF_CHANNEL_ID,
                    "Создание PDF",
                    NotificationManager
                        .IMPORTANCE_LOW
                ).apply {

                    description =
                        "Прогресс преобразования " +
                                "изображений в PDF"
                }

            val manager =
                getSystemService(
                    NotificationManager::class.java
                )

            manager.createNotificationChannel(
                channel
            )
        }
    }

    private fun requestNotificationPermission() {

        if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission
                    .POST_NOTIFICATIONS
            ) !=
            PackageManager.PERMISSION_GRANTED
        ) {

            notificationPermissionLauncher.launch(
                Manifest.permission
                    .POST_NOTIFICATIONS
            )
        }
    }

    private fun canShowNotifications():
            Boolean {

        if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission
                    .POST_NOTIFICATIONS
            ) !=
            PackageManager.PERMISSION_GRANTED
        ) {

            return false
        }

        return NotificationManagerCompat
            .from(this)
            .areNotificationsEnabled()
    }

    private fun createNotificationPendingIntent():
            PendingIntent {

        val intent =
            Intent(
                this,
                ImageToPdfActivity::class.java
            ).apply {

                flags =
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
            }

        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )
    }

    @SuppressLint("MissingPermission")
    private fun showProgressNotification(
        current: Int,
        total: Int,
        stage: String
    ) {

        if (!canShowNotifications()) {
            return
        }

        val notification =
            NotificationCompat.Builder(
                this,
                PDF_CHANNEL_ID
            )
                .setSmallIcon(
                    R.drawable.ic_notification
                )
                .setContentTitle(
                    "Создание PDF"
                )
                .setContentText(
                    "$stage • $current из $total"
                )
                .setProgress(
                    total,
                    current,
                    false
                )
                .setCategory(
                    NotificationCompat
                        .CATEGORY_PROGRESS
                )
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setContentIntent(
                    createNotificationPendingIntent()
                )
                .build()

        NotificationManagerCompat
            .from(this)
            .notify(
                PDF_NOTIFICATION_ID,
                notification
            )
    }

    @SuppressLint("MissingPermission")
    private fun showFinishedNotification(
        total: Int,
        sizeText: String
    ) {

        if (!canShowNotifications()) {
            return
        }

        val notification =
            NotificationCompat.Builder(
                this,
                PDF_CHANNEL_ID
            )
                .setSmallIcon(
                    R.drawable.ic_notification
                )
                .setContentTitle(
                    "PDF создан"
                )
                .setContentText(
                    "$total страниц • $sizeText"
                )
                .setProgress(
                    0,
                    0,
                    false
                )
                .setOngoing(false)
                .setAutoCancel(true)
                .setContentIntent(
                    createNotificationPendingIntent()
                )
                .build()

        NotificationManagerCompat
            .from(this)
            .notify(
                PDF_NOTIFICATION_ID,
                notification
            )
    }

    @SuppressLint("MissingPermission")
    private fun showErrorNotification() {

        if (!canShowNotifications()) {
            return
        }

        val notification =
            NotificationCompat.Builder(
                this,
                PDF_CHANNEL_ID
            )
                .setSmallIcon(
                    R.drawable.ic_notification
                )
                .setContentTitle(
                    "Ошибка создания PDF"
                )
                .setContentText(
                    "Не удалось завершить преобразование"
                )
                .setOngoing(false)
                .setAutoCancel(true)
                .setContentIntent(
                    createNotificationPendingIntent()
                )
                .build()

        NotificationManagerCompat
            .from(this)
            .notify(
                PDF_NOTIFICATION_ID,
                notification
            )
    }
}