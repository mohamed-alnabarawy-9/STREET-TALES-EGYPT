package com.example.engine.render

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class GpuMesh(vertices: FloatArray, indices: ShortArray) {
    // Interleaved layout: pos(3), normal(3), uv(2) => stride = 8 floats = 32 bytes
    val indexCount = indices.size
    private val vbo: Int
    private val ibo: Int

    init {
        val vBuf: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(vertices)
                position(0)
            }
        val iBuf: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer().apply {
                put(indices)
                position(0)
            }
        val ids = IntArray(2)
        GLES20.glGenBuffers(2, ids, 0)
        vbo = ids[0]
        ibo = ids[1]

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, vertices.size * 4, vBuf, GLES20.GL_STATIC_DRAW)

        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, indices.size * 2, iBuf, GLES20.GL_STATIC_DRAW)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    fun draw(posAttr: Int, normalAttr: Int, uvAttr: Int) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, ibo)

        val stride = 8 * 4
        if (posAttr >= 0) {
            GLES20.glEnableVertexAttribArray(posAttr)
            GLES20.glVertexAttribPointer(posAttr, 3, GLES20.GL_FLOAT, false, stride, 0)
        }
        if (normalAttr >= 0) {
            GLES20.glEnableVertexAttribArray(normalAttr)
            GLES20.glVertexAttribPointer(normalAttr, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)
        }
        if (uvAttr >= 0) {
            GLES20.glEnableVertexAttribArray(uvAttr)
            GLES20.glVertexAttribPointer(uvAttr, 2, GLES20.GL_FLOAT, false, stride, 6 * 4)
        }

        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, 0)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    fun release() {
        GLES20.glDeleteBuffers(2, intArrayOf(vbo, ibo), 0)
    }
}

object MeshBuilder {

    /** Unit cube centered at origin (-0.5..0.5) with proper outward normals & per-face UVs */
    fun createBox(): GpuMesh {
        val v = floatArrayOf(
            // Front (+Z)
            -0.5f, -0.5f, 0.5f, 0f, 0f, 1f, 0f, 1f,
            0.5f, -0.5f, 0.5f, 0f, 0f, 1f, 1f, 1f,
            0.5f, 0.5f, 0.5f, 0f, 0f, 1f, 1f, 0f,
            -0.5f, 0.5f, 0.5f, 0f, 0f, 1f, 0f, 0f,
            // Back (-Z)
            0.5f, -0.5f, -0.5f, 0f, 0f, -1f, 0f, 1f,
            -0.5f, -0.5f, -0.5f, 0f, 0f, -1f, 1f, 1f,
            -0.5f, 0.5f, -0.5f, 0f, 0f, -1f, 1f, 0f,
            0.5f, 0.5f, -0.5f, 0f, 0f, -1f, 0f, 0f,
            // Right (+X)
            0.5f, -0.5f, 0.5f, 1f, 0f, 0f, 0f, 1f,
            0.5f, -0.5f, -0.5f, 1f, 0f, 0f, 1f, 1f,
            0.5f, 0.5f, -0.5f, 1f, 0f, 0f, 1f, 0f,
            0.5f, 0.5f, 0.5f, 1f, 0f, 0f, 0f, 0f,
            // Left (-X)
            -0.5f, -0.5f, -0.5f, -1f, 0f, 0f, 0f, 1f,
            -0.5f, -0.5f, 0.5f, -1f, 0f, 0f, 1f, 1f,
            -0.5f, 0.5f, 0.5f, -1f, 0f, 0f, 1f, 0f,
            -0.5f, 0.5f, -0.5f, -1f, 0f, 0f, 0f, 0f,
            // Top (+Y)
            -0.5f, 0.5f, 0.5f, 0f, 1f, 0f, 0f, 1f,
            0.5f, 0.5f, 0.5f, 0f, 1f, 0f, 1f, 1f,
            0.5f, 0.5f, -0.5f, 0f, 1f, 0f, 1f, 0f,
            -0.5f, 0.5f, -0.5f, 0f, 1f, 0f, 0f, 0f,
            // Bottom (-Y)
            -0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 0f, 1f,
            0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 1f, 1f,
            0.5f, -0.5f, 0.5f, 0f, -1f, 0f, 1f, 0f,
            -0.5f, -0.5f, 0.5f, 0f, -1f, 0f, 0f, 0f
        )
        val idx = mutableListOf<Short>()
        for (f in 0 until 6) {
            val base = (f * 4).toShort()
            idx += listOf(base, (base + 1).toShort(), (base + 2).toShort(), base, (base + 2).toShort(), (base + 3).toShort())
        }
        return GpuMesh(v, idx.toShortArray())
    }

    /** Flat XZ quad facing +Y, centered at origin (-0.5..0.5) */
    fun createPlane(): GpuMesh {
        val v = floatArrayOf(
            -0.5f, 0f, 0.5f, 0f, 1f, 0f, 0f, 1f,
            0.5f, 0f, 0.5f, 0f, 1f, 0f, 1f, 1f,
            0.5f, 0f, -0.5f, 0f, 1f, 0f, 1f, 0f,
            -0.5f, 0f, -0.5f, 0f, 1f, 0f, 0f, 0f
        )
        return GpuMesh(v, shortArrayOf(0, 1, 2, 0, 2, 3))
    }

    /** Vertical XY quad facing +Z (used for crisp Arabic storefront signs & TV screen!) */
    fun createSignQuad(): GpuMesh {
        val v = floatArrayOf(
            -0.5f, -0.5f, 0f, 0f, 0f, 1f, 0f, 1f,
            0.5f, -0.5f, 0f, 0f, 0f, 1f, 1f, 1f,
            0.5f, 0.5f, 0f, 0f, 0f, 1f, 1f, 0f,
            -0.5f, 0.5f, 0f, 0f, 0f, 1f, 0f, 0f
        )
        return GpuMesh(v, shortArrayOf(0, 1, 2, 0, 2, 3))
    }

