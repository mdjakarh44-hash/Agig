package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.preferences.BusinessSettings
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

data class PdfSummaryBox(
    val label: String,
    val value: String,
    val accentHex: Int
)

data class PdfRowItem(
    val col1: String,
    val col2: String,
    val col3: String,
    val col4: String,
    val col4Color: Int = Color.parseColor("#1B2420")
)

data class PdfReportData(
    val title: String,
    val subtitle: String,
    val generatedInfo: String,
    val businessSettings: BusinessSettings,
    val summaryBoxes: List<PdfSummaryBox>,
    val headers: List<String>,
    val rows: List<PdfRowItem>,
    val footerNote: String = "আমার টালি খাতা অ্যাপ থেকে তৈরি ডিজিটাল রিপোর্ট"
)

object PdfReportGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

    private fun loadBengaliTypeface(context: Context): Typeface {
        return runCatching {
            ResourcesCompat.getFont(context, R.font.noto_sans_bengali)
        }.getOrNull() ?: Typeface.DEFAULT
    }

    private fun buildDocument(context: Context, data: PdfReportData): PdfDocument {
        val document = PdfDocument()
        val baseTypeface = loadBengaliTypeface(context)
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)

        val headerBgPaint = Paint().apply {
            color = Color.parseColor("#0A5C45")
            style = Paint.Style.FILL
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#D8E0DC")
            strokeWidth = 1f
        }
        val altRowPaint = Paint().apply {
            color = Color.parseColor("#F5F8F6")
            style = Paint.Style.FILL
        }
        val cardBorderPaint = Paint().apply {
            color = Color.parseColor("#D2DDD7")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val cardFillPaint = Paint().apply {
            color = Color.parseColor("#FAFDFB")
            style = Paint.Style.FILL
        }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = boldTypeface
        }
        val subHeaderWhitePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D7F3E9")
            textSize = 10.5f
            typeface = baseTypeface
        }
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111C18")
            textSize = 13f
            typeface = boldTypeface
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2A25")
            textSize = 10f
            typeface = baseTypeface
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5C6B64")
            textSize = 9.5f
            typeface = baseTypeface
        }
        val tableHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = boldTypeface
        }

        val colWidths = floatArrayOf(
            CONTENT_WIDTH * 0.24f,
            CONTENT_WIDTH * 0.30f,
            CONTENT_WIDTH * 0.24f,
            CONTENT_WIDTH * 0.22f
        )

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        fun drawHeader(c: Canvas, isFirstPage: Boolean): Float {
            val bannerHeight = if (isFirstPage) 88f else 54f
            c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), bannerHeight, headerBgPaint)

            if (isFirstPage) {
                val shopTitle = data.businessSettings.shopName.ifBlank { "আমার টালি খাতা" }
                drawStaticText(c, shopTitle, titlePaint, MARGIN, 16f, CONTENT_WIDTH)
                val contactLine = buildString {
                    if (data.businessSettings.ownerName.isNotBlank()) {
                        append("স্বত্বাধিকারী: ${data.businessSettings.ownerName}")
                    }
                    if (data.businessSettings.shopPhone.isNotBlank()) {
                        if (isNotEmpty()) append("  •  ")
                        append("মোবাইল: ${BengaliFormatters.toBengaliDigits(data.businessSettings.shopPhone)}")
                    }
                    if (data.businessSettings.shopAddress.isNotBlank()) {
                        if (isNotEmpty()) append("  •  ")
                        append(data.businessSettings.shopAddress)
                    }
                }.ifBlank { "অফলাইন ডিজিটাল হিসাব বই" }
                drawStaticText(c, contactLine, subHeaderWhitePaint, MARGIN, 44f, CONTENT_WIDTH)
                drawStaticText(c, data.generatedInfo, subHeaderWhitePaint, MARGIN, 62f, CONTENT_WIDTH)
                return bannerHeight + 18f
            } else {
                drawStaticText(c, "${data.title} (পৃষ্ঠা ${BengaliFormatters.toBengaliNumber(pageNumber)})", titlePaint.apply { textSize = 14f }, MARGIN, 16f, CONTENT_WIDTH)
                titlePaint.textSize = 18f
                return bannerHeight + 14f
            }
        }

        fun drawTableHeader(c: Canvas, yStart: Float): Float {
            val rowH = 26f
            c.drawRect(MARGIN, yStart, MARGIN + CONTENT_WIDTH, yStart + rowH, headerBgPaint)
            var x = MARGIN + 6f
            for (i in 0 until minOf(4, data.headers.size)) {
                val align = if (i == 3) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
                drawStaticText(c, data.headers[i], tableHeaderPaint, x, yStart + 6f, colWidths[i] - 12f, align)
                x += colWidths[i]
            }
            return yStart + rowH
        }

        fun drawFooter(c: Canvas, pageNum: Int) {
            c.drawLine(MARGIN, PAGE_HEIGHT - 36f, MARGIN + CONTENT_WIDTH, PAGE_HEIGHT - 36f, dividerPaint)
            drawStaticText(c, data.footerNote, mutedPaint, MARGIN, PAGE_HEIGHT - 28f, CONTENT_WIDTH * 0.75f)
            drawStaticText(
                c,
                "পৃষ্ঠা ${BengaliFormatters.toBengaliNumber(pageNum)}",
                mutedPaint,
                MARGIN + CONTENT_WIDTH * 0.75f,
                PAGE_HEIGHT - 28f,
                CONTENT_WIDTH * 0.25f,
                Layout.Alignment.ALIGN_OPPOSITE
            )
        }

        var y = drawHeader(canvas, isFirstPage = true)

        // Report Title & Subtitle
        y += drawStaticText(canvas, data.title, sectionPaint, MARGIN, y, CONTENT_WIDTH) + 4f
        if (data.subtitle.isNotBlank()) {
            y += drawStaticText(canvas, data.subtitle, mutedPaint, MARGIN, y, CONTENT_WIDTH) + 12f
        } else {
            y += 8f
        }

        // Summary boxes
        if (data.summaryBoxes.isNotEmpty()) {
            val count = data.summaryBoxes.size
            val gap = 10f
            val boxW = (CONTENT_WIDTH - gap * (count - 1)) / count
            val boxH = 54f
            data.summaryBoxes.forEachIndexed { idx, box ->
                val left = MARGIN + idx * (boxW + gap)
                val rect = RectF(left, y, left + boxW, y + boxH)
                canvas.drawRoundRect(rect, 8f, 8f, cardFillPaint)
                canvas.drawRoundRect(rect, 8f, 8f, cardBorderPaint)

                val labelPaint = TextPaint(mutedPaint).apply { textSize = 9f }
                val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = box.accentHex
                    textSize = 13f
                    typeface = boldTypeface
                }
                drawStaticText(canvas, box.label, labelPaint, left + 8f, y + 8f, boxW - 16f)
                drawStaticText(canvas, box.value, valuePaint, left + 8f, y + 26f, boxW - 16f)
            }
            y += boxH + 16f
        }

        // Table Header
        y = drawTableHeader(canvas, y)

        if (data.rows.isEmpty()) {
            y += 16f
            drawStaticText(canvas, "এই রিপোর্টে কোনো লেনদেন বা তথ্য পাওয়া যায়নি।", mutedPaint, MARGIN, y, CONTENT_WIDTH, Layout.Alignment.ALIGN_CENTER)
        } else {
            data.rows.forEachIndexed { index, row ->
                val l1 = buildStaticLayout(row.col1, bodyPaint, (colWidths[0] - 12f).toInt(), Layout.Alignment.ALIGN_NORMAL)
                val l2 = buildStaticLayout(row.col2, bodyPaint, (colWidths[1] - 12f).toInt(), Layout.Alignment.ALIGN_NORMAL)
                val l3 = buildStaticLayout(row.col3, bodyPaint, (colWidths[2] - 12f).toInt(), Layout.Alignment.ALIGN_NORMAL)
                val amountPaint = TextPaint(bodyPaint).apply {
                    color = row.col4Color
                    typeface = boldTypeface
                }
                val l4 = buildStaticLayout(row.col4, amountPaint, (colWidths[3] - 12f).toInt(), Layout.Alignment.ALIGN_OPPOSITE)

                val rowHeight = maxOf(l1.height, l2.height, l3.height, l4.height).toFloat() + 12f

                if (y + rowHeight > PAGE_HEIGHT - 48f) {
                    drawFooter(canvas, pageNumber)
                    document.finishPage(page)
                    pageNumber++
                    page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = drawHeader(canvas, isFirstPage = false)
                    y = drawTableHeader(canvas, y)
                }

                if (index % 2 == 1) {
                    canvas.drawRect(MARGIN, y, MARGIN + CONTENT_WIDTH, y + rowHeight, altRowPaint)
                }

                var x = MARGIN + 6f
                drawLayoutAt(canvas, l1, x, y + 6f); x += colWidths[0]
                drawLayoutAt(canvas, l2, x, y + 6f); x += colWidths[1]
                drawLayoutAt(canvas, l3, x, y + 6f); x += colWidths[2]
                drawLayoutAt(canvas, l4, x, y + 6f)

                y += rowHeight
                canvas.drawLine(MARGIN, y, MARGIN + CONTENT_WIDTH, y, dividerPaint)
            }
        }

        drawFooter(canvas, pageNumber)
        document.finishPage(page)
        return document
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment
    ): StaticLayout {
        val safeWidth = width.coerceAtLeast(10)
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, safeWidth)
            .setAlignment(alignment)
            .setLineSpacing(2f, 1.0f)
            .setIncludePad(false)
            .build()
    }

    private fun drawStaticText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Float,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): Float {
        val layout = buildStaticLayout(text, paint, width.toInt(), alignment)
        drawLayoutAt(canvas, layout, x, y)
        return layout.height.toFloat()
    }

    private fun drawLayoutAt(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    fun writePdfToOutputStream(context: Context, out: OutputStream, data: PdfReportData) {
        val doc = buildDocument(context, data)
        try {
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    fun writePdfToUri(context: Context, uri: Uri, data: PdfReportData): Result<Unit> {
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                writePdfToOutputStream(context, out, data)
            } ?: throw IllegalStateException("ফাইল সংরক্ষণ করা যায়নি।")
        }
    }

    fun sharePdf(context: Context, fileName: String, data: PdfReportData): Result<Unit> {
        return runCatching {
            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val pdfFile = File(reportsDir, fileName)
            FileOutputStream(pdfFile).use { out ->
                writePdfToOutputStream(context, out, data)
            }
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, data.title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "PDF রিপোর্ট শেয়ার করুন"))
        }
    }

    fun printPdf(context: Context, jobName: String, data: PdfReportData) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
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
                val info = PrintDocumentInfo.Builder(jobName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (cancellationSignal?.isCanceled == true || destination == null) {
                    callback?.onWriteCancelled()
                    return
                }
                try {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        writePdfToOutputStream(context, out, data)
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.localizedMessage)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }
}
