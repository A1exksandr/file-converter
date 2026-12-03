package com.alexender.fileconverter.session

import android.content.Context
import android.net.Uri
import com.alexender.fileconverter.model.SelectedImage
import org.json.JSONArray
import org.json.JSONObject

class ImageSessionStore(context: Context) {

    private val preferences =
        context.getSharedPreferences(
            "image_session",
            Context.MODE_PRIVATE
        )

    fun save(images: List<SelectedImage>) {
        val array = JSONArray()

        images.forEach { image ->
            array.put(
                JSONObject().apply {
                    put("uri", image.uri.toString())
                    put("rotation", image.rotation)
                }
            )
        }

        preferences.edit()
            .putString("images", array.toString())
            .apply()
    }

    fun restore(): List<SelectedImage> {
        val raw = preferences.getString(
            "images",
            "[]"
        ) ?: "[]"

        return try {
            val array = JSONArray(raw)

            buildList {
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)

                    add(
                        SelectedImage(
                            uri = Uri.parse(
                                item.getString("uri")
                            ),
                            rotation = item.optInt(
                                "rotation",
                                0
                            )
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clear() {
        preferences.edit()
            .remove("images")
            .apply()
    }
}