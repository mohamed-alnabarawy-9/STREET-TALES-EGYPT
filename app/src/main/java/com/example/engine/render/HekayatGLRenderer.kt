package com.example.engine.render

import android.content.Context
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.model.BuildingStyle
import com.example.data.model.CameraMode
import com.example.data.model.FurnitureType
import com.example.data.model.GameScreen
import com.example.data.model.GameUiState
import com.example.data.model.NpcEntity
import com.example.data.model.OutfitStyle
import com.example.data.model.SignType
import com.example.data.model.VehicleEntity
import com.example.data.model.VehicleType
import com.example.data.model.WorldBuildingBox
import com.example.engine.systems.AtmosphereLighting
import com.example.engine.systems.TimeCalendarSystem
import com.example.engine.world.EgyptianWorldData
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class HekayatGLRenderer(
    private val context: Context,
    private val onFrameTick: (dtSeconds: Float, fps: Int) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile var stateSnapshot: GameUiState = GameUiState()

    private lateinit var worldShader: ShaderProgram
    private lateinit var skyShader: ShaderProgram
    private lateinit var waterShader: ShaderProgram
    private lateinit var textures: TextureBundle

    private lateinit var boxMesh: GpuMesh
    private lateinit var planeMesh: GpuMesh
    private lateinit var signMesh: GpuMesh
    private lateinit var cylinderMesh: GpuMesh
    private lateinit var taperCylMesh: GpuMesh
    private lateinit var domeMesh: GpuMesh
    private lateinit var sphereMesh: GpuMesh
    private lateinit var waterMesh: GpuMesh

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)

    private var lastFrameNs = System.nanoTime()
    private var animTime = 0f
    private var fpsAccum = 0f
    private var fpsFrames = 0
    private var currentFps = 60

    private var camX = 0f
    private var camY = 6f
    private var camZ = 40f
    private var lookX = 0f
    private var lookY = 1.5f
    private var lookZ = 0f
    private var camInitialized = false
    private var frameCount = 0
    private var initStage = 0 // 0=first clear, 1=worldShader, 2=skyShader, 3=waterShader, 4=meshes, 5=textures, 6=ready

    fun cancelBackgroundWork() {
        if (::textures.isInitialized) {
            textures.release(deleteGl = false)
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        // Old EGL context handles are invalid when onSurfaceCreated re-runs; only stop background baking/bitmaps.
        if (::textures.isInitialized) {
            textures.release(deleteGl = false)
        }

        // Keep onSurfaceCreated ultra-fast so SurfaceView posts its first buffer immediately to SurfaceSyncGroup.
        initStage = 0
        frameCount = 0
        camInitialized = false
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 56f, aspect, 0.25f, 340f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        animTime += dt
        frameCount++

        // Stagger GL resource creation across initial frames so frame 1 flushes immediately in <2ms
        // and no single cold-launch frame stalls SurfaceSyncGroup on software GL (SwiftShader) or devices.
        if (initStage < 6) {
            val atm0 = TimeCalendarSystem.computeAtmosphere(stateSnapshot.calendar.hour)
            GLES20.glClearColor(atm0.fogR, atm0.fogG, atm0.fogB, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            when (initStage) {
                0 -> Unit // Frame 1: pure clear frame ONLY so SurfaceView syncs immediately!
                1 -> worldShader = ShaderProgram(ShaderLibrary.WORLD_VERTEX, ShaderLibrary.WORLD_FRAGMENT)
                2 -> skyShader = ShaderProgram(ShaderLibrary.SKY_VERTEX, ShaderLibrary.SKY_FRAGMENT)
                3 -> waterShader = ShaderProgram(ShaderLibrary.WATER_VERTEX, ShaderLibrary.WATER_FRAGMENT)
                4 -> {
                    boxMesh = MeshBuilder.createBox()
                    planeMesh = MeshBuilder.createPlane()
                    signMesh = MeshBuilder.createSignQuad()
                    cylinderMesh = MeshBuilder.createCylinder(12, 1f)
                    taperCylMesh = MeshBuilder.createCylinder(10, 0.55f)
                    domeMesh = MeshBuilder.createMosqueDome(8, 16)
                    sphereMesh = MeshBuilder.createSphere(8, 14)
                    waterMesh = MeshBuilder.createWaterGrid(18, 12)
                }
                5 -> textures = TextureBundle(context, startDelayMs = 250L)
            }
            initStage++
            return
        }

        // Upload up to 2 baked textures per frame smoothly with zero stutter
        textures.uploadPendingBatch(maxCount = 2)

        fpsAccum += dt
        fpsFrames++
        if (fpsAccum >= 0.6f) {
            currentFps = (fpsFrames / fpsAccum).toInt().coerceIn(1, 120)
            fpsAccum = 0f
            fpsFrames = 0
        }

        onFrameTick(dt, currentFps)

        val st = stateSnapshot
        val atm = TimeCalendarSystem.computeAtmosphere(st.calendar.hour)
        val quality = st.settings.graphicsQuality

        updateCamera(st, dt)

        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glClearColor(atm.fogR, atm.fogG, atm.fogB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Sky dome (always drawn centered on camera, depth write disabled)
        drawSkyDome(atm)

        // 2. Prepare world shader shared uniforms
        worldShader.use()
        val fogDensity = when {
            st.detention.isDetained || st.player.isInsideHome -> 0.006f
            quality.drawDistance < 100f -> 0.011f
            quality.drawDistance < 150f -> 0.0075f
            else -> 0.0052f
        }
        GLES20.glUniform3f(worldShader.unif("uSunDir"), atm.sunDirX, atm.sunDirY, atm.sunDirZ)
        GLES20.glUniform3f(worldShader.unif("uSunColor"), atm.sunR, atm.sunG, atm.sunB)
        GLES20.glUniform3f(worldShader.unif("uAmbientColor"), atm.ambientR, atm.ambientG, atm.ambientB)
        GLES20.glUniform3f(worldShader.unif("uFogColor"), atm.fogR, atm.fogG, atm.fogB)
        GLES20.glUniform1f(worldShader.unif("uFogDensity"), fogDensity)
        GLES20.glUniform3f(worldShader.unif("uCamPos"), camX, camY, camZ)
        GLES20.glUniform1f(worldShader.unif("uNightFactor"), atm.nightFactor)

        if (st.detention.isDetained) {
            drawPoliceStationCell(st, atm)
            drawPlayerCharacter(st)
            return
        }

        if (st.player.isInsideHome) {
            drawApartmentInterior(st, atm)
            drawPlayerCharacter(st)
            return
        }

        // 3. Exterior Egyptian City
        drawGroundAndRoads()
        drawNileCorniche(atm)
        drawDistantCairoSkyline(atm)
        drawBuildings(st, atm, quality.drawDistance, quality.detailBuildings)
        drawCafeVeranda(atm)
        drawOverheadCablesAndBunting(atm, quality.detailBuildings)
        drawCctvCameras(atm)
        drawStreetProps(st, atm, quality.drawDistance, quality.showLanternGlow)
        if (st.calendar.currentEvent.isRamadan) {
            drawRamadanDecorations(atm, quality.showLanternGlow)
        }
        drawVehicles(st, atm, quality.drawDistance, quality.showShadows)
        drawNpcs(st, quality.drawDistance, quality.maxActiveNpcs, quality.showShadows)
        if (st.cameraMode != CameraMode.FIRST_PERSON || st.player.currentVehicleId != null) {
            if (st.player.currentVehicleId == null) {
                drawPlayerCharacter(st)
            }
        }
        drawMissionBeacon(st)
    }

    private fun smoothCamTo(tx: Float, ty: Float, tz: Float, lx: Float, ly: Float, lz: Float, dt: Float, speed: Float = 10f) {
        if (!camInitialized) {
            camX = tx; camY = ty; camZ = tz
            lookX = lx; lookY = ly; lookZ = lz
            camInitialized = true
        } else {
            val k = (speed * dt).coerceIn(0.08f, 1f)
            camX += (tx - camX) * k
            camY += (ty - camY) * k
            camZ += (tz - camZ) * k
            lookX += (lx - lookX) * k
            lookY += (ly - lookY) * k
            lookZ += (lz - lookZ) * k
        }
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
    }

    private fun updateCamera(st: GameUiState, dt: Float) {
        if (st.screen == GameScreen.TITLE) {
            val ang = animTime * 0.12f + 0.55f
            val r = 46f
            val tx = sin(ang) * r
            val tz = 8f + cos(ang) * r
            val ty = 14.5f + sin(animTime * 0.25f) * 2.2f
            camX = tx; camY = ty; camZ = tz
            lookX = 0f; lookY = 6.5f; lookZ = -16f
            Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 0f, 6.5f, -16f, 0f, 1f, 0f)
            camInitialized = false
            return
        }

        val p = st.player
        val veh = st.activeVehicle

        if (st.detention.isDetained) {
            val yaw = st.cameraYaw
            val pitch = st.cameraPitch.coerceIn(-0.12f, 0.45f)
            val dist = 3.8f
            val tx = (p.x + sin(yaw) * cos(pitch) * dist).coerceIn(
                EgyptianWorldData.POLICE_STATION_X - EgyptianWorldData.POLICE_STATION_HALF_W + 0.7f,
                EgyptianWorldData.POLICE_STATION_X + EgyptianWorldData.POLICE_STATION_HALF_W - 0.7f
            )
            val ty = (1.65f + sin(pitch) * dist).coerceIn(0.95f, 2.95f)
            val tz = (p.z + cos(yaw) * cos(pitch) * dist).coerceIn(
                EgyptianWorldData.POLICE_STATION_Z - EgyptianWorldData.POLICE_STATION_HALF_D + 0.7f,
                EgyptianWorldData.POLICE_STATION_Z + EgyptianWorldData.POLICE_STATION_HALF_D - 0.7f
            )
            smoothCamTo(tx, ty, tz, p.x, 1.35f, p.z, dt, 11f)
            return
        }

        if (p.isInsideHome) {
            val yaw = st.cameraYaw
            val pitch = st.cameraPitch.coerceIn(-0.18f, 0.55f)
            val dist = if (st.cameraMode == CameraMode.FIRST_PERSON) 0.1f else 4.2f
            val tx = (p.x + sin(yaw) * cos(pitch) * dist).coerceIn(EgyptianWorldData.HOME_INTERIOR_X - 5.9f, EgyptianWorldData.HOME_INTERIOR_X + 5.9f)
            val ty = (1.65f + sin(pitch) * dist).coerceIn(0.8f, 3.2f)
            val tz = (p.z + cos(yaw) * cos(pitch) * dist).coerceIn(EgyptianWorldData.HOME_INTERIOR_Z - 4.4f, EgyptianWorldData.HOME_INTERIOR_Z + 4.4f)
            val lx = if (st.cameraMode == CameraMode.FIRST_PERSON) p.x - sin(yaw) * 4f else p.x
            val lz = if (st.cameraMode == CameraMode.FIRST_PERSON) p.z - cos(yaw) * 4f else p.z
            smoothCamTo(tx, ty, tz, lx, 1.45f, lz, dt, 12f)
            return
        }

        if (veh != null) {
            val speedRatio = (abs(veh.speed) / veh.type.maxSpeed).coerceIn(0f, 1f)
            if (st.cameraMode == CameraMode.HOOD_DRIVE || st.cameraMode == CameraMode.FIRST_PERSON) {
                val fx = -sin(veh.yaw)
                val fz = -cos(veh.yaw)
                val tx = veh.x + fx * (veh.type.length * 0.15f)
                val ty = veh.type.height * 0.88f + veh.suspensionOffset
                val tz = veh.z + fz * (veh.type.length * 0.15f)
                smoothCamTo(tx, ty, tz, tx + fx * 18f, ty - 0.5f, tz + fz * 18f, dt, 18f)
            } else {
                val dist = (veh.type.length * 1.45f + 3.2f) + speedRatio * 2.1f
                val height = (veh.type.height * 1.05f + 1.8f)
                val desiredX = veh.x + sin(veh.yaw) * dist
                val desiredZ = veh.z + cos(veh.yaw) * dist
                val safe = clampCameraAgainstBuildings(veh.x, veh.z, desiredX, desiredZ)
                smoothCamTo(safe.first, height + veh.suspensionOffset * 0.5f, safe.second, veh.x, veh.type.height * 0.65f, veh.z, dt, 9.5f)
            }
            return
        }

        // On foot: 1st-person or comfortable over-the-shoulder 3rd-person orbit camera with wall collision clamp
        val yaw = st.cameraYaw
        val pitch = st.cameraPitch.coerceIn(-0.15f, 0.72f)
        if (st.cameraMode == CameraMode.FIRST_PERSON) {
            val tx = p.x
            val ty = p.y + 1.66f
            val tz = p.z
            val lx = tx - sin(yaw) * cos(pitch) * 12f
            val ly = ty - sin(pitch) * 6f
            val lz = tz - cos(yaw) * cos(pitch) * 12f
            smoothCamTo(tx, ty, tz, lx, ly, lz, dt, 22f)
        } else {
            val dist = 5.6f
            val targetX = p.x
            val targetY = p.y + 1.55f
            val targetZ = p.z
            val desiredX = targetX + sin(yaw) * cos(pitch) * dist
            val desiredZ = targetZ + cos(yaw) * cos(pitch) * dist
            val safe = clampCameraAgainstBuildings(targetX, targetZ, desiredX, desiredZ)
            val ty = (targetY + sin(pitch) * dist + 0.72f).coerceAtLeast(1.25f)
            smoothCamTo(safe.first, ty, safe.second, targetX, targetY, targetZ, dt, 11f)
        }
    }

    private fun clampCameraAgainstBuildings(origX: Float, origZ: Float, desX: Float, desZ: Float): Pair<Float, Float> {
        val steps = 5
        var lastSafeX = origX
        var lastSafeZ = origZ
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val tx = origX + (desX - origX) * t
            val tz = origZ + (desZ - origZ) * t
            var blocked = false
            for (b in EgyptianWorldData.buildings) {
                if (!b.collides) continue
                if (abs(tx - b.x) < b.width * 0.5f + 0.5f && abs(tz - b.z) < b.depth * 0.5f + 0.5f) {
                    blocked = true
                    break
                }
            }
            if (blocked) break
            lastSafeX = tx
            lastSafeZ = tz
        }
        return lastSafeX to lastSafeZ
    }

    private fun drawSkyDome(atm: AtmosphereLighting) {
        GLES20.glDepthMask(false)
        GLES20.glCullFace(GLES20.GL_FRONT)
        skyShader.use()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camX, camY, camZ)
        Matrix.scaleM(modelMatrix, 0, 260f, 260f, 260f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(skyShader.unif("uMVP"), 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(skyShader.unif("uTopColor"), atm.skyTopR, atm.skyTopG, atm.skyTopB)
        GLES20.glUniform3f(skyShader.unif("uHorizonColor"), atm.skyHorizonR, atm.skyHorizonG, atm.skyHorizonB)
        GLES20.glUniform3f(skyShader.unif("uSunDir"), atm.sunDirX, atm.sunDirY, atm.sunDirZ)
        GLES20.glUniform3f(skyShader.unif("uSunColor"), atm.sunR, atm.sunG, atm.sunB)
        GLES20.glUniform1f(skyShader.unif("uNightFactor"), atm.nightFactor)
        GLES20.glUniform1f(skyShader.unif("uTime"), animTime)
        sphereMesh.draw(skyShader.attr("aPos"), -1, -1)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glDepthMask(true)
    }

    private fun drawGroundAndRoads() {
        // Sidewalk/base city ground
        drawTextured(
            planeMesh, textures.sidewalk, 0f, -0.02f, -4f,
            230f, 1f, 165f, 0f, 0f, 0f,
            0xFFFFFFFF.toInt(), uvX = 32f, uvY = 24f
        )

        // Grand Mosque warm stone courtyard plaza
        drawTextured(
            planeMesh, textures.plazaTile, 0f, 0.01f, -32f,
            46f, 1f, 44f, 0f, 0f, 0f,
            0xFFFFFFFF.toInt(), uvX = 8f, uvY = 8f
        )

        // Asphalt Roads from single source of truth
        for (r in EgyptianWorldData.roads) {
            val cx = (r.x1 + r.x2) * 0.5f
            val cz = (r.z1 + r.z2) * 0.5f
            val w = abs(r.x2 - r.x1)
            val d = abs(r.z2 - r.z1)
            drawTextured(
                planeMesh, textures.asphalt, cx, 0.03f, cz,
                w, 1f, d, 0f, 0f, 0f,
                0xFFFFFFFF.toInt(), uvX = w / 8f, uvY = d / 8f
            )

            // Dashed yellow/white Egyptian lane dividers
            if (!r.isVertical) {
                var sx = -96f
                while (sx <= 96f) {
                    drawSolid(planeMesh, sx, 0.05f, cz, 3.2f, 1f, 0.24f, 0f, 0xFFE6C55C.toInt())
                    sx += 8.5f
                }
                // Classic Egyptian black-and-white painted curb strips along edges
                var kx = -98f
                var white = true
                while (kx <= 98f) {
                    val col = if (white) 0xFFEAE6DF.toInt() else 0xFF1F2227.toInt()
                    drawSolid(boxMesh, kx, 0.12f, r.z1 - 0.25f, 2.2f, 0.24f, 0.45f, 0f, col)
                    drawSolid(boxMesh, kx, 0.12f, r.z2 + 0.25f, 2.2f, 0.24f, 0.45f, 0f, col)
                    white = !white
                    kx += 2.2f
                }
            } else {
                var sz = -56f
                while (sz <= 58f) {
                    drawSolid(planeMesh, cx, 0.05f, sz, 0.24f, 1f, 3.2f, 0f, 0xFFE6C55C.toInt())
                    sz += 8.5f
                }
            }
        }

        // Crosswalk zebra stripes at major intersections
        for (ix in listOf(0f, -50f, 50f)) {
            for (iz in listOf(1f, 40f)) {
                for (k in -2..2) {
                    drawSolid(planeMesh, ix + k * 1.4f, 0.055f, iz - 6.8f, 0.7f, 1f, 2.2f, 0f, 0xFFEEEEEE.toInt())
                    drawSolid(planeMesh, ix + k * 1.4f, 0.055f, iz + 6.8f, 0.7f, 1f, 2.2f, 0f, 0xFFEEEEEE.toInt())
                }
            }
        }

        // Speed bumps (yellow & black stripes!)
        for (b in EgyptianWorldData.speedBumps) {
            drawSolid(boxMesh, b.x, 0.08f, b.z, b.width, 0.18f, b.depth, 0f, 0xFFD9B23B.toInt())
            drawSolid(boxMesh, b.x, 0.09f, b.z, b.width * 0.35f, 0.19f, b.depth * 0.95f, 0f, 0xFF222222.toInt())
        }
    }

    private fun drawNileCorniche(atm: AtmosphereLighting) {
        // Promenade walkway along shoreline
        drawTextured(
            planeMesh, textures.plazaTile, 0f, 0.08f, -81.5f,
            220f, 1f, 10.5f, 0f, 0f, 0f, 0xFFEFE6D6.toInt(), uvX = 30f, uvY = 2f
        )
        // Coastal stone balustrade overlooking the Nile
        drawSolid(boxMesh, 0f, 0.65f, -86.2f, 220f, 1.3f, 0.65f, 0f, 0xFFDCCBB0.toInt())
        var bx = -100f
        while (bx <= 100f) {
            drawSolid(boxMesh, bx, 0.95f, -86.2f, 0.85f, 1.9f, 0.85f, 0f, 0xFFC5B194.toInt())
            // Wooden benches facing the Nile view
            if (bx % 20f == 0f) {
                drawSolid(boxMesh, bx, 0.5f, -83.8f, 2.4f, 0.14f, 0.65f, 0f, 0xFF6B4226.toInt())
                drawSolid(boxMesh, bx, 0.85f, -83.45f, 2.4f, 0.55f, 0.12f, 0f, 0xFF6B4226.toInt())
            }
            bx += 10f
        }

        // Animated Nile / Mediterranean Water surface
        waterShader.use()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, -0.9f, -152f)
        Matrix.scaleM(modelMatrix, 0, 320f, 1f, 134f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(waterShader.unif("uMVP"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(waterShader.unif("uModel"), 1, false, modelMatrix, 0)
        GLES20.glUniform1f(waterShader.unif("uTime"), animTime)
        GLES20.glUniform3f(waterShader.unif("uSunDir"), atm.sunDirX, atm.sunDirY, atm.sunDirZ)
        GLES20.glUniform3f(waterShader.unif("uSunColor"), atm.sunR, atm.sunG, atm.sunB)
        GLES20.glUniform3f(waterShader.unif("uFogColor"), atm.fogR, atm.fogG, atm.fogB)
        GLES20.glUniform1f(waterShader.unif("uFogDensity"), 0.0055f)
        GLES20.glUniform3f(waterShader.unif("uCamPos"), camX, camY, camZ)
        GLES20.glUniform1f(waterShader.unif("uNightFactor"), atm.nightFactor)
        waterMesh.draw(waterShader.attr("aPos"), -1, waterShader.attr("aUv"))

        // Restore world shader for subsequent draws
        worldShader.use()

        // Drifting Egyptian Felucca sailboats on the Nile!
        val felX = sin(animTime * 0.08f) * 35f - 8f
        drawFelucca(felX, -108f, 1.4f + sin(animTime * 0.08f) * 0.25f)
        val fel2X = -sin(animTime * 0.055f + 1.2f) * 42f + 26f
        drawFelucca(fel2X, -124f, -1.6f)
    }

    private fun drawFelucca(x: Float, z: Float, yawRad: Float) {
        val bob = sin(animTime * 1.9f + x * 0.1f) * 0.14f
        drawSolid(boxMesh, x, -0.45f + bob, z, 2.2f, 0.8f, 7.2f, yawRad, 0xFF5D3A24.toInt())
        drawSolid(cylinderMesh, x, 3.2f + bob, z, 0.16f, 6.8f, 0.16f, yawRad, 0xFF3E2617.toInt())
        // Iconic white triangular sail approximated by tilted quad
        drawSolid(boxMesh, x, 3.5f + bob, z - 0.9f, 0.1f, 5.2f, 3.4f, yawRad + 0.12f, 0xFFF7F2E7.toInt())
    }

    private fun drawDistantCairoSkyline(atm: AtmosphereLighting) {
        // Distant far bank across the Nile + Iconic Cairo Tower silhouette!
        drawSolid(planeMesh, 0f, -0.2f, -218f, 320f, 1f, 32f, 0f, 0xFF8C7A63.toInt())
        // Cairo Tower landmark across the Nile
        drawSolid(taperCylMesh, -18f, 22f, -210f, 7.5f, 44f, 7.5f, 0f, 0xFFC5B9A6.toInt())
        drawSolid(cylinderMesh, -18f, 45f, -210f, 9.5f, 3.5f, 9.5f, 0f, 0xFFD9CDBA.toInt())
        drawSolid(sphereMesh, -18f, 49f, -210f, 1.4f, 1.4f, 1.4f, 0f, 0xFFFF5555.toInt(), emissive = 0.8f)

        // Subtle skyline apartment blocks across the river
        val heights = floatArrayOf(18f, 28f, 15f, 34f, 22f, 26f, 19f, 30f, 16f, 24f)
        for (i in heights.indices) {
            val sx = -95f + i * 21f
            val h = heights[i]
            drawSolid(boxMesh, sx, h * 0.5f, -214f, 16f, h, 12f, 0f, if (atm.nightFactor > 0.5f) 0xFF283040.toInt() else 0xFFB8A994.toInt())
        }
    }

    private fun drawBuildings(st: GameUiState, atm: AtmosphereLighting, maxDist: Float, detailBuildings: Boolean) {
        for (b in EgyptianWorldData.buildings) {
            val d = hypot(b.x - camX, b.z - camZ)
            if (d > maxDist + 28f) continue

            when (b.style) {
                BuildingStyle.MOSQUE_MAIN -> drawGrandMosque(b, atm)
                BuildingStyle.MOSQUE_MINARET -> drawMinaret(b, atm)
                BuildingStyle.KHAN_ARCH -> drawKhanArch(b)
                BuildingStyle.MARKET_STALL -> drawMarketStall(b)
                BuildingStyle.GAS_STATION_CANOPY -> drawGasStation(b, atm)
                else -> drawCityBuilding(b, atm, st, detailBuildings && d < 68f)
            }
        }
    }

    private fun drawGrandMosque(b: WorldBuildingBox, atm: AtmosphereLighting) {
        // Stepped marble base
        drawSolid(boxMesh, b.x, 0.45f, b.z, b.width + 3f, 0.9f, b.depth + 3f, 0f, 0xFFD9C7A3.toInt())
        // Main Ablaq striped sanctuary body
        drawTextured(
            boxMesh, textures.mosqueAblaq, b.x, b.height * 0.5f + 0.5f, b.z,
            b.width, b.height, b.depth, 0f, 0f, 0f,
            0xFFFFFFFF.toInt(), uvX = 3f, uvY = 2f, windowGlow = 1f
        )
        // Grand central drum & ribbed Mamluk dome
        drawSolid(cylinderMesh, b.x, b.height + 2.2f, b.z, 13.5f, 4.2f, 13.5f, 0f, 0xFFD6BA8A.toInt())
        drawSolid(domeMesh, b.x, b.height + 3.9f, b.z, 7.1f, 8.2f, 7.1f, 0f, 0xFFD7C29E.toInt(), specular = 0.25f)
        // Golden finial spire & crescent ball
        drawSolid(cylinderMesh, b.x, b.height + 15.2f, b.z, 0.4f, 3.2f, 0.4f, 0f, 0xFFF4B942.toInt(), specular = 0.9f, emissive = 0.25f + atm.lampIntensity * 0.35f)
        drawSolid(sphereMesh, b.x, b.height + 17.0f, b.z, 1.1f, 1.1f, 1.1f, 0f, 0xFFF4B942.toInt(), specular = 0.9f, emissive = 0.3f)

        // Two smaller flanking side domes
        for (ox in listOf(-9f, 9f)) {
            drawSolid(cylinderMesh, b.x + ox, b.height + 1.1f, b.z + 2f, 6.2f, 2.2f, 6.2f, 0f, 0xFFD6BA8A.toInt())
            drawSolid(domeMesh, b.x + ox, b.height + 2.1f, b.z + 2f, 3.2f, 4.0f, 3.2f, 0f, 0xFFCDB692.toInt())
        }
        // Grand arched entrance portal facing South plaza
        drawSolid(boxMesh, b.x, 4.4f, b.z + b.depth * 0.5f + 0.6f, 6.8f, 8.8f, 1.4f, 0f, 0xFFDFC799.toInt())
        drawSolid(boxMesh, b.x, 2.8f, b.z + b.depth * 0.5f + 0.9f, 3.4f, 5.6f, 1.0f, 0f, 0xFF2B2017.toInt())
    }

    private fun drawMinaret(b: WorldBuildingBox, atm: AtmosphereLighting) {
        // Lower square shaft
        drawTextured(boxMesh, textures.mosqueAblaq, b.x, 7f, b.z, b.width, 14f, b.depth, 0f, 0f, 0f, 0xFFFFFFFF.toInt(), uvX = 1f, uvY = 2f)
        // First balcony
        drawSolid(cylinderMesh, b.x, 14.3f, b.z, b.width * 1.45f, 1.1f, b.depth * 1.45f, 0f, 0xFFD6B985.toInt())
        // Middle octagonal tier
        drawSolid(cylinderMesh, b.x, 19.5f, b.z, b.width * 0.85f, 9.5f, b.depth * 0.85f, 0f, 0xFFE2CCA4.toInt())
        // Upper balcony (lit warmly at night!)
        drawSolid(cylinderMesh, b.x, 24.5f, b.z, b.width * 1.25f, 1.0f, b.depth * 1.25f, 0f, 0xFFF4B942.toInt(), emissive = atm.lampIntensity * 0.5f)
        // Top slender lantern & bulb finial
        drawSolid(taperCylMesh, b.x, 28.0f, b.z, b.width * 0.6f, 6.5f, b.depth * 0.6f, 0f, 0xFFDCC496.toInt())
        drawSolid(domeMesh, b.x, 31.0f, b.z, b.width * 0.35f, 2.8f, b.depth * 0.35f, 0f, 0xFFD4A856.toInt(), emissive = atm.lampIntensity * 0.25f)
        drawSolid(sphereMesh, b.x, 34.8f, b.z, 0.85f, 0.85f, 0.85f, 0f, 0xFFF4B942.toInt(), emissive = 0.35f + atm.lampIntensity * 0.45f)
    }

    private fun drawKhanArch(b: WorldBuildingBox) {
        drawSolid(boxMesh, b.x, b.height * 0.5f, b.z - b.depth * 0.5f + 0.8f, 2.2f, b.height, 1.6f, 0f, 0xFFB89668.toInt())
        drawSolid(boxMesh, b.x, b.height * 0.5f, b.z + b.depth * 0.5f - 0.8f, 2.2f, b.height, 1.6f, 0f, 0xFFB89668.toInt())
        drawSolid(boxMesh, b.x, b.height - 0.9f, b.z, 2.6f, 1.8f, b.depth, 0f, 0xFFA67C4E.toInt())
        drawSolid(boxMesh, b.x, b.height - 1.9f, b.z, 2.0f, 0.6f, b.depth - 1f, 0f, 0xFFF4B942.toInt(), emissive = 0.15f)
    }

    private fun drawMarketStall(b: WorldBuildingBox) {
        // Wooden counter & striped awning
        drawSolid(boxMesh, b.x, 0.55f, b.z, b.width, 1.1f, b.depth, 0f, 0xFF7B4F2B.toInt())
        drawSolid(boxMesh, b.x, 2.55f, b.z, b.width + 0.5f, 0.28f, b.depth + 0.8f, 0f, b.awningColorHex)
        // Poles
        for (ox in listOf(-b.width * 0.46f, b.width * 0.46f)) {
            drawSolid(cylinderMesh, b.x + ox, 1.35f, b.z + b.depth * 0.42f, 0.14f, 2.5f, 0.14f, 0f, 0xFF4A311D.toInt())
        }
        // Colorful fruit/spice crates on counter
        drawSolid(boxMesh, b.x - 1.1f, 1.25f, b.z, 0.9f, 0.35f, 0.7f, 0f, 0xFFD96B43.toInt())
        drawSolid(boxMesh, b.x, 1.25f, b.z, 0.9f, 0.35f, 0.7f, 0f, 0xFFE8B931.toInt())
        drawSolid(boxMesh, b.x + 1.1f, 1.25f, b.z, 0.9f, 0.35f, 0.7f, 0f, 0xFF3A7D44.toInt())
    }

    private fun drawGasStation(b: WorldBuildingBox, atm: AtmosphereLighting) {
        // Illuminated fuel canopy
        drawSolid(boxMesh, b.x, 5.2f, b.z, b.width, 0.9f, b.depth, 0f, 0xFF0E614B.toInt(), emissive = atm.lampIntensity * 0.28f)
        drawSolid(boxMesh, b.x, 5.75f, b.z, b.width + 0.4f, 0.25f, b.depth + 0.4f, 0f, 0xFFF2C94C.toInt())
        for (ox in listOf(-6.5f, 6.5f)) {
            for (oz in listOf(-4.5f, 4.5f)) {
                drawSolid(cylinderMesh, b.x + ox, 2.6f, b.z + oz, 0.55f, 5.2f, 0.55f, 0f, 0xFFE5E9F0.toInt())
            }
        }
        // Fuel pumps
        for (ox in listOf(-3.5f, 0f, 3.5f)) {
            drawSolid(boxMesh, b.x + ox, 1.0f, b.z, 0.9f, 2.0f, 0.6f, 0f, 0xFF1E8465.toInt())
            drawSolid(boxMesh, b.x + ox, 1.5f, b.z + 0.32f, 0.6f, 0.5f, 0.08f, 0f, 0xFFFDF8E1.toInt(), emissive = 0.45f)
        }
        drawBuildingSign(b, atm)
    }

    private fun drawCityBuilding(b: WorldBuildingBox, atm: AtmosphereLighting, st: GameUiState, showDetails: Boolean) {
        val tex = when (b.style) {
            BuildingStyle.SHAABI_BRICK -> textures.shaabiBrickFacade
            BuildingStyle.CORNICHE_COASTAL -> textures.coastalFacade
            else -> textures.sandstoneFacade
        }
        val uvX = (b.width / 10f).coerceAtLeast(1f)
        val uvY = (b.height / 10f).coerceAtLeast(1f)
        drawTextured(
            boxMesh, tex, b.x, b.height * 0.5f, b.z,
            b.width, b.height, b.depth, 0f, 0f, 0f,
            0xFFFFFFFF.toInt(), uvX = uvX, uvY = uvY, windowGlow = 1f
        )
        // Roof parapet ledge
        drawSolid(boxMesh, b.x, b.height + 0.35f, b.z, b.width + 0.6f, 0.7f, b.depth + 0.6f, 0f, 0xFF9C8468.toInt())

        // Ground-floor awning
        if (b.hasAwning) {
            val az = if (b.signFace == 'N') b.z - b.depth * 0.5f - 1.3f else b.z + b.depth * 0.5f + 1.3f
            if (b.signFace == 'E') {
                drawSolid(boxMesh, b.x + b.width * 0.5f + 1.3f, 3.6f, b.z, 2.8f, 0.25f, b.depth * 0.75f, 0f, b.awningColorHex)
            } else {
                drawSolid(boxMesh, b.x, 3.6f, az, b.width * 0.88f, 0.25f, 2.8f, 0f, b.awningColorHex)
            }
        }

        // Reference-inspired projecting 3D balconies, black wrought-iron railings, AC units & green rolling shop shutters!
        if (showDetails && b.height >= 12f && (b.signFace == 'N' || b.signFace == 'S')) {
            val faceDir = if (b.signFace == 'N') -1f else 1f
            val wallZ = b.z + faceDir * (b.depth * 0.5f)
            val balconyZ = wallZ + faceDir * 0.65f
            val railZ = wallZ + faceDir * 1.22f
            val floors = ((b.height - 5f) / 3.8f).toInt().coerceIn(1, 3)

            // Corrugated green metal rolling shop shutter (iconic Egyptian bakery/shop detail!)
            if (b.signType == SignType.BAKERY_EL_SAADA || b.signType == SignType.GROCERY_ABU_MOHAMED || b.signType == SignType.WORKSHOP_HASSAN) {
                val shutterZ = wallZ + faceDir * 0.14f
                val shutterW = (b.width * 0.62f).coerceAtMost(7.6f)
                drawSolid(boxMesh, b.x, 1.8f, shutterZ, shutterW, 3.2f, 0.12f, 0f, 0xFF1F4E30.toInt())
                for (sy in 0..4) {
                    drawSolid(boxMesh, b.x, 0.55f + sy * 0.6f, shutterZ + faceDir * 0.08f, shutterW, 0.09f, 0.06f, 0f, 0xFF143520.toInt())
                }
            }

            // Concrete balconies + dark vertical iron bars + AC split boxes
            for (f in 0 until floors) {
                val by = 6.2f + f * 3.8f
                val bw = (b.width * 0.64f).coerceIn(4.2f, 8.8f)
                // Slab
                drawSolid(boxMesh, b.x, by, balconyZ, bw, 0.22f, 1.32f, 0f, 0xFFB8A994.toInt())
                // Top handrail & bottom bar
                drawSolid(boxMesh, b.x, by + 1.05f, railZ, bw, 0.08f, 0.08f, 0f, 0xFF191C22.toInt())
                drawSolid(boxMesh, b.x, by + 0.16f, railZ, bw, 0.07f, 0.07f, 0f, 0xFF191C22.toInt())
                // Vertical wrought-iron bars (lightweight count for Redmi 13)
                val barCount = 6
                for (k in 0..barCount) {
                    val bx = b.x - bw * 0.46f + k * (bw * 0.92f / barCount)
                    drawSolid(boxMesh, bx, by + 0.6f, railZ, 0.06f, 0.92f, 0.06f, 0f, 0xFF191C22.toInt())
                }
                // Wall-mounted white AC unit beside balcony
                if (f % 2 == 0) {
                    drawSolid(boxMesh, b.x + bw * 0.48f, by + 1.45f, wallZ + faceDir * 0.28f, 0.85f, 0.56f, 0.36f, 0f, 0xFFEAECEF.toInt())
                    drawSolid(boxMesh, b.x + bw * 0.42f, by + 1.45f, wallZ + faceDir * 0.48f, 0.36f, 0.36f, 0.05f, 0f, 0xFF282E36.toInt())
                }
            }
        }

        // Player's home glowing golden door indicator!
        if (b.isEnterableHome) {
            val doorZ = b.z - b.depth * 0.5f - 0.12f
            drawSolid(boxMesh, b.x, 1.6f, doorZ, 2.4f, 3.2f, 0.25f, 0f, 0xFF3E2617.toInt())
            val pulse = 0.35f + 0.25f * sin(animTime * 3.0f)
            drawSolid(boxMesh, b.x, 3.35f, doorZ - 0.15f, 2.6f, 0.28f, 0.28f, 0f, 0xFFF4B942.toInt(), emissive = pulse)
            if (st.canEnterHome) {
                drawSolid(sphereMesh, b.x, 0.35f, doorZ - 1.1f, 0.55f, 0.15f, 0.55f, 0f, 0xFFF4B942.toInt(), emissive = 0.85f)
            }
        }

        if (b.signType != SignType.NONE) {
            drawBuildingSign(b, atm)
        }
    }

    private fun drawBuildingSign(b: WorldBuildingBox, atm: AtmosphereLighting) {
        val texId = textures.signs[b.signType] ?: return
        val sw = (b.width * 0.68f).coerceIn(5.5f, 10.5f)
        val sh = sw * 0.30f
        val (sx, sz, rotY) = when (b.signFace) {
            'N' -> Triple(b.x, b.z - b.depth * 0.5f - 0.22f, 180f)
            'E' -> Triple(b.x + b.width * 0.5f + 0.22f, b.z, 90f)
            'W' -> Triple(b.x - b.width * 0.5f - 0.22f, b.z, -90f)
            else -> Triple(b.x, b.z + b.depth * 0.5f + 0.22f, 0f)
        }
        drawTextured(
            signMesh, texId, sx, 4.9f, sz,
            sw, sh, 1f, 0f, rotY, 0f,
            0xFFFFFFFF.toInt(), emissive = 0.16f + atm.lampIntensity * 0.65f
        )
    }

    private fun drawCafeVeranda(atm: AtmosphereLighting) {
        // Warm recessed «قهوة البركة» alcove matching reference image!
        val baseX = EgyptianWorldData.CAFE_X
        val baseZ = 48.2f
        val alcoveGlow = 0.35f + atm.lampIntensity * 0.85f
        drawSolid(boxMesh, baseX, 1.95f, 50.1f, 13.5f, 3.3f, 0.2f, 0f, 0xFFFFCA78.toInt(), emissive = alcoveGlow)
        // Cafe support posts
        drawSolid(boxMesh, baseX - 6.2f, 1.8f, 47.4f, 0.26f, 3.6f, 0.26f, 0f, 0xFF1E2228.toInt())
        drawSolid(boxMesh, baseX + 6.2f, 1.8f, 47.4f, 0.26f, 3.6f, 0.26f, 0f, 0xFF1E2228.toInt())
        // Warm overhead glow lamp
        drawSolid(sphereMesh, baseX, 3.25f, baseZ, 0.36f, 0.36f, 0.36f, 0f, 0xFFFFD37A.toInt(), emissive = 0.6f + atm.lampIntensity * 0.9f)

        // Long wooden Egyptian cafe tables & chairs
        for (ox in listOf(-4.0f, 0f, 4.0f)) {
            val tx = baseX + ox
            drawSolid(boxMesh, tx, 0.78f, baseZ, 1.65f, 0.1f, 1.15f, 0f, 0xFF3E2617.toInt())
            drawSolid(cylinderMesh, tx - 0.6f, 0.39f, baseZ, 0.08f, 0.78f, 0.08f, 0f, 0xFF1B1D22.toInt())
            drawSolid(cylinderMesh, tx + 0.6f, 0.39f, baseZ, 0.08f, 0.78f, 0.08f, 0f, 0xFF1B1D22.toInt())
            for (cx in listOf(-1.05f, 1.05f)) {
                drawSolid(boxMesh, tx + cx, 0.46f, baseZ, 0.48f, 0.08f, 0.48f, 0f, 0xFF5A3720.toInt())
                drawSolid(boxMesh, tx + cx * 1.18f, 0.82f, baseZ, 0.08f, 0.68f, 0.48f, 0f, 0xFF3D2414.toInt())
            }
        }

        // Detailed blue bicycle parked outside «مخبز ومطعم السعادة» (reference detail!)
        val bikeX = -28.6f
        val bikeZ = 49.0f
        drawSolidDeg(cylinderMesh, bikeX - 0.62f, 0.38f, bikeZ, 0.74f, 0.07f, 0.74f, 90f, 0f, 0f, 0xFF16181C.toInt())
        drawSolidDeg(cylinderMesh, bikeX + 0.62f, 0.38f, bikeZ, 0.74f, 0.07f, 0.74f, 90f, 0f, 0f, 0xFF16181C.toInt())
        drawSolidDeg(cylinderMesh, bikeX - 0.62f, 0.38f, bikeZ, 0.56f, 0.05f, 0.56f, 90f, 0f, 0f, 0xFF8C96A4.toInt())
        drawSolidDeg(cylinderMesh, bikeX + 0.62f, 0.38f, bikeZ, 0.56f, 0.05f, 0.56f, 90f, 0f, 0f, 0xFF8C96A4.toInt())
        drawSolid(boxMesh, bikeX, 0.72f, bikeZ, 1.05f, 0.08f, 0.08f, 0f, 0xFF1F5FA6.toInt())
        drawSolidDeg(boxMesh, bikeX - 0.25f, 0.56f, bikeZ, 0.08f, 0.68f, 0.08f, 0f, 0f, -20f, 0xFF1F5FA6.toInt())
        drawSolidDeg(boxMesh, bikeX + 0.45f, 0.68f, bikeZ, 0.08f, 0.85f, 0.08f, 0f, 0f, 16f, 0xFF1F5FA6.toInt())
        drawSolid(boxMesh, bikeX + 0.52f, 1.08f, bikeZ, 0.1f, 0.08f, 0.55f, 0f, 0xFF181A1F.toInt())
        drawSolid(boxMesh, bikeX - 0.22f, 0.96f, bikeZ, 0.26f, 0.08f, 0.18f, 0f, 0xFF181A1F.toInt())
    }

    private fun drawOverheadCablesAndBunting(atm: AtmosphereLighting, detail: Boolean) {
        if (!detail) return
        val buntingColors = intArrayOf(0xFFD62828.toInt(), 0xFFF4B942.toInt(), 0xFF1D7874.toInt(), 0xFF2B6CB0.toInt())
        // Dark power poles & overhead cables crossing Shaabi street
        for (px in listOf(-30f, -12f, 8f, 26f)) {
            if (hypot(px - camX, 46f - camZ) > 75f) continue
            drawSolid(boxMesh, px, 6.95f, 40f, 0.06f, 0.06f, 19f, 0f, 0xFF14161A.toInt())
            // Colorful street bunting flags hanging across Shaabi street
            for (i in 0..4) {
                val bz = 34f + i * 3.0f
                val sway = sin(animTime * 2.0f + px * 0.25f + i) * 0.08f
                val col = buntingColors[(i + px.toInt().mod(4)).mod(4)]
                drawSolid(boxMesh, px + sway, 6.62f, bz, 0.06f, 0.42f, 0.52f, 0f, col, emissive = atm.lampIntensity * 0.18f)
            }
        }
    }

    private fun drawCctvCameras(atm: AtmosphereLighting) {
        val blink = (sin(animTime * 5.0f) > 0f)
        for (cam in EgyptianWorldData.cctvCameras) {
            if (hypot(cam.x - camX, cam.z - camZ) > 72f) continue
            val yawDeg = Math.toDegrees(cam.yawRad.toDouble()).toFloat()
            // Mounting bracket
            drawSolid(boxMesh, cam.x, cam.y + 0.16f, cam.z, 0.12f, 0.26f, 0.12f, 0f, 0xFF252A32.toInt())
            // Directional camera housing
            drawSolidDeg(boxMesh, cam.x, cam.y, cam.z, 0.24f, 0.20f, 0.48f, 18f, yawDeg, 0f, 0xFF1A1E24.toInt())
            // Blinking red recording LED
            val ledX = cam.x - sin(cam.yawRad) * 0.28f
            val ledZ = cam.z - cos(cam.yawRad) * 0.28f
            drawSolid(
                sphereMesh, ledX, cam.y - 0.04f, ledZ, 0.09f, 0.09f, 0.09f, 0f,
                if (blink) 0xFFFF2B2B.toInt() else 0xFF661111.toInt(),
                emissive = if (blink) 1.1f else 0.15f + atm.lampIntensity * 0.1f
            )
        }
    }

    private fun drawStreetProps(st: GameUiState, atm: AtmosphereLighting, maxDist: Float, showGlow: Boolean) {
        // Palm trees gently swaying in Egyptian breeze
        for (tree in EgyptianWorldData.palmTrees) {
            if (hypot(tree.x - camX, tree.z - camZ) > maxDist + 20f) continue
            val sway = sin(animTime * 1.3f + tree.phase) * 0.12f
            drawSolid(taperCylMesh, tree.x, tree.height * 0.5f, tree.z, 0.72f, tree.height, 0.72f, 0f, 0xFF6E4E34.toInt())
            // Crown fronds radiating out
            for (i in 0 until 6) {
                val ang = i * 60f
                val rad = Math.toRadians(ang.toDouble())
                val fx = tree.x + sin(rad).toFloat() * 1.9f + sway
                val fz = tree.z + cos(rad).toFloat() * 1.9f
                drawSolidDeg(boxMesh, fx, tree.height + 0.2f, fz, 0.85f, 0.16f, 4.2f, 18f, ang, 0f, 0xFF2D6A3E.toInt())
            }
            drawSolid(sphereMesh, tree.x + sway, tree.height + 0.5f, tree.z, 1.3f, 0.9f, 1.3f, 0f, 0xFF3E7B44.toInt())
        }

        // Streetlamps with warm night illumination pools
        for (lamp in EgyptianWorldData.streetLamps) {
            if (hypot(lamp.x - camX, lamp.z - camZ) > maxDist) continue
            drawSolid(cylinderMesh, lamp.x, lamp.height * 0.5f, lamp.z, 0.22f, lamp.height, 0.22f, 0f, 0xFF2C323B.toInt())
            drawSolid(boxMesh, lamp.x, lamp.height, lamp.z, 0.8f, 0.2f, 0.35f, 0f, 0xFF2C323B.toInt())
            val bulbEmissive = 0.2f + atm.lampIntensity * 1.25f
            drawSolid(sphereMesh, lamp.x, lamp.height - 0.1f, lamp.z, 0.42f, 0.36f, 0.42f, 0f, 0xFFFFD37A.toInt(), emissive = bulbEmissive)
            if (showGlow && atm.lampIntensity > 0.15f) {
                drawSolid(planeMesh, lamp.x, 0.08f, lamp.z, 8.5f, 1f, 8.5f, 0f, 0x55FFBE55, emissive = 0.42f * atm.lampIntensity)
            }
        }
    }

    private fun drawRamadanDecorations(atm: AtmosphereLighting, showGlow: Boolean) {
        val buntingColors = intArrayOf(0xFFE63946.toInt(), 0xFFF4B942.toInt(), 0xFF2A9D8F.toInt(), 0xFF457B9D.toInt())
        // Strings of festive Ramadan zeena & brass fanoos lanterns across Shaabi Street!
        for (sx in listOf(-32f, -18f, -4f, 10f, 24f)) {
            drawSolid(boxMesh, sx, 6.9f, 40f, 0.08f, 0.08f, 14f, 0f, 0xFF333333.toInt())
            for (i in 0..6) {
                val sz = 34f + i * 2f
                val sway = sin(animTime * 2.1f + sx * 0.2f + i) * 0.12f
                val col = buntingColors[(i + sx.toInt().mod(4)).mod(4)]
                drawSolid(boxMesh, sx + sway, 6.55f, sz, 0.08f, 0.55f, 0.65f, 0f, col, emissive = 0.25f + atm.lampIntensity * 0.4f)
            }
            // Central glowing brass Fanoos lantern hanging over the street!
            val glow = 0.55f + atm.lampIntensity * 0.9f
            drawSolid(cylinderMesh, sx, 5.9f, 40f, 0.72f, 1.05f, 0.72f, 0f, 0xFFF4B942.toInt(), emissive = glow)
            drawSolid(taperCylMesh, sx, 6.6f, 40f, 0.85f, 0.45f, 0.85f, 0f, 0xFFC88D1E.toInt())
            if (showGlow && atm.lampIntensity > 0.1f) {
                drawSolid(sphereMesh, sx, 5.9f, 40f, 1.35f, 1.35f, 1.35f, 0f, 0x44FFD166, emissive = 0.55f)
            }
        }
    }

    private fun drawVehicles(st: GameUiState, atm: AtmosphereLighting, maxDist: Float, showShadows: Boolean) {
        for (v in st.vehicles) {
            if (hypot(v.x - camX, v.z - camZ) > maxDist + 15f) continue
            drawVehicle(v, atm, showShadows)
        }
    }

    private fun drawVehicle(v: VehicleEntity, atm: AtmosphereLighting, showShadows: Boolean) {
        val spec = v.type
        val yawDeg = Math.toDegrees(v.yaw.toDouble()).toFloat()
        val pitchDeg = Math.toDegrees(v.pitchTilt.toDouble()).toFloat()
        val rollDeg = Math.toDegrees(v.rollTilt.toDouble()).toFloat()
        val bounce = v.suspensionOffset

        if (showShadows) {
            drawSolid(boxMesh, v.x, 0.06f, v.z, spec.width * 1.06f, 0.02f, spec.length * 1.04f, v.yaw, 0x55000000)
        }

        val yBase = 0.36f + bounce
        when (spec) {
            VehicleType.TUK_TUK -> {
                // Iconic Egyptian black-and-yellow 3-wheel Tuk-Tuk!
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.38f, 0.15f, 1.4f, 0.65f, 2.25f, v.colorHex, 0.55f)
                // Yellow rounded canopy roof
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.15f, 0.25f, 1.42f, 0.85f, 2.0f, v.accentHex, 0.35f)
                // Windshield
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.08f, -0.78f, 1.18f, 0.62f, 0.1f, 0xFF8ECAE6.toInt(), 0.85f)
                // Single front wheel + twin rear wheels
                drawWheel(v, yawDeg, 0f, 0.30f, -1.05f, 0.30f, 0.18f)
                drawWheel(v, yawDeg, -0.68f, 0.30f, 0.78f, 0.30f, 0.2f)
                drawWheel(v, yawDeg, 0.68f, 0.30f, 0.78f, 0.30f, 0.2f)
                drawHeadlights(v, yawDeg, pitchDeg, rollDeg, 0.45f, yBase + 0.55f, -1.02f, atm)
            }
            VehicleType.MOTORCYCLE -> {
                // Detailed Egyptian red cargo motorcycle/tricycle (reference match: round ribbed chrome headlight, orange blinkers, red shocks, mirrors, cargo box!)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.36f, -0.05f, 0.48f, 0.46f, 1.25f, 0xFFAA1E22.toInt(), 0.72f)
                // Rear red cargo box
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.56f, 0.72f, 0.96f, 0.52f, 0.82f, 0xFF9E1C20.toInt(), 0.55f)
                // Front chrome forks + red shock absorber springs
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, -0.18f, yBase + 0.45f, -0.68f, 0.08f, 0.56f, 0.08f, 0xFFD9DEE6.toInt(), 0.92f)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0.18f, yBase + 0.45f, -0.68f, 0.08f, 0.56f, 0.08f, 0xFFD9DEE6.toInt(), 0.92f)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, -0.18f, yBase + 0.38f, -0.68f, 0.13f, 0.24f, 0.13f, 0xFFD62828.toInt(), 0.6f)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0.18f, yBase + 0.38f, -0.68f, 0.13f, 0.24f, 0.13f, 0xFFD62828.toInt(), 0.6f)
                // Wide chrome handlebars + dark grips + round mirrors
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.84f, -0.56f, 0.88f, 0.07f, 0.08f, 0xFFDCE2EA.toInt(), 0.95f)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, -0.44f, yBase + 1.02f, -0.56f, 0.18f, 0.18f, 0.05f, 0xFF1A1D22.toInt(), 0.8f)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0.44f, yBase + 1.02f, -0.56f, 0.18f, 0.18f, 0.05f, 0xFF1A1D22.toInt(), 0.8f)
                // Big round ribbed headlight + amber blinkers
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.66f, -0.82f, 0.36f, 0.34f, 0.20f, 0xFFD9DEE6.toInt(), 0.9f)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.66f, -0.92f, 0.28f, 0.28f, 0.06f, 0xFFFFF8DC.toInt(), 0.9f, emissive = if (v.lightsOn || atm.lampIntensity > 0.2f) 1.3f else 0.35f)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, -0.28f, yBase + 0.56f, -0.82f, 0.12f, 0.12f, 0.10f, 0xFFFF8800.toInt(), 0.7f, emissive = 0.55f)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0.28f, yBase + 0.56f, -0.82f, 0.12f, 0.12f, 0.10f, 0xFFFF8800.toInt(), 0.7f, emissive = 0.55f)
                drawWheel(v, yawDeg, 0f, 0.34f, -0.78f, 0.34f, 0.14f)
                drawWheel(v, yawDeg, -0.38f, 0.34f, 0.78f, 0.34f, 0.16f)
                drawWheel(v, yawDeg, 0.38f, 0.34f, 0.78f, 0.34f, 0.16f)
            }
            VehicleType.MICROBUS -> {
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.85f, 0f, spec.width, 1.55f, spec.length, v.colorHex, 0.45f)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.68f, 0f, spec.width + 0.04f, 0.28f, spec.length + 0.04f, v.accentHex, 0.4f)
                // Windows band
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.25f, 0f, spec.width + 0.03f, 0.52f, spec.length * 0.82f, 0xFF223344.toInt(), 0.9f)
                drawFourWheels(v, yawDeg, spec.width * 0.46f, spec.length * 0.34f, 0.38f)
                drawHeadlights(v, yawDeg, pitchDeg, rollDeg, 0.72f, yBase + 0.55f, -spec.length * 0.51f, atm)
            }
            VehicleType.BUS -> {
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.2f, 0f, spec.width, 2.35f, spec.length, v.colorHex, 0.35f)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.58f, 0f, spec.width + 0.04f, 0.72f, spec.length + 0.02f, v.accentHex, 0.35f)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.65f, 0f, spec.width + 0.03f, 0.82f, spec.length * 0.92f, 0xFF1E2D3D.toInt(), 0.95f)
                drawFourWheels(v, yawDeg, spec.width * 0.48f, spec.length * 0.34f, 0.48f)
                drawHeadlights(v, yawDeg, pitchDeg, rollDeg, 0.88f, yBase + 0.65f, -spec.length * 0.51f, atm)
            }
            VehicleType.TRUCK -> {
                // Cab
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.95f, -1.65f, spec.width, 1.65f, 2.2f, v.accentHex, 0.4f)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.25f, -2.1f, spec.width - 0.1f, 0.65f, 1.4f, 0xFF283848.toInt(), 0.85f)
                // Flatbed cargo tray
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.55f, 1.1f, spec.width, 0.85f, 3.6f, v.colorHex, 0.2f)
                drawFourWheels(v, yawDeg, spec.width * 0.47f, spec.length * 0.34f, 0.45f)
                drawHeadlights(v, yawDeg, pitchDeg, rollDeg, 0.8f, yBase + 0.6f, -spec.length * 0.51f, atm)
            }
            VehicleType.SEDAN -> {
                // Sleek lower body
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.38f, 0f, spec.width, 0.66f, spec.length, v.colorHex, 0.72f)
                // Cabin greenhouse
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.92f, 0.18f, spec.width * 0.84f, 0.56f, spec.length * 0.54f, v.colorHex, 0.72f)
                // Tinted windows
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.92f, 0.18f, spec.width * 0.86f, 0.42f, spec.length * 0.48f, 0xFF1F2F40.toInt(), 0.95f)
                if (v.isPoliceCar) {
                    // Egyptian police navy stripe & flashing red/blue roof lightbar!
                    drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.44f, 0f, spec.width + 0.04f, 0.22f, spec.length + 0.02f, 0xFF113569.toInt(), 0.5f)
                    drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.24f, 0.12f, 1.05f, 0.11f, 0.28f, 0xFF1C2026.toInt(), 0.8f)
                    val flashRed = sin(animTime * 9f) > 0f
                    drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, -0.34f, yBase + 1.32f, 0.12f, 0.36f, 0.12f, 0.22f, if (flashRed) 0xFFFF2424.toInt() else 0xFF661111.toInt(), 0.9f, emissive = if (flashRed) 1.5f else 0.15f)
                    drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0.34f, yBase + 1.32f, 0.12f, 0.36f, 0.12f, 0.22f, if (!flashRed) 0xFF2176FF.toInt() else 0xFF0E2960.toInt(), 0.9f, emissive = if (!flashRed) 1.5f else 0.15f)
                }
                drawFourWheels(v, yawDeg, spec.width * 0.47f, spec.length * 0.32f, 0.36f)
                drawHeadlights(v, yawDeg, pitchDeg, rollDeg, 0.68f, yBase + 0.42f, -spec.length * 0.51f, atm)
            }
        }
    }

    private fun drawHeadlights(v: VehicleEntity, yawDeg: Float, pitchDeg: Float, rollDeg: Float, ox: Float, oy: Float, oz: Float, atm: AtmosphereLighting) {
        val beamEmissive = if (v.lightsOn || atm.lampIntensity > 0.25f) 1.35f else 0.15f
        val rearEmissive = if (v.brakeActive) 1.4f else if (v.lightsOn) 0.7f else 0.1f
        val xs = if (ox == 0f) listOf(0f) else listOf(-ox, ox)
        for (lx in xs) {
            drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, lx, oy, oz, 0.28f, 0.16f, 0.12f, 0xFFFFF3C2.toInt(), 0.9f, emissive = beamEmissive)
            drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, lx, oy, -oz, 0.28f, 0.15f, 0.12f, 0xFFFF3B30.toInt(), 0.7f, emissive = rearEmissive)
        }
    }

    private fun drawFourWheels(v: VehicleEntity, yawDeg: Float, ox: Float, oz: Float, radius: Float) {
        drawWheel(v, yawDeg, -ox, radius, -oz, radius, 0.24f)
        drawWheel(v, yawDeg, ox, radius, -oz, radius, 0.24f)
        drawWheel(v, yawDeg, -ox, radius, oz, radius, 0.24f)
        drawWheel(v, yawDeg, ox, radius, oz, radius, 0.24f)
    }

    private fun drawWheel(v: VehicleEntity, yawDeg: Float, ox: Float, oy: Float, oz: Float, r: Float, width: Float) {
        val rad = Math.toRadians(yawDeg.toDouble())
        val wx = v.x + ox * cos(rad).toFloat() + oz * sin(rad).toFloat()
        val wz = v.z - ox * sin(rad).toFloat() + oz * cos(rad).toFloat()
        drawSolidDeg(cylinderMesh, wx, oy, wz, r * 2f, width, r * 2f, 0f, yawDeg, 90f, 0xFF1A1D21.toInt())
    }

    private fun drawVehiclePart(
        v: VehicleEntity, yawDeg: Float, pitchDeg: Float, rollDeg: Float,
        lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float,
        colorHex: Int, spec: Float, emissive: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, v.x, 0f, v.z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, -rollDeg, 0f, 0f, 1f)
        Matrix.translateM(modelMatrix, 0, lx, ly, lz)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        commitDraw(boxMesh, 0, colorHex, spec, emissive, 0f, 1f, 1f)
    }

    private fun drawNpcs(st: GameUiState, maxDist: Float, maxCount: Int, showShadows: Boolean) {
        var drawn = 0
        for (npc in st.npcs) {
            if (drawn >= maxCount) break
            val dist = hypot(npc.x - camX, npc.z - camZ)
            if (dist > maxDist) continue
            drawHumanoid(
                npc.x, 0f, npc.z, npc.yaw, npc.walkCycle,
                npc.outfitStyle, npc.topColorHex, npc.pantsColorHex, npc.skinToneHex,
                hasHeadCover = npc.hasHeadCover, isSitting = npc.isSitting,
                showShadow = showShadows, isPoliceOfficer = npc.isPoliceOfficer,
                showFineDetail = dist < 26f
            )
            // Floating alert orb above pursuing police officer OR gold speech orb when near NPC
            if (st.pursuingOfficerId == npc.id && st.wantedStatus == com.example.data.model.WantedStatus.BEING_PURSUED) {
                val bob = sin(animTime * 8f) * 0.1f
                val col = if (sin(animTime * 10f) > 0f) 0xFFFF2424.toInt() else 0xFF2176FF.toInt()
                drawSolid(sphereMesh, npc.x, 2.35f + bob, npc.z, 0.28f, 0.28f, 0.28f, 0f, col, emissive = 1.25f)
            } else if (st.nearbyNpcId == npc.id) {
                val bob = sin(animTime * 4f) * 0.1f
                drawSolid(sphereMesh, npc.x, 2.25f + bob, npc.z, 0.28f, 0.28f, 0.28f, 0f, 0xFFF4B942.toInt(), emissive = 0.9f)
            }
            drawn++
        }
    }

    private fun drawPlayerCharacter(st: GameUiState) {
        val p = st.player
        drawHumanoid(
            p.x, p.y, p.z, p.yaw, p.walkCycle,
            p.appearance.outfitStyle, p.appearance.topColorHex, p.appearance.pantsColorHex, p.appearance.skinToneHex,
            hasHeadCover = p.appearance.hasCap, isSitting = false,
            showShadow = st.settings.graphicsQuality.showShadows,
            isPoliceOfficer = false, showFineDetail = true
        )
    }

    private fun drawHumanoid(
        x: Float, y: Float, z: Float, yaw: Float, walkCycle: Float,
        style: OutfitStyle, topCol: Int, pantsCol: Int, skinCol: Int,
        hasHeadCover: Boolean, isSitting: Boolean, showShadow: Boolean,
        isPoliceOfficer: Boolean = false, showFineDetail: Boolean = true
    ) {
        val yawDeg = Math.toDegrees(yaw.toDouble()).toFloat()
        val swing = if (isSitting) 0f else sin(walkCycle) * 26f
        val sitOffset = if (isSitting) -0.28f else 0f

        if (showShadow) {
            drawSolid(cylinderMesh, x, y + 0.04f, z, 0.65f, 0.02f, 0.65f, 0f, 0x4D000000)
        }

        // Torso & neck
        drawCharPart(x, y + sitOffset, z, yawDeg, 0f, 1.12f, 0f, 0.46f, 0.58f, 0.26f, 0f, topCol)
        drawCharPart(x, y + sitOffset, z, yawDeg, 0f, 1.44f, 0f, 0.14f, 0.12f, 0.14f, 0f, skinCol)
        // Sculpted Head
        drawCharPart(x, y + sitOffset, z, yawDeg, 0f, 1.62f, 0f, 0.27f, 0.30f, 0.27f, 0f, skinCol, sphere = true)

        if (showFineDetail) {
            // Subtle facial cues (eyes & nose hint matching semi-realistic Egyptian style)
            drawCharPart(x, y + sitOffset, z, yawDeg, -0.06f, 1.64f, -0.13f, 0.036f, 0.026f, 0.02f, 0f, 0xFF1A1612.toInt())
            drawCharPart(x, y + sitOffset, z, yawDeg, 0.06f, 1.64f, -0.13f, 0.036f, 0.026f, 0.02f, 0f, 0xFF1A1612.toInt())
            drawCharPart(x, y + sitOffset, z, yawDeg, 0f, 1.59f, -0.14f, 0.03f, 0.055f, 0.035f, 0f, skinCol)
        }

        // Headgear: Egyptian Police peaked cap, red cap brim for mechanic, taqiyah/hijab, or hair
        if (isPoliceOfficer) {
            drawCharPart(x, y + sitOffset, z, yawDeg, 0f, 1.75f, 0f, 0.32f, 0.13f, 0.33f, 0f, 0xFF142238.toInt(), sphere = true)
            drawCharPart(x, y + sitOffset, z, yawDeg, 0f, 1.71f, -0.15f, 0.24f, 0.035f, 0.14f, 0f, 0xFF0E131A.toInt())
            drawCharPart(x, y + sitOffset, z, yawDeg, 0f, 1.75f, -0.16f, 0.055f, 0.055f, 0.03f, 0f, 0xFFF4B942.toInt())
            // Uniform badge & shoulder epaulets
            drawCharPart(x, y + sitOffset, z, yawDeg, -0.13f, 1.24f, -0.14f, 0.07f, 0.07f, 0.02f, 0f, 0xFFF4B942.toInt())
            drawCharPart(x, y + sitOffset, z, yawDeg, -0.20f, 1.38f, 0f, 0.12f, 0.045f, 0.18f, 0f, 0xFF142238.toInt())
            drawCharPart(x, y + sitOffset, z, yawDeg, 0.20f, 1.38f, 0f, 0.12f, 0.045f, 0.18f, 0f, 0xFF142238.toInt())
        } else if (style == OutfitStyle.MECHANIC && hasHeadCover) {
            // Iconic red cap with brim (from reference screenshot!)
            drawCharPart(x, y + sitOffset, z, yawDeg, 0f, 1.74f, 0f, 0.30f, 0.15f, 0.30f, 0f, 0xFFC62828.toInt(), sphere = true)
            drawCharPart(x, y + sitOffset, z, yawDeg, 0f, 1.70f, -0.15f, 0.24f, 0.035f, 0.15f, 0f, 0xFF9E1C1C.toInt())
        } else {
            val headCol = if (hasHeadCover) 0xFFEDE8DC.toInt() else 0xFF1D1814.toInt()
            drawCharPart(x, y + sitOffset, z, yawDeg, 0f, 1.72f, 0f, 0.30f, 0.16f, 0.30f, 0f, headCol, sphere = true)
        }

        // Denim overalls straps & belt for mechanic style
        if (style == OutfitStyle.MECHANIC && showFineDetail) {
            drawCharPart(x, y + sitOffset, z, yawDeg, -0.11f, 1.15f, -0.138f, 0.06f, 0.42f, 0.025f, 0f, 0xFF203A60.toInt())
            drawCharPart(x, y + sitOffset, z, yawDeg, 0.11f, 1.15f, -0.138f, 0.06f, 0.42f, 0.025f, 0f, 0xFF203A60.toInt())
            drawCharPart(x, y + sitOffset, z, yawDeg, 0f, 0.88f, 0f, 0.47f, 0.07f, 0.28f, 0f, 0xFF5D3A24.toInt())
        }

        // Arms & hands
        drawCharPart(x, y + sitOffset, z, yawDeg, -0.32f, 1.10f, 0f, 0.14f, 0.46f, 0.14f, swing, topCol)
        drawCharPart(x, y + sitOffset, z, yawDeg, 0.32f, 1.10f, 0f, 0.14f, 0.46f, 0.14f, -swing, topCol)
        if (showFineDetail) {
            drawCharPart(x, y + sitOffset, z, yawDeg, -0.32f, 0.84f, 0f, 0.11f, 0.11f, 0.11f, swing, skinCol, sphere = true)
            drawCharPart(x, y + sitOffset, z, yawDeg, 0.32f, 0.84f, 0f, 0.11f, 0.11f, 0.11f, -swing, skinCol, sphere = true)
        }

        // Legs or full traditional Egyptian Galabeya
        if (style == OutfitStyle.GALABEYA) {
            drawCharPart(x, y + sitOffset, z, yawDeg, 0f, 0.54f, 0f, 0.48f, 0.72f, 0.32f, 0f, topCol)
        } else {
            val legAngle = if (isSitting) 75f else -swing
            drawCharPart(x, y + sitOffset, z, yawDeg, -0.13f, 0.46f, if (isSitting) -0.15f else 0f, 0.17f, 0.78f, 0.18f, legAngle, pantsCol)
            drawCharPart(x, y + sitOffset, z, yawDeg, 0.13f, 0.46f, if (isSitting) -0.15f else 0f, 0.17f, 0.78f, 0.18f, if (isSitting) 75f else swing, pantsCol)
            if (showFineDetail) {
                drawCharPart(x, y + sitOffset, z, yawDeg, -0.13f, 0.08f, -0.04f, 0.18f, 0.11f, 0.28f, 0f, 0xFF1D1D22.toInt())
                drawCharPart(x, y + sitOffset, z, yawDeg, 0.13f, 0.08f, -0.04f, 0.18f, 0.11f, 0.28f, 0f, 0xFF1D1D22.toInt())
            }
        }
    }

    private fun drawCharPart(
        x: Float, y: Float, z: Float, yawDeg: Float,
        lx: Float, ly: Float, lz: Float,
        sx: Float, sy: Float, sz: Float,
        rotX: Float, colorHex: Int, sphere: Boolean = false
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, lx, ly, lz)
        if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        commitDraw(if (sphere) sphereMesh else boxMesh, 0, colorHex, 0.12f, 0f, 0f, 1f, 1f)
    }

    private fun drawApartmentInterior(st: GameUiState, atm: AtmosphereLighting) {
        val ix = EgyptianWorldData.HOME_INTERIOR_X
        val iz = EgyptianWorldData.HOME_INTERIOR_Z
        val w = EgyptianWorldData.HOME_INTERIOR_HALF_W * 2f
        val d = EgyptianWorldData.HOME_INTERIOR_HALF_D * 2f
        val h = 3.6f

        // Warm hardwood floor
        drawSolid(planeMesh, ix, 0f, iz, w, 1f, d, 0f, 0xFF7B563A.toInt())
        // Plaster walls (cream Egyptian style)
        drawSolid(boxMesh, ix, h * 0.5f, iz - d * 0.5f, w, h, 0.25f, 0f, 0xFFEDE0C8.toInt())
        drawSolid(boxMesh, ix, h * 0.5f, iz + d * 0.5f, w, h, 0.25f, 0f, 0xFFE5D7BE.toInt())
        drawSolid(boxMesh, ix - w * 0.5f, h * 0.5f, iz, 0.25f, h, d, 0f, 0xFFE2D3B8.toInt())
        drawSolid(boxMesh, ix + w * 0.5f, h * 0.5f, iz, 0.25f, h, d, 0f, 0xFFE2D3B8.toInt())
        // Ceiling
        drawSolid(planeMesh, ix, h, iz, w, 1f, d, 180f, 0xFFF5EFE3.toInt())
        // Exit door to Cairo street
        drawSolid(boxMesh, ix, 1.15f, iz + d * 0.5f - 0.15f, 1.4f, 2.3f, 0.16f, 0f, 0xFF4B2E1E.toInt())
        drawSolid(sphereMesh, ix - 0.45f, 1.1f, iz + d * 0.5f - 0.25f, 0.12f, 0.12f, 0.12f, 0f, 0xFFF4B942.toInt(), emissive = 0.5f)
        // Window showing Cairo sky glow
        drawSolid(boxMesh, ix - 3.6f, 2.0f, iz - d * 0.5f + 0.16f, 2.4f, 1.5f, 0.08f, 0f, if (st.calendar.isNight) 0xFF23385A.toInt() else 0xFFA2D2FF.toInt(), emissive = 0.55f)

        // Bed (always present so player can sleep!)
        drawSolid(boxMesh, ix + 4.4f, 0.35f, iz + 2.4f, 2.2f, 0.55f, 2.6f, 0f, 0xFF5A3D28.toInt())
        drawSolid(boxMesh, ix + 4.4f, 0.68f, iz + 2.4f, 2.05f, 0.25f, 2.45f, 0f, 0xFFE8DFCE.toInt())
        drawSolid(boxMesh, ix + 4.4f, 0.85f, iz + 3.2f, 1.6f, 0.2f, 0.6f, 0f, 0xFFF4B942.toInt())

        // DYNAMIC PURCHASED FURNITURE — genuinely appears inside the 3D apartment!
        val furn = st.ownedFurniture
        if (FurnitureType.ORIENTAL_RUG in furn) {
            drawTextured(planeMesh, textures.orientalRug, ix - 0.5f, 0.03f, iz - 0.4f, 5.2f, 1f, 3.6f, 0f, 0f, 0f, 0xFFFFFFFF.toInt())
        }
        if (FurnitureType.SOFA_SET in furn) {
            drawSolid(boxMesh, ix - 0.5f, 0.45f, iz + 1.4f, 3.2f, 0.55f, 1.05f, 0f, 0xFFD9C7A3.toInt())
            drawSolid(boxMesh, ix - 0.5f, 0.88f, iz + 1.85f, 3.2f, 0.62f, 0.28f, 0f, 0xFFC5AF88.toInt())
            // Coffee table
            drawSolid(boxMesh, ix - 0.5f, 0.32f, iz + 0.0f, 1.6f, 0.4f, 0.9f, 0f, 0xFF5D3A24.toInt())
        }
        if (FurnitureType.SMART_TV in furn) {
            // TV console + glowing Cairo sunset screen
            drawSolid(boxMesh, ix - 0.5f, 0.35f, iz - 4.4f, 2.8f, 0.65f, 0.55f, 0f, 0xFF3E2718.toInt())
            drawSolid(boxMesh, ix - 0.5f, 1.45f, iz - 4.6f, 2.4f, 1.35f, 0.12f, 0f, 0xFF15181E.toInt())
            drawTextured(signMesh, textures.tvScreen, ix - 0.5f, 1.45f, iz - 4.52f, 2.25f, 1.2f, 1f, 0f, 0f, 0f, 0xFFFFFFFF.toInt(), emissive = 0.72f)
        }
        if (FurnitureType.CHANDELIER in furn) {
            drawSolid(cylinderMesh, ix - 0.5f, h - 0.45f, iz, 0.12f, 0.9f, 0.12f, 0f, 0xFFF4B942.toInt())
            drawSolid(sphereMesh, ix - 0.5f, h - 0.9f, iz, 0.85f, 0.42f, 0.85f, 0f, 0xFFFFD166.toInt(), emissive = 1.05f)
        }
        if (FurnitureType.AIR_CONDITIONER in furn) {
            drawSolid(boxMesh, ix + 3.8f, 2.85f, iz - 4.6f, 1.6f, 0.42f, 0.35f, 0f, 0xFFF5F7FA.toInt())
        }
        if (FurnitureType.BOOKSHELF in furn) {
            drawSolid(boxMesh, ix - 5.9f, 1.15f, iz - 1.2f, 0.55f, 2.2f, 2.1f, 0f, 0xFF5D3A24.toInt())
        }
    }

    private fun drawPoliceStationCell(st: GameUiState, atm: AtmosphereLighting) {
        val px = EgyptianWorldData.POLICE_STATION_X
        val pz = EgyptianWorldData.POLICE_STATION_Z
        val w = EgyptianWorldData.POLICE_STATION_HALF_W * 2f
        val d = EgyptianWorldData.POLICE_STATION_HALF_D * 2f
        val h = 3.5f

        // Cool institutional tiled floor
        drawSolid(planeMesh, px, 0f, pz, w, 1f, d, 0f, 0xFF6B737B.toInt())
        // Concrete walls (two-tone institutional grey-blue Egyptian police station style)
        drawSolid(boxMesh, px, h * 0.5f, pz - d * 0.5f, w, h, 0.25f, 0f, 0xFF8C97A3.toInt())
        drawSolid(boxMesh, px, 0.65f, pz - d * 0.5f + 0.14f, w, 1.3f, 0.08f, 0f, 0xFF42546A.toInt())
        drawSolid(boxMesh, px - w * 0.5f, h * 0.5f, pz, 0.25f, h, d, 0f, 0xFF7D8894.toInt())
        drawSolid(boxMesh, px + w * 0.5f, h * 0.5f, pz, 0.25f, h, d, 0f, 0xFF7D8894.toInt())
        // Rear corridor wall behind iron bars
        drawSolid(boxMesh, px, h * 0.5f, pz + d * 0.5f + 2.4f, w + 4f, h, 0.25f, 0f, 0xFF6C7680.toInt())
        // Ceiling
        drawSolid(planeMesh, px, h, pz, w, 1f, d + 4f, 180f, 0xFFCDD3D8.toInt())

        // Fluorescent ceiling tube light
        drawSolid(boxMesh, px, h - 0.12f, pz, 2.6f, 0.1f, 0.35f, 0f, 0xFFEAF4FF.toInt(), emissive = 0.95f)

        // Heavy steel cell bars separating holding cell from station corridor
        val barZ = pz + d * 0.5f - 0.6f
        drawSolid(boxMesh, px, h - 0.35f, barZ, w, 0.22f, 0.18f, 0f, 0xFF222830.toInt())
        drawSolid(boxMesh, px, 0.22f, barZ, w, 0.22f, 0.18f, 0f, 0xFF222830.toInt())
        var bx = px - w * 0.45f
        while (bx <= px + w * 0.45f) {
            drawSolid(cylinderMesh, bx, h * 0.5f, barZ, 0.10f, h - 0.3f, 0.10f, 0f, 0xFF2B333D.toInt())
            bx += 0.55f
        }

        // High barred window letting subtle daylight/night sky through
        drawSolid(boxMesh, px, 2.55f, pz - d * 0.5f + 0.16f, 2.2f, 0.9f, 0.08f, 0f, if (st.calendar.isNight) 0xFF1D2D48.toInt() else 0xFFB8D4EC.toInt(), emissive = 0.65f)
        for (ox in listOf(-0.6f, 0f, 0.6f)) {
            drawSolid(cylinderMesh, px + ox, 2.55f, pz - d * 0.5f + 0.22f, 0.07f, 0.95f, 0.07f, 0f, 0xFF1E2228.toInt())
        }

        // Wooden holding bench along side wall
        drawSolid(boxMesh, px - w * 0.5f + 0.9f, 0.48f, pz - 0.4f, 1.1f, 0.14f, 3.2f, 0f, 0xFF5D3A24.toInt())
        drawSolid(boxMesh, px - w * 0.5f + 0.9f, 0.24f, pz - 1.6f, 0.85f, 0.48f, 0.18f, 0f, 0xFF222830.toInt())
        drawSolid(boxMesh, px - w * 0.5f + 0.9f, 0.24f, pz + 0.8f, 0.85f, 0.48f, 0.18f, 0f, 0xFF222830.toInt())

        // Station guard standing outside the bars!
        drawHumanoid(
            px + 1.8f, 0f, barZ + 1.25f, 0f, 0f,
            OutfitStyle.CLASSIC_SUIT, 0xFF1D2C42.toInt(), 0xFF111822.toInt(), 0xFFB57F58.toInt(),
            hasHeadCover = true, isSitting = false, showShadow = true, isPoliceOfficer = true, showFineDetail = true
        )
    }

    private fun drawMissionBeacon(st: GameUiState) {
        val m = st.activeMission ?: return
        val pulse = 1f + sin(animTime * 4f) * 0.16f
        drawSolid(cylinderMesh, m.targetX, 9f, m.targetZ, 0.9f * pulse, 18f, 0.9f * pulse, 0f, 0x66F4B942, emissive = 1.15f)
        drawSolid(sphereMesh, m.targetX, 2.4f + sin(animTime * 3.5f) * 0.35f, m.targetZ, 1.0f, 1.0f, 1.0f, 0f, 0xFFF4B942.toInt(), emissive = 1.25f)
    }

    private fun drawSolid(
        mesh: GpuMesh, x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float, yawRad: Float,
        colorHex: Int, specular: Float = 0.08f, emissive: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yawRad != 0f) Matrix.rotateM(modelMatrix, 0, Math.toDegrees(yawRad.toDouble()).toFloat(), 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        commitDraw(mesh, 0, colorHex, specular, emissive, 0f, 1f, 1f)
    }

    private fun drawSolidDeg(
        mesh: GpuMesh, x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float, rx: Float, ry: Float, rz: Float,
        colorHex: Int
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (ry != 0f) Matrix.rotateM(modelMatrix, 0, ry, 0f, 1f, 0f)
        if (rx != 0f) Matrix.rotateM(modelMatrix, 0, rx, 1f, 0f, 0f)
        if (rz != 0f) Matrix.rotateM(modelMatrix, 0, rz, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        commitDraw(mesh, 0, colorHex, 0.1f, 0f, 0f, 1f, 1f)
    }

    private fun drawTextured(
        mesh: GpuMesh, texId: Int, x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float, rx: Float, ry: Float, rz: Float,
        tintHex: Int, uvX: Float = 1f, uvY: Float = 1f, emissive: Float = 0f, windowGlow: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (ry != 0f) Matrix.rotateM(modelMatrix, 0, ry, 0f, 1f, 0f)
        if (rx != 0f) Matrix.rotateM(modelMatrix, 0, rx, 1f, 0f, 0f)
        if (rz != 0f) Matrix.rotateM(modelMatrix, 0, rz, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        commitDraw(mesh, texId, tintHex, 0.06f, emissive, windowGlow, uvX, uvY)
    }

    private fun commitDraw(
        mesh: GpuMesh, texId: Int, colorHex: Int,
        specular: Float, emissive: Float, windowGlow: Float, uvX: Float, uvY: Float
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(worldShader.unif("uMVP"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(worldShader.unif("uModel"), 1, false, modelMatrix, 0)
        GLES20.glUniform2f(worldShader.unif("uUvScale"), uvX, uvY)

        val a = Color.alpha(colorHex) / 255f
        val r = Color.red(colorHex) / 255f
        val g = Color.green(colorHex) / 255f
        val b = Color.blue(colorHex) / 255f
        GLES20.glUniform4f(worldShader.unif("uColor"), r, g, b, a)
        GLES20.glUniform1f(worldShader.unif("uSpecular"), specular)
        GLES20.glUniform1f(worldShader.unif("uEmissive"), emissive)
        GLES20.glUniform1f(worldShader.unif("uWindowGlow"), windowGlow)

        if (texId != 0) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            GLES20.glUniform1i(worldShader.unif("uTex"), 0)
            GLES20.glUniform1f(worldShader.unif("uUseTex"), 1f)
        } else {
            GLES20.glUniform1f(worldShader.unif("uUseTex"), 0f)
        }

        mesh.draw(worldShader.attr("aPos"), worldShader.attr("aNormal"), worldShader.attr("aUv"))
    }
}
