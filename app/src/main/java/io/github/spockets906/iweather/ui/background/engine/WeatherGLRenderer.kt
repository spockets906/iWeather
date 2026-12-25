package io.github.spockets906.iweather.ui.background.engine

import io.github.spockets906.iweather.ui.background.ScenePreviewDebug

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.util.Log
import io.github.spockets906.iweather.core.model.WeatherCondition
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

internal class WeatherGLRenderer(
    context: Context,
    initialCondition: WeatherCondition,
    initialIsDay: Boolean,
    initialCloudCoverPercent: Int?,
    initialWindSpeedKmh: Float?,
) : GLSurfaceView.Renderer {

    private val appContext = context.applicationContext

    @Volatile private var stateCondition: WeatherCondition = initialCondition
    @Volatile private var stateIsDay: Boolean = initialIsDay
    @Volatile private var stateCloudPct: Int? = initialCloudCoverPercent
    @Volatile private var stateWindKmh: Float? = initialWindSpeedKmh
    @Volatile private var statePrecipMm: Double? = null
    @Volatile private var stateHour: Float? = null
    @Volatile private var stateSunrise: Float? = null
    @Volatile private var stateSunset: Float? = null
    @Volatile private var stateTimeZone: String? = null
    @Volatile private var stateMoonPhase: Int? = null
    @Volatile private var stateLatitude: Double? = null
    @Volatile private var stateLongitude: Double? = null

    private var curElevDeg = 45f
    private var curHour = 12f
    private var nightFactor = 0f
    private var sunVisFactor = 1f
    private var sunWorldX = 0f
    private var sunWorldY = 21.888f
    private var curSunCol = floatArrayOf(0.9f, 0.9f, 0.9f)
    private var curAmbCol = floatArrayOf(0.55f, 0.7f, 1f)
    private var curFillCol = floatArrayOf(0.96f, 0.91f, 0.96f)
    private var curSunInt = 1300f
    private var curAmbInt = 0.8f
    private var curFillInt = 0f

    private var tierDay: WConfigPack.Resolved? = null
    private var tierSunset: WConfigPack.Resolved? = null
    private var tierNight: WConfigPack.Resolved? = null

    private var appliedKey = ""
    private var resolved: WConfigPack.Resolved? = null
    private var cfgReady = false

    private var surfW = 1
    private var surfH = 1
    private var proj = FloatArray(16)
    private var camPos = floatArrayOf(0f, 0f, 100f)
    private var tanHalfFovY = 0.24f

    private var programsBuilt = false
    private var pSky = 0
    private var pSprite = 0
    private var pCloud = 0
    private var pMoon = 0
    private var pBlur = 0
    private var vao = 0
    private var vbo = 0

    @Volatile private var stateBlurPx: Float = 0f

    private class PendingCrossfade(
        val condition: WeatherCondition,
        val isDay: Boolean,
        val cloudCoverPercent: Int?,
        val windSpeedKmh: Float?,
        val precipitationMm: Double?,
        val hour: Float?,
        val sunriseHour: Float?,
        val sunsetHour: Float?,
        val timeZone: String?,
        val moonPhase: Int?,
        val latitude: Double?,
        val longitude: Double?,
        val durationMs: Float,
    )

    @Volatile private var pendingCrossfade: PendingCrossfade? = null
    private var crossfadeActive = false
    private var crossfadeStartNs = 0L
    private var crossfadeDurNs = 1L

    private var fboA = 0
    private var fboB = 0
    private var fboSnap = 0
    private var fboTexA = 0
    private var fboTexB = 0
    private var fboTexSnap = 0
    private var fboW = 0
    private var fboH = 0
    private var fboReady = false

    private data class Tex(val id: Int, val w: Int, val h: Int, var usedFrame: Long)
    private val texCache = HashMap<String, Tex>()
    private var cloudAssets: Set<String>? = null
    private var frameIndex = 0L

    private val vertexData = FloatArray(MAX_VERTS * FLOATS_PER_VERT)
    private var vertexCount = 0
    private lateinit var directBuf: ByteBuffer
    private lateinit var directFloats: FloatBuffer

    private class CloudPuff(
        val dx: Float,
        val dy: Float,
        val dz: Float,
        val sizeMul: Float,
        val variant: Int,
        val speed: Float,
    )

    private class CloudLayerState(
        val name: String,
        val family: String,
        val puffs: List<CloudPuff>,
        val nodeX: Float,
        val nodeY: Float,
        val nodeZ: Float,
        val emitterX: Float,
        val color: FloatArray,
        val useLighting: Float,
        val isBlanket: Boolean,
        val offsetY: Float,
        val offsetZ: Float,
        val refW: Float,
        val rgbTint: Float,
        val alphaTint: Float,
    )

    private var cloudLayers: List<CloudLayerState> = emptyList()

    private class StarState(
        val pos: FloatArray, // x, y, sizeWorld, twinklePhase
        val col: FloatArray, // r, g, b, alpha
    )

    private var stars = StarState(FloatArray(0), FloatArray(0))
    private var brightStars = StarState(FloatArray(0), FloatArray(0))
    private class Nebula(val x: Float, val y: Float, val size: Float, val frame: Int, val angle: Float)
    private var nebulae: List<Nebula> = emptyList()

    private class RainDrop(val x: Float, val y: Float, val z: Float, val speed: Float, val len: Float, val phase: Float)
    private var rainDrops: List<RainDrop> = emptyList()
    private var snowFlakes: List<RainDrop> = emptyList()

    private var startNanos = 0L
    private var prevFrameTime = -1f
    private val precipEngine = PrecipEngine(appContext)

    private class BoltPt(val x: Float, val y: Float, val appearAt: Float, val taper: Float)
    private val boltRng = Random(0x51F7C3)
    private var boltLines: List<List<BoltPt>> = emptyList()
    private var strikeStartTime = -100f
    private var strikeMidX = 0f
    private var nextStrikeTime = -1f
    private var nextCloudFlashTime = -1f
    private var cloudFlashStart = -100f
    private var cloudFlashX = 0f
    private var cloudFlashY = 10f
    private var screenFlashPeak = 0.3f
    private var cloudLightAInt = 0f
    private var cloudLightAX = 0f
    private var cloudLightAY = 0f
    private var cloudLightBInt = 0f
    private var cloudLightBX = 0f
    private var cloudLightBY = 0f

    fun updateState(
        condition: WeatherCondition,
        isDay: Boolean,
        cloudCoverPercent: Int?,
        windSpeedKmh: Float?,
        precipitationMm: Double? = null,
    ) {
        stateCondition = condition
        stateIsDay = isDay
        stateCloudPct = cloudCoverPercent
        stateWindKmh = windSpeedKmh
        statePrecipMm = precipitationMm
    }

    fun updateTimeConfig(
        hour: Float?,
        sunriseHour: Float?,
        sunsetHour: Float?,
        timeZone: String? = null,
        moonPhase: Int? = null,
        latitude: Double? = null,
        longitude: Double? = null,
    ) {
        stateHour = hour
        stateSunrise = sunriseHour
        stateSunset = sunsetHour
        stateTimeZone = timeZone
        stateMoonPhase = moonPhase
        stateLatitude = latitude
        stateLongitude = longitude
    }

    fun setBlurRadiusPx(px: Float) {
        stateBlurPx = px.coerceIn(0f, 160f)
    }

    fun crossfadeToState(
        condition: WeatherCondition,
        isDay: Boolean,
        cloudCoverPercent: Int?,
        windSpeedKmh: Float?,
        precipitationMm: Double?,
        hour: Float?,
        sunriseHour: Float?,
        sunsetHour: Float?,
        timeZone: String?,
        moonPhase: Int?,
        latitude: Double?,
        longitude: Double?,
        durationMs: Float,
    ) {
        pendingCrossfade = PendingCrossfade(
            condition, isDay, cloudCoverPercent, windSpeedKmh, precipitationMm,
            hour, sunriseHour, sunsetHour, timeZone, moonPhase, latitude, longitude, durationMs,
        )
    }

    private fun applyPendingState(p: PendingCrossfade) {
        stateCondition = p.condition
        stateIsDay = p.isDay
        stateCloudPct = p.cloudCoverPercent
        stateWindKmh = p.windSpeedKmh
        statePrecipMm = p.precipitationMm
        stateHour = p.hour
        stateSunrise = p.sunriseHour
        stateSunset = p.sunsetHour
        stateTimeZone = p.timeZone
        stateMoonPhase = p.moonPhase
        stateLatitude = p.latitude
        stateLongitude = p.longitude
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        deleteAllGlObjects()
        pSky = buildProgram(SKY_VS, SKY_FS)
        pSprite = buildProgram(SPRITE_VS, SPRITE_FS)
        pCloud = buildProgram(CLOUD_VS, CLOUD_FS)
        pMoon = buildProgram(MOON_VS, MOON_FS)
        pBlur = buildProgram(BLUR_VS, BLUR_FS)
        programsBuilt = pSky != 0 && pSprite != 0 && pCloud != 0 && pMoon != 0

        val vaos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        vao = vaos[0]
        val vbos = IntArray(1)
        GLES30.glGenBuffers(1, vbos, 0)
        vbo = vbos[0]

        directBuf = ByteBuffer.allocateDirect(vertexData.size * 4).order(ByteOrder.nativeOrder())
        directFloats = directBuf.asFloatBuffer()

        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        precipEngine.onGlCreate()
        appliedKey = ""
        cfgReady = false
        startNanos = 0L
    }

    private fun deleteAllGlObjects() {
        precipEngine.releaseGl()
        for (t in texCache.values) GLES30.glDeleteTextures(1, intArrayOf(t.id), 0)
        texCache.clear()
        releaseBlurTargets()
        val progs = intArrayOf(pSky, pSprite, pCloud, pMoon, pBlur).filter { it != 0 }.toIntArray()
        for (p in progs) GLES30.glDeleteProgram(p)
        val vaos = listOf(vao).filter { it != 0 }.toIntArray()
        if (vaos.isNotEmpty()) GLES30.glDeleteVertexArrays(vaos.size, vaos, 0)
        val vbos = listOf(vbo).filter { it != 0 }.toIntArray()
        if (vbos.isNotEmpty()) GLES30.glDeleteBuffers(vbos.size, vbos, 0)
        pSky = 0; pSprite = 0; pCloud = 0; pMoon = 0; pBlur = 0
        vao = 0; vbo = 0
        programsBuilt = false
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfW = max(1, width)
        surfH = max(1, height)
        GLES30.glViewport(0, 0, surfW, surfH)
        rebuildProj()
        appliedKey = ""
    }

    private fun rebuildProj() {
        val focal = resolved?.let { it.f(WConfigLayout.F_cameraFocalLength) } ?: 50f
        tanHalfFovY = 12f / max(1f, focal)
        val aspect = surfW.toFloat() / surfH.toFloat()
        val f = 1f / tanHalfFovY
        val near = 0.1f
        val far = 10000f
        java.util.Arrays.fill(proj, 0f)
        proj[0] = f / aspect
        proj[5] = f
        proj[10] = -(far + near) / (far - near)
        proj[11] = -1f
        proj[14] = -(2f * far * near) / (far - near)
    }

    override fun onDrawFrame(gl: GL10?) {
        frameIndex++
        if (startNanos == 0L) startNanos = System.nanoTime()
        val time = (System.nanoTime() - startNanos) / 1_000_000_000f
        val dt = if (prevFrameTime >= 0f) (time - prevFrameTime).coerceIn(0f, 0.08f) else 0.016f
        prevFrameTime = time

        val pc = pendingCrossfade
        if (pc != null) {
            pendingCrossfade = null
            crossfadeActive = false
            if (pBlur != 0 && ensureBlurTargets()) {
                val oldR = resolved
                if (oldR != null) {
                    // Render and blur the old scene once into the snapshot target.
                    val oldCond = stateCondition
                    val oldHour = stateHour ?: WSolar.currentLocalHour(stateTimeZone)
                    curHour = oldHour
                    curElevDeg = WSolar.solarElevation(oldHour, stateSunrise ?: 6f, stateSunset ?: 18f)
                    nightFactor = WSolar.smoothstep(-3.5f, -12f, curElevDeg)
                    sunVisFactor = WSolar.smoothstep(-3f, 4f, curElevDeg)
                    updateBlendedLighting(curElevDeg, oldHour, surfW >= surfH)
                    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboA)
                    GLES30.glViewport(0, 0, fboW, fboH)
                    GLES30.glDisable(GLES30.GL_DEPTH_TEST)
                    GLES30.glEnable(GLES30.GL_BLEND)
                    drawSceneContent(oldR, oldCond, time, dt)
                    blurPingPongFboA(stateBlurPx.coerceIn(6f, 160f))
                    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboSnap)
                    GLES30.glViewport(0, 0, fboW, fboH)
                    drawBlurQuad(fboTexA, 0f, 0f)
                    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
                    GLES30.glViewport(0, 0, surfW, surfH)

                    applyPendingState(pc)
                    crossfadeActive = true
                    crossfadeStartNs = System.nanoTime()
                    crossfadeDurNs = (pc.durationMs.coerceAtLeast(16f) * 1_000_000f).toLong()
                }
            }
            if (!crossfadeActive) applyPendingState(pc)
        }

        val cond = stateCondition
        val hour = stateHour ?: WSolar.currentLocalHour(stateTimeZone)
        val srHour = stateSunrise ?: 6f
        val ssHour = stateSunset ?: 18f
        val elevDeg = WSolar.solarElevation(hour, srHour, ssHour)
        curHour = hour
        curElevDeg = elevDeg
        nightFactor = WSolar.smoothstep(-3.5f, -12f, elevDeg)
        sunVisFactor = WSolar.smoothstep(-3f, 4f, elevDeg)

        val wind = (stateWindKmh ?: 0f).coerceIn(0f, 8f)
        val land = surfW >= surfH
        val dayTier = elevDeg > -2f
        val key = "$cond|$dayTier|$wind|${if (land) 1 else 0}|$cfgReady|${ScenePreviewDebug.tagOverride.value}"
        if (key != appliedKey) {
            applyConfig(cond, elevDeg > -1.5f, if (dayTier) 45f else -25f, wind, land)
            appliedKey = key
        }
        updateBlendedLighting(elevDeg, hour, land)
        val r = resolved ?: run {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, surfW, surfH)
            GLES30.glClearColor(0.1f, 0.3f, 0.6f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
            return
        }

        val blurPx = stateBlurPx
        val crossfadeMix: Float? = if (crossfadeActive) {
            val t = ((System.nanoTime() - crossfadeStartNs).toFloat() / crossfadeDurNs).coerceIn(0f, 1f)
            if (t >= 1f) crossfadeActive = false
            val s = t * t * (3f - 2f * t)
            s
        } else null
        val useBlurFbo = (blurPx > 0.6f || crossfadeMix != null) && pBlur != 0 && ensureBlurTargets()
        if (useBlurFbo) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboA)
            GLES30.glViewport(0, 0, fboW, fboH)
        } else {
            crossfadeActive = false
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, surfW, surfH)
        }

        drawSceneContent(r, cond, time, dt)
        evictUnusedTextures()
        GLES30.glBindVertexArray(0)

        if (crossfadeMix != null && useBlurFbo) {
            applyBlurAndPresent(blurPx, crossfadeMix)
        } else if (useBlurFbo) {
            applyBlurAndPresent(blurPx)
        } else {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, surfW, surfH)
        }
    }

    private fun drawSceneContent(r: WConfigPack.Resolved, cond: WeatherCondition, time: Float, dt: Float) {
        GLES30.glBindVertexArray(vao)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)

        drawSky(r)

        // Mac order: StarClouds -> Star -> StarBright -> ShootingStar -> Moon -> Sun -> Clouds -> Fringe
        val nightCfg = tierNight ?: r
        if (nightFactor > 0.005f) {
            if (nightCfg.starsEnabled && nightCfg.f(WConfigLayout.F_starCloudsOpacity) > 0.0005f) {
                drawStarClouds(nightCfg, time, nightFactor)
            }
            if (nightCfg.starsEnabled && nightCfg.f(WConfigLayout.F_starOpacity) > 0.001f) {
                drawStars(nightCfg, time, nightFactor)
                if (nightFactor > 0.7f && nightCfg.shootingStarEnabled) drawShootingStar(nightCfg, time)
            }
            if (nightFactor > 0.01f && nightCfg.starsEnabled) drawMoon(nightCfg, nightFactor)
        }
        if (sunVisFactor > 0.005f) drawSunStack(r, time, sunVisFactor)
        updateLightningState(r, time)
        drawCloudLayers(r, time)
        drawLightningGlow(r, time)
        val rainVolMul = run {
            if (!r.rainEnabled) return@run 1f
            val mm = statePrecipMm
            val v = if (mm != null && mm > 0.02) {
                // Anchors (mm/h -> multiplier): 微雨0.1->15%, 小雨1->45%, 中雨5->75%, 大雨11->100%, 暴雨16->120%
                val pts = listOf(
                    0.0 to 0.15f,
                    0.1 to 0.15f,
                    1.0 to 0.45f,
                    5.0 to 0.75f,
                    11.0 to 1.0f,
                    16.0 to 1.2f,
                )
                var out = 1.2f
                for (j in 0 until pts.size - 1) {
                    val (x0, y0) = pts[j]
                    val (x1, y1) = pts[j + 1]
                    if (mm <= x1) {
                        out = y0 + ((mm - x0) / (x1 - x0)).coerceIn(0.0, 1.0).toFloat() * (y1 - y0)
                        break
                    }
                }
                out
            } else {
                when (cond) {
                    WeatherCondition.DRIZZLE, WeatherCondition.FREEZING_DRIZZLE -> 0.15f
                    WeatherCondition.HEAVY_RAIN -> 1.2f
                    WeatherCondition.RAIN_SHOWERS -> 0.75f
                    WeatherCondition.RAIN, WeatherCondition.FREEZING_RAIN -> 0.45f
                    else -> 0.45f
                }
            }
            ((v.coerceIn(0.15f, 1.2f) * 20f + 0.5f).toInt()) / 20f
        }
        val snowVolMul = run {
            if (r.tag != 26) return@run 1f
            val mm = statePrecipMm
            val v = if (mm != null && mm > 0.02) {
                (0.5 + 0.45 * Math.pow(mm, 0.6)).toFloat().coerceIn(0.5f, 2.2f)
            } else {
                when (cond) {
                    WeatherCondition.HEAVY_SNOW -> 1.6f
                    WeatherCondition.SNOW_SHOWERS -> 0.7f
                    else -> 1f
                }
            }
            (v * 20f).toInt() / 20f
        }
        precipEngine.render(r, time, dt, proj, camPos, surfW, surfH, rainVolMul, snowVolMul, (stateWindKmh ?: 0f).coerceAtLeast(0f))
        drawLightningBolts(r, time)
        drawScreenFlash(r, time)
        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
    }

    private fun releaseBlurTargets() {
        val fbos = intArrayOf(fboA, fboB, fboSnap).filter { it != 0 }.toIntArray()
        if (fbos.isNotEmpty()) GLES30.glDeleteFramebuffers(fbos.size, fbos, 0)
        val texs = intArrayOf(fboTexA, fboTexB, fboTexSnap).filter { it != 0 }.toIntArray()
        if (texs.isNotEmpty()) GLES30.glDeleteTextures(texs.size, texs, 0)
        fboA = 0; fboB = 0; fboSnap = 0
        fboTexA = 0; fboTexB = 0; fboTexSnap = 0
        fboReady = false
        crossfadeActive = false
        fboW = 0; fboH = 0
    }

    private fun ensureBlurTargets(): Boolean {
        val targetW = max(1, surfW / 2)
        val targetH = max(1, surfH / 2)
        if (fboReady && fboW == targetW && fboH == targetH) return true
        releaseBlurTargets()

        fun createTarget(): Pair<Int, Int> {
            val tex = IntArray(1)
            GLES30.glGenTextures(1, tex, 0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0])
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, targetW, targetH, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
            val fbo = IntArray(1)
            GLES30.glGenFramebuffers(1, fbo, 0)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo[0])
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, tex[0], 0)
            return fbo[0] to tex[0]
        }

        val (fa, ta) = createTarget()
        val okA = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE
        val (fb, tb) = createTarget()
        val okB = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE
        val (fs, ts) = createTarget()
        val okS = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE
        fboA = fa; fboTexA = ta; fboB = fb; fboTexB = tb; fboSnap = fs; fboTexSnap = ts
        fboW = targetW; fboH = targetH
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        fboReady = okA && okB && okS
        if (!fboReady) releaseBlurTargets()
        return fboReady
    }

    private fun prepareBlurQuad() {
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glUseProgram(pBlur)
        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)

        val quad = floatArrayOf(
            -1f, -1f, 0f, 0f,
            1f, -1f, 1f, 0f,
            -1f, 1f, 0f, 1f,
            -1f, 1f, 0f, 1f,
            1f, -1f, 1f, 0f,
            1f, 1f, 1f, 1f,
        )
        directFloats.clear()
        directFloats.put(quad)
        directFloats.position(0)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, quad.size * 4, directFloats, GLES30.GL_STREAM_DRAW)
        val aPos = GLES30.glGetAttribLocation(pBlur, "aPos")
        val aUV = GLES30.glGetAttribLocation(pBlur, "aUV")
        GLES30.glEnableVertexAttribArray(aPos)
        GLES30.glVertexAttribPointer(aPos, 2, GLES30.GL_FLOAT, false, 16, 0)
        GLES30.glEnableVertexAttribArray(aUV)
        GLES30.glVertexAttribPointer(aUV, 2, GLES30.GL_FLOAT, false, 16, 8)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(pBlur, "uTex"), 0)
    }

    private fun drawBlurQuad(srcTex: Int, stepX: Float, stepY: Float) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, srcTex)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pBlur, "uStepX"), stepX)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pBlur, "uStepY"), stepY)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
    }

    // Runs separable ping-pong passes on FBO A/B, leaving the blurred result in FBO A bound.
    private fun blurPingPongFboA(blurPx: Float) {
        prepareBlurQuad()
        val blurFbo = blurPx * 0.5f
        val perPass = (blurFbo / 3f).coerceIn(0.3f, 7.5f)
        for (i in 0 until 3) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboB)
            GLES30.glViewport(0, 0, fboW, fboH)
            drawBlurQuad(fboTexA, perPass / fboW, 0f)

            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboA)
            drawBlurQuad(fboTexB, 0f, perPass / fboH)
        }
    }

    private fun applyBlurAndPresent(blurPx: Float, snapshotMix: Float? = null) {
        blurPingPongFboA(blurPx)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, surfW, surfH)
        if (snapshotMix != null) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fboTexSnap)
            GLES30.glUniform1i(GLES30.glGetUniformLocation(pBlur, "uSnapTex"), 1)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(pBlur, "uMix"), snapshotMix)
        }
        drawBlurQuad(fboTexA, 0f, 0f)

        if (snapshotMix != null) {
            GLES30.glUniform1f(GLES30.glGetUniformLocation(pBlur, "uMix"), 0f)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        }
        GLES30.glDisableVertexAttribArray(GLES30.glGetAttribLocation(pBlur, "aPos"))
        GLES30.glDisableVertexAttribArray(GLES30.glGetAttribLocation(pBlur, "aUV"))
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBindVertexArray(0)
    }

    private fun applyConfig(cond: WeatherCondition, isDay: Boolean, elev: Float, wind: Float, landscape: Boolean) {
        try {
            val pack = WConfigPack.get(appContext)
            val tag = ScenePreviewDebug.tagOverride.value ?: weatherConditionToAppleTag(cond, isDay)
            val res = pack.resolve(tag, elev, wind, landscape = landscape, cloudKind = 0)
            tierDay = runCatching { pack.resolve(tag, 45f, wind, landscape, 0) }.getOrNull() ?: res
            tierSunset = runCatching { pack.resolve(tag, 3f, wind, landscape, 0) }.getOrNull() ?: res
            tierNight = runCatching { pack.resolve(tag, -25f, wind, landscape, 0) }.getOrNull() ?: res
            resolved = res
            camPos = floatArrayOf(
                res.f(WConfigLayout.F_cameraPosition),
                res.f(WConfigLayout.F_cameraPosition + 1),
                res.f(WConfigLayout.F_cameraPosition + 2),
            )
            rebuildProj()
            buildCloudStates(res)
            buildStars(res)
            buildPrecip(res)
            cfgReady = true
            nextStrikeTime = -1f
            nextCloudFlashTime = -1f
            strikeStartTime = -100f
            cloudFlashStart = -100f
            boltLines = emptyList()
            cloudLightAInt = 0f
            cloudLightBInt = 0f
            Log.i("WeatherGL", "Resolved tag=$tag elev=$elev landscape=$landscape clouds=${cloudLayers.map { it.family + ':' + it.puffs.size }}")
        } catch (t: Throwable) {
            Log.e("WeatherGL", "Failed to resolve config for $cond day=$isDay", t)
        }
    }

    // ---------------- Sky ----------------

    private fun mix3(a: FloatArray, b: FloatArray, t: Float): FloatArray =
        floatArrayOf(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t)

    private fun updateBlendedLighting(elev: Float, hour: Float, land: Boolean) {
        val d = tierDay ?: resolved ?: return
        val s = tierSunset ?: d
        val n = tierNight ?: s
        val from = if (elev <= 3f) n else s
        val to = if (elev <= 3f) s else d
        val t = if (elev <= 3f) ((elev + 25f) / 28f).coerceIn(0f, 1f) else ((elev - 3f) / 42f).coerceIn(0f, 1f)

        fun col3(r: WConfigPack.Resolved, idx: Int) =
            floatArrayOf(r.f(idx), r.f(idx + 1), r.f(idx + 2))
        curSunCol = mix3(col3(from, WConfigLayout.F_lightSunColor), col3(to, WConfigLayout.F_lightSunColor), t)
        curAmbCol = mix3(col3(from, WConfigLayout.F_lightAmbientColor), col3(to, WConfigLayout.F_lightAmbientColor), t)
        curFillCol = mix3(col3(from, WConfigLayout.F_lightFillColor), col3(to, WConfigLayout.F_lightFillColor), t)
        curSunInt = from.f(WConfigLayout.F_sunLightIntensity).let { a -> to.f(WConfigLayout.F_sunLightIntensity).let { b -> a + (b - a) * t } }
        curAmbInt = from.f(WConfigLayout.F_ambientLightIntensity).let { a -> to.f(WConfigLayout.F_ambientLightIntensity).let { b -> a + (b - a) * t } }
        curFillInt = from.f(WConfigLayout.F_fillLightIntensity).let { a -> to.f(WConfigLayout.F_fillLightIntensity).let { b -> a + (b - a) * t } }

        val sp = WSolar.sampleSunPath(hour, land)
        val sz = d.f(WConfigLayout.F_sunRayStartPosition + 2)
        val halfH0 = tanHalfFovY * (camPos[2] - sz)
        val aspect = if (proj[0] > 0.001f) proj[5] / proj[0] else surfW.toFloat() / surfH.toFloat()
        val halfW0 = halfH0 * aspect
        sunWorldX = (sp.cx - 0.5f) * 2f * halfW0
        sunWorldY = (1f - 2f * sp.cy) * 0.95f * halfH0
    }

    private fun drawSky(r: WConfigPack.Resolved) {
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glUseProgram(pSky)
        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        val arr = floatArrayOf(
            -1f, -1f, 0f, 1f,
            1f, -1f, 1f, 1f,
            -1f, 1f, 0f, 0f,
            -1f, 1f, 0f, 0f,
            1f, -1f, 1f, 1f,
            1f, 1f, 1f, 0f,
        )
        directFloats.clear()
        directFloats.put(arr)
        directFloats.position(0)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, arr.size * 4, directFloats, GLES30.GL_STREAM_DRAW)
        val aPos = GLES30.glGetAttribLocation(pSky, "aPos")
        val aUV = GLES30.glGetAttribLocation(pSky, "aUV")
        GLES30.glEnableVertexAttribArray(aPos)
        GLES30.glVertexAttribPointer(aPos, 2, GLES30.GL_FLOAT, false, 16, 0)
        GLES30.glEnableVertexAttribArray(aUV)
        GLES30.glVertexAttribPointer(aUV, 2, GLES30.GL_FLOAT, false, 16, 8)
        val g = WSolar.skyGradient(appContext, stateCondition, curElevDeg, curHour >= 12f)
        val top = if (g != null) floatArrayOf(g[0], g[1], g[2]) else r.gradTop
        val mid = if (g != null) floatArrayOf(g[3], g[4], g[5]) else r.gradMid
        val bot = if (g != null) floatArrayOf(g[6], g[7], g[8]) else r.gradBottom
        val mp = if (g != null) g[9] else r.midPoint
        GLES30.glUniform3f(GLES30.glGetUniformLocation(pSky, "uTop"), top[0], top[1], top[2])
        GLES30.glUniform3f(GLES30.glGetUniformLocation(pSky, "uMid"), mid[0], mid[1], mid[2])
        GLES30.glUniform3f(GLES30.glGetUniformLocation(pSky, "uBot"), bot[0], bot[1], bot[2])
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pSky, "uMidPoint"), mp)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
        GLES30.glDisableVertexAttribArray(aPos)
        GLES30.glDisableVertexAttribArray(aUV)
        GLES30.glEnable(GLES30.GL_BLEND)
    }

    // ---------------- Sprite batching ----------------

    private fun beginBatch() { vertexCount = 0 }

    private fun pushVert(x: Float, y: Float, z: Float, u: Float, v: Float, cr: Float, cg: Float, cb: Float, ca: Float) {
        if (vertexCount >= MAX_VERTS) return
        val o = vertexCount * FLOATS_PER_VERT
        vertexData[o] = x; vertexData[o + 1] = y; vertexData[o + 2] = z
        vertexData[o + 3] = u; vertexData[o + 4] = v
        vertexData[o + 5] = cr; vertexData[o + 6] = cg; vertexData[o + 7] = cb; vertexData[o + 8] = ca
        vertexCount++
    }

    private fun addQuad(
        cx: Float, cy: Float, cz: Float,
        w: Float, h: Float,
        angle: Float = 0f,
        pivotX: Float = 0.5f, pivotY: Float = 0.5f,
        u0: Float = 0f, v0: Float = 0f, u1: Float = 1f, v1: Float = 1f,
        cr: Float = 1f, cg: Float = 1f, cb: Float = 1f, ca: Float = 1f,
    ) {
        val cs = cos(angle)
        val sn = sin(angle)
        // Local coords: x in [-0.5,0.5]*w, y in [-0.5,0.5]*h; pivot shifts anchor to (cx,cy)
        val ox = (0.5f - pivotX) * w
        val oy = (0.5f - pivotY) * h
        val lx = floatArrayOf(-0.5f * w + ox, 0.5f * w + ox, 0.5f * w + ox, -0.5f * w + ox)
        val ly = floatArrayOf(0.5f * h + oy, 0.5f * h + oy, -0.5f * h + oy, -0.5f * h + oy)
        val us = floatArrayOf(u0, u1, u1, u0)
        val vs = floatArrayOf(v0, v0, v1, v1)
        val idx = intArrayOf(0, 1, 2, 0, 2, 3)
        for (k in idx) {
            val i = k
            val dx = lx[i]
            val dy = ly[i]
            val wx = cx + dx * cs - dy * sn
            val wy = cy + dx * sn + dy * cs
            pushVert(wx, wy, cz, us[i], vs[i], cr, cg, cb, ca)
        }
    }

    // chMode 0 = Apple FC607=5, FC606=1: (vColor.rgb * tex.rgb * tex.a, vColor.a * tex.a)
    // chMode 2 = Apple FC607=0, FC606=1: (vColor.rgb * tex.r * tex.a, vColor.a * tex.r * tex.a) for Fringe
    private fun flushBatch(
        tex: Tex?,
        additive: Boolean,
        chMode: Int = 0,
        glowFalloff: Boolean = false,
        glowK: Float = 5.5f,
    ) {
        if (vertexCount == 0 || !programsBuilt) return
        GLES30.glUseProgram(pSprite)
        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        directFloats.clear()
        directFloats.put(vertexData, 0, vertexCount * FLOATS_PER_VERT)
        directFloats.position(0)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertexCount * FLOATS_PER_VERT * 4, directFloats, GLES30.GL_STREAM_DRAW)
        val stride = FLOATS_PER_VERT * 4
        val aPos = GLES30.glGetAttribLocation(pSprite, "aPos")
        val aUV = GLES30.glGetAttribLocation(pSprite, "aUV")
        val aCol = GLES30.glGetAttribLocation(pSprite, "aColor")
        GLES30.glEnableVertexAttribArray(aPos)
        GLES30.glVertexAttribPointer(aPos, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(aUV)
        GLES30.glVertexAttribPointer(aUV, 2, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glEnableVertexAttribArray(aCol)
        GLES30.glVertexAttribPointer(aCol, 4, GLES30.GL_FLOAT, false, stride, 20)

        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pSprite, "uProj"), 1, false, proj, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(pSprite, "uCamPos"), 1, camPos, 0)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(pSprite, "uTex"), 0)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(pSprite, "uChMode"), chMode)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(pSprite, "uGlowFalloff"), if (glowFalloff) 1 else 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pSprite, "uGlowK"), glowK)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        if (tex != null) GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.id) else GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)

        GLES30.glEnable(GLES30.GL_BLEND)
        if (additive) {
            GLES30.glBlendFuncSeparate(GLES30.GL_ONE, GLES30.GL_ONE, GLES30.GL_ONE, GLES30.GL_ONE)
            GLES30.glColorMask(true, true, true, false)
        } else {
            GLES30.glBlendFuncSeparate(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA, GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glColorMask(true, true, true, true)
        }
        GLES30.glUniform1i(GLES30.glGetUniformLocation(pSprite, "uAdditive"), if (additive) 1 else 0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)
        GLES30.glColorMask(true, true, true, true)
        GLES30.glDisableVertexAttribArray(aPos)
        GLES30.glDisableVertexAttribArray(aUV)
        GLES30.glDisableVertexAttribArray(aCol)
        vertexCount = 0
    }

    // ---------------- Textures ----------------

    private fun loadTexture(relPath: String, mipmap: Boolean = false): Tex? {
        texCache[relPath]?.let {
            it.usedFrame = frameIndex
            return it
        }
        return try {
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPremultiplied = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bmp = appContext.assets.open(relPath).use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
            val bw = bmp.width
            val bh = bmp.height
            val ids = IntArray(1)
            GLES30.glGenTextures(1, ids, 0)
            val id = ids[0]
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(
                GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER,
                if (mipmap) GLES30.GL_LINEAR_MIPMAP_LINEAR else GLES30.GL_LINEAR,
            )
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
            if (mipmap) GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
            bmp.recycle()
            val tReal = Tex(id, bw, bh, frameIndex)
            texCache[relPath] = tReal
            tReal
        } catch (e: Exception) {
            Log.w("WeatherGL", "Texture load failed: $relPath", e)
            null
        }
    }

    private fun spriteTex(name: String): Tex? = loadTexture("weather_bg/apple/sprites/$name", mipmap = false)

    // ---------------- Clouds ----------------

    private fun availableCloudSet(): Set<String> {
        cloudAssets?.let { return it }
        val list = appContext.assets.list("weather_bg/apple/clouds") ?: emptyArray()
        val s = list.toHashSet()
        cloudAssets = s
        return s
    }

    private fun buildCloudStates(r: WConfigPack.Resolved) {
        val avail = availableCloudSet()
        val slotLayerMeta = listOf(
            // (slotIndexInResolvedClouds, layerName, enabled, colorIdx, brightIdx, velIdx, scaleIdx, offYIdx, offZIdx, useLightIdx, cntIdx, emitScaleIdx, nodePos, blanket)
            SlotMeta(0, "BBG", r.cloudBBGEnabled, WConfigLayout.F_cloudBBGColor, WConfigLayout.F_cloudBBGBrightness, WConfigLayout.F_cloudBBGVelocity, WConfigLayout.F_cloudBBGScale, WConfigLayout.F_cloudBBGOffsetY, WConfigLayout.F_cloudBBGOffsetZ, WConfigLayout.F_cloudBBGUseLighting, WConfigLayout.F_cloudBBGParticleCount, WConfigLayout.F_cloudBBGEmitterScale, floatArrayOf(0f, 20f, -100f), false),
            SlotMeta(1, "BG", r.cloudBGEnabled, WConfigLayout.F_cloudBGColor, WConfigLayout.F_cloudBGBrightness, WConfigLayout.F_cloudBGVelocity, WConfigLayout.F_cloudBGScale, WConfigLayout.F_cloudBGOffsetY, WConfigLayout.F_cloudBGOffsetZ, WConfigLayout.F_cloudBGUseLighting, WConfigLayout.F_cloudBGParticleCount, WConfigLayout.F_cloudBGEmitterScale, floatArrayOf(0f, 15f, -50f), false),
            SlotMeta(4, "Blanket", r.cloudBlanketEnabled, WConfigLayout.F_cloudBlanketColor, WConfigLayout.F_cloudBlanketBrightness, -1, -1, WConfigLayout.F_cloudBlanketOffsetY, WConfigLayout.F_cloudBlanketOffsetZ, WConfigLayout.F_cloudBlanketUseLighting, -1, -1, floatArrayOf(0f, 7.9f, -125f), true),
            SlotMeta(3, "FFG", r.cloudFFGEnabled, WConfigLayout.F_cloudFFGColor, WConfigLayout.F_cloudFFGBrightness, WConfigLayout.F_cloudFFGVelocity, WConfigLayout.F_cloudFFGScale, WConfigLayout.F_cloudFFGOffsetY, WConfigLayout.F_cloudFFGOffsetZ, WConfigLayout.F_cloudFFGUseLighting, WConfigLayout.F_cloudFFGParticleCount, WConfigLayout.F_cloudFFGEmitterScale, floatArrayOf(0f, 1.5f, 50f), false),
            SlotMeta(2, "FG", r.cloudFGEnabled, WConfigLayout.F_cloudFGColor, WConfigLayout.F_cloudFGBrightness, WConfigLayout.F_cloudFGVelocity, WConfigLayout.F_cloudFGScale, WConfigLayout.F_cloudFGOffsetY, WConfigLayout.F_cloudFGOffsetZ, WConfigLayout.F_cloudFGUseLighting, WConfigLayout.F_cloudFGParticleCount, WConfigLayout.F_cloudFGEmitterScale, floatArrayOf(0f, 10f, 0f), false),
        )
        val out = ArrayList<CloudLayerState>()
        for (m in slotLayerMeta) {
            if (!m.enabled) continue
            val slot = r.clouds.getOrNull(m.slotIdx) ?: continue
            val fam = slot.filename.substringBeforeLast(".")
            val cnt = slot.count.coerceAtLeast(1)
            val variants = ArrayList<Int>()
            for (i in 0 until cnt) {
                val p = String.format("weather_bg/apple/clouds/%s_%03d_POS.png", fam, i)
                if (p.substringAfterLast('/') in avail || avail.contains(p)) variants.add(i)
                else if ("${fam}_%03d_POS.png".format(i) in avail) variants.add(i)
            }
            if (variants.isEmpty()) continue
            val n = if (m.cntIdx >= 0) r.f(m.cntIdx).roundToInt().coerceIn(1, 24) else 2
            val scaleMin: Float
            val scaleMax: Float
            if (m.blanket) {
                val s = r.f(WConfigLayout.F_cloudBlanketScale).coerceIn(1f, 40f)
                scaleMin = s; scaleMax = s
            } else {
                scaleMin = r.f(m.scaleIdx).coerceIn(0.5f, 40f)
                scaleMax = r.f(m.scaleIdx + 1).coerceIn(scaleMin, 45f)
            }
            val velMin: Float
            val velMax: Float
            if (m.blanket) {
                velMin = r.f(WConfigLayout.F_cloudBlanketVelocity); velMax = velMin
            } else {
                velMin = r.f(m.velIdx); velMax = r.f(m.velIdx + 1)
            }
            val emitterX: Float
            val emitterY: Float
            val emitterZ: Float
            if (m.emitScaleIdx >= 0) {
                emitterX = r.f(m.emitScaleIdx)
                emitterY = r.f(m.emitScaleIdx + 1)
                emitterZ = r.f(m.emitScaleIdx + 2)
            } else {
                emitterX = 49f; emitterY = 2f; emitterZ = 6f
            }

            val refW: Float
            val refScaleMean: Float
            val rgbTint: Float
            val alphaTint: Float
            val scaleMean = (scaleMin + scaleMax) * 0.5f
            when (m.name) {
                "BBG" -> { refW = scaleMean * (60.76f / 17f); refScaleMean = scaleMean; rgbTint = 0.223f; alphaTint = 0.412f }
                "BG" -> { refW = scaleMean * (47.58f / 12.75f); refScaleMean = scaleMean; rgbTint = 0.54f; alphaTint = 1f }
                "FG" -> { refW = scaleMean * (22.67f / 7.25f); refScaleMean = scaleMean; rgbTint = 0.54f; alphaTint = 1f }
                "FFG" -> { refW = scaleMean * 3.13f; refScaleMean = scaleMean; rgbTint = 0.54f; alphaTint = 1f }
                else -> { refW = scaleMean * 4.2f; refScaleMean = scaleMean; rgbTint = 0.5f; alphaTint = 0.5f }
            }
            val count = if (m.blanket) 2 else n.coerceIn(3, 10)
            val seed = r.f(WConfigLayout.F_cloudBBGSeed + m.slotIdx).toInt() xor (m.slotIdx * 7919)
            val rng = Random(seed)
            val puffs = ArrayList<CloudPuff>(count)
            for (i in 0 until count) {
                val dx = (i + 0.5f) / count * 2f - 1f + (rng.nextFloat() - 0.5f) * (1.4f / count)
                val dy = (rng.nextFloat() - 0.5f) * max(emitterY, 1.5f) * 0.9f
                val dz = (rng.nextFloat() - 0.5f) * min(max(emitterZ, 2f), 8f) * 0.5f
                val sizeMul = 0.86f + rng.nextFloat() * 0.3f
                val variant = variants[i % variants.size]
                val speed = (velMin + (velMax - velMin) * rng.nextFloat()).coerceAtLeast(0.05f)
                puffs.add(CloudPuff(dx, dy, dz, sizeMul, variant, speed))
            }
            puffs.sortBy { it.dz }
            val color = floatArrayOf(r.f(m.colorIdx), r.f(m.colorIdx + 1), r.f(m.colorIdx + 2), r.f(m.colorIdx + 3))
            out.add(
                CloudLayerState(
                    m.name, fam, puffs,
                    m.nodePos[0], m.nodePos[1], m.nodePos[2],
                    emitterX, color, r.f(m.useLightIdx), m.blanket,
                    r.f(m.offYIdx), r.f(m.offZIdx), refW, rgbTint, alphaTint,
                )
            )
        }
        out.sortBy { it.nodeZ + it.offsetZ }
        cloudLayers = out
    }

    private data class SlotMeta(
        val slotIdx: Int, val name: String, val enabled: Boolean,
        val colorIdx: Int, val brightIdx: Int, val velIdx: Int, val scaleIdx: Int,
        val offYIdx: Int, val offZIdx: Int, val useLightIdx: Int, val cntIdx: Int, val emitScaleIdx: Int,
        val nodePos: FloatArray, val blanket: Boolean,
    )

    private fun cloudTex(fam: String, variant: Int, kind: String): Tex? {
        val rel = String.format("weather_bg/apple/clouds/%s_%03d_%s.png", fam, variant, kind)
        val avail = availableCloudSet()
        if (!avail.contains(rel.substringAfterLast('/'))) return null
        return loadTexture(rel, mipmap = false)
    }

    private fun drawCloudLayers(r: WConfigPack.Resolved, time: Float) {
        val sunCol = curSunCol
        val ambCol = curAmbCol
        val fillCol = curFillCol
        val sunInt = curSunInt * 0.00085f
        val ambInt = curAmbInt
        val fillInt = curFillInt * 0.00085f

        val halfH0 = tanHalfFovY * (camPos[2]).coerceAtLeast(10f)
        val sunLX = (sunWorldX / max(halfH0, 1f)).coerceIn(-0.95f, 0.95f)
        val sunLY = (0.5f + 0.35f * (sunWorldY / max(halfH0, 1f))).coerceIn(0.1f, 1.0f)
        val lSun = norm3(sunLX, sunLY, 0.85f)
        val lFill = norm3(-sunLX * 0.6f + 0.2f, 0.3f, 0.8f)

        GLES30.glUseProgram(pCloud)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pCloud, "uProj"), 1, false, proj, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(pCloud, "uCamPos"), 1, camPos, 0)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(pCloud, "uPosTex"), 0)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(pCloud, "uNegTex"), 1)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(pCloud, "uSunDir"), 1, lSun, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(pCloud, "uSunCol"), 1, sunCol, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(pCloud, "uAmbCol"), 1, ambCol, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(pCloud, "uFillDir"), 1, lFill, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(pCloud, "uFillCol"), 1, fillCol, 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pCloud, "uSunInt"), sunInt)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pCloud, "uAmbInt"), ambInt)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pCloud, "uFillInt"), fillInt)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pCloud, "uFlashIntA"), cloudLightAInt)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(pCloud, "uFlashPosA"), cloudLightAX, cloudLightAY, -128.4f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pCloud, "uFlashIntB"), cloudLightBInt)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(pCloud, "uFlashPosB"), cloudLightBX, cloudLightBY, -110f)

        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        val stride = FLOATS_PER_VERT * 4
        val aPos = GLES30.glGetAttribLocation(pCloud, "aPos")
        val aUV = GLES30.glGetAttribLocation(pCloud, "aUV")
        val aCol = GLES30.glGetAttribLocation(pCloud, "aColor")
        GLES30.glEnableVertexAttribArray(aPos)
        GLES30.glVertexAttribPointer(aPos, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(aUV)
        GLES30.glVertexAttribPointer(aUV, 2, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glEnableVertexAttribArray(aCol)
        GLES30.glVertexAttribPointer(aCol, 4, GLES30.GL_FLOAT, false, stride, 20)
        GLES30.glBlendFuncSeparate(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA, GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glColorMask(true, true, true, true)

        val tanHalfFov = if (proj[5] > 0.01f) 1f / proj[5] else 0.24f
        val aspect = if (proj[0] > 0.001f) proj[5] / proj[0] else surfW.toFloat() / surfH.toFloat()
        val aspectScale = (aspect / (768f / 1048f)).coerceIn(0.45f, 1.5f)
        for (layer in cloudLayers) {
            val baseZ = layer.nodeZ + layer.offsetZ
            val vr = layer.color[0] * layer.rgbTint
            val vg = layer.color[1] * layer.rgbTint
            val vb = layer.color[2] * layer.rgbTint
            val va = (layer.color[3] * layer.alphaTint).coerceIn(0f, 1f)
            for (puff in layer.puffs) {
                val z = baseZ + puff.dz
                val dist = (camPos[2] - z).coerceAtLeast(10f)
                val halfH = tanHalfFov * dist
                val halfW = halfH * aspect
                val posTex = cloudTex(layer.family, puff.variant, "POS") ?: continue
                val negTex = cloudTex(layer.family, puff.variant, "NEG") ?: continue
                var w = layer.refW * puff.sizeMul * aspectScale
                val h: Float
                val x: Float
                val cy: Float
                if (layer.isBlanket) {
                    // Blanket textures have opaque top/side borders; keep them outside the viewport.
                    w = max(w, halfW * 3.4f)
                    h = w * posTex.h.toFloat() / posTex.w.toFloat()
                    val maxShift = max(0f, w * 0.5f - halfW * 1.3f)
                    x = camPos[0] + sin(time * (0.025f / 3f) + puff.dx * 3f) * maxShift * 0.5f
                    cy = camPos[1] + halfH * 1.25f - h * 0.5f + puff.dy * 0.5f
                } else {
                    h = w * posTex.h.toFloat() / posTex.w.toFloat()
                    val spreadX = max(halfW + w * 0.45f, layer.emitterX)
                    val k = when (layer.name) {
                        "BG" -> 2.5f / 3f
                        "FG" -> 2.5f / 16f
                        "BBG" -> 2.5f / 96f
                        else -> 2.5f / 48f
                    }
                    x = wrap(puff.dx * spreadX - puff.speed * time * k, -spreadX, spreadX)
                    cy = layer.nodeY + layer.offsetY + puff.dy
                }
                beginBatch()
                addQuad(x, cy, z, w, h, 0f, 0.5f, 0.5f, 0f, 0f, 1f, 1f, vr, vg, vb, va)
                directFloats.clear()
                directFloats.put(vertexData, 0, vertexCount * FLOATS_PER_VERT)
                directFloats.position(0)
                GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertexCount * FLOATS_PER_VERT * 4, directFloats, GLES30.GL_STREAM_DRAW)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(pCloud, "uUseLighting"), layer.useLighting)
                GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, posTex.id)
                GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, negTex.id)
                GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)
                vertexCount = 0
            }
        }
        GLES30.glDisableVertexAttribArray(aPos)
        GLES30.glDisableVertexAttribArray(aUV)
        GLES30.glDisableVertexAttribArray(aCol)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    }

    private fun wrap(v: Float, lo: Float, hi: Float): Float {
        val span = hi - lo
        var m = (v - lo) % span
        if (m < 0f) m += span
        return lo + m
    }

    private fun norm3(x: Float, y: Float, z: Float): FloatArray {
        val l = kotlin.math.sqrt(x * x + y * y + z * z)
        return floatArrayOf(x / l, y / l, z / l)
    }

    // ---------------- Stars / Nebula / Shooting Star ----------------

    private fun buildStars(r: WConfigPack.Resolved) {
        val aspect = surfW.toFloat() / surfH.toFloat()
        val d = camPos[2] - (-650f)
        val halfH = tanHalfFovY * d * 1.04f
        val halfW = halfH * aspect * 1.08f
        val cx0 = camPos[0]
        val cy0 = camPos[1]
        val palette = arrayOf(
            floatArrayOf(1f, 0.98f, 0.95f),
            floatArrayOf(0.78f, 0.88f, 1f),
            floatArrayOf(1f, 0.89f, 0.76f),
        )
        fun make(count: Int, sizeMin: Float, sizeMax: Float, bright: Boolean, seed: Int): StarState {
            val rng = Random(seed)
            val pos = FloatArray(count * 4)
            val col = FloatArray(count * 4)
            for (i in 0 until count) {
                pos[i * 4] = cx0 + (rng.nextFloat() * 2f - 1f) * halfW
                pos[i * 4 + 1] = cy0 + (rng.nextFloat() * 2f - 1f) * halfH
                val sz = sizeMin + (sizeMax - sizeMin) * rng.nextFloat()
                pos[i * 4 + 2] = if (bright) sz * 3.6f else sz * 2.2f
                pos[i * 4 + 3] = rng.nextFloat() * 6.28318f
                val c = palette[rng.nextInt(palette.size)]
                col[i * 4] = c[0]
                col[i * 4 + 1] = c[1]
                col[i * 4 + 2] = c[2]
                col[i * 4 + 3] = if (bright) (0.7f + rng.nextFloat() * 0.3f) else (0.4f + rng.nextFloat() * 0.6f)
            }
            return StarState(pos, col)
        }
        val nStar = 560
        val nBright = r.f(WConfigLayout.F_starBrightParticleCount).roundToInt().coerceIn(40, 90)
        stars = make(nStar, r.f(WConfigLayout.F_starSize), r.f(WConfigLayout.F_starSize + 1), false, 101)
        brightStars = make(nBright, r.f(WConfigLayout.F_starBrightSize), r.f(WConfigLayout.F_starBrightSize + 1), true, 202)

        val nrng = Random(303)
        val nebs = ArrayList<Nebula>()
        for (i in 0 until 6) {
            nebs.add(
                Nebula(
                    cx0 + (nrng.nextFloat() * 2f - 1f) * halfW * 0.95f,
                    cy0 + (nrng.nextFloat() * 2f - 1f) * halfH * 0.9f,
                    165f + nrng.nextFloat() * 20f,
                    i % 6,
                    nrng.nextFloat() * 6.28318f,
                )
            )
        }
        nebulae = nebs
    }

    private fun drawStars(r: WConfigPack.Resolved, time: Float, alphaScale: Float = 1f) {
        val opacity = r.f(WConfigLayout.F_starOpacity).coerceIn(0f, 1f) * alphaScale
        drawStarSet(stars, opacity, r, time)
        drawStarSet(brightStars, opacity, r, time)
    }

    private fun drawStarSet(s: StarState, opacity: Float, r: WConfigPack.Resolved, time: Float) {
        val n = s.col.size / 4
        if (n == 0) return
        val tex = spriteTex("Spark.png") ?: return
        val twAmt = r.f(WConfigLayout.F_starTwinkleAmount).coerceIn(0f, 1f) * 0.45f
        val twSpeed = r.f(WConfigLayout.F_starTwinkleSpeed).coerceIn(0.1f, 4f)
        beginBatch()
        for (i in 0 until n) {
            val tw = 1f - twAmt * (0.5f - 0.5f * sin(time * twSpeed * 2.5f + s.pos[i * 4 + 3]))
            val a = (s.col[i * 4 + 3] * opacity * tw).coerceIn(0f, 1f)
            val w = s.pos[i * 4 + 2]
            addQuad(s.pos[i * 4], s.pos[i * 4 + 1], -650f, w, w, 0f, 0.5f, 0.5f, 0f, 0f, 1f, 1f, s.col[i * 4], s.col[i * 4 + 1], s.col[i * 4 + 2], a)
        }
        flushBatch(tex, additive = false, chMode = 0)
    }

    private fun drawStarClouds(r: WConfigPack.Resolved, time: Float, alphaScale: Float = 1f) {
        val tex = spriteTex("NebulaClouds_Sheet.png") ?: return
        val op = r.f(WConfigLayout.F_starCloudsOpacity) * alphaScale
        val c = 0.422f * op
        val ca = 0.158f * op
        beginBatch()
        for (nb in nebulae) {
            val u0 = (nb.frame % 3) / 3f
            val v0 = (nb.frame / 3) * 0.5f
            val driftX = sin(time * 0.02f + nb.angle) * 4f
            addQuad(nb.x + driftX, nb.y, -650f, nb.size, nb.size, nb.angle, 0.5f, 0.5f, u0, v0, u0 + 1f / 3f, v0 + 0.5f, c, c, c, ca)
        }
        flushBatch(tex, additive = false, chMode = 0)
    }

    private fun drawShootingStar(r: WConfigPack.Resolved, time: Float) {
        // Periodic bursts every ~13s, first one early (t=2.5s) so user can spot it.
        val cycle = 13.5f
        val periodIdx = kotlin.math.floor((time - 2.5f) / cycle).toInt()
        val local = time - (2.5f + periodIdx * cycle)
        val life = 0.55f
        if (local < 0f || local > life || periodIdx < 0) return
        val rng = Random(900 + periodIdx * 37)
        val u = local / life
        val d = camPos[2] - (-300f)
        val halfH = tanHalfFovY * d
        val halfW = halfH * (surfW.toFloat() / surfH.toFloat())
        val sx = (0.15f + rng.nextFloat() * 0.65f) * 2f * halfW - halfW
        val sy = (0.15f + rng.nextFloat() * 0.45f) * 2f * halfH
        val dirX = if (rng.nextBoolean()) -0.8f else 0.8f
        val dirY = -0.6f
        val travel = 260f * u
        val x = sx + dirX * travel
        val y = sy + dirY * travel
        val angle = atan2(dirY, dirX)
        val alpha = sin(u * Math.PI.toFloat()) * 0.95f
        val tex = spriteTex("ShootingStarTexture.png") ?: return
        beginBatch()
        addQuad(x, y, -300f, 36f, 1.3f, angle, 0.5f, 0.5f, 1f, 0f, 0f, 1f, 1f, 1f, 1f, alpha)
        flushBatch(tex, additive = true, chMode = 0)
    }

    // ---------------- Lightning ----------------

    private fun lsstep(a: Float, b: Float, x: Float): Float {
        val u = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return u * u * (3f - 2f * u)
    }

    private fun boltEnvelope(t: Float, r: WConfigPack.Resolved): Float {
        if (t < 0f) return 0f
        val fadeDur = r.f(WConfigLayout.F_lc_fadeAmount).let { if (it in 0.15f..2f) it * 1.3f else 0.65f }
        val d1 = (t - 0.14f) / 0.026f
        val d2 = (t - 0.30f) / 0.034f
        val env = exp(-t / 0.14f) + 0.95f * exp(-d1 * d1) + 0.7f * exp(-d2 * d2)
        return (env * (1f - lsstep(fadeDur * 0.35f, fadeDur, t))).coerceIn(0f, 1.5f)
    }

    private fun cloudFlashEnvelope(t: Float): Float {
        if (t < 0f) return 0f
        val d1 = (t - 0.12f) / 0.03f
        return ((exp(-t / 0.11f) + 0.8f * exp(-d1 * d1)) * (1f - lsstep(0.22f, 0.6f, t))).coerceIn(0f, 1.5f)
    }

    private fun subdivBolt(x0: Float, y0: Float, x1: Float, y1: Float, rough: Float, rounds: Int): List<Pair<Float, Float>> {
        var pts = listOf(x0 to y0, x1 to y1)
        var rgh = rough
        repeat(rounds) {
            val next = ArrayList<Pair<Float, Float>>(pts.size * 2)
            for (i in 0 until pts.size - 1) {
                val a = pts[i]; val b = pts[i + 1]
                val dx = b.first - a.first; val dy = b.second - a.second
                val len = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
                val nx = -dy / len; val ny = dx / len
                val off = (boltRng.nextFloat() * 2f - 1f) * rgh
                val mid = ((a.first + b.first) * 0.5f + nx * off) to ((a.second + b.second) * 0.5f + ny * off)
                next.add(a); next.add(mid)
            }
            next.add(pts.last())
            pts = next
            rgh *= 0.5f
        }
        return pts
    }

    private fun generateStrike(r: WConfigPack.Resolved, halfH: Float, halfW: Float) {
        val growDur = r.f(WConfigLayout.F_lc_growAmount).let { if (it in 0.04f..0.4f) it else 0.16f }
        val drawW = halfW * 0.68f
        val startX = camPos[0] + (boltRng.nextFloat() * 2f - 1f) * drawW
        val endX = if (startX >= camPos[0]) {
            camPos[0] - halfW * (0.2f + boltRng.nextFloat() * 0.55f)
        } else {
            camPos[0] + halfW * (0.2f + boltRng.nextFloat() * 0.55f)
        }
        val startY = camPos[1] + halfH * 0.96f
        val totalLenScale = r.f(WConfigLayout.F_lc_totalStrikeLength).let { if (it in 0.3f..1.5f) it / 0.8f else 1f }
        val endY = max(camPos[1] - halfH * 0.96f, startY - halfH * 1.92f * totalLenScale)
        val rough = r.f(WConfigLayout.F_lc_roughness).let { if (it > 0.5f) it else 10f } * (halfH / 24f)
        val mainRaw = subdivBolt(startX, startY, endX, endY, rough, 7)
        val mc = mainRaw.size
        val lines = ArrayList<List<BoltPt>>()
        lines.add(mainRaw.mapIndexed { i, p ->
            BoltPt(p.first, p.second, (i.toFloat() / (mc - 1)) * growDur, (1f - i.toFloat() / mc).coerceIn(0.08f, 1f))
        })
        val branches = r.f(WConfigLayout.F_lc_branchCount).roundToInt().coerceIn(0, 6)
        val spreadW = r.f(WConfigLayout.F_lc_branchSpread).let { if (it > 1f) it else 25f } * (halfH / 24f)
        val mainLen = sqrt((endX - startX) * (endX - startX) + (endY - startY) * (endY - startY)).coerceAtLeast(1f)
        repeat(branches) {
            val pIdx = (mc * (0.1f + boltRng.nextFloat() * 0.55f)).toInt().coerceIn(1, mc - 2)
            val sp = mainRaw[pIdx]
            val dirX = boltRng.nextFloat() * 2f - 1f
            val tx = endX + dirX * spreadW
            val ty = endY + (boltRng.nextFloat() * 2f - 1f) * spreadW * 0.25f
            val bScale = 0.5f + (boltRng.nextFloat() * 2f - 1f) * 0.25f
            val bex = sp.first + (tx - sp.first) * bScale
            val bey = sp.second + (ty - sp.second) * bScale
            val bLen = sqrt((bex - sp.first) * (bex - sp.first) + (bey - sp.second) * (bey - sp.second))
            val bRough = rough * (bLen / mainLen).coerceIn(0.15f, 1f)
            val bRaw = subdivBolt(sp.first, sp.second, bex, bey, bRough, 5)
            val bn = bRaw.size
            val boltStartS = pIdx.toFloat() / mc
            lines.add(bRaw.mapIndexed { j, p ->
                val frac = j.toFloat() / (bn - 1)
                BoltPt(p.first, p.second, boltStartS * growDur + frac * growDur * 0.55f, (1f - frac) * 0.8f + 0.05f)
            })
        }
        boltLines = lines
        strikeMidX = (startX + endX) * 0.5f
    }

    private fun updateLightningState(r: WConfigPack.Resolved, time: Float) {
        val hasBolt = r.lightningEnabled
        val hasCloud = r.lightningCloudFlashEnabled
        if (!hasBolt && !hasCloud) {
            cloudLightAInt = 0f; cloudLightBInt = 0f
            return
        }
        val dist0 = (camPos[2] - 0f).coerceAtLeast(10f)
        val halfH = tanHalfFovY * dist0
        val aspect = if (proj[0] > 0.001f) proj[5] / proj[0] else surfW.toFloat() / max(1, surfH).toFloat()
        val halfW = halfH * aspect
        val baseI = r.f(WConfigLayout.F_lc_cloudFlashBrightness).let { if (it > 1000f) it else 40000f } * 0.000045f

        if (hasBolt) {
            if (nextStrikeTime < 0f) nextStrikeTime = time + 1.0f + boltRng.nextFloat() * 1.6f
            if (time >= nextStrikeTime) {
                generateStrike(r, halfH, halfW)
                strikeStartTime = time
                nextStrikeTime = time + 3.5f + boltRng.nextFloat() * 4.5f
                val prob = r.f(WConfigLayout.F_lc_screenFlashProbability).coerceIn(0f, 1f)
                screenFlashPeak = if (boltRng.nextFloat() < prob) (0.22f + boltRng.nextFloat() * 0.12f) else 0f
            }
            val tA = time - strikeStartTime
            cloudLightAInt = if (tA in 0f..1.2f) boltEnvelope(tA, r) * baseI * 0.85f else 0f
            cloudLightAX = strikeMidX
            cloudLightAY = camPos[1] + halfH * 0.35f
        } else {
            cloudLightAInt = 0f
        }

        if (hasCloud) {
            if (nextCloudFlashTime < 0f) nextCloudFlashTime = time + 2.5f + boltRng.nextFloat() * 3f
            if (time >= nextCloudFlashTime) {
                cloudFlashStart = time
                cloudFlashX = camPos[0] + (boltRng.nextFloat() * 2f - 1f) * halfW * 0.65f
                cloudFlashY = camPos[1] + halfH * (0.1f + boltRng.nextFloat() * 0.45f)
                nextCloudFlashTime = time + 4.5f + boltRng.nextFloat() * 6f
            }
            cloudLightBInt = cloudFlashEnvelope(time - cloudFlashStart) * baseI
            cloudLightBX = cloudFlashX
            cloudLightBY = cloudFlashY
        } else {
            cloudLightBInt = 0f
        }
    }

    private fun drawLightningGlow(r: WConfigPack.Resolved, time: Float) {
        val glowA = if (cloudLightAInt > 0.05f) cloudLightAInt else 0f
        val glowB = if (cloudLightBInt > 0.05f) cloudLightBInt else 0f
        if (glowA == 0f && glowB == 0f) return
        val z = -20f
        val dist = (camPos[2] - z).coerceAtLeast(10f)
        val size = tanHalfFovY * dist * 2.6f
        beginBatch()
        if (glowA > 0f) {
            val a = (glowA * 0.075f).coerceIn(0f, 0.32f)
            addQuad(cloudLightAX, cloudLightAY, z, size, size, 0f, 0.5f, 0.5f, 0f, 0f, 1f, 1f, 0.58f, 0.72f, 1f, a)
        }
        if (glowB > 0f) {
            val a = (glowB * 0.075f).coerceIn(0f, 0.32f)
            addQuad(cloudLightBX, cloudLightBY, z, size, size, 0f, 0.5f, 0.5f, 0f, 0f, 1f, 1f, 0.58f, 0.72f, 1f, a)
        }
        flushBatch(null, additive = true, chMode = 0, glowFalloff = true, glowK = 2.4f)
    }

    private fun drawLightningBolts(r: WConfigPack.Resolved, time: Float) {
        if (boltLines.isEmpty()) return
        val t = time - strikeStartTime
        val env = boltEnvelope(t, r)
        if (env <= 0.01f) return
        val boltZ = 0f
        val halfH = tanHalfFovY * (camPos[2] - boltZ).coerceAtLeast(10f)
        val thick = r.f(WConfigLayout.F_lc_thickness).let { if (it in 0.02f..0.4f) it else 0.08f } * (halfH / 24f) * 1.3f
        val thickMul = r.f(WConfigLayout.F_lc_flashThicknessMultipler).let { if (it in 0.5f..5f) it else 2f }
        val glow = r.f(WConfigLayout.F_lc_glow).let { if (it > 0.1f) it else 1.6f }

        val passW = floatArrayOf(thick * (1f + thickMul) * 9f, thick * (1f + thickMul) * 2.8f, thick * (0.6f + 0.4f * thickMul))
        val passA = floatArrayOf(0.12f * env * (glow / 1.6f).coerceIn(0.5f, 2f), 0.34f * env, min(1f, 0.95f * env))
        val passC = arrayOf(floatArrayOf(0.45f, 0.62f, 1f), floatArrayOf(0.72f, 0.84f, 1f), floatArrayOf(1f, 1f, 1f))

        for (pass in 0..2) {
            beginBatch()
            val col = passC[pass]
            val alphaBase = passA[pass].coerceIn(0f, 1f)
            for (line in boltLines) {
                if (line.size < 2 || t < line[0].appearAt) continue
                val vis = ArrayList<BoltPt>(line.size)
                vis.add(line[0])
                for (i in 0 until line.size - 1) {
                    val a = line[i]; val b = line[i + 1]
                    if (t >= b.appearAt) {
                        vis.add(b)
                    } else {
                        val f = ((t - a.appearAt) / max(0.0005f, b.appearAt - a.appearAt)).coerceIn(0f, 1f)
                        vis.add(BoltPt(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f, t, a.taper + (b.taper - a.taper) * f))
                        break
                    }
                }
                val n = vis.size
                if (n < 2) continue
                val nx = FloatArray(n); val ny = FloatArray(n)
                for (k in 0 until n) {
                    val i0 = max(0, k - 1); val i1 = min(n - 1, k + 1)
                    val dx = vis[i1].x - vis[i0].x; val dy = vis[i1].y - vis[i0].y
                    val l = sqrt(dx * dx + dy * dy).coerceAtLeast(0.0001f)
                    nx[k] = -dy / l; ny[k] = dx / l
                }
                for (k in 0 until n - 1) {
                    val a0 = vis[k]; val a1 = vis[k + 1]
                    val w0 = passW[pass] * (0.25f + 0.75f * a0.taper)
                    val w1 = passW[pass] * (0.25f + 0.75f * a1.taper)
                    val ca = (alphaBase * (0.35f + 0.65f * a0.taper)).coerceIn(0f, 1f)
                    val cb = (alphaBase * (0.35f + 0.65f * a1.taper)).coerceIn(0f, 1f)
                    pushVert(a0.x - nx[k] * w0, a0.y - ny[k] * w0, boltZ, 0f, 0f, col[0], col[1], col[2], ca)
                    pushVert(a0.x + nx[k] * w0, a0.y + ny[k] * w0, boltZ, 1f, 0f, col[0], col[1], col[2], ca)
                    pushVert(a1.x + nx[k + 1] * w1, a1.y + ny[k + 1] * w1, boltZ, 1f, 1f, col[0], col[1], col[2], cb)
                    pushVert(a0.x - nx[k] * w0, a0.y - ny[k] * w0, boltZ, 0f, 0f, col[0], col[1], col[2], ca)
                    pushVert(a1.x + nx[k + 1] * w1, a1.y + ny[k + 1] * w1, boltZ, 1f, 1f, col[0], col[1], col[2], cb)
                    pushVert(a1.x - nx[k + 1] * w1, a1.y - ny[k + 1] * w1, boltZ, 0f, 1f, col[0], col[1], col[2], cb)
                }
            }
            flushBatch(null, additive = true, chMode = if (pass == 2) 3 else 4)
        }
    }

    private fun drawScreenFlash(r: WConfigPack.Resolved, time: Float) {
        if (screenFlashPeak <= 0f) return
        val t = time - strikeStartTime
        if (t < 0f || t > 1.2f) return
        val env = boltEnvelope(t, r)
        if (env <= 0.01f) return
        val a = min(0.42f, env * screenFlashPeak)
        val dist = 10f
        val halfH = tanHalfFovY * dist * 1.05f
        val aspect = if (proj[0] > 0.001f) proj[5] / proj[0] else surfW.toFloat() / max(1, surfH).toFloat()
        val halfW = halfH * aspect * 1.05f
        beginBatch()
        addQuad(camPos[0], camPos[1], camPos[2] - dist, halfW * 2f, halfH * 2f, 0f, 0.5f, 0.5f, 0f, 0f, 1f, 1f, 0.86f, 0.92f, 1f, a)
        flushBatch(null, additive = true, chMode = 3)
        GLES30.glBlendFuncSeparate(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA, GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
    }

    // ---------------- Moon ----------------

    private fun drawMoon(r: WConfigPack.Resolved, alphaScale: Float = 1f) {
        val dateMs = WMoon.resolveDateMillis(stateHour, stateTimeZone)
        val ms = WMoon.stateAt(dateMs, stateLatitude ?: 31.23, stateLongitude ?: 121.47)
        val elevNow = ms.elevationDeg
        // MoonMaterial Main (0x2c43477e8): mask = (moonElevation >= 0.001)
        if (elevNow < 0.001f) return

        val phaseIdx = (stateMoonPhase ?: WSolar.moonPhaseIndex(dateMs)).coerceIn(0, 27)
        val tex = spriteTex("moonPhase$phaseIdx.png") ?: return

        val mz = -650f
        val aspect = if (proj[0] > 0.001f) proj[5] / proj[0] else surfW.toFloat() / max(1, surfH)

        // Emitter position graph (e171, guid 53228F15-...): R = moonRiseToSet, E = moonElevation
        val R = ms.riseToSet
        val curve = 0.5f * R + 0.1f + if (R > 0.5f) 0.3f else 0.0f
        val rightX = aspect * tanHalfFovY
        val topY = tanHalfFovY
        val p = Math.pow(sin(curve * Math.PI.toFloat()).toDouble(), 4.0).toFloat()
        val k = (maxOf(elevNow, 30f * p) / 45f).coerceIn(0f, 1f)
        val wx = 750f * rightX * (2f * curve - 1f)
        val wy = (0.85f * (750f * topY) - 0.4f * (750f * topY)) * k + 0.4f * (750f * topY)

        // particleUpdate_474: scale = (s_max + (s_min - s_max)*clamp(E/30,0,1)) * 0.95 * 0.9
        val sMin = r.f(WConfigLayout.F_moonScaleRange).takeIf { it in 1f..50f } ?: 23.65f
        val sMax = r.f(WConfigLayout.F_moonScaleRange + 1).takeIf { it in 1f..50f } ?: 26.4f
        val tScale = (elevNow / 30f).coerceIn(0f, 1f)
        val quadSize = (sMax + (sMin - sMax) * tScale) * 0.95f * 0.9f

        // MoonMaterial: t = clamp(E/10,0,1), f = horizon + (1-horizon)*t, myColorTint = f*moonColor
        val tC = (elevNow / 10f).coerceIn(0f, 1f)
        val mc = FloatArray(4)
        for (i in 0..3) {
            val ch = r.f(WConfigLayout.F_moonColorAtHorizon + i)
            val cc = r.f(WConfigLayout.F_moonColor + i)
            val f = ch + (1f - ch) * tC
            mc[i] = f * cc
        }
        val tintScale = ((mc[0] + mc[1] + mc[2]) / 3f).coerceIn(0f, 2f)
        val tintAlpha = ((if (mc[3] > 0f) mc[3] else 1f) * tintScale * alphaScale).coerceIn(0f, 1f)

        // particleInit_320 / particleUpdate_474: angle(rad) = moonAngle(deg) * pi / 180
        val ang = (ms.rotationAngleDeg * Math.PI / 180.0).toFloat()
        beginBatch()
        addQuad(wx, wy, mz, quadSize, quadSize, ang, 0.5f, 0.5f, 0f, 0f, 1f, 1f, 0f, 0f, 0f, tintAlpha)
        if (vertexCount == 0) return
        GLES30.glUseProgram(pMoon)
        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        directFloats.clear()
        directFloats.put(vertexData, 0, vertexCount * FLOATS_PER_VERT)
        directFloats.position(0)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertexCount * FLOATS_PER_VERT * 4, directFloats, GLES30.GL_STREAM_DRAW)
        val stride = FLOATS_PER_VERT * 4
        val aPos = GLES30.glGetAttribLocation(pMoon, "aPos")
        val aUV = GLES30.glGetAttribLocation(pMoon, "aUV")
        val aCol = GLES30.glGetAttribLocation(pMoon, "aColor")
        GLES30.glEnableVertexAttribArray(aPos); GLES30.glVertexAttribPointer(aPos, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(aUV); GLES30.glVertexAttribPointer(aUV, 2, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glEnableVertexAttribArray(aCol); GLES30.glVertexAttribPointer(aCol, 4, GLES30.GL_FLOAT, false, stride, 20)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pMoon, "uProj"), 1, false, proj, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(pMoon, "uCamPos"), 1, camPos, 0)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(pMoon, "uTex"), 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pMoon, "uBrightenDarks"), r.f(WConfigLayout.F_moonBrightenDarks).coerceAtLeast(0f))
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.id)
        GLES30.glBlendFunc(GLES30.GL_ONE_MINUS_DST_COLOR, GLES30.GL_ONE)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDisableVertexAttribArray(aPos); GLES30.glDisableVertexAttribArray(aUV); GLES30.glDisableVertexAttribArray(aCol)
        vertexCount = 0
    }

    // ---------------- Sun stack ----------------

    private fun drawSunStack(r: WConfigPack.Resolved, time: Float, sunVis: Float) {
        val sp = WSolar.sampleSunPath(curHour, surfW >= surfH)
        val follow = r.f(WConfigLayout.F_sunRayPositionFollowsTimeOfDay) > 0.5f
        val sx = if (follow) sunWorldX else r.f(WConfigLayout.F_sunRayStartPosition)
        val sy = if (follow) sunWorldY else r.f(WConfigLayout.F_sunRayStartPosition + 1)
        val sz = r.f(WConfigLayout.F_sunRayStartPosition + 2)

        if (r.sunSpikeBallEnabled && r.f(WConfigLayout.F_sunSpikeBallColor + 3) > 0.001f) {
            val col = floatArrayOf(r.f(WConfigLayout.F_sunSpikeBallColor), r.f(WConfigLayout.F_sunSpikeBallColor + 1), r.f(WConfigLayout.F_sunSpikeBallColor + 2), r.f(WConfigLayout.F_sunSpikeBallColor + 3) * sunVis)
            val img = r.f(WConfigLayout.F_sunSpikeBallImage).roundToInt()
            val texName = when (img) {
                1 -> "LensFlareElement_SpikeBallBlurred.png"
                2 -> "LensFlareElement_SpikeBallExBlurred.png"
                else -> "LensFlareElement_SpikeBall.png"
            }
            val tex = spriteTex(texName)
            if (tex != null) {
                val s = r.f(WConfigLayout.F_sunSpikeBallScale) * 0.6f
                val freq = r.f(WConfigLayout.F_sunSpikeBallRotationFrequency)
                val amp = Math.toRadians(r.f(WConfigLayout.F_sunSpikeBallRotationAmplitude).toDouble()).toFloat()
                val ang = Math.toRadians(r.f(WConfigLayout.F_sunSpikeBallAngle).toDouble()).toFloat() + sin(time * freq * 6.28318f) * amp
                beginBatch()
                addQuad(sx, sy, sz, s, s, ang, 0.5f, 0.5f, 0f, 0f, 1f, 1f, col[0], col[1], col[2], col[3])
                flushBatch(tex, additive = false, chMode = 0)
            }
        }

        val hasIris = r.sunIrisEnabled && r.f(WConfigLayout.F_sunIrisOpacity) > 0.001f
        val hasRainbow = r.sunRainbowEnabled && r.f(WConfigLayout.F_sunRainbowOpacity) > 0.001f

        if (hasIris) drawSunIris(r, time, sx, sy, sz, sunVis, sp.irisLen)
        if (hasRainbow && !hasIris) drawSunRainbow(r, sx, sy, sz, sunVis)

        if (r.sunRaysEnabled) {
            val rayTex = spriteTex("SunRay.png")
            if (rayTex != null) {
                val rc = floatArrayOf(r.f(WConfigLayout.F_sunRaysColor), r.f(WConfigLayout.F_sunRaysColor + 1), r.f(WConfigLayout.F_sunRaysColor + 2))
                val lMin = r.f(WConfigLayout.F_sunRaysLength).coerceIn(5f, 60f)
                val lMax = r.f(WConfigLayout.F_sunRaysLength + 1).coerceIn(lMin, 80f)
                val centerOff = r.f(WConfigLayout.F_sunRaysCenterOffset)
                val rayAngDeg = if (follow) sp.rayAngleDeg else r.f(WConfigLayout.F_sunRayAngle)
                val baseAng = Math.toRadians(rayAngDeg.toDouble()).toFloat()
                val spread = Math.toRadians(r.f(WConfigLayout.F_sunRaysSpread).coerceIn(5f, 90f).toDouble()).toFloat()
                val rayY = sy - centerOff
                beginBatch()
                for (i in 0 until 6) {
                    val rr = Random(77 + i * 13)
                    val uW = rr.nextFloat()
                    val uL = rr.nextFloat()
                    val uA = rr.nextFloat()
                    val uC = rr.nextFloat()
                    val w = 2.5f + 1.5f * uW
                    val len = lMin + (lMax - lMin) * uL
                    val angle = baseAng + (uA * 2f - 1f) * spread + sin(time * 0.25f + i * 1.7f) * 0.025f
                    val k = sunVis * (0.11f + 0.04f * uC)
                    val vr = rc[0] * k
                    val vg = rc[1] * k
                    val vb = rc[2] * k
                    addQuad(sx, rayY, sz, w, len, angle, 0.5f, 1.0f, 0f, 0f, 1f, 1f, vr, vg, vb, vr * 1.18f)
                }
                flushBatch(rayTex, additive = false, chMode = 0)
            }
        }

        if (hasRainbow && hasIris) drawSunRainbow(r, sx, sy, sz, sunVis)
    }

    private fun drawSunRainbow(r: WConfigPack.Resolved, sx: Float, sy: Float, sz: Float, sunVis: Float) {
        val tex = spriteTex("LensFlareElement_Rainbow.png") ?: return
        val c = 0.3f * r.f(WConfigLayout.F_sunRainbowOpacity) * sunVis
        val size = r.f(WConfigLayout.F_sunRainbowScale) * 0.735f
        beginBatch()
        addQuad(sx, sy, sz, size, size, 0.037f, 0.5f, 0.78f, 0f, 0f, 1f, 1f, c, c, c, c)
        flushBatch(tex, additive = true, chMode = 0)
    }

    private fun drawSunIris(r: WConfigPack.Resolved, time: Float, sx: Float, sy: Float, sz: Float, sunVis: Float, irisLen: Float) {
        val fade = WSolar.smoothstep(0.5f, 5f, irisLen)
        if (fade <= 0.01f) return
        val tex = spriteTex("LensFlareSheet.png") ?: return
        val op = r.f(WConfigLayout.F_sunIrisOpacity) * sunVis * fade
        val sMin = r.f(WConfigLayout.F_sunIrisSize).coerceIn(0.3f, 5f)
        val sMax = r.f(WConfigLayout.F_sunIrisSize + 1).coerceIn(sMin, 6f)
        val len = irisLen.coerceIn(4f, 32f)
        val count = (r.f(WConfigLayout.F_sunIrisParticleCount).roundToInt() + 3).coerceIn(4, 12)
        val dx = camPos[0] - sx
        val dy = camPos[1] - sy
        val dLen = sqrt(dx * dx + dy * dy)
        val ux = if (dLen > 0.01f) dx / dLen else 0f
        val uy = if (dLen > 0.01f) dy / dLen else -1f
        val axisAng = atan2(uy, ux)
        val span = len * 1.27f
        val drift = sin(time * 0.25f) * 0.35f
        beginBatch()
        for (i in 0 until count) {
            val u1 = ((i * 37) % 11) / 10f
            val u2 = ((i * 53 + 17) % 13) / 12f
            val lx = (i + 0.4f) / count * span + drift * (i + 1f) / count
            val gx = sx + ux * lx
            val gy = sy + uy * lx
            val sW = (sMin + (sMax - sMin) * u1) * (0.7f + 0.9f * u2)
            val sH = sW / 1.525f
            val c = op * (0.6f + 0.6f * u1)
            val frame = i % 12
            val u0 = (frame % 4) * 0.25f
            val v0 = (frame / 4) / 3f
            addQuad(gx, gy, sz, sW, sH, axisAng, 0.5f, 0.5f, u0, v0, u0 + 0.25f, v0 + 1f / 3f, c, c * 0.96f, min(1f, c * 1.1f), c)
        }
        flushBatch(tex, additive = true, chMode = 0)
    }

    // ---------------- Fringe ----------------

    private fun drawFringe(r: WConfigPack.Resolved, time: Float) {
        val tex = spriteTex("Fringe.png") ?: return
        val fc = floatArrayOf(r.f(WConfigLayout.F_fringeColor), r.f(WConfigLayout.F_fringeColor + 1), r.f(WConfigLayout.F_fringeColor + 2), r.f(WConfigLayout.F_fringeColor + 3))
        if (fc[3] < 0.005f) return
        val count = r.f(WConfigLayout.F_fringeParticleCount).roundToInt().coerceIn(6, 16)
        val sc = r.f(WConfigLayout.F_fringeScale).coerceIn(5f, 40f)
        val oy = r.f(WConfigLayout.F_fringeOffsetY)
        val emSX = r.f(WConfigLayout.F_fringeEmitterScale).coerceIn(8f, 60f)
        val emSY = r.f(WConfigLayout.F_fringeEmitterScale + 1).coerceIn(0.5f, 12f)
        val vel = r.f(WConfigLayout.F_fringeVelocity).coerceIn(0f, 3f)
        val spanX = emSX * 0.68f
        beginBatch()
        for (i in 0 until count) {
            val x0 = -spanX + 2f * spanX * (i + 0.5f) / count
            val px = wrap(x0 + time * vel * 0.5f, -spanX, spanX)
            val py = oy + (hash01(i + 7) - 0.5f) * max(emSY, 2f) * 2.4f
            val size = sc * (0.9f + 0.2f * hash01(i + 19))
            val angle = 0.03f + 0.04f * sin(time * 0.4f + i)
            val frame = i % 6
            val u0 = (frame % 3) / 3f
            val v0 = (frame / 3) * 0.5f
            addQuad(px, py, 15f + (hash01(i + 31) - 0.5f) * 8f, size, size, angle, 0.5f, 0.5f, u0, v0, u0 + 1f / 3f, v0 + 0.5f, fc[0], fc[1], fc[2], fc[3])
        }
        flushBatch(tex, additive = false, chMode = 2)
    }

    private fun hash01(n: Int): Float {
        var x = n * 0x45d9f3b
        x = (x xor (x ushr 16)) * 0x45d9f3b
        x = x xor (x ushr 16)
        return ((x ushr 8) and 0xFFFFFF) / 16777216f
    }

    // ---------------- Precipitation (basic support) ----------------

    private fun buildPrecip(r: WConfigPack.Resolved) {
        val rng = Random(505)
        val rainCount = min(350, (r.f(WConfigLayout.F_rainFGParticleCount) + r.f(WConfigLayout.F_rainBGParticleCount)).roundToInt() * 4)
        val rList = ArrayList<RainDrop>()
        if (rainCount > 0) {
            for (i in 0 until rainCount) {
                rList.add(RainDrop(rng.nextFloat() * 70f - 35f, rng.nextFloat() * 80f - 40f, -40f + rng.nextFloat() * 60f, 55f + rng.nextFloat() * 25f, 3.5f + rng.nextFloat() * 2.5f, rng.nextFloat()))
            }
        }
        rainDrops = rList
        val snowCount = min(300, (r.f(WConfigLayout.F_snowFGParticleCount) + r.f(WConfigLayout.F_snowBGParticleCount)).roundToInt() * 8)
        val sList = ArrayList<RainDrop>()
        if (snowCount > 0) {
            for (i in 0 until snowCount) {
                sList.add(RainDrop(rng.nextFloat() * 60f - 30f, rng.nextFloat() * 80f - 40f, -40f + rng.nextFloat() * 50f, 5f + rng.nextFloat() * 5f, 0.5f + rng.nextFloat() * 0.5f, rng.nextFloat()))
            }
        }
        snowFlakes = sList
    }

    private fun drawRain(r: WConfigPack.Resolved, time: Float) {
        val tex = spriteTex("SnowFast.png") ?: spriteTex("Rain_Sheet.png")
        val angle = r.f(WConfigLayout.F_particleFallAngle)
        val slant = sin(angle) * 0.25f
        beginBatch()
        for (d in rainDrops) {
            val y = wrap(d.y - d.speed * time, -35f, 35f)
            val x = wrap(d.x - (d.speed * time) * slant, -35f, 35f)
            addQuad(x, y, d.z, 0.32f, d.len, angle, 0.5f, 0.5f, 0f, 0f, 1f, 1f, 0.85f, 0.9f, 1f, 0.32f)
        }
        flushBatch(tex, additive = false, chMode = 0)
    }

    private fun drawSnow(r: WConfigPack.Resolved, time: Float) {
        beginBatch()
        for (d in snowFlakes) {
            val y = wrap(d.y - d.speed * time, -35f, 35f)
            val x = d.x + sin(time * 0.8f + d.phase * 6.28f) * 2f
            addQuad(x, y, d.z, d.len * 1.6f, d.len * 1.6f, 0f, 0.5f, 0.5f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 0.75f)
        }
        flushBatch(null, additive = false, glowFalloff = true)
    }

    private fun evictUnusedTextures() {
        if (frameIndex % 120 != 0L || texCache.size < 48) return
        val it = texCache.entries.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (e.value.usedFrame < frameIndex - 300) {
                GLES30.glDeleteTextures(1, intArrayOf(e.value.id), 0)
                it.remove()
            }
        }
    }

    private fun buildProgram(vs: String, fs: String): Int {
        val v = compileShader(GLES30.GL_VERTEX_SHADER, vs)
        val f = compileShader(GLES30.GL_FRAGMENT_SHADER, fs)
        if (v == 0 || f == 0) return 0
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, v)
        GLES30.glAttachShader(p, f)
        GLES30.glLinkProgram(p)
        val ok = IntArray(1)
        GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0)
        if (ok[0] != GLES30.GL_TRUE) {
            Log.e("WeatherGL", "Program link failed: ${GLES30.glGetProgramInfoLog(p)}")
            GLES30.glDeleteProgram(p)
            return 0
        }
        GLES30.glDeleteShader(v)
        GLES30.glDeleteShader(f)
        return p
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, src)
        GLES30.glCompileShader(s)
        val ok = IntArray(1)
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] != GLES30.GL_TRUE) {
            Log.e("WeatherGL", "Shader compile failed ($type): ${GLES30.glGetShaderInfoLog(s)}")
            GLES30.glDeleteShader(s)
            return 0
        }
        return s
    }

    companion object {
        private const val FLOATS_PER_VERT = 9
        private const val MAX_VERTS = 8192

        private const val SKY_VS = """#version 300 es
in vec2 aPos;
in vec2 aUV;
out vec2 vUV;
void main() {
    vUV = aUV;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""
        private const val BLUR_VS = """#version 300 es
in vec2 aPos;
in vec2 aUV;
out vec2 vUV;
void main() {
    vUV = aUV;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""
        private const val BLUR_FS = """#version 300 es
precision highp float;
in vec2 vUV;
uniform sampler2D uTex;
uniform sampler2D uSnapTex;
uniform float uMix;
uniform float uStepX;
uniform float uStepY;
out vec4 fragColor;
void main() {
    if (uStepX == 0.0 && uStepY == 0.0) {
        vec3 base = texture(uTex, vUV).rgb;
        if (uMix > 0.0) {
            vec3 oldCol = texture(uSnapTex, vUV).rgb;
            fragColor = vec4(mix(oldCol, base, uMix), 1.0);
        } else {
            fragColor = vec4(base, 1.0);
        }
        return;
    }
    vec2 step2 = vec2(uStepX, uStepY);
    vec3 sum = texture(uTex, vUV).rgb * 0.2270270270;
    vec2 o1 = step2 * 1.3846153846;
    vec2 o2 = step2 * 3.2307692308;
    sum += texture(uTex, vUV + o1).rgb * 0.3162162162;
    sum += texture(uTex, vUV - o1).rgb * 0.3162162162;
    sum += texture(uTex, vUV + o2).rgb * 0.0702702703;
    sum += texture(uTex, vUV - o2).rgb * 0.0702702703;
    fragColor = vec4(sum, 1.0);
}
"""
        private const val SKY_FS = """#version 300 es
precision highp float;
in vec2 vUV;
uniform vec3 uTop;
uniform vec3 uMid;
uniform vec3 uBot;
uniform float uMidPoint;
out vec4 fragColor;
vec3 srgbToLin(vec3 c) {
    vec3 cl = max(c, vec3(0.0));
    return mix(cl / 12.92, pow((cl + 0.055) / 1.055, vec3(2.4)), step(vec3(0.04045), cl));
}
vec3 linToSrgb(vec3 c) {
    vec3 cl = clamp(c, 0.0, 1.0);
    return mix(cl * 12.92, 1.055 * pow(cl, vec3(1.0 / 2.4)) - 0.055, step(vec3(0.0031308), cl));
}
void main() {
    float t = clamp(vUV.y, 0.0, 1.0);
    float m = clamp(uMidPoint, 0.001, 0.999);
    vec3 lt = srgbToLin(uTop);
    vec3 lm = srgbToLin(uMid);
    vec3 lb = srgbToLin(uBot);
    vec3 lin = t < m ? mix(lt, lm, t / m) : mix(lm, lb, (t - m) / (1.0 - m));
    float d = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453);
    fragColor = vec4(linToSrgb(lin) + (d - 0.5) / 255.0, 1.0);
}
"""

        private const val SPRITE_VS = """#version 300 es
in vec3 aPos;
in vec2 aUV;
in vec4 aColor;
uniform mat4 uProj;
uniform vec3 uCamPos;
out vec2 vUV;
out vec4 vColor;
void main() {
    vUV = aUV;
    vColor = aColor;
    gl_Position = uProj * vec4(aPos - uCamPos, 1.0);
}
"""
        private const val SPRITE_FS = """#version 300 es
precision highp float;
in vec2 vUV;
in vec4 vColor;
uniform sampler2D uTex;
uniform int uChMode;
uniform int uGlowFalloff;
uniform float uGlowK;
uniform int uAdditive;
out vec4 fragColor;
vec3 s2l(vec3 c) {
    vec3 cl = max(c, vec3(0.0));
    return mix(cl / 12.92, pow((cl + 0.055) / 1.055, vec3(2.4)), step(vec3(0.04045), cl));
}
vec3 l2s(vec3 c) {
    vec3 cl = clamp(c, 0.0, 1.0);
    return mix(cl * 12.92, 1.055 * pow(cl, vec3(1.0 / 2.4)) - 0.055, step(vec3(0.0031308), cl));
}
void main() {
    if (uGlowFalloff == 1) {
        vec2 c = vUV * 2.0 - 1.0;
        float r = length(c);
        if (r >= 1.0) discard;
        float w = 1.0 - r * r;
        float g = exp(-uGlowK * r) * w;
        float a = g * vColor.a;
        fragColor = vec4(l2s(vColor.rgb) * a, uAdditive == 1 ? 0.0 : a);
        return;
    }
    if (uChMode == 3) {
        float a = vColor.a;
        fragColor = vec4(l2s(vColor.rgb) * a, uAdditive == 1 ? 0.0 : a);
        return;
    }
    if (uChMode == 4) {
        float x = abs(vUV.x * 2.0 - 1.0);
        float a = vColor.a * exp(-x * x * 4.5);
        fragColor = vec4(l2s(vColor.rgb) * a, uAdditive == 1 ? 0.0 : a);
        return;
    }
    vec4 tex = texture(uTex, vUV);
    if (uChMode == 2) {
        float m = tex.r * tex.a;
        fragColor = vec4(l2s(vColor.rgb) * m, vColor.a * m);
        return;
    }
    float alpha = vColor.a * tex.a;
    vec3 linCol = vColor.rgb * s2l(tex.rgb);
    fragColor = vec4(l2s(linCol) * alpha, alpha);
}
"""

        private const val CLOUD_VS = """#version 300 es
in vec3 aPos;
in vec2 aUV;
in vec4 aColor;
uniform mat4 uProj;
uniform vec3 uCamPos;
out vec2 vUV;
out vec4 vColor;
out vec3 vWorld;
void main() {
    vUV = aUV;
    vColor = aColor;
    vWorld = aPos;
    gl_Position = uProj * vec4(aPos - uCamPos, 1.0);
}
"""
        private const val CLOUD_FS = """#version 300 es
precision highp float;
in vec2 vUV;
in vec4 vColor;
in vec3 vWorld;
uniform sampler2D uPosTex;
uniform sampler2D uNegTex;
uniform vec3 uSunDir;
uniform vec3 uSunCol;
uniform vec3 uAmbCol;
uniform vec3 uFillDir;
uniform vec3 uFillCol;
uniform float uSunInt;
uniform float uAmbInt;
uniform float uFillInt;
uniform float uUseLighting;
uniform float uFlashIntA;
uniform vec3 uFlashPosA;
uniform float uFlashIntB;
uniform vec3 uFlashPosB;
out vec4 fragColor;

float prebaked(vec3 L, vec3 P, vec3 Q) {
    vec3 lt = L;
    vec3 sel = vec3(
        lt.x > 0.0 ? P.x : Q.x,
        lt.y > 0.0 ? P.y : Q.y,
        lt.z > 0.0 ? P.z : Q.z
    );
    return dot(lt * lt, sel);
}
vec3 l2s(vec3 c) {
    vec3 cl = clamp(c, 0.0, 1.0);
    return mix(cl * 12.92, 1.055 * pow(cl, vec3(1.0 / 2.4)) - 0.055, step(vec3(0.0031308), cl));
}

void main() {
    vec4 pt = texture(uPosTex, vUV);
    float texA = pt.a;
    float alpha = texA * vColor.a;
    if (alpha <= 0.001) discard;
    vec3 P = pt.rgb;
    vec3 Q = texture(uNegTex, vUV).rgb;
    float sSun = prebaked(normalize(uSunDir), P, Q);
    float sFill = prebaked(normalize(uFillDir), P, Q);
    vec3 radiance = vec3(sSun) * uSunCol * uSunInt + vec3(sFill) * uFillCol * uFillInt + uAmbCol * uAmbInt;
    float flashAmb = 0.0;
    vec3 flashCol = vec3(0.78, 0.86, 1.0);
    if (uFlashIntA > 0.001) {
        vec3 dA = uFlashPosA - vWorld;
        float atA = 1.0 / (1.0 + dot(dA, dA) / 3600.0);
        radiance += flashCol * (uFlashIntA * atA * (0.4 + 0.6 * prebaked(normalize(dA), P, Q)));
        flashAmb += uFlashIntA * atA;
    }
    if (uFlashIntB > 0.001) {
        vec3 dB = uFlashPosB - vWorld;
        float atB = 1.0 / (1.0 + dot(dB, dB) / 3600.0);
        radiance += flashCol * (uFlashIntB * atB * (0.4 + 0.6 * prebaked(normalize(dB), P, Q)));
        flashAmb += uFlashIntB * atB;
    }
    vec3 lit = vColor.rgb * mix(vec3(1.0), radiance, clamp(uUseLighting, 0.0, 1.0));
    lit += flashCol * (flashAmb * 0.28);
    fragColor = vec4(l2s(lit) * alpha, alpha);
}
"""

        private const val MOON_VS = """#version 300 es
in vec3 aPos;
in vec2 aUV;
in vec4 aColor;
uniform mat4 uProj;
uniform vec3 uCamPos;
out vec2 vUV;
out vec4 vColor;
void main() {
    vUV = aUV;
    vColor = aColor;
    gl_Position = uProj * vec4(aPos - uCamPos, 1.0);
}
"""
        private const val MOON_FS = """#version 300 es
precision highp float;
in vec2 vUV;
in vec4 vColor;
uniform sampler2D uTex;
uniform float uBrightenDarks;
out vec4 fragColor;
void main() {
    vec4 tex = texture(uTex, vUV);
    tex.rgb *= tex.a;
    float lum = dot(tex.rgb, vec3(0.299, 0.587, 0.114));
    float dontKillBlacks = smoothstep(0.01, 0.35, lum);
    vec3 t = tex.rgb + (1.0 - lum) * uBrightenDarks * tex.a * dontKillBlacks;
    t *= 1.0 - (uBrightenDarks * 0.333 * dontKillBlacks);
    vec4 c = vec4(t, tex.a);
    vec4 inColor = vec4(vColor.rgb, 0.0);
    vec4 screenC = vec4(1.0) - (vec4(1.0) - c) * (vec4(1.0) - inColor);
    fragColor = vec4(screenC.rgb * vColor.a, 1.0);
}
"""
    }
}
