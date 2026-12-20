package com.cineviewfinder.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cineviewfinder.app.data.local.entity.ShotMetadata
import com.cineviewfinder.app.domain.model.GpsFormat
import com.cineviewfinder.app.ui.theme.CineAmber
import com.cineviewfinder.app.ui.theme.CineCyan
import com.cineviewfinder.app.ui.theme.CineGreenLevel
import com.cineviewfinder.app.util.location.GpsFormatter
import com.cineviewfinder.app.util.sensor.LightAndExposureMeter
import kotlin.math.abs

/**
 * Grille des tiers cinéma avec réticule central discret.
 */
@Composable
fun RuleOfThirdsGridOverlay(
    modifier: Modifier = Modifier,
    lineColor: Color = Color.White.copy(alpha = 0.42f)
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val stroke = 1.dp.toPx()
        val thirdW = size.width / 3f
        val thirdH = size.height / 3f

        // Lignes verticales
        drawLine(lineColor, Offset(thirdW, 0f), Offset(thirdW, size.height), stroke)
        drawLine(lineColor, Offset(thirdW * 2f, 0f), Offset(thirdW * 2f, size.height), stroke)

        // Lignes horizontales
        drawLine(lineColor, Offset(0f, thirdH), Offset(size.width, thirdH), stroke)
        drawLine(lineColor, Offset(0f, thirdH * 2f), Offset(size.width, thirdH * 2f), stroke)

        // Réticule central minimaliste
        val cx = size.width / 2f
        val cy = size.height / 2f
        val crossSize = 8.dp.toPx()
        drawLine(lineColor, Offset(cx - crossSize, cy), Offset(cx + crossSize, cy), stroke)
        drawLine(lineColor, Offset(cx, cy - crossSize), Offset(cx, cy + crossSize), stroke)
    }
}

/**
 * Masque de cadre (frameline) simulant une focale plus longue (ex. 35mm, 50mm, 85mm)
 * par recadrage proportionnel par rapport à la focale équivalente 35mm native du capteur.
 */
