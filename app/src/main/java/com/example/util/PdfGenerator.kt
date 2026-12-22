package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.Customer
import com.example.data.DiaryTransaction
import com.example.data.ShopBill
import com.example.data.ShopSettings
import java.io.File
import java.io.FileOutputStream

object PdfGenerator {

    fun generateAndShareBillPdf(
        context: Context,
        settings: ShopSettings,
        bill: ShopBill
    ) {
        try {
            val pdfDoc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = pdfDoc.startPage(pageInfo)
            val canvas = page.canvas

            val emerald = Color.parseColor("#0B6E4F")
            val marigold = Color.parseColor("#D97706")
            val dark = Color.parseColor("#1C1917")
            val muted = Color.parseColor("#57534E")
            val lightBg = Color.parseColor("#FAF8F4")

            // Header bar
            val bgPaint = Paint().apply { color = emerald }
            canvas.drawRect(0f, 0f, 595f, 118f, bgPaint)

            val accentPaint = Paint().apply { color = marigold }
            canvas.drawRect(0f, 112f, 595f, 118f, accentPaint)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E6F7F0")
                textSize = 12f
            }

            canvas.drawText(settings.shopName, 32f, 48f, titlePaint)
            if (settings.address.isNotBlank()) {
                canvas.drawText(settings.address, 32f, 70f, subWhite)
            }
            if (settings.phone.isNotBlank()) {
                canvas.drawText("संपर्क: ${settings.phone}", 32f, 88f, subWhite)
            }
            if (settings.upiId.isNotBlank()) {
                canvas.drawText("UPI: ${settings.upiId}", 32f, 104f, subWhite)
            }

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 11f
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = dark
                textSize = 13f
            }
            val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = dark
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            // Bill Meta Box
            val cardPaint = Paint().apply { color = lightBg }
            canvas.drawRoundRect(32f, 138f, 563f, 212f, 10f, 10f, cardPaint)
            canvas.drawText("बिल नंबर: ${bill.billNumber}", 48f, 162f, boldPaint)
            canvas.drawText("तारीख: ${Formatters.formatDisplayDate(bill.billDate)}", 370f, 162f, bodyPaint)
            canvas.drawText("ग्राहक: ${bill.customerName}", 48f, 184f, bodyPaint)
            if (bill.customerPhone.isNotBlank()) {
                canvas.drawText("मोबाइल: ${bill.customerPhone}", 370f, 184f, bodyPaint)
            }
            val statusHindi = when (bill.paymentStatus) {
                "PAID" -> "पूरा भुगतान हो गया"
                "PARTIAL" -> "आंशिक भुगतान"
                else -> "उधारी / भुगतान बाकी"
            }
            canvas.drawText("स्थिति: $statusHindi", 48f, 202f, labelPaint)

            // Table Header
            var y = 246f
            val headerRect = Paint().apply { color = Color.parseColor("#E6F4EE") }
            canvas.drawRect(32f, y - 20f, 563f, y + 8f, headerRect)
            canvas.drawText("सामान", 44f, y, boldPaint)
            canvas.drawText("मात्रा", 315f, y, boldPaint)
            canvas.drawText("दर", 390f, y, boldPaint)
            canvas.drawText("रकम", 475f, y, boldPaint)
            y += 28f

            val linePaint = Paint().apply {
                color = Color.parseColor("#E3DDD0")
                strokeWidth = 1f
            }

            bill.parsedLineItems().forEach { item ->
                if (y > 680f) return@forEach
                canvas.drawText(item.name.take(30), 44f, y, bodyPaint)
                canvas.drawText(Formatters.formatQty(item.qty), 315f, y, bodyPaint)
                canvas.drawText(Formatters.formatRupees(item.price), 390f, y, bodyPaint)
                canvas.drawText(Formatters.formatRupees(item.amount), 475f, y, bodyPaint)
                y += 10f
                canvas.drawLine(32f, y, 563f, y, linePaint)
                y += 18f
            }

            // Totals
            y += 16f
            canvas.drawText("उप-कुल (Subtotal):", 340f, y, bodyPaint)
            canvas.drawText(Formatters.formatRupees(bill.subtotal), 475f, y, bodyPaint)
            y += 22f
            if (bill.discount > 0.0) {
                canvas.drawText("छूट (Discount):", 340f, y, bodyPaint)
                canvas.drawText("- ${Formatters.formatRupees(bill.discount)}", 475f, y, bodyPaint)
                y += 22f
            }
            val totalBox = Paint().apply { color = emerald }
            canvas.drawRoundRect(325f, y - 16f, 563f, y + 14f, 6f, 6f, totalBox)
            val totalWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("कुल बिल:", 340f, y + 4f, totalWhite)
            canvas.drawText(Formatters.formatRupees(bill.grandTotal), 460f, y + 4f, totalWhite)
            y += 36f

