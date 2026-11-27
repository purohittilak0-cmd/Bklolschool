package com.example.engine

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class GpuMesh(
    private val vertexData: FloatArray,
    val vertexCount: Int
) {
    private val buffer: FloatBuffer = ByteBuffer
        .allocateDirect(vertexData.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(vertexData)
            position(0)
        }

    fun draw(shader: ShaderProgram) {
        if (vertexCount <= 0) return
        val strideBytes = FLOATS_PER_VERTEX * 4
        buffer.position(0)
        GLES20.glEnableVertexAttribArray(shader.aPos)
        GLES20.glVertexAttribPointer(shader.aPos, 3, GLES20.GL_FLOAT, false, strideBytes, buffer)

        buffer.position(3)
        GLES20.glEnableVertexAttribArray(shader.aNormal)
        GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, strideBytes, buffer)

        buffer.position(6)
        GLES20.glEnableVertexAttribArray(shader.aColor)
        GLES20.glVertexAttribPointer(shader.aColor, 3, GLES20.GL_FLOAT, false, strideBytes, buffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }

    companion object {
        const val FLOATS_PER_VERTEX = 9
    }
}

class MeshBuilder(initialCapacityFloats: Int = 16384) {
    private var data = FloatArray(initialCapacityFloats)
    private var size = 0

    private fun ensureCapacity(extra: Int) {
        if (size + extra <= data.size) return
        var newCap = data.size * 2
        while (newCap < size + extra) newCap *= 2
        data = data.copyOf(newCap)
    }

