package com.example.game.render

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class Mesh(vertices: FloatArray) {
    val vertexCount: Int = vertices.size / STRIDE_FLOATS
    private var vboId: Int = 0
    private val buffer: FloatBuffer = ByteBuffer
        .allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(vertices)
            position(0)
        }

    fun uploadToGpu() {
        if (vboId != 0) return
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        vboId = ids[0]
        if (vboId != 0) {
            buffer.position(0)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
            GLES20.glBufferData(
                GLES20.GL_ARRAY_BUFFER,
                verticesSizeBytes(),
                buffer,
                GLES20.GL_STATIC_DRAW
            )
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        }
    }

    private fun verticesSizeBytes(): Int = vertexCount * STRIDE_BYTES

    fun bind(posHandle: Int, normHandle: Int, uvHandle: Int) {
        if (vboId != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
            GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, 0)
            GLES20.glVertexAttribPointer(normHandle, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, 12)
            GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, STRIDE_BYTES, 24)
        } else {
            buffer.position(0)
            GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer)
            buffer.position(3)
            GLES20.glVertexAttribPointer(normHandle, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer)
            buffer.position(6)
            GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer)
        }
    }

    fun drawOnly() {
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }

    companion object {
        const val STRIDE_FLOATS = 8 // px, py, pz, nx, ny, nz, u, v
        const val STRIDE_BYTES = STRIDE_FLOATS * 4
    }
}

object MeshBuilder {
    private fun pushVert(out: MutableList<Float>, px: Float, py: Float, pz: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float) {
        out.add(px); out.add(py); out.add(pz)
        out.add(nx); out.add(ny); out.add(nz)
        out.add(u); out.add(v)
    }

    private fun pushQuad(
        out: MutableList<Float>,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        uMax: Float = 1f, vMax: Float = 1f
    ) {
        pushVert(out, x0, y0, z0, nx, ny, nz, 0f, vMax)
        pushVert(out, x1, y1, z1, nx, ny, nz, uMax, vMax)
        pushVert(out, x2, y2, z2, nx, ny, nz, uMax, 0f)

        pushVert(out, x0, y0, z0, nx, ny, nz, 0f, vMax)
        pushVert(out, x2, y2, z2, nx, ny, nz, uMax, 0f)
        pushVert(out, x3, y3, z3, nx, ny, nz, 0f, 0f)
    }

    fun unitCube(): Mesh {
        val v = mutableListOf<Float>()
        val h = 0.5f
        pushQuad(v, -h, -h, h, h, -h, h, h, h, h, -h, h, h, 0f, 0f, 1f)
        pushQuad(v, h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h, 0f, 0f, -1f)
        pushQuad(v, h, -h, h, h, -h, -h, h, h, -h, h, h, h, 1f, 0f, 0f)
        pushQuad(v, -h, -h, -h, -h, -h, h, -h, h, h, -h, h, -h, -1f, 0f, 0f)
        pushQuad(v, -h, h, h, h, h, h, h, h, -h, -h, h, -h, 0f, 1f, 0f)
        pushQuad(v, -h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h, 0f, -1f, 0f)
        return Mesh(v.toFloatArray())
    }

    fun unitPlane(): Mesh {
        val v = mutableListOf<Float>()
        val h = 0.5f
        pushQuad(v, -h, 0f, h, h, 0f, h, h, 0f, -h, -h, 0f, -h, 0f, 1f, 0f)
        return Mesh(v.toFloatArray())
    }

    fun skyQuad(): Mesh {
        val v = mutableListOf<Float>()
        pushQuad(v, -1f, -1f, 0f, 1f, -1f, 0f, 1f, 1f, 0f, -1f, 1f, 0f, 0f, 0f, 1f)
        return Mesh(v.toFloatArray())
    }

    fun unitSphere(stacks: Int = 7, slices: Int = 10): Mesh {
        val v = mutableListOf<Float>()
        val r = 0.5f
        for (i in 0 until stacks) {
            val phi0 = PI.toFloat() * i / stacks
            val phi1 = PI.toFloat() * (i + 1) / stacks
            val y0 = cos(phi0) * r
            val r0 = sin(phi0) * r
            val y1 = cos(phi1) * r
            val r1 = sin(phi1) * r
            val v0 = i.toFloat() / stacks
            val v1 = (i + 1).toFloat() / stacks
            for (j in 0 until slices) {
                val th0 = (2.0 * PI * j / slices).toFloat()
                val th1 = (2.0 * PI * (j + 1) / slices).toFloat()
                val u0 = j.toFloat() / slices
                val u1 = (j + 1).toFloat() / slices

                val x00 = cos(th0) * r0; val z00 = sin(th0) * r0
                val x10 = cos(th1) * r0; val z10 = sin(th1) * r0
                val x01 = cos(th0) * r1; val z01 = sin(th0) * r1
                val x11 = cos(th1) * r1; val z11 = sin(th1) * r1

                pushVert(v, x00, y0, z00, x00 * 2f, y0 * 2f, z00 * 2f, u0, v0)
                pushVert(v, x11, y1, z11, x11 * 2f, y1 * 2f, z11 * 2f, u1, v1)
                pushVert(v, x01, y1, z01, x01 * 2f, y1 * 2f, z01 * 2f, u0, v1)

                pushVert(v, x00, y0, z00, x00 * 2f, y0 * 2f, z00 * 2f, u0, v0)
                pushVert(v, x10, y0, z10, x10 * 2f, y0 * 2f, z10 * 2f, u1, v0)
                pushVert(v, x11, y1, z11, x11 * 2f, y1 * 2f, z11 * 2f, u1, v1)
            }
        }
        return Mesh(v.toFloatArray())
    }

