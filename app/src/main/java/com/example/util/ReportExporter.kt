package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.LocalExpeditionLogEntity
import com.example.data.model.WildlifeSpeciesEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExporter {

    private fun csvEscape(value: String): String {
        val cleaned = value.replace("\r\n", " ").replace("\n", " ")
        return if (cleaned.contains(',') || cleaned.contains('"')) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }

    fun exportExpeditionsToCsv(
        context: Context,
        logs: List<LocalExpeditionLogEntity>,
        speciesCatalog: List<WildlifeSpeciesEntity>
    ): File {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val file = File(dir, "faunafield_report_$stamp.csv")
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

        val sb = StringBuilder()
        sb.appendLine("RecordType,SpeciesName,ScientificName,Category,IUCNStatus,Location,Latitude,Longitude,HasPhoto,HasVoiceMemo,VoiceDurationSec,SyncStatus,CapturedAt,Notes")
        if (logs.isNotEmpty()) {
            logs.forEach { log ->
                sb.appendLine(
                    listOf(
                        "ExpeditionLog",
                        csvEscape(log.speciesName),
                        csvEscape(log.scientificName),
                        csvEscape(log.category),
                        csvEscape(log.conservationStatus),
                        csvEscape(log.locationName),
                        String.format(Locale.US, "%.5f", log.latitude),
                        String.format(Locale.US, "%.5f", log.longitude),
                        log.hasPhoto.toString(),
                        log.hasVoiceMemo.toString(),
                        log.voiceDurationSec.toString(),
                        csvEscape(log.syncStatus),
                        csvEscape(dateFmt.format(Date(log.capturedAtMillis))),
                        csvEscape(log.notes)
                    ).joinToString(",")
                )
            }
        } else {
            // If user hasn't logged field sightings yet, export the offline encyclopedia guide catalog
            speciesCatalog.forEach { sp ->
                sb.appendLine(
                    listOf(
                        "FieldGuideEntry",
                        csvEscape(sp.commonName),
                        csvEscape(sp.scientificName),
                        csvEscape(sp.category),
                        csvEscape(sp.conservationStatus),
                        csvEscape(sp.region),
                        String.format(Locale.US, "%.4f", sp.latitude),
                        String.format(Locale.US, "%.4f", sp.longitude),
                        "false",
                        "false",
                        "0",
                        "OFFLINE_GUIDE",
                        "",
                        csvEscape("Habitat: ${sp.habitat} | Diet: ${sp.diet} | Lifespan: ${sp.lifespan}")
                    ).joinToString(",")
                )
            }
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun exportExpeditionsToPdf(
        context: Context,
        researcherName: String,
        logs: List<LocalExpeditionLogEntity>,
        speciesCatalog: List<WildlifeSpeciesEntity>
    ): File {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val file = File(dir, "faunafield_field_report_$stamp.pdf")
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f

        val headerBgPaint = Paint().apply { color = Color.rgb(27, 67, 50) }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.rgb(205, 232, 213)
            textSize = 11f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.rgb(27, 67, 50)
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(32, 38, 34)
            textSize = 10.5f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.rgb(95, 106, 98)
            textSize = 9.5f
            isAntiAlias = true
        }
        val dividerPaint = Paint().apply {
            color = Color.rgb(213, 206, 190)
            strokeWidth = 1f
        }

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas

        // Banner header
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, headerBgPaint)
        canvas.drawText("FaunaField — Wildlife Expedition Research Report", margin, 44f, titlePaint)
        canvas.drawText(
            "Researcher: $researcherName   |   Generated: ${dateFmt.format(Date())}   |   Logs: ${logs.size}",
            margin,
            70f,
            subtitlePaint
        )

        var y = 128f

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > pageHeight - 48f) {
                pdf.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                y = 48f
            }
        }

        if (logs.isNotEmpty()) {
            canvas.drawText("Geo-Tagged Expedition Logs (${logs.size})", margin, y, sectionPaint)
            y += 22f
            logs.forEach { log ->
                ensureSpace(92f)
                canvas.drawText("${log.speciesName} (${log.scientificName.ifBlank { log.category }})", margin, y, sectionPaint.apply { textSize = 12f })
                y += 16f
                canvas.drawText(
                    "Status: ${log.conservationStatus}  |  GPS: ${String.format(Locale.US, "%.4f, %.4f", log.latitude, log.longitude)}  |  ${log.locationName}",
                    margin,
                    y,
                    mutedPaint
                )
                y += 14f
                canvas.drawText(
                    "Captured: ${dateFmt.format(Date(log.capturedAtMillis))}  |  Photo: ${if (log.hasPhoto) "Yes" else "No"}  |  Voice Memo: ${if (log.hasVoiceMemo) "${log.voiceDurationSec}s" else "No"}  |  Sync: ${log.syncStatus}",
                    margin,
                    y,
                    mutedPaint
                )
                y += 15f
                val noteSnippet = log.notes.ifBlank { "No additional notes recorded." }.take(180)
                canvas.drawText("Notes: $noteSnippet", margin, y, bodyPaint)
                y += 14f
                canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
                y += 18f
            }
        } else {
            canvas.drawText("Offline Wildlife Field Guide Summary (${speciesCatalog.size} Species)", margin, y, sectionPaint)
            y += 22f
            speciesCatalog.take(12).forEach { sp ->
                ensureSpace(64f)
                canvas.drawText("${sp.commonName} — ${sp.scientificName} [${sp.conservationStatus}]", margin, y, sectionPaint.apply { textSize = 11.5f })
                y += 15f
                canvas.drawText("Habitat: ${sp.habitat.take(92)}", margin, y, bodyPaint)
                y += 14f
                canvas.drawText("Diet: ${sp.diet.take(92)} | Lifespan: ${sp.lifespan}", margin, y, mutedPaint)
                y += 12f
                canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
                y += 16f
            }
        }

        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun exportTrackToGpx(
        context: Context,
        track: com.example.data.model.ExpeditionTrackEntity,
        points: List<com.example.data.model.TrackBreadcrumbPoint>,
        sightings: List<LocalExpeditionLogEntity>
    ): File {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(track.startedAtMillis))
        val slug = track.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(24).ifBlank { "transect" }
        val file = File(dir, "faunafield_${slug}_$stamp.gpx")
        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)

        fun xmlEscape(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<gpx version="1.1" creator="FaunaField Android" xmlns="http://www.topografix.com/GPX/1/1">""")
        sb.appendLine("  <metadata>")
        sb.appendLine("    <name>${xmlEscape(track.name)}</name>")
        sb.appendLine("    <time>${isoFmt.format(Date(track.startedAtMillis))}</time>")
        sb.appendLine("  </metadata>")

        // Include geo-tagged wildlife sightings as GPX waypoints
        sightings.filter { it.latitude != 0.0 || it.longitude != 0.0 }.forEach { log ->
            sb.appendLine(
                String.format(
                    Locale.US,
                    """  <wpt lat="%.6f" lon="%.6f">""",
                    log.latitude,
                    log.longitude
                )
            )
            sb.appendLine("    <name>${xmlEscape(log.speciesName)} [${xmlEscape(log.conservationStatus)}]</name>")
            sb.appendLine("    <desc>${xmlEscape(log.notes.ifBlank { log.scientificName })}</desc>")
            sb.appendLine("    <time>${isoFmt.format(Date(log.capturedAtMillis))}</time>")
            sb.appendLine("  </wpt>")
        }

        sb.appendLine("  <trk>")
        sb.appendLine("    <name>${xmlEscape(track.name)}</name>")
        sb.appendLine("    <trkseg>")
        points.forEach { pt ->
            sb.appendLine(
                String.format(
                    Locale.US,
                    """      <trkpt lat="%.6f" lon="%.6f"><ele>%.1f</ele><time>%s</time></trkpt>""",
                    pt.lat,
                    pt.lng,
                    pt.altitudeM,
                    isoFmt.format(Date(pt.timestampMillis))
                )
            )
        }
        sb.appendLine("    </trkseg>")
        sb.appendLine("  </trk>")
        sb.appendLine("</gpx>")

        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun shareExportedFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "FaunaField Wildlife Research Report")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share Research Report"))
    }
}

