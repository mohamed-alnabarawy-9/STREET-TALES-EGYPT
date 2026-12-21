package com.example.engine.systems

import com.example.data.model.VehicleEntity
import com.example.data.model.VehicleType
import com.example.engine.world.EgyptianWorldData
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object VehiclePhysicsSystem {

    fun updatePlayerVehicle(
        v: VehicleEntity,
        throttle: Float,    // -1..1 (gas positive, reverse negative)
        steerInput: Float,  // -1 left, +1 right
        handbrake: Boolean,
        isNight: Boolean,
        dt: Float
    ): Pair<VehicleEntity, Boolean> {
        val spec = v.type
        var speed = v.speed
        var pitchTilt = v.pitchTilt
        var rollTilt = v.rollTilt
        var suspension = v.suspensionOffset

        val accelFactor = if (throttle >= 0f) spec.acceleration else spec.brakePower * 0.72f
        val targetAccel = throttle * accelFactor

        val brakeActive = handbrake || (throttle < -0.1f && speed > 0.8f)

        if (handbrake) {
            val decel = spec.brakePower * 1.45f * dt
            speed = if (abs(speed) <= decel) 0f else speed - kotlin.math.sign(speed) * decel
        } else if (abs(throttle) > 0.05f) {
            speed += targetAccel * dt
        } else {
            // Natural rolling friction + aerodynamic drag scaled by mass
            val drag = (1.6f + abs(speed) * 0.09f) * (1.1f / spec.mass.coerceAtLeast(0.4f)).coerceIn(0.65f, 1.5f)
            val decel = drag * dt
            speed = if (abs(speed) <= decel) 0f else speed - kotlin.math.sign(speed) * decel
        }

        val maxReverse = -spec.maxSpeed * 0.35f
        speed = speed.coerceIn(maxReverse, spec.maxSpeed)

        // Steering scales realistically with speed and vehicle turnRate (Tuk-Tuk is super nimble!)
        val speedFactor = (abs(speed) / 3.5f).coerceIn(0f, 1f) * (1f - (abs(speed) / (spec.maxSpeed * 1.7f)).coerceIn(0f, 0.45f))
        val dirSign = if (speed >= -0.05f) 1f else -1f
        val yawDelta = -steerInput * spec.turnRate * speedFactor * dirSign * dt
        val newYaw = v.yaw + yawDelta

        // Forward direction: yaw=0 faces -Z
        val forwardX = -sin(newYaw)
        val forwardZ = -cos(newYaw)

        var newX = v.x + forwardX * speed * dt
        var newZ = v.z + forwardZ * speed * dt

        // World boundary & building collision
        val radius = (spec.width * 0.55f).coerceAtLeast(0.9f)
        var collided = false

        val clampedX = newX.coerceIn(EgyptianWorldData.WORLD_MIN_X + radius, EgyptianWorldData.WORLD_MAX_X - radius)
        val clampedZ = newZ.coerceIn(EgyptianWorldData.WORLD_MIN_Z + radius, EgyptianWorldData.WORLD_MAX_Z - radius)
        if (clampedX != newX || clampedZ != newZ) {
            newX = clampedX
            newZ = clampedZ
            speed *= -0.2f
            collided = true
        }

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

        // Speed bump suspension bounce!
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

        // Dynamic body pitch (dive on brake / squat on accel) & roll (lean on turns; strong on motorcycle & tuk-tuk!)
        val targetPitch = (-throttle * 0.045f + if (brakeActive) 0.07f else 0f) * (1.2f / spec.mass.coerceAtLeast(0.6f)).coerceIn(0.4f, 1.4f)
        val leanMult = when (spec) {
            VehicleType.MOTORCYCLE -> 0.34f
            VehicleType.TUK_TUK -> 0.16f
            VehicleType.SEDAN -> 0.07f
            else -> 0.05f
        }
        val targetRoll = steerInput * (abs(speed) / spec.maxSpeed) * leanMult
        pitchTilt += (targetPitch - pitchTilt) * (dt * 8f).coerceAtMost(1f)
        rollTilt += (targetRoll - rollTilt) * (dt * 7.5f).coerceAtMost(1f)

        val steerAngle = steerInput * 0.48f
        val wheelRot = v.wheelRotation + (speed * dt) / 0.35f

        return v.copy(
            x = newX,
            z = newZ,
            yaw = newYaw,
            speed = speed,
            steerAngle = steerAngle,
            pitchTilt = pitchTilt,
            rollTilt = rollTilt,
            wheelRotation = wheelRot,
            lightsOn = isNight,
            brakeActive = brakeActive,
            suspensionOffset = suspension
        ) to collided
    }

    fun updateAiTraffic(v: VehicleEntity, playerX: Float, playerZ: Float, isNight: Boolean, dt: Float): VehicleEntity {
        val distToPlayer = kotlin.math.hypot(playerX - v.x, playerZ - v.z)
        val stopForPlayer = distToPlayer < 7.5f
        val targetSpeed = if (stopForPlayer) 0f else when (v.type) {
            VehicleType.TUK_TUK -> 5.8f
            VehicleType.BUS -> 6.5f
            else -> 8.2f
        }
        val speed = v.speed + (targetSpeed - v.speed) * (dt * 3f).coerceAtMost(1f)

        var newX = v.x
        var newZ = v.z
        var yaw = v.yaw

        if (v.trafficRoadAxis == 'X') {
            newX += v.trafficDirection * speed * dt
            yaw = if (v.trafficDirection > 0f) -1.5708f else 1.5708f
            if (newX > 98f) newX = -98f
            if (newX < -98f) newX = 98f
        } else {
            newZ += v.trafficDirection * speed * dt
            yaw = if (v.trafficDirection > 0f) 3.14159f else 0f
            if (newZ > 58f) newZ = -58f
            if (newZ < -58f) newZ = 58f
        }

        return v.copy(
            x = newX,
            z = newZ,
            yaw = yaw,
            speed = speed,
            wheelRotation = v.wheelRotation + (speed * dt) / 0.35f,
            lightsOn = isNight,
            brakeActive = stopForPlayer
        )
    }
}
