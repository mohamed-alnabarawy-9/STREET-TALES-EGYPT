package com.example

import com.example.data.model.CalendarState
import com.example.data.model.CctvCamera
import com.example.data.model.CrimeType
import com.example.data.model.EvidenceSource
import com.example.data.model.NpcEntity
import com.example.data.model.NpcPersonality
import com.example.data.model.PlayerState
import com.example.data.model.ReportStatus
import com.example.data.model.WantedStatus
import com.example.data.model.WorldBuildingBox
import com.example.data.model.BuildingStyle
import com.example.engine.systems.NpcDialogueSystem
import com.example.engine.systems.PoliceInvestigationSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PoliceInvestigationSystemTest {

    private val daytime = CalendarState(hour = 13.0f, totalDaysElapsed = 2)
    private val player = PlayerState(x = 0f, z = 0f, cash = 1500, reputation = 40)

    private fun officer(x: Float, z: Float, yaw: Float) = NpcEntity(
        id = "pol_1", name = "الضابط خالد", roleTitle = "ضابط", age = 34, birthDayOfYear = 10,
        personality = NpcPersonality.CALM,
        homeX = x, homeZ = z, workX = x, workZ = z, x = x, z = z, targetX = x, targetZ = z,
        yaw = yaw, isPoliceOfficer = true
    )

    private fun civilian(
        id: String, name: String, x: Float, z: Float, yaw: Float,
        personality: NpcPersonality, friendship: Int = 20, trust: Int = 20
    ) = NpcEntity(
        id = id, name = name, roleTitle = "مواطن", age = 30, birthDayOfYear = 50,
        personality = personality,
        homeX = x, homeZ = z, workX = x, workZ = z, x = x, z = z, targetX = x, targetZ = z,
        yaw = yaw, friendship = friendship, trust = trust
    )

    // 1. Crime directly in front of police officer -> immediate pursuit & eyewitness report
    @Test
    fun scenario1_crimeSeenByPoliceOfficer_startsImmediatePursuit() {
        // Officer at (0, 8) facing -Z (yaw = 0) looks straight at (0, 0)
        val res = PoliceInvestigationSystem.evaluateCrime(
            crime = CrimeType.THEFT,
            crimeX = 0f, crimeZ = 0f,
            player = player,
            npcs = listOf(officer(0f, 8f, 0f)),
            calendar = daytime,
            cameras = emptyList(),
            buildings = emptyList()
        )
        assertEquals("pol_1", res.witnessedByPoliceId)
        assertEquals(WantedStatus.BEING_PURSUED, res.wantedStatus)
        assertEquals(1, res.newReports.size)
        assertEquals(EvidenceSource.POLICE_EYEWITNESS, res.newReports[0].source)
        assertEquals(ReportStatus.ACTIVE_WARRANT, res.newReports[0].status)
        assertTrue(res.repDelta < 0)
    }

    // 2. Crime in front of nearby civilian witness -> witness memory recorded & trade refusal on victim
    @Test
    fun scenario2_crimeInFrontOfCivilian_recordsWitnessMemoryAndVictimRefusesTrade() {
        val shopkeeper = civilian("civ_shop", "أبو محمد", 0f, 6f, 0f, NpcPersonality.RESERVED)
        val res = PoliceInvestigationSystem.evaluateCrime(
            crime = CrimeType.THEFT,
            crimeX = 0f, crimeZ = 0f,
            player = player,
            npcs = listOf(shopkeeper),
            calendar = daytime,
            targetNpcId = "civ_shop",
            cameras = emptyList(),
            buildings = emptyList()
        )
        assertTrue(res.witnessedByCivilians.contains("أبو محمد"))
        val updated = res.updatedNpcs.first()
        assertTrue(updated.memories.any { it.text.contains("سرقة") })
        assertTrue("Victim shopkeeper should refuse trade after theft", updated.refusesTrade)

        // Verify dialogue refuses service until player apologizes
        val refused = NpcDialogueSystem.handleOption(updated, "order_coffee", player, daytime)
        assertEquals(0, refused.cashDelta)
        val apologized = NpcDialogueSystem.handleOption(updated, "apologize", player, daytime)
        assertFalse(apologized.updatedNpc.refusesTrade)
    }

    // 3. Civilian witness reporting depends on personality & friendship
    @Test
    fun scenario3_civilianReporting_respectsPersonalityAndFriendship() {
        val grumpy = civilian("c1", "عم حسن", 0f, 6f, 0f, NpcPersonality.GRUMPY, friendship = 20)
        val bestFriend = civilian("c2", "يوسف", 0f, 6f, 0f, NpcPersonality.CHEERFUL, friendship = 85)

        val rGrumpy = PoliceInvestigationSystem.evaluateCrime(
            crime = CrimeType.VANDALISM, crimeX = 0f, crimeZ = 0f,
            player = player, npcs = listOf(grumpy), calendar = daytime,
            cameras = emptyList(), buildings = emptyList()
        )
        assertEquals(1, rGrumpy.newReports.size)
        assertEquals(EvidenceSource.CIVILIAN_WITNESS, rGrumpy.newReports[0].source)
        assertEquals(WantedStatus.WARRANT_ACTIVE, rGrumpy.wantedStatus)

        val rFriend = PoliceInvestigationSystem.evaluateCrime(
            crime = CrimeType.VANDALISM, crimeX = 0f, crimeZ = 0f,
            player = player, npcs = listOf(bestFriend), calendar = daytime,
            cameras = emptyList(), buildings = emptyList()
        )
        assertTrue("Close cheerful friend forgives minor vandalism", rFriend.newReports.isEmpty())
        assertEquals(WantedStatus.CLEAR, rFriend.wantedStatus)
    }

    // 4. Unseen crime (behind building / facing away / out of range) -> ZERO reports, ZERO rep drop
    @Test
    fun scenario4_unseenCrimeBehindBuildingOrBack_causesNoReportOrPenalty() {
        val wall = WorldBuildingBox("wall", x = 0f, z = 4f, width = 10f, depth = 2f, height = 8f, style = BuildingStyle.SHAABI_BRICK, collides = true)
        val copBlocked = officer(0f, 8f, 0f)
        val civTurnedAway = civilian("c3", "طارق", 5f, 0f, 0f, NpcPersonality.GRUMPY).copy(yaw = -1.57f) // faces +X, away from (0,0)

        val res = PoliceInvestigationSystem.evaluateCrime(
            crime = CrimeType.ASSAULT, crimeX = 0f, crimeZ = 0f,
            player = player, npcs = listOf(copBlocked, civTurnedAway), calendar = daytime,
            cameras = emptyList(), buildings = listOf(wall)
        )
        assertNull(res.witnessedByPoliceId)
        assertTrue(res.witnessedByCivilians.isEmpty())
        assertTrue(res.capturedByCameras.isEmpty())
        assertTrue(res.newReports.isEmpty())
        assertEquals(WantedStatus.CLEAR, res.wantedStatus)
        assertEquals(0, res.repDelta)
    }

    // 5. CCTV camera inside FOV + clear LOS -> delayed review identifies high-clarity player, dismisses blurry footage
    @Test
    fun scenario5_cctvFootage_reviewsAfterDelay_identifiesClearAndDismissesBlurry() {
        val closeCam = CctvCamera("cam_close", "كاميرا قريبة", x = 0f, y = 4.5f, z = 4f, yawRad = 0f, rangeMeters = 18f, fovCos = 0.5f)
        val farNightCam = CctvCamera("cam_far", "كاميرا بعيدة", x = 0f, y = 4.5f, z = 14f, yawRad = 0f, rangeMeters = 18f, fovCos = 0.5f)

        val clearEval = PoliceInvestigationSystem.evaluateCrime(
            crime = CrimeType.FRAUD, crimeX = 0f, crimeZ = 0f,
            player = player, npcs = emptyList(), calendar = daytime,
            cameras = listOf(closeCam), buildings = emptyList()
        )
        assertEquals(1, clearEval.newRecordings.size)
        assertEquals(WantedStatus.UNDER_INVESTIGATION, clearEval.wantedStatus)
        assertTrue("No warrant before review delay finishes", clearEval.newReports.isEmpty())

        // Advance time past review delay
        val (_, revReports, revWanted) = PoliceInvestigationSystem.tickCameraReviews(
            clearEval.newRecordings, clearEval.newReports, clearEval.wantedStatus,
            PoliceInvestigationSystem.CAMERA_REVIEW_SECONDS + 1f
        )
        assertEquals(1, revReports.size)
        assertEquals(EvidenceSource.CCTV_FOOTAGE, revReports[0].source)
        assertEquals(ReportStatus.ACTIVE_WARRANT, revReports[0].status)
        assertEquals(WantedStatus.WARRANT_ACTIVE, revWanted)

        // Blurry night footage far away should be DISMISSED
        val nightCal = CalendarState(hour = 23.0f, totalDaysElapsed = 2)
        val blurryEval = PoliceInvestigationSystem.evaluateCrime(
            crime = CrimeType.THEFT, crimeX = 0f, crimeZ = 0f,
            player = player, npcs = emptyList(), calendar = nightCal,
            cameras = listOf(farNightCam), buildings = emptyList()
        )
        assertEquals(1, blurryEval.newRecordings.size)
        assertTrue(blurryEval.newRecordings[0].playerClarity < PoliceInvestigationSystem.IDENTIFY_CLARITY_THRESHOLD)

        val (bRecs, bReports, bWanted) = PoliceInvestigationSystem.tickCameraReviews(
            blurryEval.newRecordings, blurryEval.newReports, blurryEval.wantedStatus,
            PoliceInvestigationSystem.CAMERA_REVIEW_SECONDS + 1f
        )
        assertTrue(bRecs[0].reviewed)
        assertFalse(bRecs[0].identifiedPlayer)
        assertEquals(ReportStatus.DISMISSED, bReports[0].status)
        assertEquals(WantedStatus.UNDER_INVESTIGATION, bWanted)
    }

    // 6. No camera + no witness + no evidence -> zero warrant, zero detention
    @Test
    fun scenario6_noEvidence_cannotResultInDetention() {
        val eval = PoliceInvestigationSystem.evaluateCrime(
            crime = CrimeType.THEFT, crimeX = -85f, crimeZ = 21f, // blind spot behind workshop
            player = player, npcs = emptyList(), calendar = daytime,
            cameras = listOf(CctvCamera("cam_e", "كاميرا شرقية", x = 20f, y = 4.6f, z = 49f, yawRad = 0f, rangeMeters = 15f, fovCos = 0.55f)),
            buildings = emptyList()
        )
        assertTrue(eval.newReports.isEmpty())
        assertTrue(eval.newRecordings.isEmpty())
        val det = PoliceInvestigationSystem.buildDetention(eval.newReports)
        assertFalse(det.isDetained)
    }

    // 7. Arrest builds fair DetentionState proportional to severity & active warrant count
    @Test
    fun scenario7_detentionSentence_scalesWithSeverityAndWarrantCount() {
        val light = PoliceInvestigationSystem.evaluateCrime(
            crime = CrimeType.VANDALISM, crimeX = 0f, crimeZ = 0f,
            player = player, npcs = listOf(officer(0f, 6f, 0f)), calendar = daytime,
            cameras = emptyList(), buildings = emptyList(), idSeed = 100L
        )
        val detLight = PoliceInvestigationSystem.buildDetention(light.newReports)
        assertTrue(detLight.isDetained)
        assertEquals(CrimeType.VANDALISM, detLight.crimeType)

        val heavy = PoliceInvestigationSystem.evaluateCrime(
            crime = CrimeType.ASSAULT, crimeX = 0f, crimeZ = 0f,
            player = player, npcs = listOf(officer(0f, 6f, 0f)), calendar = daytime,
            existingReports = light.newReports, cameras = emptyList(), buildings = emptyList(), idSeed = 200L
        )
        val detHeavy = PoliceInvestigationSystem.buildDetention(heavy.newReports)
        assertTrue(detHeavy.isDetained)
        assertEquals(CrimeType.ASSAULT, detHeavy.crimeType)
        assertTrue("Multiple warrants & higher severity must extend sentence", detHeavy.totalSeconds > detLight.totalSeconds)
        assertTrue("Fine must scale with severity & warrant count", detHeavy.fineAmount > detLight.fineAmount)
        assertNotNull(detHeavy.evidenceSummary)
    }
}
