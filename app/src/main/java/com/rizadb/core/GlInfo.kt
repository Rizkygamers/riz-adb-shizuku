package com.rizadb.core

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20

/**
 * GPU vendor/renderer/version from a throwaway offscreen EGL context.
 * No permission needed — this is how hardware-info apps get the real GPU name
 * (e.g. "PowerVR B-Series BXM-8-256") that sysfs/getprop can't provide.
 */
object GlInfo {

    data class Info(val vendor: String?, val renderer: String?, val version: String?)

    @Volatile private var cached: Info? = null

    fun read(): Info? {
        cached?.let { return it }
        val info = runCatching { query() }.getOrNull()
        if (info != null) cached = info
        return info
    }

    private fun query(): Info? {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) return null
        val ver = IntArray(2)
        if (!EGL14.eglInitialize(display, ver, 0, ver, 1)) return null
        try {
            val configs = arrayOfNulls<EGLConfig>(1)
            val num = IntArray(1)
            val attrs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE,
            )
            if (!EGL14.eglChooseConfig(display, attrs, 0, configs, 0, 1, num, 0) || num[0] == 0) {
                return null
            }
            val config = configs[0] ?: return null
            val context = EGL14.eglCreateContext(
                display, config, EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0,
            )
            if (context == EGL14.EGL_NO_CONTEXT) return null
            val surface = EGL14.eglCreatePbufferSurface(
                display, config,
                intArrayOf(EGL14.EGL_WIDTH, 16, EGL14.EGL_HEIGHT, 16, EGL14.EGL_NONE), 0,
            )
            if (surface == EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroyContext(display, context)
                return null
            }
            EGL14.eglMakeCurrent(display, surface, surface, context)
            val info = Info(
                vendor = GLES20.glGetString(GLES20.GL_VENDOR),
                renderer = GLES20.glGetString(GLES20.GL_RENDERER),
                version = GLES20.glGetString(GLES20.GL_VERSION),
            )
            EGL14.eglMakeCurrent(
                display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT,
            )
            EGL14.eglDestroySurface(display, surface)
            EGL14.eglDestroyContext(display, context)
            return info
        } finally {
            EGL14.eglTerminate(display)
        }
    }
}
