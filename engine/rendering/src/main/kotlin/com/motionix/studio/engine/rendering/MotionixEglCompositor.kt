package com.motionix.studio.engine.rendering

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLUtils
import android.view.Surface
import com.motionix.studio.core.common.AppResult
import com.motionix.studio.core.common.CubeLutData
import com.motionix.studio.core.common.CubeLutParser
import com.motionix.studio.core.projectmodel.AnimatableProperty
import com.motionix.studio.core.projectmodel.BlendMode
import com.motionix.studio.core.projectmodel.Clip
import com.motionix.studio.core.projectmodel.ClipType
import com.motionix.studio.core.projectmodel.ColorGradeSpec
import com.motionix.studio.core.projectmodel.CurvePoint
import com.motionix.studio.core.projectmodel.MaskType
import com.motionix.studio.core.projectmodel.Project
import com.motionix.studio.core.projectmodel.TrackType
import com.motionix.studio.engine.timeline.EvaluatedClipFrame
import com.motionix.studio.engine.timeline.RenderFramePlan
import java.io.File
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class FrameScopeData(
    val lumaBins: FloatArray,
    val redBins: FloatArray,
    val greenBins: FloatArray,
    val blueBins: FloatArray
)

/**
 * Real OpenGL ES 3.0+ EGL Compositor executing identical shader DAG passes for BOTH
 * real-time Preview Surfaces and zero-copy MediaCodec InputSurface 4K Export.
 */
class MotionixEglCompositor(private val context: Context) {

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglConfig: EGLConfig? = null
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    private var surfaceWidth = 1080
    private var surfaceHeight = 1920

    private var quadVbo = 0
    private var progClipProcess = 0
    private var progBlend = 0
    private var progTransition = 0

    // Ping-pong FBOs
    private var fboAccumA = 0
    private var texAccumA = 0
    private var fboAccumB = 0
    private var texAccumB = 0
    private var fboClip = 0
    private var texClip = 0
    private var fboTrans = 0
    private var texTrans = 0

    private val lut3dTextureCache = HashMap<String, Int>()
    private val imageTextureCache = HashMap<String, Int>()
    private val retrieverCache = HashMap<String, MediaMetadataRetriever>()

    private val quadData: FloatBuffer = ByteBuffer.allocateDirect(4 * 4 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(
                floatArrayOf(
                    -1f, -1f, 0f, 1f,
                    1f, -1f, 1f, 1f,
                    -1f, 1f, 0f, 0f,
                    1f, 1f, 1f, 0f
                )
            )
            position(0)
        }

    fun initializeEgl(targetSurface: Surface?, width: Int, height: Int, recordable: Boolean = false) {
        surfaceWidth = width.coerceAtLeast(16)
        surfaceHeight = height.coerceAtLeast(16)
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val vers = IntArray(2)
        EGL14.eglInitialize(eglDisplay, vers, 0, vers, 1)

        val attribList = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, 0x0040, // EGL_OPENGL_ES3_BIT_KHR
            if (recordable) 0x3142 else EGL14.EGL_NONE, if (recordable) 1 else EGL14.EGL_NONE,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        EGL14.eglChooseConfig(eglDisplay, attribList, 0, configs, 0, 1, numConfigs, 0)
        eglConfig = configs[0] ?: error("No suitable EGL ES 3.0 config")

        val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)

