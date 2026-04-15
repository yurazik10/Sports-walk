package com.example.myapplication.data.remote

import android.content.Context
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream

object ImageUploadUtil {

    private const val MAX_IMAGE_BYTES = 10 * 1024 * 1024

    fun isRemoteUrl(value: String?): Boolean {
        if (value.isNullOrBlank()) return false
        val normalized = value.trim().lowercase()
        return normalized.startsWith("http://") || normalized.startsWith("https://")
    }

    fun uriToBase64(context: Context, uriString: String): String? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        val mime = context.contentResolver.getType(uri)?.takeIf { it.startsWith("image/") } ?: "image/jpeg"

        val binary = readCappedBytes(context, uri, MAX_IMAGE_BYTES) ?: return null
        val encoded = Base64.encodeToString(binary, Base64.NO_WRAP)
        return "data:$mime;base64,$encoded"
    }

    private fun readCappedBytes(context: Context, uri: Uri, cap: Int): ByteArray? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > cap) return@use null
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
        }.getOrNull()
    }
}
