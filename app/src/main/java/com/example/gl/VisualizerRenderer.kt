package com.example.gl

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.util.Log
import com.example.model.AudioFrameSnapshot
import com.example.model.VisualizerPreset
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

class VisualizerRenderer(
    initialPreset: VisualizerPreset,
    private val snapshotSupplier: (AudioFrameSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile
    var targetPreset: VisualizerPreset = initialPreset

    @Volatile
    var snapImmediate: Boolean = false

    private var curZoom = initialPreset.zoom
    private var curRot = initialPreset.rot
    private var curWarpAmt = initialPreset.warpAmt
    private var curCx = initialPreset.cx
    private var curCy = initialPreset.cy
    private var curDecay = initialPreset.decay
    private var curHueShift = initialPreset.hueShift
    private var curChroma = initialPreset.chroma
    private var curKaleido = initialPreset.kaleido.toFloat()
    private var curGlow = initialPreset.glow
    private var curWaveScale = initialPreset.waveScale
    private var curWaveHue = initialPreset.waveHue
    private var curBeatZoom = initialPreset.beatZoom

    private val snapshot = AudioFrameSnapshot()
    private val audioTexBuffer: ByteBuffer = ByteBuffer.allocateDirect(512 * 2)

    private var warpProg = 0
    private var ribbonProg = 0
    private var blurProg = 0
    private var displayProg = 0

    private var quadVao = 0
    private var quadVbo = 0

    private var ribbonVao = 0
    private var ribbonVbo = 0
    private val ribbonFloats = FloatArray(MAX_RIBBON_VERTS * 4)
    private val ribbonByteBuf: FloatBuffer = ByteBuffer
        .allocateDirect(MAX_RIBBON_VERTS * 16)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    private var audioTex = 0

    private var fbA: FboTarget? = null
    private var fbB: FboTarget? = null
    private var bloomA: FboTarget? = null
    private var bloomB: FboTarget? = null
    private var ping = 0

    private var viewWidth = 1
    private var viewHeight = 1
    private var perfTime = 0f
    private var lastFrameNs = 0L

    // Cached Uniform Locations
    private var uWarpPrevTex = -1
    private var uWarpAudioTex = -1
    private var uWarpRes = -1
    private var uWarpTime = -1
    private var uWarpBass = -1
    private var uWarpMid = -1
    private var uWarpTreb = -1
    private var uWarpBeat = -1
    private var uWarpZoom = -1
    private var uWarpRot = -1
    private var uWarpAmt = -1
    private var uWarpMode = -1
    private var uWarpCenter = -1
    private var uWarpDecay = -1
    private var uWarpHueShift = -1
    private var uWarpChroma = -1
    private var uWarpKaleido = -1
    private var uWarpShaderStyle = -1
    private var uWarpBeatZoom = -1

    private var uRibbonTime = -1
    private var uRibbonHue = -1
    private var uRibbonAlpha = -1
    private var uRibbonBeat = -1

    private var uBlurTex = -1
    private var uBlurDir = -1

    private var uDispMainTex = -1
    private var uDispBloomTex = -1
    private var uDispGlow = -1
    private var uDispBeat = -1

    private class FboTarget(val fbo: Int, val tex: Int, val w: Int, val h: Int)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glClearColor(0.02f, 0.025f, 0.05f, 1f)

        warpProg = createProgram(QUAD_VERT_SRC, WARP_FRAG_SRC)
        ribbonProg = createProgram(RIBBON_VERT_SRC, RIBBON_FRAG_SRC)
        blurProg = createProgram(QUAD_VERT_SRC, BLUR_FRAG_SRC)
        displayProg = createProgram(QUAD_VERT_SRC, DISPLAY_FRAG_SRC)

        cacheUniforms()
        createGeometry()
        createAudioTexture()

        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewWidth = width.coerceAtLeast(1)
        viewHeight = height.coerceAtLeast(1)
        allocateFramebuffers(viewWidth, viewHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs
        perfTime += dt

        snapshotSupplier(snapshot)
        lerpParameters(dt)

        val srcFb = if (ping == 0) fbA else fbB
        val dstFb = if (ping == 0) fbB else fbA
        val bA = bloomA
        val bB = bloomB
        if (srcFb == null || dstFb == null || bA == null || bB == null) return
        ping = 1 - ping

        // Upload 512x2 audio texture (row 0 = waveform, row 1 = fft)
        audioTexBuffer.position(0)
        audioTexBuffer.put(snapshot.waveBytes, 0, 512)
        audioTexBuffer.put(snapshot.freqBytes, 0, 512)
        audioTexBuffer.position(0)

        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, audioTex)
        GLES30.glTexSubImage2D(
            GLES30.GL_TEXTURE_2D, 0, 0, 0, 512, 2,
            GLES30.GL_RED, GLES30.GL_UNSIGNED_BYTE, audioTexBuffer
        )

        val target = targetPreset

        // 1) Feedback + Warp pass -> dstFb
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, dstFb.fbo)
        GLES30.glViewport(0, 0, dstFb.w, dstFb.h)
        GLES30.glDisable(GLES30.GL_BLEND)

        GLES30.glUseProgram(warpProg)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, srcFb.tex)
        GLES30.glUniform1i(uWarpPrevTex, 0)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, audioTex)
        GLES30.glUniform1i(uWarpAudioTex, 1)

        GLES30.glUniform2f(uWarpRes, dstFb.w.toFloat(), dstFb.h.toFloat())
        GLES30.glUniform1f(uWarpTime, perfTime)
        GLES30.glUniform1f(uWarpBass, snapshot.bass)
        GLES30.glUniform1f(uWarpMid, snapshot.mid)
        GLES30.glUniform1f(uWarpTreb, snapshot.treb)
        GLES30.glUniform1f(uWarpBeat, snapshot.beat)

        GLES30.glUniform1f(uWarpZoom, curZoom)
        GLES30.glUniform1f(uWarpRot, curRot)
        GLES30.glUniform1f(uWarpAmt, curWarpAmt)
        GLES30.glUniform1f(uWarpMode, target.warpMode.toFloat())
        GLES30.glUniform2f(uWarpCenter, curCx, curCy)
        GLES30.glUniform1f(uWarpDecay, curDecay)
        GLES30.glUniform1f(uWarpHueShift, curHueShift)
        GLES30.glUniform1f(uWarpChroma, curChroma)
        GLES30.glUniform1f(uWarpKaleido, curKaleido)
        GLES30.glUniform1f(uWarpShaderStyle, target.shaderStyle.toFloat())
        GLES30.glUniform1f(uWarpBeatZoom, curBeatZoom)

        GLES30.glBindVertexArray(quadVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        // 2) Additive glowing waveforms & beat shapes -> dstFb
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        renderWaveformsAndShapes(target)
        GLES30.glDisable(GLES30.GL_BLEND)

        // 3) Two-pass quarter-resolution Bloom
        GLES30.glUseProgram(blurProg)
        GLES30.glBindVertexArray(quadVao)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bA.fbo)
        GLES30.glViewport(0, 0, bA.w, bA.h)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, dstFb.tex)
        GLES30.glUniform1i(uBlurTex, 0)
        GLES30.glUniform2f(uBlurDir, 1.6f / bA.w.toFloat(), 0f)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bB.fbo)
        GLES30.glViewport(0, 0, bB.w, bB.h)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bA.tex)
        GLES30.glUniform2f(uBlurDir, 0f, 1.6f / bB.h.toFloat())
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        // 4) Final tone-mapped composite -> screen
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, viewWidth, viewHeight)
        GLES30.glUseProgram(displayProg)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, dstFb.tex)
        GLES30.glUniform1i(uDispMainTex, 0)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bB.tex)
        GLES30.glUniform1i(uDispBloomTex, 1)

        GLES30.glUniform1f(uDispGlow, curGlow)
        GLES30.glUniform1f(uDispBeat, snapshot.beat)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        GLES30.glBindVertexArray(0)
    }

    private fun lerpParameters(dt: Float) {
        val t = targetPreset
        if (snapImmediate) {
            curZoom = t.zoom
            curRot = t.rot
            curWarpAmt = t.warpAmt
            curCx = t.cx
            curCy = t.cy
            curDecay = t.decay
            curHueShift = t.hueShift
            curChroma = t.chroma
            curKaleido = t.kaleido.toFloat()
            curGlow = t.glow
            curWaveScale = t.waveScale
            curWaveHue = t.waveHue
            curBeatZoom = t.beatZoom
            snapImmediate = false
            return
        }
        val k = 1.0f - exp(-dt * 2.4f)
        curZoom += (t.zoom - curZoom) * k
        curRot += (t.rot - curRot) * k
        curWarpAmt += (t.warpAmt - curWarpAmt) * k
        curCx += (t.cx - curCx) * k
        curCy += (t.cy - curCy) * k
        curDecay += (t.decay - curDecay) * k
        curHueShift += (t.hueShift - curHueShift) * k
        curChroma += (t.chroma - curChroma) * k
        curKaleido += (t.kaleido.toFloat() - curKaleido) * k
        curGlow += (t.glow - curGlow) * k
        curWaveScale += (t.waveScale - curWaveScale) * k
        curWaveHue += (t.waveHue - curWaveHue) * k
        curBeatZoom += (t.beatZoom - curBeatZoom) * k
    }

    private fun renderWaveformsAndShapes(preset: VisualizerPreset) {
        val aspect = viewWidth.toFloat() / viewHeight.coerceAtLeast(1).toFloat()
        val wm = preset.waveMode
        val scale = curWaveScale * (0.85f + snapshot.bass * 0.55f)
        val n = 150
        val ptsX = FloatArray(n)
        val ptsY = FloatArray(n)

        when (wm) {
            0 -> {
                for (i in 0 until n) {
                    val idx = ((i.toFloat() / (n - 1)) * 511f).toInt().coerceIn(0, 511)
                    val s = ((snapshot.waveBytes[idx].toInt() and 0xFF) - 128) / 128f
                    ptsX[i] = (i.toFloat() / (n - 1)) * 1.68f - 0.84f
                    ptsY[i] = s * scale + sin(perfTime * 1.4f + i * 0.05f) * 0.05f
                }
                drawRibbon(ptsX, ptsY, n, 0.022f + snapshot.beat * 0.015f, 0.85f, curWaveHue, closed = false)
            }
            1 -> {
                for (i in 0 until n) {
                    val idx = ((i.toFloat() / n) * 511f).toInt().coerceIn(0, 511)
                    val s = ((snapshot.waveBytes[idx].toInt() and 0xFF) - 128) / 128f
                    val ang = (i.toFloat() / n) * (PI.toFloat() * 2f) + perfTime * 0.35f
                    val rad = 0.36f + snapshot.bass * 0.14f + s * scale * 0.72f
                    ptsX[i] = cos(ang) * rad / aspect
                    ptsY[i] = sin(ang) * rad
                }
                drawRibbon(ptsX, ptsY, n, 0.024f + snapshot.beat * 0.016f, 0.85f, curWaveHue, closed = true)
            }
            2 -> {
                for (strand in 0..1) {
                    for (i in 0 until n) {
                        val idx = ((i.toFloat() / n) * 511f).toInt().coerceIn(0, 511)
                        val s = ((snapshot.waveBytes[idx].toInt() and 0xFF) - 128) / 128f
                        val u = i.toFloat() / (n - 1)
                        val ang = u * (PI.toFloat() * 4f) + perfTime * 1.6f + strand * PI.toFloat()
                        val rad = 0.08f + u * 0.65f + s * scale * 0.5f
                        ptsX[i] = cos(ang) * rad / aspect
                        ptsY[i] = sin(ang) * rad
                    }
                    drawRibbon(ptsX, ptsY, n, 0.019f, 0.78f, curWaveHue + strand * 0.45f, closed = false)
                }
            }
            3 -> {
                val rays = 44
                val rx = FloatArray(2)
                val ry = FloatArray(2)
                for (i in 0 until rays) {
                    val fIdx = (i * 3).coerceIn(0, 511)
                    val mag = ((snapshot.freqBytes[fIdx].toInt() and 0xFF) / 255f) * scale * 1.45f
                    val ang = (i.toFloat() / rays) * (PI.toFloat() * 2f) + perfTime * 0.25f
                    val r0 = 0.16f + snapshot.beat * 0.06f
                    val r1 = r0 + 0.06f + mag
                    rx[0] = cos(ang) * r0 / aspect
                    ry[0] = sin(ang) * r0
                    rx[1] = cos(ang) * r1 / aspect
                    ry[1] = sin(ang) * r1
                    drawRibbon(rx, ry, 2, 0.018f, 0.72f, curWaveHue + i.toFloat() / rays * 0.3f, closed = false)
                }
            }
            4 -> {
                for (i in 0 until n) {
                    val i1 = ((i.toFloat() / n) * 380f).toInt().coerceIn(0, 511)
                    val i2 = (i1 + 96) % 512
                    val sx = ((snapshot.waveBytes[i1].toInt() and 0xFF) - 128) / 128f
                    val sy = ((snapshot.waveBytes[i2].toInt() and 0xFF) - 128) / 128f
                    val ang = (i.toFloat() / n) * (PI.toFloat() * 2f)
                    ptsX[i] = (cos(ang * 2f + perfTime * 0.7f) * 0.28f + sx * scale * 0.9f) / aspect
                    ptsY[i] = sin(ang * 3f - perfTime * 0.5f) * 0.28f + sy * scale * 0.9f
                }
                drawRibbon(ptsX, ptsY, n, 0.02f, 0.82f, curWaveHue, closed = true)
            }
            else -> {
                val sides = 6f
                val sector = (PI.toFloat() * 2f) / sides
                val halfSector = PI.toFloat() / sides
                for (i in 0 until n) {
                    val idx = ((i.toFloat() / n) * 511f).toInt().coerceIn(0, 511)
                    val s = ((snapshot.waveBytes[idx].toInt() and 0xFF) - 128) / 128f
                    val ang = (i.toFloat() / n) * (PI.toFloat() * 2f) + perfTime * 0.4f
                    val modAng = ((ang % sector) + sector) % sector
                    val poly = cos(halfSector) / cos(modAng - halfSector).coerceAtLeast(0.25f)
                    val rad = 0.34f * poly + s * scale * 0.5f
                    ptsX[i] = cos(ang) * rad / aspect
                    ptsY[i] = sin(ang) * rad
                }
                drawRibbon(ptsX, ptsY, n, 0.022f, 0.85f, curWaveHue, closed = true)
            }
        }

        // Beat-triggered custom geometric pulse shape
        val sm = preset.shapeMode
        if (sm > 0 && (snapshot.beat > 0.14f || sm >= 2)) {
            val sides = when (sm) {
                1 -> 32
                2 -> 6
                else -> 4
            }
            val sx = FloatArray(sides)
            val sy = FloatArray(sides)
            val rad = 0.14f + snapshot.beat * 0.36f + sin(perfTime * 2.0f) * 0.04f
            val rot = perfTime * (if (sm == 3) -1.1f else 0.7f)
            for (i in 0 until sides) {
                val a = (i.toFloat() / sides) * (PI.toFloat() * 2f) + rot
                sx[i] = cos(a) * rad / aspect
                sy[i] = sin(a) * rad
            }
            drawRibbon(
                sx, sy, sides,
                0.015f + snapshot.beat * 0.015f,
                0.35f + snapshot.beat * 0.55f,
                curWaveHue + 0.5f,
                closed = true
            )
        }
    }

    private fun drawRibbon(
        ptsX: FloatArray,
        ptsY: FloatArray,
        count: Int,
        thickness: Float,
        alpha: Float,
        hue: Float,
        closed: Boolean
    ) {
        if (count < 2) return
        val aspect = viewWidth.toFloat() / viewHeight.coerceAtLeast(1).toFloat()
        val total = if (closed) count + 1 else count
        var v = 0

        for (i in 0 until total) {
            if (v + 2 > MAX_RIBBON_VERTS) break
            val curIdx = i % count
            val prevIdx = (i - 1 + count) % count
            val nextIdx = (i + 1) % count
            val dx = when {
                i == 0 && !closed -> ptsX[nextIdx] - ptsX[curIdx]
                i == count - 1 && !closed -> ptsX[curIdx] - ptsX[prevIdx]
                else -> ptsX[nextIdx] - ptsX[prevIdx]
            }
            val dy = when {
                i == 0 && !closed -> ptsY[nextIdx] - ptsY[curIdx]
                i == count - 1 && !closed -> ptsY[curIdx] - ptsY[prevIdx]
                else -> ptsY[nextIdx] - ptsY[prevIdx]
            }
            val len = hypot(dx, dy).coerceAtLeast(1e-4f)
            val nx = (-dy / len) * thickness / aspect
            val ny = (dx / len) * thickness
            val t = i.toFloat() / (total - 1).coerceAtLeast(1)

            val b0 = v * 4
            ribbonFloats[b0 + 0] = ptsX[curIdx] + nx
            ribbonFloats[b0 + 1] = ptsY[curIdx] + ny
            ribbonFloats[b0 + 2] = 1.0f
            ribbonFloats[b0 + 3] = t
            v++

            val b1 = v * 4
            ribbonFloats[b1 + 0] = ptsX[curIdx] - nx
            ribbonFloats[b1 + 1] = ptsY[curIdx] - ny
            ribbonFloats[b1 + 2] = -1.0f
            ribbonFloats[b1 + 3] = t
            v++
        }

        GLES30.glUseProgram(ribbonProg)
        GLES30.glUniform1f(uRibbonTime, perfTime)
        GLES30.glUniform1f(uRibbonHue, hue)
        GLES30.glUniform1f(uRibbonAlpha, alpha)
        GLES30.glUniform1f(uRibbonBeat, snapshot.beat)

        ribbonByteBuf.position(0)
        ribbonByteBuf.put(ribbonFloats, 0, v * 4)
        ribbonByteBuf.position(0)

        GLES30.glBindVertexArray(ribbonVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ribbonVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, v * 16, ribbonByteBuf)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, v)
        GLES30.glBindVertexArray(0)
    }

    private fun cacheUniforms() {
        uWarpPrevTex = GLES30.glGetUniformLocation(warpProg, "uPrevTex")
        uWarpAudioTex = GLES30.glGetUniformLocation(warpProg, "uAudioTex")
        uWarpRes = GLES30.glGetUniformLocation(warpProg, "uRes")
        uWarpTime = GLES30.glGetUniformLocation(warpProg, "uTime")
        uWarpBass = GLES30.glGetUniformLocation(warpProg, "uBass")
        uWarpMid = GLES30.glGetUniformLocation(warpProg, "uMid")
        uWarpTreb = GLES30.glGetUniformLocation(warpProg, "uTreb")
        uWarpBeat = GLES30.glGetUniformLocation(warpProg, "uBeat")
        uWarpZoom = GLES30.glGetUniformLocation(warpProg, "uZoom")
        uWarpRot = GLES30.glGetUniformLocation(warpProg, "uRot")
        uWarpAmt = GLES30.glGetUniformLocation(warpProg, "uWarpAmt")
        uWarpMode = GLES30.glGetUniformLocation(warpProg, "uWarpMode")
        uWarpCenter = GLES30.glGetUniformLocation(warpProg, "uCenter")
        uWarpDecay = GLES30.glGetUniformLocation(warpProg, "uDecay")
        uWarpHueShift = GLES30.glGetUniformLocation(warpProg, "uHueShift")
        uWarpChroma = GLES30.glGetUniformLocation(warpProg, "uChroma")
        uWarpKaleido = GLES30.glGetUniformLocation(warpProg, "uKaleido")
        uWarpShaderStyle = GLES30.glGetUniformLocation(warpProg, "uShaderStyle")
        uWarpBeatZoom = GLES30.glGetUniformLocation(warpProg, "uBeatZoom")

        uRibbonTime = GLES30.glGetUniformLocation(ribbonProg, "uTime")
        uRibbonHue = GLES30.glGetUniformLocation(ribbonProg, "uHue")
        uRibbonAlpha = GLES30.glGetUniformLocation(ribbonProg, "uAlpha")
        uRibbonBeat = GLES30.glGetUniformLocation(ribbonProg, "uBeat")

        uBlurTex = GLES30.glGetUniformLocation(blurProg, "uTex")
        uBlurDir = GLES30.glGetUniformLocation(blurProg, "uDir")

        uDispMainTex = GLES30.glGetUniformLocation(displayProg, "uMainTex")
        uDispBloomTex = GLES30.glGetUniformLocation(displayProg, "uBloomTex")
        uDispGlow = GLES30.glGetUniformLocation(displayProg, "uGlow")
        uDispBeat = GLES30.glGetUniformLocation(displayProg, "uBeat")
    }

    private fun createGeometry() {
        val vaoArr = IntArray(1)
        val vboArr = IntArray(1)

        // Fullscreen Quad VAO + VBO
        val quadData = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        val quadBuf = ByteBuffer.allocateDirect(quadData.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(quadData)
                position(0)
            }
        GLES30.glGenVertexArrays(1, vaoArr, 0)
        GLES30.glGenBuffers(1, vboArr, 0)
        quadVao = vaoArr[0]
        quadVbo = vboArr[0]
        GLES30.glBindVertexArray(quadVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, quadData.size * 4, quadBuf, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, 0)

        // Dynamic Ribbon VAO + VBO
        GLES30.glGenVertexArrays(1, vaoArr, 0)
        GLES30.glGenBuffers(1, vboArr, 0)
        ribbonVao = vaoArr[0]
        ribbonVbo = vboArr[0]
        GLES30.glBindVertexArray(ribbonVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ribbonVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, MAX_RIBBON_VERTS * 16, null, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 1, GLES30.GL_FLOAT, false, 16, 8)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, 16, 12)

        GLES30.glBindVertexArray(0)
    }

    private fun createAudioTexture() {
        val texArr = IntArray(1)
        GLES30.glGenTextures(1, texArr, 0)
        audioTex = texArr[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, audioTex)
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_R8, 512, 2, 0,
            GLES30.GL_RED, GLES30.GL_UNSIGNED_BYTE, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
    }

    private fun allocateFramebuffers(w: Int, h: Int) {
        listOfNotNull(fbA, fbB, bloomA, bloomB).forEach { target ->
            GLES30.glDeleteFramebuffers(1, intArrayOf(target.fbo), 0)
            GLES30.glDeleteTextures(1, intArrayOf(target.tex), 0)
        }
        // Cap internal feedback buffer slightly on ultra-high-DPI screens to sustain smooth 60fps
        val scale = if (w * h > 1920 * 1200) 0.75f else 1.0f
        val fw = (w * scale).toInt().coerceAtLeast(320)
        val fh = (h * scale).toInt().coerceAtLeast(240)
        fbA = createFbo(fw, fh)
        fbB = createFbo(fw, fh)
        bloomA = createFbo((fw / 4).coerceAtLeast(128), (fh / 4).coerceAtLeast(128))
        bloomB = createFbo((fw / 4).coerceAtLeast(128), (fh / 4).coerceAtLeast(128))
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private fun createFbo(w: Int, h: Int): FboTarget {
        val texArr = IntArray(1)
        val fboArr = IntArray(1)
        GLES30.glGenTextures(1, texArr, 0)
        val tex = texArr[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0,
            GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glGenFramebuffers(1, fboArr, 0)
        val fbo = fboArr[0]
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo)
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
            GLES30.GL_TEXTURE_2D, tex, 0
        )
        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        if (status != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            Log.e(TAG, "Framebuffer incomplete: $status")
        }
        GLES30.glViewport(0, 0, w, h)
        GLES30.glClearColor(0f, 0f, 0f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        return FboTarget(fbo, tex, w, h)
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val info = GLES30.glGetShaderInfoLog(shader)
            GLES30.glDeleteShader(shader)
            throw IllegalStateException("Shader compile error: $info")
        }
        return shader
    }

    private fun createProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fsSrc)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val status = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val info = GLES30.glGetProgramInfoLog(prog)
            GLES30.glDeleteProgram(prog)
            throw IllegalStateException("Program link error: $info")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    companion object {
        private const val TAG = "VisualizerRenderer"
        private const val MAX_RIBBON_VERTS = 2048

        private const val QUAD_VERT_SRC = """#version 300 es
precision highp float;
layout(location = 0) in vec2 aPos;
out vec2 vUv;
void main() {
    vUv = aPos * 0.5 + 0.5;
    gl_Position = vec4(aPos, 0.0, 1.0);
}"""

        private const val WARP_FRAG_SRC = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uPrevTex;
uniform sampler2D uAudioTex;
uniform vec2 uRes;
uniform float uTime;
uniform float uBass;
uniform float uMid;
uniform float uTreb;
uniform float uBeat;

uniform float uZoom;
uniform float uRot;
uniform float uWarpAmt;
uniform float uWarpMode;
uniform vec2 uCenter;
uniform float uDecay;
uniform float uHueShift;
uniform float uChroma;
uniform float uKaleido;
uniform float uShaderStyle;
uniform float uBeatZoom;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

vec3 hueRotate(vec3 col, float a) {
    const vec3 k = vec3(0.57735);
    float c = cos(a);
    float s = sin(a);
    return col * c + cross(k, col) * s + k * dot(k, col) * (1.0 - c);
}

vec2 mirrorWrap(vec2 uv) {
    vec2 m = mod(uv, 2.0);
    return 1.0 - abs(m - 1.0);
}

void main() {
    float aspect = uRes.x / max(1.0, uRes.y);
    vec2 p = (vUv - 0.5 - uCenter);
    p.x *= aspect;

    if (uKaleido >= 1.5) {
        float ang = atan(p.y, p.x);
        float rad = length(p);
        float seg = 6.2831853 / floor(uKaleido + 0.5);
        ang = mod(ang, seg);
        ang = abs(ang - seg * 0.5);
        p = vec2(cos(ang), sin(ang)) * rad;
    }

    float r = length(p);
    float a = atan(p.y, p.x);

    float z = uZoom + uBeat * uBeatZoom + (uBass - 0.3) * 0.012;
    float rot = uRot + (uTreb - 0.2) * 0.008;
    float cs = cos(rot), sn = sin(rot);
    vec2 q = mat2(cs, -sn, sn, cs) * (p / max(0.75, z));

    vec2 warp = vec2(0.0);
    float wm = floor(uWarpMode + 0.5);
    if (wm < 0.5) {
        warp.x = sin(q.y * 5.2 + uTime * 1.4) + cos(q.x * 3.7 - uTime * 1.1);
        warp.y = cos(q.x * 4.8 - uTime * 1.3) + sin(q.y * 4.1 + uTime * 0.9);
    } else if (wm < 1.5) {
        float wave = sin(r * 12.0 - uTime * 3.5 + uBass * 4.0);
        warp = normalize(q + 1e-4) * wave * 0.8;
    } else if (wm < 2.5) {
        float petal = sin(a * 6.0 + uTime * 1.5) * cos(r * 8.0 - uTime * 2.0);
        warp = vec2(cos(a + petal), sin(a + petal)) * 0.7;
    } else if (wm < 3.5) {
        float sw = 1.6 / (r + 0.25);
        warp = vec2(-q.y, q.x) * sw * (0.6 + uMid);
    } else if (wm < 4.5) {
        warp.x = sin(q.y * 14.0 + uTime * 2.5) * 0.45;
        warp.y = sin(q.x * 14.0 - uTime * 2.1) * 0.45;
    } else {
        warp = vec2(q.x * q.x - q.y * q.y, 2.0 * q.x * q.y) * 1.5;
    }

    q += warp * uWarpAmt * (0.7 + uMid * 0.9);

    q.x /= aspect;
    vec2 sampleUv = mirrorWrap(q + 0.5 + uCenter);

    vec2 dir = normalize(vUv - 0.5 + 1e-4) * uChroma * (0.4 + uBeat * 1.4 + uTreb);
    float cr = texture(uPrevTex, mirrorWrap(sampleUv + dir)).r;
    float cg = texture(uPrevTex, sampleUv).g;
    float cb = texture(uPrevTex, mirrorWrap(sampleUv - dir)).b;

    vec2 px = 1.0 / uRes;
    vec3 blur = (
        texture(uPrevTex, mirrorWrap(sampleUv + vec2(px.x, 0.0))).rgb +
        texture(uPrevTex, mirrorWrap(sampleUv - vec2(px.x, 0.0))).rgb +
        texture(uPrevTex, mirrorWrap(sampleUv + vec2(0.0, px.y))).rgb +
        texture(uPrevTex, mirrorWrap(sampleUv - vec2(0.0, px.y))).rgb
    ) * 0.25;

    vec3 col = mix(vec3(cr, cg, cb), blur, 0.24);
    col = hueRotate(col, uHueShift + uBeat * 0.03);
    col *= uDecay;

    float st = floor(uShaderStyle + 0.5);
    if (st > 0.5 && st < 1.5) {
        col = pow(max(col, 0.0), vec3(0.97)) * 1.015;
    } else if (st >= 1.5 && st < 2.5) {
        float lum = dot(col, vec3(0.299, 0.587, 0.114));
        col += vec3(sin(lum * 8.0 + uTime), cos(lum * 6.0), sin(lum * 10.0)) * 0.008 * lum;
    } else if (st >= 2.5 && st < 3.5) {
        float gx = smoothstep(0.96, 1.0, abs(sin(p.x * 16.0)));
        float gy = smoothstep(0.96, 1.0, abs(sin(p.y * 16.0)));
        col += vec3(0.05, 0.16, 0.24) * (gx + gy) * (0.08 + uBeat * 0.25);
    } else if (st >= 3.5 && st < 4.5) {
        col = mix(col, col * col * 1.35, 0.06);
    } else if (st >= 4.5) {
        col += vec3(0.012, 0.004, -0.004) * length(col) * (0.4 + uBass);
    }

    col *= 1.0 - smoothstep(0.75, 1.45, length(vUv - 0.5)) * 0.025;

    float dither = (hash21(vUv * uRes + fract(uTime) * 100.0) - 0.5) / 255.0;
    col = clamp(col - abs(dither) * 0.75, 0.0, 1.0);

    fragColor = vec4(col, 1.0);
}"""

        private const val RIBBON_VERT_SRC = """#version 300 es
precision highp float;
layout(location = 0) in vec2 aPos;
layout(location = 1) in float aEdge;
layout(location = 2) in float aT;
out float vEdge;
out float vT;
void main() {
    vEdge = aEdge;
    vT = aT;
    gl_Position = vec4(aPos, 0.0, 1.0);
}"""

        private const val RIBBON_FRAG_SRC = """#version 300 es
precision highp float;
in float vEdge;
in float vT;
out vec4 fragColor;

uniform float uTime;
uniform float uHue;
uniform float uAlpha;
uniform float uBeat;

vec3 hsl2rgb(vec3 c) {
    vec3 rgb = clamp(abs(mod(c.x * 6.0 + vec3(0.0, 4.0, 2.0), 6.0) - 3.0) - 1.0, 0.0, 1.0);
    return c.z + c.y * (rgb - 0.5) * (1.0 - abs(2.0 * c.z - 1.0));
}

void main() {
    float dist = abs(vEdge);
    float core = exp(-dist * dist * 5.0);
    float halo = exp(-dist * dist * 1.5) * 0.45;
    float intensity = core + halo;

    float h = fract(uHue + vT * 0.35 + uTime * 0.06);
    vec3 col = hsl2rgb(vec3(h, 0.92, 0.58 + core * 0.32));
    fragColor = vec4(col * (1.0 + uBeat * 0.5), intensity * uAlpha);
}"""

        private const val BLUR_FRAG_SRC = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uTex;
uniform vec2 uDir;
void main() {
    vec3 sum = vec3(0.0);
    sum += texture(uTex, vUv - uDir * 3.0).rgb * 0.09;
    sum += texture(uTex, vUv - uDir * 2.0).rgb * 0.15;
    sum += texture(uTex, vUv - uDir * 1.0).rgb * 0.20;
    sum += texture(uTex, vUv).rgb * 0.24;
    sum += texture(uTex, vUv + uDir * 1.0).rgb * 0.20;
    sum += texture(uTex, vUv + uDir * 2.0).rgb * 0.15;
    sum += texture(uTex, vUv + uDir * 3.0).rgb * 0.09;
    fragColor = vec4(sum * 0.88, 1.0);
}"""

        private const val DISPLAY_FRAG_SRC = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uMainTex;
uniform sampler2D uBloomTex;
uniform float uGlow;
uniform float uBeat;
void main() {
    vec3 base = texture(uMainTex, vUv).rgb;
    vec3 bloom = texture(uBloomTex, vUv).rgb;
    vec3 col = base + bloom * uGlow * (0.85 + uBeat * 0.35);
    col = col / (1.0 + col * 0.38);
    col = pow(max(col, 0.0), vec3(0.95));
    fragColor = vec4(col, 1.0);
}"""
    }
}
