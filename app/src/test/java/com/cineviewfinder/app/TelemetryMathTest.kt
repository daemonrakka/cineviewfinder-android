package com.cineviewfinder.app

import com.cineviewfinder.app.domain.model.EvSource
import com.cineviewfinder.app.domain.model.GpsFormat
import com.cineviewfinder.app.util.camera.CameraOpticsHelper
import com.cineviewfinder.app.util.location.GpsFormatter
import com.cineviewfinder.app.util.sensor.LightAndExposureMeter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TelemetryMathTest {

    @Test
    fun `sunny 16 rule produces EV100 near 15`() {
        // Sunny 16: f/16, 1/100s (10_000_000 ns), ISO 100 -> EV100 ≈ 14.64
        val ev = LightAndExposureMeter.computeEv100FromCamera(
            aperture = 16f,
            shutterSpeedNs = 10_000_000L,
            iso = 100
        )
        assertNotNull(ev)
        assertEquals(14.64f, ev!!, 0.05f)
    }

    @Test
    fun `resolveEv100 falls back to Lux when camera exposure missing`() {
        val result = LightAndExposureMeter.resolveEv100(
            aperture = null,
            shutterSpeedNs = null,
            iso = null,
            lux = 320f
        )
        assertEquals(EvSource.LUX, result.source)
        assertNotNull(result.ev100)
        // log2(320 / 2.5) = log2(128) = 7.0
        assertEquals(7.0f, result.ev100!!, 0.05f)
    }

    @Test
    fun `resolveEv100 prefers camera exposure over absent Lux sensor`() {
        val result = LightAndExposureMeter.resolveEv100(
            aperture = 2.0f,
            shutterSpeedNs = 20_000_000L, // 1/50s
            iso = 400,
            lux = null
        )
        assertEquals(EvSource.CAMERA, result.source)
        assertNotNull(result.ev100)
    }

    @Test
    fun `simulated focal crop ratio returns null when wider than native`() {
        assertNull(CameraOpticsHelper.computeFramelineCropRatio(nativeEquivalent35mm = 26f, simulatedFocalMm = 24))
        val ratio50 = CameraOpticsHelper.computeFramelineCropRatio(nativeEquivalent35mm = 25f, simulatedFocalMm = 50)
        assertNotNull(ratio50)
        assertEquals(0.5f, ratio50!!, 0.001f)
    }

    @Test
    fun `gps formatter outputs decimal and DMS`() {
        val dec = GpsFormatter.formatCoordinates(48.8566, 2.3522, GpsFormat.DECIMAL)
        assertTrue(dec.contains("48.85660") || dec.contains("48,85660"))
        val dms = GpsFormatter.formatCoordinates(48.8566, 2.3522, GpsFormat.DMS)
        assertTrue(dms.contains("48°51'") && dms.contains("N") && dms.contains("2°21'") && dms.contains("E"))
    }
}
