package com.analogy.clipdeck.sdk.android.trueskate

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.provider.BaseColumns
import android.provider.MediaStore
import com.analogy.clipdeck.sdk.core.trueskate.TrueSkateCatalog
import com.analogy.clipdeck.sdk.core.trueskate.TrueSkateClip

class TrueSkateMediaScanner(private val context: Context) {
    fun scan(): List<TrueSkateClip> {
        val projection = arrayOf(
            BaseColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.DATA,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            "owner_package_name",
        )
        val selection = "${MediaStore.MediaColumns.MIME_TYPE} LIKE ?"
        val cursor = context.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            arrayOf("video/%"),
            "${MediaStore.Video.Media.DATE_ADDED} DESC",
        ) ?: return emptyList()

        val results = mutableListOf<TrueSkateClip>()
        cursor.use { rows ->
            while (rows.moveToNext()) {
                val name = rows.text(MediaStore.MediaColumns.DISPLAY_NAME)
                val relativePath = rows.text(MediaStore.MediaColumns.RELATIVE_PATH)
                    .ifBlank { rows.text(MediaStore.MediaColumns.DATA) }
                val owner = rows.text("owner_package_name").ifBlank { null }
                if (!TrueSkateCatalog.isTrueSkateVideo(
                        displayName = name,
                        relativePath = relativePath,
                        mimeType = rows.text(MediaStore.MediaColumns.MIME_TYPE).ifBlank { null },
                        ownerPackage = owner,
                        tags = listOf(relativePath, name),
                    )
                ) continue

                val id = rows.long(BaseColumns._ID)
                val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id).toString()
                results.add(
                    TrueSkateClip.fromMedia(
                        id = id.toString(),
                        uri = uri,
                        displayName = name,
                        durationMs = rows.long(MediaStore.Video.Media.DURATION),
                        sizeBytes = rows.long(MediaStore.Video.Media.SIZE),
                        addedAtMillis = rows.long(MediaStore.Video.Media.DATE_ADDED) * 1_000L,
                    ),
                )
            }
        }
        return results
    }

    private fun Cursor.text(column: String): String {
        val index = getColumnIndex(column)
        return if (index >= 0 && !isNull(index)) getString(index) ?: "" else ""
    }

    private fun Cursor.long(column: String): Long {
        val index = getColumnIndex(column)
        return if (index >= 0 && !isNull(index)) getLong(index) else 0L
    }
}
