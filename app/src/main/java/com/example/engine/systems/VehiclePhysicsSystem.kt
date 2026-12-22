package com.example.engine.systems

import com.example.data.model.VehicleEntity
import com.example.data.model.VehicleType
import com.example.engine.world.EgyptianWorldData
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin

data class VehiclePhysicsResult(
    val vehicle: VehicleEntity,
    val collided: Boolean,
    val impactSpeed: Float = 0f,
    val blockedNarrowAlley: Boolean = false,
    val blockedWater: Boolean = false
)

object VehiclePhysicsSystem {

    const val MAX_ALLEY_VEHICLE_WIDTH = 1.55f

    /**
     * Backwards-compatible wrapper used by existing unit tests.
     */
    fun updatePlayerVehicle(
        v: VehicleEntity,
        throttle: Float,
        steerInput: Float,
        handbrake: Boolean,
        isNight: Boolean,
        dt: Float
    ): Pair<VehicleEntity, Boolean> {
        val res = updatePlayerVehicleDetailed(v, throttle, steerInput, handbrake, isNight, dt)
        return res.vehicle to res.collided
    }

    fun updatePlayerVehicleDetailed(
        v: VehicleEntity,
        throttle: Float,    // -1..1 (gas positive, reverse negative)
        steerInput: Float,  // -1 left, +1 right (deadzone guarantees zero spontaneous drift)
        handbrake: Boolean,
        isNight: Boolean,
        dt: Float
    ): VehiclePhysicsResult {
        val spec = v.type
        var speed = v.speed
        var pitchTilt = v.pitchTilt
        var rollTilt = v.rollTilt
        var suspension = v.suspensionOffset
        var damageLevel = v.damageLevel

        // Strict deadzone so untouched steering never drifts or turns
        val cleanSteer = if (abs(steerInput) < 0.025f) 0f else steerInput.coerceIn(-1f, 1f)
        val cleanThrottle = if (abs(throttle) < 0.02f) 0f else throttle.coerceIn(-1f, 1f)

        val accelFactor = if (cleanThrottle >= 0f) spec.acceleration else spec.brakePower * 0.72f
        val targetAccel = cleanThrottle * accelFactor

        val brakeActive = handbrake || (cleanThrottle < -0.1f && speed > 0.8f)

        if (handbrake) {
            val decel = spec.brakePower * 1.5f * dt
            speed = if (abs(speed) <= decel) 0f else speed - sign(speed) * decel
        } else if (cleanThrottle != 0f) {
            speed += targetAccel * dt
        } else {
            // Natural rolling friction + aerodynamic drag scaled by mass
            val drag = (1.65f + abs(speed) * 0.095f) * (1.1f / spec.mass.coerceAtLeast(0.4f)).coerceIn(0.65f, 1.5f)
            val decel = drag * dt
            speed = if (abs(speed) <= decel) 0f else speed - sign(speed) * decel
        }

        val maxReverse = -spec.maxSpeed * 0.35f
        speed = speed.coerceIn(maxReverse, spec.maxSpeed)

        // Progressive front-wheel angle visual + stable steering physics
        val targetSteerAngle = cleanSteer * 0.52f
        val steerBlend = (dt * 11f).coerceAtMost(1f)
        val newSteerAngle = if (cleanSteer == 0f && abs(v.steerAngle) < 0.008f) {
            0f
        } else {
            v.steerAngle + (targetSteerAngle - v.steerAngle) * steerBlend
        }

        // Exact zero yaw change when steering is centered!
        val yawDelta = if (cleanSteer == 0f) {
            0f
        } else {
            val speedFactor = (abs(speed) / 3.4f).coerceIn(0f, 1f) *
                (1f - (abs(speed) / (spec.maxSpeed * 1.75f)).coerceIn(0f, 0.42f))
            val dirSign = if (speed >= -0.05f) 1f else -1f
            -cleanSteer * spec.turnRate * speedFactor * dirSign * dt
        }
        val newYaw = v.yaw + yawDelta

        // Forward direction: yaw=0 faces -Z
        val forwardX = -sin(newYaw)
        val forwardZ = -cos(newYaw)

        val prevX = v.x
        val prevZ = v.z
        val preImpactSpeed = abs(speed)

        var newX = prevX + forwardX * speed * dt
        var newZ = prevZ + forwardZ * speed * dt

        val radius = (spec.width * 0.55f).coerceAtLeast(0.85f)
        var collided = false
        var blockedAlley = false
        var blockedWater = false

        // 1. World boundaries
        val clampedX = newX.coerceIn(EgyptianWorldData.WORLD_MIN_X + radius, EgyptianWorldData.WORLD_MAX_X - radius)
        val clampedZ = newZ.coerceIn(EgyptianWorldData.WORLD_MIN_Z + radius, EgyptianWorldData.WORLD_MAX_Z - radius)
        if (clampedX != newX || clampedZ != newZ) {
            newX = clampedX
            newZ = clampedZ
            speed *= -0.18f
            collided = true
        }

        // 2. Nile river guardrails (must cross over the drivable Nile Bridge!)
        if (EgyptianWorldData.isOverNileWater(newX, newZ)) {
            if (EgyptianWorldData.isInsideBridge(prevX, newZ) || EgyptianWorldData.isInsideBridge(prevX, prevZ)) {
                // Keep vehicle aligned on bridge deck against side railings
                newX = newX.coerceIn(EgyptianWorldData.BRIDGE_MIN_X + radius, EgyptianWorldData.BRIDGE_MAX_X - radius)
            } else {
                // Push back cleanly onto Cairo south bank or Delta north bank
                newZ = if (prevZ >= EgyptianWorldData.NILE_WATER_START_Z) {
                    EgyptianWorldData.NILE_WATER_START_Z + radius * 0.35f
                } else {
                    EgyptianWorldData.NILE_WATER_END_Z - radius * 0.35f
                }
            }
            speed *= -0.15f
            blockedWater = true
            collided = true
        }

        // 3. Narrow pedestrian-only alleys block wide vehicles!
        if (spec.width > MAX_ALLEY_VEHICLE_WIDTH && EgyptianWorldData.isInNarrowAlley(newX, newZ) != null) {
            newX = prevX
            newZ = prevZ
            speed *= -0.18f
            blockedAlley = true
            collided = true
        }

        // 4. Solid building collisions
        for (b in EgyptianWorldData.buildings) {
            if (!b.collides) continue
            val halfW = b.width * 0.5f + radius
            val halfD = b.depth * 0.5f + radius
            val dx = newX - b.x
            val dz = newZ - b.z
            if (abs(dx) < halfW && abs(dz) < halfD) {
                val overlapX = halfW - abs(dx)
                val overlapZ = halfD - abs(dz)
                if (overlapX < overlapZ) {
                    newX += if (dx > 0f) overlapX else -overlapX
                } else {
                    newZ += if (dz > 0f) overlapZ else -overlapZ
                }
                speed *= 0.25f
                collided = true
            }
        }

        if (collided && preImpactSpeed > 5.5f && !blockedAlley) {
            val deltaDmg = ((preImpactSpeed - 5.5f) / 36f).coerceIn(0.01f, 0.16f)
            damageLevel = (damageLevel + deltaDmg).coerceIn(0f, 1f)
        }

        // 5. Speed bump suspension bounce
        var onBump = false
        for (bump in EgyptianWorldData.speedBumps) {
            if (abs(newX - bump.x) < bump.width * 0.5f && abs(newZ - bump.z) < bump.depth * 0.5f) {
                if (abs(speed) > 2f) {
                    suspension = (abs(speed) / spec.maxSpeed * 0.28f).coerceAtMost(0.32f)
                    onBump = true
                }
            }
        }
        if (!onBump) {
            suspension *= (1f - (dt * 7.5f).coerceAtMost(1f))
        }

        // 6. Dynamic pitch/roll (calm & zero lean when steer is centered)
        val targetPitch = (-cleanThrottle * 0.045f + if (brakeActive) 0.07f else 0f) *
            (1.2f / spec.mass.coerceAtLeast(0.6f)).coerceIn(0.4f, 1.4f)
        val leanMult = when (spec) {
            VehicleType.MOTORCYCLE -> 0.34f
            VehicleType.TUK_TUK, VehicleType.TUK_TUK_BLUE -> 0.16f
            VehicleType.SEDAN, VehicleType.SEDAN_SPORT, VehicleType.HATCHBACK_SILVER -> 0.07f
            else -> 0.05f
        }
        val targetRoll = cleanSteer * (abs(speed) / spec.maxSpeed) * leanMult
        pitchTilt += (targetPitch - pitchTilt) * (dt * 8f).coerceAtMost(1f)
        rollTilt += (targetRoll - rollTilt) * (dt * 7.5f).coerceAtMost(1f)

        val wheelRot = v.wheelRotation + (speed * dt) / 0.35f
        val doorTarget = if (v.doorOpen) 1f else 0f
        val newDoorProg = v.doorOpenProgress + (doorTarget - v.doorOpenProgress) * (dt * 5.2f).coerceAtMost(1f)

        val updated = v.copy(
            x = newX,
            z = newZ,
            yaw = newYaw,
            speed = speed,
            steerAngle = newSteerAngle,
            pitchTilt = pitchTilt,
            rollTilt = rollTilt,
            wheelRotation = wheelRot,
            lightsOn = isNight,
            brakeActive = brakeActive,
            suspensionOffset = suspension,
            doorOpenProgress = if (abs(doorTarget - newDoorProg) < 0.01f) doorTarget else newDoorProg,
            damageLevel = damageLevel
        )

        return VehiclePhysicsResult(
            vehicle = updated,
            collided = collided,
            impactSpeed = if (collided) preImpactSpeed else 0f,
            blockedNarrowAlley = blockedAlley,
            blockedWater = blockedWater
        )
    }

