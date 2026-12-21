package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.GameSaveRepository
import com.example.data.local.HekayatDatabase
import com.example.data.model.CalendarState
import com.example.data.model.CctvRecording
import com.example.data.model.CrimeType
import com.example.data.model.DetentionState
import com.example.data.model.EvidenceSource
import com.example.data.model.FurnitureType
import com.example.data.model.GameSettings
import com.example.data.model.PlayerState
import com.example.data.model.PoliceReport
import com.example.data.model.ReportStatus
import com.example.data.model.WantedStatus
import com.example.engine.world.EgyptianWorldData
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Scenario 8: Verify real Room v2 database persistence preserves detention state,
 * remaining sentence, police reports, CCTV recordings, wanted status, and NPC refusesTrade.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PolicePersistenceRobolectricTest {

    private lateinit var db: HekayatDatabase
    private lateinit var repo: GameSaveRepository

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, HekayatDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = GameSaveRepository(db.saveDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun scenario8_roomPersistence_preservesDetentionReportsCctvAndRefusesTrade() = runBlocking {
        val player = PlayerState(
            x = EgyptianWorldData.POLICE_STATION_X,
            z = EgyptianWorldData.POLICE_STATION_Z,
            cash = 900,
            reputation = 12
        )
        val cal = CalendarState(day = 15, month = 3, year = 2026, hour = 19.5f, totalDaysElapsed = 2)
        val npcs = EgyptianWorldData.initialNpcs().map {
            if (it.id == "npc_abu_mohamed") it.copy(refusesTrade = true, trust = 5) else it
        }
        val report = PoliceReport(
            id = "rep_test_1",
            crimeType = CrimeType.THEFT,
            summary = "تسجيل كاميرا أظهر الواقعة",
            reporterId = null,
            reporterName = "مراجعة كاميرات الشرطة",
            targetNpcId = "npc_abu_mohamed",
            x = 20f, z = 44f, dayStamp = 2, timeLabel = "19:20",
            source = EvidenceSource.CCTV_FOOTAGE,
            identifiedPlayer = true,
            status = ReportStatus.ACTIVE_WARRANT
        )
        val recording = CctvRecording(
            id = "cctv_test_1",
            cameraId = "cam_grocery",
            cameraLabel = "كاميرا بقالة أبو محمد",
            crimeType = CrimeType.THEFT,
            targetNpcId = "npc_abu_mohamed",
            x = 20f, z = 44f, dayStamp = 2, timeLabel = "19:20",
            playerClarity = 0.84f,
            reviewCountdownSec = 0f,
            reviewed = true,
            identifiedPlayer = true
        )
        val detention = DetentionState(
            isDetained = true,
            reason = CrimeType.THEFT.arabicName,
            crimeType = CrimeType.THEFT,
            evidenceSummary = "تسجيل كاميرا مراقبة: واضح 84%",
            remainingSeconds = 19.5f,
            totalSeconds = 28f,
            fineAmount = 450,
            reportId = "rep_test_1"
        )

        repo.saveFullState(
            player = player,
            calendar = cal,
            npcs = npcs,
            properties = EgyptianWorldData.initialProperties(),
            ownedFurniture = setOf(FurnitureType.ORIENTAL_RUG),
            messages = emptyList(),
            settings = GameSettings(),
            policeReports = listOf(report),
            cctvRecordings = listOf(recording),
            detention = detention,
            wantedStatus = WantedStatus.WARRANT_ACTIVE
        )

        val snap = repo.loadSnapshot()
        assertNotNull("Loaded snapshot must not be null", snap)
        snap!!
        assertTrue("Detention must survive save/reload", snap.detention.isDetained)
        assertEquals(19.5f, snap.detention.remainingSeconds, 0.01f)
        assertEquals(450, snap.detention.fineAmount)
        assertEquals(CrimeType.THEFT, snap.detention.crimeType)
        assertEquals(WantedStatus.WARRANT_ACTIVE, snap.wantedStatus)
        assertEquals(1, snap.policeReports.size)
        assertEquals(ReportStatus.ACTIVE_WARRANT, snap.policeReports[0].status)
        assertEquals(1, snap.cctvRecordings.size)
        assertTrue(snap.cctvRecordings[0].identifiedPlayer)
        assertTrue(
            "Shopkeeper refusesTrade flag must persist",
            snap.npcOverrides["npc_abu_mohamed"]?.refusesTrade == true
        )
    }
}
