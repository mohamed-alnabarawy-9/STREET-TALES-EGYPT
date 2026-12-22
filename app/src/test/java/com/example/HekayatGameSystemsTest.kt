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

    @Test
    fun defaultCalendar_startsOnFridayJan1_2027AndComputes2027Ramadan() {
        val start = CalendarState()
        assertEquals(1, start.day)
        assertEquals(1, start.month)
        assertEquals(2027, start.year)
        assertEquals("الجمعة", start.weekdayName)
        assertEquals(SeasonEvent.NEW_YEAR, start.currentEvent)

        val jan20 = CalendarState(day = 20, month = 1, year = 2027, dayOfWeekIndex = 3)
        assertEquals(SeasonEvent.NONE, jan20.currentEvent)

        val ramadan2027 = CalendarState(day = 8, month = 2, year = 2027, dayOfWeekIndex = 1)
        assertEquals(SeasonEvent.RAMADAN, ramadan2027.currentEvent)
        assertTrue(ramadan2027.currentEvent.isRamadan)

        val eid2027 = CalendarState(day = 10, month = 3, year = 2027, dayOfWeekIndex = 3)
        assertEquals(SeasonEvent.EID_FITR, eid2027.currentEvent)
        assertTrue(eid2027.currentEvent.isEid)
    }

    @Test
    fun worldVehicles_includeAll11DistinctTypesWithExplicitOwnership() {
        val vehicles = EgyptianWorldData.initialVehicles()
        val presentTypes = vehicles.map { it.type }.toSet()
        for (type in VehicleType.values()) {
            assertTrue("Missing vehicle type in world: ${type.name}", type in presentTypes)
        }
        assertEquals(11, VehicleType.values().size)

        val starter = vehicles.first { it.id == "veh_tuktuk_1" }
        assertTrue("Starter tuk-tuk must be owned by player", starter.isPlayerOwned)

        val unowned = vehicles.filter { !it.isPlayerOwned && !it.isAiTraffic }
        assertTrue("There should be unowned vehicles in the world", unowned.isNotEmpty())
        assertTrue("All non-AI unowned vehicles must declare an owner name", unowned.all { it.ownerName.isNotBlank() })
    }

    @Test
    fun vehiclePhysics_zeroSteeringProducesZeroDrift() {
        val sedan = VehicleEntity("s_zero", VehicleType.SEDAN, 0f, 0f, 1.57f, speed = 12f, colorHex = 0)
        val res = VehiclePhysicsSystem.updatePlayerVehicleDetailed(sedan, 0.5f, 0f, false, false, 0.4f)
        assertEquals("Yaw must not drift when steering is centered", sedan.yaw, res.vehicle.yaw, 0.0001f)
        assertEquals("Steer angle must remain zero inside deadzone", 0f, res.vehicle.steerAngle, 0.0001f)

        val resTiny = VehiclePhysicsSystem.updatePlayerVehicleDetailed(sedan, 0.5f, 0.015f, false, false, 0.4f)
        assertEquals("Yaw must not drift inside deadzone", sedan.yaw, resTiny.vehicle.yaw, 0.0001f)
    }

    @Test
    fun narrowAlley_blocksWideVehicleAndAllowsMotorcycle() {
        val alley = EgyptianWorldData.narrowAlleys.first()
        val midX = (alley.x1 + alley.x2) * 0.5f
        val startZ = alley.z1 - 0.5f

        val sedan = VehicleEntity("s_alley", VehicleType.SEDAN, midX, startZ, 3.14159f, speed = 8f, colorHex = 0)
        val moto = VehicleEntity("m_alley", VehicleType.MOTORCYCLE, midX, startZ, 3.14159f, speed = 8f, colorHex = 0)

        val sedanRes = VehiclePhysicsSystem.updatePlayerVehicleDetailed(sedan, 0.6f, 0f, false, false, 0.25f)
        val motoRes = VehiclePhysicsSystem.updatePlayerVehicleDetailed(moto, 0.6f, 0f, false, false, 0.25f)

        assertTrue("Wide sedan should be blocked from narrow alley", sedanRes.blockedNarrowAlley)
        assertFalse("Narrow motorcycle should be allowed into narrow alley", motoRes.blockedNarrowAlley)
    }

    @Test
    fun vehicleStateSerialization_roundTripsProperly() {
        val v1 = VehicleEntity("veh_tuktuk_1", VehicleType.TUK_TUK, 12.5f, 34.25f, 1.2f, damageLevel = 0.35f, colorHex = 0, isPlayerOwned = true)
        val v2 = VehicleEntity("veh_sedan_1", VehicleType.SEDAN, -18f, -4f, -1.57f, damageLevel = 0.1f, colorHex = 0, isPlayerOwned = false, ownerName = "د. سلمى")
        val ai = VehicleEntity("ai_1", VehicleType.BUS, 0f, 0f, 0f, colorHex = 0, isAiTraffic = true)

        val csv = GameSaveRepository.serializeVehicleStates(listOf(v1, v2, ai))
        val parsed = GameSaveRepository.parseVehicleStates(csv)

        assertEquals(2, parsed.size)
        assertFalse("AI traffic vehicles must not be persisted", "ai_1" in parsed)
        assertEquals(12.5f, parsed["veh_tuktuk_1"]!!.x, 0.01f)
        assertEquals(0.35f, parsed["veh_tuktuk_1"]!!.damageLevel, 0.01f)
        assertTrue(parsed["veh_tuktuk_1"]!!.isPlayerOwned)
        assertFalse(parsed["veh_sedan_1"]!!.isPlayerOwned)
    }

    @Test
    fun bootState_startsOnLoadingBeforeTitle() {
        val initial = com.example.data.model.GameUiState()
        assertEquals(com.example.data.model.GameScreen.LOADING, initial.screen)
    }

    @Test
    fun npcPopulation_includesMenWomenDiverseOutfitsAndStreetCrossers() {
        val npcs = EgyptianWorldData.initialNpcs()
        val women = npcs.filter { it.isFemale }
        val men = npcs.filter { !it.isFemale }
        assertTrue("World should include a rich population of Egyptian women", women.size >= 8)
        assertTrue("World should include a rich population of Egyptian men", men.size >= 12)

        val styles = npcs.map { it.outfitStyle }.toSet()
        assertTrue(com.example.data.model.OutfitStyle.ABAYA in styles)
        assertTrue(com.example.data.model.OutfitStyle.WORK_VEST in styles)
        assertTrue(com.example.data.model.OutfitStyle.BUTTON_SHIRT in styles)
        assertTrue(com.example.data.model.OutfitStyle.GALABEYA in styles)
        assertTrue(com.example.data.model.OutfitStyle.SPORT in styles)
        assertTrue(com.example.data.model.OutfitStyle.CLASSIC_SUIT in styles)

        val crossers = npcs.filter { it.crossesStreet }
        assertTrue("World should include street-crossing pedestrians", crossers.size >= 3)

        val distinctHeights = npcs.map { it.heightScale }.toSet()
        assertTrue("NPCs should have distinct natural height variations", distinctHeights.size >= 5)

        val catalogStyles = EgyptianWorldData.clothingCatalog.map { it.outfitStyle }.toSet()
        assertTrue(com.example.data.model.OutfitStyle.WORK_VEST in catalogStyles)
        assertTrue(com.example.data.model.OutfitStyle.BUTTON_SHIRT in catalogStyles)
    }

    @Test
    fun smartTraffic_yieldsToLeadVehicleAndCrossingPedestrian() {
        val follower = VehicleEntity(
            id = "ai_f", type = VehicleType.SEDAN,
            x = 0f, z = -2.2f, yaw = -1.57f, speed = 8f,
            colorHex = 0, isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = 1f, trafficLane = 0
        )
        val stoppedLead = VehicleEntity(
            id = "ai_l", type = VehicleType.BUS,
            x = 10f, z = -2.2f, yaw = -1.57f, speed = 0f,
            colorHex = 0, isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = 1f, trafficLane = 0
        )

        val yieldedForCar = VehiclePhysicsSystem.updateAiTrafficSmart(
            follower, listOf(follower, stoppedLead), emptyList(), 100f, 100f, false, 0.3f
        )
        assertTrue("Follower must brake for stopped lead vehicle", yieldedForCar.brakeActive)
        assertTrue("Follower must slow down behind stopped lead vehicle", yieldedForCar.speed < follower.speed)

        val crosser = com.example.data.model.NpcEntity(
            id = "npc_c", name = "عابر", roleTitle = "مواطن", age = 30, birthDayOfYear = 1,
            personality = com.example.data.model.NpcPersonality.CALM,
            homeX = 0f, homeZ = 0f, workX = 0f, workZ = 0f,
            x = 7f, z = -2.0f, targetX = 7f, targetZ = -10f,
            crossesStreet = true, crosswalkX = 7f
        )
        val yieldedForPed = VehiclePhysicsSystem.updateAiTrafficSmart(
            follower, listOf(follower), listOf(crosser), 100f, 100f, false, 0.3f
        )
        assertTrue("Traffic must brake for crossing pedestrian ahead", yieldedForPed.brakeActive)
        assertTrue("Traffic must slow down for crossing pedestrian ahead", yieldedForPed.speed < follower.speed)
    }

    @Test
    fun aiTrafficSpawns_includeBothAxesAndMaintainSafeSpacing() {
        val ai = EgyptianWorldData.initialVehicles().filter { it.isAiTraffic }
        assertTrue("World should have lively AI traffic across districts", ai.size >= 16)
        assertTrue("Traffic should include East-West ('X') vehicles", ai.any { it.trafficRoadAxis == 'X' })
        assertTrue("Traffic should include North-South ('Z') bridge/avenue vehicles", ai.any { it.trafficRoadAxis == 'Z' })

        for (i in ai.indices) {
            for (j in i + 1 until ai.size) {
                val a = ai[i]
                val b = ai[j]
                if (a.trafficLane == b.trafficLane && a.trafficRoadAxis == b.trafficRoadAxis) {
                    val dist = if (a.trafficRoadAxis == 'X') abs(a.x - b.x) else abs(a.z - b.z)
                    assertTrue("AI spawns ${a.id} and ${b.id} are too close ($dist m)", dist >= 20f)
                }
            }
        }
    }
}

