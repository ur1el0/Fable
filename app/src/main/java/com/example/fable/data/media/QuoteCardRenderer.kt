package com.example.fable.data.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.fable.domain.model.HighlightColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object QuoteCardRenderer {
    private const val CARD_WIDTH_PX = 1080
    private const val MAX_CARD_HEIGHT_PX = 1600
    private const val OUTER_PADDING_PX = 56f
    private const val INNER_PADDING_PX = 54f
    private const val CACHE_DIR_NAME = "quote_cards"

    suspend fun renderQuoteCardPng(
        context: Context,
        quoteText: String,
        storyTitle: String,
        storyAuthor: String,
        chapterNumber: Int?,
        note: String?,
        color: HighlightColor
    ): Result<File> = withContext(Dispatchers.Default) {
        runCatching {
            val accentColor = color.argb.toInt()
            val cardRectWidth = CARD_WIDTH_PX - OUTER_PADDING_PX * 2f
            val contentWidth = (cardRectWidth - INNER_PADDING_PX * 2f).toInt().coerceAtLeast(320)

            val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.parseColor("#242120")
                textSize = 44f
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            }
            val cleanedQuote = "“${quoteText.trim().take(700)}”"
            val quoteLayout = StaticLayout.Builder
                .obtain(cleanedQuote, 0, cleanedQuote.length, quotePaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(10f, 1.12f)
                .setMaxLines(14)
                .build()

            val trimmedNote = note?.trim().orEmpty()
            val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.parseColor("#574E4A")
                textSize = 31f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
            }
            val noteLayout = if (trimmedNote.isNotEmpty()) {
                StaticLayout.Builder
                    .obtain(trimmedNote.take(280), 0, trimmedNote.take(280).length, notePaint, contentWidth - 44)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(6f, 1.1f)
                    .setMaxLines(6)
                    .build()
            } else {
                null
            }

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.parseColor("#242120")
                textSize = 36f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val titleText = storyTitle.ifBlank { "Fable Story" }.take(120)
            val titleLayout = StaticLayout.Builder
                .obtain(titleText, 0, titleText.length, titlePaint, (contentWidth * 0.78f).toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(2)
                .build()

            val headerHeight = 64f
            val noteBoxHeight = noteLayout?.let { it.height + 76f } ?: 0f
            val footerHeight = titleLayout.height + 64f
            val cardHeight = (INNER_PADDING_PX * 2f + headerHeight + 28f + quoteLayout.height + 32f +
                (if (noteBoxHeight > 0f) noteBoxHeight + 28f else 0f) + 28f + footerHeight)
            val totalHeight = (cardHeight + OUTER_PADDING_PX * 2f).toInt().coerceIn(680, MAX_CARD_HEIGHT_PX)

            val bitmap = Bitmap.createBitmap(CARD_WIDTH_PX, totalHeight, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                canvas.drawColor(Color.parseColor("#F3EFEA"))

                val cardRect = RectF(
                    OUTER_PADDING_PX,
                    OUTER_PADDING_PX,
                    CARD_WIDTH_PX - OUTER_PADDING_PX,
                    totalHeight - OUTER_PADDING_PX
                )
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.parseColor("#FCF9F4")
                }
                canvas.drawRoundRect(cardRect, 36f, 36f, bgPaint)

                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                    this.color = Color.argb(
                        96,
                        Color.red(accentColor),
                        Color.green(accentColor),
                        Color.blue(accentColor)
                    )
                }
                canvas.drawRoundRect(cardRect, 36f, 36f, borderPaint)

                val left = cardRect.left + INNER_PADDING_PX
                var cursorY = cardRect.top + INNER_PADDING_PX

                val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = accentColor
                    textSize = 26f
                    letterSpacing = 0.14f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText("FABLE READS", left, cursorY + 26f, brandPaint)

                if (chapterNumber != null) {
                    val chapterLabel = "CHAPTER $chapterNumber"
                    val chapterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.color = Color.parseColor("#736B67")
                        textSize = 24f
                        letterSpacing = 0.08f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        textAlign = Paint.Align.RIGHT
                    }
                    canvas.drawText(chapterLabel, cardRect.right - INNER_PADDING_PX, cursorY + 26f, chapterPaint)
                }
                cursorY += headerHeight

                // Accent vertical bar next to quote
                val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = accentColor }
                canvas.drawRoundRect(
                    RectF(left, cursorY, left + 8f, cursorY + quoteLayout.height),
                    4f,
                    4f,
                    barPaint
                )

                canvas.save()
                canvas.translate(left + 26f, cursorY)
                quoteLayout.draw(canvas)
                canvas.restore()
                cursorY += quoteLayout.height + 34f

                if (noteLayout != null) {
                    val noteBoxTop = cursorY
                    val noteBoxBottom = noteBoxTop + noteLayout.height + 68f
                    val noteBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.color = Color.argb(
                            28,
                            Color.red(accentColor),
                            Color.green(accentColor),
                            Color.blue(accentColor)
                        )
                    }
                    canvas.drawRoundRect(
                        RectF(left, noteBoxTop, cardRect.right - INNER_PADDING_PX, noteBoxBottom),
                        20f,
                        20f,
                        noteBoxPaint
                    )
                    val noteLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.color = accentColor
                        textSize = 22f
                        letterSpacing = 0.1f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    canvas.drawText("READER NOTE", left + 22f, noteBoxTop + 34f, noteLabelPaint)
                    canvas.save()
                    canvas.translate(left + 22f, noteBoxTop + 48f)
                    noteLayout.draw(canvas)
                    canvas.restore()
                    cursorY = noteBoxBottom + 28f
                }

                val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.parseColor("#E3DCD5")
                    strokeWidth = 2f
                }
                val footerAnchorY = (cardRect.bottom - INNER_PADDING_PX - footerHeight).coerceAtLeast(cursorY)
                canvas.drawLine(left, footerAnchorY, cardRect.right - INNER_PADDING_PX, footerAnchorY, dividerPaint)

                val titleTop = footerAnchorY + 24f
                canvas.save()
                canvas.translate(left, titleTop)
                titleLayout.draw(canvas)
                canvas.restore()

                val authorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.parseColor("#736B67")
                    textSize = 28f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
                val authorText = "— ${storyAuthor.ifBlank { "Unknown Author" }}"
                canvas.drawText(authorText, left, titleTop + titleLayout.height + 34f, authorPaint)

                val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = accentColor
                    textSize = 32f
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText("fable", cardRect.right - INNER_PADDING_PX, titleTop + titleLayout.height + 34f, markPaint)

                val dir = File(context.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
                dir.listFiles()?.forEach(File::delete)
                val outputFile = File(dir, "fable_quote_${System.currentTimeMillis()}.png")
                FileOutputStream(outputFile).use { stream ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                        "Failed to encode quote card PNG."
                    }
                }
                outputFile
            } finally {
                bitmap.recycle()
            }
        }
    }

    suspend fun saveQuoteCardToGallery(
        context: Context,
        pngFile: File,
        displayName: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return@withContext Result.failure(
                IllegalStateException("Use Share Quote Card on Android 8.1 and earlier.")
            )
        }
        runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$displayName.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Fable")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Unable to create MediaStore image entry.")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    pngFile.inputStream().use { input -> input.copyTo(out) }
                } ?: error("Unable to open image output stream.")
                val completed = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                resolver.update(uri, completed, null, null)
            } catch (error: Throwable) {
                resolver.delete(uri, null, null)
                throw error
            }
            Unit
        }
    }

    fun shareQuoteCardFile(context: Context, pngFile: File, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pngFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "$title Quote Card")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Quote Card"))
    }

    fun shareMarkdownText(context: Context, title: String, markdown: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "$title Highlights")
            putExtra(Intent.EXTRA_TEXT, markdown)
        }
        context.startActivity(Intent.createChooser(intent, "Export Highlights"))
    }
}
