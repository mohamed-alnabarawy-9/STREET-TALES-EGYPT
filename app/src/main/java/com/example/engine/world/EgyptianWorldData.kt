package com.example.engine.world

import com.example.data.model.BuildingStyle
import com.example.data.model.CctvCamera
import com.example.data.model.District
import com.example.data.model.LandmarkPin
import com.example.data.model.NpcActivity
import com.example.data.model.NpcEntity
import com.example.data.model.NpcPersonality
import com.example.data.model.OutfitStyle
import com.example.data.model.PalmTree
import com.example.data.model.PhoneMessage
import com.example.data.model.PropertyInfo
import com.example.data.model.SignType
import com.example.data.model.SpeedBump
import com.example.data.model.StreetLamp
import com.example.data.model.VehicleEntity
import com.example.data.model.VehicleType
import com.example.data.model.WorldBuildingBox

data class RoadSegment(val x1: Float, val z1: Float, val x2: Float, val z2: Float, val isVertical: Boolean)

object EgyptianWorldData {

    const val WORLD_MIN_X = -102f
    const val WORLD_MAX_X = 102f
    const val WORLD_MIN_Z = -84f
    const val WORLD_MAX_Z = 72f

    // Isolated 3D apartment interior coordinate space
    const val HOME_INTERIOR_X = 500f
    const val HOME_INTERIOR_Z = 0f
    const val HOME_INTERIOR_HALF_W = 6.5f
    const val HOME_INTERIOR_HALF_D = 5.0f
    const val HOME_DOOR_OUTSIDE_X = 22f
    const val HOME_DOOR_OUTSIDE_Z = 14.2f

    // Isolated 3D police station holding cell interior
    const val POLICE_STATION_X = 900f
    const val POLICE_STATION_Z = 0f
    const val POLICE_STATION_HALF_W = 5.5f
    const val POLICE_STATION_HALF_D = 4.5f
    const val POLICE_RELEASE_OUTSIDE_X = 0f
    const val POLICE_RELEASE_OUTSIDE_Z = -10f

    // Nile shoreline
    const val NILE_WATER_START_Z = -86.5f

    // Key landmark positions
    const val CAFE_X = -18f
    const val CAFE_Z = 47f
    const val BAKERY_X = -32f
    const val BAKERY_Z = 47f
    const val WORKSHOP_X = -65f
    const val WORKSHOP_Z = 22f
    const val MOSQUE_X = 0f
    const val MOSQUE_Z = -32f
    const val CORNICHE_X = 0f
    const val CORNICHE_Z = -80f

    val roads: List<RoadSegment> = listOf(
        // East-West avenues
        RoadSegment(-104f, -76f, 104f, -62f, false), // Corniche Ave
        RoadSegment(-104f, -6f, 104f, 8f, false),    // Central Downtown Ave
        RoadSegment(-104f, 34f, 104f, 46f, false),   // Shaabi Street (Al-Hussain)
        // North-South avenues
        RoadSegment(-7f, -62f, 7f, 64f, true),       // Grand Mosque Boulevard
        RoadSegment(-56f, -62f, -44f, 64f, true),    // West Workshop Avenue
        RoadSegment(44f, -62f, 56f, 64f, true)       // East Market Avenue
    )

