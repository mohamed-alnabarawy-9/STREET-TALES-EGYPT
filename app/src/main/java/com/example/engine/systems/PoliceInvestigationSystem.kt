package com.example.engine.systems

import com.example.data.model.CalendarState
import com.example.data.model.CctvCamera
import com.example.data.model.CctvRecording
import com.example.data.model.CrimeType
import com.example.data.model.DetentionState
import com.example.data.model.EvidenceSource
import com.example.data.model.MemoryEntry
import com.example.data.model.NpcEntity
import com.example.data.model.NpcPersonality
import com.example.data.model.PlayerState
import com.example.data.model.PoliceReport
import com.example.data.model.ReportStatus
import com.example.data.model.WantedStatus
import com.example.data.model.WorldBuildingBox
import com.example.engine.world.EgyptianWorldData
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class CrimeEvaluationResult(
    val updatedNpcs: List<NpcEntity>,
    val newReports: List<PoliceReport>,
    val newRecordings: List<CctvRecording>,
    val witnessedByPoliceId: String?,
    val witnessedByCivilians: List<String>,
    val capturedByCameras: List<String>,
    val wantedStatus: WantedStatus,
    val repDelta: Int,
    val feedbackMessage: String
)

/**
 * Grounded Police, Witness, CCTV Evidence, Investigation, Pursuit & Detention System.
 * Strictly zero magic awareness: actions are ONLY detected when:
 *   1) A Police Officer has direct LOS + FOV (+ distance/lighting check) -> immediate pursuit & arrest.
 *   2) A Civilian Witness has direct LOS + FOV -> reacts by personality & relationship (may report).
 *   3) A CCTV Camera covers the spot with clear LOS -> logs footage; reviewed after delay to identify player.
 * If none apply, NO report, NO warrant, NO reputation loss occurs!
 */
object PoliceInvestigationSystem {

    const val OFFICER_SIGHT_RANGE = 22f
    const val CIVILIAN_SIGHT_RANGE = 16f
    const val ARREST_DISTANCE = 3.2f
    const val OFFICER_FOV_COS = 0.25f   // ~150 deg front vision
    const val CIVILIAN_FOV_COS = 0.30f  // ~145 deg front vision
    const val CAMERA_REVIEW_SECONDS = 12f
    const val IDENTIFY_CLARITY_THRESHOLD = 0.55f

