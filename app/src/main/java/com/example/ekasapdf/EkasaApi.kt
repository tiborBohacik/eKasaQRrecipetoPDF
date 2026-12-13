package com.example.ekasapdf

import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class EkasaResponse(
    val returnValue: Int,
    val receipt: EkasaReceipt?
)

data class EkasaReceipt(
    val receiptId: String?,
    val ico: String?,
    val dic: String?,
    val icDph: String?,
    val cashRegisterCode: String?,
    val issueDate: String?,
    val receiptNumber: Int?,
    val okp: String?,
    val totalPrice: Double?,
    val taxBaseBasic: Double?,
    val vatAmountBasic: Double?,
    val taxBaseReduced: Double?,
    val vatAmountReduced: Double?,
    val freeTaxAmount: Double?,
    val organization: EkasaOrganization?,
    val unit: EkasaUnit?,
    val items: List<EkasaItem>?
)

data class EkasaOrganization(
    val name: String?,
    val streetName: String?,
    val propertyRegistrationNumber: String?,
    val municipality: String?,
    val postalCode: String?
)

data class EkasaUnit(
    val name: String?,
    val streetName: String?,
    val propertyRegistrationNumber: String?,
    val municipality: String?,
    val postalCode: String?
)

data class EkasaItem(
    val name: String?,
    val quantity: Double?,
    val price: Double?,
    val vatRate: Double?,
    val itemType: String?
)

object EkasaApi {
    private const val ENDPOINT = "https://ekasa.financnasprava.sk/mdu/api/v1/opd/receipt/find"
    private val client = OkHttpClient()
    private val gson = Gson()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchReceipt(qrContent: String): EkasaReceipt = withContext(Dispatchers.IO) {
        val trimmed = qrContent.trim()
        val payloadMap = if (trimmed.startsWith("O-")) {
            mapOf("receiptId" to trimmed)
        } else {
            val parts = trimmed.split(":")
            if (parts.size >= 6) {
                mapOf(
                    "okp" to parts[0],
                    "dic" to parts[1],
                    "cashRegisterCode" to parts[2],
                    "date" to parts[3],
                    "receiptNumber" to parts[4],
                    "totalPrice" to parts[5]
                )
            } else {
                mapOf("receiptId" to trimmed)
            }
        }

        val body = gson.toJson(payloadMap).toRequestBody(jsonMediaType)
        val request = Request.Builder()
            .url(ENDPOINT)
            .post(body)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Chyba eKasa servera: HTTP ${response.code}")
            }
            val responseBody = response.body?.string()
                ?: throw IllegalStateException("Prázdna odpoveď z eKasa API")

            val parsed = gson.fromJson(responseBody, EkasaResponse::class.java)
            if (parsed.returnValue != 0 || parsed.receipt == null) {
                throw IllegalStateException("Doklad nebol nájdený (kód: ${parsed.returnValue})")
            }
            parsed.receipt
        }
    }
}