@Composable
fun SimulatedFocalFramelineOverlay(
    cropRatio: Float?,
    focalLabel: String,
    modifier: Modifier = Modifier
) {
    if (cropRatio == null) return

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val frameW = size.width * cropRatio
            val frameH = size.height * cropRatio
            val left = (size.width - frameW) / 2f
            val top = (size.height - frameH) / 2f
            val maskColor = Color.Black.copy(alpha = 0.52f)

            // Bandes d'assombrissement hors-champ (lettres / piliers)
            drawRect(maskColor, Offset.Zero, Size(size.width, top))
            drawRect(maskColor, Offset(0f, top + frameH), Size(size.width, size.height - (top + frameH)))
            drawRect(maskColor, Offset(0f, top), Size(left, frameH))
            drawRect(maskColor, Offset(left + frameW, top), Size(size.width - (left + frameW), frameH))

            // Bordure fine du cadre simulé
            drawRect(
                color = CineAmber.copy(alpha = 0.9f),
                topLeft = Offset(left, top),
                size = Size(frameW, frameH),
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Coins techniques renforcés
            val corner = 14.dp.toPx()
            val cornerStroke = 2.5.dp.toPx()
            // Haut-gauche
            drawLine(CineAmber, Offset(left, top), Offset(left + corner, top), cornerStroke)
            drawLine(CineAmber, Offset(left, top), Offset(left, top + corner), cornerStroke)
            // Haut-droit
            drawLine(CineAmber, Offset(left + frameW - corner, top), Offset(left + frameW, top), cornerStroke)
            drawLine(CineAmber, Offset(left + frameW, top), Offset(left + frameW, top + corner), cornerStroke)
            // Bas-gauche
            drawLine(CineAmber, Offset(left, top + frameH), Offset(left + corner, top + frameH), cornerStroke)
            drawLine(CineAmber, Offset(left, top + frameH - corner), Offset(left, top + frameH), cornerStroke)
            // Bas-droit
            drawLine(CineAmber, Offset(left + frameW - corner, top + frameH), Offset(left + frameW, top + frameH), cornerStroke)
            drawLine(CineAmber, Offset(left + frameW, top + frameH - corner), Offset(left + frameW, top + frameH), cornerStroke)
        }

        Text(
            text = "CADRE $focalLabel",
            color = CineAmber,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

/**
 * Niveau à bulle électronique (horizon artificiel) pour le roulis (Roll) et l'inclinaison (Pitch).
 * Passe au vert lorsqu'il est parfaitement de niveau (|roll| <= 1.2°).
 */
@Composable
fun HorizonBubbleLevel(
    rollDegrees: Float,
    pitchDegrees: Float,
    modifier: Modifier = Modifier
) {
    val isLevel = abs(rollDegrees) <= 1.2f
    val activeColor = if (isLevel) CineGreenLevel else Color.White.copy(alpha = 0.85f)

    Canvas(modifier = modifier.size(width = 136.dp, height = 44.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val stroke = 2.dp.toPx()

        // Repères fixes extérieurs (horizon de référence)
        drawLine(
            color = Color.White.copy(alpha = 0.45f),
            start = Offset(cx - 56.dp.toPx(), cy),
            end = Offset(cx - 38.dp.toPx(), cy),
            strokeWidth = stroke
        )
        drawLine(
            color = Color.White.copy(alpha = 0.45f),
            start = Offset(cx + 38.dp.toPx(), cy),
            end = Offset(cx + 56.dp.toPx(), cy),
            strokeWidth = stroke
        )

        // Barre d'horizon dynamique inclinée selon le roulis et décalée selon le pitch
        val clampedPitchOffset = (pitchDegrees.coerceIn(-30f, 30f) / 30f) * 10.dp.toPx()
        rotate(degrees = -rollDegrees.coerceIn(-45f, 45f), pivot = Offset(cx, cy)) {
            drawLine(
                color = activeColor,
                start = Offset(cx - 32.dp.toPx(), cy + clampedPitchOffset),
                end = Offset(cx - 8.dp.toPx(), cy + clampedPitchOffset),
                strokeWidth = stroke
            )
            drawLine(
                color = activeColor,
                start = Offset(cx + 8.dp.toPx(), cy + clampedPitchOffset),
                end = Offset(cx + 32.dp.toPx(), cy + clampedPitchOffset),
                strokeWidth = stroke
            )
            drawCircle(
                color = activeColor,
                radius = 3.5.dp.toPx(),
                center = Offset(cx, cy + clampedPitchOffset)
            )
        }
    }
}

/**
 * Badge HUD compact utilisé sur le viseur en direct et sur l'éditeur de plan (mode viseur).
 */
@Composable
fun TelemetryChip(
    label: String,
    value: String,
    accentColor: Color = Color.White,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.58f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.65f),
            style = MaterialTheme.typography.labelSmall
        )
        Text(
            text = value,
            color = accentColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Superposition HUD complète affichée sur une photo enregistrée (ShotDetailScreen).
 */
@Composable
fun ShotMetadataHudOverlay(
    metadata: ShotMetadata,
    sceneNumber: String,
    shotNumber: String,
    gpsFormat: GpsFormat,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(10.dp)
    ) {
        // Bandeau haut : Scène/Plan + Optique + Lumière
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TelemetryChip(
                label = "SC $sceneNumber",
                value = "PLAN $shotNumber",
                accentColor = CineAmber
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val focalStr = metadata.simulatedFocalMm?.let { "${it}mm*" }
                    ?: metadata.focalLength35mmEq?.let { "${it.toInt()}mm eq" }
                    ?: metadata.focalLengthMm?.let { String.format("%.1fmm", it) }
                    ?: "--"
                TelemetryChip(label = "FOC", value = focalStr)
                val evStr = metadata.ev100?.let { String.format("%.1f", it) } ?: "--"
                TelemetryChip(label = "EV", value = evStr, accentColor = CineCyan)
            }
        }

        // Bandeau bas : Inclinaison + Expo + GPS
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val tilt = metadata.pitchDegrees?.let { String.format("%+.1f°", it) } ?: "--"
                val roll = metadata.rollDegrees?.let { String.format("%+.1f°", it) } ?: "--"
                val az = metadata.azimuthDegrees?.let { "${it.toInt()}°" } ?: "--"
                TelemetryChip(label = "TILT/ROLL/CAP", value = "$tilt  $roll  $az")

                val expo = buildString {
                    append("ISO ${metadata.iso ?: "--"}")
                    append("  ${LightAndExposureMeter.formatShutterSpeed(metadata.shutterSpeedNs)}")
                    metadata.aperture?.let { append(String.format("  f/%.1f", it)) }
                }
                TelemetryChip(label = "EXP", value = expo)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TelemetryChip(
                    label = "LUX",
                    value = metadata.lux?.let { "${it.toInt()} lx" } ?: "N/A"
                )
                TelemetryChip(
                    label = "GPS",
                    value = GpsFormatter.formatCoordinates(metadata.latitude, metadata.longitude, gpsFormat)
                )
            }
        }
    }
}