    val buildings: List<WorldBuildingBox> = listOf(
        // --- GRAND MAMLUK MOSQUE (Center Plaza) ---
        WorldBuildingBox(
            id = "mosque_main", x = 0f, z = -34f, width = 28f, depth = 22f, height = 14.5f,
            style = BuildingStyle.MOSQUE_MAIN, label = "مسجد النور المملوكي"
        ),
        WorldBuildingBox(
            id = "mosque_minaret_w", x = -15.5f, z = -23f, width = 3.6f, depth = 3.6f, height = 34f,
            style = BuildingStyle.MOSQUE_MINARET, collides = true
        ),
        WorldBuildingBox(
            id = "mosque_minaret_e", x = 15.5f, z = -23f, width = 3.6f, depth = 3.6f, height = 34f,
            style = BuildingStyle.MOSQUE_MINARET, collides = true
        ),

        // --- SHAABI STREET (South side, facing North onto Shaabi Ave) ---
        WorldBuildingBox(
            id = "cafe_el_baraka", x = -18f, z = 56f, width = 15f, depth = 12f, height = 15f,
            style = BuildingStyle.SHAABI_BRICK, signType = SignType.CAFE_EL_BARAKA, signFace = 'N',
            label = "قهوة البركة", hasAwning = true, awningColorHex = 0xFF154734.toInt()
        ),
        WorldBuildingBox(
            id = "bakery_el_saada", x = -33f, z = 56f, width = 13f, depth = 12f, height = 18f,
            style = BuildingStyle.SHAABI_BRICK, signType = SignType.BAKERY_EL_SAADA, signFace = 'N',
            label = "مخبز ومطعم السعادة", hasAwning = true, awningColorHex = 0xFFCC9922.toInt()
        ),
        WorldBuildingBox(
            id = "grocery_abu_mohamed", x = 20f, z = 56f, width = 16f, depth = 12f, height = 16f,
            style = BuildingStyle.SHAABI_BRICK, signType = SignType.GROCERY_ABU_MOHAMED, signFace = 'N',
            label = "بقالة أبو محمد", hasAwning = true, awningColorHex = 0xFFAA2828.toInt()
        ),
        WorldBuildingBox(
            id = "shaabi_east_block", x = 36f, z = 56f, width = 13f, depth = 12f, height = 21f,
            style = BuildingStyle.DOWNTOWN_SANDSTONE
        ),
        WorldBuildingBox(
            id = "shaabi_far_west_1", x = -72f, z = 56f, width = 20f, depth = 12f, height = 19f,
            style = BuildingStyle.SHAABI_BRICK
        ),
        WorldBuildingBox(
            id = "shaabi_far_east_1", x = 74f, z = 56f, width = 22f, depth = 12f, height = 22f,
            style = BuildingStyle.DOWNTOWN_SANDSTONE
        ),
        // Market Stalls near Khan el-Khalili arch
        WorldBuildingBox(
            id = "market_khan_bldg", x = 32f, z = 22f, width = 16f, depth = 14f, height = 14f,
            style = BuildingStyle.SHAABI_BRICK, signType = SignType.MARKET_KHAN, signFace = 'S',
            label = "سوق خان الخليلي", hasAwning = true, awningColorHex = 0xFF8C2D19.toInt()
        ),
        WorldBuildingBox(
            id = "market_stall_1", x = 13f, z = 30.5f, width = 4.6f, depth = 2.6f, height = 2.7f,
            style = BuildingStyle.MARKET_STALL, hasAwning = true, awningColorHex = 0xFFB8332A.toInt()
        ),
        WorldBuildingBox(
            id = "market_stall_2", x = 19.5f, z = 30.5f, width = 4.6f, depth = 2.6f, height = 2.7f,
            style = BuildingStyle.MARKET_STALL, hasAwning = true, awningColorHex = 0xFF226B54.toInt()
        ),
        // Khan decorative arch (non-colliding overhead)
        WorldBuildingBox(
            id = "khan_arch", x = 22f, z = 40f, width = 2.5f, depth = 12.5f, height = 7.2f,
            style = BuildingStyle.KHAN_ARCH, collides = false
        ),

        // --- PLAYER HOME BUILDING (South of Central Ave, East of Mosque Blvd) ---
        WorldBuildingBox(
            id = "player_home", x = 22f, z = 21f, width = 14f, depth = 12f, height = 18.5f,
            style = BuildingStyle.PLAYER_BUILDING, signType = SignType.PLAYER_HOME, signFace = 'N',
            label = "شقتي - عمارة النور", isEnterableHome = true
        ),

        // --- MIDDLE WEST BLOCK (Between Central Ave & Shaabi St) ---
        WorldBuildingBox(
            id = "middle_west_1", x = -22f, z = 21f, width = 17f, depth = 12f, height = 20f,
            style = BuildingStyle.DOWNTOWN_SANDSTONE
        ),
        WorldBuildingBox(
            id = "middle_west_2", x = -37f, z = 21f, width = 11f, depth = 12f, height = 16f,
            style = BuildingStyle.SHAABI_BRICK
        ),

        // --- WORKSHOP (Far West block) ---
        WorldBuildingBox(
            id = "workshop_hassan", x = -72f, z = 21f, width = 18f, depth = 14f, height = 12f,
            style = BuildingStyle.SHAABI_BRICK, signType = SignType.WORKSHOP_HASSAN, signFace = 'E',
            label = "ورشة الأسطى حسن", hasAwning = true, awningColorHex = 0xFF1F4E79.toInt()
        ),

        // --- DOWNTOWN COMMERCIAL (North of Central Ave) ---
        WorldBuildingBox(
            id = "pharmacy_el_nour", x = -24f, z = -19f, width = 16f, depth = 12f, height = 21f,
            style = BuildingStyle.DOWNTOWN_SANDSTONE, signType = SignType.PHARMACY_EL_NOUR, signFace = 'S',
            label = "صيدلية النور", hasAwning = true, awningColorHex = 0xFFCC2B2B.toInt()
        ),
        WorldBuildingBox(
            id = "clothes_farid", x = 24f, z = -19f, width = 16f, depth = 12f, height = 22f,
            style = BuildingStyle.DOWNTOWN_SANDSTONE, signType = SignType.CLOTHES_FARID, signFace = 'S',
            label = "محل الحاج فريد للملابس", hasAwning = true, awningColorHex = 0xFF6B1E2E.toInt()
        ),
        WorldBuildingBox(
            id = "downtown_w_corniche_1", x = -30f, z = -49f, width = 18f, depth = 14f, height = 26f,
            style = BuildingStyle.CORNICHE_COASTAL
        ),
        WorldBuildingBox(
            id = "downtown_e_corniche_1", x = 30f, z = -49f, width = 18f, depth = 14f, height = 24f,
            style = BuildingStyle.CORNICHE_COASTAL
        ),

        // --- FAR WEST DOWNTOWN ---
        WorldBuildingBox(
            id = "west_downtown_1", x = -74f, z = -22f, width = 20f, depth = 18f, height = 23f,
            style = BuildingStyle.DOWNTOWN_SANDSTONE
        ),
        WorldBuildingBox(
            id = "west_corniche_1", x = -74f, z = -48f, width = 22f, depth = 15f, height = 28f,
            style = BuildingStyle.CORNICHE_COASTAL
        ),

        // --- FAR EAST GAS STATION & TOWERS ---
        WorldBuildingBox(
            id = "gas_station_nile", x = 74f, z = -20f, width = 18f, depth = 14f, height = 7.5f,
            style = BuildingStyle.GAS_STATION_CANOPY, signType = SignType.GAS_NILE, signFace = 'S',
            label = "محطة وقود النيل"
        ),
        WorldBuildingBox(
            id = "east_corniche_1", x = 74f, z = -49f, width = 22f, depth = 15f, height = 27f,
            style = BuildingStyle.CORNICHE_COASTAL
        ),
        WorldBuildingBox(
            id = "east_mid_1", x = 74f, z = 21f, width = 20f, depth = 14f, height = 19f,
            style = BuildingStyle.DOWNTOWN_SANDSTONE
        )
    )

