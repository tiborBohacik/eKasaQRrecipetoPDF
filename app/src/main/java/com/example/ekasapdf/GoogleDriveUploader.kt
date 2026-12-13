package com.example.ekasapdf

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

object GoogleDriveUploader {
    private const val UPLOAD_URL =
        "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart"
    private val client = OkHttpClient()

    suspend fun uploadPdf(
        accessToken: String,
        pdfFile: File,
        folderId: String
    ): String = withContext(Dispatchers.IO) {
        val metadataJson = """
            {
              "name": "${pdfFile.name}",
              "mimeType": "application/pdf",
              "parents": ["$folderId"]
            }
        """.trimIndent()

        val multipartBody = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(metadataJson.toRequestBody("application/json; charset=UTF-8".toMediaType()))
            .addPart(pdfFile.asRequestBody("application/pdf".toMediaType()))
            .build()

        val request = Request.Builder()
            .url(UPLOAD_URL)
            .addHeader("Authorization", "Bearer $accessToken")
            .post(multipartBody)
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Google Drive chyba ${response.code}: $body")
            }
            body
        }
    }
}
