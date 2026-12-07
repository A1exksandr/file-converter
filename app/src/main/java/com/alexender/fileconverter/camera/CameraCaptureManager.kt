
package com.alexender.fileconverter.camera

import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File

class CameraCaptureManager(
    private val activity: ComponentActivity,
    private val onPhotoCaptured: (Uri) -> Unit
) {

    companion object {
        private const val STATE_PENDING_PHOTO =
            "camera_pending_photo"
    }

    private var pendingFile: File? = null

    private val takePictureLauncher =
        activity.registerForActivityResult(
            ActivityResultContracts.TakePicture()
        ) { success ->

            val file = pendingFile
                ?: return@registerForActivityResult

            pendingFile = null

            if (success && file.exists() && file.length() > 0) {
                val uri = createUri(file)
                onPhotoCaptured(uri)
            } else {
                file.delete()
            }
        }

    fun takePhoto() {
        try {
            val cameraDirectory =
                File(activity.filesDir, "camera").apply {
                    if (!exists() && !mkdirs()) {
                        error("Cannot create camera directory")
                    }
                }

            val file = File.createTempFile(
                "photo_",
                ".jpg",
                cameraDirectory
            )

            pendingFile = file

            takePictureLauncher.launch(
                createUri(file)
            )

        } catch (e: Exception) {
            pendingFile?.delete()
            pendingFile = null

            Log.e(
                "Convectorfiles",
                "Не удалось запустить камеру",
                e
            )

            throw e
        }
    }

    fun restoreState(savedInstanceState: Bundle?) {
        val fileName = savedInstanceState
            ?.getString(STATE_PENDING_PHOTO)
            ?: return

        // Восстанавливаем только имя созданного нами файла.
        if (!fileName.startsWith("photo_") ||
            !fileName.endsWith(".jpg") ||
            fileName.contains("/") ||
            fileName.contains("\\")
        ) {
            return
        }

        pendingFile = File(
            File(activity.filesDir, "camera"),
            fileName
        )
    }

    fun saveState(outState: Bundle) {
        pendingFile?.let { file ->
            outState.putString(
                STATE_PENDING_PHOTO,
                file.name
            )
        }
    }

    private fun createUri(file: File): Uri {
        return FileProvider.getUriForFile(
            activity,
            "${activity.packageName}.fileprovider",
            file
        )
    }
}
