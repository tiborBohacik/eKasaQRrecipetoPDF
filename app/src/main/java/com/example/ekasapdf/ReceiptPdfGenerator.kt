package com.example.ekasapdf

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object ReceiptPdfGenerator {

    fun createReceiptPdf(context: Context, receipt: EkasaReceipt, rawQrContent: String): File {
        val pageWidth = 360
        val margin = 20f
        val lineSpacing = 14f

        val normalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.MONOSPACE
        }
        val boldPaint = Paint(normalPaint).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val titlePaint = Paint(boldPaint).apply {
            textSize = 12f
            textAlign = Paint.Align.CENTER
        }
        val totalPaint = Paint(boldPaint).apply {
            textSize = 13f
        }

        val items = receipt.items.orEmpty()
        val estimatedHeight = 320 + (items.size * 28) + 220

        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, estimatedHeight, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        var y = 30f
        val centerX = pageWidth / 2f

        canvas.drawText(receipt.organization?.name ?: "Neznámy obchodník", centerX, y, titlePaint)
        y += 16f

        val orgAddr = listOfNotNull(
            receipt.organization?.streetName,
            receipt.organization?.propertyRegistrationNumber,
            receipt.organization?.postalCode,
            receipt.organization?.municipality
        ).joinToString(" ")

        drawCenteredText(canvas, orgAddr, centerX, y, normalPaint)
        y += lineSpacing

        receipt.unit?.name?.takeIf { it.isNotBlank() }?.let {
            drawCenteredText(canvas, "Prevádzka: $it", centerX, y, normalPaint)
            y += lineSpacing
        }

        y += 6f
        canvas.drawText("IČO: ${receipt.ico ?: "-"}   DIČ: ${receipt.dic ?: "-"}", margin, y, normalPaint)
        y += lineSpacing
        if (!receipt.icDph.isNullOrBlank()) {
            canvas.drawText("IČ DPH: ${receipt.icDph}", margin, y, normalPaint)
            y += lineSpacing
        }
        canvas.drawText("Kód pokladnice: ${receipt.cashRegisterCode ?: "-"}", margin, y, normalPaint)
        y += lineSpacing
        canvas.drawText("Dátum: ${receipt.issueDate ?: "-"}", margin, y, normalPaint)
        y += lineSpacing
        canvas.drawText("Číslo dokladu: ${receipt.receiptNumber ?: "-"}", margin, y, normalPaint)
        y += lineSpacing

        drawDivider(canvas, margin, pageWidth - margin, y)
        y += lineSpacing

        canvas.drawText("POLOŽKA", margin, y, boldPaint)
        val priceRightPaint = Paint(normalPaint).apply { textAlign = Paint.Align.RIGHT }
        val boldRightPaint = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("CENA (€)", pageWidth - margin, y, boldRightPaint)
        y += lineSpacing

        for (item in items) {
            val itemName = item.name?.take(36) ?: "Položka"
            canvas.drawText(itemName, margin, y, normalPaint)
            y += 12f

            val qty = String.format(Locale.US, "%.2f", item.quantity ?: 1.0)
            val vat = String.format(Locale.US, "%.0f%%", item.vatRate ?: 0.0)
            val price = String.format(Locale.US, "%.2f", item.price ?: 0.0)

            canvas.drawText("  $qty ks  (DPH $vat)", margin, y, normalPaint)
            canvas.drawText(price, pageWidth - margin, y, priceRightPaint)
            y += lineSpacing
        }

        drawDivider(canvas, margin, pageWidth - margin, y)
        y += 18f

        val totalFormatted = String.format(Locale.US, "%.2f EUR", receipt.totalPrice ?: 0.0)
        canvas.drawText("CELKOM:", margin, y, totalPaint)
        canvas.drawText(totalFormatted, pageWidth - margin, y, Paint(totalPaint).apply {
            textAlign = Paint.Align.RIGHT
        })
        y += 20f

        if ((receipt.taxBaseBasic ?: 0.0) > 0.0) {
            canvas.drawText(
                String.format(Locale.US, "Základná DPH: základ %.2f € | DPH %.2f €",
                    receipt.taxBaseBasic, receipt.vatAmountBasic ?: 0.0),
                margin, y, normalPaint
            )
            y += lineSpacing
        }
        if ((receipt.taxBaseReduced ?: 0.0) > 0.0) {
            canvas.drawText(
                String.format(Locale.US, "Znížená DPH:  základ %.2f € | DPH %.2f €",
                    receipt.taxBaseReduced, receipt.vatAmountReduced ?: 0.0),
                margin, y, normalPaint
            )
            y += lineSpacing
        }

        drawDivider(canvas, margin, pageWidth - margin, y)
        y += lineSpacing

        canvas.drawText("UID: ${receipt.receiptId ?: "-"}", margin, y, normalPaint)
        y += lineSpacing
        canvas.drawText("OKP: ${receipt.okp?.take(36) ?: "-"}", margin, y, normalPaint)
        y += 18f

        val qrSize = 140
        val qrBitmap = generateQrBitmap(rawQrContent, qrSize)
        val qrLeft = (pageWidth - qrSize) / 2f
        canvas.drawBitmap(qrBitmap, qrLeft, y, null)

        pdfDocument.finishPage(page)

        val safeDate = (receipt.issueDate ?: "doklad").replace(Regex("[^0-9A-Za-z_-]"), "_")
        val fileName = "Blocek_${safeDate}_${receipt.receiptNumber ?: System.currentTimeMillis()}.pdf"
        val outFile = File(context.cacheDir, fileName)

        FileOutputStream(outFile).use { pdfDocument.writeTo(it) }
        pdfDocument.close()
        return outFile
    }

    private fun drawCenteredText(canvas: Canvas, text: String, centerX: Float, y: Float, paint: Paint) {
        val centered = Paint(paint).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText(text, centerX, y, centered)
    }

    private fun drawDivider(canvas: Canvas, startX: Float, endX: Float, y: Float) {
        val paint = Paint().apply {
            color = Color.DKGRAY
            strokeWidth = 1f
            pathEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f)
        }
        canvas.drawLine(startX, y, endX, y, paint)
    }

    private fun generateQrBitmap(content: String, size: Int): Bitmap {
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
        for (x in 0 until size) {
            for (y in 0 until size) {
                bitmap.setPixel(x, y, if (bitMatrix[x, y]) Color.BLACK else Color.WHITE)
            }
        }
        return bitmap
    }
}
