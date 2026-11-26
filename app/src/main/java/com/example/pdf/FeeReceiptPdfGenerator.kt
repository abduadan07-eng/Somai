package com.example.pdf

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.R
import com.example.localization.AppStrings
import com.example.model.FeePayment
import com.example.model.SchoolConfig
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale

object FeeReceiptPdfGenerator {
    private const val PAGE_W = 595
    private const val PAGE_H = 842

    fun generateReceiptFile(
        context: Context,
        school: SchoolConfig,
        payment: FeePayment,
        strings: AppStrings
    ): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeRec = payment.receiptNo.ifBlank { payment.id }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "Receipt_${safeRec}.pdf")

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
        val page = doc.startPage(pageInfo)
        drawReceiptPage(context, page.canvas, school, payment, strings)
        doc.finishPage(page)

        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun saveReceiptToDownloads(
        context: Context,
        school: SchoolConfig,
        payment: FeePayment,
        strings: AppStrings
    ): Uri? {
        val tempFile = generateReceiptFile(context, school, payment, strings)
        val displayName = "Iftin_Receipt_${payment.receiptNo.ifBlank { payment.studentId }}.pdf"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/IftinSchool")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(tempFile).use { input -> input.copyTo(out) }
                }
            }
            uri
        } else {
            val dlDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "IftinSchool").apply { mkdirs() }
            val dest = File(dlDir, displayName)
            tempFile.copyTo(dest, overwrite = true)
            FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", dest)
        }
    }

    fun shareReceipt(
        context: Context,
        school: SchoolConfig,
        payment: FeePayment,
        strings: AppStrings
    ) {
        val file = generateReceiptFile(context, school, payment, strings)
        val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, strings.sharePdf))
    }

    fun printReceipt(
        context: Context,
        school: SchoolConfig,
        payment: FeePayment,
        strings: AppStrings
    ) {
        val file = generateReceiptFile(context, school, payment, strings)
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        printManager.print(
            "${school.name} - Receipt ${payment.receiptNo}",
            object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes?,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback?,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder(file.name)
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(1)
                        .build()
                    callback?.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor?,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback?
                ) {
                    try {
                        FileInputStream(file).use { input ->
                            FileOutputStream(destination?.fileDescriptor).use { output ->
                                input.copyTo(output)
                            }
                        }
                        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback?.onWriteFailed(e.message)
                    }
                }
            },
            PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build()
        )
    }

    private fun drawReceiptPage(
        context: Context,
        canvas: Canvas,
        school: SchoolConfig,
        payment: FeePayment,
        strings: AppStrings
    ) {
        canvas.drawRect(0f, 0f, PAGE_W.toFloat(), PAGE_H.toFloat(), Paint().apply { color = Color.WHITE })

        // Header banner
        val headerRect = RectF(28f, 28f, PAGE_W - 28f, 150f)
        canvas.drawRoundRect(headerRect, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") })

        val logoBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.school_logo)
        if (logoBitmap != null) {
            val logoRect = RectF(46f, 48f, 108f, 110f)
            canvas.save()
            canvas.clipPath(Path().apply { addOval(logoRect, Path.Direction.CW) })
            canvas.drawBitmap(logoBitmap, null, logoRect, Paint(Paint.ANTI_ALIAS_FLAG))
            canvas.restore()
        }

        canvas.drawText(school.name.uppercase(Locale.US), 124f, 72f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        canvas.drawText("${school.address} • ${school.phone}", 124f, 94f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#BAE6FD")
            textSize = 11f
        })
        canvas.drawText(strings.officialReceiptTitle, 124f, 122f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })

        // Receipt Info Box
        val infoRect = RectF(28f, 174f, PAGE_W - 28f, 290f)
        canvas.drawRoundRect(infoRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") })
        canvas.drawRoundRect(infoRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
            color = Color.parseColor("#CBD5E1")
        })

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#64748B"); textSize = 11f }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("${strings.receiptNo}:", 48f, 204f, labelPaint)
        canvas.drawText(payment.receiptNo.ifBlank { "PENDING" }, 180f, 204f, valPaint)
        canvas.drawText("${strings.fullName}:", 48f, 228f, labelPaint)
        canvas.drawText("${payment.studentName} (${payment.studentId})", 180f, 228f, valPaint)
        canvas.drawText("${strings.className}:", 48f, 252f, labelPaint)
        canvas.drawText(payment.className, 180f, 252f, valPaint)
        canvas.drawText("${strings.attendanceDate}:", 48f, 276f, labelPaint)
        canvas.drawText(payment.paymentDate.ifBlank { "-" }, 180f, 276f, valPaint)

        // Summary table
        var y = 320f
        val tblHead = RectF(28f, y, PAGE_W - 28f, y + 32f)
        canvas.drawRoundRect(tblHead, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E3A8A") })
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(strings.feeName, 44f, y + 20f, thPaint)
        canvas.drawText(strings.totalBilled, 260f, y + 20f, thPaint)
        canvas.drawText(strings.amountPaid, 370f, y + 20f, thPaint)
        canvas.drawText(strings.balanceLabel, 475f, y + 20f, thPaint)

        y += 42f
        canvas.drawText(payment.feeName, 44f, y + 14f, valPaint)
        canvas.drawText("$${String.format(Locale.US, "%.2f", payment.amount)}", 260f, y + 14f, valPaint)
        canvas.drawText("$${String.format(Locale.US, "%.2f", payment.amountPaid)}", 370f, y + 14f, valPaint.apply {
            color = Color.parseColor("#059669")
        })
        canvas.drawText("$${String.format(Locale.US, "%.2f", payment.balance)}", 475f, y + 14f, Paint(valPaint).apply {
            color = if (payment.balance > 0) Color.parseColor("#DC2626") else Color.parseColor("#059669")
        })

        // Circular PAID / PARTIAL Stamp
        val isPaid = payment.status == "PAID"
        val stampColor = if (isPaid) Color.parseColor("#059669") else Color.parseColor("#F59E0B")
        val stampCx = PAGE_W - 120f
        val stampCy = 490f
        val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = stampColor
        }
        canvas.drawCircle(stampCx, stampCy, 46f, sp)
        canvas.drawCircle(stampCx, stampCy, 39f, sp)
        canvas.drawText(
            strings.paymentStatusLabel(payment.status).uppercase(Locale.US),
            stampCx,
            stampCy + 5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = stampColor
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
        )
    }
}
