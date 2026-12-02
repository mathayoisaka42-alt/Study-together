package com.example.ui.components

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.PickedFilePayload
import com.example.security.InputValidators

object UriFileReader {
    fun readFromUri(context: Context, uri: Uri): Result<PickedFilePayload> {
        return runCatching {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: "application/octet-stream"
            var fileName = "document"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) fileName = cursor.getString(idx) ?: fileName
                }
            }
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Unable to read selected file.")
            if (bytes.size > InputValidators.MAX_INLINE_FILE_BYTES) {
                throw IllegalArgumentException(
                    "File '$fileName' (${InputValidators.formatBytes(bytes.size.toLong())}) exceeds the ${InputValidators.formatBytes(InputValidators.MAX_INLINE_FILE_BYTES.toLong())} inline upload limit."
                )
            }
            PickedFilePayload(fileName = fileName, mimeType = mimeType, bytes = bytes)
        }
    }

    fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray): Result<Unit> {
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: throw IllegalStateException("Unable to open destination file for writing.")
        }
    }
}