    /** Ray-AABB line-of-sight check: returns false if ANY colliding building blocks sight between A and B. */
    fun hasLineOfSight(
        ax: Float, az: Float,
        bx: Float, bz: Float,
        buildings: List<WorldBuildingBox> = EgyptianWorldData.buildings
    ): Boolean {
        val dx = bx - ax
        val dz = bz - az
        val dist = hypot(dx, dz)
        if (dist < 0.2f) return true

        val steps = (dist / 1.2f).toInt().coerceIn(2, 32)
        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            val sx = ax + dx * t
            val sz = az + dz * t
            for (b in buildings) {
                if (!b.collides) continue
                if (abs(sx - b.x) < b.width * 0.5f && abs(sz - b.z) < b.depth * 0.5f) {
                    return false
                }
            }
        }
        return true
    }

    /** Forward vector matches world renderer convention: yaw = 0 faces -Z */
    fun isInFieldOfView(
        observerX: Float, observerZ: Float, observerYaw: Float,
        targetX: Float, targetZ: Float,
        maxRange: Float, fovCos: Float
    ): Boolean {
        val dx = targetX - observerX
        val dz = targetZ - observerZ
        val dist = hypot(dx, dz)
        if (dist > maxRange) return false
        if (dist < 1.2f) return true // right next to observer!

        val nx = dx / dist
        val nz = dz / dist
        val fwdX = -sin(observerYaw)
        val fwdZ = -cos(observerYaw)
        val dot = nx * fwdX + nz * fwdZ
        return dot >= fovCos
    }

    /** Personality + relationship determines whether a civilian reports a witnessed crime to police. */
    fun willCivilianReport(npc: NpcEntity, crime: CrimeType): Boolean {
        if (npc.isPoliceOfficer) return true
        // Close friends forgive minor infractions
        if (npc.friendship >= 75 && crime.severity <= 1) return false
        return when (npc.personality) {
            NpcPersonality.GRUMPY, NpcPersonality.RESERVED -> true
            NpcPersonality.CALM, NpcPersonality.SOCIAL -> crime.severity >= 2 || npc.trust < 40
            NpcPersonality.SHY -> crime.severity >= 2
            NpcPersonality.BUSY -> crime.severity >= 3
            NpcPersonality.CHEERFUL -> crime.severity >= 2 && npc.friendship < 60
        }
    }

    fun evaluateCrime(
        crime: CrimeType,
        crimeX: Float,
        crimeZ: Float,
        player: PlayerState,
        npcs: List<NpcEntity>,
        calendar: CalendarState,
        targetNpcId: String? = null,
        existingReports: List<PoliceReport> = emptyList(),
        existingRecordings: List<CctvRecording> = emptyList(),
        cameras: List<CctvCamera> = EgyptianWorldData.cctvCameras,
        buildings: List<WorldBuildingBox> = EgyptianWorldData.buildings,
        currentWanted: WantedStatus = WantedStatus.CLEAR,
        idSeed: Long = System.currentTimeMillis()
    ): CrimeEvaluationResult {
        val visMult = if (calendar.isNight) 0.72f else 1.0f
        var policeWitnessId: String? = null
        val civilianWitnesses = mutableListOf<String>()
        val newReports = mutableListOf<PoliceReport>()
        val newRecordings = mutableListOf<CctvRecording>()
        val cameraHits = mutableListOf<String>()

        val updatedNpcs = npcs.map { npc ->
            val maxDist = (if (npc.isPoliceOfficer) OFFICER_SIGHT_RANGE else CIVILIAN_SIGHT_RANGE) * visMult
            val fov = if (npc.isPoliceOfficer) OFFICER_FOV_COS else CIVILIAN_FOV_COS
            val canSee = isInFieldOfView(npc.x, npc.z, npc.yaw, crimeX, crimeZ, maxDist, fov) &&
                hasLineOfSight(npc.x, npc.z, crimeX, crimeZ, buildings)

            val isVictim = npc.id == targetNpcId

            if (!canSee && !isVictim) return@map npc

            val memText = if (isVictim) "تعرّض لـ ${crime.arabicName}" else "شاهد ${crime.arabicName} في الشارع"
            var nextNpc = npc.copy(
                friendship = (npc.friendship - crime.repPenalty).coerceAtLeast(0),
                trust = (npc.trust - crime.repPenalty - 4).coerceAtLeast(0),
                respect = (npc.respect - crime.repPenalty / 2).coerceAtLeast(0),
                mood = if (npc.isPoliceOfficer) "حازم" else "مصدوم وغاضب",
                refusesTrade = npc.refusesTrade || (isVictim && crime.severity >= 2),
                memories = (npc.memories + MemoryEntry(calendar.totalDaysElapsed, memText, -2)).takeLast(12),
                bubbleTimer = 5.0f
            )

            if (npc.isPoliceOfficer && policeWitnessId == null) {
                policeWitnessId = npc.id
                nextNpc = nextNpc.copy(lastGreetingBubble = "قف مكانك! شوفتك بعيني!")
                newReports += PoliceReport(
                    id = "rep_pol_${idSeed}_${npc.id}",
                    crimeType = crime,
                    summary = "${npc.name} شاهد الواقعة بنفسه (${crime.arabicName}) وبدأ المطاردة فورًا.",
                    reporterId = npc.id,
                    reporterName = npc.name,
                    targetNpcId = targetNpcId,
                    x = crimeX, z = crimeZ,
                    dayStamp = calendar.totalDaysElapsed,
                    timeLabel = calendar.formattedTime,
                    source = EvidenceSource.POLICE_EYEWITNESS,
                    identifiedPlayer = true,
                    status = ReportStatus.ACTIVE_WARRANT
                )
            } else if (!npc.isPoliceOfficer) {
                civilianWitnesses += npc.name
                val reports = willCivilianReport(npc, crime)
                nextNpc = nextNpc.copy(
                    lastGreetingBubble = if (reports) "يا بوليس! هبلّغ عنك!" else "إيه اللي عملته ده؟ عيب!"
                )
                if (reports) {
                    val identified = hypot(npc.x - crimeX, npc.z - crimeZ) < (14f * visMult)
                    newReports += PoliceReport(
                        id = "rep_civ_${idSeed}_${npc.id}",
                        crimeType = crime,
                        summary = if (identified)
                            "أبلغ ${npc.name} الشرطة ووصف ملامحك في واقعة ${crime.arabicName}."
                        else
                            "أبلغ ${npc.name} عن ${crime.arabicName} دون تحديد الهوية بوضوح.",
                        reporterId = npc.id,
                        reporterName = npc.name,
                        targetNpcId = targetNpcId,
                        x = crimeX, z = crimeZ,
                        dayStamp = calendar.totalDaysElapsed,
                        timeLabel = calendar.formattedTime,
                        source = EvidenceSource.CIVILIAN_WITNESS,
                        identifiedPlayer = identified,
                        status = if (identified) ReportStatus.ACTIVE_WARRANT else ReportStatus.PENDING_REVIEW
                    )
                }
            }
            nextNpc
        }

        // Check real directional CCTV cameras with building line-of-sight!
        for (cam in cameras) {
            val dist = hypot(crimeX - cam.x, crimeZ - cam.z)
            if (isInFieldOfView(cam.x, cam.z, cam.yawRad, crimeX, crimeZ, cam.rangeMeters, cam.fovCos) &&
                hasLineOfSight(cam.x, cam.z, crimeX, crimeZ, buildings)
            ) {
                val distClarity = (1f - (dist / (cam.rangeMeters * 1.15f))).coerceIn(0.25f, 1f)
                val lightClarity = if (calendar.isNight) 0.72f else 1.0f
                val clarity = (distClarity * lightClarity).coerceIn(0.1f, 1f)
                cameraHits += cam.label
                newRecordings += CctvRecording(
                    id = "cctv_${idSeed}_${cam.id}",
                    cameraId = cam.id,
                    cameraLabel = cam.label,
                    crimeType = crime,
                    targetNpcId = targetNpcId,
                    x = crimeX, z = crimeZ,
                    dayStamp = calendar.totalDaysElapsed,
                    timeLabel = calendar.formattedTime,
                    playerClarity = clarity,
                    reviewCountdownSec = CAMERA_REVIEW_SECONDS,
                    reviewed = false,
                    identifiedPlayer = false
                )
            }
        }

        val identifiedNow = newReports.any { it.identifiedPlayer }
        val nextWanted = when {
            policeWitnessId != null -> WantedStatus.BEING_PURSUED
            identifiedNow -> WantedStatus.WARRANT_ACTIVE
            newRecordings.isNotEmpty() || newReports.isNotEmpty() ->
                if (currentWanted == WantedStatus.CLEAR) WantedStatus.UNDER_INVESTIGATION else currentWanted
            else -> currentWanted // Unseen & unrecorded! NO magic escalation!
        }

        // Reputation only drops when actually seen or identified by evidence!
        val repDelta = when {
            policeWitnessId != null || identifiedNow -> -crime.repPenalty
            civilianWitnesses.isNotEmpty() -> -(crime.repPenalty / 2)
            else -> 0
        }

        val feedback = when {
            policeWitnessId != null -> "شاهدك شرطي مباشرة! «قف مكانك!» — بدأت المطاردة"
            identifiedNow -> "شاهد عيان أبلغ الشرطة وحدّد هويتك — صدرت مذكرة ضبط"
            cameraHits.isNotEmpty() -> "لم يرك أحد، لكن هناك كاميرا مراقبة قد تكشف الواقعة لاحقًا"
            civilianWitnesses.isNotEmpty() -> "رآك أحد المارة لكنه لم يُقدّم بلاغًا رسميًا بعد"
            else -> "لم يشاهدك أحد ولا توجد كاميرا تغطي هذا المكان — لا يوجد دليل أو بلاغ"
        }

        return CrimeEvaluationResult(
            updatedNpcs = updatedNpcs,
            newReports = existingReports + newReports,
            newRecordings = existingRecordings + newRecordings,
            witnessedByPoliceId = policeWitnessId,
            witnessedByCivilians = civilianWitnesses,
            capturedByCameras = cameraHits,
            wantedStatus = nextWanted,
            repDelta = repDelta,
            feedbackMessage = feedback
        )
    }

    /** Advances CCTV tape reviews; only clear footage generates a warrant identifying the player. */
    fun tickCameraReviews(
        recordings: List<CctvRecording>,
        reports: List<PoliceReport>,
        currentWanted: WantedStatus,
        dt: Float
    ): Triple<List<CctvRecording>, List<PoliceReport>, WantedStatus> {
        if (recordings.none { !it.reviewed }) return Triple(recordings, reports, currentWanted)
        var outReports = reports
        var outWanted = currentWanted
        val outRecs = recordings.map { rec ->
            if (rec.reviewed) return@map rec
            val rem = rec.reviewCountdownSec - dt
            if (rem > 0f) return@map rec.copy(reviewCountdownSec = rem)

            val identified = rec.playerClarity >= IDENTIFY_CLARITY_THRESHOLD
            if (identified) {
                outReports = outReports + PoliceReport(
                    id = "rep_cctv_${rec.id}",
                    crimeType = rec.crimeType,
                    summary = "أظهر تسجيل ${rec.cameraLabel} (وضوح ${(rec.playerClarity * 100).toInt()}%) هويتك في واقعة ${rec.crimeType.arabicName}.",
                    reporterId = null,
                    reporterName = "مراجعة كاميرات الشرطة",
                    targetNpcId = rec.targetNpcId,
                    x = rec.x, z = rec.z,
                    dayStamp = rec.dayStamp,
                    timeLabel = rec.timeLabel,
                    source = EvidenceSource.CCTV_FOOTAGE,
                    identifiedPlayer = true,
                    status = ReportStatus.ACTIVE_WARRANT
                )
                if (outWanted != WantedStatus.BEING_PURSUED) outWanted = WantedStatus.WARRANT_ACTIVE
            } else {
                outReports = outReports + PoliceReport(
                    id = "rep_cctv_unclear_${rec.id}",
                    crimeType = rec.crimeType,
                    summary = "تسجيل ${rec.cameraLabel} غير واضح (${(rec.playerClarity * 100).toInt()}%) — لم يمكن تحديد الفاعل.",
                    reporterId = null,
                    reporterName = "مراجعة كاميرات الشرطة",
                    x = rec.x, z = rec.z,
                    dayStamp = rec.dayStamp,
                    timeLabel = rec.timeLabel,
                    source = EvidenceSource.CCTV_FOOTAGE,
                    identifiedPlayer = false,
                    status = ReportStatus.DISMISSED
                )
            }
            rec.copy(reviewCountdownSec = 0f, reviewed = true, identifiedPlayer = identified)
        }
        return Triple(outRecs, outReports, outWanted)
    }

    /** Builds a fair, evidence-grounded DetentionState from active warrants/reports. */
    fun buildDetention(activeReports: List<PoliceReport>): DetentionState {
        val primary = activeReports
            .filter { it.status == ReportStatus.ACTIVE_WARRANT && it.identifiedPlayer }
            .maxByOrNull { it.crimeType.severity }
            ?: return DetentionState(isDetained = false)

        val totalSec = primary.crimeType.baseSentenceSec + (activeReports.count { it.status == ReportStatus.ACTIVE_WARRANT } - 1).coerceAtLeast(0) * 10f
        val fine = primary.crimeType.fineEgp + (activeReports.count { it.status == ReportStatus.ACTIVE_WARRANT } - 1).coerceAtLeast(0) * 150
        return DetentionState(
            isDetained = true,
            reason = primary.crimeType.arabicName,
            crimeType = primary.crimeType,
            evidenceSummary = "${primary.source.arabicLabel}: ${primary.summary}",
            remainingSeconds = totalSec,
            totalSeconds = totalSec,
            fineAmount = fine,
            reportId = primary.id
        )
    }
}