    fun addVertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, r: Float, g: Float, b: Float) {
        ensureCapacity(9)
        data[size++] = x
        data[size++] = y
        data[size++] = z
        data[size++] = nx
        data[size++] = ny
        data[size++] = nz
        data[size++] = r
        data[size++] = g
        data[size++] = b
    }

    fun addQuad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float
    ) {
        addVertex(x1, y1, z1, nx, ny, nz, r, g, b)
        addVertex(x2, y2, z2, nx, ny, nz, r, g, b)
        addVertex(x3, y3, z3, nx, ny, nz, r, g, b)

        addVertex(x1, y1, z1, nx, ny, nz, r, g, b)
        addVertex(x3, y3, z3, nx, ny, nz, r, g, b)
        addVertex(x4, y4, z4, nx, ny, nz, r, g, b)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        w: Float, h: Float, d: Float,
        r: Float, g: Float, b: Float
    ) {
        addRotatedBox(cx, cy, cz, w, h, d, 0f, r, g, b)
    }

    fun addRotatedBox(
        cx: Float, cy: Float, cz: Float,
        w: Float, h: Float, d: Float,
        yawDeg: Float,
        r: Float, g: Float, b: Float
    ) {
        val hw = w * 0.5f
        val hh = h * 0.5f
        val hd = d * 0.5f
        val rad = Math.toRadians(yawDeg.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()

        fun tx(lx: Float, lz: Float): Float = cx + lx * cosA + lz * sinA
        fun tz(lx: Float, lz: Float): Float = cz - lx * sinA + lz * cosA
        fun nrx(nx: Float, nz: Float): Float = nx * cosA + nz * sinA
        fun nrz(nx: Float, nz: Float): Float = -nx * sinA + nz * cosA

        val y0 = cy - hh
        val y1 = cy + hh

        // Front (+Z)
        addQuad(
            tx(-hw, hd), y0, tz(-hw, hd),
            tx(hw, hd), y0, tz(hw, hd),
            tx(hw, hd), y1, tz(hw, hd),
            tx(-hw, hd), y1, tz(-hw, hd),
            nrx(0f, 1f), 0f, nrz(0f, 1f), r, g, b
        )
        // Back (-Z)
        addQuad(
            tx(hw, -hd), y0, tz(hw, -hd),
            tx(-hw, -hd), y0, tz(-hw, -hd),
            tx(-hw, -hd), y1, tz(-hw, -hd),
            tx(hw, -hd), y1, tz(hw, -hd),
            nrx(0f, -1f), 0f, nrz(0f, -1f), r, g, b
        )
        // Right (+X)
        addQuad(
            tx(hw, hd), y0, tz(hw, hd),
            tx(hw, -hd), y0, tz(hw, -hd),
            tx(hw, -hd), y1, tz(hw, -hd),
            tx(hw, hd), y1, tz(hw, hd),
            nrx(1f, 0f), 0f, nrz(1f, 0f), r * 0.94f, g * 0.94f, b * 0.94f
        )
        // Left (-X)
        addQuad(
            tx(-hw, -hd), y0, tz(-hw, -hd),
            tx(-hw, hd), y0, tz(-hw, hd),
            tx(-hw, hd), y1, tz(-hw, hd),
            tx(-hw, -hd), y1, tz(-hw, -hd),
            nrx(-1f, 0f), 0f, nrz(-1f, 0f), r * 0.94f, g * 0.94f, b * 0.94f
        )
        // Top (+Y)
        addQuad(
            tx(-hw, hd), y1, tz(-hw, hd),
            tx(hw, hd), y1, tz(hw, hd),
            tx(hw, -hd), y1, tz(hw, -hd),
            tx(-hw, -hd), y1, tz(-hw, -hd),
            0f, 1f, 0f, (r * 1.05f).coerceAtMost(1f), (g * 1.05f).coerceAtMost(1f), (b * 1.05f).coerceAtMost(1f)
        )
        // Bottom (-Y)
        addQuad(
            tx(-hw, -hd), y0, tz(-hw, -hd),
            tx(hw, -hd), y0, tz(hw, -hd),
            tx(hw, hd), y0, tz(hw, hd),
            tx(-hw, hd), y0, tz(-hw, hd),
            0f, -1f, 0f, r * 0.78f, g * 0.78f, b * 0.78f
        )
    }

    fun addCylinder(
        cx: Float, cy: Float, cz: Float,
        rTop: Float, rBottom: Float, h: Float,
        segments: Int = 10,
        r: Float, g: Float, b: Float
    ) {
        val y0 = cy - h * 0.5f
        val y1 = cy + h * 0.5f
        for (i in 0 until segments) {
            val a0 = (2.0 * Math.PI * i / segments).toFloat()
            val a1 = (2.0 * Math.PI * (i + 1) / segments).toFloat()
            val c0 = cos(a0)
            val s0 = sin(a0)
            val c1 = cos(a1)
            val s1 = sin(a1)

            val x0b = cx + rBottom * c0
            val z0b = cz + rBottom * s0
            val x1b = cx + rBottom * c1
            val z1b = cz + rBottom * s1
            val x0t = cx + rTop * c0
            val z0t = cz + rTop * s0
            val x1t = cx + rTop * c1
            val z1t = cz + rTop * s1

            val nx = (c0 + c1) * 0.5f
            val nz = (s0 + s1) * 0.5f
            val nLen = sqrt(nx * nx + nz * nz).coerceAtLeast(0.001f)
            addQuad(
                x0b, y0, z0b,
                x1b, y0, z1b,
                x1t, y1, z1t,
                x0t, y1, z0t,
                nx / nLen, 0.15f, nz / nLen, r, g, b
            )
            // Top cap
            if (rTop > 0.001f) {
                addVertex(cx, y1, cz, 0f, 1f, 0f, r, g, b)
                addVertex(x1t, y1, z1t, 0f, 1f, 0f, r, g, b)
                addVertex(x0t, y1, z0t, 0f, 1f, 0f, r, g, b)
            }
            // Bottom cap
            if (rBottom > 0.001f) {
                addVertex(cx, y0, cz, 0f, -1f, 0f, r * 0.8f, g * 0.8f, b * 0.8f)
                addVertex(x0b, y0, z0b, 0f, -1f, 0f, r * 0.8f, g * 0.8f, b * 0.8f)
                addVertex(x1b, y0, z1b, 0f, -1f, 0f, r * 0.8f, g * 0.8f, b * 0.8f)
            }
        }
    }

    fun addSphere(
        cx: Float, cy: Float, cz: Float,
        radius: Float,
        stacks: Int = 7,
        slices: Int = 10,
        r: Float, g: Float, b: Float
    ) {
        addEllipsoid(cx, cy, cz, radius, radius, radius, stacks, slices, r, g, b)
    }

    fun addEllipsoid(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        stacks: Int = 7,
        slices: Int = 10,
        r: Float, g: Float, b: Float
    ) {
        for (i in 0 until stacks) {
            val phi0 = (-Math.PI / 2.0 + Math.PI * i / stacks).toFloat()
            val phi1 = (-Math.PI / 2.0 + Math.PI * (i + 1) / stacks).toFloat()
            val cp0 = cos(phi0)
            val sp0 = sin(phi0)
            val cp1 = cos(phi1)
            val sp1 = sin(phi1)
            for (j in 0 until slices) {
                val th0 = (2.0 * Math.PI * j / slices).toFloat()
                val th1 = (2.0 * Math.PI * (j + 1) / slices).toFloat()
                val ct0 = cos(th0)
                val st0 = sin(th0)
                val ct1 = cos(th1)
                val st1 = sin(th1)

                val nx00 = cp0 * ct0; val ny00 = sp0; val nz00 = cp0 * st0
                val nx10 = cp0 * ct1; val ny10 = sp0; val nz10 = cp0 * st1
                val nx11 = cp1 * ct1; val ny11 = sp1; val nz11 = cp1 * st1
                val nx01 = cp1 * ct0; val ny01 = sp1; val nz01 = cp1 * st0

                addVertex(cx + rx * nx00, cy + ry * ny00, cz + rz * nz00, nx00, ny00, nz00, r, g, b)
                addVertex(cx + rx * nx10, cy + ry * ny10, cz + rz * nz10, nx10, ny10, nz10, r, g, b)
                addVertex(cx + rx * nx11, cy + ry * ny11, cz + rz * nz11, nx11, ny11, nz11, r, g, b)

                addVertex(cx + rx * nx00, cy + ry * ny00, cz + rz * nz00, nx00, ny00, nz00, r, g, b)
                addVertex(cx + rx * nx11, cy + ry * ny11, cz + rz * nz11, nx11, ny11, nz11, r, g, b)
                addVertex(cx + rx * nx01, cy + ry * ny01, cz + rz * nz01, nx01, ny01, nz01, r, g, b)
            }
        }
    }

    fun addTree(x: Float, y: Float, z: Float, scale: Float, leafR: Float, leafG: Float, leafB: Float) {
        addCylinder(x, y + 1.5f * scale, z, 0.22f * scale, 0.34f * scale, 3.0f * scale, 8, 0.45f, 0.29f, 0.18f)
        addEllipsoid(x, y + 3.5f * scale, z, 1.85f * scale, 1.45f * scale, 1.85f * scale, 6, 8, leafR, leafG, leafB)
        addEllipsoid(x + 0.9f * scale, y + 3.1f * scale, z + 0.5f * scale, 1.2f * scale, 1.0f * scale, 1.2f * scale, 5, 7, leafR * 0.92f, leafG * 0.95f, leafB * 0.92f)
        addEllipsoid(x - 0.8f * scale, y + 3.2f * scale, z - 0.6f * scale, 1.25f * scale, 1.05f * scale, 1.25f * scale, 5, 7, leafR * 1.05f, (leafG * 1.04f).coerceAtMost(1f), leafB)
    }

    fun build(): GpuMesh {
        val trimmed = data.copyOf(size)
        return GpuMesh(trimmed, size / GpuMesh.FLOATS_PER_VERTEX)
    }
}
