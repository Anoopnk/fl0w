package tv.flow.game.gl

import android.opengl.GLES20

private val status = IntArray(1)

/** Compiles one shader of GLSL ES 3.00; throws IllegalStateException with the compiler's log. */
private fun shader(type: Int, source: String): Int {
    val shader = GLES20.glCreateShader(type)
    GLES20.glShaderSource(shader, source)
    GLES20.glCompileShader(shader)
    GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
    if (status[0] == 0) {
        val log = GLES20.glGetShaderInfoLog(shader)
        GLES20.glDeleteShader(shader)
        throw IllegalStateException("shader could not be compiled: $log")
    }
    return shader
}

/**
 * Compiles and links a program of a vertex and a fragment shader. Each source must start with
 * `#version 300 es`. Throws IllegalStateException with the log on failure.
 */
internal fun linkProgram(vertexSource: String, fragmentSource: String): Int {
    val vertex = shader(GLES20.GL_VERTEX_SHADER, vertexSource)
    val fragment = try {
        shader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
    } catch (e: IllegalStateException) {
        GLES20.glDeleteShader(vertex)
        throw e
    }
    val program = GLES20.glCreateProgram()
    GLES20.glAttachShader(program, vertex)
    GLES20.glAttachShader(program, fragment)
    GLES20.glLinkProgram(program)
    // the shaders go once the program does
    GLES20.glDeleteShader(vertex)
    GLES20.glDeleteShader(fragment)
    GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
    if (status[0] == 0) {
        val log = GLES20.glGetProgramInfoLog(program)
        GLES20.glDeleteProgram(program)
        throw IllegalStateException("shader program could not be linked: $log")
    }
    return program
}
