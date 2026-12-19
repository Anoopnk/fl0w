package tv.flow.game.gl

import android.content.Context
import android.opengl.EGL14
import android.opengl.GLSurfaceView
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.egl.EGLDisplay

/** EGL_OPENGL_ES3_BIT_KHR, which marks a config as renderable with OpenGL ES 3; EGL14 does not name it. */
private const val EGL_OPENGL_ES3_BIT = 0x0040

/** Where in a list of attributes the renderable type's value lies, as [GameConfigChooser] lays it out. */
private const val RENDERABLE_VALUE = 15

/**
 * RGB 888, renderable with OpenGL ES 3, and with nothing but colour: no alpha that would let
 * the window show through, no depth, no stencil. When the GPU has no such config for ES 3, the
 * one for ES 2 is taken, and failing that any config at all: the renderer then finds that it
 * has no ES 3 context and hands over to the Canvas view, instead of the GL thread dying.
 */
internal class GameConfigChooser : GLSurfaceView.EGLConfigChooser {
    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        val asked = intArrayOf(
            EGL10.EGL_RED_SIZE, 8,
            EGL10.EGL_GREEN_SIZE, 8,
            EGL10.EGL_BLUE_SIZE, 8,
            EGL10.EGL_ALPHA_SIZE, 0,
            EGL10.EGL_DEPTH_SIZE, 0,
            EGL10.EGL_STENCIL_SIZE, 0,
            EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
            EGL10.EGL_RENDERABLE_TYPE, 0,
            EGL10.EGL_NONE,
        )
        for (bit in intArrayOf(EGL_OPENGL_ES3_BIT, EGL14.EGL_OPENGL_ES2_BIT)) {
            asked[RENDERABLE_VALUE] = bit
            firstConfig(egl, display, asked)?.let { return it }
        }
        return firstConfig(egl, display, intArrayOf(EGL10.EGL_NONE))
            ?: throw IllegalStateException("the GPU offers no EGL config at all")
    }

    /** The first config that suits `asked`: EGL lists them with the smallest buffers first, so it has no depth. */
    private fun firstConfig(egl: EGL10, display: EGLDisplay, asked: IntArray): EGLConfig? {
        val count = IntArray(1)
        if (!egl.eglChooseConfig(display, asked, null, 0, count) || count[0] <= 0) return null
        val configs = arrayOfNulls<EGLConfig>(count[0])
        if (!egl.eglChooseConfig(display, asked, configs, count[0], count) || count[0] <= 0) return null
        return configs[0]
    }
}

/**
 * An OpenGL ES 3 context, and when the GPU refuses it an ES 2 one, so that the view can hand
 * over to the Canvas renderer instead of the GL thread dying on the refusal. A GPU that
 * refuses both is not known to exist; the view would not survive it.
 */
internal class GameContextFactory : GLSurfaceView.EGLContextFactory {
    override fun createContext(egl: EGL10, display: EGLDisplay, config: EGLConfig): EGLContext {
        for (version in intArrayOf(3, 2)) {
            val context = egl.eglCreateContext(
                display, config, EGL10.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, version, EGL10.EGL_NONE),
            )
            if (context != null && context != EGL10.EGL_NO_CONTEXT) return context
        }
        return EGL10.EGL_NO_CONTEXT
    }

    override fun destroyContext(egl: EGL10, display: EGLDisplay, context: EGLContext) {
        egl.eglDestroyContext(display, context)
    }
}

/** The GPU view: the ES 3 context above, kept across a pause, drawing a frame whenever the display wants one. */
internal class GlView(context: Context, renderer: GLSurfaceView.Renderer) : GLSurfaceView(context) {
    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(GameConfigChooser())
        setEGLContextFactory(GameContextFactory())
        setPreserveEGLContextOnPause(true)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }
}
