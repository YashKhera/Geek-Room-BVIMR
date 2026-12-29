package com.example.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.example.data.AttendanceRecord
import com.example.data.Meeting
import com.example.data.MemberProfile
import com.example.data.attendanceCsv
import com.example.data.attendanceSummaries
import com.example.data.closedMeetings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

private const val TEAL = 0xFF14808C.toInt()
private const val ORANGE = 0xFFFF7A2F.toInt()

/** Files go to a private cache folder and are shared through the FileProvider in the manifest. */
private fun exportFile(context: Context, name: String): File =
    File(File(context.cacheDir, "exports").apply { mkdirs() }, name)

private fun writePdf(file: File, draw: (PdfDocument) -> Unit) {
    val pdf = PdfDocument()
    try {
        draw(pdf)
        file.outputStream().use { pdf.writeTo(it) }
    } finally {
        pdf.close()
    }
}

fun shareFile(context: Context, file: File, mimeType: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(file.name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Share ${file.name}"))
}

suspend fun writeAttendanceCsv(
    context: Context,
    members: List<MemberProfile>,
    meetings: List<Meeting>,
    attendance: List<AttendanceRecord>
): File = withContext(Dispatchers.IO) {
    exportFile(context, "attendance.csv").apply {
        // The byte order mark makes Excel read names and symbols as UTF-8.
        writeText("\uFEFF" + attendanceCsv(members, meetings, attendance), Charsets.UTF_8)
    }
}

suspend fun writeAttendancePdf(
    context: Context,
    members: List<MemberProfile>,
    meetings: List<Meeting>,
    attendance: List<AttendanceRecord>
): File = withContext(Dispatchers.IO) {
    val summaries = attendanceSummaries(members, meetings, attendance)
    val meetingCount = closedMeetings(meetings).size
    val today = DateFormat.getDateInstance(DateFormat.LONG).format(Date())
    val rows = members.sortedBy { it.displayName.lowercase() }.map { member ->
        val s = summaries.getValue(member.id)
        listOf(
            member.displayName, member.yearBranch, member.domainEnum.label,
            s.present.toString(), s.late.toString(), s.excused.toString(), s.absent.toString(),
            s.percent?.let { "$it%" } ?: "-"
        )
    }
    val header = listOf("Name", "Year / Branch", "Domain", "Present", "Late", "Excused", "Absent", "Rate")
    // A4 portrait at 72 dpi: 595 x 842 points.
    val left = floatArrayOf(36f, 176f, 274f, 354f, 402f, 436f, 486f, 530f)
    val right = 560f
    val rowsPerPage = 36
    val pages = rows.chunked(rowsPerPage).ifEmpty { listOf(emptyList()) }

    val file = exportFile(context, "attendance.pdf")
    writePdf(file) { pdf ->
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f; color = Color.BLACK }
        val bold = TextPaint(text).apply { typeface = Typeface.DEFAULT_BOLD }
        val title = TextPaint(bold).apply { textSize = 16f; color = TEAL }
        val line = Paint().apply { color = Color.LTGRAY; strokeWidth = 0.5f }

        fun Canvas.row(cells: List<String>, y: Float, paint: TextPaint) = cells.forEachIndexed { i, cell ->
            val width = (left.getOrNull(i + 1) ?: right) - left[i] - 6f
            drawText(TextUtils.ellipsize(cell, paint, width, TextUtils.TruncateAt.END).toString(), left[i], y, paint)
        }

        pages.forEachIndexed { index, pageRows ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, index + 1).create())
            val canvas = page.canvas
            canvas.drawText("Geek Room BVIMR: Attendance Report", left[0], 48f, title)
            canvas.drawText("$today. $meetingCount closed meetings, ${members.size} members.", left[0], 64f, text)
            canvas.row(header, 90f, bold)
            canvas.drawLine(left[0], 95f, right, 95f, line)
            pageRows.forEachIndexed { i, cells ->
                val y = 110f + i * 18f
                canvas.row(cells, y, text)
                canvas.drawLine(left[0], y + 5f, right, y + 5f, line)
            }
            canvas.drawText(
                "Rate = present and late, out of all meetings the member was expected at. Excused meetings are left out.",
                left[0], 800f, text
            )
            canvas.drawText("Page ${index + 1} of ${pages.size}", left[0], 814f, text)
            pdf.finishPage(page)
        }
    }
    file
}

/** [reference] is the registration or task ID, so an admin can look the record up. */
suspend fun writeCertificate(
    context: Context,
    name: String,
    eventTitle: String,
    eventDate: String,
    role: String,
    reference: String
): File = withContext(Dispatchers.IO) {
    val file = exportFile(context, "certificate.pdf")
    writePdf(file) { pdf ->
        val width = 842
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(width, 595, 1).create())
        val canvas = page.canvas
        val centre = width / 2f
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = TEAL; strokeWidth = 4f }
        canvas.drawRect(24f, 24f, width - 24f, 571f, border)
        canvas.drawRect(32f, 32f, width - 32f, 563f, border.apply { color = ORANGE; strokeWidth = 1f })

        fun line(value: String, y: Float, size: Float, tint: Int = Color.DKGRAY, strong: Boolean = false) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                color = tint
                textAlign = Paint.Align.CENTER
                typeface = if (strong) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
            // Shrink long names and titles until they fit inside the border.
            while (paint.measureText(value) > width - 120f && paint.textSize > 8f) paint.textSize -= 1f
            canvas.drawText(value, centre, y, paint)
        }
        line("GEEK ROOM BVIMR", 100f, 20f, TEAL, strong = true)
        line("Certificate of Participation", 165f, 36f, Color.BLACK, strong = true)
        line("This certifies that", 230f, 16f)
        line(name, 285f, 34f, ORANGE, strong = true)
        line("took part in", 330f, 16f)
        line(eventTitle, 375f, 26f, Color.BLACK, strong = true)
        line(if (role.isBlank()) eventDate else "$eventDate, as $role", 412f, 16f)
        line("Issued ${DateFormat.getDateInstance(DateFormat.LONG).format(Date())}", 500f, 12f)
        line("Reference: $reference", 520f, 9f)
        pdf.finishPage(page)
    }
    file
}