            canvas.drawText("जमा रकम:", 340f, y, bodyPaint)
            canvas.drawText(Formatters.formatRupees(bill.paidAmount), 475f, y, bodyPaint)
            y += 22f
            val remPaint = Paint(boldPaint).apply {
                color = if (bill.remainingAmount > 0.0) Color.parseColor("#B91C1C") else emerald
            }
            canvas.drawText("बाकी उधार:", 340f, y, remPaint)
            canvas.drawText(Formatters.formatRupees(bill.remainingAmount), 475f, y, remPaint)

            if (bill.dueDate.isNotBlank() && bill.remainingAmount > 0.0) {
                y += 28f
                canvas.drawText("भुगतान की अंतिम तारीख: ${Formatters.formatDisplayDate(bill.dueDate)}", 44f, y, bodyPaint)
            }

            // Footer
            canvas.drawLine(32f, 775f, 563f, 775f, linePaint)
            canvas.drawText(
                "धन्यवाद! Mintu दुकान AI द्वारा तैयार डिजिटल बिल।",
                32f,
                800f,
                labelPaint
            )

            pdfDoc.finishPage(page)

            val dir = File(context.cacheDir, "bills").apply { mkdirs() }
            val safeName = bill.billNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val file = File(dir, "Bill_$safeName.pdf")
            FileOutputStream(file).use { pdfDoc.writeTo(it) }
            pdfDoc.close()

            sharePdf(context, file, "बिल #${bill.billNumber} साझा करें")
        } catch (e: Exception) {
            Toast.makeText(context, "PDF बनाने में त्रुटि: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    fun generateAndShareStatementPdf(
        context: Context,
        settings: ShopSettings,
        title: String,
        subtitle: String,
        summaryLines: List<Pair<String, String>>,
        rows: List<String>
    ) {
        try {
            val pdfDoc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = pdfDoc.startPage(pageInfo)
            val canvas = page.canvas

            val emerald = Color.parseColor("#0B6E4F")
            val bgPaint = Paint().apply { color = emerald }
            canvas.drawRect(0f, 0f, 595f, 92f, bgPaint)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D9F2E6")
                textSize = 12f
            }
            canvas.drawText("${settings.shopName} — $title", 28f, 44f, titlePaint)
            canvas.drawText(subtitle, 28f, 68f, subPaint)

            val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1C1917")
                textSize = 12.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#292524")
                textSize = 11.5f
            }
            val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#57534E")
                textSize = 10.5f
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#E3DDD0")
                strokeWidth = 1f
            }

            var y = 124f
            summaryLines.forEach { (k, v) ->
                canvas.drawText(k, 32f, y, body)
                canvas.drawText(v, 360f, y, bold)
                y += 20f
            }
            y += 8f
            canvas.drawLine(28f, y, 567f, y, linePaint)
            y += 22f

            rows.forEach { row ->
                if (y > 790f) return@forEach
                canvas.drawText(row.take(86), 32f, y, body)
                y += 18f
            }

            canvas.drawText("तैयार तारीख: ${Formatters.formatDisplayDate(Formatters.todayIso())} | Mintu दुकान AI", 28f, 818f, muted)
            pdfDoc.finishPage(page)

            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val file = File(dir, "Report_${System.currentTimeMillis()}.pdf")
            FileOutputStream(file).use { pdfDoc.writeTo(it) }
            pdfDoc.close()

            sharePdf(context, file, "$title PDF साझा करें")
        } catch (e: Exception) {
            Toast.makeText(context, "रिपोर्ट PDF बनाने में त्रुटि: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    fun generateCustomerStatement(
        context: Context,
        settings: ShopSettings,
        customer: Customer,
        transactions: List<DiaryTransaction>
    ) {
        val rows = transactions.map { t ->
            val sign = if (t.type == "PAYMENT") "जमा" else "उधार/बिल"
            "${t.txDate} | $sign | ${t.itemName.take(28)} | ${Formatters.formatRupees(t.totalAmount)} (${t.paymentStatus})"
        }
        generateAndShareStatementPdf(
            context = context,
            settings = settings,
            title = "ग्राहक खाता विवरण",
            subtitle = "${customer.name} | फोन: ${customer.phone.ifBlank { "नहीं" }}",
            summaryLines = listOf(
                "कुल उधारी" to Formatters.formatRupees(customer.totalUdhari),
                "कुल जमा" to Formatters.formatRupees(customer.totalPaid),
                "वर्तमान बाकी" to Formatters.formatRupees(customer.balance),
                "भुगतान तारीख" to Formatters.formatDisplayDate(customer.nextDueDate)
            ),
            rows = if (rows.isEmpty()) listOf("कोई लेन-देन दर्ज नहीं है।") else rows
        )
    }

    private fun sharePdf(context: Context, file: File, chooserTitle: String) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
