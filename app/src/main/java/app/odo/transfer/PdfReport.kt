package app.odo.transfer

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import app.odo.R
import app.odo.data.Car
import app.odo.data.Trip
import app.odo.data.TripType
import app.odo.logic.findGaps
import app.odo.logic.totalsOf
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ReportInput(val car: Car, val driver: String, val from: LocalDate, val to: LocalDate, val filter: TripType?, val trips: List<Trip>)

class PdfReport(context: Context) {
    private val regular = ResourcesCompat.getFont(context, R.font.rubik_regular) ?: Typeface.DEFAULT
    private val bold = ResourcesCompat.getFont(context, R.font.rubik_bold) ?: Typeface.DEFAULT_BOLD
    private val zone = ZoneId.systemDefault()
    private val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

    private class Column(val title: String, val left: Float, val width: Float, val right: Boolean = false)

    private val columns = listOf(
        Column("Date", 32f, 62f), Column("Time", 96f, 62f), Column("Type", 160f, 58f),
        Column("From", 224f, 156f), Column("To", 384f, 156f), Column("Purpose", 544f, 116f),
        Column("Start km", 662f, 48f, true), Column("End km", 712f, 48f, true), Column("Km", 764f, 46f, true),
    )

    fun write(input: ReportInput, out: OutputStream) {
        val trips = input.trips.sortedWith(compareBy({ it.startOdo }, { it.startTime }))
        val firstRows = rowsThatFit(FIRST_TABLE_TOP)
        val otherRows = rowsThatFit(OTHER_TABLE_TOP)
        val pages = listOf(trips.take(firstRows)) + trips.drop(firstRows).chunked(otherRows)
        val document = PdfDocument()
        try {
            pages.forEachIndexed { index, rows ->
                val page = document.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, index + 1).create())
                val canvas = page.canvas
                val top = if (index == 0) {
                    drawHeader(canvas, input, trips)
                    FIRST_TABLE_TOP
                } else {
                    text(canvas, "Mileage report · ${input.car.name}", 32f, 40f, 12f, INK, bold)
                    OTHER_TABLE_TOP
                }
                drawTable(canvas, rows, top)
                text(canvas, "Made with Odo on ${LocalDate.now().format(dayFormat)}", 32f, HEIGHT - 20f, 8f, MUTED)
                rightText(canvas, "Page ${index + 1} of ${pages.size}", WIDTH - 32f, HEIGHT - 20f, 8f, MUTED)
                document.finishPage(page)
            }
            document.writeTo(out)
        } finally {
            document.close()
        }
    }

    private fun rowsThatFit(top: Float) = ((HEIGHT - 40f - top - HEADER_ROW) / ROW).toInt()

    private fun drawHeader(canvas: Canvas, input: ReportInput, trips: List<Trip>) {
        val car = input.car
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), 8f, fill(YELLOW))
        text(canvas, "Mileage report", 32f, 50f, 24f, INK, bold)
        val scope = when (input.filter) {
            null -> "Business and private drives"
            TripType.BUSINESS -> "Business drives only"
            TripType.PRIVATE -> "Private drives only"
        }
        text(canvas, "${input.from.format(dayFormat)} to ${input.to.format(dayFormat)} · $scope", 32f, 70f, 11f, MUTED)
        val identity = listOf(car.name, "${car.make} ${car.model}".trim(), car.plate).filter { it.isNotBlank() }.distinct().joinToString(" · ")
        rightText(canvas, identity, WIDTH - 32f, 48f, 12f, INK, bold)
        if (input.driver.isNotBlank()) rightText(canvas, "Driver: ${input.driver}", WIDTH - 32f, 68f, 11f, MUTED)

        val totals = totalsOf(trips)
        val cards = listOf(
            Triple("Total", "${totals.km} km", "${totals.trips} drives") to INK,
            Triple("Business", "${totals.businessKm} km", "${totals.businessTrips} drives") to BLUE,
            Triple("Private", "${totals.privateKm} km", "${totals.privateTrips} drives") to ORANGE,
            Triple(
                "Mileage",
                trips.lastOrNull()?.endOdo?.let { "$it km" } ?: "–",
                trips.firstOrNull()?.startOdo?.let { "started at $it km" } ?: "",
            ) to MUTED,
        )
        cards.forEachIndexed { index, (content, color) ->
            val left = 32f + index * 197f
            canvas.drawRoundRect(RectF(left, 88f, left + 187f, 148f), 10f, 10f, fill(PANEL))
            canvas.drawRoundRect(RectF(left, 88f, left + 6f, 148f), 3f, 3f, fill(color))
            text(canvas, content.first, left + 18f, 106f, 10f, MUTED)
            text(canvas, content.second, left + 18f, 127f, 17f, INK, bold)
            text(canvas, content.third, left + 18f, 141f, 9f, MUTED)
        }
        val gaps = findGaps(trips)
        val note = when {
            trips.isEmpty() -> "No drives in this period."
            input.filter != null -> "Filtered report: other drives in this period are not shown."
            gaps.isEmpty() -> "Mileage check: every drive continues where the last one ended."
            else -> "Mileage check: ${gaps.sumOf { it.km }} km between drives are not in this list."
        }
        text(canvas, note, 32f, 166f, 9f, MUTED)
    }

    private fun drawTable(canvas: Canvas, rows: List<Trip>, top: Float) {
        canvas.drawRoundRect(RectF(24f, top, WIDTH - 24f, top + HEADER_ROW), 6f, 6f, fill(INK))
        columns.forEach { cell(canvas, it, it.title, top + 13f, 8.5f, WHITE, bold) }
        rows.forEachIndexed { index, trip ->
            val rowTop = top + HEADER_ROW + index * ROW
            val base = rowTop + 14f
            if (index % 2 == 1) canvas.drawRect(24f, rowTop, WIDTH - 24f, rowTop + ROW, fill(PANEL))
            val start = Instant.ofEpochMilli(trip.startTime).atZone(zone)
            val end = Instant.ofEpochMilli(trip.endTime).atZone(zone)
            val business = trip.type == TripType.BUSINESS
            cell(canvas, columns[0], start.format(dayFormat), base)
            cell(canvas, columns[1], "${start.format(timeFormat)}–${end.format(timeFormat)}", base)
            canvas.drawRoundRect(RectF(158f, rowTop + 4f, 214f, rowTop + ROW - 4f), 6f, 6f, fill(if (business) BLUE else ORANGE))
            text(canvas, if (business) "Business" else "Private", if (business) 166f else 170f, base, 8.5f, WHITE, bold)
            cell(canvas, columns[3], trip.startAddress ?: "Not recorded", base)
            cell(canvas, columns[4], trip.endAddress ?: "Not recorded", base)
            val detour = if (business && trip.privateKm > 0) "incl. ${trip.privateKm} km private" else null
            cell(canvas, columns[5], listOfNotNull(detour, trip.purpose.ifBlank { null }).joinToString(" · "), base)
            cell(canvas, columns[6], trip.startOdo.toString(), base)
            cell(canvas, columns[7], trip.endOdo.toString(), base)
            cell(canvas, columns[8], trip.km.toString(), base, font = bold)
        }
    }

    private fun cell(canvas: Canvas, column: Column, value: String, base: Float, size: Float = 8.5f, color: Int = INK, font: Typeface = regular) {
        val paint = paint(size, color, font)
        val short = TextUtils.ellipsize(value.replace('\n', ' '), paint, column.width, TextUtils.TruncateAt.END).toString()
        val left = if (column.right) column.left + column.width - paint.measureText(short) else column.left
        canvas.drawText(short, left, base, paint)
    }

    private fun text(canvas: Canvas, value: String, left: Float, base: Float, size: Float, color: Int, font: Typeface = regular) =
        canvas.drawText(value, left, base, paint(size, color, font))

    private fun rightText(canvas: Canvas, value: String, right: Float, base: Float, size: Float, color: Int, font: Typeface = regular) {
        val paint = paint(size, color, font)
        canvas.drawText(value, right - paint.measureText(value), base, paint)
    }

    private fun paint(size: Float, color: Int, font: Typeface) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = font
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    private companion object {
        const val WIDTH = 842
        const val HEIGHT = 595
        const val ROW = 20f
        const val HEADER_ROW = 20f
        const val FIRST_TABLE_TOP = 178f
        const val OTHER_TABLE_TOP = 54f
        const val INK = 0xFF16171D.toInt()
        const val MUTED = 0xFF5D6070.toInt()
        const val PANEL = 0xFFF4F4F7.toInt()
        const val YELLOW = 0xFFFFC629.toInt()
        const val BLUE = 0xFF1F78C8.toInt()
        const val ORANGE = 0xFFC9511D.toInt()
        const val WHITE = 0xFFFFFFFF.toInt()
    }
}