    val speedBumps: List<SpeedBump> = listOf(
        SpeedBump(-18f, 40f, 3.0f, 11.5f),
        SpeedBump(18f, 1f, 3.0f, 13.5f),
        SpeedBump(-24f, 1f, 3.0f, 13.5f),
        SpeedBump(0f, -69f, 13.0f, 3.0f)
    )

    val streetLamps: List<StreetLamp> = listOf(
        // Shaabi Street
        StreetLamp(-38f, 47.5f), StreetLamp(-12f, 47.5f), StreetLamp(14f, 47.5f), StreetLamp(38f, 47.5f),
        StreetLamp(-30f, 32.5f), StreetLamp(12f, 32.5f),
        // Central Ave
        StreetLamp(-36f, 9.5f), StreetLamp(-12f, 9.5f), StreetLamp(12f, 9.5f), StreetLamp(36f, 9.5f),
        StreetLamp(-36f, -7.5f), StreetLamp(-12f, -7.5f), StreetLamp(12f, -7.5f), StreetLamp(36f, -7.5f),
        // Mosque Blvd
        StreetLamp(-8.5f, -18f), StreetLamp(8.5f, -18f), StreetLamp(-8.5f, 20f), StreetLamp(8.5f, 20f),
        // Corniche Promenade
        StreetLamp(-70f, -77.5f), StreetLamp(-50f, -77.5f), StreetLamp(-30f, -77.5f),
        StreetLamp(-10f, -77.5f), StreetLamp(10f, -77.5f), StreetLamp(30f, -77.5f),
        StreetLamp(50f, -77.5f), StreetLamp(70f, -77.5f)
    )

    val palmTrees: List<PalmTree> = listOf(
        // Corniche palms (Alexandria/Cairo vibe)
        PalmTree(-82f, -80.5f, 10.5f, 0.2f), PalmTree(-60f, -80.5f, 9.2f, 1.1f),
        PalmTree(-40f, -80.5f, 10.0f, 2.0f), PalmTree(-20f, -80.5f, 9.5f, 0.8f),
        PalmTree(20f, -80.5f, 10.2f, 1.5f), PalmTree(40f, -80.5f, 9.8f, 2.6f),
        PalmTree(60f, -80.5f, 10.4f, 0.4f), PalmTree(82f, -80.5f, 9.3f, 1.9f),
        // Mosque plaza palms
        PalmTree(-19f, -43f, 8.8f, 0.5f), PalmTree(19f, -43f, 9.0f, 1.7f),
        PalmTree(-16f, -14f, 7.6f, 2.2f), PalmTree(16f, -14f, 7.8f, 0.9f),
        // Central street accents
        PalmTree(-40f, 13f, 7.4f, 1.3f), PalmTree(40f, 13f, 7.9f, 2.9f)
    )

