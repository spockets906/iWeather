package io.github.spockets906.iweather.ui.background.engine

import io.github.spockets906.iweather.ui.background.ScenePreviewDebug

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES30
import android.opengl.GLUtils
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.roundToInt
import kotlin.random.Random

internal class PrecipEngine(private val context: Context) {

    private class P {
        var id = 0
        var x = 0f; var y = 0f; var z = 0f
        var vx = 0f; var vy = 0f; var vz = 0f
        var age = 0f; var life = 1f
        var sx = 1f; var sy = 1f
        var baseAngle = 0f; var angleVel = 0f
        var rx = 0f; var ry = 0f; var rz = 0f
        var pr = 1f; var pg = 1f; var pb = 1f; var pa = 1f
        var frameT = 0f
        var phase = 0f
        var udY = 0f
    }

    private class Params {
        var kind = 0
        var seed = 0
        var tex = ""
        var invFx = 1f; var invFy = 1f; var fc = 1
        var shape = 0 // 0 quad, 1 hex, 2 oct
        var orient = 0 // 0 billboard, 1 oriented
        var useQuat = false
        var stretch = 0f
        var singleCh = false
        var frameMinusOne = false
        var sortDepth = false
        var sizeMode = 0
        var xMin = 1f; var xMax = 1f
        var yMin = 1f; var yMax = 1f
        var lifeMin = 3f; var lifeMax = 3f
        var velMin = 50f; var velMax = 70f
        var sprMin = 0f; var sprMax = 0f
        var angleMode = 0 // 0 none, 1 fixed angleVal, 2 angleVel range integrated
        var fixedAngle = 0f
        var avMin = 0f; var avMax = 0f
        var quatMode = 0 // 0 none, 1 euler range + spin
        var ex = 0f; var ey = 0f; var ez = PI.toFloat()
        var spinZ = 0f
        var fadeOut = false
        var noiseIntensity = 0f
        var colorC1 = 0x46c28a7a
        var frameTiers = 4
        var fixedFrameK = -1
        var c0 = FloatArray(4)
        var c1 = FloatArray(4)
        var off = -35f
        var offMode = 0 // 0 standard (off*sin a, -off*cos a), 1 (-m*sin a, +m*cos a)
        var zConst = -4.5f
        var scaleX = 30f; var scaleY = 1f; var scaleZ = 8f
        var targetN = 0
        var maxN = 0
        var colorOverLife = false
        var lastHalfSpan = 14f
    }

    private class Pool(val p: Params) {
        val items: MutableList<P> = MutableList(p.maxN) { P() }
        var rng = Random(p.seed.toLong() xor 0x5bd1e995L)
        var spawnCounter = 0
        var active = true
    }

    private val pools = HashMap<String, Pool>()
    private var cfgSignature = ""
    private var simFrame = 0
    private var nextId = 1

    private var prog = 0
    private var vao = 0
    private var vbo = 0
    private var aPos = 0
    private var aUV = 0
    private var aColor = 0
    private var uProj = 0
    private var uCamPos = 0
    private var uTex = 0
    private var uSingleCh = 0
    private var glReady = false

    private val textures = HashMap<String, Int>()
    private val maxFloats = 6000 * 8 * 9
    private val vertFloats = FloatArray(maxFloats)
    private lateinit var uploadBuf: FloatBuffer

    private val quadCX = floatArrayOf(-1f, 1f, -1f, 1f)
    private val quadCY = floatArrayOf(-1f, -1f, 1f, 1f)
    private val hexCX = floatArrayOf(-0.5f, 0.5f, -1f, 1f, -0.5f, 0.5f)
    private val hexCY = floatArrayOf(-1f, -1f, 0f, 0f, 1f, 1f)
    private val s2 = sqrt(2f) - 1f // 0.41421356
    private val octCX = floatArrayOf(s2, -s2, 1f, -1f, 1f, -1f, s2, -s2)
    private val octCY = floatArrayOf(1f, 1f, s2, s2, -s2, -s2, -1f, -1f)

    fun onGlCreate() {
        releaseGl()
        prog = buildProgram(P_VS, P_FS)
        if (prog == 0) return
        aPos = GLES30.glGetAttribLocation(prog, "aPos")
        aUV = GLES30.glGetAttribLocation(prog, "aUV")
        aColor = GLES30.glGetAttribLocation(prog, "aColor")
        uProj = GLES30.glGetUniformLocation(prog, "uProj")
        uCamPos = GLES30.glGetUniformLocation(prog, "uCamPos")
        uTex = GLES30.glGetUniformLocation(prog, "uTex")
        uSingleCh = GLES30.glGetUniformLocation(prog, "uSingleCh")

        val vs = IntArray(1)
        GLES30.glGenVertexArrays(1, vs, 0)
        vao = vs[0]
        val bs = IntArray(1)
        GLES30.glGenBuffers(1, bs, 0)
        vbo = bs[0]
        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, maxFloats * 4, null, GLES30.GL_STREAM_DRAW)
        GLES30.glEnableVertexAttribArray(aPos)
        GLES30.glVertexAttribPointer(aPos, 3, GLES30.GL_FLOAT, false, 36, 0)
        GLES30.glEnableVertexAttribArray(aUV)
        GLES30.glVertexAttribPointer(aUV, 2, GLES30.GL_FLOAT, false, 36, 12)
        GLES30.glEnableVertexAttribArray(aColor)
        GLES30.glVertexAttribPointer(aColor, 4, GLES30.GL_FLOAT, false, 36, 20)
        GLES30.glBindVertexArray(0)
        uploadBuf = ByteBuffer.allocateDirect(maxFloats * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        glReady = true
    }