    fun unitHemisphere(stacks: Int = 5, slices: Int = 10): Mesh {
        val v = mutableListOf<Float>()
        val r = 0.5f
        for (i in 0 until stacks) {
            val phi0 = (PI * 0.5 * i / stacks).toFloat()
            val phi1 = (PI * 0.5 * (i + 1) / stacks).toFloat()
            val y0 = cos(phi0) * r
            val r0 = sin(phi0) * r
            val y1 = cos(phi1) * r
            val r1 = sin(phi1) * r
            for (j in 0 until slices) {
                val th0 = (2.0 * PI * j / slices).toFloat()
                val th1 = (2.0 * PI * (j + 1) / slices).toFloat()
                val x00 = cos(th0) * r0; val z00 = sin(th0) * r0
                val x10 = cos(th1) * r0; val z10 = sin(th1) * r0
                val x01 = cos(th0) * r1; val z01 = sin(th0) * r1
                val x11 = cos(th1) * r1; val z11 = sin(th1) * r1
                val u0 = j.toFloat() / slices; val u1 = (j + 1).toFloat() / slices
                val v0 = i.toFloat() / stacks; val v1 = (i + 1).toFloat() / stacks

                pushVert(v, x00, y0, z00, x00 * 2f, y0 * 2f, z00 * 2f, u0, v0)
                pushVert(v, x11, y1, z11, x11 * 2f, y1 * 2f, z11 * 2f, u1, v1)
                pushVert(v, x01, y1, z01, x01 * 2f, y1 * 2f, z01 * 2f, u0, v1)

                pushVert(v, x00, y0, z00, x00 * 2f, y0 * 2f, z00 * 2f, u0, v0)
                pushVert(v, x10, y0, z10, x10 * 2f, y0 * 2f, z10 * 2f, u1, v0)
                pushVert(v, x11, y1, z11, x11 * 2f, y1 * 2f, z11 * 2f, u1, v1)
            }
        }
        for (j in 0 until slices) {
            val th0 = (2.0 * PI * j / slices).toFloat()
            val th1 = (2.0 * PI * (j + 1) / slices).toFloat()
            pushVert(v, 0f, 0f, 0f, 0f, -1f, 0f, 0.5f, 0.5f)
            pushVert(v, cos(th0) * r, 0f, sin(th0) * r, 0f, -1f, 0f, 0f, 0f)
            pushVert(v, cos(th1) * r, 0f, sin(th1) * r, 0f, -1f, 0f, 1f, 0f)
        }
        return Mesh(v.toFloatArray())
    }

    fun unitCylinder(slices: Int = 12): Mesh {
        val v = mutableListOf<Float>()
        val r = 0.5f
        val h = 0.5f
        for (j in 0 until slices) {
            val th0 = (2.0 * PI * j / slices).toFloat()
            val th1 = (2.0 * PI * (j + 1) / slices).toFloat()
            val c0 = cos(th0); val s0 = sin(th0)
            val c1 = cos(th1); val s1 = sin(th1)
            val u0 = j.toFloat() / slices; val u1 = (j + 1).toFloat() / slices

            pushVert(v, c0 * r, -h, s0 * r, c0, 0f, s0, u0, 1f)
            pushVert(v, c1 * r, h, s1 * r, c1, 0f, s1, u1, 0f)
            pushVert(v, c1 * r, -h, s1 * r, c1, 0f, s1, u1, 1f)

            pushVert(v, c0 * r, -h, s0 * r, c0, 0f, s0, u0, 1f)
            pushVert(v, c0 * r, h, s0 * r, c0, 0f, s0, u0, 0f)
            pushVert(v, c1 * r, h, s1 * r, c1, 0f, s1, u1, 0f)

            pushVert(v, 0f, h, 0f, 0f, 1f, 0f, 0.5f, 0.5f)
            pushVert(v, c1 * r, h, s1 * r, 0f, 1f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f)
            pushVert(v, c0 * r, h, s0 * r, 0f, 1f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f)

            pushVert(v, 0f, -h, 0f, 0f, -1f, 0f, 0.5f, 0.5f)
            pushVert(v, c0 * r, -h, s0 * r, 0f, -1f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f)
            pushVert(v, c1 * r, -h, s1 * r, 0f, -1f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f)
        }
        return Mesh(v.toFloatArray())
    }