    val landmarks: List<LandmarkPin> = listOf(
        LandmarkPin("pin_cafe", "قهوة البركة", District.AL_HUSSAIN_SHAABI, -18f, 48f, "cafe"),
        LandmarkPin("pin_bakery", "مخبز السعادة", District.AL_HUSSAIN_SHAABI, -33f, 48f, "shop"),
        LandmarkPin("pin_grocery", "بقالة أبو محمد", District.AL_HUSSAIN_SHAABI, 20f, 48f, "shop"),
        LandmarkPin("pin_workshop", "ورشة الأسطى حسن", District.AL_HUSSAIN_SHAABI, -61f, 21f, "workshop"),
        LandmarkPin("pin_mosque", "المسجد المملوكي", District.MOSQUE_PLAZA, 0f, -19f, "mosque"),
        LandmarkPin("pin_home", "شقتي الخاصة", District.DOWNTOWN_COMMERCIAL, 22f, 14f, "home"),
        LandmarkPin("pin_pharmacy", "صيدلية النور", District.DOWNTOWN_COMMERCIAL, -24f, -11f, "shop"),
        LandmarkPin("pin_clothes", "محل الحاج فريد", District.DOWNTOWN_COMMERCIAL, 24f, -11f, "shop"),
        LandmarkPin("pin_gas", "محطة وقود النيل", District.DOWNTOWN_COMMERCIAL, 64f, -13f, "workshop"),
        LandmarkPin("pin_corniche", "كورنيش النيل", District.NILE_CORNICHE, 0f, -79f, "corniche")
    )

    // Real directional CCTV cameras (deliberately NOT everywhere — realistic blind spots exist!)
    val cctvCameras: List<CctvCamera> = listOf(
        CctvCamera(
            id = "cam_pharmacy", label = "كاميرا صيدلية النور",
            x = -24f, y = 4.6f, z = -12.6f,
            yawRad = 3.14159f, // faces South (+Z) onto Central Ave
            rangeMeters = 18f, fovCos = 0.50f // ~120 deg cone
        ),
        CctvCamera(
            id = "cam_clothes", label = "كاميرا محل الحاج فريد",
            x = 24f, y = 4.6f, z = -12.6f,
            yawRad = 3.14159f, // faces South (+Z) onto Central Ave
            rangeMeters = 18f, fovCos = 0.50f
        ),
        CctvCamera(
            id = "cam_grocery", label = "كاميرا بقالة أبو محمد",
            x = 20f, y = 4.6f, z = 49.6f,
            yawRad = 0f, // faces North (-Z) onto Shaabi St
            rangeMeters = 15f, fovCos = 0.55f
        ),
        CctvCamera(
            id = "cam_gas", label = "كاميرا محطة وقود النيل",
            x = 70f, y = 5.0f, z = -13.0f,
            yawRad = 3.14159f,
            rangeMeters = 20f, fovCos = 0.48f
        )
        // NOTE: Behind Hassan's workshop (-72, 21), inside Shaabi alleys, and beside the Bakery are blind spots!
    )

    fun resolveDistrict(x: Float, z: Float, isInsideHome: Boolean, isDetained: Boolean = false): District = when {
        isDetained -> District.POLICE_STATION_CELL
        isInsideHome -> District.PLAYER_HOME_INTERIOR
        z < -56f -> District.NILE_CORNICHE
        z in -56f..-10f && x in -22f..22f -> District.MOSQUE_PLAZA
        z > 12f -> District.AL_HUSSAIN_SHAABI
        else -> District.DOWNTOWN_COMMERCIAL
    }

