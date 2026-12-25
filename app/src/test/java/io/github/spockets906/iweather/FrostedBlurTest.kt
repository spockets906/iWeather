package io.github.spockets906.iweather

import io.github.spockets906.iweather.ui.component.gaussianBlurApproxArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrostedBlurTest {
    @Test
    fun uniformColorAndAlphaArePreservedAtEdges() {
        val w = 32
        val h = 24
        val color = 0xFF336699.toInt()
        val input = IntArray(w * h) { color }
        val output = gaussianBlurApproxArgb(input, w, h, boxRadius = 4)
        assertEquals(w * h, output.size)
        for (pixel in output) {
            assertEquals(color, pixel)
        }
    }

    @Test
    fun brightSquareSmoothsAtEdgesWithoutLosingInteriorOrOpacity() {
        val w = 60
        val h = 60
        val input = IntArray(w * h) { 0xFF000000.toInt() }
        for (y in 20 until 40) {
            for (x in 20 until 40) input[y * w + x] = 0xFFFFFFFF.toInt()
        }
        val output = gaussianBlurApproxArgb(input, w, h, boxRadius = 3)
        val center = (output[30 * w + 30] ushr 16) and 0xFF
        val edge = (output[30 * w + 20] ushr 16) and 0xFF
        val outside = (output[30 * w + 17] ushr 16) and 0xFF
        val far = (output[30 * w + 2] ushr 16) and 0xFF
        assertTrue(center > 200)
        assertTrue(center > edge && edge > outside)
        assertTrue(far <= 2)
        for (pixel in output) assertEquals(0xFF, pixel ushr 24)
    }
}
