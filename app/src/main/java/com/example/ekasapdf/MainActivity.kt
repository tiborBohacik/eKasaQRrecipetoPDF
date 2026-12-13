package com.example.ekasapdf

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    companion object {
        // ID cieľového priečinka na Google Drive (časť URL za /folders/)
        private const val DRIVE_FOLDER_ID = "SEM_VLOZTE_ID_PRIECINKA_NA_DRIVE"
    }

    private lateinit var statusText: TextView
    private var driveAccessToken: String? = null

    private val authLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val authResult = Identity.getAuthorizationClient(this)
                .getAuthorizationResultFromIntent(result.data)
            driveAccessToken = authResult.accessToken
            statusText.text = "Google Drive pripojený. Môžete skenovať bloček."
        } else {
            statusText.text = "Autorizácia Google Drive bola zrušená."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        statusText = TextView(this).apply {
            text = "Pripojte Google Drive a naskenujte eKasa QR kód."
            textSize = 16f
            setPadding(32, 48, 32, 32)
        }
        val btnAuth = Button(this).apply {
            text = "1. Pripojiť Google Drive"
            setOnClickListener { authorizeGoogleDrive() }
        }
        val btnScan = Button(this).apply {
            text = "2. Naskenovať bloček a uložiť PDF"
            setOnClickListener { startQrScan() }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 64, 32, 32)
            addView(statusText)
            addView(btnAuth)
            addView(btnScan)
        }
        setContentView(layout)
    }

    private fun authorizeGoogleDrive() {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive")))
            .build()

        Identity.getAuthorizationClient(this)
            .authorize(request)
            .addOnSuccessListener { result ->
                if (result.hasResolution()) {
                    val intentSender = result.pendingIntent?.intentSender ?: return@addOnSuccessListener
                    authLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                } else {
                    driveAccessToken = result.accessToken
                    statusText.text = "Google Drive je pripravený."
                }
            }
            .addOnFailureListener { e ->
                statusText.text = "Chyba autorizácie: ${e.message}"
            }
    }

    private fun startQrScan() {
        val token = driveAccessToken
        if (token.isNullOrBlank()) {
            statusText.text = "Najprv kliknite na 'Pripojiť Google Drive'."
            return
        }

        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()

        val scanner = GmsBarcodeScanning.getClient(this, options)
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val rawQr = barcode.rawValue
                if (rawQr.isNullOrBlank()) {
                    statusText.text = "QR kód je prázdny."
                } else {
                    processReceipt(rawQr, token)
                }
            }
            .addOnFailureListener { e ->
                statusText.text = "Skenovanie zlyhalo: ${e.message}"
            }
    }

    private fun processReceipt(rawQr: String, accessToken: String) {
        lifecycleScope.launch {
            try {
                statusText.text = "Sťahujem dáta z eKasa..."
                val receipt = EkasaApi.fetchReceipt(rawQr)

                statusText.text = "Generujem PDF s pôvodným QR kódom..."
                val pdfFile = ReceiptPdfGenerator.createReceiptPdf(this@MainActivity, receipt, rawQr)

                statusText.text = "Nahrávam ${pdfFile.name} na Google Drive..."
                GoogleDriveUploader.uploadPdf(accessToken, pdfFile, DRIVE_FOLDER_ID)

                pdfFile.delete()
                statusText.text = "Hotovo! Uložené na Drive: ${pdfFile.name}"
            } catch (e: Exception) {
                statusText.text = "Chyba: ${e.message}"
            }
        }
    }
}