    fun initialVehicles(): List<VehicleEntity> = listOf(
        // Player's starter Tuk-Tuk parked right near Shaabi Street!
        VehicleEntity(
            id = "veh_tuktuk_1", type = VehicleType.TUK_TUK,
            x = -6f, z = 36.5f, yaw = -1.57f,
            colorHex = 0xFF1A1A1A.toInt(), accentHex = 0xFFF2BE22.toInt(),
            isPlayerOwned = true
        ),
        // Parked red Sedan near downtown avenue
        VehicleEntity(
            id = "veh_sedan_1", type = VehicleType.SEDAN,
            x = 12f, z = 4.5f, yaw = 1.57f,
            colorHex = 0xFFB9252E.toInt(), accentHex = 0xFFD9D9D9.toInt()
        ),
        // Motorcycle near bakery
        VehicleEntity(
            id = "veh_moto_1", type = VehicleType.MOTORCYCLE,
            x = -26f, z = 43.5f, yaw = -1.57f,
            colorHex = 0xFF2255AA.toInt(), accentHex = 0xFF222222.toInt()
        ),
        // Microbus parked by Mosque Blvd
        VehicleEntity(
            id = "veh_microbus_1", type = VehicleType.MICROBUS,
            x = -3.8f, z = 17f, yaw = 0f,
            colorHex = 0xFFECEFF4.toInt(), accentHex = 0xFF1E65A7.toInt()
        ),
        // Truck parked near Hassan's workshop
        VehicleEntity(
            id = "veh_truck_1", type = VehicleType.TRUCK,
            x = -59f, z = 25f, yaw = 0f,
            colorHex = 0xFFD8D0C0.toInt(), accentHex = 0xFF2F5D62.toInt()
        ),
        // City Bus parked along Corniche
        VehicleEntity(
            id = "veh_bus_1", type = VehicleType.BUS,
            x = 28f, z = -65.5f, yaw = 1.57f,
            colorHex = 0xFF1B5DA6.toInt(), accentHex = 0xFFF1F4F8.toInt()
        ),
        // --- AI TRAFFIC VEHICLES (living moving Egyptian streets!) ---
        VehicleEntity(
            id = "ai_sedan_1", type = VehicleType.SEDAN,
            x = -40f, z = -2.2f, yaw = 1.57f, speed = 8f,
            colorHex = 0xFF2E6B8A.toInt(), accentHex = 0xFFE5E9F0.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = 1f, trafficLane = 0
        ),
        VehicleEntity(
            id = "ai_taxi_1", type = VehicleType.SEDAN,
            x = 35f, z = 4.2f, yaw = -1.57f, speed = 7.5f,
            colorHex = 0xFFEEEEEE.toInt(), accentHex = 0xFF1F1F1F.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = -1f, trafficLane = 1
        ),
        VehicleEntity(
            id = "ai_tuktuk_1", type = VehicleType.TUK_TUK,
            x = -38f, z = 41.5f, yaw = 1.57f, speed = 5.5f,
            colorHex = 0xFF141414.toInt(), accentHex = 0xFFF5B700.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = 1f, trafficLane = 2
        ),
        VehicleEntity(
            id = "ai_bus_1", type = VehicleType.BUS,
            x = -30f, z = -72f, yaw = 1.57f, speed = 6.5f,
            colorHex = 0xFF1E66AA.toInt(), accentHex = 0xFFEDEDED.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = 1f, trafficLane = 3
        ),
        VehicleEntity(
            id = "ai_microbus_1", type = VehicleType.MICROBUS,
            x = 50f, z = -66f, yaw = -1.57f, speed = 7.8f,
            colorHex = 0xFFF0F2F5.toInt(), accentHex = 0xFFCC7722.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = -1f, trafficLane = 4
        ),
        // Egyptian Police Patrol Car (سيارة شرطة مصرية) patrolling Central Ave!
        VehicleEntity(
            id = "ai_police_1", type = VehicleType.SEDAN,
            x = 12f, z = -2.2f, yaw = 1.57f, speed = 6.2f,
            colorHex = 0xFFF4F6F9.toInt(), accentHex = 0xFF123466.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = -1f, trafficLane = 5,
            isPoliceCar = true
        )
    )

