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

    /** Smooth tapered organic capsule with rounded spherical caps (Y centered in [-0.5, 0.5]) for natural human limbs & fingers */
    fun createCapsule(stacks: Int = 10, slices: Int = 14, topR: Float = 0.5f, botR: Float = 0.42f): GpuMesh {
        val verts = mutableListOf<Float>()
        val inds = mutableListOf<Short>()
        for (s in 0..stacks) {
            val v = s.toFloat() / stacks
            val phi = (v - 0.5f) * PI.toFloat()
            val y = sin(phi) * 0.5f
            // Blend radius smoothly from bottom to top while tapering cleanly into rounded caps
            val taper = botR + (topR - botR) * v
            val r = cos(phi) * taper
            val ny = sin(phi)
            val nr = cos(phi)
            for (i in 0..slices) {
                val u = i.toFloat() / slices
                val theta = u * 2f * PI.toFloat()
                val ct = cos(theta)
                val st = sin(theta)
                verts += listOf(ct * r, y, st * r, ct * nr, ny, st * nr, u, 1f - v)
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

    /** Anatomically sculpted tall slender human torso (shoulders -> chest -> waist -> hips), Y in [-0.5, 0.5] */
    fun createTorso(isFemale: Boolean = false, stacks: Int = 12, slices: Int = 18): GpuMesh {
        val verts = mutableListOf<Float>()
        val inds = mutableListOf<Short>()
        for (s in 0..stacks) {
            val v = s.toFloat() / stacks // 0=hips, 0.5=waist, 0.82=chest/shoulders, 1=neck base
            val y = v - 0.5f
            val rx = when {
                isFemale -> when {
                    v < 0.25f -> 0.42f + v * 0.16f       // rounded hips
                    v < 0.52f -> 0.46f - (v - 0.25f) * 0.42f // slender waist
                    v < 0.82f -> 0.345f + (v - 0.52f) * 0.42f // smooth upper chest/shoulders
                    else -> (0.47f * (1f - (v - 0.82f) / 0.21f)).coerceAtLeast(0.08f)
                }
                else -> when {
                    v < 0.22f -> 0.38f + v * 0.12f       // lean hips
                    v < 0.48f -> 0.405f - (v - 0.22f) * 0.18f // athletic waist
                    v < 0.84f -> 0.36f + (v - 0.48f) * 0.42f // tall broader shoulders
                    else -> (0.51f * (1f - (v - 0.84f) / 0.19f)).coerceAtLeast(0.08f)
                }
            }
            val rz = when {
                v < 0.18f -> 0.29f + v * 0.18f
                v < 0.55f -> 0.30f + (if (isFemale) 0.02f else 0f)
                v < 0.86f -> if (isFemale) 0.36f else 0.34f
                else -> (0.32f * (1f - (v - 0.86f) / 0.17f)).coerceAtLeast(0.07f)
            }
            val capNy = when {
                s == 0 -> -0.75f
                s == stacks -> 0.8f
                v > 0.86f -> 0.45f
                else -> 0f
            }
            val nrScale = if (capNy != 0f) 0.65f else 1f
            for (i in 0..slices) {
                val u = i.toFloat() / slices
                val theta = u * 2f * PI.toFloat()
                val ct = cos(theta)
                val st = sin(theta)
                // Gentle pectoral/chest fullness in front (-Z)
                val chestZ = if (st < 0f && v in 0.56f..0.82f) -0.055f * (-st) * (if (isFemale) 1.35f else 0.7f) else 0f
                verts += listOf(ct * rx, y, st * rz + chestZ, ct * nrScale, capNy, st * nrScale, u, 1f - v)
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

    /** Smooth sculpted oval human head with tapered jawline & chin (front faces -Z) */
    fun createHead(stacks: Int = 12, slices: Int = 18): GpuMesh {
        val verts = mutableListOf<Float>()
        val inds = mutableListOf<Short>()
        for (s in 0..stacks) {
            val v = s.toFloat() / stacks
            val phi = (v - 0.5f) * PI.toFloat()
            val y = sin(phi) * 0.5f
            val baseR = cos(phi)
            // Taper lower half into smooth jaw & chin; slightly wider cranium
            val jawNarrow = if (v < 0.42f) 0.76f + 0.24f * (v / 0.42f) else 1.0f + 0.04f * sin((v - 0.42f) * 3f)
            val rx = baseR * 0.43f * jawNarrow
            val rz = baseR * 0.50f * (if (v < 0.35f) 0.88f + 0.12f * (v / 0.35f) else 1.0f)
            for (i in 0..slices) {
                val u = i.toFloat() / slices
                val theta = u * 2f * PI.toFloat()
                val ct = cos(theta)
                val st = sin(theta)
                // Subtle chin protrusion on lower front (-Z)
                val chin = if (st < -0.4f && v in 0.12f..0.34f) -0.045f * (-st) else 0f
                verts += listOf(ct * rx, y, st * rz + chin, ct * baseR, sin(phi), st * baseR, u, 1f - v)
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

    /** Flowing smooth Egyptian Abaya / Galabeya skirt flaring gracefully from waist to ankle */
    fun createDressSkirt(stacks: Int = 10, slices: Int = 18): GpuMesh {
        val verts = mutableListOf<Float>()
        val inds = mutableListOf<Short>()
        for (s in 0..stacks) {
            val v = s.toFloat() / stacks // 0=hem ankle, 1=waist
            val y = v - 0.5f
            val rx = 0.54f - v * 0.19f
            val rz = 0.44f - v * 0.14f
            for (i in 0..slices) {
                val u = i.toFloat() / slices
                val theta = u * 2f * PI.toFloat()
                val pleat = 1f + (1f - v) * 0.055f * sin(theta * 8f)
                val ct = cos(theta)
                val st = sin(theta)
                verts += listOf(ct * rx * pleat, y, st * rz * pleat, ct, 0.15f, st, u, 1f - v)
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

    /** Smoothly rounded automotive body shell (superellipsoid) eliminating harsh boxy edges on cars, buses & tuk-tuks */
    fun createRoundedBox(stacks: Int = 10, slices: Int = 18, sharpness: Float = 0.28f): GpuMesh {
        val verts = mutableListOf<Float>()
        val inds = mutableListOf<Short>()
        fun spow(v: Float, p: Float): Float = kotlin.math.sign(v) * Math.pow(kotlin.math.abs(v).toDouble(), p.toDouble()).toFloat()
        for (s in 0..stacks) {
            val vf = s.toFloat() / stacks
            val phi = (vf - 0.5f) * PI.toFloat()
            val sp = sin(phi)
            val cp = cos(phi)
            val y = spow(sp, sharpness) * 0.5f
            val r = spow(cp, sharpness)
            for (i in 0..slices) {
                val u = i.toFloat() / slices
                val theta = u * 2f * PI.toFloat()
                val ct = cos(theta)
                val st = sin(theta)
                val x = r * spow(ct, sharpness) * 0.5f
                val z = r * spow(st, sharpness) * 0.5f
                verts += listOf(x, y, z, cp * ct, sp, cp * st, u, 1f - vf)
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

    /** Aerodynamic sloped cabin greenhouse (front windshield angled back, smooth roof, sloped rear glass) facing -Z */
    fun createWedgeCabin(): GpuMesh {
        val verts = mutableListOf<Float>()
        val inds = mutableListOf<Short>()
        // Bottom ring (-0.5..0.5 X, -0.5 Y, -0.5..0.5 Z)
        val b = arrayOf(
            floatArrayOf(-0.50f, -0.50f, -0.50f),
            floatArrayOf(0.50f, -0.50f, -0.50f),
            floatArrayOf(0.50f, -0.50f, 0.50f),
            floatArrayOf(-0.50f, -0.50f, 0.50f)
        )
        // Tapered roof ring (sloped windshield front -Z, tapered sides & rear)
        val t = arrayOf(
            floatArrayOf(-0.41f, 0.50f, -0.22f),
            floatArrayOf(0.41f, 0.50f, -0.22f),
            floatArrayOf(0.41f, 0.50f, 0.36f),
            floatArrayOf(-0.41f, 0.50f, 0.36f)
        )
        fun addQuad(p0: FloatArray, p1: FloatArray, p2: FloatArray, p3: FloatArray, nx: Float, ny: Float, nz: Float) {
            val base = (verts.size / 8).toShort()
            verts += listOf(p0[0], p0[1], p0[2], nx, ny, nz, 0f, 1f)
            verts += listOf(p1[0], p1[1], p1[2], nx, ny, nz, 1f, 1f)
            verts += listOf(p2[0], p2[1], p2[2], nx, ny, nz, 1f, 0f)
            verts += listOf(p3[0], p3[1], p3[2], nx, ny, nz, 0f, 0f)
            inds += listOf(base, (base + 1).toShort(), (base + 2).toShort(), base, (base + 2).toShort(), (base + 3).toShort())
        }
        addQuad(b[0], b[1], t[1], t[0], 0f, 0.45f, -0.89f) // Sloped windshield
        addQuad(b[2], b[3], t[3], t[2], 0f, 0.40f, 0.91f)  // Sloped rear window
        addQuad(b[1], b[2], t[2], t[1], 0.96f, 0.25f, 0f)  // Right side glass
        addQuad(b[3], b[0], t[0], t[3], -0.96f, 0.25f, 0f) // Left side glass
        addQuad(t[0], t[1], t[2], t[3], 0f, 1f, 0f)        // Smooth roof
        return GpuMesh(verts.toFloatArray(), inds.toShortArray())
    }
}