        eglSurface = if (targetSurface != null) {
            EGL14.eglCreateWindowSurface(eglDisplay, eglConfig, targetSurface, intArrayOf(EGL14.EGL_NONE), 0)
        } else {
            EGL14.eglCreatePbufferSurface(
                eglDisplay,
                eglConfig,
                intArrayOf(EGL14.EGL_WIDTH, surfaceWidth, EGL14.EGL_HEIGHT, surfaceHeight, EGL14.EGL_NONE),
                0
            )
        }
        EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
        initGlResources()
    }

    private fun initGlResources() {
        val vbos = IntArray(1)
        GLES30.glGenBuffers(1, vbos, 0)
        quadVbo = vbos[0]
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, 4 * 4 * 4, quadData, GLES30.GL_STATIC_DRAW)

        progClipProcess = linkProgram(GlShaderLibrary.VERTEX_QUAD, GlShaderLibrary.FRAGMENT_CLIP_PROCESS)
        progBlend = linkProgram(GlShaderLibrary.VERTEX_QUAD, GlShaderLibrary.FRAGMENT_BLEND_COMPOSITE)
        progTransition = linkProgram(GlShaderLibrary.VERTEX_QUAD, GlShaderLibrary.FRAGMENT_TRANSITION)

        allocateFbos(surfaceWidth, surfaceHeight)
    }

    private fun allocateFbos(w: Int, h: Int) {
        val p1 = createFboPair(w, h); fboAccumA = p1.first; texAccumA = p1.second
        val p2 = createFboPair(w, h); fboAccumB = p2.first; texAccumB = p2.second
        val p3 = createFboPair(w, h); fboClip = p3.first; texClip = p3.second
        val p4 = createFboPair(w, h); fboTrans = p4.first; texTrans = p4.second
    }

    private fun createFboPair(w: Int, h: Int): Pair<Int, Int> {
        val texs = IntArray(1)
        GLES30.glGenTextures(1, texs, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texs[0])
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        val fbos = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos[0])
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, texs[0], 0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        return fbos[0] to texs[0]
    }

    fun renderFrame(project: Project, plan: RenderFramePlan, presentationTimeNs: Long? = null) {
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboAccumA)
        val bg = project.settings.backgroundColorArgb.toInt()
        GLES30.glClearColor(Color.red(bg) / 255f, Color.green(bg) / 255f, Color.blue(bg) / 255f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)

        var currentBaseFbo = fboAccumA
        var currentBaseTex = texAccumA
        var nextAccumFbo = fboAccumB
        var nextAccumTex = texAccumB

        for (layer in plan.activeLayers) {
            if (layer.track.type == TrackType.ADJUSTMENT || layer.clip.clipType == ClipType.ADJUSTMENT) {
                // Adjustment layer grades the accumulated composite below it!
                renderProcessedTexture(
                    inputTex = currentBaseTex,
                    targetFbo = fboClip,
                    clip = layer.clip,
                    localTimeUs = plan.playheadUs - layer.clip.timelineStartUs,
                    layer = layer,
                    applyTransform = false
                )
                blendTextures(currentBaseTex, texClip, nextAccumFbo, layer.clip.blendMode)
                val tmpFbo = currentBaseFbo; val tmpTex = currentBaseTex
                currentBaseFbo = nextAccumFbo; currentBaseTex = nextAccumTex
                nextAccumFbo = tmpFbo; nextAccumTex = tmpTex
                continue
            }

            val srcTex = obtainLayerSourceTexture(project, layer, plan.playheadUs) ?: continue
            val localUs = plan.playheadUs - layer.clip.timelineStartUs

            renderProcessedTexture(
                inputTex = srcTex,
                targetFbo = fboClip,
                clip = layer.clip,
                localTimeUs = localUs,
                layer = layer,
                applyTransform = true
            )

            blendTextures(currentBaseTex, texClip, nextAccumFbo, layer.clip.blendMode)
            val tmpFbo = currentBaseFbo; val tmpTex = currentBaseTex
            currentBaseFbo = nextAccumFbo; currentBaseTex = nextAccumTex
            nextAccumFbo = tmpFbo; nextAccumTex = tmpTex

            if (layer.clip.clipType in setOf(ClipType.TEXT, ClipType.CAPTION, ClipType.SHAPE, ClipType.STICKER, ClipType.PARTICLE)) {
                GLES30.glDeleteTextures(1, intArrayOf(srcTex), 0)
            }
        }

        // Final blit to EGL window/encoder surface
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        blitTexture(currentBaseTex)

        if (presentationTimeNs != null) {
            EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, presentationTimeNs)
        }
        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
    }

    fun readCurrentFrameBitmap(): Bitmap {
        val buf = ByteBuffer.allocateDirect(surfaceWidth * surfaceHeight * 4).order(ByteOrder.LITTLE_ENDIAN)
        GLES30.glReadPixels(0, 0, surfaceWidth, surfaceHeight, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf)
        val bmp = Bitmap.createBitmap(surfaceWidth, surfaceHeight, Bitmap.Config.ARGB_8888)
        buf.rewind()
        bmp.copyPixelsFromBuffer(buf)
        val flip = Matrix().apply { postScale(1f, -1f, surfaceWidth / 2f, surfaceHeight / 2f) }
        val corrected = Bitmap.createBitmap(bmp, 0, 0, surfaceWidth, surfaceHeight, flip, true)
        bmp.recycle()
        return corrected
    }

    private fun obtainLayerSourceTexture(project: Project, layer: EvaluatedClipFrame, playheadUs: Long): Int? {
        val clip = layer.clip
        if (clip.clipType in setOf(ClipType.TEXT, ClipType.CAPTION, ClipType.SHAPE, ClipType.STICKER, ClipType.PARTICLE)) {
            val bmp = OverlayLayerRasterizer.renderOverlayBitmap(
                context, clip, playheadUs - clip.timelineStartUs, surfaceWidth, surfaceHeight
            ) ?: return null
            val tex = uploadBitmapTexture(bmp)
            bmp.recycle()
            return tex
        }

        val uri = clip.sourceUriSnapshot ?: clip.assetId?.let { project.assets[it]?.uriString } ?: return null
        if (clip.clipType == ClipType.IMAGE && clip.freezeFrameAtSourceUs == null) {
            return imageTextureCache.getOrPut(uri) {
                val bmp = decodeImageBitmap(uri, surfaceWidth, surfaceHeight) ?: return null
                val tex = uploadBitmapTexture(bmp)
                bmp.recycle()
                tex
            }
        }

        // Video frame fetch at exact mapped PTS
        val retriever = retrieverCache.getOrPut(uri) {
            MediaMetadataRetriever().apply {
                val parsed = Uri.parse(uri)
                if (parsed.scheme == "file") setDataSource(parsed.path)
                else setDataSource(context, parsed)
            }
        }
        val frame = runCatching {
            retriever.getFrameAtTime(layer.sourcePtsUs, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: retriever.getFrameAtTime(layer.sourcePtsUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }.getOrNull() ?: return null

        val tex = uploadBitmapTexture(frame)
        frame.recycle()
        // Note: temporary frame texture released cleanly after render pass or cached minimally
        return tex
    }

    private fun renderProcessedTexture(
        inputTex: Int,
        targetFbo: Int,
        clip: Clip,
        localTimeUs: Long,
        layer: EvaluatedClipFrame,
        applyTransform: Boolean
    ) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, targetFbo)
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        GLES30.glUseProgram(progClipProcess)

        val mvp = FloatArray(16)
        android.opengl.Matrix.setIdentityM(mvp, 0)
        if (applyTransform) {
            val px = layer.evaluatedValues[AnimatableProperty.POS_X] ?: clip.transform.posX
            val py = layer.evaluatedValues[AnimatableProperty.POS_Y] ?: clip.transform.posY
            val sx = (layer.evaluatedValues[AnimatableProperty.SCALE_X] ?: clip.transform.scaleX) * if (clip.transform.flipH) -1f else 1f
            val sy = (layer.evaluatedValues[AnimatableProperty.SCALE_Y] ?: clip.transform.scaleY) * if (clip.transform.flipV) -1f else 1f
            val rot = layer.evaluatedValues[AnimatableProperty.ROTATION_DEG] ?: clip.transform.rotationDeg
            android.opengl.Matrix.translateM(mvp, 0, px * 2f, -py * 2f, 0f)
            android.opengl.Matrix.rotateM(mvp, 0, -rot, 0f, 0f, 1f)
            android.opengl.Matrix.scaleM(mvp, 0, sx, sy, 1f)
        }
        val texMat = FloatArray(16).also { android.opengl.Matrix.setIdentityM(it, 0) }

        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(progClipProcess, "uMvpMatrix"), 1, false, mvp, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(progClipProcess, "uTexMatrix"), 1, false, texMat, 0)
        GLES30.glUniform4f(
            GLES30.glGetUniformLocation(progClipProcess, "uCropRect"),
            clip.crop.left, clip.crop.top, clip.crop.right, clip.crop.bottom
        )

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, inputTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(progClipProcess, "uInputTex"), 0)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(progClipProcess, "uResolution"), surfaceWidth.toFloat(), surfaceHeight.toFloat())
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uTimeSec"), localTimeUs / 1_000_000f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uOpacity"), layer.evaluatedValues[AnimatableProperty.OPACITY] ?: clip.opacity)

        // Color grade
        val g = clip.colorGrade
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uExposure"), g.exposureEv)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uBrightness"), g.brightness)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uContrast"), g.contrast)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uSaturation"), g.saturation)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uVibrance"), g.vibrance)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uTemp"), g.temperature)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uTint"), g.tint)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uHighlights"), g.highlights)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uShadows"), g.shadows)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uFade"), g.fade)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uVignette"), g.vignette)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uGrain"), g.grain)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uSharpen"), g.sharpen)
        GLES30.glUniform4f(GLES30.glGetUniformLocation(progClipProcess, "uLift"), g.lift.r, g.lift.g, g.lift.b, g.lift.luma)
        GLES30.glUniform4f(GLES30.glGetUniformLocation(progClipProcess, "uGamma"), g.gammaWheel.r, g.gammaWheel.g, g.gammaWheel.b, g.gammaWheel.luma)
        GLES30.glUniform4f(GLES30.glGetUniformLocation(progClipProcess, "uGain"), g.gain.r, g.gain.g, g.gain.b, g.gain.luma)

        // 3D LUT
        val lutTex = g.creativeLutId?.let { getOrLoadLut3DTexture(it) }
        GLES30.glUniform1i(GLES30.glGetUniformLocation(progClipProcess, "uHasCurveLut"), 0)
        if (lutTex != null) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, lutTex)
            GLES30.glUniform1i(GLES30.glGetUniformLocation(progClipProcess, "uLut3D"), 2)
            GLES30.glUniform1i(GLES30.glGetUniformLocation(progClipProcess, "uHasLut3D"), 1)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uLutIntensity"), g.creativeLutIntensity)
        } else {
            GLES30.glUniform1i(GLES30.glGetUniformLocation(progClipProcess, "uHasLut3D"), 0)
        }

        // Chroma Key
        val ck = clip.chromaKey
        if (ck != null && ck.enabled) {
            val cInt = ck.keyColorArgb.toInt()
            GLES30.glUniform1i(GLES30.glGetUniformLocation(progClipProcess, "uChromaEnabled"), 1)
            GLES30.glUniform3f(GLES30.glGetUniformLocation(progClipProcess, "uChromaKeyColor"), Color.red(cInt) / 255f, Color.green(cInt) / 255f, Color.blue(cInt) / 255f)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uChromaSimilarity"), ck.similarity)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uChromaSmoothness"), ck.smoothness)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uChromaSpill"), ck.spillSuppression)
        } else {
            GLES30.glUniform1i(GLES30.glGetUniformLocation(progClipProcess, "uChromaEnabled"), 0)
        }

        // Primary Mask
        val mask = clip.masks.firstOrNull()
        if (mask != null) {
            val mCode = when (mask.type) {
                MaskType.RECTANGLE -> 1
                MaskType.CIRCLE -> 2
                MaskType.LINEAR -> 3
                MaskType.RADIAL -> 4
                else -> 1
            }
            GLES30.glUniform1i(GLES30.glGetUniformLocation(progClipProcess, "uMaskType"), mCode)
            GLES30.glUniform4f(GLES30.glGetUniformLocation(progClipProcess, "uMaskBounds"), mask.centerX, mask.centerY, mask.width * 0.5f, mask.height * 0.5f)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uMaskFeather"), mask.feather)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uMaskAngle"), Math.toRadians(mask.rotationDeg.toDouble()).toFloat())
            GLES30.glUniform1i(GLES30.glGetUniformLocation(progClipProcess, "uMaskInvert"), if (mask.inverted) 1 else 0)
        } else {
            GLES30.glUniform1i(GLES30.glGetUniformLocation(progClipProcess, "uMaskType"), 0)
        }

        // First active VFX effect code
        val activeFx = clip.effects.firstOrNull { it.enabled }
        val fxCode = when (activeFx?.effectId) {
            "gaussian_blur", "tilt_shift" -> 1
            "radial_blur", "motion_blur" -> 2
            "chromatic_aberration" -> 3
            "wave_ripple" -> 4
            "pixelate" -> 5
            "edge_sketch", "halftone" -> 6
            "glitch_rgb" -> 7
            "vhs_retro", "scanlines" -> 8
            "bloom_glow", "halation", "light_sweep" -> 9
            "duotone" -> 10
            "kaleidoscope" -> 11
            else -> 0
        }
        GLES30.glUniform1i(GLES30.glGetUniformLocation(progClipProcess, "uEffectCode"), fxCode)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uEffectIntensity"), activeFx?.intensity ?: 0f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uEffectParam0"), activeFx?.params?.values?.firstOrNull() ?: 0.4f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(progClipProcess, "uEffectParam1"), activeFx?.params?.values?.drop(1)?.firstOrNull() ?: 0.4f)

        drawFullscreenQuad()
        if (applyTransform && clip.clipType == ClipType.VIDEO) {
            GLES30.glDeleteTextures(1, intArrayOf(inputTex), 0)
        }
    }

    private fun blendTextures(baseTex: Int, topTex: Int, targetFbo: Int, mode: BlendMode) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, targetFbo)
        GLES30.glUseProgram(progBlend)

        val identity = FloatArray(16).also { android.opengl.Matrix.setIdentityM(it, 0) }
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(progBlend, "uMvpMatrix"), 1, false, identity, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(progBlend, "uTexMatrix"), 1, false, identity, 0)
        GLES30.glUniform4f(GLES30.glGetUniformLocation(progBlend, "uCropRect"), 0f, 0f, 1f, 1f)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, baseTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(progBlend, "uBaseTex"), 0)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, topTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(progBlend, "uTopTex"), 1)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(progBlend, "uBlendMode"), mode.ordinal)

        drawFullscreenQuad()
    }

    private fun blitTexture(tex: Int) {
        GLES30.glUseProgram(progBlend)
        val identity = FloatArray(16).also { android.opengl.Matrix.setIdentityM(it, 0) }
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(progBlend, "uMvpMatrix"), 1, false, identity, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(progBlend, "uTexMatrix"), 1, false, identity, 0)
        GLES30.glUniform4f(GLES30.glGetUniformLocation(progBlend, "uCropRect"), 0f, 0f, 1f, 1f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(progBlend, "uBaseTex"), 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(progBlend, "uTopTex"), 1)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(progBlend, "uBlendMode"), 0)
        drawFullscreenQuad()
    }

    private fun drawFullscreenQuad() {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, 8)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
    }

    private fun getOrLoadLut3DTexture(lutId: String): Int? {
        lut3dTextureCache[lutId]?.let { return it }
        val parsed = runCatching {
            val custom = File(context.filesDir, "luts/$lutId")
            val stream = if (custom.exists()) custom.inputStream() else context.assets.open("luts/$lutId")
            stream.use { CubeLutParser.parse(InputStreamReader(it)) }
        }.getOrNull() as? AppResult.Success<CubeLutData> ?: return null

        val lut = parsed.data
        if (!lut.is3D) return null
        val dim = lut.dimension
        val bytes = ByteBuffer.allocateDirect(dim * dim * dim * 3)
        for (v in lut.rgbData) {
            bytes.put((v.coerceIn(0f, 1f) * 255f).toInt().toByte())
        }
        bytes.rewind()

        val texs = IntArray(1)
        GLES30.glGenTextures(1, texs, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, texs[0])
        GLES30.glTexImage3D(GLES30.GL_TEXTURE_3D, 0, GLES30.GL_RGB8, dim, dim, dim, 0, GLES30.GL_RGB, GLES30.GL_UNSIGNED_BYTE, bytes)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_R, GLES30.GL_CLAMP_TO_EDGE)
        lut3dTextureCache[lutId] = texs[0]
        return texs[0]
    }

    private fun uploadBitmapTexture(bitmap: Bitmap): Int {
        val texs = IntArray(1)
        GLES30.glGenTextures(1, texs, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texs[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        return texs[0]
    }

    private fun decodeImageBitmap(uriString: String, reqW: Int, reqH: Int): Bitmap? {
        return runCatching {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while ((bounds.outWidth / sample) > reqW * 2 || (bounds.outHeight / sample) > reqH * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
    }

    private fun linkProgram(vsSource: String, fsSource: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vsSource)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fsSource)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, src)
        GLES30.glCompileShader(s)
        return s
    }

    fun release() {
        retrieverCache.values.forEach { runCatching { it.release() } }
        retrieverCache.clear()
        imageTextureCache.values.forEach { GLES30.glDeleteTextures(1, intArrayOf(it), 0) }
        imageTextureCache.clear()
        lut3dTextureCache.values.forEach { GLES30.glDeleteTextures(1, intArrayOf(it), 0) }
        lut3dTextureCache.clear()
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
            if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
            EGL14.eglTerminate(eglDisplay)
        }
        eglDisplay = EGL14.EGL_NO_DISPLAY
        eglContext = EGL14.EGL_NO_CONTEXT
        eglSurface = EGL14.EGL_NO_SURFACE
    }

    companion object {
        fun analyzeBitmapScopes(bitmap: Bitmap, bins: Int = 64): FrameScopeData {
            val luma = FloatArray(bins)
            val rBins = FloatArray(bins)
            val gBins = FloatArray(bins)
            val bBins = FloatArray(bins)
            val scaled = Bitmap.createScaledBitmap(bitmap, 96, 96, false)
            val pixels = IntArray(96 * 96)
            scaled.getPixels(pixels, 0, 96, 0, 0, 96, 96)
            scaled.recycle()

            for (px in pixels) {
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)
                val y = (0.2126f * r + 0.7152f * g + 0.0722f * b).toInt().coerceIn(0, 255)
                rBins[(r * (bins - 1)) / 255]++
                gBins[(g * (bins - 1)) / 255]++
                bBins[(b * (bins - 1)) / 255]++
                luma[(y * (bins - 1)) / 255]++
            }
            val maxVal = maxOf(
                luma.maxOrNull() ?: 1f, rBins.maxOrNull() ?: 1f,
                gBins.maxOrNull() ?: 1f, bBins.maxOrNull() ?: 1f
            ).coerceAtLeast(1f)
            for (i in 0 until bins) {
                luma[i] /= maxVal; rBins[i] /= maxVal; gBins[i] /= maxVal; bBins[i] /= maxVal
            }
            return FrameScopeData(luma, rBins, gBins, bBins)
        }
    }
}
