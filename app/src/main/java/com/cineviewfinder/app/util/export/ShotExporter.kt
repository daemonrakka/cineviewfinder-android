package com.cineviewfinder.app.util.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.cineviewfinder.app.data.local.entity.ProjectEntity
import com.cineviewfinder.app.data.local.entity.ShotEntity
import com.cineviewfinder.app.domain.model.CameraMovement
import com.cineviewfinder.app.domain.model.GpsFormat
import com.cineviewfinder.app.domain.model.ShotSize
import com.cineviewfinder.app.util.location.GpsFormatter
import com.cineviewfinder.app.util.sensor.LightAndExposureMeter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Exporte un plan individuel avec bandeau technique type "slate cinéma" incrusté,
 * ou génère un PDF complet du storyboard prêt à être partagé avec la production.
 */
object ShotExporter {

    suspend fun exportShotWithSlate(
        context: Context,
        projectTitle: String,
        shot: ShotEntity,
        gpsFormat: GpsFormat
    ): File? = withContext(Dispatchers.IO) {
        val original = BitmapFactory.decodeFile(shot.imagePath) ?: return@withContext null
        val slateHeight = (original.height * 0.14f).toInt().coerceIn(120, 260)
        val output = Bitmap.createBitmap(
            original.width,
            original.height + slateHeight,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(output)
        canvas.drawBitmap(original, 0f, 0f, null)

        // Bandeau "Slate" sombre en bas de la photo
        val bgPaint = Paint().apply { color = Color.parseColor("#111318") }
        canvas.drawRect(0f, original.height.toFloat(), output.width.toFloat(), output.height.toFloat(), bgPaint)

        val accentPaint = Paint().apply {
            color = Color.parseColor("#F59E0B")
            strokeWidth = 4f
        }
        canvas.drawLine(0f, original.height.toFloat(), output.width.toFloat(), original.height.toFloat(), accentPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = slateHeight * 0.28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = slateHeight * 0.20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }

        val pad = slateHeight * 0.16f
        val sizeCode = ShotSize.fromNameOrDefault(shot.annotation.shotSize).code
        val moveLabel = CameraMovement.fromNameOrDefault(shot.annotation.cameraMovement).label
        val line1 = "$projectTitle  |  SC ${shot.annotation.sceneNumber}  PLAN ${shot.annotation.shotNumber}  [$sizeCode • $moveLabel]"

        val meta = shot.metadata
        val focalText = meta.simulatedFocalMm?.let { "${it}mm (sim)" }
            ?: meta.focalLength35mmEq?.let { "${it.toInt()}mm eq" }
            ?: meta.focalLengthMm?.let { String.format("%.1fmm", it) }
            ?: "--mm"
        val evText = meta.ev100?.let { String.format("EV %.1f", it) } ?: "EV --"
        val luxText = meta.lux?.let { "${it.toInt()} lx" } ?: "Lux N/A"
        val tiltText = meta.pitchDegrees?.let { String.format("TILT %+.1f°", it) } ?: "TILT --"
        val gpsText = GpsFormatter.formatCoordinates(meta.latitude, meta.longitude, gpsFormat)
        val line2 = "$focalText  |  $evText ($luxText)  |  ISO ${meta.iso ?: "--"}  ${LightAndExposureMeter.formatShutterSpeed(meta.shutterSpeedNs)}  |  $tiltText  |  $gpsText"

        canvas.drawText(line1, pad, original.height + slateHeight * 0.42f, titlePaint)
        canvas.drawText(line2, pad, original.height + slateHeight * 0.78f, metaPaint)

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val exportFile = File(exportDir, "SLATE_SC${shot.annotation.sceneNumber}_P${shot.annotation.shotNumber}.jpg")
        FileOutputStream(exportFile).use { fos ->
            output.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        }
        original.recycle()
        output.recycle()
        exportFile
    }

    suspend fun exportStoryboardPdf(
        context: Context,
        project: ProjectEntity,
        shots: List<ShotEntity>,
        gpsFormat: GpsFormat
    ): File? = withContext(Dispatchers.IO) {
        if (shots.isEmpty()) return@withContext null
        val pdf = PdfDocument()
        val pageWidth = 842  // A4 paysage (points)
        val pageHeight = 595
        val shotsPerPage = 2

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 10f
        }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        val chunks = shots.chunked(shotsPerPage)
        chunks.forEachIndexed { pageIndex, pageShots ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            canvas.drawText(
                "STORYBOARD : ${project.title}  —  Page ${pageIndex + 1}/${chunks.size}",
                36f,
                36f,
                headerPaint
            )

            pageShots.forEachIndexed { idx, shot ->
                val top = 60f + idx * 255f
                val imgRect = Rect(36, top.toInt(), 386, (top + 220).toInt())
                val bmp = BitmapFactory.decodeFile(shot.imagePath)
                if (bmp != null) {
                    canvas.drawBitmap(bmp, null, imgRect, null)
                    bmp.recycle()
                }
                canvas.drawRect(imgRect, borderPaint)

                val textX = 404f
                val size = ShotSize.fromNameOrDefault(shot.annotation.shotSize)
                val move = CameraMovement.fromNameOrDefault(shot.annotation.cameraMovement)
                canvas.drawText(
                    "SC ${shot.annotation.sceneNumber} — PLAN ${shot.annotation.shotNumber}  [${size.code} • ${move.label}]",
                    textX,
                    top + 20f,
                    labelPaint
                )

                val meta = shot.metadata
                val focalStr = meta.focalLength35mmEq?.let { "${it.toInt()}mm eq" } ?: "--"
                val evStr = meta.ev100?.let { String.format("EV %.1f", it) } ?: "EV --"
                val tiltStr = meta.pitchDegrees?.let { String.format("%+.1f°", it) } ?: "--"
                val gpsStr = GpsFormatter.formatCoordinates(meta.latitude, meta.longitude, gpsFormat)

                canvas.drawText("Optique : $focalStr  |  Lumière : $evStr  |  Tilt : $tiltStr", textX, top + 44f, bodyPaint)
                canvas.drawText("GPS : $gpsStr", textX, top + 62f, bodyPaint)
                if (shot.annotation.directorNotes.isNotBlank()) {
                    canvas.drawText("Réalisation : ${shot.annotation.directorNotes.take(90)}", textX, top + 90f, bodyPaint)
                }
                if (shot.annotation.lightingNotes.isNotBlank()) {
                    canvas.drawText("Éclairage : ${shot.annotation.lightingNotes.take(90)}", textX, top + 114f, bodyPaint)
                }
                if (shot.annotation.audioNotes.isNotBlank()) {
                    canvas.drawText("Audio : ${shot.annotation.audioNotes.take(90)}", textX, top + 138f, bodyPaint)
                }
            }
            pdf.finishPage(page)
        }

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = project.title.replace(Regex("[^A-Za-z0-9_-]"), "_").take(32)
        val pdfFile = File(exportDir, "Storyboard_${safeName}.pdf")
        FileOutputStream(pdfFile).use { fos -> pdf.writeTo(fos) }
        pdf.close()
        pdfFile
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