    fun initialNpcs(): List<NpcEntity> = listOf(
        // --- EGYPTIAN POLICE OFFICERS (direct sightline enforcement!) ---
        NpcEntity(
            id = "npc_officer_khaled", name = "الضابط خالد", roleTitle = "ضابط شرطة - دورية وسط البلد", age = 35, birthDayOfYear = 72,
            personality = NpcPersonality.CALM,
            homeX = 0f, homeZ = -10f, workX = -8f, workZ = 10.5f,
            x = -8f, z = 10.5f, targetX = 18f, targetZ = 10.5f, yaw = 1.57f,
            activity = NpcActivity.WALKING, outfitStyle = OutfitStyle.CLASSIC_SUIT,
            topColorHex = 0xFFF3F6FA.toInt(), pantsColorHex = 0xFF182230.toInt(), skinToneHex = 0xFFC08B62.toInt(),
            hasHeadCover = true, isPoliceOfficer = true,
            friendship = 15, trust = 35, respect = 55, mood = "متيقظ"
        ),
        NpcEntity(
            id = "npc_officer_mahmoud", name = "الأمين محمود", roleTitle = "شرطي مرور - الشارع الشعبي", age = 41, birthDayOfYear = 190,
            personality = NpcPersonality.RESERVED,
            homeX = -10f, homeZ = 33f, workX = 4f, workZ = 32.5f,
            x = 4f, z = 32.5f, targetX = -16f, targetZ = 32.5f, yaw = -1.57f,
            activity = NpcActivity.WALKING, outfitStyle = OutfitStyle.CLASSIC_SUIT,
            topColorHex = 0xFF1D2C42.toInt(), pantsColorHex = 0xFF111822.toInt(), skinToneHex = 0xFFB57F58.toInt(),
            hasHeadCover = true, isPoliceOfficer = true,
            friendship = 12, trust = 30, respect = 50, mood = "يقظ"
        ),
        NpcEntity(
            id = "npc_sayed", name = "عم سيد", roleTitle = "صاحب قهوة البركة", age = 56, birthDayOfYear = 44,
            personality = NpcPersonality.SOCIAL,
            homeX = -18f, homeZ = 56f, workX = -17f, workZ = 48.2f,
            x = -17f, z = 48.2f, targetX = -17f, targetZ = 48.2f, yaw = 0f,
            activity = NpcActivity.SITTING_CAFE, outfitStyle = OutfitStyle.GALABEYA,
            topColorHex = 0xFF2D5140.toInt(), skinToneHex = 0xFFAF7B54.toInt(), hasHeadCover = true,
            friendship = 35, trust = 35, respect = 45, mood = "رايق", isSitting = true
        ),
        NpcEntity(
            id = "npc_hassan", name = "الأسطى حسن", roleTitle = "ميكانيكي سيارات وتوك توك", age = 42, birthDayOfYear = 112,
            personality = NpcPersonality.GRUMPY,
            homeX = -72f, homeZ = 55f, workX = -60.5f, workZ = 21f,
            x = -60.5f, z = 21f, targetX = -60.5f, targetZ = 21f, yaw = 1.57f,
            activity = NpcActivity.WORKING, outfitStyle = OutfitStyle.MECHANIC,
            topColorHex = 0xFF284D7A.toInt(), skinToneHex = 0xFFB07E56.toInt(),
            friendship = 20, trust = 25, respect = 30, mood = "مشغول"
        ),
        NpcEntity(
            id = "npc_youssef", name = "يوسف", roleTitle = "صاحبك من أيام المدرسة", age = 25, birthDayOfYear = 95,
            personality = NpcPersonality.CHEERFUL,
            homeX = 20f, homeZ = 50f, workX = -13f, workZ = 47.8f,
            x = -13f, z = 47.8f, targetX = -13f, targetZ = 47.8f, yaw = -0.3f,
            activity = NpcActivity.SITTING_CAFE, outfitStyle = OutfitStyle.CASUAL_HOODIE,
            topColorHex = 0xFFA23B32.toInt(), pantsColorHex = 0xFF2E3C4F.toInt(), skinToneHex = 0xFFC5936C.toInt(),
            friendship = 68, trust = 65, respect = 60, knowsPlayerName = true, mood = "مبسوط"
        ),
        NpcEntity(
            id = "npc_nadia", name = "نادية", roleTitle = "ابنة صاحب المخبز ومهندسة ديكور", age = 23, birthDayOfYear = 180,
            personality = NpcPersonality.CALM,
            homeX = -33f, homeZ = 52f, workX = -31.5f, workZ = 47.8f,
            x = -31.5f, z = 47.8f, targetX = -31.5f, targetZ = 47.8f, yaw = 0f,
            activity = NpcActivity.WORKING, outfitStyle = OutfitStyle.CASUAL_HOODIE,
            topColorHex = 0xFF8A4B6A.toInt(), pantsColorHex = 0xFF2E3A4D.toInt(), skinToneHex = 0xFFD4A37D.toInt(),
            hasHeadCover = true, isFemale = true, canMarry = true,
            friendship = 28, trust = 28, respect = 35, affection = 15, mood = "هادية"
        ),
        NpcEntity(
            id = "npc_salma", name = "د. سلمى", roleTitle = "صيدلانية صيدلية النور", age = 29, birthDayOfYear = 230,
            personality = NpcPersonality.CALM,
            homeX = -24f, homeZ = -19f, workX = -24f, workZ = -11.5f,
            x = -24f, z = -11.5f, targetX = -24f, targetZ = -11.5f, yaw = 3.14f,
            activity = NpcActivity.WORKING, outfitStyle = OutfitStyle.CLASSIC_SUIT,
            topColorHex = 0xFFE8EEF2.toInt(), pantsColorHex = 0xFF2C3E50.toInt(), skinToneHex = 0xFFD7A882.toInt(),
            hasHeadCover = true, isFemale = true, canMarry = true,
            friendship = 18, trust = 25, respect = 45, affection = 5, mood = "مركزة"
        ),
        NpcEntity(
            id = "npc_abu_mohamed", name = "أبو محمد", roleTitle = "صاحب بقالة عامة", age = 51, birthDayOfYear = 15,
            personality = NpcPersonality.SOCIAL,
            homeX = 20f, homeZ = 56f, workX = 19.5f, workZ = 48.2f,
            x = 19.5f, z = 48.2f, targetX = 19.5f, targetZ = 48.2f, yaw = 0f,
            activity = NpcActivity.WORKING, outfitStyle = OutfitStyle.GALABEYA,
            topColorHex = 0xFFDDD4C2.toInt(), skinToneHex = 0xFFBA8760.toInt(), hasHeadCover = true,
            friendship = 26, trust = 30, respect = 35, mood = "بشوش"
        ),
        NpcEntity(
            id = "npc_farid", name = "الحاج فريد", roleTitle = "تاجر ملابس جاهزة", age = 61, birthDayOfYear = 290,
            personality = NpcPersonality.RESERVED,
            homeX = 24f, homeZ = -19f, workX = 24f, workZ = -11.5f,
            x = 24f, z = -11.5f, targetX = 24f, targetZ = -11.5f, yaw = 3.14f,
            activity = NpcActivity.WORKING, outfitStyle = OutfitStyle.CLASSIC_SUIT,
            topColorHex = 0xFF3A4454.toInt(), skinToneHex = 0xFFB8865F.toInt(),
            friendship = 12, trust = 15, respect = 30, mood = "متحفظ"
        ),
        NpcEntity(
            id = "npc_kareem", name = "كريم", roleTitle = "سواق توك توك شاطر", age = 27, birthDayOfYear = 66,
            personality = NpcPersonality.CHEERFUL,
            homeX = 36f, homeZ = 50f, workX = -10f, workZ = 34.5f,
            x = -10f, z = 34.5f, targetX = 15f, targetZ = 34.5f, yaw = 1.57f,
            activity = NpcActivity.WALKING, outfitStyle = OutfitStyle.SPORT,
            topColorHex = 0xFF1F7A6D.toInt(), pantsColorHex = 0xFF202020.toInt(), skinToneHex = 0xFFC08C63.toInt(),
            friendship = 40, trust = 35, respect = 30, mood = "فرفوش"
        ),
        NpcEntity(
            id = "npc_gamal", name = "الشيخ جمال", roleTitle = "إمام وخطيب المسجد", age = 58, birthDayOfYear = 135,
            personality = NpcPersonality.CALM,
            homeX = 0f, homeZ = -34f, workX = 0f, workZ = -19.5f,
            x = 0f, z = -19.5f, targetX = 0f, targetZ = -19.5f, yaw = 3.14f,
            activity = NpcActivity.AT_MOSQUE, outfitStyle = OutfitStyle.GALABEYA,
            topColorHex = 0xFF4A4A5A.toInt(), skinToneHex = 0xFFB8845D.toInt(), hasHeadCover = true,
            friendship = 30, trust = 50, respect = 65, mood = "هادئ"
        ),
        NpcEntity(
            id = "npc_mona", name = "منى", roleTitle = "طالبة جامعية على الكورنيش", age = 21, birthDayOfYear = 310,
            personality = NpcPersonality.SHY,
            homeX = 30f, homeZ = -49f, workX = 8f, workZ = -81f,
            x = 8f, z = -81f, targetX = -12f, targetZ = -81f, yaw = -1.57f,
            activity = NpcActivity.AT_CORNICHE, outfitStyle = OutfitStyle.CASUAL_HOODIE,
            topColorHex = 0xFF3E6E8C.toInt(), pantsColorHex = 0xFF253242.toInt(), skinToneHex = 0xFFD9AB87.toInt(),
            hasHeadCover = true, isFemale = true, canMarry = true,
            friendship = 15, trust = 18, respect = 25, affection = 5, mood = "خجولة"
        ),
        NpcEntity(
            id = "npc_tarek", name = "طارق", roleTitle = "منسّق طلبات وتوصيل", age = 32, birthDayOfYear = 201,
            personality = NpcPersonality.BUSY,
            homeX = -30f, homeZ = -49f, workX = -2f, workZ = 10f,
            x = -2f, z = 10f, targetX = 12f, targetZ = 10f, yaw = 1.57f,
            activity = NpcActivity.WORKING, outfitStyle = OutfitStyle.SPORT,
            topColorHex = 0xFFD67D2C.toInt(), pantsColorHex = 0xFF2C2F36.toInt(), skinToneHex = 0xFFC28E66.toInt(),
            friendship = 22, trust = 20, respect = 25, mood = "مستعجل"
        ),
        NpcEntity(
            id = "npc_hisham", name = "أستاذ هشام", roleTitle = "وسيط عقارات ومشاريع", age = 46, birthDayOfYear = 88,
            personality = NpcPersonality.SOCIAL,
            homeX = 74f, homeZ = -49f, workX = 18f, workZ = 12f,
            x = 18f, z = 12f, targetX = 18f, targetZ = 12f, yaw = 0f,
            activity = NpcActivity.WORKING, outfitStyle = OutfitStyle.CLASSIC_SUIT,
            topColorHex = 0xFF263344.toInt(), skinToneHex = 0xFFC4926B.toInt(),
            friendship = 20, trust = 22, respect = 32, mood = "عملي"
        )
    )

