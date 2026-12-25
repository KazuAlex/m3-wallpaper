// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.render

import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.view.Surface
import androidx.core.graphics.get
import io.gitlab.kazualex.m3wallpaper.media.blur
import io.gitlab.kazualex.m3wallpaper.model.Size
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The link between OpenGL and a [Surface] of Android. Only for one thread. */
internal class Egl {
    private val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    private val config: EGLConfig
    private val context: EGLContext

    /** So that the textures can be used while nothing is on the screen. */
    private val nowhere: EGLSurface
    private var window: EGLSurface = EGL14.EGL_NO_SURFACE

    val hasWindow get() = window != EGL14.EGL_NO_SURFACE

    init {
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1)) { "No EGL" }
        val wanted = intArrayOf(
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        EGL14.eglChooseConfig(display, wanted, 0, configs, 0, 1, IntArray(1), 0)
        config = checkNotNull(configs[0]) { "No EGL configuration" }
        val attributes = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, attributes, 0)
        val small = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
        nowhere = EGL14.eglCreatePbufferSurface(display, config, small, 0)
        use(nowhere)
    }

    fun setWindow(surface: Surface?) {
        use(nowhere)
        if (hasWindow) EGL14.eglDestroySurface(display, window)
        window = EGL14.EGL_NO_SURFACE
        if (surface?.isValid != true) return
        window = EGL14.eglCreateWindowSurface(display, config, surface, intArrayOf(EGL14.EGL_NONE), 0)
        if (hasWindow) use(window)
    }

    /** Returns false when the surface is gone. */
    fun swap() = EGL14.eglSwapBuffers(display, window)

    fun release() {
        setWindow(null)
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(display, nowhere)
        EGL14.eglDestroyContext(display, context)
        EGL14.eglReleaseThread()
    }

    private fun use(surface: EGLSurface) = EGL14.eglMakeCurrent(display, surface, surface, context)
}

/** A picture in the memory of the graphics chip. */
internal class Texture(val id: Int, val target: Int)

internal fun createTexture(target: Int = GLES20.GL_TEXTURE_2D): Texture {
    val ids = IntArray(1)
    GLES20.glGenTextures(1, ids, 0)
    GLES20.glBindTexture(target, ids[0])
    GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
    GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    return Texture(ids[0], target)
}

internal fun createTexture(bitmap: Bitmap) = createTexture().also {
    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
}

internal fun Texture.delete() = GLES20.glDeleteTextures(1, intArrayOf(id), 0)

/** A picture to draw into, instead of the screen. */
internal class Canvas(val size: Size) {
    val texture = createTexture()
    private val buffer = IntArray(1).also { GLES20.glGenFramebuffers(1, it, 0) }[0]

    init {
        val (width, height) = size
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
        )
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, buffer)
        GLES20.glFramebufferTexture2D(
            GLES20.GL_FRAMEBUFFER,
            GLES20.GL_COLOR_ATTACHMENT0,
            GLES20.GL_TEXTURE_2D,
            texture.id,
            0
        )
    }

    fun use() {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, buffer)
        GLES20.glViewport(0, 0, size.width, size.height)
    }

    fun delete() {
        texture.delete()
        GLES20.glDeleteFramebuffers(1, intArrayOf(buffer), 0)
    }
}

/** Draws a texture on the whole canvas. */
internal class Program(fragment: String) {
    private val id = GLES20.glCreateProgram()
    private val locations = mutableMapOf<String, Int>()

    init {
        listOf(GLES20.GL_VERTEX_SHADER to VERTEX, GLES20.GL_FRAGMENT_SHADER to fragment).forEach { (type, code) ->
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, code)
            GLES20.glCompileShader(shader)
            GLES20.glAttachShader(id, shader)
            GLES20.glDeleteShader(shader)
        }
        GLES20.glBindAttribLocation(id, 0, "corner")
        GLES20.glLinkProgram(id)
        val status = IntArray(1)
        GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, status, 0)
        check(status[0] == GLES20.GL_TRUE) { "Shader error: ${GLES20.glGetProgramInfoLog(id)}" }
    }

    /** The [matrix] says which part of the texture goes on the canvas. */
    fun draw(texture: Texture, matrix: FloatArray, setUp: Program.() -> Unit) {
        GLES20.glUseProgram(id)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(texture.target, texture.id)
        GLES20.glUniformMatrix4fv(location("matrix"), 1, false, matrix, 0)
        setUp()
        GLES20.glEnableVertexAttribArray(0)
        GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, CORNERS)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }

    fun set(name: String, x: Float) = GLES20.glUniform1f(location(name), x)

    fun set(name: String, x: Float, y: Float) = GLES20.glUniform2f(location(name), x, y)

    fun delete() = GLES20.glDeleteProgram(id)

    private fun location(name: String) = locations.getOrPut(name) { GLES20.glGetUniformLocation(id, name) }

    companion object {
        private val CORNERS = ByteBuffer.allocateDirect(4 * 2 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            .put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)).also { it.position(0) }

        private const val VERTEX = """
            attribute vec2 corner;
            uniform mat4 matrix;
            varying vec2 place;
            void main() {
                gl_Position = vec4(corner, 0.0, 1.0);
                place = (matrix * vec4(corner * 0.5 + 0.5, 0.0, 1.0)).xy;
            }"""

        private const val PICTURE = """
            precision mediump float;
            varying highp vec2 place;
            uniform float brightness;
            uniform float opacity;
            void main() {
                gl_FragColor = vec4(min(texture2D(picture, place).rgb * brightness, 1.0), opacity);
            }"""

        fun picture() = Program("uniform sampler2D picture;$PICTURE")

        /** For the frames of a video, which Android gives in another kind of texture. */
        fun video() =
            Program("#extension GL_OES_EGL_image_external : require\nuniform samplerExternalOES picture;$PICTURE")

        /** Mixes each pixel with its neighbors in one direction. */
        fun blur() = Program(
            """
            precision highp float;
            varying vec2 place;
            uniform sampler2D picture;
            uniform vec2 pixel;
            uniform float sigma;
            void main() {
                vec3 sum = vec3(0.0);
                float weights = 0.0;
                for (int i = -$BLUR_RADIUS; i <= $BLUR_RADIUS; i++) {
                    float distance = float(i);
                    float weight = exp(-distance * distance / (2.0 * sigma * sigma));
                    sum += texture2D(picture, place + pixel * distance).rgb * weight;
                    weights += weight;
                }
                gl_FragColor = vec4(sum / weights, 1.0);
            }"""
        )
    }
}

internal const val VIDEO_TEXTURE = GLES11Ext.GL_TEXTURE_EXTERNAL_OES