    fun updateAiTraffic(v: VehicleEntity, playerX: Float, playerZ: Float, isNight: Boolean, dt: Float): VehicleEntity {
        return updateAiTrafficSmart(v, emptyList(), emptyList(), playerX, playerZ, isNight, dt)
    }

    /**
     * Smart lane-aware Egyptian traffic simulation:
     * - Maintains safe following gap behind other vehicles in the same lane (no pile-ups)
     * - Yields politely to crossing pedestrians and the player directly ahead
     * - Supports East-West ('X') streets and North-South ('Z') avenues including the Nile Bridge
     */
    fun updateAiTrafficSmart(
        v: VehicleEntity,
        allVehicles: List<VehicleEntity>,
        npcs: List<com.example.data.model.NpcEntity>,
        playerX: Float,
        playerZ: Float,
        isNight: Boolean,
        dt: Float
    ): VehicleEntity {
        val dir = if (v.trafficDirection >= 0f) 1f else -1f
        val halfLen = v.type.length * 0.5f

        val cruiseSpeed = when (v.type) {
            VehicleType.TUK_TUK, VehicleType.TUK_TUK_BLUE -> 5.6f
            VehicleType.BUS -> 6.4f
            VehicleType.TRUCK -> 5.6f
            VehicleType.MICROBUS, VehicleType.PASSENGER_VAN -> 7.4f
            VehicleType.MOTORCYCLE -> 9.0f
            VehicleType.SEDAN_SPORT -> 8.8f
            else -> 7.8f
        }

        // Check player ahead in our corridor
        val playerAlong = if (v.trafficRoadAxis == 'X') (playerX - v.x) * dir else (playerZ - v.z) * dir
        val playerLat = if (v.trafficRoadAxis == 'X') abs(playerZ - v.z) else abs(playerX - v.x)
        val stopForPlayer = playerAlong in 0.5f..(halfLen + 7.5f) && playerLat < (v.type.width * 0.6f + 1.8f)

        // Check crossing pedestrians / nearby NPCs stepping into our path
        val stopForPedestrian = npcs.any { npc ->
            if (npc.isSitting) return@any false
            val along = if (v.trafficRoadAxis == 'X') (npc.x - v.x) * dir else (npc.z - v.z) * dir
            val lat = if (v.trafficRoadAxis == 'X') abs(npc.z - v.z) else abs(npc.x - v.x)
            val marginLat = if (npc.crossesStreet) v.type.width * 0.6f + 2.6f else v.type.width * 0.5f + 1.1f
            along in 0.2f..(halfLen + 8.5f) && lat < marginLat
        }

        // Check lead vehicle in the same lane to maintain safe gap & match speed smoothly
        var leadSpeedCap = cruiseSpeed
        var brakingForLead = false
        for (other in allVehicles) {
            if (other.id == v.id) continue
            val along = if (v.trafficRoadAxis == 'X') (other.x - v.x) * dir else (other.z - v.z) * dir
            val lat = if (v.trafficRoadAxis == 'X') abs(other.z - v.z) else abs(other.x - v.x)
            if (along > 0f && lat < (v.type.width * 0.5f + other.type.width * 0.5f + 0.65f)) {
                val bumperGap = along - halfLen - other.type.length * 0.5f
                if (bumperGap < 4.5f) {
                    leadSpeedCap = 0f
                    brakingForLead = true
                    break
                } else if (bumperGap < 12.5f) {
                    val safeRatio = ((bumperGap - 4.5f) / 8.0f).coerceIn(0f, 1f)
                    val cap = (abs(other.speed) * 0.9f + cruiseSpeed * safeRatio * 0.35f).coerceAtMost(cruiseSpeed)
                    if (cap < leadSpeedCap) {
                        leadSpeedCap = cap
                        brakingForLead = true
                    }
                }
            }
        }

        val mustStop = stopForPlayer || stopForPedestrian
        val targetSpeed = if (mustStop) 0f else leadSpeedCap
        val brakeActive = mustStop || brakingForLead || (targetSpeed < v.speed - 0.6f)
        val responseRate = if (mustStop || brakingForLead) 6.5f else 2.8f
        val rawSpeed = v.speed + (targetSpeed - v.speed) * (dt * responseRate).coerceAtMost(1f)
        val speed = if (abs(rawSpeed) < 0.05f && targetSpeed == 0f) 0f else rawSpeed.coerceAtLeast(0f)

        var newX = v.x
        var newZ = v.z
        var yaw = v.yaw

        if (v.trafficRoadAxis == 'X') {
            newX += dir * speed * dt
            yaw = if (dir > 0f) -1.5708f else 1.5708f
            val (minLoop, maxLoop) = when (v.trafficLane) {
                6 -> -174f to -102f   // Haram Road Giza
                7 -> -64f to 64f      // Tanta Gharbia
                else -> -98f to 98f   // Cairo core / Shaabi / Corniche
            }
            if (newX > maxLoop) newX = minLoop
            if (newX < minLoop) newX = maxLoop
        } else {
            newZ += dir * speed * dt
            yaw = if (dir > 0f) 3.14159f else 0f
            val (minLoop, maxLoop) = when (v.trafficLane) {
                8, 9 -> -236f to -62f  // Nile Bridge <-> Delta Highway <-> Tanta
                else -> -58f to 58f    // East / West Cairo Boulevards
            }
            if (newZ > maxLoop) newZ = minLoop
            if (newZ < minLoop) newZ = maxLoop
        }

        val doorTarget = if (v.doorOpen) 1f else 0f
        val doorProg = v.doorOpenProgress + (doorTarget - v.doorOpenProgress) * (dt * 5f).coerceAtMost(1f)

        return v.copy(
            x = newX,
            z = newZ,
            yaw = yaw,
            speed = speed,
            wheelRotation = v.wheelRotation + (speed * dt) / 0.35f,
            lightsOn = isNight,
            brakeActive = brakeActive,
            doorOpenProgress = if (abs(doorTarget - doorProg) < 0.01f) doorTarget else doorProg
        )
    }
}
