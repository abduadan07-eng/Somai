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
import com.example.model.ExamResult
import com.example.model.SchoolConfig
import com.example.model.Student
import com.example.ui.components.decodeBase64Bitmap
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportCardPdfGenerator {

    private const val PAGE_W = 595
    private const val PAGE_H = 842

    fun generatePdfFile(
        context: Context,
        school: SchoolConfig,
        student: Student,
        result: ExamResult,
        strings: AppStrings
    ): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeName = student.fullName.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "ReportCard_${student.id}_${safeName}.pdf")

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
        val page = doc.startPage(pageInfo)
        drawReportCardPage(context, page.canvas, school, student, result, strings)
        doc.finishPage(page)

        FileOutputStream(file).use { out ->
            doc.writeTo(out)
        }
        doc.close()
        return file
    }

    fun savePdfToDownloads(
        context: Context,
        school: SchoolConfig,
        student: Student,
        result: ExamResult,
        strings: AppStrings
    ): Uri? {
        val tempFile = generatePdfFile(context, school, student, result, strings)
        val displayName = "Iftin_Report_${student.id}_${student.fullName.replace(" ", "_")}.pdf"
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

    fun sharePdf(
        context: Context,
        school: SchoolConfig,
        student: Student,
        result: ExamResult,
        strings: AppStrings
    ) {
        val file = generatePdfFile(context, school, student, result, strings)
        val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, strings.sharePdf))
    }

    fun printReportCard(
        context: Context,
        school: SchoolConfig,
        student: Student,
        result: ExamResult,
        strings: AppStrings
    ) {
        val file = generatePdfFile(context, school, student, result, strings)
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "${school.name} - ${student.fullName} Report Card"
        printManager.print(
            jobName,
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

    private fun drawReportCardPage(
        context: Context,
        canvas: Canvas,
        school: SchoolConfig,
        student: Student,
        result: ExamResult,
        strings: AppStrings
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRect(0f, 0f, PAGE_W.toFloat(), PAGE_H.toFloat(), bgPaint)

        // Outer certificate border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#CBD5E1")
        }
        canvas.drawRoundRect(16f, 16f, PAGE_W - 16f, PAGE_H - 16f, 16f, 16f, borderPaint)

        // Top Royal Blue & Gold Curved Wave Header
        val goldWave = Path().apply {
            moveTo(0f, 0f)
            lineTo(PAGE_W.toFloat(), 0f)
            lineTo(PAGE_W.toFloat(), 120f)
            quadTo(PAGE_W * 0.5f, 158f, 0f, 114f)
            close()
        }
        canvas.drawPath(goldWave, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B") })

        val navyWave = Path().apply {
            moveTo(0f, 0f)
            lineTo(PAGE_W.toFloat(), 0f)
            lineTo(PAGE_W.toFloat(), 110f)
            quadTo(PAGE_W * 0.5f, 148f, 0f, 104f)
            close()
        }
        val navyGrad = LinearGradient(
            0f, 0f, PAGE_W.toFloat(), 120f,
            Color.parseColor("#0F172A"),
            Color.parseColor("#1E3A8A"),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(navyWave, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = navyGrad })

        // Circular school logo on top-left
        val logoBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.school_logo)
        if (logoBitmap != null) {
            val logoRect = RectF(34f, 22f, 96f, 84f)
            canvas.save()
            val clipPath = Path().apply { addOval(logoRect, Path.Direction.CW) }
            canvas.clipPath(clipPath)
            canvas.drawBitmap(logoBitmap, null, logoRect, Paint(Paint.ANTI_ALIAS_FLAG))
            canvas.restore()
            canvas.drawOval(logoRect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = Color.parseColor("#F59E0B")
            })
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(school.name.uppercase(Locale.US), 112f, 48f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E0F2FE")
            textSize = 11f
        }
        canvas.drawText("${school.motto} • ${school.academicYear}", 112f, 68f, subPaint)
        canvas.drawText("${school.address} | ${school.phone}", 112f, 84f, subPaint)

        // Floating "EXAM RESULT REPORT" pill
        val pillRect = RectF(PAGE_W / 2f - 120f, 122f, PAGE_W / 2f + 120f, 150f)
        canvas.drawRoundRect(pillRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1D4ED8") })
        canvas.drawRoundRect(pillRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#F59E0B")
        })
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(strings.officialResultHeader, PAGE_W / 2f, 140f, pillTextPaint)

        // 3-column Top Section: Photo | Ice-Blue Info Box | Tiered Position Rosette Medal
        val photoRect = RectF(36f, 170f, 122f, 268f)
        canvas.drawRoundRect(photoRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") })
        val studentBmp = decodeBase64Bitmap(student.photoUrl)
        if (studentBmp != null) {
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(photoRect, 10f, 10f, Path.Direction.CW) })
            canvas.drawBitmap(studentBmp, null, photoRect, Paint(Paint.ANTI_ALIAS_FLAG))
            canvas.restore()
        } else {
            val initPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E3A8A")
                textSize = 28f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val initial = student.fullName.firstOrNull()?.uppercaseChar()?.toString() ?: "S"
            canvas.drawText(initial, photoRect.centerX(), photoRect.centerY() + 10f, initPaint)
        }
        canvas.drawRoundRect(photoRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.parseColor("#F59E0B")
        })

        // Ice-blue student info box
        val infoRect = RectF(134f, 170f, 456f, 268f)
        canvas.drawRoundRect(infoRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0F2FE") })
        canvas.drawRoundRect(infoRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = Color.parseColor("#BAE6FD")
        })
        val infoLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 10.5f
        }
        val infoValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("${strings.fullName}:", 146f, 192f, infoLabelPaint)
        canvas.drawText(student.fullName, 240f, 192f, infoValPaint)
        canvas.drawText("${strings.studentIdLabel}:", 146f, 212f, infoLabelPaint)
        canvas.drawText(student.id, 240f, 212f, infoValPaint)
        canvas.drawText("${strings.className}:", 146f, 232f, infoLabelPaint)
        canvas.drawText(result.className.ifBlank { student.className }, 240f, 232f, infoValPaint)
        canvas.drawText("${strings.examTitle}:", 146f, 252f, infoLabelPaint)
        canvas.drawText(result.examName, 240f, 252f, infoValPaint)

        // Tiered Position Rosette Medal
        drawPositionMedalPdf(canvas, 512f, 215f, result.position)

        // Subject Marks Table
        var y = 290f
        val tableLeft = 36f
        val tableRight = PAGE_W - 36f
        val headerRect = RectF(tableLeft, y, tableRight, y + 28f)
        canvas.drawRoundRect(headerRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E3A8A") })

        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(strings.numberShort, tableLeft + 12f, y + 18f, thPaint)
        canvas.drawText(strings.subjectLabel, tableLeft + 58f, y + 18f, thPaint)
        canvas.drawText(strings.marksLabel, tableRight - 145f, y + 18f, thPaint)
        canvas.drawText(strings.gradeLabel, tableRight - 65f, y + 18f, thPaint)
        y += 30f

        val rowPaintEven = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
        val rowPaintOdd = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val tdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
        }
        val entries = result.subjectMarks.entries.toList()
        entries.take(12).forEachIndexed { idx, entry ->
            val rowRect = RectF(tableLeft, y, tableRight, y + 24f)
            canvas.drawRect(rowRect, if (idx % 2 == 0) rowPaintEven else rowPaintOdd)
            canvas.drawText("${idx + 1}", tableLeft + 14f, y + 16f, tdPaint)
            canvas.drawText(entry.key, tableLeft + 58f, y + 16f, tdPaint)
            canvas.drawText("${entry.value.toInt()} / 100", tableRight - 145f, y + 16f, tdPaint)

            val subGrade = gradeFromScore(entry.value)
            val badgeRect = RectF(tableRight - 68f, y + 4f, tableRight - 22f, y + 20f)
            canvas.drawRoundRect(badgeRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (entry.value >= 70) Color.parseColor("#ECFDF5") else Color.parseColor("#FFFBEB")
            })
            val gradePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (entry.value >= 70) Color.parseColor("#059669") else Color.parseColor("#B45309")
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(subGrade, badgeRect.centerX(), y + 15f, gradePaint)
            y += 24f
        }

        // 3 Colorful Metric Cards
        y += 16f
        val cardW = (tableRight - tableLeft - 24f) / 3f
        drawMetricCardPdf(
            canvas,
            RectF(tableLeft, y, tableLeft + cardW, y + 60f),
            strings.totalMarks,
            "${result.totalObtained.toInt()} / ${result.totalMax.toInt()}",
            Color.parseColor("#1E3A8A"),
            Color.parseColor("#E0F2FE")
        )
        drawMetricCardPdf(
            canvas,
            RectF(tableLeft + cardW + 12f, y, tableLeft + cardW * 2 + 12f, y + 60f),
            strings.averageLabel,
            "${String.format(Locale.US, "%.1f", result.percentage)}% (${result.grade})",
            Color.parseColor("#059669"),
            Color.parseColor("#ECFDF5")
        )
        drawMetricCardPdf(
            canvas,
            RectF(tableLeft + (cardW + 12f) * 2, y, tableRight, y + 60f),
            strings.positionLabel,
            "#${result.position}",
            Color.parseColor("#B45309"),
            Color.parseColor("#FFFBEB")
        )

        // Teacher's Reply Card + Cursive Signature
        y += 78f
        val replyRect = RectF(tableLeft, y, tableRight, y + 84f)
        canvas.drawRoundRect(replyRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") })
        canvas.drawRoundRect(replyRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = Color.parseColor("#CBD5E1")
        })
        canvas.drawText(strings.teacherReplyTitle, tableLeft + 14f, y + 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A8A")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        canvas.drawText(result.teacherRemarks.take(90), tableLeft + 14f, y + 40f, tdPaint)

        // Cursive vector signature
        val sigPath = Path().apply {
            moveTo(tableRight - 140f, y + 62f)
            cubicTo(tableRight - 125f, y + 44f, tableRight - 108f, y + 72f, tableRight - 92f, y + 54f)
            cubicTo(tableRight - 76f, y + 42f, tableRight - 64f, y + 68f, tableRight - 36f, y + 56f)
        }
        canvas.drawPath(sigPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#1E3A8A")
        })

        // Circular Official Stamp + Date Pill at bottom
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        val datePill = RectF(36f, PAGE_H - 96f, 220f, PAGE_H - 68f)
        canvas.drawRoundRect(datePill, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0F2FE") })
        canvas.drawText("${strings.reportDateLabel}: $dateStr", 48f, PAGE_H - 78f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A8A")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })

        // Official Stamp
        val stampCx = PAGE_W - 95f
        val stampCy = PAGE_H - 86f
        val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#1E3A8A")
        }
        canvas.drawCircle(stampCx, stampCy, 34f, stampPaint)
        canvas.drawCircle(stampCx, stampCy, 28f, stampPaint)
        val stampText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A8A")
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("IFTIN ACADEMY", stampCx, stampCy - 4f, stampText)
        canvas.drawText("VERIFIED", stampCx, stampCy + 8f, stampText)

        // Bottom Gold/Navy Wave
        val bottomWave = Path().apply {
            moveTo(0f, PAGE_H.toFloat())
            lineTo(PAGE_W.toFloat(), PAGE_H.toFloat())
            lineTo(PAGE_W.toFloat(), PAGE_H - 34f)
            quadTo(PAGE_W * 0.5f, PAGE_H - 52f, 0f, PAGE_H - 28f)
            close()
        }
        canvas.drawPath(bottomWave, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E3A8A") })
    }

    private fun drawMetricCardPdf(
        canvas: Canvas,
        rect: RectF,
        label: String,
        value: String,
        fgColor: Int,
        bgColor: Int
    ) {
        canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor })
        canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
            color = fgColor
        })
        canvas.drawText(label, rect.left + 12f, rect.top + 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        canvas.drawText(value, rect.left + 12f, rect.top + 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
    }

    private fun drawPositionMedalPdf(canvas: Canvas, cx: Float, cy: Float, position: Long) {
        val (primary, ribbon) = when (position) {
            1L -> Color.parseColor("#F59E0B") to Color.parseColor("#DC2626")
            2L -> Color.parseColor("#94A3B8") to Color.parseColor("#1D4ED8")
            3L -> Color.parseColor("#B45309") to Color.parseColor("#059669")
            else -> Color.parseColor("#1E3A8A") to Color.parseColor("#0284C7")
        }
        if (position in 1L..3L) {
            val leftRib = Path().apply {
                moveTo(cx - 14f, cy + 20f)
                lineTo(cx - 22f, cy + 48f)
                lineTo(cx - 10f, cy + 40f)
                lineTo(cx - 2f, cy + 48f)
                close()
            }
            val rightRib = Path().apply {
                moveTo(cx + 14f, cy + 20f)
                lineTo(cx + 2f, cy + 48f)
                lineTo(cx + 10f, cy + 40f)
                lineTo(cx + 22f, cy + 48f)
                close()
            }
            val rPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ribbon }
            canvas.drawPath(leftRib, rPaint)
            canvas.drawPath(rightRib, rPaint)
        }
        canvas.drawCircle(cx, cy, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primary })
        canvas.drawCircle(cx, cy, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.WHITE
        })
        canvas.drawText("#$position", cx, cy + 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        })
    }

    private fun gradeFromScore(score: Double): String = when {
        score >= 90.0 -> "A+"
        score >= 80.0 -> "A"
        score >= 70.0 -> "B"
        score >= 60.0 -> "C"
        score >= 50.0 -> "D"
        else -> "F"
    }
}
