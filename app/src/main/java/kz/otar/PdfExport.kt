package kz.otar

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

// рисуем и сохраняем PDF-отчёт, возвращаем файл
fun buildFarmReportPdf(
    context: Context,
    farmName: String,
    animals: List<Animal>,
): File {
    val doc = PdfDocument()
    val pageWidth = 595   // A4 в точках (72 dpi)
    val pageHeight = 842
    val margin = 40f

    val titlePaint = Paint().apply { textSize = 22f; isFakeBoldText = true; color = 0xFF2E2A24.toInt() }
    val h2Paint    = Paint().apply { textSize = 14f; isFakeBoldText = true; color = 0xFF3A5F46.toInt() }
    val textPaint  = Paint().apply { textSize = 11f; color = 0xFF2E2A24.toInt() }
    val grayPaint  = Paint().apply { textSize = 10f; color = 0xFF8A7E6D.toInt() }
    val linePaint  = Paint().apply { strokeWidth = 0.6f; color = 0xFFD8CFBE.toInt() }

    var pageNum = 1
    var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
    var canvas = page.canvas
    var y = margin + 10f

    fun newPageIfNeeded(extra: Float) {
        if (y + extra > pageHeight - margin) {
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            y = margin + 10f
        }
    }

    // шапка
    canvas.drawText("Otar — отчёт по хозяйству", margin, y, titlePaint)
    y += 26f
    canvas.drawText("Хозяйство: $farmName", margin, y, textPaint); y += 16f
    canvas.drawText("Дата формирования: ${today()}", margin, y, grayPaint); y += 10f
    canvas.drawLine(margin, y, pageWidth - margin, y, linePaint); y += 20f

    // сводка
    canvas.drawText("Сводка", margin, y, h2Paint); y += 18f
    canvas.drawText("Всего голов: ${animals.size}", margin, y, textPaint); y += 15f
    val byStatus = HEALTH_STATUSES.associate { st ->
        st.label to animals.count { it.healthStatus == st.key }
    }
    byStatus.forEach { (label, count) ->
        canvas.drawText("• $label: $count", margin + 10f, y, textPaint); y += 14f
    }
    val bySpecies = animals.groupingBy { it.species }.eachCount()
    y += 4f
    bySpecies.forEach { (sp, count) ->
        canvas.drawText("• ${speciesLabel(sp)}: $count", margin + 10f, y, textPaint); y += 14f
    }
    y += 10f
    canvas.drawLine(margin, y, pageWidth - margin, y, linePaint); y += 20f

    // таблица животных
    canvas.drawText("Список животных", margin, y, h2Paint); y += 18f
    // заголовки колонок
    canvas.drawText("Кличка/№", margin, y, grayPaint)
    canvas.drawText("Вид", margin + 150f, y, grayPaint)
    canvas.drawText("Пол", margin + 240f, y, grayPaint)
    canvas.drawText("Порода", margin + 300f, y, grayPaint)
    canvas.drawText("Статус", margin + 410f, y, grayPaint)
    y += 6f
    canvas.drawLine(margin, y, pageWidth - margin, y, linePaint); y += 14f

    animals.forEach { a ->
        newPageIfNeeded(16f)
        canvas.drawText(a.name.take(20), margin, y, textPaint)
        canvas.drawText(speciesLabel(a.species).substringAfter(" "), margin + 150f, y, textPaint)
        canvas.drawText(if (a.sex == "male") "самец" else "самка", margin + 240f, y, textPaint)
        canvas.drawText((a.breed ?: "—").take(16), margin + 300f, y, textPaint)
        canvas.drawText(statusOf(a.healthStatus).label, margin + 410f, y, textPaint)
        y += 16f
    }

    // подвал
    newPageIfNeeded(40f)
    y += 10f
    canvas.drawLine(margin, y, pageWidth - margin, y, linePaint); y += 16f
    canvas.drawText("Сформировано в приложении Otar · otar.kz", margin, y, grayPaint)

    doc.finishPage(page)

    // сохраняем в кэш
    val file = File(context.cacheDir, "otar_otchet_${System.currentTimeMillis()}.pdf")
    doc.writeTo(FileOutputStream(file))
    doc.close()
    return file
}

// открыть системное «Поделиться» для PDF
fun sharePdf(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(
        context, "${context.packageName}.fileprovider", file
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Отчёт Otar"))
}