    /** Subdivided water grid for smooth vertex waves */
    fun createWaterGrid(segsX: Int = 28, segsZ: Int = 18): GpuMesh {
        val verts = mutableListOf<Float>()
        val inds = mutableListOf<Short>()
        for (iz in 0..segsZ) {
            val tz = iz.toFloat() / segsZ
            for (ix in 0..segsX) {
                val tx = ix.toFloat() / segsX
                verts += listOf(tx - 0.5f, 0f, tz - 0.5f, 0f, 1f, 0f, tx, tz)
            }
        }
        val row = segsX + 1
        for (iz in 0 until segsZ) {
            for (ix in 0 until segsX) {
                val a = (iz * row + ix).toShort()
                val b = (a + 1).toShort()
                val c = (a + row).toShort()
                val d = (c + 1).toShort()
                inds += listOf(a, c, b, b, c, d)
            }
        }
        return GpuMesh(verts.toFloatArray(), inds.toShortArray())
    }

    /** Cylinder centered at Y in [-0.5, 0.5], optional taper (topRadius ratio) */
    fun createCylinder(segments: Int = 14, topRatio: Float = 1f): GpuMesh {
        val verts = mutableListOf<Float>()
        val inds = mutableListOf<Short>()

        for (i in 0..segments) {
            val ang = (i.toFloat() / segments) * 2f * PI.toFloat()
            val cx = cos(ang)
            val cz = sin(ang)
            val u = i.toFloat() / segments
            // Bottom ring
            verts += listOf(cx * 0.5f, -0.5f, cz * 0.5f, cx, 0f, cz, u, 1f)
            // Top ring
            verts += listOf(cx * 0.5f * topRatio, 0.5f, cz * 0.5f * topRatio, cx, 0f, cz, u, 0f)
        }
        for (i in 0 until segments) {
            val a = (i * 2).toShort()
            val b = (a + 1).toShort()
            val c = (a + 2).toShort()
            val d = (a + 3).toShort()
            inds += listOf(a, b, c, b, d, c)
        }
        // Top cap center
        val topCenter = (verts.size / 8).toShort()
        verts += listOf(0f, 0.5f, 0f, 0f, 1f, 0f, 0.5f, 0.5f)
        for (i in 0 until segments) {
            inds += listOf(topCenter, (i * 2 + 3).toShort(), (i * 2 + 1).toShort())
        }
        // Bottom cap center
        val botCenter = (verts.size / 8).toShort()
        verts += listOf(0f, -0.5f, 0f, 0f, -1f, 0f, 0.5f, 0.5f)
        for (i in 0 until segments) {
            inds += listOf(botCenter, (i * 2).toShort(), (i * 2 + 2).toShort())
        }
        return GpuMesh(verts.toFloatArray(), inds.toShortArray())
    }

    /** Pointed Mamluk Mosque Dome hemisphere with gentle ribs */
    fun createMosqueDome(stacks: Int = 10, slices: Int = 20): GpuMesh {
        val verts = mutableListOf<Float>()
        val inds = mutableListOf<Short>()
        for (s in 0..stacks) {
            val t = s.toFloat() / stacks
            val phi = t * (PI.toFloat() * 0.5f)
            // Slight pointed ogee profile authentic to Cairo Mamluk domes
            val r = cos(phi) * (1f - 0.14f * t * t)
            val y = sin(phi) * 1.18f
            for (i in 0..slices) {
                val u = i.toFloat() / slices
                val theta = u * 2f * PI.toFloat()
                val rib = 1f + 0.03f * sin(theta * 12f)
                val x = cos(theta) * r * rib
                val z = sin(theta) * r * rib
                val ny = sin(phi).coerceAtLeast(0.1f)
                verts += listOf(x, y, z, cos(theta) * r, ny, sin(theta) * r, u, 1f - t)
            }
        }
        val row = slices + 1
        for (s in 0 until stacks) {
            for (i in 0 until slices) {
                val a = (s * row + i).toShort()
                val b = (a + 1).toShort()
                val c = (a + row).toShort()
                val d = (c + 1).toShort()
                inds += listOf(a, c, b, b, c, d)
            }
        }
        return GpuMesh(verts.toFloatArray(), inds.toShortArray())
    }

    /** Full sphere for sky dome, heads, lamp bulbs, fanoos finials */
    fun createSphere(stacks: Int = 10, slices: Int = 16): GpuMesh {
        val verts = mutableListOf<Float>()
        val inds = mutableListOf<Short>()
        for (s in 0..stacks) {
            val v = s.toFloat() / stacks
            val phi = (v - 0.5f) * PI.toFloat()
            val y = sin(phi)
            val r = cos(phi)
            for (i in 0..slices) {
                val u = i.toFloat() / slices
                val theta = u * 2f * PI.toFloat()
                val x = cos(theta) * r
                val z = sin(theta) * r
                verts += listOf(x * 0.5f, y * 0.5f, z * 0.5f, x, y, z, u, v)
            }
        }
        val row = slices + 1
        for (s in 0 until stacks) {
            for (i in 0 until slices) {
                val a = (s * row + i).toShort()
                val b = (a + 1).toShort()
                val c = (a + row).toShort()
                val d = (c + 1).toShort()
                inds += listOf(a, c, b, b, c, d)
            }
        }
        return GpuMesh(verts.toFloatArray(), inds.toShortArray())
    }
}