    fun unitCone(slices: Int = 8): Mesh {
        val v = mutableListOf<Float>()
        val r = 0.5f
        val h = 0.5f
        val slope = r / (h * 2f)
        val nLen = sqrt(1f + slope * slope)
        val ny = slope / nLen
        val nr = 1f / nLen
        for (j in 0 until slices) {
            val th0 = (2.0 * PI * j / slices).toFloat()
            val th1 = (2.0 * PI * (j + 1) / slices).toFloat()
            val c0 = cos(th0); val s0 = sin(th0)
            val c1 = cos(th1); val s1 = sin(th1)
            val cm = cos((th0 + th1) * 0.5f); val sm = sin((th0 + th1) * 0.5f)

            pushVert(v, 0f, h, 0f, cm * nr, ny, sm * nr, 0.5f, 0f)
            pushVert(v, c1 * r, -h, s1 * r, c1 * nr, ny, s1 * nr, 1f, 1f)
            pushVert(v, c0 * r, -h, s0 * r, c0 * nr, ny, s0 * nr, 0f, 1f)

            pushVert(v, 0f, -h, 0f, 0f, -1f, 0f, 0.5f, 0.5f)
            pushVert(v, c0 * r, -h, s0 * r, 0f, -1f, 0f, 0f, 0f)
            pushVert(v, c1 * r, -h, s1 * r, 0f, -1f, 0f, 1f, 0f)
        }
        return Mesh(v.toFloatArray())
    }

    fun unitRing(innerRadius: Float = 0.38f, outerRadius: Float = 0.5f, slices: Int = 18): Mesh {
        val v = mutableListOf<Float>()
        for (j in 0 until slices) {
            val th0 = (2.0 * PI * j / slices).toFloat()
            val th1 = (2.0 * PI * (j + 1) / slices).toFloat()
            val c0 = cos(th0); val s0 = sin(th0)
            val c1 = cos(th1); val s1 = sin(th1)
            pushQuad(
                v,
                c0 * innerRadius, 0f, s0 * innerRadius,
                c1 * innerRadius, 0f, s1 * innerRadius,
                c1 * outerRadius, 0f, s1 * outerRadius,
                c0 * outerRadius, 0f, s0 * outerRadius,
                0f, 1f, 0f
            )
        }
        return Mesh(v.toFloatArray())
    }

    fun unitStar(): Mesh {
        val v = mutableListOf<Float>()
        val outerR = 0.55f
        val innerR = 0.24f
        val halfDepth = 0.14f
        val points = 10
        for (i in 0 until points) {
            val a0 = (PI * 0.5 + 2.0 * PI * i / points).toFloat()
            val a1 = (PI * 0.5 + 2.0 * PI * (i + 1) / points).toFloat()
            val r0 = if (i % 2 == 0) outerR else innerR
            val r1 = if (i % 2 == 0) innerR else outerR
            val x0 = cos(a0) * r0; val y0 = sin(a0) * r0
            val x1 = cos(a1) * r1; val y1 = sin(a1) * r1

            pushVert(v, 0f, 0f, halfDepth, 0f, 0f, 1f, 0.5f, 0.5f)
            pushVert(v, x0, y0, 0f, x0 * 0.5f, y0 * 0.5f, 0.85f, 0.5f + x0, 0.5f + y0)
            pushVert(v, x1, y1, 0f, x1 * 0.5f, y1 * 0.5f, 0.85f, 0.5f + x1, 0.5f + y1)

            pushVert(v, 0f, 0f, -halfDepth, 0f, 0f, -1f, 0.5f, 0.5f)
            pushVert(v, x1, y1, 0f, x1 * 0.5f, y1 * 0.5f, -0.85f, 0.5f + x1, 0.5f + y1)
            pushVert(v, x0, y0, 0f, x0 * 0.5f, y0 * 0.5f, -0.85f, 0.5f + x0, 0.5f + y0)
        }
        return Mesh(v.toFloatArray())
    }

    fun shadowDisc(slices: Int = 12): Mesh {
        val v = mutableListOf<Float>()
        val r = 0.5f
        for (j in 0 until slices) {
            val th0 = (2.0 * PI * j / slices).toFloat()
            val th1 = (2.0 * PI * (j + 1) / slices).toFloat()
            pushVert(v, 0f, 0f, 0f, 0f, 1f, 0f, 0.5f, 0.5f)
            pushVert(v, cos(th1) * r, 0f, sin(th1) * r, 0f, 1f, 0f, 0.5f + cos(th1) * 0.5f, 0.5f + sin(th1) * 0.5f)
            pushVert(v, cos(th0) * r, 0f, sin(th0) * r, 0f, 1f, 0f, 0.5f + cos(th0) * 0.5f, 0.5f + sin(th0) * 0.5f)
        }
        return Mesh(v.toFloatArray())
    }
}