    fun initialProperties(): List<PropertyInfo> = listOf(
        PropertyInfo(
            id = "prop_home", name = "شقة عمارة النور", district = District.DOWNTOWN_COMMERCIAL,
            x = HOME_DOOR_OUTSIDE_X, z = HOME_DOOR_OUTSIDE_Z, price = 0, dailyIncome = 0,
            isHome = true, isOwned = true,
            description = "بيتك الأساسي وسط البلد، تقدر تدخله وتفرشه بالأثاث وتنام عشان ترتاح."
        ),
        PropertyInfo(
            id = "prop_cafe", name = "شراكة في قهوة البركة", district = District.AL_HUSSAIN_SHAABI,
            x = CAFE_X, z = CAFE_Z, price = 6500, dailyIncome = 420,
            isHome = false, isOwned = false,
            description = "دخل يومي مستقر من رواد الحسين وشاي النعناع."
        ),
        PropertyInfo(
            id = "prop_grocery", name = "تطوير بقالة أبو محمد", district = District.AL_HUSSAIN_SHAABI,
            x = 20f, z = 48f, price = 9500, dailyIncome = 620,
            isHome = false, isOwned = false,
            description = "بضائع أساسية شغالة طول اليوم وفي موسم رمضان."
        ),
        PropertyInfo(
            id = "prop_workshop", name = "حصة في ورشة الأسطى حسن", district = District.AL_HUSSAIN_SHAABI,
            x = -61f, z = 21f, price = 14000, dailyIncome = 950,
            isHome = false, isOwned = false,
            description = "صيانة سيارات وتوك توك ومكسب ممتاز مع زيادة العمال."
        ),
        PropertyInfo(
            id = "prop_clothes", name = "بوتيك شارع وسط البلد", district = District.DOWNTOWN_COMMERCIAL,
            x = 24f, z = -11f, price = 22000, dailyIncome = 1500,
            isHome = false, isOwned = false,
            description = "أرباح كبيرة خاصة في الأعياد والمواسم."
        ),
        PropertyInfo(
            id = "prop_corniche_villa", name = "شاليه إطلالة الكورنيش", district = District.NILE_CORNICHE,
            x = 30f, z = -62f, price = 38000, dailyIncome = 2400,
            isHome = true, isOwned = false,
            description = "ملكية راقية على النيل بمردود إيجاري ورفع كبير للسمعة."
        )
    )

    fun initialMessages(): List<PhoneMessage> = listOf(
        PhoneMessage(
            id = "msg_welcome_youssef",
            senderId = "npc_youssef",
            senderName = "يوسف",
            text = "إزيك يا صاحبي! أنا قاعد مع عم سيد على قهوة البركة، تعال اشرب كوباية شاي بالنعناع وخلينا نحكي!",
            timeLabel = "16:20",
            actionHint = "cafe_invite"
        ),
        PhoneMessage(
            id = "msg_welcome_tarek",
            senderId = "npc_tarek",
            senderName = "طارق",
            text = "لو عايز شغل سريع النهارده افتح قائمة الوظائف وابدأ توصيل طلبات من مخبز السعادة.",
            timeLabel = "15:45",
            actionHint = "job_offer"
        )
    )
}
