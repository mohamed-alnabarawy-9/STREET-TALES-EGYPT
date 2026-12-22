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
    private lateinit var capsuleMesh: GpuMesh
    private lateinit var torsoMaleMesh: GpuMesh
    private lateinit var torsoFemaleMesh: GpuMesh
    private lateinit var headMesh: GpuMesh
    private lateinit var dressMesh: GpuMesh
    private lateinit var roundedBoxMesh: GpuMesh
    private lateinit var wedgeCabinMesh: GpuMesh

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
        Matrix.perspectiveM(projMatrix, 0, 56f, aspect, 0.25f, 460f)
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
                    cylinderMesh = MeshBuilder.createCylinder(14, 1f)
                    taperCylMesh = MeshBuilder.createCylinder(12, 0.55f)
                    domeMesh = MeshBuilder.createMosqueDome(8, 16)
                    sphereMesh = MeshBuilder.createSphere(10, 16)
                    waterMesh = MeshBuilder.createWaterGrid(18, 12)
                    capsuleMesh = MeshBuilder.createCapsule(10, 14, 0.5f, 0.42f)
                    torsoMaleMesh = MeshBuilder.createTorso(isFemale = false, stacks = 12, slices = 18)
                    torsoFemaleMesh = MeshBuilder.createTorso(isFemale = true, stacks = 12, slices = 18)
                    headMesh = MeshBuilder.createHead(stacks = 12, slices = 18)
                    dressMesh = MeshBuilder.createDressSkirt(stacks = 10, slices = 18)
                    roundedBoxMesh = MeshBuilder.createRoundedBox(stacks = 10, slices = 18, sharpness = 0.28f)
                    wedgeCabinMesh = MeshBuilder.createWedgeCabin()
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
            st.detention.isDetained || st.player.isInsideHome || st.player.isInsideCafe -> 0.006f
            quality.drawDistance < 100f -> 0.0095f
            quality.drawDistance < 150f -> 0.0062f
            else -> 0.0038f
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

        if (st.player.isInsideCafe) {
            drawCafeInterior(st, atm)
            drawPlayerCharacter(st)
            return
        }

        // 3. Connected Egyptian World (Cairo + Giza/Pyramids + Nile Bridge + Gharbia/Tanta)
        drawGroundAndRoads()
        drawNileCorniche(atm)
        drawNileBridgeAndGharbia(atm)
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
        val hidePlayerInFirstPerson = st.cameraMode == CameraMode.FIRST_PERSON &&
            st.screen == GameScreen.PLAYING && st.player.currentVehicleId == null
        if (!hidePlayerInFirstPerson && st.player.currentVehicleId == null) {
            drawPlayerCharacter(st)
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
        if (st.screen == GameScreen.TITLE || st.screen == GameScreen.NAME_INPUT || st.screen == GameScreen.LOADING) {
            // Hero street framing: main character (red cap + denim overalls) prominent in foreground with lively Cairo behind!
            val p = st.player
            val swayX = sin(animTime * 0.28f) * 1.1f
            camX = p.x + 2.1f + swayX
            camY = 2.05f + sin(animTime * 0.4f) * 0.14f
            camZ = p.z + 5.2f
            lookX = p.x - 1.2f
            lookY = 1.65f
            lookZ = p.z - 14f
            Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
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

        if (p.isInsideHome || p.isInsideCafe) {
            val centerX = if (p.isInsideCafe) EgyptianWorldData.CAFE_INTERIOR_X else EgyptianWorldData.HOME_INTERIOR_X
            val centerZ = if (p.isInsideCafe) EgyptianWorldData.CAFE_INTERIOR_Z else EgyptianWorldData.HOME_INTERIOR_Z
            val halfW = (if (p.isInsideCafe) EgyptianWorldData.CAFE_INTERIOR_HALF_W else EgyptianWorldData.HOME_INTERIOR_HALF_W) - 0.6f
            val halfD = (if (p.isInsideCafe) EgyptianWorldData.CAFE_INTERIOR_HALF_D else EgyptianWorldData.HOME_INTERIOR_HALF_D) - 0.6f
            val yaw = st.cameraYaw
            val pitch = st.cameraPitch.coerceIn(-0.18f, 0.55f)
            val dist = if (st.cameraMode == CameraMode.FIRST_PERSON) 0.1f else 4.2f
            val tx = (p.x + sin(yaw) * cos(pitch) * dist).coerceIn(centerX - halfW, centerX + halfW)
            val ty = (1.65f + sin(pitch) * dist).coerceIn(0.8f, 3.2f)
            val tz = (p.z + cos(yaw) * cos(pitch) * dist).coerceIn(centerZ - halfD, centerZ + halfD)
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
        // Cairo base sidewalk ground
        drawTextured(
            planeMesh, textures.sidewalk, 5f, -0.02f, -4f,
            230f, 1f, 165f, 0f, 0f, 0f,
            0xFFFFFFFF.toInt(), uvX = 32f, uvY = 24f
        )

        // Giza desert warm golden sand (West side surrounding Haram & Pyramids)
        drawSolid(planeMesh, -172f, -0.03f, -2f, 138f, 1f, 178f, 0f, 0xFFD9BC8C.toInt())

        // Gharbia / Delta lush agricultural fields (North across the Nile Bridge!)
        drawSolid(planeMesh, 0f, -0.03f, -196f, 240f, 1f, 138f, 0f, 0xFF4F7A42.toInt())
        // Cultivated darker green patches for realistic Nile Delta look
        for (px in listOf(-70f, -35f, 35f, 70f)) {
            drawSolid(planeMesh, px, -0.01f, -210f, 28f, 1f, 34f, 0f, 0xFF3D6532.toInt())
            drawSolid(planeMesh, px, -0.01f, -168f, 28f, 1f, 22f, 0f, 0xFF5D894C.toInt())
        }

        // Grand Mosque warm stone courtyard plaza
        drawTextured(
            planeMesh, textures.plazaTile, 0f, 0.01f, -32f,
            46f, 1f, 44f, 0f, 0f, 0f,
            0xFFFFFFFF.toInt(), uvX = 8f, uvY = 8f
        )

        // Asphalt Roads & Narrow Cobblestone Alleys from single source of truth
        for (r in EgyptianWorldData.roads) {
            val cx = (r.x1 + r.x2) * 0.5f
            val cz = (r.z1 + r.z2) * 0.5f
            val w = abs(r.x2 - r.x1)
            val d = abs(r.z2 - r.z1)
            if (r.isNarrowAlley) {
                // Pedestrian-only warm cobblestone alley + entry bollards signaling no wide vehicles!
                drawTextured(
                    planeMesh, textures.plazaTile, cx, 0.04f, cz,
                    w, 1f, d, 0f, 0f, 0f,
                    0xFFD8BE9A.toInt(), uvX = 2f, uvY = d / 3f
                )
                drawSolid(cylinderMesh, r.x1 + 0.35f, 0.42f, r.z1 + 0.4f, 0.16f, 0.84f, 0.16f, 0f, 0xFF8E2B2B.toInt())
                drawSolid(cylinderMesh, r.x2 - 0.35f, 0.42f, r.z1 + 0.4f, 0.16f, 0.84f, 0.16f, 0f, 0xFF8E2B2B.toInt())
                drawSolid(cylinderMesh, r.x1 + 0.35f, 0.42f, r.z2 - 0.4f, 0.16f, 0.84f, 0.16f, 0f, 0xFF8E2B2B.toInt())
                drawSolid(cylinderMesh, r.x2 - 0.35f, 0.42f, r.z2 - 0.4f, 0.16f, 0.84f, 0.16f, 0f, 0xFF8E2B2B.toInt())
                continue
            }

            drawTextured(
                planeMesh, textures.asphalt, cx, 0.03f, cz,
                w, 1f, d, 0f, 0f, 0f,
                0xFFFFFFFF.toInt(), uvX = w / 8f, uvY = d / 8f
            )

            // Dashed yellow Egyptian lane dividers
            if (!r.isVertical) {
                var sx = r.x1 + 6f
                while (sx <= r.x2 - 6f) {
                    drawSolid(planeMesh, sx, 0.05f, cz, 3.2f, 1f, 0.24f, 0f, 0xFFE6C55C.toInt())
                    sx += 9.0f
                }
                // Classic Egyptian black-and-white painted curb strips along main Cairo/Haram roads
                if (cz > -80f) {
                    var kx = -100f
                    var white = true
                    while (kx <= 102f) {
                        val col = if (white) 0xFFEAE6DF.toInt() else 0xFF1F2227.toInt()
                        drawSolid(boxMesh, kx, 0.12f, r.z1 - 0.25f, 2.2f, 0.24f, 0.45f, 0f, col)
                        drawSolid(boxMesh, kx, 0.12f, r.z2 + 0.25f, 2.2f, 0.24f, 0.45f, 0f, col)
                        white = !white
                        kx += 2.2f
                    }
                }
            } else {
                var sz = r.z1 + 5f
                while (sz <= r.z2 - 5f) {
                    drawSolid(planeMesh, cx, 0.05f, sz, 0.24f, 1f, 3.2f, 0f, 0xFFE6C55C.toInt())
                    sz += 9.0f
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
        // Coastal stone balustrade overlooking the Nile (left & right of the drivable Nile Bridge!)
        drawSolid(boxMesh, -60f, 0.65f, -86.2f, 102f, 1.3f, 0.65f, 0f, 0xFFDCCBB0.toInt())
        drawSolid(boxMesh, 60f, 0.65f, -86.2f, 102f, 1.3f, 0.65f, 0f, 0xFFDCCBB0.toInt())
        var bx = -100f
        while (bx <= 100f) {
            if (abs(bx) > 10f) {
                drawSolid(boxMesh, bx, 0.95f, -86.2f, 0.85f, 1.9f, 0.85f, 0f, 0xFFC5B194.toInt())
                if (bx % 20f == 0f) {
                    drawSolid(boxMesh, bx, 0.5f, -83.8f, 2.4f, 0.14f, 0.65f, 0f, 0xFF6B4226.toInt())
                    drawSolid(boxMesh, bx, 0.85f, -83.45f, 2.4f, 0.55f, 0.12f, 0f, 0xFF6B4226.toInt())
                }
            }
            bx += 10f
        }

        // Animated Nile Water surface strictly inside the river channel (so Gharbia sits on dry land across the bridge!)
        waterShader.use()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -20f, -0.85f, -106.25f)
        Matrix.scaleM(modelMatrix, 0, 380f, 1f, 40f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(waterShader.unif("uMVP"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(waterShader.unif("uModel"), 1, false, modelMatrix, 0)
        GLES20.glUniform1f(waterShader.unif("uTime"), animTime)
        GLES20.glUniform3f(waterShader.unif("uSunDir"), atm.sunDirX, atm.sunDirY, atm.sunDirZ)
        GLES20.glUniform3f(waterShader.unif("uSunColor"), atm.sunR, atm.sunG, atm.sunB)
        GLES20.glUniform3f(waterShader.unif("uFogColor"), atm.fogR, atm.fogG, atm.fogB)
        GLES20.glUniform1f(waterShader.unif("uFogDensity"), 0.0042f)
        GLES20.glUniform3f(waterShader.unif("uCamPos"), camX, camY, camZ)
        GLES20.glUniform1f(waterShader.unif("uNightFactor"), atm.nightFactor)
        waterMesh.draw(waterShader.attr("aPos"), -1, waterShader.attr("aUv"))

        worldShader.use()

        // Drifting Egyptian Felucca sailboats on the Nile!
        val felX = sin(animTime * 0.08f) * 28f - 42f
        drawFelucca(felX, -105f, 1.4f + sin(animTime * 0.08f) * 0.25f)
        val fel2X = -sin(animTime * 0.055f + 1.2f) * 32f + 46f
        drawFelucca(fel2X, -112f, -1.6f)
    }

    private fun drawNileBridgeAndGharbia(atm: AtmosphereLighting) {
        // Wide drivable Nile Bridge (Cairo <-> Delta Highway & Gharbia/Tanta)
        val bridgeMidZ = -106.25f
        val bridgeLen = 44f
        // Bridge concrete deck + asphalt road surface
        drawSolid(boxMesh, 0f, -0.35f, bridgeMidZ, 18.2f, 0.72f, bridgeLen, 0f, 0xFFBEB6AA.toInt())
        drawTextured(planeMesh, textures.asphalt, 0f, 0.04f, bridgeMidZ, 16.6f, 1f, bridgeLen, 0f, 0f, 0f, 0xFFFFFFFF.toInt(), uvX = 2f, uvY = 5f)
        // Side stone railings & brass lion/lantern pillars
        for (sx in listOf(-8.5f, 8.5f)) {
            drawSolid(boxMesh, sx, 0.72f, bridgeMidZ, 0.6f, 1.35f, bridgeLen, 0f, 0xFFD9CDB8.toInt())
            for (pz in listOf(-92f, -106f, -120f)) {
                drawSolid(cylinderMesh, sx, 1.85f, pz, 0.65f, 3.6f, 0.65f, 0f, 0xFFC5B194.toInt())
                drawSolid(sphereMesh, sx, 3.8f, pz, 0.36f, 0.36f, 0.36f, 0f, 0xFFFFD37A.toInt(), emissive = 0.2f + atm.lampIntensity * 1.1f)
            }
        }
        // Bridge piers reaching down into the Nile
        for (pz in listOf(-96f, -116f)) {
            drawSolid(boxMesh, -7.2f, -2.5f, pz, 2.2f, 4.6f, 3.0f, 0f, 0xFF9C9486.toInt())
            drawSolid(boxMesh, 7.2f, -2.5f, pz, 2.2f, 4.6f, 3.0f, 0f, 0xFF9C9486.toInt())
        }
    }

    private fun drawFelucca(x: Float, z: Float, yawRad: Float) {
        val bob = sin(animTime * 1.9f + x * 0.1f) * 0.14f
        drawSolid(boxMesh, x, -0.45f + bob, z, 2.2f, 0.8f, 7.2f, yawRad, 0xFF5D3A24.toInt())
        drawSolid(cylinderMesh, x, 3.2f + bob, z, 0.16f, 6.8f, 0.16f, yawRad, 0xFF3E2617.toInt())
        drawSolid(boxMesh, x, 3.5f + bob, z - 0.9f, 0.1f, 5.2f, 3.4f, yawRad + 0.12f, 0xFFF7F2E7.toInt())
    }

    private fun drawDistantCairoSkyline(atm: AtmosphereLighting) {
        // Distant Nile horizon ridge & Iconic Cairo Tower landmark beyond Gharbia!
        drawSolid(planeMesh, 0f, -0.2f, -268f, 380f, 1f, 36f, 0f, 0xFF8C7A63.toInt())
        drawSolid(taperCylMesh, -18f, 22f, -260f, 7.5f, 44f, 7.5f, 0f, 0xFFC5B9A6.toInt())
        drawSolid(cylinderMesh, -18f, 45f, -260f, 9.5f, 3.5f, 9.5f, 0f, 0xFFD9CDBA.toInt())
        drawSolid(sphereMesh, -18f, 49f, -260f, 1.4f, 1.4f, 1.4f, 0f, 0xFFFF5555.toInt(), emissive = 0.8f)

        val heights = floatArrayOf(18f, 28f, 15f, 34f, 22f, 26f, 19f, 30f, 16f, 24f)
        for (i in heights.indices) {
            val sx = -95f + i * 21f
            val h = heights[i]
            drawSolid(boxMesh, sx, h * 0.5f, -264f, 16f, h, 12f, 0f, if (atm.nightFactor > 0.5f) 0xFF283040.toInt() else 0xFFB8A994.toInt())
        }
    }

    private fun drawBuildings(st: GameUiState, atm: AtmosphereLighting, maxDist: Float, detailBuildings: Boolean) {
        for (b in EgyptianWorldData.buildings) {
            val d = hypot(b.x - camX, b.z - camZ)
            val isMonument = b.style == BuildingStyle.PYRAMID_GREAT || b.style == BuildingStyle.SPHINX_MONUMENT
            if (!isMonument && d > maxDist + 34f) continue

            when (b.style) {
                BuildingStyle.MOSQUE_MAIN -> drawGrandMosque(b, atm)
                BuildingStyle.MOSQUE_MINARET -> drawMinaret(b, atm)
                BuildingStyle.KHAN_ARCH -> drawKhanArch(b)
                BuildingStyle.MARKET_STALL -> drawMarketStall(b)
                BuildingStyle.GAS_STATION_CANOPY -> drawGasStation(b, atm)
                BuildingStyle.PYRAMID_GREAT -> drawPyramid(b)
                BuildingStyle.SPHINX_MONUMENT -> drawSphinx(b)
                else -> drawCityBuilding(b, atm, st, detailBuildings && d < 68f)
            }
        }
    }

    private fun drawPyramid(b: WorldBuildingBox) {
        // Stepped limestone pyramid tiers approximating Khufu/Khafre/Menkaure majestically on the horizon!
        val tiers = 10
        val tierH = b.height / tiers
        for (i in 0 until tiers) {
            val t = i.toFloat() / tiers
            val sW = b.width * (1f - t * 0.90f)
            val sD = b.depth * (1f - t * 0.90f)
            val col = when {
                i == tiers - 1 -> 0xFFE3C88E.toInt() // limestone/golden cap
                i % 2 == 0 -> 0xFFD4B37B.toInt()
                else -> 0xFFC8A56C.toInt()
            }
            drawSolid(boxMesh, b.x, i * tierH + tierH * 0.5f, b.z, sW, tierH * 1.03f, sD, 0f, col)
        }
    }

    private fun drawSphinx(b: WorldBuildingBox) {
        val sandCol = 0xFFC9A66E.toInt()
        val darkSand = 0xFFA88652.toInt()
        // Reclining lion body
        drawSolid(boxMesh, b.x, 2.2f, b.z, 6.2f, 4.4f, 11.5f, 0f, sandCol)
        // Extended front paws facing east toward Cairo
        drawSolid(boxMesh, b.x - 1.9f, 1.0f, b.z - 7.0f, 1.6f, 2.0f, 4.6f, 0f, darkSand)
        drawSolid(boxMesh, b.x + 1.9f, 1.0f, b.z - 7.0f, 1.6f, 2.0f, 4.6f, 0f, darkSand)
        // Iconic Nemes headdress & head
        drawSolid(boxMesh, b.x, 5.8f, b.z - 3.6f, 4.2f, 2.8f, 3.2f, 0f, darkSand)
        drawSolid(sphereMesh, b.x, 6.0f, b.z - 4.4f, 2.6f, 3.0f, 2.6f, 0f, sandCol)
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

        // Enterable Cafe («قهوة البركة») & Clothes Shop («الحاج فريد للملابس») warm floor markers
        if (b.isEnterableCafe && st.canEnterCafe) {
            drawSolid(sphereMesh, b.x, 0.28f, b.z - b.depth * 0.5f - 1.6f, 0.65f, 0.12f, 0.65f, 0f, 0xFF2A9D8F.toInt(), emissive = 0.8f)
        }
        if (b.isClothesShop && st.canOpenClothesShop) {
            drawSolid(sphereMesh, b.x, 0.28f, b.z + b.depth * 0.5f + 1.1f, 0.65f, 0.12f, 0.65f, 0f, 0xFFF4B942.toInt(), emissive = 0.8f)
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
        val doorAng = v.doorOpenProgress * 58f
        val bodyColor = applyDamageTint(v.colorHex, v.damageLevel)
        val accentColor = applyDamageTint(v.accentHex, v.damageLevel * 0.6f)

        if (showShadows) {
            drawSolid(boxMesh, v.x, 0.06f, v.z, spec.width * 1.06f, 0.02f, spec.length * 1.04f, v.yaw, 0x55000000)
        }

        val yBase = 0.36f + bounce
        when (spec) {
            VehicleType.TUK_TUK -> {
                // Type 1: Black & Yellow classic Egyptian 3-wheel Tuk-Tuk (smooth rounded body + curved canopy)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.36f, 0.16f, 1.44f, 0.64f, 2.28f, bodyColor, 0.62f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.10f, 0.26f, 1.46f, 0.88f, 2.02f, accentColor, 0.40f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.96f, -0.78f, 1.18f, 0.56f, 0.10f, 0xFF8ECAE6.toInt(), 0.92f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.40f, -1.04f, 0.68f, 0.24f, 0.22f, accentColor, 0.5f, mesh = roundedBoxMesh)
                drawWheel(v, yawDeg, 0f, 0.30f, -1.06f, 0.30f, 0.18f, isFront = true)
                drawWheel(v, yawDeg, -0.68f, 0.30f, 0.78f, 0.30f, 0.20f)
                drawWheel(v, yawDeg, 0.68f, 0.30f, 0.78f, 0.30f, 0.20f)
                drawHeadlights(v, yawDeg, pitchDeg, rollDeg, 0.46f, yBase + 0.52f, -1.08f, atm)
            }
            VehicleType.TUK_TUK_BLUE -> {
                // Type 2: Blue & Yellow Tuk-Tuk with wider rounded canopy & chrome front bumper
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.38f, 0.14f, 1.48f, 0.68f, 2.36f, bodyColor, 0.64f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.14f, 0.22f, 1.50f, 0.90f, 2.10f, accentColor, 0.44f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.00f, 1.14f, 1.46f, 0.60f, 0.28f, bodyColor, 0.55f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.98f, -0.84f, 1.24f, 0.62f, 0.10f, 0xFF9AD4EA.toInt(), 0.92f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.24f, -1.24f, 1.14f, 0.12f, 0.16f, 0xFFD9DEE6.toInt(), 0.95f, mesh = roundedBoxMesh)
                drawWheel(v, yawDeg, 0f, 0.31f, -1.08f, 0.31f, 0.19f, isFront = true)
                drawWheel(v, yawDeg, -0.70f, 0.31f, 0.82f, 0.31f, 0.21f)
                drawWheel(v, yawDeg, 0.70f, 0.31f, 0.82f, 0.31f, 0.21f)
                drawHeadlights(v, yawDeg, pitchDeg, rollDeg, 0.48f, yBase + 0.54f, -1.12f, atm)
            }
            VehicleType.MOTORCYCLE -> {
                // Classic red street motorcycle with smooth teardrop tank & round chrome headlight
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.42f, -0.18f, 0.36f, 0.30f, 0.68f, bodyColor, 0.88f, mesh = sphereMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.36f, 0.42f, 0.32f, 0.18f, 0.82f, 0xFF1A1D22.toInt(), 0.3f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.16f, 0.0f, 0.26f, 0.32f, 0.54f, 0xFF9EA7B3.toInt(), 0.85f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0.20f, yBase + 0.12f, 0.52f, 0.10f, 0.10f, 1.12f, 0xFFDCE2EA.toInt(), 0.95f, mesh = capsuleMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, -0.14f, yBase + 0.42f, -0.72f, 0.06f, 0.66f, 0.06f, 0xFFD9DEE6.toInt(), 0.95f, mesh = cylinderMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0.14f, yBase + 0.42f, -0.72f, 0.06f, 0.66f, 0.06f, 0xFFD9DEE6.toInt(), 0.95f, mesh = cylinderMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.82f, -0.60f, 0.86f, 0.06f, 0.08f, 0xFFDCE2EA.toInt(), 0.95f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, -0.40f, yBase + 0.98f, -0.60f, 0.15f, 0.15f, 0.05f, 0xFF181A1F.toInt(), 0.9f, mesh = sphereMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0.40f, yBase + 0.98f, -0.60f, 0.15f, 0.15f, 0.05f, 0xFF181A1F.toInt(), 0.9f, mesh = sphereMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.62f, -0.84f, 0.28f, 0.28f, 0.22f, 0xFFD9DEE6.toInt(), 0.95f, mesh = sphereMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.62f, -0.94f, 0.22f, 0.22f, 0.06f, 0xFFFFF8DC.toInt(), 0.9f, emissive = if (v.lightsOn || atm.lampIntensity > 0.2f) 1.35f else 0.35f, mesh = sphereMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, -0.22f, yBase + 0.56f, -0.82f, 0.09f, 0.09f, 0.08f, 0xFFFF8800.toInt(), 0.7f, emissive = 0.5f, mesh = sphereMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0.22f, yBase + 0.56f, -0.82f, 0.09f, 0.09f, 0.08f, 0xFFFF8800.toInt(), 0.7f, emissive = 0.5f, mesh = sphereMesh)
                drawWheel(v, yawDeg, 0f, 0.33f, -0.82f, 0.33f, 0.11f, isFront = true)
                drawWheel(v, yawDeg, 0f, 0.33f, 0.80f, 0.33f, 0.13f)
            }
            VehicleType.MICROBUS -> {
                // Type 1: White Microbus with bold Blue stripe + rounded contours + sliding side door
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.86f, 0f, spec.width, 1.58f, spec.length, bodyColor, 0.52f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.66f, 0f, spec.width + 0.03f, 0.28f, spec.length * 0.97f, accentColor, 0.45f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.24f, 0f, spec.width + 0.02f, 0.52f, spec.length * 0.88f, 0xFF1F3042.toInt(), 0.92f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.72f, 0.35f, spec.width * 0.80f, 0.08f, spec.length * 0.55f, 0xFF6B7480.toInt(), 0.6f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, spec.width * 0.50f + v.doorOpenProgress * 0.12f, yBase + 0.88f, -0.35f + v.doorOpenProgress * 1.1f, 0.08f, 1.24f, 1.05f, bodyColor, 0.5f, mesh = roundedBoxMesh)
                drawFourWheels(v, yawDeg, spec.width * 0.46f, spec.length * 0.34f, 0.38f)
                drawHeadlights(v, yawDeg, pitchDeg, rollDeg, 0.72f, yBase + 0.54f, -spec.length * 0.50f, atm)
            }
            VehicleType.PASSENGER_VAN -> {
                // Type 2: Sleeker Passenger Van with bold Red stripe + smooth sloped nose
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.76f, 0.12f, spec.width, 1.40f, spec.length * 0.92f, bodyColor, 0.58f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.48f, -spec.length * 0.40f, spec.width * 0.96f, 0.78f, 1.05f, bodyColor, 0.58f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.58f, 0f, spec.width + 0.03f, 0.24f, spec.length * 0.97f, accentColor, 0.50f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.14f, 0.14f, spec.width + 0.02f, 0.48f, spec.length * 0.78f, 0xFF1D2936.toInt(), 0.95f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, spec.width * 0.50f + v.doorOpenProgress * 0.12f, yBase + 0.80f, -0.25f + v.doorOpenProgress * 0.95f, 0.08f, 1.10f, 0.98f, accentColor, 0.5f, mesh = roundedBoxMesh)
                drawFourWheels(v, yawDeg, spec.width * 0.47f, spec.length * 0.34f, 0.36f)
                drawHeadlights(v, yawDeg, pitchDeg, rollDeg, 0.70f, yBase + 0.48f, -spec.length * 0.50f, atm)
            }
            VehicleType.BUS -> {
                // City Bus (Rounded White upper + Blue lower body + dual rear axles!)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.32f, 0f, spec.width, 2.48f, spec.length, accentColor, 0.42f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.62f, 0f, spec.width + 0.03f, 0.84f, spec.length * 0.99f, bodyColor, 0.42f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.66f, 0f, spec.width + 0.03f, 0.86f, spec.length * 0.93f, 0xFF1A2838.toInt(), 0.95f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 2.34f, -spec.length * 0.49f, 1.35f, 0.28f, 0.12f, 0xFFF4B942.toInt(), 0.5f, emissive = 0.65f, mesh = roundedBoxMesh)
                drawDoorSwing(v, yawDeg, pitchDeg, rollDeg, spec.width * 0.50f, yBase + 1.05f, -spec.length * 0.36f, 0.08f, 1.85f, 0.95f, doorAng, bodyColor)
                drawWheel(v, yawDeg, -spec.width * 0.48f, 0.48f, -spec.length * 0.34f, 0.48f, 0.28f, isFront = true)
                drawWheel(v, yawDeg, spec.width * 0.48f, 0.48f, -spec.length * 0.34f, 0.48f, 0.28f, isFront = true)
                drawWheel(v, yawDeg, -spec.width * 0.48f, 0.48f, spec.length * 0.22f, 0.48f, 0.28f)
                drawWheel(v, yawDeg, spec.width * 0.48f, 0.48f, spec.length * 0.22f, 0.48f, 0.28f)
                drawWheel(v, yawDeg, -spec.width * 0.48f, 0.48f, spec.length * 0.36f, 0.48f, 0.28f)
                drawWheel(v, yawDeg, spec.width * 0.48f, 0.48f, spec.length * 0.36f, 0.48f, 0.28f)
                drawHeadlights(v, yawDeg, pitchDeg, rollDeg, 0.92f, yBase + 0.62f, -spec.length * 0.50f, atm)
            }
            VehicleType.TRUCK -> {
                // Heavy Semi-Trailer: Contoured Red Cab-Over tractor + long Blue shipping container!
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.25f, -3.75f, spec.width * 0.94f, 2.18f, 2.58f, bodyColor, 0.58f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.62f, -4.45f, spec.width * 0.88f, 0.78f, 1.25f, 0xFF1F2F40.toInt(), 0.92f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.45f, -4.96f, spec.width * 0.92f, 0.58f, 0.24f, 0xFF20252C.toInt(), 0.4f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.38f, 0.85f, 1.45f, 0.28f, 7.6f, 0xFF2B313A.toInt(), 0.3f)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.82f, 1.35f, spec.width, 2.65f, 7.4f, accentColor, 0.25f)
                for (rz in listOf(-1.6f, -0.4f, 0.8f, 2.0f, 3.2f, 4.4f)) {
                    drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.82f, rz, spec.width + 0.08f, 2.52f, 0.14f, 0xFF163B68.toInt(), 0.22f)
                }
                drawWheel(v, yawDeg, -spec.width * 0.47f, 0.48f, -4.1f, 0.48f, 0.28f, isFront = true)
                drawWheel(v, yawDeg, spec.width * 0.47f, 0.48f, -4.1f, 0.48f, 0.28f, isFront = true)
                drawWheel(v, yawDeg, -spec.width * 0.47f, 0.48f, -2.2f, 0.48f, 0.28f)
                drawWheel(v, yawDeg, spec.width * 0.47f, 0.48f, -2.2f, 0.48f, 0.28f)
                drawWheel(v, yawDeg, -spec.width * 0.47f, 0.48f, 2.4f, 0.48f, 0.28f)
                drawWheel(v, yawDeg, spec.width * 0.47f, 0.48f, 2.4f, 0.48f, 0.28f)
                drawWheel(v, yawDeg, -spec.width * 0.47f, 0.48f, 3.8f, 0.48f, 0.28f)
                drawWheel(v, yawDeg, spec.width * 0.47f, 0.48f, 3.8f, 0.48f, 0.28f)
                drawHeadlights(v, yawDeg, pitchDeg, rollDeg, 0.85f, yBase + 0.58f, -5.06f, atm)
            }
            VehicleType.SEDAN_SPORT -> {
                // Red Sporty Sedan w/ rounded aerodynamic body, sloped glass cabin & spoiler wing!
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.36f, 0f, spec.width, 0.62f, spec.length, bodyColor, 0.85f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.88f, 0.16f, spec.width * 0.88f, 0.54f, spec.length * 0.56f, 0xFF17212E.toInt(), 0.96f, mesh = wedgeCabinMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.15f, 0.20f, spec.width * 0.72f, 0.06f, spec.length * 0.32f, bodyColor, 0.88f, mesh = roundedBoxMesh)
                // Rear sport spoiler wing
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.86f, spec.length * 0.44f, spec.width * 0.88f, 0.08f, 0.28f, accentColor, 0.7f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, -0.58f, yBase + 0.72f, spec.length * 0.44f, 0.08f, 0.20f, 0.14f, accentColor, 0.7f)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0.58f, yBase + 0.72f, spec.length * 0.44f, 0.08f, 0.20f, 0.14f, accentColor, 0.7f)
                drawDoorSwing(v, yawDeg, pitchDeg, rollDeg, -spec.width * 0.50f, yBase + 0.48f, -0.15f, 0.08f, 0.58f, 1.05f, -doorAng, bodyColor)
                drawDoorSwing(v, yawDeg, pitchDeg, rollDeg, spec.width * 0.50f, yBase + 0.48f, -0.15f, 0.08f, 0.58f, 1.05f, doorAng, bodyColor)
                drawFourWheels(v, yawDeg, spec.width * 0.48f, spec.length * 0.33f, 0.36f)
                drawHeadlights(v, yawDeg, pitchDeg, rollDeg, 0.70f, yBase + 0.38f, -spec.length * 0.50f, atm)
            }
            VehicleType.SEDAN_EXEC -> {
                // Long Black Executive Sedan with smooth sloped greenhouse, chrome beltline & wide luxury grille
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.42f, 0f, spec.width, 0.72f, spec.length, bodyColor, 0.90f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.98f, 0.20f, spec.width * 0.88f, 0.58f, spec.length * 0.58f, 0xFF141D28.toInt(), 0.96f, mesh = wedgeCabinMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.27f, 0.24f, spec.width * 0.72f, 0.06f, spec.length * 0.34f, bodyColor, 0.92f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.70f, 0f, spec.width + 0.03f, 0.06f, spec.length * 0.88f, accentColor, 0.95f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.42f, -spec.length * 0.495f, 0.88f, 0.30f, 0.08f, accentColor, 0.95f, mesh = roundedBoxMesh)
                drawDoorSwing(v, yawDeg, pitchDeg, rollDeg, -spec.width * 0.50f, yBase + 0.52f, -0.15f, 0.08f, 0.62f, 1.15f, -doorAng, bodyColor)
                drawDoorSwing(v, yawDeg, pitchDeg, rollDeg, spec.width * 0.50f, yBase + 0.52f, -0.15f, 0.08f, 0.62f, 1.15f, doorAng, bodyColor)
                drawFourWheels(v, yawDeg, spec.width * 0.48f, spec.length * 0.34f, 0.38f)
                drawHeadlights(v, yawDeg, pitchDeg, rollDeg, 0.72f, yBase + 0.44f, -spec.length * 0.50f, atm)
            }
            VehicleType.HATCHBACK_SILVER -> {
                // Silver Compact Hatchback with smooth sculpted body, sloped windshield & sunroof!
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.38f, 0f, spec.width, 0.68f, spec.length, bodyColor, 0.80f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.96f, 0.34f, spec.width * 0.88f, 0.58f, spec.length * 0.68f, 0xFF1F2F40.toInt(), 0.95f, mesh = wedgeCabinMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.25f, 0.38f, spec.width * 0.72f, 0.06f, spec.length * 0.39f, bodyColor, 0.82f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.28f, 0.24f, 0.92f, 0.03f, 0.72f, 0xFF111820.toInt(), 0.95f)
                drawDoorSwing(v, yawDeg, pitchDeg, rollDeg, -spec.width * 0.50f, yBase + 0.50f, -0.12f, 0.08f, 0.60f, 0.98f, -doorAng, bodyColor)
                drawDoorSwing(v, yawDeg, pitchDeg, rollDeg, spec.width * 0.50f, yBase + 0.50f, -0.12f, 0.08f, 0.60f, 0.98f, doorAng, bodyColor)
                drawFourWheels(v, yawDeg, spec.width * 0.47f, spec.length * 0.33f, 0.35f)
                drawHeadlights(v, yawDeg, pitchDeg, rollDeg, 0.66f, yBase + 0.42f, -spec.length * 0.50f, atm)
            }
            VehicleType.SEDAN -> {
                // Sleek White Sedan (or Egyptian Police Patrol Car!) with aerodynamic sloped glass greenhouse
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.40f, 0f, spec.width, 0.70f, spec.length, bodyColor, 0.76f, mesh = roundedBoxMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.96f, 0.18f, spec.width * 0.88f, 0.58f, spec.length * 0.56f, 0xFF1F2F40.toInt(), 0.95f, mesh = wedgeCabinMesh)
                drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.25f, 0.22f, spec.width * 0.72f, 0.06f, spec.length * 0.33f, bodyColor, 0.78f, mesh = roundedBoxMesh)
                drawDoorSwing(v, yawDeg, pitchDeg, rollDeg, -spec.width * 0.50f, yBase + 0.50f, -0.14f, 0.08f, 0.60f, 1.02f, -doorAng, bodyColor)
                drawDoorSwing(v, yawDeg, pitchDeg, rollDeg, spec.width * 0.50f, yBase + 0.50f, -0.14f, 0.08f, 0.60f, 1.02f, doorAng, bodyColor)
                if (v.isPoliceCar) {
                    drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 0.44f, 0f, spec.width + 0.03f, 0.22f, spec.length * 0.97f, 0xFF113569.toInt(), 0.5f, mesh = roundedBoxMesh)
                    drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0f, yBase + 1.32f, 0.16f, 1.05f, 0.11f, 0.28f, 0xFF1C2026.toInt(), 0.8f, mesh = roundedBoxMesh)
                    val flashRed = sin(animTime * 9f) > 0f
                    drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, -0.34f, yBase + 1.40f, 0.16f, 0.36f, 0.12f, 0.22f, if (flashRed) 0xFFFF2424.toInt() else 0xFF661111.toInt(), 0.9f, emissive = if (flashRed) 1.5f else 0.15f, mesh = roundedBoxMesh)
                    drawVehiclePart(v, yawDeg, pitchDeg, rollDeg, 0.34f, yBase + 1.40f, 0.16f, 0.36f, 0.12f, 0.22f, if (!flashRed) 0xFF2176FF.toInt() else 0xFF0E2960.toInt(), 0.9f, emissive = if (!flashRed) 1.5f else 0.15f, mesh = roundedBoxMesh)
                }
                drawFourWheels(v, yawDeg, spec.width * 0.47f, spec.length * 0.32f, 0.36f)
                drawHeadlights(v, yawDeg, pitchDeg, rollDeg, 0.68f, yBase + 0.42f, -spec.length * 0.50f, atm)
            }
        }
    }

    private fun applyDamageTint(colorHex: Int, dmg: Float): Int {
        if (dmg <= 0.05f) return colorHex
        val f = (1f - dmg * 0.42f).coerceIn(0.45f, 1f)
        return Color.argb(
            Color.alpha(colorHex),
            (Color.red(colorHex) * f).toInt(),
            (Color.green(colorHex) * f).toInt(),
            (Color.blue(colorHex) * f).toInt()
        )
    }

    private fun drawDoorSwing(
        v: VehicleEntity, yawDeg: Float, pitchDeg: Float, rollDeg: Float,
        hingeX: Float, ly: Float, hingeZ: Float,
        sx: Float, sy: Float, sz: Float, openDeg: Float, colorHex: Int
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, v.x, 0f, v.z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, -rollDeg, 0f, 0f, 1f)
        Matrix.translateM(modelMatrix, 0, hingeX, ly, hingeZ - sz * 0.45f)
        if (abs(openDeg) > 0.5f) Matrix.rotateM(modelMatrix, 0, openDeg, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, 0f, 0f, sz * 0.45f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        commitDraw(boxMesh, 0, colorHex, 0.55f, 0f, 0f, 1f, 1f)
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
        drawWheel(v, yawDeg, -ox, radius, -oz, radius, 0.24f, isFront = true)
        drawWheel(v, yawDeg, ox, radius, -oz, radius, 0.24f, isFront = true)
        drawWheel(v, yawDeg, -ox, radius, oz, radius, 0.24f, isFront = false)
        drawWheel(v, yawDeg, ox, radius, oz, radius, 0.24f, isFront = false)
    }

    private fun drawWheel(
        v: VehicleEntity, yawDeg: Float,
        ox: Float, oy: Float, oz: Float,
        r: Float, width: Float,
        isFront: Boolean = false
    ) {
        val rad = Math.toRadians(yawDeg.toDouble())
        val wx = v.x + ox * cos(rad).toFloat() + oz * sin(rad).toFloat()
        val wz = v.z - ox * sin(rad).toFloat() + oz * cos(rad).toFloat()
        val steerDeg = if (isFront) -Math.toDegrees(v.steerAngle.toDouble()).toFloat() else 0f
        val spinDeg = Math.toDegrees(v.wheelRotation.toDouble()).toFloat()

        // Tire
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, wx, oy, wz)
        Matrix.rotateM(modelMatrix, 0, yawDeg + steerDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, spinDeg, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, 90f, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, r * 2f, width, r * 2f)
        commitDraw(cylinderMesh, 0, 0xFF1A1D21.toInt(), 0.1f, 0f, 0f, 1f, 1f)

        // Alloy rim spoke detail so rotation & front wheel turn are clearly visible!
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, wx, oy, wz)
        Matrix.rotateM(modelMatrix, 0, yawDeg + steerDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, spinDeg, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, 90f, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, r * 1.15f, width + 0.03f, r * 1.15f)
        commitDraw(cylinderMesh, 0, 0xFFC5CBD3.toInt(), 0.85f, 0f, 0f, 1f, 1f)
    }

    private fun drawVehiclePart(
        v: VehicleEntity, yawDeg: Float, pitchDeg: Float, rollDeg: Float,
        lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float,
        colorHex: Int, spec: Float, emissive: Float = 0f,
        mesh: GpuMesh = boxMesh
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, v.x, 0f, v.z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, -rollDeg, 0f, 0f, 1f)
        Matrix.translateM(modelMatrix, 0, lx, ly, lz)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        commitDraw(mesh, 0, colorHex, spec, emissive, 0f, 1f, 1f)
    }

    private fun drawNpcs(st: GameUiState, maxDist: Float, maxCount: Int, showShadows: Boolean) {
        var drawn = 0
        for (npc in st.npcs) {
            if (drawn >= maxCount) break
            val dist = hypot(npc.x - camX, npc.z - camZ)
            if (dist > maxDist) continue
            val isTalking = npc.activity == com.example.data.model.NpcActivity.TALKING
            val isMoving = npc.activity == com.example.data.model.NpcActivity.WALKING ||
                npc.activity == com.example.data.model.NpcActivity.AT_CORNICHE ||
                npc.activity == com.example.data.model.NpcActivity.SHOPPING ||
                npc.crossesStreet
            drawHumanoid(
                npc.x, 0f, npc.z, npc.yaw, npc.walkCycle,
                npc.outfitStyle, npc.topColorHex, npc.pantsColorHex, npc.skinToneHex,
                hasHeadCover = npc.hasHeadCover, isSitting = npc.isSitting,
                showShadow = showShadows, isPoliceOfficer = npc.isPoliceOfficer,
                showFineDetail = dist < 32f,
                capCol = if (npc.isFemale) npc.hijabColorHex else npc.hairColorHex,
                shoeCol = npc.shoeColorHex,
                hairCol = npc.hairColorHex,
                hijabCol = npc.hijabColorHex,
                isFemale = npc.isFemale,
                heightScale = npc.heightScale,
                buildScale = npc.buildScale,
                hasBeard = npc.hasBeard,
                hasMustache = npc.hasMustache,
                hairStyleIndex = npc.hairStyleIndex,
                isTalking = isTalking,
                isMoving = isMoving && !npc.isSitting,
                animSeed = (npc.id.hashCode() and 0xFF) * 0.1f
            )
            // Floating alert orb above pursuing police officer OR gold speech orb when near NPC
            if (st.pursuingOfficerId == npc.id && st.wantedStatus == com.example.data.model.WantedStatus.BEING_PURSUED) {
                val bob = sin(animTime * 8f) * 0.1f
                val col = if (sin(animTime * 10f) > 0f) 0xFFFF2424.toInt() else 0xFF2176FF.toInt()
                drawSolid(sphereMesh, npc.x, 2.38f * npc.heightScale + bob, npc.z, 0.28f, 0.28f, 0.28f, 0f, col, emissive = 1.25f)
            } else if (st.nearbyNpcId == npc.id) {
                val bob = sin(animTime * 4f) * 0.1f
                drawSolid(sphereMesh, npc.x, 2.28f * npc.heightScale + bob, npc.z, 0.26f, 0.26f, 0.26f, 0f, 0xFFF4B942.toInt(), emissive = 0.9f)
            }
            drawn++
        }
    }

    private fun drawPlayerCharacter(st: GameUiState) {
        val p = st.player
        val app = p.appearance
        drawHumanoid(
            p.x, p.y, p.z, p.yaw, p.walkCycle,
            app.outfitStyle, app.topColorHex, app.pantsColorHex, app.skinToneHex,
            hasHeadCover = app.hasCap, isSitting = p.isSitting,
            showShadow = st.settings.graphicsQuality.showShadows,
            isPoliceOfficer = false, showFineDetail = true,
            capCol = app.capColorHex,
            shoeCol = app.shoeColorHex,
            hairCol = app.hairColorHex,
            accessory = app.accessory,
            hairStyleIndex = app.hairStyleIndex,
            heightScale = 1.04f,
            buildScale = 0.96f,
            isTalking = p.talkAnimTimer > 0f,
            isOpeningDoor = p.doorAnimTimer > 0f,
            isAirborne = !p.isGrounded && p.y > 0.08f,
            isMoving = p.speed > 0.15f && !p.isSitting,
            isRunning = p.isSprinting && p.speed > 4.6f
        )
    }

    /**
     * Smooth, tall, slender, articulated 3D human character renderer.
     * Uses sculpted torso, jaw-tapered oval head, rounded tapered capsule limbs,
     * articulated hip/knee/ankle & shoulder/elbow/wrist joints, palms + fingers,
     * natural counter-rotation, breathing, look-around, sitting, talking, and stride-matched locomotion.
     */
    private fun drawHumanoid(
        x: Float, y: Float, z: Float, yaw: Float, walkCycle: Float,
        style: OutfitStyle, topCol: Int, pantsCol: Int, skinCol: Int,
        hasHeadCover: Boolean, isSitting: Boolean, showShadow: Boolean,
        isPoliceOfficer: Boolean = false, showFineDetail: Boolean = true,
        capCol: Int = 0xFFC62828.toInt(),
        shoeCol: Int = 0xFFECEFF1.toInt(),
        hairCol: Int = 0xFF1D1814.toInt(),
        hijabCol: Int = 0xFF455A64.toInt(),
        accessory: String = "none",
        isFemale: Boolean = false,
        heightScale: Float = 1.0f,
        buildScale: Float = 1.0f,
        hasBeard: Boolean = false,
        hasMustache: Boolean = false,
        hairStyleIndex: Int = 0,
        isTalking: Boolean = false,
        isOpeningDoor: Boolean = false,
        isAirborne: Boolean = false,
        isMoving: Boolean = false,
        isRunning: Boolean = false,
        animSeed: Float = 0f
    ) {
        val yawDeg = Math.toDegrees(yaw.toDouble()).toFloat()
        val hs = heightScale.coerceIn(0.88f, 1.12f)
        val bs = buildScale.coerceIn(0.86f, 1.12f) * (if (isFemale) 0.90f else 1.0f)

        // Natural breathing & idle look-around when standing still
        val breath = sin(animTime * 2.1f + animSeed) * 0.012f
        val headLookYaw = if (!isMoving && !isTalking && !isAirborne) sin(animTime * 0.85f + animSeed) * 14f else 0f

        // Walk/run amplitude & pelvis bob
        val amp = when {
            isSitting || isAirborne -> 0f
            isRunning -> 40f
            isMoving -> 26f
            else -> 0f
        }
        val stridePhase = walkCycle
        val pelvisBob = if (isMoving && !isSitting && !isAirborne) abs(sin(stridePhase)) * (if (isRunning) 0.065f else 0.036f) else 0f
        val sitOffset = if (isSitting) -0.34f else 0f
        val hipY = (0.94f + sitOffset + pelvisBob) * hs

        // Subtle torso lean & counter-twist against hip stride
        val torsoLeanX = if (isRunning) -9f else if (isMoving) -3f else 0f
        val torsoTwistY = if (isMoving) sin(stridePhase) * (if (isRunning) 9f else 5.5f) else 0f

        if (showShadow && !isAirborne) {
            drawSolid(cylinderMesh, x, y + 0.03f, z, 0.56f * bs, 0.015f, 0.56f * bs, 0f, 0x48000000)
        }

        // Base root transform positioned at character feet (x, y, z) facing yaw
        val baseM = FloatArray(16)
        Matrix.setIdentityM(baseM, 0)
        Matrix.translateM(baseM, 0, x, y, z)
        Matrix.rotateM(baseM, 0, yawDeg, 0f, 1f, 0f)

        fun drawAt(m: FloatArray, mesh: GpuMesh, sx: Float, sy: Float, sz: Float, col: Int, spec: Float = 0.14f) {
            System.arraycopy(m, 0, modelMatrix, 0, 16)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            commitDraw(mesh, 0, col, spec, 0f, 0f, 1f, 1f)
        }

        // Pelvis / Hips frame
        val pelvisM = FloatArray(16)
        Matrix.translateM(pelvisM, 0, baseM, 0, 0f, hipY, 0f)
        if (!isFemale && style != OutfitStyle.GALABEYA && style != OutfitStyle.ABAYA) {
            val waistM = FloatArray(16)
            Matrix.translateM(waistM, 0, pelvisM, 0, 0f, 0.01f * hs, 0f)
            drawAt(waistM, sphereMesh, 0.34f * bs, 0.18f * hs, 0.24f * bs, pantsCol)
        }

        // Torso frame (smooth anatomical male or female mesh!)
        val torsoM = FloatArray(16)
        Matrix.translateM(torsoM, 0, pelvisM, 0, 0f, 0.29f * hs + breath, 0f)
        if (torsoLeanX != 0f) Matrix.rotateM(torsoM, 0, torsoLeanX, 1f, 0f, 0f)
        if (torsoTwistY != 0f) Matrix.rotateM(torsoM, 0, torsoTwistY, 0f, 1f, 0f)

        val torsoMesh = if (isFemale) torsoFemaleMesh else torsoMaleMesh
        drawAt(torsoM, torsoMesh, 0.48f * bs, 0.62f * hs, 0.35f * bs, topCol, spec = 0.16f)

        // Detailed layered Egyptian outfits on the sculpted torso (NO floating boxes!)
        when (style) {
            OutfitStyle.MECHANIC -> {
                // Hero denim bib overalls: front/back panel, tapered straps, steel buckles, brown leather belt!
                val bibF = FloatArray(16); Matrix.translateM(bibF, 0, torsoM, 0, 0f, -0.02f * hs, -0.095f * bs)
                drawAt(bibF, roundedBoxMesh, 0.27f * bs, 0.38f * hs, 0.08f * bs, pantsCol)
                val bibB = FloatArray(16); Matrix.translateM(bibB, 0, torsoM, 0, 0f, -0.04f * hs, 0.095f * bs)
                drawAt(bibB, roundedBoxMesh, 0.28f * bs, 0.32f * hs, 0.07f * bs, pantsCol)
                for (side in listOf(-1f, 1f)) {
                    val sx = side * 0.10f * bs
                    val sf = FloatArray(16); Matrix.translateM(sf, 0, torsoM, 0, sx, 0.16f * hs, -0.10f * bs)
                    drawAt(sf, capsuleMesh, 0.055f * bs, 0.30f * hs, 0.04f * bs, pantsCol)
                    val sb = FloatArray(16); Matrix.translateM(sb, 0, torsoM, 0, sx, 0.16f * hs, 0.098f * bs)
                    drawAt(sb, capsuleMesh, 0.055f * bs, 0.30f * hs, 0.04f * bs, pantsCol)
                    val bk = FloatArray(16); Matrix.translateM(bk, 0, torsoM, 0, sx, 0.18f * hs, -0.125f * bs)
                    drawAt(bk, roundedBoxMesh, 0.055f * bs, 0.04f * hs, 0.025f * bs, 0xFFCFD8DC.toInt(), spec = 0.85f)
                }
                val beltM = FloatArray(16); Matrix.translateM(beltM, 0, torsoM, 0, 0f, -0.24f * hs, 0f)
                drawAt(beltM, cylinderMesh, 0.37f * bs, 0.055f * hs, 0.26f * bs, 0xFF5D3A24.toInt(), spec = 0.35f)
                val bBuckle = FloatArray(16); Matrix.translateM(bBuckle, 0, torsoM, 0, 0f, -0.24f * hs, -0.13f * bs)
                drawAt(bBuckle, roundedBoxMesh, 0.075f * bs, 0.06f * hs, 0.025f * bs, 0xFFCFD8DC.toInt(), spec = 0.9f)
            }
            OutfitStyle.WORK_VEST -> {
                // High-vis Egyptian driver / worker reflective stripes
                for (ry in listOf(-0.08f, 0.06f)) {
                    val rm = FloatArray(16); Matrix.translateM(rm, 0, torsoM, 0, 0f, ry * hs, 0f)
                    drawAt(rm, cylinderMesh, 0.39f * bs, 0.045f * hs, 0.27f * bs, 0xFFDCE775.toInt(), spec = 0.6f)
                }
            }
            OutfitStyle.CLASSIC_SUIT -> {
                // Shirt V-front + dark tie + brass buttons
                val vShirt = FloatArray(16); Matrix.translateM(vShirt, 0, torsoM, 0, 0f, 0.12f * hs, -0.105f * bs)
                drawAt(vShirt, capsuleMesh, 0.14f * bs, 0.30f * hs, 0.05f * bs, 0xFFF2F4F7.toInt())
                val tie = FloatArray(16); Matrix.translateM(tie, 0, torsoM, 0, 0f, 0.06f * hs, -0.125f * bs)
                drawAt(tie, capsuleMesh, 0.045f * bs, 0.26f * hs, 0.03f * bs, if (isPoliceOfficer) 0xFF0E1A2E.toInt() else 0xFF8C1D28.toInt())
                if (isPoliceOfficer) {
                    val badge = FloatArray(16); Matrix.translateM(badge, 0, torsoM, 0, -0.10f * bs, 0.10f * hs, -0.132f * bs)
                    drawAt(badge, sphereMesh, 0.06f * bs, 0.06f * bs, 0.025f * bs, 0xFFF4B942.toInt(), spec = 0.95f)
                    for (side in listOf(-1f, 1f)) {
                        val ep = FloatArray(16); Matrix.translateM(ep, 0, torsoM, 0, side * 0.17f * bs, 0.24f * hs, 0f)
                        drawAt(ep, roundedBoxMesh, 0.12f * bs, 0.035f * hs, 0.12f * bs, 0xFF142238.toInt())
                    }
                }
            }
            OutfitStyle.BUTTON_SHIRT -> {
                val placket = FloatArray(16); Matrix.translateM(placket, 0, torsoM, 0, 0f, 0.02f * hs, -0.12f * bs)
                drawAt(placket, capsuleMesh, 0.04f * bs, 0.44f * hs, 0.025f * bs, 0xFFECEFF1.toInt())
            }
            OutfitStyle.SPORT -> {
                for (side in listOf(-1f, 1f)) {
                    val stripe = FloatArray(16); Matrix.translateM(stripe, 0, torsoM, 0, side * 0.19f * bs, 0.02f * hs, 0f)
                    drawAt(stripe, capsuleMesh, 0.04f * bs, 0.50f * hs, 0.14f * bs, 0xFFF4F6F8.toInt())
                }
            }
            else -> Unit
        }

        // Smooth Neck
        val neckM = FloatArray(16)
        Matrix.translateM(neckM, 0, torsoM, 0, 0f, 0.34f * hs, 0f)
        drawAt(neckM, capsuleMesh, 0.115f * bs, 0.16f * hs, 0.115f * bs, skinCol)

        // Sculpted Oval Human Head w/ natural look-around rotation
        val headM = FloatArray(16)
        Matrix.translateM(headM, 0, neckM, 0, 0f, 0.18f * hs, -0.01f * bs)
        if (headLookYaw != 0f) Matrix.rotateM(headM, 0, headLookYaw, 0f, 1f, 0f)
        if (isTalking) Matrix.rotateM(headM, 0, sin(animTime * 4.5f + animSeed) * 6f, 1f, 0f, 0f)
        drawAt(headM, headMesh, 0.255f * hs, 0.275f * hs, 0.265f * hs, skinCol, spec = 0.12f)

        // Facial features (clear expressive eyes, brows, nose bridge, lips, ears, beard/mustache)
        if (showFineDetail) {
            for (side in listOf(-1f, 1f)) {
                val eyeW = FloatArray(16); Matrix.translateM(eyeW, 0, headM, 0, side * 0.046f * hs, 0.024f * hs, -0.116f * hs)
                drawAt(eyeW, sphereMesh, 0.036f * hs, 0.024f * hs, 0.018f * hs, 0xFFF5F5F5.toInt(), spec = 0.5f)
                val iris = FloatArray(16); Matrix.translateM(iris, 0, headM, 0, side * 0.046f * hs, 0.024f * hs, -0.124f * hs)
                drawAt(iris, sphereMesh, 0.018f * hs, 0.018f * hs, 0.012f * hs, 0xFF2B2118.toInt(), spec = 0.8f)
                val brow = FloatArray(16); Matrix.translateM(brow, 0, headM, 0, side * 0.048f * hs, 0.056f * hs, -0.118f * hs)
                drawAt(brow, capsuleMesh, 0.048f * hs, 0.014f * hs, 0.016f * hs, hairCol)
                val ear = FloatArray(16); Matrix.translateM(ear, 0, headM, 0, side * 0.106f * hs, 0.01f * hs, 0.01f * hs)
                drawAt(ear, sphereMesh, 0.026f * hs, 0.058f * hs, 0.034f * hs, skinCol)
            }
            val nose = FloatArray(16); Matrix.translateM(nose, 0, headM, 0, 0f, -0.012f * hs, -0.132f * hs)
            drawAt(nose, capsuleMesh, 0.028f * hs, 0.058f * hs, 0.036f * hs, skinCol)
            val lips = FloatArray(16); Matrix.translateM(lips, 0, headM, 0, 0f, -0.068f * hs, -0.112f * hs)
            drawAt(lips, capsuleMesh, 0.058f * hs, 0.019f * hs, 0.022f * hs, if (isFemale) 0xFFA8545A.toInt() else 0xFF9C5D4A.toInt())
            if (hasMustache && !isFemale) {
                val mus = FloatArray(16); Matrix.translateM(mus, 0, headM, 0, 0f, -0.050f * hs, -0.120f * hs)
                drawAt(mus, capsuleMesh, 0.088f * hs, 0.022f * hs, 0.022f * hs, hairCol)
            }
            if (hasBeard && !isFemale) {
                val brd = FloatArray(16); Matrix.translateM(brd, 0, headM, 0, 0f, -0.095f * hs, -0.045f * hs)
                drawAt(brd, sphereMesh, 0.19f * hs, 0.105f * hs, 0.18f * hs, hairCol)
            }
            if (accessory == "glasses") {
                val gls = FloatArray(16); Matrix.translateM(gls, 0, headM, 0, 0f, 0.024f * hs, -0.132f * hs)
                drawAt(gls, roundedBoxMesh, 0.19f * hs, 0.042f * hs, 0.024f * hs, 0xFF14181F.toInt(), spec = 0.9f)
            }
        }

        // Hair, Hijab, Cap, Taqiyah, or Police Cap
        when {
            isPoliceOfficer -> {
                val pCrown = FloatArray(16); Matrix.translateM(pCrown, 0, headM, 0, 0f, 0.115f * hs, 0f)
                drawAt(pCrown, sphereMesh, 0.28f * hs, 0.12f * hs, 0.29f * hs, 0xFF142238.toInt())
                val pVisor = FloatArray(16); Matrix.translateM(pVisor, 0, headM, 0, 0f, 0.075f * hs, -0.14f * hs)
                drawAt(pVisor, roundedBoxMesh, 0.20f * hs, 0.032f * hs, 0.14f * hs, 0xFF0E131A.toInt())
                val pEmb = FloatArray(16); Matrix.translateM(pEmb, 0, headM, 0, 0f, 0.115f * hs, -0.14f * hs)
                drawAt(pEmb, sphereMesh, 0.052f * hs, 0.052f * hs, 0.025f * hs, 0xFFF4B942.toInt(), spec = 0.95f)
            }
            isFemale && hasHeadCover -> {
                // Smooth modest Egyptian Hijab wrapping head, sides & gracefully draping over neck/shoulders!
                val hWrap = FloatArray(16); Matrix.translateM(hWrap, 0, headM, 0, 0f, 0.03f * hs, 0.025f * hs)
                drawAt(hWrap, headMesh, 0.30f * hs, 0.31f * hs, 0.305f * hs, hijabCol, spec = 0.08f)
                val hDrape = FloatArray(16); Matrix.translateM(hDrape, 0, neckM, 0, 0f, 0.02f * hs, 0.02f * hs)
                drawAt(hDrape, dressMesh, 0.42f * bs, 0.28f * hs, 0.36f * bs, hijabCol, spec = 0.08f)
            }
            hasHeadCover && style != OutfitStyle.GALABEYA -> {
                // Reference Red Baseball Cap with natural dark hair peeking underneath!
                val hairBack = FloatArray(16); Matrix.translateM(hairBack, 0, headM, 0, 0f, 0.02f * hs, 0.055f * hs)
                drawAt(hairBack, sphereMesh, 0.235f * hs, 0.17f * hs, 0.21f * hs, hairCol)
                val capCrown = FloatArray(16); Matrix.translateM(capCrown, 0, headM, 0, 0f, 0.10f * hs, 0.0f)
                drawAt(capCrown, sphereMesh, 0.255f * hs, 0.14f * hs, 0.265f * hs, capCol, spec = 0.18f)
                val capBrim = FloatArray(16); Matrix.translateM(capBrim, 0, headM, 0, 0f, 0.068f * hs, -0.155f * hs)
                drawAt(capBrim, roundedBoxMesh, 0.205f * hs, 0.028f * hs, 0.17f * hs, capCol, spec = 0.18f)
            }
            hasHeadCover && style == OutfitStyle.GALABEYA -> {
                // Traditional white crocheted Egyptian taqiyah cap
                val taq = FloatArray(16); Matrix.translateM(taq, 0, headM, 0, 0f, 0.095f * hs, 0.01f * hs)
                drawAt(taq, sphereMesh, 0.245f * hs, 0.14f * hs, 0.245f * hs, 0xFFEDE8DC.toInt())
            }
            isFemale -> {
                // Natural flowing women's hairstyle
                val hTop = FloatArray(16); Matrix.translateM(hTop, 0, headM, 0, 0f, 0.055f * hs, 0.02f * hs)
                drawAt(hTop, sphereMesh, 0.255f * hs, 0.21f * hs, 0.265f * hs, hairCol)
                val hBack = FloatArray(16); Matrix.translateM(hBack, 0, headM, 0, 0f, -0.06f * hs, 0.09f * hs)
                drawAt(hBack, capsuleMesh, 0.23f * hs, 0.30f * hs, 0.16f * hs, hairCol)
            }
            else -> {
                // Varied men's hair (neat short / voluminous / parted)
                val hMul = if (hairStyleIndex % 2 == 1) 1.08f else 1.0f
                val hairTop = FloatArray(16); Matrix.translateM(hairTop, 0, headM, 0, 0f, 0.075f * hs, 0.015f * hs)
                drawAt(hairTop, sphereMesh, 0.245f * hs * hMul, 0.16f * hs * hMul, 0.255f * hs, hairCol)
            }
        }

        // Articulated 2-segment ARMS: Shoulder -> Upper Arm -> Elbow -> Forearm -> Wrist -> Palm + Fingers!
        val isShortSleeve = style == OutfitStyle.MECHANIC || style == OutfitStyle.SPORT || style == OutfitStyle.BUTTON_SHIRT
        val leftUpperRot = when {
            isTalking -> -24f + cos(animTime * 6.5f + animSeed) * 16f
            isAirborne -> -22f
            isSitting -> -18f
            else -> sin(stridePhase) * amp
        }
        val rightUpperRot = when {
            isOpeningDoor -> -68f
            isTalking -> -34f + sin(animTime * 7.2f + animSeed) * 20f
            isAirborne -> -22f
            isSitting -> -18f
            else -> -sin(stridePhase) * amp
        }
        val leftElbowBend = when {
            isTalking -> -46f + sin(animTime * 5f + animSeed) * 12f
            isSitting -> -54f
            isRunning -> -65f
            isMoving -> -14f - kotlin.math.max(0f, -sin(stridePhase)) * 18f
            else -> -8f
        }
        val rightElbowBend = when {
            isOpeningDoor -> -22f
            isTalking -> -52f + cos(animTime * 5.8f + animSeed) * 14f
            isSitting -> -54f
            isRunning -> -65f
            isMoving -> -14f - kotlin.math.max(0f, sin(stridePhase)) * 18f
            else -> -8f
        }

        for (armIdx in 0..1) {
            val side = if (armIdx == 0) -1f else 1f
            val shX = side * (if (isFemale) 0.21f else 0.24f) * bs
            val upperRot = if (armIdx == 0) leftUpperRot else rightUpperRot
            val elbowBend = if (armIdx == 0) leftElbowBend else rightElbowBend

            val shM = FloatArray(16)
            Matrix.translateM(shM, 0, torsoM, 0, shX, 0.20f * hs, 0f)
            // Deltoid rounded shoulder cap
            drawAt(shM, sphereMesh, 0.135f * bs, 0.135f * hs, 0.135f * bs, topCol)
            Matrix.rotateM(shM, 0, upperRot, 1f, 0f, 0f)
            Matrix.rotateM(shM, 0, side * -5f, 0f, 0f, 1f) // natural relaxed hang away from hips

            // Upper arm tapered capsule
            val uaM = FloatArray(16)
            Matrix.translateM(uaM, 0, shM, 0, 0f, -0.14f * hs, 0f)
            drawAt(uaM, capsuleMesh, 0.125f * bs, 0.30f * hs, 0.115f * bs, topCol)

            // Elbow joint + forearm
            val elM = FloatArray(16)
            Matrix.translateM(elM, 0, shM, 0, 0f, -0.28f * hs, 0f)
            val foreColor = if (isShortSleeve) skinCol else topCol
            drawAt(elM, sphereMesh, 0.098f * bs, 0.098f * hs, 0.098f * bs, foreColor)
            Matrix.rotateM(elM, 0, elbowBend, 1f, 0f, 0f)

            val faM = FloatArray(16)
            Matrix.translateM(faM, 0, elM, 0, 0f, -0.135f * hs, 0f)
            drawAt(faM, capsuleMesh, 0.10f * bs, 0.29f * hs, 0.095f * bs, foreColor)

            // Wrist watch accessory
            if (armIdx == 0 && accessory == "watch" && showFineDetail) {
                val wM = FloatArray(16)
                Matrix.translateM(wM, 0, elM, 0, 0f, -0.23f * hs, 0f)
                drawAt(wM, cylinderMesh, 0.092f * bs, 0.032f * hs, 0.092f * bs, 0xFF1F252C.toInt(), spec = 0.85f)
            }

            // Sculpted Palm + Articulated Fingers
            val palmM = FloatArray(16)
            Matrix.translateM(palmM, 0, elM, 0, 0f, -0.285f * hs, 0f)
            drawAt(palmM, roundedBoxMesh, 0.072f * bs, 0.088f * hs, 0.044f * bs, skinCol)
            if (showFineDetail) {
                for (f in 0..3) {
                    val fx = (f - 1.5f) * 0.017f * bs
                    val fLen = if (f == 1 || f == 2) 0.068f else 0.056f
                    val fM = FloatArray(16)
                    Matrix.translateM(fM, 0, palmM, 0, fx, -0.06f * hs, 0f)
                    drawAt(fM, capsuleMesh, 0.018f * bs, fLen * hs, 0.018f * bs, skinCol)
                }
                // Thumb slightly angled
                val thM = FloatArray(16)
                Matrix.translateM(thM, 0, palmM, 0, side * -0.04f * bs, -0.01f * hs, -0.018f * bs)
                Matrix.rotateM(thM, 0, side * 32f, 0f, 0f, 1f)
                drawAt(thM, capsuleMesh, 0.022f * bs, 0.052f * hs, 0.022f * bs, skinCol)
            }
        }

        // Flowing Egyptian Abaya / Galabeya OR Articulated 2-segment Legs (Hip -> Thigh -> Knee -> Calf -> Shoe!)
        if (style == OutfitStyle.ABAYA || style == OutfitStyle.GALABEYA) {
            val skirtM = FloatArray(16)
            Matrix.translateM(skirtM, 0, pelvisM, 0, 0f, -0.36f * hs, 0f)
            if (isSitting) Matrix.rotateM(skirtM, 0, 32f, 1f, 0f, 0f)
            drawAt(skirtM, dressMesh, 0.56f * bs, 0.92f * hs, 0.44f * bs, topCol, spec = 0.08f)
            // Subtle shoes peeking at hem
            for (side in listOf(-1f, 1f)) {
                val strideOff = if (isMoving && !isSitting) sin(stridePhase + (if (side > 0) Math.PI.toFloat() else 0f)) * 0.14f else 0f
                val footM = FloatArray(16)
                Matrix.translateM(footM, 0, baseM, 0, side * 0.11f * bs, 0.055f * hs, -0.04f + strideOff)
                drawAt(footM, roundedBoxMesh, 0.12f * bs, 0.095f * hs, 0.25f * hs, shoeCol)
            }
        } else {
            for (legIdx in 0..1) {
                val side = if (legIdx == 0) -1f else 1f
                val phase = if (legIdx == 0) stridePhase else stridePhase + PI.toFloat()
                val hipRot = when {
                    isSitting -> -84f
                    isAirborne -> if (legIdx == 0) -28f else 18f
                    else -> -sin(phase) * amp
                }
                // Authentic knee bend backward only during forward lift/swing (prevents stiff robot legs!)
                val swingLift = kotlin.math.max(0f, cos(phase))
                val kneeBend = when {
                    isSitting -> 86f
                    isAirborne -> if (legIdx == 0) 42f else 22f
                    isRunning -> 12f + swingLift * 62f
                    isMoving -> 6f + swingLift * 36f
                    else -> 0f
                }

                val hipM = FloatArray(16)
                Matrix.translateM(hipM, 0, pelvisM, 0, side * 0.11f * bs, -0.04f * hs, 0f)
                Matrix.rotateM(hipM, 0, hipRot, 1f, 0f, 0f)

                // Thigh tapered capsule
                val thM = FloatArray(16)
                Matrix.translateM(thM, 0, hipM, 0, 0f, -0.22f * hs, 0f)
                drawAt(thM, capsuleMesh, 0.185f * bs, 0.48f * hs, 0.165f * bs, pantsCol)

                // Knee joint + slender Calf
                val knM = FloatArray(16)
                Matrix.translateM(knM, 0, hipM, 0, 0f, -0.44f * hs, 0f)
                drawAt(knM, sphereMesh, 0.135f * bs, 0.135f * hs, 0.135f * bs, pantsCol)
                Matrix.rotateM(knM, 0, kneeBend, 1f, 0f, 0f)

                val cfM = FloatArray(16)
                Matrix.translateM(cfM, 0, knM, 0, 0f, -0.21f * hs, 0f)
                drawAt(cfM, capsuleMesh, 0.145f * bs, 0.46f * hs, 0.13f * bs, pantsCol)

                // Rounded anatomical Sneaker / Shoe at ankle
                val shM = FloatArray(16)
                Matrix.translateM(shM, 0, knM, 0, 0f, -0.44f * hs, -0.06f * hs)
                drawAt(shM, roundedBoxMesh, 0.125f * bs, 0.095f * hs, 0.275f * hs, shoeCol, spec = 0.25f)
            }
        }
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

    private fun drawCafeInterior(st: GameUiState, atm: AtmosphereLighting) {
        val ix = EgyptianWorldData.CAFE_INTERIOR_X
        val iz = EgyptianWorldData.CAFE_INTERIOR_Z
        val w = EgyptianWorldData.CAFE_INTERIOR_HALF_W * 2f
        val d = EgyptianWorldData.CAFE_INTERIOR_HALF_D * 2f
        val h = 3.8f

        // Warm patterned Egyptian cafe tile floor
        drawTextured(planeMesh, textures.plazaTile, ix, 0f, iz, w, 1f, d, 0f, 0f, 0f, 0xFFD9C7A6.toInt(), uvX = 5f, uvY = 4f)
        // Cream & dark-wood dado walls
        drawSolid(boxMesh, ix, h * 0.5f, iz - d * 0.5f, w, h, 0.25f, 0f, 0xFFE6D4B7.toInt())
        drawSolid(boxMesh, ix, 0.72f, iz - d * 0.5f + 0.14f, w, 1.44f, 0.08f, 0f, 0xFF4E311D.toInt())
        drawSolid(boxMesh, ix, h * 0.5f, iz + d * 0.5f, w, h, 0.25f, 0f, 0xFFE0CCA9.toInt())
        drawSolid(boxMesh, ix - w * 0.5f, h * 0.5f, iz, 0.25f, h, d, 0f, 0xFFDBC6A4.toInt())
        drawSolid(boxMesh, ix + w * 0.5f, h * 0.5f, iz, 0.25f, h, d, 0f, 0xFFDBC6A4.toInt())
        drawSolid(planeMesh, ix, h, iz, w, 1f, d, 180f, 0xFFF2E6D0.toInt())

        // Wooden tea counter bar + brass samovar & tea cups at north wall
        drawSolid(boxMesh, ix, 0.58f, iz - d * 0.5f + 1.25f, 6.2f, 1.16f, 1.1f, 0f, 0xFF5A3720.toInt())
        drawSolid(cylinderMesh, ix - 1.6f, 1.45f, iz - d * 0.5f + 1.15f, 0.48f, 0.62f, 0.48f, 0f, 0xFFD4A23E.toInt(), specular = 0.85f)
        drawSolid(boxMesh, ix + 1.2f, 1.28f, iz - d * 0.5f + 1.15f, 1.2f, 0.22f, 0.65f, 0f, 0xFFCFD8DC.toInt())

        // Wall-mounted TV matching Egyptian cafe reference sheet!
        drawSolid(boxMesh, ix + 3.6f, 2.35f, iz - d * 0.5f + 0.18f, 2.2f, 1.25f, 0.12f, 0f, 0xFF15181E.toInt())
        drawTextured(signMesh, textures.tvScreen, ix + 3.6f, 2.35f, iz - d * 0.5f + 0.26f, 2.0f, 1.08f, 1f, 0f, 0f, 0f, 0xFFFFFFFF.toInt(), emissive = 0.8f)

        // Framed art on side walls
        drawSolid(boxMesh, ix - w * 0.5f + 0.16f, 2.2f, iz - 1.2f, 0.08f, 1.1f, 1.5f, 0f, 0xFF3E2617.toInt())
        drawSolid(boxMesh, ix - w * 0.5f + 0.20f, 2.2f, iz - 1.2f, 0.06f, 0.9f, 1.3f, 0f, 0xFFC59B56.toInt())

        // Warm hanging pendant lamps
        for (lx in listOf(-2.8f, 0f, 2.8f)) {
            drawSolid(cylinderMesh, ix + lx, h - 0.5f, iz - 0.4f, 0.06f, 1.0f, 0.06f, 0f, 0xFF222222.toInt())
            drawSolid(sphereMesh, ix + lx, h - 1.05f, iz - 0.4f, 0.42f, 0.28f, 0.42f, 0f, 0xFFFFD37A.toInt(), emissive = 1.05f)
        }

        // Wooden cafe tables matching EgyptianWorldData.cafeChairs
        val tableCenters = listOf(-1.7f to -1.0f, 2.3f to -1.0f, -1.7f to 1.0f, 2.3f to 1.0f)
        for ((tx, tz) in tableCenters) {
            drawSolid(boxMesh, ix + tx, 0.72f, iz + tz, 1.15f, 0.10f, 1.15f, 0f, 0xFF6B4226.toInt())
            drawSolid(cylinderMesh, ix + tx, 0.36f, iz + tz, 0.12f, 0.72f, 0.12f, 0f, 0xFF2B1B11.toInt())
            // Glass of mint tea on table!
            drawSolid(cylinderMesh, ix + tx + 0.18f, 0.85f, iz + tz, 0.11f, 0.16f, 0.11f, 0f, 0xFFAA4A24.toInt(), emissive = 0.25f)
        }

        // Interactive chairs from single source of truth
        for (ch in EgyptianWorldData.cafeChairs.filter { it.isInsideCafe }) {
            val isTarget = st.nearbyChairId == ch.id
            val col = if (isTarget) 0xFFD4A23E.toInt() else 0xFF5A3720.toInt()
            drawSolid(boxMesh, ch.x, 0.46f, ch.z, 0.50f, 0.08f, 0.50f, ch.facingYaw, col)
            drawSolid(boxMesh, ch.x - sin(ch.facingYaw) * -0.22f, 0.82f, ch.z - cos(ch.facingYaw) * -0.22f, 0.50f, 0.66f, 0.08f, ch.facingYaw, col)
            drawSolid(cylinderMesh, ch.x - 0.18f, 0.23f, ch.z - 0.18f, 0.06f, 0.46f, 0.06f, 0f, 0xFF261810.toInt())
            drawSolid(cylinderMesh, ch.x + 0.18f, 0.23f, ch.z + 0.18f, 0.06f, 0.46f, 0.06f, 0f, 0xFF261810.toInt())
        }

        // Exit door back out to Shaabi Street
        drawSolid(boxMesh, ix, 1.2f, iz + d * 0.5f - 0.15f, 1.5f, 2.4f, 0.18f, 0f, 0xFF3E2617.toInt())
        drawSolid(sphereMesh, ix - 0.5f, 1.15f, iz + d * 0.5f - 0.28f, 0.12f, 0.12f, 0.12f, 0f, 0xFFF4B942.toInt(), emissive = 0.6f)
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