    fun releaseGl() {
        for (t in textures.values) GLES30.glDeleteTextures(1, intArrayOf(t), 0)
        textures.clear()
        if (vbo != 0) GLES30.glDeleteBuffers(1, intArrayOf(vbo), 0)
        if (vao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
        if (prog != 0) GLES30.glDeleteProgram(prog)
        vbo = 0; vao = 0; prog = 0; glReady = false
    }

    fun resetSimulation() {
        cfgSignature = ""
    }

    fun configure(r: WConfigPack.Resolved, rainVolMul: Float = 1f, snowVolMul: Float = 1f, windRealKmh: Float = 0f) {
        val sig = buildString {
            append(r.tag).append('|').append(r.landscape).append('|').append(rainVolMul).append(',').append(snowVolMul).append('|')
            val checkIdx = intArrayOf(
                WConfigLayout.F_particleFallAngle, WConfigLayout.F_particleEmitterOffset,
                WConfigLayout.F_particleEmitterWidth, WConfigLayout.F_rainFGParticleCount,
                WConfigLayout.F_rainBGParticleCount, WConfigLayout.F_snowFGParticleCount,
                WConfigLayout.F_snowBGParticleCount, WConfigLayout.F_hailParticleCount,
                WConfigLayout.F_sleetFGParticleCount, WConfigLayout.F_sleetBGParticleCount,
                WConfigLayout.F_foregroundParticlesParticleCount, WConfigLayout.F_noiseParticleCount,
                WConfigLayout.F_useSnowFast, WConfigLayout.F_rainLife, WConfigLayout.F_snowLife,
                WConfigLayout.F_blowingAmount, WConfigLayout.F_fringeScale,
            )
            for (i in checkIdx) append(r.f(i)).append(',')
            append(r.layers[0]).append(r.layers[1]).append(r.layers[12]).append(r.layers[13])
                .append(r.layers[14]).append(r.layers[15]).append(r.layers[16]).append(r.layers[2])
                .append(ScenePreviewDebug.debugWind.value).append(r.windKmh).append(',').append((windRealKmh / 2f).roundToInt())
                .append(ScenePreviewDebug.precipSizeScale.value).append(',').append(ScenePreviewDebug.precipDensityScale.value)
        }
        if (sig == cfgSignature) return
        cfgSignature = sig
        pools.clear()

        val width = r.f(WConfigLayout.F_particleEmitterWidth).let { if (it > 1f) it else 30f }
        val off = r.f(WConfigLayout.F_particleEmitterOffset).let { if (it != 0f) it else -35f }
        val fallDeg = r.f(WConfigLayout.F_particleFallAngle)
        val blowSpeed = r.f(WConfigLayout.F_blowingSpeed)
        val blowAmt = r.f(WConfigLayout.F_blowingAmount)
        val rainLife = r.f(WConfigLayout.F_rainLife).coerceIn(0.4f, 12f)
        val snowLife = r.f(WConfigLayout.F_snowLife).coerceIn(1f, 20f)
        val sleetLife = r.f(WConfigLayout.F_sleetLife).coerceIn(0.5f, 10f)
        val useFast = r.f(WConfigLayout.F_useSnowFast) != 0f

        fun col(idx: Int): FloatArray = floatArrayOf(r.f(idx), r.f(idx + 1), r.f(idx + 2), r.f(idx + 3))
        fun spreadRad(v: Float): Float = (if (v > 1.2f) Math.toRadians(v.toDouble()).toFloat() else v).coerceIn(0f, 1.5f)

        if (r.rainEnabled) {
            val bgC = r.f(WConfigLayout.F_rainBGParticleCount).let { if (it > 1f) it else 1500f }
            val fgC = r.f(WConfigLayout.F_rainFGParticleCount).let { if (it > 1f) it else 320f }
            pools["rainBG"] = Pool(Params().apply {
                kind = 1; seed = 623276563
                tex = "RainBG_Sheet.png"; invFx = 0.25f; invFy = 1f; fc = 4
                shape = 0; orient = 0; stretch = 0.001f
                sizeMode = 1
                val x0 = r.f(WConfigLayout.F_rainBGParticleSizeRange); val x1 = r.f(WConfigLayout.F_rainBGParticleSizeRange + 1)
                xMin = min(x0, x1); xMax = max(x0, x1)
                yMin = 3.15f * xMin; yMax = 3.75f * xMax
                lifeMin = rainLife; lifeMax = rainLife
                val v = r.f(WConfigLayout.F_rainBGParticleVelocity).let { if (it > 1f) it else 60f }
                velMin = 0.6f * v; velMax = v
                val sp = spreadRad(r.f(WConfigLayout.F_rainBGSpread))
                sprMin = min(0f, sp); sprMax = max(0f, sp)
                angleMode = 1; fixedAngle = PI.toFloat()
                noiseIntensity = r.f(WConfigLayout.F_rainBGNoiseFieldIntensity)
                colorC1 = 0x22249d3a; frameTiers = 4
                c0 = col(WConfigLayout.F_rainBGRandomColorStart); c1 = col(WConfigLayout.F_rainBGRandomColorEnd)
                this.off = off; zConst = -30f; scaleX = width; scaleY = 1f; scaleZ = 8f
                targetN = (bgC * rainVolMul).roundToInt().coerceIn(60, 6000)
                maxN = targetN
            })
            pools["rainFG"] = Pool(Params().apply {
                kind = 2; seed = -1792431405
                tex = "Rain_Sheet.png"; invFx = 0.25f; invFy = 1f; fc = 4
                shape = 0; orient = 0; stretch = 0.001f
                sizeMode = 1
                val x0 = r.f(WConfigLayout.F_rainFGParticleSizeRange); val x1 = r.f(WConfigLayout.F_rainFGParticleSizeRange + 1)
                xMin = min(x0, x1); xMax = max(x0, x1)
                yMin = 3.75f * xMin; yMax = 4.25f * xMax
                lifeMin = rainLife; lifeMax = rainLife
                val v = r.f(WConfigLayout.F_rainFGParticleVelocity).let { if (it > 1f) it else 100f }
                velMin = 0.7f * v; velMax = v
                val sp = spreadRad(r.f(WConfigLayout.F_rainFGSpread))
                sprMin = min(0f, sp); sprMax = max(0f, sp)
                angleMode = 1; fixedAngle = PI.toFloat()
                noiseIntensity = r.f(WConfigLayout.F_rainFGNoiseFieldIntensity)
                colorC1 = 0x46c28a7a; frameTiers = 4
                c0 = col(WConfigLayout.F_rainFGRandomColorStart); c1 = col(WConfigLayout.F_rainFGRandomColorEnd)
                this.off = off; zConst = -4.5f; scaleX = width; scaleY = 1f; scaleZ = 8f
                targetN = (fgC * rainVolMul).roundToInt().coerceIn(10, 1000)
                maxN = targetN
            })
        }

        if (r.snowEnabled) {
            val sfgC = r.f(WConfigLayout.F_snowFGParticleCount).let { if (it > 1f) it else 400f }
            val sbgC = r.f(WConfigLayout.F_snowBGParticleCount).let { if (it > 1f) it else 340f }
            val snowCol0 = col(WConfigLayout.F_snowFGRandomColorStart)
            val snowCol1 = col(WConfigLayout.F_snowFGRandomColorEnd)
            pools["snowBG"] = Pool(Params().apply {
                kind = 3; seed = 0
                tex = "SnowBG_Sheet.png"; invFx = 0.25f; invFy = 0.5f; fc = 8
                shape = 0; orient = 1; useQuat = true
                sizeMode = 0
                val x0 = r.f(WConfigLayout.F_snowBGParticleSizeRange); val x1 = r.f(WConfigLayout.F_snowBGParticleSizeRange + 1)
                xMin = min(x0, x1); xMax = max(x0, x1); yMin = xMin; yMax = xMax
                lifeMin = snowLife; lifeMax = snowLife
                val v = r.f(WConfigLayout.F_snowBGParticleVelocity).let { if (it > 1f) it else 20f }
                velMin = 0.5f * v; velMax = v
                val sp = spreadRad(r.f(WConfigLayout.F_snowBGSpread)).let { if (it > 0.01f) it else 0.0873f }
                sprMin = 0f; sprMax = sp
                quatMode = 1; ex = 0.5236f; ey = 0.5236f; ez = PI.toFloat()
                fadeOut = true
                noiseIntensity = r.f(WConfigLayout.F_snowBGNoiseFieldIntensity).let { if (it > 0f) it else 5f }
                colorC1 = 0x2b41e8f2; frameTiers = 8
                c0 = col(WConfigLayout.F_snowBGRandomColorStart); c1 = col(WConfigLayout.F_snowBGRandomColorEnd)
                this.off = off; zConst = -30f; scaleX = width; scaleY = 1f; scaleZ = 10f
                targetN = (sbgC * snowVolMul).roundToInt().coerceIn(20, 1500)
                maxN = targetN
            })
            pools["snowFG"] = Pool(Params().apply {
                kind = 4; seed = 891496774
                if (useFast) {
                    tex = "SnowFast.png"; invFx = 1f; invFy = 1f; fc = 1; frameMinusOne = true
                    shape = 1; orient = 0; stretch = 0.001f
                } else {
                    tex = "Snow_Sheet.png"; invFx = 0.25f; invFy = 0.5f; fc = 8
                    shape = 1; orient = 1; useQuat = true
                }
                sizeMode = 1
                val x0 = r.f(WConfigLayout.F_snowFGParticleSizeRange); val x1 = r.f(WConfigLayout.F_snowFGParticleSizeRange + 1)
                xMin = min(x0, x1); xMax = max(x0, x1)
                if (useFast) { yMin = 4.05f * xMin; yMax = 4.95f * xMax } else { yMin = xMin; yMax = xMax }
                lifeMin = snowLife; lifeMax = snowLife
                val v = r.f(WConfigLayout.F_snowFGParticleVelocity).let { if (it > 1f) it else 20f }
                velMin = 0.5f * v; velMax = v
                val sp = spreadRad(r.f(WConfigLayout.F_snowFGSpread)).let { if (it > 0.01f) it else 0.18f }
                sprMin = 0f; sprMax = sp
                quatMode = if (useFast) 0 else 1
                ex = 0.87266f; ey = 0.87266f; ez = PI.toFloat(); spinZ = PI.toFloat()
                fadeOut = true
                noiseIntensity = r.f(WConfigLayout.F_snowFGNoiseFieldIntensity).let { if (it > 0f) it else 10f }
                colorC1 = 0x4fdfd632; frameTiers = 8
                c0 = snowCol0; c1 = snowCol1
                this.off = off; zConst = 5f; scaleX = width; scaleY = 1f; scaleZ = 19.7f
                targetN = (sfgC * snowVolMul).roundToInt().coerceIn(15, 1500)
                maxN = targetN
            })
        }

        if (r.hailEnabled) {
            val hc = r.f(WConfigLayout.F_hailParticleCount).let { if (it > 1f) it else 310f }
            pools["hail"] = Pool(Params().apply {
                kind = 5; seed = 0
                tex = "Hail_Sheet.png"; invFx = 1f / 3f; invFy = 1f / 3f; fc = 9
                shape = 0; orient = 1; useQuat = true
                sizeMode = 0
                val x0 = r.f(WConfigLayout.F_hailParticleSizeRange); val x1 = r.f(WConfigLayout.F_hailParticleSizeRange + 1)
                xMin = min(x0, x1); xMax = max(x0, x1); yMin = xMin; yMax = xMax
                lifeMin = 6f; lifeMax = 12f
                val v = r.f(WConfigLayout.F_hailParticleVelocity).let { if (it > 1f) it else 60f }
                velMin = 0.5f * v; velMax = v
                sprMin = 0f; sprMax = 0.0349f
                quatMode = 1; ex = 0f; ey = 0f; ez = PI.toFloat()
                angleMode = 2; avMin = -PI.toFloat(); avMax = PI.toFloat()
                colorC1 = 0xd21cf988.toInt(); frameTiers = 9
                c0 = col(WConfigLayout.F_hailRandomColorStart); c1 = col(WConfigLayout.F_hailRandomColorEnd)
                this.off = off; zConst = 5f; scaleX = width; scaleY = 1f; scaleZ = 19.7f
                targetN = hc.roundToInt().coerceIn(20, 800)
                maxN = targetN
            })
        }

        if (r.sleetEnabled) {
            val slbgC = r.f(WConfigLayout.F_sleetBGParticleCount).let { if (it > 1f) it else 1500f }
            val slfgC = r.f(WConfigLayout.F_sleetFGParticleCount).let { if (it > 1f) it else 300f }
            pools["sleetBG"] = Pool(Params().apply {
                kind = 6; seed = 0
                tex = "Sleet_Sheet.png"; invFx = 0.25f; invFy = 1f; fc = 4
                shape = 0; orient = 0; stretch = 0.001f
                sizeMode = 1
                val x0 = r.f(WConfigLayout.F_sleetBGParticleSizeRange); val x1 = r.f(WConfigLayout.F_sleetBGParticleSizeRange + 1)
                xMin = min(x0, x1); xMax = max(x0, x1)
                yMin = 2.75f * xMin; yMax = 8.5f * xMax
                lifeMin = sleetLife; lifeMax = sleetLife
                val v = r.f(WConfigLayout.F_sleetBGParticleVelocity).let { if (it > 1f) it else 90f }
                velMin = 0.6f * v; velMax = v
                colorC1 = 0x133b8b33; frameTiers = 4
                c0 = col(WConfigLayout.F_sleetBGRandomColorStart); c1 = col(WConfigLayout.F_sleetBGRandomColorEnd)
                this.off = off; zConst = -30f; scaleX = width; scaleY = 1f; scaleZ = 8f
                targetN = slbgC.roundToInt().coerceIn(20, 1700)
                maxN = targetN
            })
            pools["sleetFG"] = Pool(Params().apply {
                kind = 7; seed = -1592072309
                tex = "Sleet_Sheet.png"; invFx = 0.25f; invFy = 1f; fc = 4
                shape = 1; orient = 0; stretch = 0.001f
                sizeMode = 1
                val x0 = r.f(WConfigLayout.F_sleetFGParticleSizeRange); val x1 = r.f(WConfigLayout.F_sleetFGParticleSizeRange + 1)
                xMin = min(x0, x1); xMax = max(x0, x1)
                yMin = 3.5f * xMin; yMax = 8.5f * xMax
                lifeMin = sleetLife; lifeMax = sleetLife
                val v = r.f(WConfigLayout.F_sleetFGParticleVelocity).let { if (it > 1f) it else 95f }
                velMin = 0.7f * v; velMax = v
                colorC1 = 0xc5856a07.toInt(); frameTiers = 4
                c0 = col(WConfigLayout.F_sleetFGRandomColorStart); c1 = col(WConfigLayout.F_sleetFGRandomColorEnd)
                this.off = off; zConst = -4.5f; scaleX = width; scaleY = 1f; scaleZ = 8f
                targetN = slfgC.roundToInt().coerceIn(15, 1200)
                maxN = targetN
            })
        }

        val noiseOn = r.fogEnabled || r.tag == 8 || r.tag == 14 || r.tag == 31
        if (noiseOn) {
            val nc = r.f(WConfigLayout.F_noiseParticleCount).let { if (it >= 1f) it else 5f }
            pools["noise"] = Pool(Params().apply {
                kind = 8; seed = -1690871759
                tex = "Noise_Sheet.png"; invFx = 0.5f; invFy = 0.5f; fc = 4
                shape = 2; orient = 1; sortDepth = true; singleCh = true
                sizeMode = 0
                val x0 = r.f(WConfigLayout.F_noiseParticleSizeRange); val x1 = r.f(WConfigLayout.F_noiseParticleSizeRange + 1)
                xMin = min(x0, x1); xMax = max(x0, x1); yMin = xMin; yMax = xMax
                val nl = r.f(WConfigLayout.F_noiseLife).let { if (it > 0.5f) it else 10f }
                lifeMin = nl; lifeMax = nl
                val v = r.f(WConfigLayout.F_noiseParticleVelocity).let { if (it > 1f) it else 80f }
                velMin = 0.5f * v; velMax = v
                angleMode = 2
                val a0 = Math.toRadians(r.f(WConfigLayout.F_noiseAngleVelocity).toDouble()).toFloat()
                val a1 = Math.toRadians(r.f(WConfigLayout.F_noiseAngleVelocity + 1).toDouble()).toFloat()
                avMin = min(a0, a1); avMax = max(a0, a1)
                colorC1 = 0x7a20cb61; frameTiers = 4
                c0 = col(WConfigLayout.F_noiseRandomColorStart); c1 = col(WConfigLayout.F_noiseRandomColorEnd)
                offMode = 0; this.off = 0f; zConst = -45f; scaleX = 30f; scaleY = 40f; scaleZ = 15f
                targetN = nc.roundToInt().coerceIn(if (r.tag == 8 || r.fogEnabled) 5 else 2, 24)
                maxN = targetN
            })
        }

        if (r.fringeEnabled) {
            val fn = r.f(WConfigLayout.F_fringeParticleCount).roundToInt().coerceIn(1, 24)
            val fc0 = col(WConfigLayout.F_fringeColor)
            pools["fringe"] = Pool(Params().apply {
                kind = 9; seed = 1348704182
                tex = "Fringe.png"; invFx = 1f / 3f; invFy = 0.5f; fc = 6
                shape = 1; orient = 1; singleCh = true
                sizeMode = 0; xMin = r.f(WConfigLayout.F_fringeScale).coerceIn(3f, 40f)
                lifeMin = 1e6f; lifeMax = 1e6f
                colorC1 = 0x74a681d2; frameTiers = 6
                c0 = fc0; c1 = fc0
                zConst = 15f; scaleX = 49f; scaleY = 6f; scaleZ = 4f
                targetN = fn; maxN = fn
            })
        }

        if (r.foregroundParticlesEnabled) {
            val fgc = r.f(WConfigLayout.F_foregroundParticlesParticleCount).let { if (it > 0.5f) it else 20f }
            pools["fgp"] = Pool(Params().apply {
                kind = 10; seed = 1698996266
                tex = "Single_Sheet.png"; invFx = 0.5f; invFy = 0.25f; fc = 8
                shape = 1; orient = 0; stretch = 0.001f
                sizeMode = 0
                val x0 = r.f(WConfigLayout.F_foregroundParticlesSize); val x1 = r.f(WConfigLayout.F_foregroundParticlesSize + 1)
                xMin = min(x0, x1); xMax = max(x0, x1); yMin = xMin; yMax = xMax
                val fl = r.f(WConfigLayout.F_foregroundParticlesLife).let { if (it > 0.2f) it else 2f }
                lifeMin = fl; lifeMax = fl
                val v = r.f(WConfigLayout.F_foregroundParticlesParticleVelocity).let { if (it > 1f) it else 60f }
                velMin = 0.7f * v; velMax = v
                val sp = spreadRad(r.f(WConfigLayout.F_foregroundParticlesSpread))
                sprMin = 0f; sprMax = sp
                angleMode = 1; fixedAngle = PI.toFloat()
                fixedFrameK = r.f(WConfigLayout.F_foregroundParticlesImage).roundToInt().coerceIn(0, 7)
                colorOverLife = true
                colorC1 = 0x523158b8; frameTiers = 8
                c0 = col(WConfigLayout.F_foregroundParticlesRandomColorStart)
                c1 = col(WConfigLayout.F_foregroundParticlesRandomColorEnd)
                offMode = 1; this.off = 30f; zConst = 30f; scaleX = 30f; scaleY = 1f; scaleZ = 8f
                targetN = fgc.roundToInt().coerceIn(2, 160)
                maxN = targetN
            })
        }

        if (ENABLE_WIND_LAYER && (r.windEnabled || windRealKmh >= 25f || ScenePreviewDebug.debugWind.value)) {
            val wa = r.f(WConfigLayout.F_windParticleAmount).let { if (it > 0.1f) it else 5f }
            val wMul = if (windRealKmh >= 25f) (windRealKmh / 25f).coerceIn(1f, 2.5f) else 1f
            pools["wind"] = Pool(Params().apply {
                kind = 11; seed = 549945249
                tex = "Wind_Sheet.png"; invFx = 0.5f; invFy = 0.05f; fc = 40
                shape = 0; orient = 1
                sizeMode = 1
                val k0 = r.f(WConfigLayout.F_windSize); val k1 = r.f(WConfigLayout.F_windSize + 1)
                xMin = (r.f(WConfigLayout.F_windXRange) * min(k0, k1) * 0.12f).coerceAtLeast(6f)
                xMax = r.f(WConfigLayout.F_windXRange + 1) * max(k0, k1) * 0.12f
                yMin = (r.f(WConfigLayout.F_windYRange) * min(k0, k1) * 0.12f).coerceIn(0.35f, 1.2f)
                yMax = max(yMin, r.f(WConfigLayout.F_windYRange + 1) * max(k0, k1) * 0.12f).coerceAtLeast(1.2f)
                velMin = -35f * wMul; velMax = -15f * wMul
                lifeMin = 2f; lifeMax = 4f
                colorC1 = 0x9c6d361b.toInt(); frameTiers = 40
                c0 = col(WConfigLayout.F_windRandomColorStart); c1 = col(WConfigLayout.F_windRandomColorEnd)
                zConst = 0f; scaleX = 12f; scaleY = 14f; scaleZ = 4f
                targetN = (wa.roundToInt() * wMul).roundToInt().coerceIn(5, 120)
                maxN = targetN
            })
        }

        run {
            val sizeMul = ScenePreviewDebug.precipSizeScale.value
            val densMul = ScenePreviewDebug.precipDensityScale.value
            val scaleKeys = setOf("rainBG", "rainFG", "snowBG", "snowFG", "sleetBG", "sleetFG", "hail")
            for ((k, pool) in pools) {
                if (k !in scaleKeys) continue
                pool.p.xMin *= sizeMul; pool.p.xMax *= sizeMul
                pool.p.yMin *= sizeMul; pool.p.yMax *= sizeMul
                val capMax = when (pool.p.kind) { 1 -> 6500; 2 -> 1200; 3, 4 -> 1500; 5 -> 800; 6 -> 1700; else -> 1200 }
                val capMin = when (pool.p.kind) { 1 -> 60; 2 -> 10; else -> 15 }
                val newN = (pool.p.targetN * densMul).roundToInt().coerceIn(capMin, capMax)
                if (newN != pool.p.targetN) {
                    pool.p.targetN = newN; pool.p.maxN = newN
                    while (pool.items.size < newN) pool.items.add(P())
                }
            }
        }
        Log.i("PrecipEngine", "Configured tag=${r.tag} pools=" + pools.entries.joinToString { "${it.key}:${it.value.p.targetN}" })
        for (pool in pools.values) {
            if (pool.p.kind == 11) pool.rng = Random(pool.p.seed.toLong())
            for (i in 0 until pool.p.targetN) {
                val p = pool.items[i]
                spawnParticle(pool, p, preRoll = true, time = 0f, blowSpeed = blowSpeed, blowAmt = blowAmt, fallDeg = fallDeg)
            }
        }
    }

    private fun spawnParticle(pool: Pool, p: P, preRoll: Boolean, time: Float, blowSpeed: Float, blowAmt: Float, fallDeg: Float) {
        val prm = pool.p
        val rng = pool.rng
        val pid = nextId++
        p.id = pid
        pool.spawnCounter++
        val seedBase = pid + prm.seed + simFrame

        val a = Math.toRadians((fallDeg + blowAmt * sin(blowSpeed * time)).toDouble()).toFloat()
        val sa = sin(a); val ca = cos(a)

        if (prm.kind == 9) {
            // Fringe persistent emitter-local particles
            val count = max(1, pool.p.targetN)
            val halfSpan = prm.lastHalfSpan
            val spacing = 2f * halfSpan / count
            val slot = pool.spawnCounter % count
            p.x = -halfSpan + spacing * slot
            p.udY = (rng.nextFloat() - 0.5f) * 6f
            p.y = 18f + p.udY
            p.z = 15f + (rng.nextFloat() - 0.5f) * prm.scaleZ * 2f
            p.vx = -1f; p.vy = 0f; p.vz = 0f
            p.life = 1e6f; p.age = if (preRoll) rng.nextFloat() * 100f else 0f
            p.sx = prm.xMin; p.sy = prm.xMin
            p.baseAngle = 0f
            p.phase = gscRand(seedBase, 0, 0x74a681d2.toInt()) * 6.2831855f - 3.1415927f
            val uc = gscRand(seedBase, 0, prm.colorC1)
            val r0 = prm.c0[0] + (prm.c1[0] - prm.c0[0]) * uc
            val g0 = prm.c0[1] + (prm.c1[1] - prm.c0[1]) * uc
            val b0 = prm.c0[2] + (prm.c1[2] - prm.c0[2]) * uc
            val a0 = prm.c0[3] + (prm.c1[3] - prm.c0[3]) * uc
            p.pr = r0 * a0; p.pg = g0 * a0; p.pb = b0 * a0; p.pa = a0
            p.frameT = tierFrameT(gscRand(seedBase, 0, 0xac564b05.toInt()), 6)
            p.angleVel = 0f
            return
        }

        var lx = (rng.nextFloat() - 0.5f) * 2f * prm.scaleX * (if (prm.sizeMode == 0 && prm.kind == 8) 1f else 0.5f)
        if (prm.kind == 8) lx = (rng.nextFloat() - 0.5f) * 2f * prm.scaleX
        val ly = (rng.nextFloat() - 0.5f) * prm.scaleY
        val lz = (rng.nextFloat() - 0.5f) * 2f * prm.scaleZ
        val ex = if (prm.offMode == 1) -prm.off * sa else prm.off * sa
        val ey = if (prm.offMode == 1) prm.off * ca else -prm.off * ca
        // Rotate local box offset by emitter orientation Rz(a)
        val px0 = ex + lx * ca - ly * sa
        val py0 = ey + lx * sa + ly * ca
        val pz0 = prm.zConst + lz

        val spd = prm.velMin + rng.nextFloat() * (prm.velMax - prm.velMin)
        var dx = sa
        var dy = -ca
        var dz = 0f
        val spr = prm.sprMin + rng.nextFloat() * (prm.sprMax - prm.sprMin)
        if (spr > 0.0005f) {
            val ct = cos(spr); val st = sin(spr)
            val phi = rng.nextFloat() * 6.2831855f
            // basis perpendicular to d=(dx,dy,0): u=(-dy,dx,0) normalized, w=(0,0,1)
            val ul = sqrt(dx * dx + dy * dy).let { if (it > 1e-5f) it else 1f }
            val ux = -dy / ul; val uy = dx / ul
            val cp = cos(phi) * st; val sp2 = sin(phi) * st
            dx = dx * ct + ux * cp
            dy = dy * ct + uy * cp
            dz = sp2
        }
        p.vx = dx * spd; p.vy = dy * spd; p.vz = dz * spd
        p.life = prm.lifeMin + rng.nextFloat() * (prm.lifeMax - prm.lifeMin)
        val initAge = if (preRoll) (p.life * ((pid % 97) / 97f)) else 0f
        p.age = initAge

        if (prm.kind == 11) {
            p.x = (rng.nextFloat() - 0.5f) * 2f * prm.scaleX
            p.y = (rng.nextFloat() - 0.5f) * 2f * prm.scaleY
            p.z = prm.zConst + (rng.nextFloat() - 0.5f) * 2f * prm.scaleZ
            p.vy = 0f; p.vz = 0f
            p.vx = prm.velMax + rng.nextFloat() * (prm.velMin - prm.velMax)
        } else {
            p.x = px0 + p.vx * initAge
            p.y = py0 + p.vy * initAge
            p.z = pz0 + p.vz * initAge
        }

        val uSize = rng.nextFloat()
        if (prm.sizeMode == 0) {
            val s = prm.xMin + uSize * (prm.xMax - prm.xMin)
            p.sx = s; p.sy = s
        } else {
            p.sx = prm.xMin + rng.nextFloat() * (prm.xMax - prm.xMin)
            p.sy = prm.yMin + rng.nextFloat() * (prm.yMax - prm.yMin)
        }

        p.baseAngle = if (prm.angleMode == 1) prm.fixedAngle else 0f
        p.angleVel = if (prm.angleMode == 2) prm.avMin + rng.nextFloat() * (prm.avMax - prm.avMin) else 0f

        p.rx = if (prm.quatMode == 1) (rng.nextFloat() * 2f - 1f) * prm.ex else 0f
        p.ry = if (prm.quatMode == 1) (rng.nextFloat() * 2f - 1f) * prm.ey else 0f
        p.rz = if (prm.quatMode == 1) (rng.nextFloat() * 2f - 1f) * prm.ez else 0f
        p.phase = rng.nextFloat() * 6.2831855f

        val uc = gscRand(seedBase, 0, prm.colorC1)
        val r0 = prm.c0[0] + (prm.c1[0] - prm.c0[0]) * uc
        val g0 = prm.c0[1] + (prm.c1[1] - prm.c0[1]) * uc
        val b0 = prm.c0[2] + (prm.c1[2] - prm.c0[2]) * uc
        val a0 = (prm.c0[3] + (prm.c1[3] - prm.c0[3]) * uc).coerceIn(0f, 1f)
        if (prm.kind == 11) {
            val aw = (a0 * 2.5f).coerceIn(0.3f, 0.9f)
            p.pr = r0 * aw; p.pg = g0 * aw; p.pb = b0 * aw; p.pa = aw
        } else {
            p.pr = r0 * a0; p.pg = g0 * a0; p.pb = b0 * a0; p.pa = a0
        }

        val tiers = prm.frameTiers
        val uF = gscRand(seedBase, 0, 0xac564b05.toInt())
        p.frameT = if (prm.fixedFrameK >= 0) (prm.fixedFrameK + 0.5f) / tiers else tierFrameT(uF, tiers)
    }

    private fun tierFrameT(u: Float, tiers: Int): Float =
        ((floor(tiers * u).toInt().coerceIn(0, tiers - 1)) + 1f) / tiers - (0.5f / tiers)

    fun render(
        r: WConfigPack.Resolved,
        time: Float,
        dt: Float,
        proj: FloatArray,
        camPos: FloatArray,
        surfW: Int,
        surfH: Int,
        rainVolMul: Float = 1f,
        snowVolMul: Float = 1f,
        windRealKmh: Float = 0f,
    ) {
        if (!glReady) onGlCreate()
        if (!glReady || prog == 0) return
        configure(r, rainVolMul, snowVolMul, windRealKmh)
        simFrame++

        val aspect = if (proj[0] != 0f && proj[5] != 0f) proj[5] / proj[0] else surfW.toFloat() / max(1, surfH).toFloat()
        val tanHalfFovY = if (proj[5] > 0.1f) 1f / proj[5] else 0.24f
        val stepDt = dt.coerceIn(0f, 0.08f)
        val fallDeg = r.f(WConfigLayout.F_particleFallAngle)
        val blowSpeed = r.f(WConfigLayout.F_blowingSpeed)
        val blowAmt = r.f(WConfigLayout.F_blowingAmount)
        val frF = r.f(WConfigLayout.F_fringeScaleFrequency)
        val frA = r.f(WConfigLayout.F_fringeScaleAmplitude)
        val frBase = r.f(WConfigLayout.F_fringeScale).coerceIn(3f, 40f)
        val frOffY = r.f(WConfigLayout.F_fringeOffsetY)
        val frAngRad = Math.toRadians(r.f(WConfigLayout.F_fringeAngularVelocity).toDouble()).toFloat()
        val frVel = r.f(WConfigLayout.F_fringeVelocity)
        val frEmSX = r.f(WConfigLayout.F_fringeEmitterScale).let { if (it > 4f) it else 49f }

        val order = drawOrderForTag(r.tag, r)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFuncSeparate(
            GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA,
            GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA,
        )
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glUseProgram(prog)
        GLES30.glBindVertexArray(vao)

        for (key in order) {
            val pool = pools[key] ?: continue
            val prm = pool.p
            if (prm.targetN <= 0) continue
            val activeN = min(prm.targetN, pool.items.size)
            if (activeN == 0) continue

            if (prm.kind == 9) {
                prm.lastHalfSpan = (camPos[2] - 15f) * tanHalfFovY * aspect * 1.4f
            }
            for (i in 0 until activeN) {
                val p = pool.items[i]
                if (prm.kind == 9) {
                    val halfSpan = prm.lastHalfSpan
                    var nx = p.x - frVel * 0.5f * stepDt
                    if (nx < -halfSpan) nx += 2f * halfSpan
                    if (nx > halfSpan) nx -= 2f * halfSpan
                    p.x = nx
                    p.y = frOffY - 2f + p.udY
                    p.sx = frBase
                    p.sy = frBase
                    p.baseAngle = 0f
                } else if (prm.kind == 11) {
                    p.age += stepDt
                    if (p.age >= p.life) {
                        spawnParticle(pool, p, false, time, blowSpeed, blowAmt, fallDeg)
                    } else {
                        p.x += p.vx * stepDt
                        val dist = (camPos[2] - p.z).coerceIn(15f, 400f)
                        val hh = dist * tanHalfFovY
                        val hw = hh * aspect
                        p.x = wrapRange(p.x, camPos[0] - hw - 2f, camPos[0] + hw + 2f)
                    }
                    p.frameT = ((10.75f + 17f * (p.age / p.life)) / 40f).coerceIn(0f, 1f)
                } else {
                    p.age += stepDt
                    if (p.age >= p.life) {
                        spawnParticle(pool, p, false, time, blowSpeed, blowAmt, fallDeg)
                    } else {
                        p.x += p.vx * stepDt
                        p.y += p.vy * stepDt
                        p.z += p.vz * stepDt
                        run {
                            val dist = (camPos[2] - p.z).coerceIn(15f, 400f)
                            val hh = dist * tanHalfFovY
                            val hw = hh * aspect
                            val mx = if (prm.kind == 8) p.sx * 0.5f else p.sx.coerceIn(2f, 18f)
                            val my = if (prm.kind == 8) p.sy * 0.5f else p.sy.coerceIn(4f, 30f)
                            p.x = wrapRange(p.x, camPos[0] - hw - mx, camPos[0] + hw + mx)
                            p.y = wrapRange(p.y, camPos[1] - hh - my, camPos[1] + hh + my)
                        }
                    }
                }
            }

            var list = pool.items
            var count = activeN
            if (prm.sortDepth) {
                val sub = ArrayList<P>(activeN)
                for (i in 0 until activeN) sub.add(pool.items[i])
                sub.sortBy { it.z }
                emitBatch(prm, sub, sub.size, time, proj, camPos, r)
            } else {
                emitBatch(prm, list, count, time, proj, camPos, r)
            }
        }
        GLES30.glBindVertexArray(0)
    }

    private fun drawOrderForTag(tag: Int, r: WConfigPack.Resolved): List<String> {
        val hasRain = r.rainEnabled
        val hasSnow = r.snowEnabled
        val hasSleet = r.sleetEnabled
        val hasHail = r.hailEnabled
        val hasFringe = r.fringeEnabled
        val hasNoise = pools.containsKey("noise")
        val out = ArrayList<String>(12)
        when {
            hasSleet && hasRain -> {
                out.add("rainBG")
                if (hasSleet) out.add("sleetBG")
                if (hasNoise) out.add("noise")
                if (hasFringe) out.add("fringe")
                out.add("rainFG")
                if (hasSleet) out.add("sleetFG")
            }
            hasSnow && hasHail -> {
                out.add("snowBG")
                out.add("snowFG")
                if (hasNoise) out.add("noise")
                if (hasFringe) out.add("fringe")
                out.add("hail")
            }
            hasSnow -> {
                if (hasRain) out.add("rainBG")
                out.add("snowBG")
                if (hasFringe && !hasRain) out.add("fringe")
                out.add("snowFG")
                if (hasFringe && hasRain) out.add("fringe")
                if (hasRain) out.add("rainFG")
                if (hasNoise) out.add("noise")
            }
            hasRain -> {
                out.add("rainBG")
                if (hasNoise) out.add("noise")
                if (hasFringe) out.add("fringe")
                out.add("rainFG")
                if (hasHail) out.add("hail")
            }
            else -> {
                if (hasHail) out.add("hail")
                if (hasSleet) out.add("sleetBG")
                if (hasSleet) out.add("sleetFG")
                if (hasFringe) out.add("fringe")
            }
        }
        if (r.foregroundParticlesEnabled) out.add("fgp")
        if (pools.containsKey("wind")) out.add("wind")
        if (hasNoise && !out.contains("noise")) out.add("noise")
        return out
    }

    private fun emitBatch(
        prm: Params,
        list: List<P>,
        count: Int,
        time: Float,
        proj: FloatArray,
        camPos: FloatArray,
        r: WConfigPack.Resolved,
    ) {
        val texId = texture(prm.tex)
        if (texId == 0) return
        val cols = max(1, Math.round(1f / prm.invFx))
        val rows = max(1, Math.round(1f / prm.invFy))
        val cx: FloatArray
        val cy: FloatArray
        when (prm.shape) {
            1 -> { cx = hexCX; cy = hexCY }
            2 -> { cx = octCX; cy = octCY }
            else -> { cx = quadCX; cy = quadCY }
        }
        val nv = cx.size
        val idxTris = (nv - 2) * 3

        var nFloats = 0
        val maxEmit = min(count, maxFloats / (idxTris * 9))
        for (i in 0 until maxEmit) {
            val p = list[i]
            val uLife = (p.age / p.life).coerceIn(0f, 1f)
            var op = 1f
            if (prm.fadeOut && uLife > 0.8f) op = ((1f - uLife) / 0.2f).coerceIn(0f, 1f)
            if (prm.kind == 9) {
                val span = prm.lastHalfSpan
                val edge = min(span - p.x, span + p.x)
                op = smoothstep(0f, 2.2f, edge)
            }
            if (op <= 0.001f) continue

            val sx = p.sx
            val sy = p.sy
            val angle = p.baseAngle + p.angleVel * p.age
            val ca = cos(angle); val sa = sin(angle)

            // Per-particle orientation basis
            var useStretch = prm.orient == 0 && prm.stretch > 0f
            var exx = 1f; var exy = 0f; var exz = 0f
            var evx = 0f; var evy = 1f; var evz = 0f
            var stretch = 1f
            if (useStretch) {
                val vx = p.vx; val vy = p.vy; val vz = p.vz
                val vl = sqrt(vx * vx + vy * vy + vz * vz)
                if (vl < 1e-4f) {
                    evx = 0f; evy = 1f; evz = 0f
                } else {
                    evx = vx / vl; evy = vy / vl; evz = vz / vl
                }
                val lxy = sqrt(evx * evx + evy * evy)
                if (lxy > 1e-4f) {
                    exx = evy / lxy; exy = -evx / lxy; exz = 0f
                } else {
                    exx = 1f; exy = 0f; exz = 0f
                }
                stretch = 1f + max(0f, prm.stretch * vl)
            }

            var qx = 0f; var qy = 0f; var qz = 0f; var qw = 1f
            if (prm.orient == 1 && prm.useQuat) {
                val quat = eulerZSpinQuat(p.rx, p.ry, p.rz + prm.spinZ * p.age)
                qx = quat[0]; qy = quat[1]; qz = quat[2]; qw = quat[3]
            }

            // Noise sway (gentle position turbulence)
            var nxOff = 0f; var nyOff = 0f
            if (prm.noiseIntensity > 0.05f) {
                val amp = (prm.noiseIntensity * 0.08f).coerceAtMost(6f)
                nxOff = sin(p.phase + p.age * 1.7f) * amp
                nyOff = cos(p.phase * 1.3f + p.age * 1.1f) * amp * 0.5f
            }

            val fidx = if (prm.frameMinusOne) 0 else {
                val tt = p.frameT.coerceIn(0f, 1f)
                floor((prm.fc * tt - 0.5f).coerceIn(0f, (prm.fc - 1).toFloat())).toInt()
            }
            val colIdx = fidx % cols
            val rowIdx = fidx / cols

            val cr: Float; val cg: Float; val cb: Float; val cA: Float
            if (prm.colorOverLife) {
                val u = uLife
                val aL = prm.c0[3] + (prm.c1[3] - prm.c0[3]) * u
                cr = (prm.c0[0] + (prm.c1[0] - prm.c0[0]) * u) * aL * op
                cg = (prm.c0[1] + (prm.c1[1] - prm.c0[1]) * u) * aL * op
                cb = (prm.c0[2] + (prm.c1[2] - prm.c0[2]) * u) * aL * op
                cA = aL * op
            } else {
                cr = p.pr * op; cg = p.pg * op; cb = p.pb * op; cA = p.pa * op
            }

            // Emit strip triangles: for k = 0..nv-3 -> (k, k+1, k+2)
            val basePx = p.x + nxOff
            val basePy = p.y + nyOff
            val basePz = p.z
            for (k in 0 until nv - 2) {
                for (j in k until k + 3) {
                    val ccx = cx[j]; val ccy = cy[j]
                    val uS = 0.5f * (ccx + 1f)
                    val vS = 0.5f * (1f - ccy)
                    val uTex = uS * prm.invFx + colIdx * prm.invFx
                    val vTex = vS * prm.invFy + rowIdx * prm.invFy

                    var ox: Float; var oy: Float; var oz: Float
                    if (prm.orient == 0) {
                        if (useStretch) {
                            val lx = ccx * sx; val ly = ccy * sy * stretch
                            ox = exx * lx + evx * ly
                            oy = exy * lx + evy * ly
                            oz = exz * lx + evz * ly
                        } else {
                            ox = ccx * sx; oy = ccy * sy; oz = 0f
                        }
                        if (angle != 0f) {
                            val rx0 = ox * ca - oy * sa
                            oy = ox * sa + oy * ca
                            ox = rx0
                        }
                    } else {
                        val lx = ccx * sx; val ly = ccy * sy
                        ox = lx * ca - ly * sa
                        oy = lx * sa + ly * ca
                        oz = 0f
                        if (prm.useQuat) {
                            // v' = v + 2*w*(q x v) + 2*(q x (q x v))
                            val tx = 2f * (qy * oz - qz * oy)
                            val ty = 2f * (qz * ox - qx * oz)
                            val tz = 2f * (qx * oy - qy * ox)
                            val rx0 = ox + qw * tx + (qy * tz - qz * ty)
                            val ry0 = oy + qw * ty + (qz * tx - qx * tz)
                            val rz0 = oz + qw * tz + (qx * ty - qy * tx)
                            ox = rx0; oy = ry0; oz = rz0
                        }
                    }
                    if (nFloats + 9 <= vertFloats.size) {
                        vertFloats[nFloats++] = basePx + ox
                        vertFloats[nFloats++] = basePy + oy
                        vertFloats[nFloats++] = basePz + oz
                        vertFloats[nFloats++] = uTex
                        vertFloats[nFloats++] = vTex
                        vertFloats[nFloats++] = cr
                        vertFloats[nFloats++] = cg
                        vertFloats[nFloats++] = cb
                        vertFloats[nFloats++] = cA
                    }
                }
            }
        }
        if (nFloats == 0) return
        uploadBuf.clear()
        uploadBuf.put(vertFloats, 0, nFloats)
        uploadBuf.position(0)
        uploadBuf.limit(nFloats)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glUniform1i(uTex, 0)
        GLES30.glUniform1i(uSingleCh, if (prm.singleCh) 1 else 0)
        GLES30.glUniformMatrix4fv(uProj, 1, false, proj, 0)
        GLES30.glUniform3f(uCamPos, camPos[0], camPos[1], camPos[2])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, nFloats * 4, uploadBuf, GLES30.GL_STREAM_DRAW)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, nFloats / 9)
    }

    private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun wrapRange(v: Float, lo: Float, hi: Float): Float {
        val span = hi - lo
        if (span <= 0.01f) return lo
        val m = (v - lo) % span
        return lo + (if (m < 0f) m + span else m)
    }

    private val qTmp = FloatArray(4)
    private fun eulerZSpinQuat(rx: Float, ry: Float, rz: Float): FloatArray {
        // Euler XYZ intrinsic -> q = qx * qy * qz
        val sx = sin(rx * 0.5f); val cx = cos(rx * 0.5f)
        val sy = sin(ry * 0.5f); val cy = cos(ry * 0.5f)
        val sz = sin(rz * 0.5f); val cz = cos(rz * 0.5f)
        // qx = (sx,0,0,cx), qy = (0,sy,0,cy)
        val x1 = sx * cy; val y1 = cx * sy; val z1 = -sx * sy; val w1 = cx * cy
        // multiply (x1,y1,z1,w1) * (0,0,sz,cz)
        qTmp[0] = x1 * cz + y1 * sz
        qTmp[1] = y1 * cz - x1 * sz
        qTmp[2] = z1 * cz + w1 * sz
        qTmp[3] = w1 * cz - z1 * sz
        return qTmp
    }

    private fun gscRand(seedBase: Int, extra: Int, c1: Int): Float {
        var w = (seedBase + extra) * 0x2c9277b5.toInt() + c1
        w = w xor (w ushr (4 + (w ushr 28)))
        w = w * 0x108ef2d9.toInt()
        w = (w ushr 31) xor (w ushr 9)
        return Float.fromBits(w or 0x3f800000.toInt()) - 1.0f
    }

    private fun texture(name: String): Int {
        textures[name]?.let { return it }
        return try {
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPremultiplied = false
                inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
            }
            val bmp = context.assets.open("weather_bg/apple/sprites/$name").use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return 0
            val ids = IntArray(1)
            GLES30.glGenTextures(1, ids, 0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ids[0])
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
            GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
            bmp.recycle()
            textures[name] = ids[0]
            ids[0]
        } catch (e: Exception) {
            Log.w("PrecipEngine", "Failed to load sprite $name", e)
            0
        }
    }

    private fun buildProgram(vsSrc: String, fsSrc: String): Int {
        fun comp(type: Int, src: String): Int {
            val s = GLES30.glCreateShader(type)
            GLES30.glShaderSource(s, src)
            GLES30.glCompileShader(s)
            val ok = IntArray(1)
            GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0)
            if (ok[0] != GLES30.GL_TRUE) {
                Log.e("PrecipEngine", "Shader compile error: " + GLES30.glGetShaderInfoLog(s))
                GLES30.glDeleteShader(s)
                return 0
            }
            return s
        }
        val v = comp(GLES30.GL_VERTEX_SHADER, vsSrc)
        val f = comp(GLES30.GL_FRAGMENT_SHADER, fsSrc)
        if (v == 0 || f == 0) return 0
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, v)
        GLES30.glAttachShader(p, f)
        GLES30.glLinkProgram(p)
        val ok = IntArray(1)
        GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0)
        GLES30.glDeleteShader(v)
        GLES30.glDeleteShader(f)
        if (ok[0] != GLES30.GL_TRUE) {
            Log.e("PrecipEngine", "Program link error: " + GLES30.glGetProgramInfoLog(p))
            GLES30.glDeleteProgram(p)
            return 0
        }
        return p
    }

    companion object {
        private const val ENABLE_WIND_LAYER = false

        private const val P_VS = """#version 300 es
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
        private const val P_FS = """#version 300 es
precision highp float;
in vec2 vUV;
in vec4 vColor;
uniform sampler2D uTex;
uniform int uSingleCh;
out vec4 fragColor;
vec3 s2l(vec3 c) {
    vec3 cl = max(c, vec3(0.0));
    return mix(cl / 12.921875, pow((cl + 0.055) / 1.055, vec3(2.4)), step(vec3(0.04045), cl));
}
vec3 l2s(vec3 c) {
    vec3 cl = max(c, vec3(0.0));
    vec3 lo = cl * 12.921875;
    vec3 hi = pow(cl, vec3(0.41650390625)) * 1.0546875 - 0.05499268;
    return mix(lo, hi, step(vec3(0.0031299591), cl));
}
void main() {
    vec4 tex = texture(uTex, vUV);
    vec3 linT = s2l(tex.rgb);
    vec4 c;
    if (uSingleCh == 1) {
        float ch = linT.r * tex.a;
        c = vec4(ch, ch, ch, ch) * vColor;
    } else {
        c = vec4(linT * tex.a, tex.a) * vColor;
    }
    if (c.a <= 0.0010004044) discard;
    vec3 rgbU = c.rgb / max(c.a, 1.52587890625e-5);
    fragColor = vec4(l2s(rgbU) * c.a, c.a);
}
"""
    }
}
