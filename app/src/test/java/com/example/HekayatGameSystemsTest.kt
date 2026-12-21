package com.example

import com.example.data.local.GameSaveRepository
import com.example.data.model.CalendarState
import com.example.data.model.PlayerState
import com.example.data.model.SeasonEvent
import com.example.data.model.VehicleEntity
import com.example.data.model.VehicleType
import com.example.engine.systems.NpcDialogueSystem
import com.example.engine.systems.TimeCalendarSystem
import com.example.engine.systems.VehiclePhysicsSystem
import com.example.engine.world.EgyptianWorldData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class HekayatGameSystemsTest {

    @Test
    fun vehiclePhysics_distinguishesTypesProperly() {
        val moto = VehicleEntity("m", VehicleType.MOTORCYCLE, 0f, 38f, 0f, speed = 5f, colorHex = 0)
        val bus = VehicleEntity("b", VehicleType.BUS, 0f, 38f, 0f, speed = 5f, colorHex = 0)

        val (motoAfter, _) = VehiclePhysicsSystem.updatePlayerVehicle(moto, 1f, 1f, false, false, 0.5f)
        val (busAfter, _) = VehiclePhysicsSystem.updatePlayerVehicle(bus, 1f, 1f, false, false, 0.5f)

        assertTrue("Motorcycle should accelerate faster than City Bus", motoAfter.speed > busAfter.speed)
        assertTrue("Motorcycle should turn sharper than City Bus", abs(motoAfter.yaw) > abs(busAfter.yaw))
    }

    @Test
    fun vehiclePhysics_tukTukTurnsSharperThanSedan() {
        val tuk = VehicleEntity("t", VehicleType.TUK_TUK, 0f, 40f, 0f, speed = 4f, colorHex = 0)
        val sed = VehicleEntity("s", VehicleType.SEDAN, 0f, 40f, 0f, speed = 4f, colorHex = 0)

        val (tukAfter, _) = VehiclePhysicsSystem.updatePlayerVehicle(tuk, 0.5f, 1f, false, false, 0.4f)
        val (sedAfter, _) = VehiclePhysicsSystem.updatePlayerVehicle(sed, 0.5f, 1f, false, false, 0.4f)

        assertTrue("Tuk-Tuk must turn tighter than Sedan", abs(tukAfter.yaw) > abs(sedAfter.yaw))
    }

    @Test
    fun timeCalendar_advancesDayAndDetectsRamadan() {
        val cal = CalendarState(day = 14, month = 3, year = 2026, dayOfWeekIndex = 5, hour = 23.9f, totalDaysElapsed = 1)
        assertEquals(SeasonEvent.RAMADAN, cal.currentEvent)
        assertTrue(cal.isNight)

        val (next, changed) = TimeCalendarSystem.advance(cal, 10f)
        assertTrue("Day should roll over past midnight", changed)
        assertEquals(15, next.day)
        assertEquals(2, next.totalDaysElapsed)
    }

    @Test
    fun npcMemory_remembersCoffeeOrderAtCafe() {
        val sayed = EgyptianWorldData.initialNpcs().first { it.id == "npc_sayed" }
        val player = PlayerState(cash = 500, fatigue = 50f)
        val cal = CalendarState()

        val result = NpcDialogueSystem.handleOption(sayed, "order_coffee", player, cal)
        assertEquals(-25, result.cashDelta)
        assertTrue(result.fatigueDelta < 0f)
        assertTrue(result.updatedNpc.memories.any { it.text.contains("قهوة") })

        val nextGreeting = NpcDialogueSystem.openGreeting(result.updatedNpc, player, cal)
        assertTrue("عم سيد should recall the coffee order", nextGreeting.npcMessage.contains("قهوتك"))
    }

    @Test
    fun worldSpawn_isOutsideAllBuildings() {
        val px = -2f
        val pz = 29f
        for (b in EgyptianWorldData.buildings) {
            if (!b.collides) continue
            val insideX = abs(px - b.x) < b.width * 0.5f
            val insideZ = abs(pz - b.z) < b.depth * 0.5f
            assertFalse("Player spawn overlaps building ${b.id}", insideX && insideZ)
        }
    }

    @Test
    fun memorySerialization_roundTripsProperly() {
        val parsed = GameSaveRepository.parseMemories("1::2::طلب قهوة مضبوطة||3::-1::نقاش حاد")
        assertEquals(2, parsed.size)
        assertEquals("طلب قهوة مضبوطة", parsed[0].text)
        assertEquals(-1, parsed[1].sentiment)
    }
}
