package com.example.engine.world

import com.example.data.model.BuildingStyle
import com.example.data.model.CafeChair
import com.example.data.model.CctvCamera
import com.example.data.model.ClothingItem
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

data class RoadSegment(
    val x1: Float,
    val z1: Float,
    val x2: Float,
    val z2: Float,
    val isVertical: Boolean,
    val isNarrowAlley: Boolean = false,
    val name: String = ""
)

object EgyptianWorldData {

    // Connected offline Egyptian world:
    // Cairo (center/east), Giza + Haram + Pyramids (west), Delta Highway + Gharbia/Tanta (north via Nile bridge)
    const val WORLD_MIN_X = -225f
    const val WORLD_MAX_X = 115f
    const val WORLD_MIN_Z = -248f
    const val WORLD_MAX_Z = 75f

    // Nile channel separating Cairo (south) from Gharbia/Delta (north), connected by wide drivable bridge
    const val NILE_WATER_START_Z = -86.5f
    const val NILE_WATER_END_Z = -126f
    const val BRIDGE_MIN_X = -8.5f
    const val BRIDGE_MAX_X = 8.5f

    // Isolated 3D apartment interior coordinate space
    const val HOME_INTERIOR_X = 500f
    const val HOME_INTERIOR_Z = 0f
    const val HOME_INTERIOR_HALF_W = 6.5f
    const val HOME_INTERIOR_HALF_D = 5.0f
    const val HOME_DOOR_OUTSIDE_X = 22f
    const val HOME_DOOR_OUTSIDE_Z = 14.2f

    // Isolated 3D cafe interior ("قهوة البركة")
    const val CAFE_INTERIOR_X = 700f
    const val CAFE_INTERIOR_Z = 0f
    const val CAFE_INTERIOR_HALF_W = 6.8f
    const val CAFE_INTERIOR_HALF_D = 5.6f
    const val CAFE_DOOR_OUTSIDE_X = -18f
    const val CAFE_DOOR_OUTSIDE_Z = 48.2f

    // Clothes shop entrance ("الحاج فريد للملابس")
    const val CLOTHES_DOOR_X = 24f
    const val CLOTHES_DOOR_Z = -12.0f

    // Isolated 3D police station holding cell interior
    const val POLICE_STATION_X = 900f
    const val POLICE_STATION_Z = 0f
    const val POLICE_STATION_HALF_W = 5.5f
    const val POLICE_STATION_HALF_D = 4.5f
    const val POLICE_RELEASE_OUTSIDE_X = 0f
    const val POLICE_RELEASE_OUTSIDE_Z = -10f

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
    const val GIZA_PYRAMIDS_X = -175f
    const val GIZA_PYRAMIDS_Z = 1f
    const val GHARBIA_CENTER_X = 0f
    const val GHARBIA_CENTER_Z = -200f

    val roads: List<RoadSegment> = listOf(
        // Cairo East-West avenues
        RoadSegment(-104f, -76f, 108f, -62f, false, name = "كورنيش النيل"),
        RoadSegment(-218f, -6f, 108f, 8f, false, name = "وسط البلد - شارع الهرم"),
        RoadSegment(-104f, 34f, 108f, 46f, false, name = "شارع الحسين الشعبي"),
        // Cairo North-South avenues
        RoadSegment(-7f, -62f, 7f, 64f, true, name = "شارع المسجد المملوكي"),
        RoadSegment(-56f, -62f, -44f, 64f, true, name = "محور الورشة الغربي"),
        RoadSegment(44f, -62f, 56f, 64f, true, name = "شارع السوق الشرقي"),
        // Drivable Nile Bridge (connects Cairo <-> Delta/Gharbia)
        RoadSegment(BRIDGE_MIN_X, -138f, BRIDGE_MAX_X, -62f, true, name = "كوبري النيل - طريق الدلتا"),
        // Delta / Agricultural Highway & Gharbia (Tanta) avenues
        RoadSegment(-7f, -242f, 7f, -138f, true, name = "الطريق الزراعي السريع"),
        RoadSegment(-68f, -206f, 68f, -192f, false, name = "شارع البحر - طنطا"),
        RoadSegment(-68f, -158f, 68f, -146f, false, name = "محور المدخل الجنوبي - الغربية"),
        // Giza Haram Ring connectors
        RoadSegment(-185f, -42f, -171f, 36f, true, name = "ساحة أهرامات الجيزة"),
        RoadSegment(-185f, 30f, -104f, 42f, false, name = "وصلة الهرم - فيصل"),
        // Narrow pedestrian-only Cairo alleys (wide vehicles blocked!)
        RoadSegment(26.5f, 8f, 29.5f, 34f, true, isNarrowAlley = true, name = "حارة خان الخليلي الضيقة"),
        RoadSegment(-43.5f, 8f, -40.5f, 34f, true, isNarrowAlley = true, name = "زقاق الشادر الشعبي"),
        RoadSegment(-10.5f, 46f, -7.5f, 66f, true, isNarrowAlley = true, name = "عطفة القهوة")
    )

    val narrowAlleys: List<RoadSegment>
        get() = roads.filter { it.isNarrowAlley }

    fun isInsideBridge(x: Float, z: Float): Boolean =
        x in (BRIDGE_MIN_X + 0.2f)..(BRIDGE_MAX_X - 0.2f) && z in (NILE_WATER_END_Z - 3f)..(NILE_WATER_START_Z + 3f)

    fun isOverNileWater(x: Float, z: Float): Boolean =
        z < NILE_WATER_START_Z && z > NILE_WATER_END_Z && !isInsideBridge(x, z)

    fun isInNarrowAlley(x: Float, z: Float): RoadSegment? =
        narrowAlleys.firstOrNull { x in it.x1..it.x2 && z in it.z1..it.z2 }

    val buildings: List<WorldBuildingBox> = listOf(
        // --- GRAND MAMLUK MOSQUE (Center Plaza - Cairo) ---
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

        // --- SHAABI STREET (Cairo South) ---
        WorldBuildingBox(
            id = "cafe_el_baraka", x = -18f, z = 56f, width = 15f, depth = 12f, height = 15f,
            style = BuildingStyle.SHAABI_BRICK, signType = SignType.CAFE_EL_BARAKA, signFace = 'N',
            label = "قهوة البركة", hasAwning = true, awningColorHex = 0xFF154734.toInt(),
            isEnterableCafe = true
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

        // Market Stalls near Khan el-Khalili arch (placed to leave narrow alley x=26.5..29.5 open!)
        WorldBuildingBox(
            id = "market_khan_bldg", x = 36.5f, z = 21f, width = 12.5f, depth = 14f, height = 14f,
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
            id = "player_home", x = 19.5f, z = 21f, width = 12.5f, depth = 12f, height = 18.5f,
            style = BuildingStyle.PLAYER_BUILDING, signType = SignType.PLAYER_HOME, signFace = 'N',
            label = "شقتي - عمارة النور", isEnterableHome = true
        ),

        // --- MIDDLE WEST BLOCK (leaves narrow alley x=-43.5..-40.5 open!) ---
        WorldBuildingBox(
            id = "middle_west_1", x = -22f, z = 21f, width = 17f, depth = 12f, height = 20f,
            style = BuildingStyle.DOWNTOWN_SANDSTONE
        ),
        WorldBuildingBox(
            id = "middle_west_2", x = -35.5f, z = 21f, width = 8f, depth = 12f, height = 16f,
            style = BuildingStyle.SHAABI_BRICK
        ),

        // --- WORKSHOP (Far West Cairo) ---
        WorldBuildingBox(
            id = "workshop_hassan", x = -72f, z = 21f, width = 18f, depth = 14f, height = 12f,
            style = BuildingStyle.SHAABI_BRICK, signType = SignType.WORKSHOP_HASSAN, signFace = 'E',
            label = "ورشة الأسطى حسن", hasAwning = true, awningColorHex = 0xFF1F4E79.toInt()
        ),

        // --- DOWNTOWN COMMERCIAL ---
        WorldBuildingBox(
            id = "pharmacy_el_nour", x = -24f, z = -19f, width = 16f, depth = 12f, height = 21f,
            style = BuildingStyle.DOWNTOWN_SANDSTONE, signType = SignType.PHARMACY_EL_NOUR, signFace = 'S',
            label = "صيدلية النور", hasAwning = true, awningColorHex = 0xFFCC2B2B.toInt()
        ),
        WorldBuildingBox(
            id = "clothes_farid", x = 24f, z = -19f, width = 16f, depth = 12f, height = 22f,
            style = BuildingStyle.DOWNTOWN_SANDSTONE, signType = SignType.CLOTHES_FARID, signFace = 'S',
            label = "محل الحاج فريد للملابس", hasAwning = true, awningColorHex = 0xFF6B1E2E.toInt(),
            isClothesShop = true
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
        ),

        // --- GIZA & HARAM ROAD (West of Cairo) ---
        WorldBuildingBox(
            id = "haram_hotel_1", x = -126f, z = -20f, width = 20f, depth = 14f, height = 20f,
            style = BuildingStyle.CORNICHE_COASTAL, label = "فندق شارع الهرم"
        ),
        WorldBuildingBox(
            id = "haram_bldg_1", x = -126f, z = 19f, width = 18f, depth = 12f, height = 15f,
            style = BuildingStyle.DOWNTOWN_SANDSTONE
        ),
        WorldBuildingBox(
            id = "giza_bazaar", x = -152f, z = -20f, width = 16f, depth = 12f, height = 10f,
            style = BuildingStyle.SHAABI_BRICK, hasAwning = true, awningColorHex = 0xFF9C5221.toInt(),
            label = "بازار الجيزة السياحي"
        ),
        WorldBuildingBox(
            id = "giza_cafe", x = -152f, z = 19f, width = 14f, depth = 10f, height = 9f,
            style = BuildingStyle.SHAABI_BRICK, hasAwning = true, awningColorHex = 0xFF1E5631.toInt(),
            label = "استراحة الأهرامات"
        ),
        // Majestic Pyramids of Giza & Sphinx!
        WorldBuildingBox(
            id = "pyramid_khufu", x = -202f, z = -22f, width = 32f, depth = 32f, height = 27f,
            style = BuildingStyle.PYRAMID_GREAT, label = "هرم خوفو الأكبر"
        ),
        WorldBuildingBox(
            id = "pyramid_khafre", x = -208f, z = 18f, width = 24f, depth = 24f, height = 22f,
            style = BuildingStyle.PYRAMID_GREAT, label = "هرم خفرع"
        ),
        WorldBuildingBox(
            id = "pyramid_menkaure", x = -194f, z = 44f, width = 16f, depth = 16f, height = 14f,
            style = BuildingStyle.PYRAMID_GREAT, label = "هرم منقرع"
        ),
        WorldBuildingBox(
            id = "giza_sphinx", x = -168f, z = -34f, width = 10f, depth = 16f, height = 7.5f,
            style = BuildingStyle.SPHINX_MONUMENT, label = "أبو الهول"
        ),

        // --- GHARBIA / TANTA (North across the Nile Bridge) ---
        WorldBuildingBox(
            id = "tanta_mosque", x = -26f, z = -176f, width = 22f, depth = 18f, height = 14f,
            style = BuildingStyle.MOSQUE_MAIN, label = "مسجد طنطا الكبير"
        ),
        WorldBuildingBox(
            id = "tanta_minaret", x = -13.5f, z = -168f, width = 3.2f, depth = 3.2f, height = 29f,
            style = BuildingStyle.MOSQUE_MINARET
        ),
        WorldBuildingBox(
            id = "gharbia_school", x = 28f, z = -176f, width = 24f, depth = 16f, height = 13f,
            style = BuildingStyle.GHARBIA_SCHOOL, label = "مدرسة الغربية الثانوية"
        ),
        WorldBuildingBox(
            id = "tanta_arabesque_1", x = -28f, z = -222f, width = 18f, depth = 14f, height = 17f,
            style = BuildingStyle.GHARBIA_ARABESQUE, label = "عمارات وسط طنطا"
        ),
        WorldBuildingBox(
            id = "tanta_arabesque_2", x = 28f, z = -222f, width = 18f, depth = 14f, height = 19f,
            style = BuildingStyle.GHARBIA_ARABESQUE
        ),
        WorldBuildingBox(
            id = "tanta_shops_e", x = 56f, z = -176f, width = 16f, depth = 12f, height = 14f,
            style = BuildingStyle.DOWNTOWN_SANDSTONE, hasAwning = true, awningColorHex = 0xFF1F6F8B.toInt(),
            label = "محلات طنطا"
        ),
        WorldBuildingBox(
            id = "tanta_shops_w", x = -56f, z = -176f, width = 16f, depth = 12f, height = 14f,
            style = BuildingStyle.SHAABI_BRICK, hasAwning = true, awningColorHex = 0xFF8E2B2B.toInt(),
            label = "سوق طنطا"
        )
    )

    val speedBumps: List<SpeedBump> = listOf(
        SpeedBump(-18f, 40f, 3.0f, 11.5f),
        SpeedBump(18f, 1f, 3.0f, 13.5f),
        SpeedBump(-24f, 1f, 3.0f, 13.5f),
        SpeedBump(0f, -69f, 13.0f, 3.0f),
        SpeedBump(-135f, 1f, 3.0f, 13.5f),
        SpeedBump(0f, -152f, 13.5f, 3.0f)
    )

    val streetLamps: List<StreetLamp> = listOf(
        // Shaabi Street
        StreetLamp(-38f, 47.5f), StreetLamp(-12f, 47.5f), StreetLamp(14f, 47.5f), StreetLamp(38f, 47.5f),
        StreetLamp(-30f, 32.5f), StreetLamp(12f, 32.5f),
        // Central Ave & Haram Road
        StreetLamp(-36f, 9.5f), StreetLamp(-12f, 9.5f), StreetLamp(12f, 9.5f), StreetLamp(36f, 9.5f),
        StreetLamp(-36f, -7.5f), StreetLamp(-12f, -7.5f), StreetLamp(12f, -7.5f), StreetLamp(36f, -7.5f),
        StreetLamp(-118f, 9.5f), StreetLamp(-146f, 9.5f), StreetLamp(-118f, -7.5f), StreetLamp(-146f, -7.5f),
        // Mosque Blvd + Nile Bridge
        StreetLamp(-8.5f, -18f), StreetLamp(8.5f, -18f), StreetLamp(-8.5f, 20f), StreetLamp(8.5f, 20f),
        StreetLamp(-8.2f, -95f), StreetLamp(8.2f, -95f), StreetLamp(-8.2f, -115f), StreetLamp(8.2f, -115f),
        // Corniche Promenade
        StreetLamp(-70f, -77.5f), StreetLamp(-50f, -77.5f), StreetLamp(-30f, -77.5f),
        StreetLamp(-10f, -77.5f), StreetLamp(10f, -77.5f), StreetLamp(30f, -77.5f),
        StreetLamp(50f, -77.5f), StreetLamp(70f, -77.5f),
        // Gharbia / Tanta
        StreetLamp(-8.5f, -162f), StreetLamp(8.5f, -162f), StreetLamp(-26f, -190f), StreetLamp(26f, -190f)
    )

    val palmTrees: List<PalmTree> = listOf(
        // Corniche palms
        PalmTree(-82f, -80.5f, 10.5f, 0.2f), PalmTree(-60f, -80.5f, 9.2f, 1.1f),
        PalmTree(-40f, -80.5f, 10.0f, 2.0f), PalmTree(-20f, -80.5f, 9.5f, 0.8f),
        PalmTree(20f, -80.5f, 10.2f, 1.5f), PalmTree(40f, -80.5f, 9.8f, 2.6f),
        PalmTree(60f, -80.5f, 10.4f, 0.4f), PalmTree(82f, -80.5f, 9.3f, 1.9f),
        // Mosque plaza palms
        PalmTree(-19f, -43f, 8.8f, 0.5f), PalmTree(19f, -43f, 9.0f, 1.7f),
        PalmTree(-16f, -14f, 7.6f, 2.2f), PalmTree(16f, -14f, 7.8f, 0.9f),
        // Central accents
        PalmTree(-40f, 13f, 7.4f, 1.3f), PalmTree(40f, 13f, 7.9f, 2.9f),
        // Giza oasis palms
        PalmTree(-160f, -12f, 9.4f, 0.6f), PalmTree(-162f, 14f, 8.9f, 1.8f), PalmTree(-182f, 20f, 9.6f, 2.3f),
        // Delta & Gharbia lush greenery
        PalmTree(-14f, -138f, 9.2f, 0.3f), PalmTree(14f, -138f, 9.5f, 1.4f),
        PalmTree(-40f, -158f, 8.8f, 2.0f), PalmTree(40f, -158f, 9.0f, 0.7f),
        PalmTree(-42f, -208f, 9.3f, 1.2f), PalmTree(42f, -208f, 8.7f, 2.5f)
    )

    // Interactive empty chairs inside "قهوة البركة" and on its outdoor veranda
    val cafeChairs: List<CafeChair> = listOf(
        // Inside cafe interior (700f, 0f)
        CafeChair("chair_in_1", CAFE_INTERIOR_X - 2.6f, CAFE_INTERIOR_Z - 1.0f, 1.57f, true),
        CafeChair("chair_in_2", CAFE_INTERIOR_X - 0.8f, CAFE_INTERIOR_Z - 1.0f, -1.57f, true),
        CafeChair("chair_in_3", CAFE_INTERIOR_X + 1.4f, CAFE_INTERIOR_Z - 1.0f, 1.57f, true),
        CafeChair("chair_in_4", CAFE_INTERIOR_X + 3.2f, CAFE_INTERIOR_Z - 1.0f, -1.57f, true),
        CafeChair("chair_in_5", CAFE_INTERIOR_X - 1.7f, CAFE_INTERIOR_Z + 1.8f, 0f, true),
        CafeChair("chair_in_6", CAFE_INTERIOR_X + 2.3f, CAFE_INTERIOR_Z + 1.8f, 0f, true),
        // Outdoor veranda chairs in front of cafe
        CafeChair("chair_out_1", -20.6f, 48.0f, 0f, false),
        CafeChair("chair_out_2", -15.4f, 48.0f, 0f, false)
    )

    // Wardrobe / Clothing Shop ("محل الحاج فريد للملابس") catalog in Egyptian Pounds (ج.م)
    val clothingCatalog: List<ClothingItem> = listOf(
        ClothingItem(
            id = "outfit_starter_overalls",
            name = "سالوبيت العمل الأزرق وكاب أحمر",
            priceEgp = 0,
            outfitStyle = OutfitStyle.MECHANIC,
            topColorHex = 0xFF2B8EC9.toInt(),
            pantsColorHex = 0xFF1E3E72.toInt(),
            capColorHex = 0xFFC62828.toInt(),
            shoeColorHex = 0xFFECEFF1.toInt(),
            hasCap = true,
            accessory = "none",
            description = "اللبس الأساسي المميز للشخصية الرئيسية مع كوتشي أبيض."
        ),
        ClothingItem(
            id = "outfit_casual_tee",
            name = "تيشيرت شبابي وجينز",
            priceEgp = 0,
            outfitStyle = OutfitStyle.CASUAL_HOODIE,
            topColorHex = 0xFF2E4D6B.toInt(),
            pantsColorHex = 0xFF222933.toInt(),
            capColorHex = 0xFF222933.toInt(),
            shoeColorHex = 0xFFD9DEE4.toInt(),
            hasCap = false,
            accessory = "watch",
            description = "إطلالة كاجوال مريحة لمشاوير وسط البلد."
        ),
        ClothingItem(
            id = "outfit_galabeya_green",
            name = "جلابية بلدي زيتوني",
            priceEgp = 450,
            outfitStyle = OutfitStyle.GALABEYA,
            topColorHex = 0xFF2B5343.toInt(),
            pantsColorHex = 0xFF1D3A2F.toInt(),
            capColorHex = 0xFFEFECE6.toInt(),
            shoeColorHex = 0xFF5D4037.toInt(),
            hasCap = false,
            accessory = "none",
            description = "جلابية مصرية أصيلة مريحة للقهوة وحي الحسين."
        ),
        ClothingItem(
            id = "outfit_galabeya_white",
            name = "جلابية العيد البيضاء",
            priceEgp = 650,
            outfitStyle = OutfitStyle.GALABEYA,
            topColorHex = 0xFFF2F0EA.toInt(),
            pantsColorHex = 0xFFE6E2D8.toInt(),
            capColorHex = 0xFFFFFFFF.toInt(),
            shoeColorHex = 0xFF6D4C41.toInt(),
            hasCap = false,
            accessory = "watch",
            description = "أنيقة ومناسبة لصلاة الجمعة ورمضان والأعياد."
        ),
        ClothingItem(
            id = "outfit_sport_teal",
            name = "ترينج رياضي تركواز",
            priceEgp = 580,
            outfitStyle = OutfitStyle.SPORT,
            topColorHex = 0xFF1F7A70.toInt(),
            pantsColorHex = 0xFF1E2A32.toInt(),
            capColorHex = 0xFF14181E.toInt(),
            shoeColorHex = 0xFFF5F5F5.toInt(),
            hasCap = true,
            accessory = "glasses",
            description = "خفيف للحركة والجري السريع في الشوارع."
        ),
        ClothingItem(
            id = "outfit_street_red",
            name = "هودي شتوي عنابي",
            priceEgp = 720,
            outfitStyle = OutfitStyle.CASUAL_HOODIE,
            topColorHex = 0xFF8B2635.toInt(),
            pantsColorHex = 0xFF202630.toInt(),
            capColorHex = 0xFFC62828.toInt(),
            shoeColorHex = 0xFFE8ECEF.toInt(),
            hasCap = true,
            accessory = "glasses",
            description = "إطلالة عصرية تناسب الكورنيش والسهرات."
        ),
        ClothingItem(
            id = "outfit_classic_suit",
            name = "بدلة كلاسيك كحلي",
            priceEgp = 1450,
            outfitStyle = OutfitStyle.CLASSIC_SUIT,
            topColorHex = 0xFF1F2B3D.toInt(),
            pantsColorHex = 0xFF151E2B.toInt(),
            capColorHex = 0xFF151E2B.toInt(),
            shoeColorHex = 0xFF111111.toInt(),
            hasCap = false,
            accessory = "watch",
            description = "بدلة رسمية للمقابلات والأفراح والمشروعات الكبرى."
        ),
        ClothingItem(
            id = "outfit_button_shirt_sand",
            name = "قميص بيج وبنطلون جينز",
            priceEgp = 380,
            outfitStyle = OutfitStyle.BUTTON_SHIRT,
            topColorHex = 0xFFD2C1A8.toInt(),
            pantsColorHex = 0xFF283A52.toInt(),
            capColorHex = 0xFF283A52.toInt(),
            shoeColorHex = 0xFF4E342E.toInt(),
            hasCap = false,
            accessory = "watch",
            description = "قميص يومي عملي ومرتب لمشاوير الشغل والكورنيش."
        ),
        ClothingItem(
            id = "outfit_button_shirt_olive",
            name = "قميص زيتوني وبنطلون أسود",
            priceEgp = 420,
            outfitStyle = OutfitStyle.BUTTON_SHIRT,
            topColorHex = 0xFF556B4F.toInt(),
            pantsColorHex = 0xFF1C2026.toInt(),
            capColorHex = 0xFF1C2026.toInt(),
            shoeColorHex = 0xFF212121.toInt(),
            hasCap = false,
            accessory = "glasses",
            description = "ستايل عصري أنيق يناسب الشباب والمقابلات اليومية."
        ),
        ClothingItem(
            id = "outfit_work_vest_amber",
            name = "سترة سائق وعمال برتقالي",
            priceEgp = 310,
            outfitStyle = OutfitStyle.WORK_VEST,
            topColorHex = 0xFFD97706.toInt(),
            pantsColorHex = 0xFF253240.toInt(),
            capColorHex = 0xFF1D4E89.toInt(),
            shoeColorHex = 0xFF263238.toInt(),
            hasCap = true,
            accessory = "watch",
            description = "سترة عملية بشرائط عاكسة للسلامة أثناء العمل والسواقة ليلاً."
        ),
        ClothingItem(
            id = "outfit_work_vest_lime",
            name = "سترة فني طرق فسفورية",
            priceEgp = 340,
            outfitStyle = OutfitStyle.WORK_VEST,
            topColorHex = 0xFFA3BE1C.toInt(),
            pantsColorHex = 0xFF1F2730.toInt(),
            capColorHex = 0xFF263238.toInt(),
            shoeColorHex = 0xFF212121.toInt(),
            hasCap = true,
            accessory = "none",
            description = "لبس فنيين وعمال الورش والمحاور الرئيسية في مصر."
        ),
        ClothingItem(
            id = "outfit_sport_navy",
            name = "طقم رياضي كحلي وأبيض",
            priceEgp = 620,
            outfitStyle = OutfitStyle.SPORT,
            topColorHex = 0xFF1A3A5F.toInt(),
            pantsColorHex = 0xFF132233.toInt(),
            capColorHex = 0xFFE53935.toInt(),
            shoeColorHex = 0xFFFAFAFA.toInt(),
            hasCap = true,
            accessory = "watch",
            description = "ملابس رياضية خفيفة ومريحة للجري والمشي على الكورنيش."
        ),
        ClothingItem(
            id = "outfit_galabeya_beige",
            name = "جلابية صعيدي بيج فاخرة",
            priceEgp = 540,
            outfitStyle = OutfitStyle.GALABEYA,
            topColorHex = 0xFFC7B293.toInt(),
            pantsColorHex = 0xFFB39D7D.toInt(),
            capColorHex = 0xFFF5F1E8.toInt(),
            shoeColorHex = 0xFF5D4037.toInt(),
            hasCap = false,
            accessory = "none",
            description = "خامة قطنية مصرية أصلية للمناسبات وجلسات القهوة الشعبية."
        )
    )

    val landmarks: List<LandmarkPin> = listOf(
        LandmarkPin("pin_cafe", "قهوة البركة (القاهرة)", District.AL_HUSSAIN_SHAABI, -18f, 48f, "cafe"),
        LandmarkPin("pin_bakery", "مخبز السعادة", District.AL_HUSSAIN_SHAABI, -33f, 48f, "shop"),
        LandmarkPin("pin_grocery", "بقالة أبو محمد", District.AL_HUSSAIN_SHAABI, 20f, 48f, "shop"),
        LandmarkPin("pin_workshop", "ورشة الأسطى حسن", District.AL_HUSSAIN_SHAABI, -61f, 21f, "workshop"),
        LandmarkPin("pin_mosque", "المسجد المملوكي", District.MOSQUE_PLAZA, 0f, -19f, "mosque"),
        LandmarkPin("pin_home", "شقتي الخاصة", District.DOWNTOWN_COMMERCIAL, 22f, 14f, "home"),
        LandmarkPin("pin_pharmacy", "صيدلية النور", District.DOWNTOWN_COMMERCIAL, -24f, -11f, "shop"),
        LandmarkPin("pin_clothes", "محل الحاج فريد للملابس", District.DOWNTOWN_COMMERCIAL, 24f, -11f, "shop"),
        LandmarkPin("pin_gas", "محطة وقود النيل", District.DOWNTOWN_COMMERCIAL, 64f, -13f, "workshop"),
        LandmarkPin("pin_corniche", "كورنيش النيل", District.NILE_CORNICHE, 0f, -79f, "corniche"),
        LandmarkPin("pin_pyramids", "أهرامات الجيزة وأبو الهول", District.GIZA_PYRAMIDS, -175f, 1f, "monument"),
        LandmarkPin("pin_haram", "شارع الهرم - الجيزة", District.GIZA_HARAM_ROAD, -130f, 1f, "road"),
        LandmarkPin("pin_bridge", "كوبري النيل - الدلتا", District.DELTA_HIGHWAY, 0f, -108f, "road"),
        LandmarkPin("pin_tanta", "الغربية - وسط طنطا", District.GHARBIA_TANTA, 0f, -199f, "city")
    )

    // Real directional CCTV cameras (with authentic blind spots!)
    val cctvCameras: List<CctvCamera> = listOf(
        CctvCamera(
            id = "cam_pharmacy", label = "كاميرا صيدلية النور",
            x = -24f, y = 4.6f, z = -12.6f,
            yawRad = 3.14159f,
            rangeMeters = 18f, fovCos = 0.50f
        ),
        CctvCamera(
            id = "cam_clothes", label = "كاميرا محل الحاج فريد",
            x = 24f, y = 4.6f, z = -12.6f,
            yawRad = 3.14159f,
            rangeMeters = 18f, fovCos = 0.50f
        ),
        CctvCamera(
            id = "cam_grocery", label = "كاميرا بقالة أبو محمد",
            x = 20f, y = 4.6f, z = 49.6f,
            yawRad = 0f,
            rangeMeters = 15f, fovCos = 0.55f
        ),
        CctvCamera(
            id = "cam_gas", label = "كاميرا محطة وقود النيل",
            x = 70f, y = 5.0f, z = -13.0f,
            yawRad = 3.14159f,
            rangeMeters = 20f, fovCos = 0.48f
        )
    )

    fun resolveDistrict(
        x: Float,
        z: Float,
        isInsideHome: Boolean,
        isDetained: Boolean = false,
        isInsideCafe: Boolean = false
    ): District = when {
        isDetained -> District.POLICE_STATION_CELL
        isInsideHome -> District.PLAYER_HOME_INTERIOR
        isInsideCafe -> District.CAFE_INTERIOR
        z <= -155f -> District.GHARBIA_TANTA
        z < NILE_WATER_START_Z -> District.DELTA_HIGHWAY
        x <= -158f -> District.GIZA_PYRAMIDS
        x < -104f -> District.GIZA_HARAM_ROAD
        z < -56f -> District.NILE_CORNICHE
        z in -56f..-10f && x in -22f..22f -> District.MOSQUE_PLAZA
        z > 12f -> District.AL_HUSSAIN_SHAABI
        else -> District.DOWNTOWN_COMMERCIAL
    }

    fun initialVehicles(): List<VehicleEntity> = listOf(
        // 1. Player's starter Tuk-Tuk Type 1 (Black & Yellow) parked right near Shaabi Street!
        VehicleEntity(
            id = "veh_tuktuk_1", type = VehicleType.TUK_TUK,
            x = -6f, z = 36.5f, yaw = -1.57f,
            colorHex = 0xFF171717.toInt(), accentHex = 0xFFF4C024.toInt(),
            isPlayerOwned = true, ownerName = "ملكية خاصة بك"
        ),
        // 2. Tuk-Tuk Type 2 (Blue & Yellow) parked near Khan arch
        VehicleEntity(
            id = "veh_tuktuk_2", type = VehicleType.TUK_TUK_BLUE,
            x = 12f, z = 36.5f, yaw = 1.57f,
            colorHex = 0xFF1464B8.toInt(), accentHex = 0xFFF4C024.toInt(),
            isPlayerOwned = false, ownerNpcId = "npc_kareem", ownerName = "كريم"
        ),
        // 3. White compact Sedan (owner: Dr. Salma)
        VehicleEntity(
            id = "veh_sedan_1", type = VehicleType.SEDAN,
            x = -24f, z = -3.8f, yaw = -1.57f,
            colorHex = 0xFFF2F4F7.toInt(), accentHex = 0xFF2B3440.toInt(),
            ownerNpcId = "npc_salma", ownerName = "د. سلمى"
        ),
        // 4. Red sporty Sedan w/ rear spoiler (owner: Mr. Hisham)
        VehicleEntity(
            id = "veh_sedan_sport_1", type = VehicleType.SEDAN_SPORT,
            x = 12f, z = 4.5f, yaw = 1.57f,
            colorHex = 0xFFC62828.toInt(), accentHex = 0xFF1B1F24.toInt(),
            ownerNpcId = "npc_hisham", ownerName = "أستاذ هشام"
        ),
        // 5. Black executive Sedan (owner: Downtown businessman)
        VehicleEntity(
            id = "veh_sedan_exec_1", type = VehicleType.SEDAN_EXEC,
            x = 28f, z = -3.8f, yaw = -1.57f,
            colorHex = 0xFF171B21.toInt(), accentHex = 0xFFC9D1DC.toInt(),
            ownerName = "شركة النيل للاستثمار"
        ),
        // 6. Silver Hatchback (owner: Nadia)
        VehicleEntity(
            id = "veh_hatchback_1", type = VehicleType.HATCHBACK_SILVER,
            x = -34f, z = 43.5f, yaw = 1.57f,
            colorHex = 0xFFB8C0C8.toInt(), accentHex = 0xFF333A45.toInt(),
            ownerNpcId = "npc_nadia", ownerName = "نادية"
        ),
        // 7. Classic Red Street Motorcycle (owner: Tarek)
        VehicleEntity(
            id = "veh_moto_1", type = VehicleType.MOTORCYCLE,
            x = -26f, z = 43.5f, yaw = -1.57f,
            colorHex = 0xFFB71C1C.toInt(), accentHex = 0xFFCFD8DC.toInt(),
            ownerNpcId = "npc_tarek", ownerName = "طارق"
        ),
        // 8. Microbus Type 1 (White with Blue stripe)
        VehicleEntity(
            id = "veh_microbus_1", type = VehicleType.MICROBUS,
            x = -3.8f, z = 17f, yaw = 0f,
            colorHex = 0xFFECEFF4.toInt(), accentHex = 0xFF1E65A7.toInt(),
            ownerName = "خط الحسين - الجيزة"
        ),
        // 9. Passenger Van Type 2 (White with Red stripe)
        VehicleEntity(
            id = "veh_van_1", type = VehicleType.PASSENGER_VAN,
            x = 49.5f, z = 18f, yaw = 3.14f,
            colorHex = 0xFFF2F4F7.toInt(), accentHex = 0xFFC62828.toInt(),
            ownerNpcId = "npc_farid", ownerName = "الحاج فريد"
        ),
        // 10. Heavy Semi-Trailer Truck (Red cab + Blue container)
        VehicleEntity(
            id = "veh_truck_1", type = VehicleType.TRUCK,
            x = -59f, z = 25f, yaw = 0f,
            colorHex = 0xFFB71C1C.toInt(), accentHex = 0xFF1D4E89.toInt(),
            ownerNpcId = "npc_hassan", ownerName = "ورشة الأسطى حسن للشحن"
        ),
        // 11. City Bus (White & Blue) along Corniche
        VehicleEntity(
            id = "veh_bus_1", type = VehicleType.BUS,
            x = 28f, z = -65.5f, yaw = 1.57f,
            colorHex = 0xFF1B5DA6.toInt(), accentHex = 0xFFF1F4F8.toInt(),
            ownerName = "هيئة النقل العام"
        ),

        // --- AI TRAFFIC VEHICLES (Cairo + Shaabi + Corniche + Haram + Nile Bridge + Tanta!) ---
        // Lane 0: Central Ave Eastbound (z = -2.2f, dir +1f)
        VehicleEntity(
            id = "ai_sedan_1", type = VehicleType.SEDAN,
            x = -58f, z = -2.2f, yaw = -1.57f, speed = 8.2f,
            colorHex = 0xFFF4F5F7.toInt(), accentHex = 0xFF2B3A4A.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = 1f, trafficLane = 0,
            ownerName = "مواطن"
        ),
        VehicleEntity(
            id = "ai_moto_central_e", type = VehicleType.MOTORCYCLE,
            x = -8f, z = -2.2f, yaw = -1.57f, speed = 9.4f,
            colorHex = 0xFFB71C1C.toInt(), accentHex = 0xFFD9E1E8.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = 1f, trafficLane = 0,
            ownerName = "موتوسيكل توصيل"
        ),
        VehicleEntity(
            id = "ai_hatch_central_e", type = VehicleType.HATCHBACK_SILVER,
            x = 44f, z = -2.2f, yaw = -1.57f, speed = 7.6f,
            colorHex = 0xFFB6C0CB.toInt(), accentHex = 0xFF2E3844.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = 1f, trafficLane = 0,
            ownerName = "سيارة خاصة"
        ),

        // Lane 1: Central Ave Westbound (z = 4.2f, dir -1f)
        VehicleEntity(
            id = "ai_taxi_1", type = VehicleType.SEDAN_SPORT,
            x = 56f, z = 4.2f, yaw = 1.57f, speed = 7.8f,
            colorHex = 0xFFEEEEEE.toInt(), accentHex = 0xFF1F1F1F.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = -1f, trafficLane = 1,
            ownerName = "تاكسي القاهرة"
        ),
        VehicleEntity(
            id = "ai_police_1", type = VehicleType.SEDAN,
            x = 12f, z = 4.2f, yaw = 1.57f, speed = 6.4f,
            colorHex = 0xFFF4F6F9.toInt(), accentHex = 0xFF123466.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = -1f, trafficLane = 1,
            isPoliceCar = true, ownerName = "دورية الشرطة المصرية"
        ),
        VehicleEntity(
            id = "ai_van_central_w", type = VehicleType.PASSENGER_VAN,
            x = -42f, z = 4.2f, yaw = 1.57f, speed = 7.0f,
            colorHex = 0xFFF2F4F7.toInt(), accentHex = 0xFFC62828.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = -1f, trafficLane = 1,
            ownerName = "فان وسط البلد"
        ),

        // Lane 2: Shaabi Street Eastbound (z = 40.5f, clears parked cars at 36.5 & 43.5)
        VehicleEntity(
            id = "ai_tuktuk_1", type = VehicleType.TUK_TUK,
            x = -48f, z = 40.5f, yaw = -1.57f, speed = 5.4f,
            colorHex = 0xFF141414.toInt(), accentHex = 0xFFF5B700.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = 1f, trafficLane = 2,
            ownerName = "توك توك الحسين"
        ),
        VehicleEntity(
            id = "ai_tuktuk_shaabi_2", type = VehicleType.TUK_TUK_BLUE,
            x = 10f, z = 40.5f, yaw = -1.57f, speed = 5.8f,
            colorHex = 0xFF1565C0.toInt(), accentHex = 0xFFF4C024.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = 1f, trafficLane = 2,
            ownerName = "توك توك خان الخليلي"
        ),
        VehicleEntity(
            id = "ai_moto_shaabi", type = VehicleType.MOTORCYCLE,
            x = 58f, z = 40.5f, yaw = -1.57f, speed = 7.2f,
            colorHex = 0xFFD32F2F.toInt(), accentHex = 0xFFE0E6EC.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = 1f, trafficLane = 2,
            ownerName = "موتوسيكل دليفري"
        ),

        // Lane 3: Nile Corniche Eastbound (z = -72f, dir +1f)
        VehicleEntity(
            id = "ai_bus_1", type = VehicleType.BUS,
            x = -46f, z = -72f, yaw = -1.57f, speed = 6.5f,
            colorHex = 0xFF1E66AA.toInt(), accentHex = 0xFFEDEDED.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = 1f, trafficLane = 3,
            ownerName = "أتوبيس الكورنيش"
        ),
        VehicleEntity(
            id = "ai_truck_corniche", type = VehicleType.TRUCK,
            x = 24f, z = -72f, yaw = -1.57f, speed = 5.6f,
            colorHex = 0xFFB71C1C.toInt(), accentHex = 0xFF1D4E89.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = 1f, trafficLane = 3,
            ownerName = "تريلا نقل النيل"
        ),

        // Lane 4: Nile Corniche Westbound (z = -66f, dir -1f)
        VehicleEntity(
            id = "ai_microbus_1", type = VehicleType.MICROBUS,
            x = 56f, z = -66f, yaw = 1.57f, speed = 7.6f,
            colorHex = 0xFFF0F2F5.toInt(), accentHex = 0xFF1E65A7.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = -1f, trafficLane = 4,
            ownerName = "ميكروباص خط الدلتا"
        ),
        VehicleEntity(
            id = "ai_sedan_corniche_w", type = VehicleType.SEDAN_SPORT,
            x = -12f, z = -66f, yaw = 1.57f, speed = 8.8f,
            colorHex = 0xFFC62828.toInt(), accentHex = 0xFF1F252E.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = -1f, trafficLane = 4,
            ownerName = "سيارة خاصة"
        ),

        // Lane 6: Haram Road Giza Westbound (z = 4.2f, dir -1f)
        VehicleEntity(
            id = "ai_tuktuk_blue_1", type = VehicleType.TUK_TUK_BLUE,
            x = -122f, z = 4.2f, yaw = 1.57f, speed = 5.6f,
            colorHex = 0xFF1565C0.toInt(), accentHex = 0xFFF5B700.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = -1f, trafficLane = 6,
            ownerName = "توك توك الهرم"
        ),
        VehicleEntity(
            id = "ai_sedan_giza", type = VehicleType.SEDAN_EXEC,
            x = -160f, z = 4.2f, yaw = 1.57f, speed = 7.9f,
            colorHex = 0xFF1A2029.toInt(), accentHex = 0xFFC5CCD6.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = -1f, trafficLane = 6,
            ownerName = "ليموزين السياحة"
        ),

        // Lane 7: Tanta / Gharbia Eastbound (z = -199f, dir +1f)
        VehicleEntity(
            id = "ai_van_tanta", type = VehicleType.PASSENGER_VAN,
            x = -24f, z = -199f, yaw = -1.57f, speed = 7.0f,
            colorHex = 0xFFF2F4F7.toInt(), accentHex = 0xFFC62828.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = 1f, trafficLane = 7,
            ownerName = "ميكروباص طنطا"
        ),
        VehicleEntity(
            id = "ai_tuktuk_tanta", type = VehicleType.TUK_TUK,
            x = 28f, z = -199f, yaw = -1.57f, speed = 5.4f,
            colorHex = 0xFF141414.toInt(), accentHex = 0xFFF5B700.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'X', trafficDirection = 1f, trafficLane = 7,
            ownerName = "توك توك طنطا"
        ),

        // Lane 8 & 9: North-South Nile Bridge <-> Delta Highway <-> Tanta (x = ±2.8f, z = -238..-62)
        VehicleEntity(
            id = "ai_bus_bridge", type = VehicleType.BUS,
            x = 2.8f, z = -102f, yaw = 0f, speed = 6.2f,
            colorHex = 0xFF2E7D32.toInt(), accentHex = 0xFFF1F4F8.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'Z', trafficDirection = -1f, trafficLane = 8,
            ownerName = "أتوبيس غرب الدلتا"
        ),
        VehicleEntity(
            id = "ai_microbus_bridge", type = VehicleType.MICROBUS,
            x = -2.8f, z = -148f, yaw = 3.14159f, speed = 7.4f,
            colorHex = 0xFFECEFF4.toInt(), accentHex = 0xFF1E65A7.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'Z', trafficDirection = 1f, trafficLane = 9,
            ownerName = "ميكروباص القاهرة - طنطا"
        ),

        // Lane 10: Eastern Market Blvd Southbound (x = 53.0f, z = -58..58) & Western Workshop Blvd Northbound (x = -47.0f)
        VehicleEntity(
            id = "ai_sedan_east_blvd", type = VehicleType.SEDAN,
            x = 53.0f, z = -26f, yaw = 3.14159f, speed = 6.8f,
            colorHex = 0xFF1E4C78.toInt(), accentHex = 0xFFD9DEE4.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'Z', trafficDirection = 1f, trafficLane = 10,
            ownerName = "سيارة خاصة"
        ),
        VehicleEntity(
            id = "ai_moto_west_blvd", type = VehicleType.MOTORCYCLE,
            x = -47.0f, z = 14f, yaw = 0f, speed = 8.4f,
            colorHex = 0xFFC62828.toInt(), accentHex = 0xFFCFD8DC.toInt(),
            isAiTraffic = true, trafficRoadAxis = 'Z', trafficDirection = -1f, trafficLane = 11,
            ownerName = "موتوسيكل"
        )
    )

    fun initialNpcs(): List<NpcEntity> = listOf(
        // --- EGYPTIAN POLICE OFFICERS ---
        NpcEntity(
            id = "npc_officer_khaled", name = "الضابط خالد", roleTitle = "ضابط شرطة - دورية وسط البلد", age = 35, birthDayOfYear = 72,
            personality = NpcPersonality.CALM,
            homeX = 0f, homeZ = -10f, workX = -8f, workZ = 10.5f,
            x = -8f, z = 10.5f, targetX = 18f, targetZ = 10.5f, yaw = 1.57f,
            activity = NpcActivity.WALKING, outfitStyle = OutfitStyle.CLASSIC_SUIT,
            topColorHex = 0xFFF3F6FA.toInt(), pantsColorHex = 0xFF182230.toInt(), skinToneHex = 0xFFC08B62.toInt(),
            hasHeadCover = true, isPoliceOfficer = true,
            friendship = 15, trust = 35, respect = 55, mood = "متيقظ",
            heightScale = 1.06f, buildScale = 1.05f, shoeColorHex = 0xFF14171A.toInt(), hasMustache = true
        ),
        NpcEntity(
            id = "npc_officer_mahmoud", name = "الأمين محمود", roleTitle = "شرطي مرور - الشارع الشعبي", age = 41, birthDayOfYear = 190,
            personality = NpcPersonality.RESERVED,
            homeX = -10f, homeZ = 33f, workX = 4f, workZ = 32.5f,
            x = 4f, z = 32.5f, targetX = -16f, targetZ = 32.5f, yaw = -1.57f,
            activity = NpcActivity.WALKING, outfitStyle = OutfitStyle.WORK_VEST,
            topColorHex = 0xFFCC9900.toInt(), pantsColorHex = 0xFF172130.toInt(), skinToneHex = 0xFFB57F58.toInt(),
            hasHeadCover = true, isPoliceOfficer = true,
            friendship = 12, trust = 30, respect = 50, mood = "يقظ",
            heightScale = 1.02f, buildScale = 1.04f, shoeColorHex = 0xFF15181C.toInt(), hasMustache = true
        ),
        // --- CAFE & SHAABI REGULARS ---
        NpcEntity(
            id = "npc_sayed", name = "عم سيد", roleTitle = "صاحب قهوة البركة", age = 56, birthDayOfYear = 44,
            personality = NpcPersonality.SOCIAL,
            homeX = -18f, homeZ = 56f, workX = -17f, workZ = 48.2f,
            x = -17f, z = 48.2f, targetX = -17f, targetZ = 48.2f, yaw = 0f,
            activity = NpcActivity.SITTING_CAFE, outfitStyle = OutfitStyle.GALABEYA,
            topColorHex = 0xFF2D5140.toInt(), skinToneHex = 0xFFAF7B54.toInt(), hasHeadCover = true,
            friendship = 35, trust = 35, respect = 45, mood = "رايق", isSitting = true,
            heightScale = 0.99f, buildScale = 1.06f, hairColorHex = 0xFF6B655E.toInt(),
            hijabColorHex = 0xFFF2EFE8.toInt(), shoeColorHex = 0xFF4A3529.toInt(), hasMustache = true
        ),
        NpcEntity(
            id = "npc_hassan", name = "الأسطى حسن", roleTitle = "ميكانيكي سيارات وتوك توك", age = 42, birthDayOfYear = 112,
            personality = NpcPersonality.GRUMPY,
            homeX = -72f, homeZ = 55f, workX = -60.5f, workZ = 21f,
            x = -60.5f, z = 21f, targetX = -60.5f, targetZ = 21f, yaw = 1.57f,
            activity = NpcActivity.WORKING, outfitStyle = OutfitStyle.MECHANIC,
            topColorHex = 0xFF284D7A.toInt(), pantsColorHex = 0xFF1E2D44.toInt(), skinToneHex = 0xFFB07E56.toInt(),
            friendship = 20, trust = 25, respect = 30, mood = "مشغول",
            heightScale = 1.03f, buildScale = 1.08f, hairColorHex = 0xFF221B16.toInt(),
            hairStyleIndex = 1, shoeColorHex = 0xFF262626.toInt(), hasBeard = true
        ),
        NpcEntity(
            id = "npc_youssef", name = "يوسف", roleTitle = "صاحبك من أيام المدرسة", age = 25, birthDayOfYear = 95,
            personality = NpcPersonality.CHEERFUL,
            homeX = 20f, homeZ = 50f, workX = -13f, workZ = 47.8f,
            x = -13f, z = 47.8f, targetX = -13f, targetZ = 47.8f, yaw = -0.3f,
            activity = NpcActivity.SITTING_CAFE, outfitStyle = OutfitStyle.BUTTON_SHIRT,
            topColorHex = 0xFFA23B32.toInt(), pantsColorHex = 0xFF2E3C4F.toInt(), skinToneHex = 0xFFC5936C.toInt(),
            friendship = 68, trust = 65, respect = 60, knowsPlayerName = true, mood = "مبسوط",
            heightScale = 1.02f, buildScale = 0.98f, hairColorHex = 0xFF1C1612.toInt(),
            hairStyleIndex = 2, shoeColorHex = 0xFFECEFF1.toInt()
        ),
        // --- WOMEN OF CAIRO, GIZA & DELTA ---
        NpcEntity(
            id = "npc_nadia", name = "نادية", roleTitle = "ابنة صاحب المخبز ومهندسة ديكور", age = 23, birthDayOfYear = 180,
            personality = NpcPersonality.CALM,
            homeX = -33f, homeZ = 52f, workX = -31.5f, workZ = 47.8f,
            x = -31.5f, z = 47.8f, targetX = -31.5f, targetZ = 47.8f, yaw = 0f,
            activity = NpcActivity.WORKING, outfitStyle = OutfitStyle.BUTTON_SHIRT,
            topColorHex = 0xFF8A4B6A.toInt(), pantsColorHex = 0xFF2E3A4D.toInt(), skinToneHex = 0xFFD4A37D.toInt(),
            hasHeadCover = true, isFemale = true, canMarry = true,
            friendship = 28, trust = 28, respect = 35, affection = 15, mood = "هادية",
            heightScale = 0.94f, buildScale = 0.92f, hijabColorHex = 0xFFD8B8B0.toInt(),
            shoeColorHex = 0xFF543C33.toInt()
        ),
        NpcEntity(
            id = "npc_salma", name = "د. سلمى", roleTitle = "صيدلانية صيدلية النور", age = 29, birthDayOfYear = 230,
            personality = NpcPersonality.CALM,
            homeX = -24f, homeZ = -19f, workX = -24f, workZ = -11.5f,
            x = -24f, z = -11.5f, targetX = -24f, targetZ = -11.5f, yaw = 3.14f,
            activity = NpcActivity.WORKING, outfitStyle = OutfitStyle.CLASSIC_SUIT,
            topColorHex = 0xFFE8EEF2.toInt(), pantsColorHex = 0xFF2C3E50.toInt(), skinToneHex = 0xFFD7A882.toInt(),
            hasHeadCover = true, isFemale = true, canMarry = true,
            friendship = 18, trust = 25, respect = 45, affection = 5, mood = "مركزة",
            heightScale = 0.95f, buildScale = 0.90f, hijabColorHex = 0xFF36556B.toInt(),
            shoeColorHex = 0xFF263238.toInt()
        ),
        NpcEntity(
            id = "npc_mona", name = "منى", roleTitle = "طالبة جامعية على الكورنيش", age = 21, birthDayOfYear = 310,
            personality = NpcPersonality.SHY,
            homeX = 30f, homeZ = -49f, workX = 8f, workZ = -81f,
            x = 8f, z = -81f, targetX = -12f, targetZ = -81f, yaw = -1.57f,
            activity = NpcActivity.AT_CORNICHE, outfitStyle = OutfitStyle.CASUAL_HOODIE,
            topColorHex = 0xFF3E6E8C.toInt(), pantsColorHex = 0xFF253242.toInt(), skinToneHex = 0xFFD9AB87.toInt(),
            hasHeadCover = true, isFemale = true, canMarry = true,
            friendship = 15, trust = 18, respect = 25, affection = 5, mood = "خجولة",
            heightScale = 0.92f, buildScale = 0.89f, hijabColorHex = 0xFFE4DDD2.toInt(),
            shoeColorHex = 0xFFECEFF1.toInt()
        ),
        NpcEntity(
            id = "npc_fatma", name = "الحاجة فاطمة", roleTitle = "تاجرة توابل في خان الخليلي", age = 53, birthDayOfYear = 102,
            personality = NpcPersonality.SOCIAL,
            homeX = 36f, homeZ = 52f, workX = 16f, workZ = 33.0f,
            x = 16f, z = 33.0f, targetX = 28f, targetZ = 33.0f, yaw = 1.57f,
            activity = NpcActivity.SHOPPING, outfitStyle = OutfitStyle.ABAYA,
            topColorHex = 0xFF1F2329.toInt(), pantsColorHex = 0xFF171A1F.toInt(), skinToneHex = 0xFFBA8760.toInt(),
            hasHeadCover = true, isFemale = true,
            friendship = 24, trust = 30, respect = 45, mood = "ودودة",
            heightScale = 0.91f, buildScale = 1.03f, hijabColorHex = 0xFF2D2D36.toInt(),
            shoeColorHex = 0xFF1D1D1D.toInt()
        ),
        NpcEntity(
            id = "npc_amira", name = "أميرة", roleTitle = "مصممة أزياء في محل الحاج فريد", age = 27, birthDayOfYear = 155,
            personality = NpcPersonality.CHEERFUL,
            homeX = 28f, homeZ = -48f, workX = 21f, workZ = -11.2f,
            x = 21f, z = -11.2f, targetX = 8f, targetZ = -11.2f, yaw = -1.57f,
            activity = NpcActivity.WALKING, outfitStyle = OutfitStyle.ABAYA,
            topColorHex = 0xFF5D2E46.toInt(), pantsColorHex = 0xFF421F31.toInt(), skinToneHex = 0xFFD2A17B.toInt(),
            hasHeadCover = true, isFemale = true, canMarry = true,
            friendship = 20, trust = 22, respect = 30, affection = 8, mood = "مبتهجة",
            heightScale = 0.96f, buildScale = 0.91f, hijabColorHex = 0xFFEAD4C4.toInt(),
            shoeColorHex = 0xFF4A2E2B.toInt()
        ),
        NpcEntity(
            id = "npc_heba", name = "هبة", roleTitle = "ممرضة تعبر شارع وسط البلد", age = 31, birthDayOfYear = 212,
            personality = NpcPersonality.BUSY,
            homeX = -22f, homeZ = 14f, workX = -14f, workZ = 10.5f,
            x = -14f, z = 10.5f, targetX = -14f, targetZ = -11f, yaw = 0f,
            activity = NpcActivity.WALKING, outfitStyle = OutfitStyle.BUTTON_SHIRT,
            topColorHex = 0xFF2F7E91.toInt(), pantsColorHex = 0xFF1F2A38.toInt(), skinToneHex = 0xFFC99872.toInt(),
            hasHeadCover = true, isFemale = true,
            friendship = 16, trust = 26, respect = 42, mood = "مستعجلة",
            heightScale = 0.94f, buildScale = 0.93f, hijabColorHex = 0xFFF2F5F7.toInt(),
            shoeColorHex = 0xFFECEFF1.toInt(), crossesStreet = true, crosswalkX = -14f
        ),
        NpcEntity(
            id = "npc_um_ahmed", name = "أم أحمد", roleTitle = "ربة منزل تتسوق بالشارع الشعبي", age = 47, birthDayOfYear = 38,
            personality = NpcPersonality.SOCIAL,
            homeX = 22f, homeZ = 52f, workX = 12f, workZ = 48.0f,
            x = 12f, z = 48.0f, targetX = 26f, targetZ = 48.0f, yaw = 1.57f,
            activity = NpcActivity.SHOPPING, outfitStyle = OutfitStyle.ABAYA,
            topColorHex = 0xFF203A43.toInt(), pantsColorHex = 0xFF16272E.toInt(), skinToneHex = 0xFFC28E66.toInt(),
            hasHeadCover = true, isFemale = true,
            friendship = 22, trust = 28, respect = 40, mood = "مشغولة بالبيت",
            heightScale = 0.93f, buildScale = 1.01f, hijabColorHex = 0xFF7B3E4C.toInt(),
            shoeColorHex = 0xFF2E221E.toInt()
        ),
        NpcEntity(
            id = "npc_reem", name = "ريم", roleTitle = "مدربة رياضة على الكورنيش", age = 24, birthDayOfYear = 274,
            personality = NpcPersonality.CHEERFUL,
            homeX = -32f, homeZ = -48f, workX = -18f, workZ = -80.5f,
            x = -18f, z = -80.5f, targetX = 6f, targetZ = -80.5f, yaw = 1.57f,
            activity = NpcActivity.AT_CORNICHE, outfitStyle = OutfitStyle.SPORT,
            topColorHex = 0xFFD96459.toInt(), pantsColorHex = 0xFF222A33.toInt(), skinToneHex = 0xFFD5A680.toInt(),
            hasHeadCover = false, isFemale = true, canMarry = true,
            friendship = 18, trust = 20, respect = 28, affection = 6, mood = "نشيطة",
            heightScale = 0.96f, buildScale = 0.90f, hairColorHex = 0xFF2E1E16.toInt(),
            hairStyleIndex = 3, shoeColorHex = 0xFFF5F5F5.toInt()
        ),
        NpcEntity(
            id = "npc_sara", name = "سارة", roleTitle = "محاسبة تعبر ميدان وسط البلد", age = 28, birthDayOfYear = 19,
            personality = NpcPersonality.CALM,
            homeX = 20f, homeZ = 14f, workX = 12f, workZ = 10.5f,
            x = 12f, z = -10.5f, targetX = 12f, targetZ = 11.5f, yaw = 3.14f,
            activity = NpcActivity.WALKING, outfitStyle = OutfitStyle.CLASSIC_SUIT,
            topColorHex = 0xFF394F6B.toInt(), pantsColorHex = 0xFF222C3A.toInt(), skinToneHex = 0xFFDAB08B.toInt(),
            hasHeadCover = true, isFemale = true,
            friendship = 14, trust = 20, respect = 34, mood = "مركزة",
            heightScale = 0.95f, buildScale = 0.92f, hijabColorHex = 0xFFC7B8A6.toInt(),
            shoeColorHex = 0xFF212121.toInt(), crossesStreet = true, crosswalkX = 12f
        ),
        NpcEntity(
            id = "npc_hoda", name = "هدى", roleTitle = "صحفية تتجول في الجيزة", age = 30, birthDayOfYear = 121,
            personality = NpcPersonality.SOCIAL,
            homeX = -126f, homeZ = 18f, workX = -148f, workZ = 10.5f,
            x = -148f, z = 10.5f, targetX = -124f, targetZ = 10.5f, yaw = 1.57f,
            activity = NpcActivity.WALKING, outfitStyle = OutfitStyle.BUTTON_SHIRT,
            topColorHex = 0xFF4F7965.toInt(), pantsColorHex = 0xFF263038.toInt(), skinToneHex = 0xFFCB9974.toInt(),
            hasHeadCover = false, isFemale = true,
            friendship = 17, trust = 22, respect = 36, mood = "فضولية",
            heightScale = 0.96f, buildScale = 0.91f, hairColorHex = 0xFF1F1612.toInt(),
            hairStyleIndex = 3, shoeColorHex = 0xFF4E342E.toInt()
        ),
        NpcEntity(
            id = "npc_maryam", name = "مريم", roleTitle = "معلمة لغة عربية في طنطا", age = 33, birthDayOfYear = 248,
            personality = NpcPersonality.CALM,
            homeX = 28f, homeZ = -218f, workX = 14f, workZ = -190f,
            x = 14f, z = -190f, targetX = -8f, targetZ = -190f, yaw = -1.57f,
            activity = NpcActivity.WALKING, outfitStyle = OutfitStyle.ABAYA,
            topColorHex = 0xFF2E3B59.toInt(), pantsColorHex = 0xFF212B42.toInt(), skinToneHex = 0xFFD4A47E.toInt(),
            hasHeadCover = true, isFemale = true,
            friendship = 20, trust = 26, respect = 45, mood = "هادئة",
            heightScale = 0.94f, buildScale = 0.95f, hijabColorHex = 0xFFE3D5C8.toInt(),
            shoeColorHex = 0xFF2D2522.toInt()
        ),
        // --- SHOPKEEPERS, DRIVERS, WORKERS & ELDERS ---
        NpcEntity(
            id = "npc_abu_mohamed", name = "أبو محمد", roleTitle = "صاحب بقالة عامة", age = 51, birthDayOfYear = 15,
            personality = NpcPersonality.SOCIAL,
            homeX = 20f, homeZ = 56f, workX = 19.5f, workZ = 48.2f,
            x = 19.5f, z = 48.2f, targetX = 19.5f, targetZ = 48.2f, yaw = 0f,
            activity = NpcActivity.WORKING, outfitStyle = OutfitStyle.GALABEYA,
            topColorHex = 0xFFDDD4C2.toInt(), skinToneHex = 0xFFBA8760.toInt(), hasHeadCover = true,
            friendship = 26, trust = 30, respect = 35, mood = "بشوش",
            heightScale = 0.98f, buildScale = 1.09f, hijabColorHex = 0xFFF4F1EA.toInt(),
            shoeColorHex = 0xFF4E342E.toInt(), hasBeard = true
        ),
        NpcEntity(
            id = "npc_farid", name = "الحاج فريد", roleTitle = "تاجر ملابس جاهزة", age = 61, birthDayOfYear = 290,
            personality = NpcPersonality.RESERVED,
            homeX = 24f, homeZ = -19f, workX = 24f, workZ = -11.5f,
            x = 24f, z = -11.5f, targetX = 24f, targetZ = -11.5f, yaw = 3.14f,
            activity = NpcActivity.WORKING, outfitStyle = OutfitStyle.CLASSIC_SUIT,
            topColorHex = 0xFF3A4454.toInt(), skinToneHex = 0xFFB8865F.toInt(),
            friendship = 12, trust = 15, respect = 30, mood = "متحفظ",
            heightScale = 0.97f, buildScale = 1.05f, hairColorHex = 0xFFA4A29E.toInt(),
            shoeColorHex = 0xFF1A1A1A.toInt(), hasMustache = true
        ),
        NpcEntity(
            id = "npc_kareem", name = "كريم", roleTitle = "سواق توك توك شاطر", age = 27, birthDayOfYear = 66,
            personality = NpcPersonality.CHEERFUL,
            homeX = 36f, homeZ = 50f, workX = -10f, workZ = 34.5f,
            x = -10f, z = 34.5f, targetX = 15f, targetZ = 34.5f, yaw = 1.57f,
            activity = NpcActivity.WALKING, outfitStyle = OutfitStyle.SPORT,
            topColorHex = 0xFF1F7A6D.toInt(), pantsColorHex = 0xFF202020.toInt(), skinToneHex = 0xFFC08C63.toInt(),
            friendship = 40, trust = 35, respect = 30, mood = "فرفوش",
            heightScale = 1.01f, buildScale = 0.96f, hairStyleIndex = 2, shoeColorHex = 0xFFECEFF1.toInt()
        ),
        NpcEntity(
            id = "npc_gamal", name = "الشيخ جمال", roleTitle = "إمام وخطيب المسجد", age = 58, birthDayOfYear = 135,
            personality = NpcPersonality.CALM,
            homeX = 0f, homeZ = -34f, workX = 0f, workZ = -19.5f,
            x = 0f, z = -19.5f, targetX = 0f, targetZ = -19.5f, yaw = 3.14f,
            activity = NpcActivity.AT_MOSQUE, outfitStyle = OutfitStyle.GALABEYA,
            topColorHex = 0xFF4A4A5A.toInt(), skinToneHex = 0xFFB8845D.toInt(), hasHeadCover = true,
            friendship = 30, trust = 50, respect = 65, mood = "هادئ",
            heightScale = 1.00f, buildScale = 1.02f, hairColorHex = 0xFF9C9891.toInt(),
            hijabColorHex = 0xFFFAF8F4.toInt(), shoeColorHex = 0xFF3E2723.toInt(), hasBeard = true
        ),
        NpcEntity(
            id = "npc_tarek", name = "طارق", roleTitle = "منسّق طلبات وتوصيل", age = 32, birthDayOfYear = 201,
            personality = NpcPersonality.BUSY,
            homeX = -30f, homeZ = -49f, workX = -2f, workZ = 10f,
            x = -2f, z = 10f, targetX = 12f, targetZ = 10f, yaw = 1.57f,
            activity = NpcActivity.WORKING, outfitStyle = OutfitStyle.WORK_VEST,
            topColorHex = 0xFFE67E22.toInt(), pantsColorHex = 0xFF2C2F36.toInt(), skinToneHex = 0xFFC28E66.toInt(),
            friendship = 22, trust = 20, respect = 25, mood = "مستعجل",
            heightScale = 1.03f, buildScale = 0.99f, hairStyleIndex = 1, shoeColorHex = 0xFFD9DEE4.toInt()
        ),
        NpcEntity(
            id = "npc_hisham", name = "أستاذ هشام", roleTitle = "وسيط عقارات ومشاريع", age = 46, birthDayOfYear = 88,
            personality = NpcPersonality.SOCIAL,
            homeX = 74f, homeZ = -49f, workX = 18f, workZ = 12f,
            x = 18f, z = 12f, targetX = 18f, targetZ = 12f, yaw = 0f,
            activity = NpcActivity.WORKING, outfitStyle = OutfitStyle.CLASSIC_SUIT,
            topColorHex = 0xFF263344.toInt(), pantsColorHex = 0xFF1A222E.toInt(), skinToneHex = 0xFFC4926B.toInt(),
            friendship = 20, trust = 22, respect = 32, mood = "عملي",
            heightScale = 1.05f, buildScale = 1.03f, shoeColorHex = 0xFF111111.toInt(), hasMustache = true
        ),
        NpcEntity(
            id = "npc_adel", name = "عادل", roleTitle = "عامل نظافة وصيانة طرق", age = 39, birthDayOfYear = 51,
            personality = NpcPersonality.CALM,
            homeX = -46f, homeZ = 52f, workX = -32f, workZ = 10.5f,
            x = -32f, z = 10.5f, targetX = -32f, targetZ = -11f, yaw = 0f,
            activity = NpcActivity.WALKING, outfitStyle = OutfitStyle.WORK_VEST,
            topColorHex = 0xFFA4BD1E.toInt(), pantsColorHex = 0xFF262E36.toInt(), skinToneHex = 0xFFAE7952.toInt(),
            friendship = 18, trust = 26, respect = 38, mood = "مجتهد",
            heightScale = 1.00f, buildScale = 1.02f, hairColorHex = 0xFF211A15.toInt(),
            shoeColorHex = 0xFF2B2B2B.toInt(), hasMustache = true, crossesStreet = true, crosswalkX = -32f
        ),
        NpcEntity(
            id = "npc_saeed", name = "عم سعيد", roleTitle = "سائق أتوبيس نقل عام", age = 49, birthDayOfYear = 302,
            personality = NpcPersonality.CHEERFUL,
            homeX = 68f, homeZ = 50f, workX = -4f, workZ = -58f,
            x = -4f, z = -58f, targetX = -4f, targetZ = -79f, yaw = 0f,
            activity = NpcActivity.WALKING, outfitStyle = OutfitStyle.BUTTON_SHIRT,
            topColorHex = 0xFF4A78A8.toInt(), pantsColorHex = 0xFF242D3B.toInt(), skinToneHex = 0xFFB58059.toInt(),
            friendship = 21, trust = 25, respect = 36, mood = "رايق",
            heightScale = 1.01f, buildScale = 1.07f, hairColorHex = 0xFF5A544E.toInt(),
            shoeColorHex = 0xFF242424.toInt(), hasMustache = true, crossesStreet = true, crosswalkX = -4f
        ),
        NpcEntity(
            id = "npc_reda", name = "عم رضا", roleTitle = "بائع ورد وجرائد على الكورنيش", age = 63, birthDayOfYear = 171,
            personality = NpcPersonality.SOCIAL,
            homeX = 74f, homeZ = -50f, workX = 24f, workZ = -80.2f,
            x = 24f, z = -80.2f, targetX = 38f, targetZ = -80.2f, yaw = 1.57f,
            activity = NpcActivity.AT_CORNICHE, outfitStyle = OutfitStyle.GALABEYA,
            topColorHex = 0xFF8C7A5F.toInt(), skinToneHex = 0xFFAC7650.toInt(), hasHeadCover = true,
            friendship = 24, trust = 34, respect = 48, mood = "سمح",
            heightScale = 0.96f, buildScale = 0.98f, hairColorHex = 0xFFBEB9B2.toInt(),
            hijabColorHex = 0xFFE8E2D5.toInt(), shoeColorHex = 0xFF4E342E.toInt(), hasBeard = true
        ),
        NpcEntity(
            id = "npc_giza_guide", name = "إبراهيم", roleTitle = "مرشد سياحي عند الأهرامات", age = 38, birthDayOfYear = 144,
            personality = NpcPersonality.SOCIAL,
            homeX = -152f, homeZ = 19f, workX = -168f, workZ = 10.5f,
            x = -168f, z = 10.5f, targetX = -158f, targetZ = 10.5f, yaw = 1.57f,
            activity = NpcActivity.WORKING, outfitStyle = OutfitStyle.BUTTON_SHIRT,
            topColorHex = 0xFF8C6239.toInt(), pantsColorHex = 0xFF3E3A36.toInt(), skinToneHex = 0xFFB8845A.toInt(),
            friendship = 18, trust = 24, respect = 36, mood = "ترحيبي",
            heightScale = 1.04f, buildScale = 1.01f, shoeColorHex = 0xFF5D4037.toInt(), hasBeard = true
        ),
        NpcEntity(
            id = "npc_tanta_merchant", name = "الحاج مصطفى", roleTitle = "تاجر حلويات في طنطا", age = 54, birthDayOfYear = 260,
            personality = NpcPersonality.CHEERFUL,
            homeX = -28f, homeZ = -222f, workX = -12f, workZ = -190f,
            x = -12f, z = -190f, targetX = -12f, targetZ = -190f, yaw = 0f,
            activity = NpcActivity.WORKING, outfitStyle = OutfitStyle.GALABEYA,
            topColorHex = 0xFF37474F.toInt(), skinToneHex = 0xFFC18E66.toInt(), hasHeadCover = true,
            friendship = 22, trust = 28, respect = 40, mood = "بشوش",
            heightScale = 1.00f, buildScale = 1.08f, hijabColorHex = 0xFFF4EFE6.toInt(),
            shoeColorHex = 0xFF3E2723.toInt(), hasBeard = true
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
            id = "prop_giza_bazaar", name = "بازار الأهرامات السياحي", district = District.GIZA_PYRAMIDS,
            x = -152f, z = -10f, price = 29000, dailyIncome = 1950,
            isHome = false, isOwned = false,
            description = "متجر هدايا وتذكارات مباشرة على طريق أهرامات الجيزة."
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
            text = "إزيك يا صاحبي! أنا قاعد مع عم سيد على قهوة البركة، تعال ادخل القهوة واقعد معانا نشرب شاي بالنعناع!",
            timeLabel = "16:20",
            actionHint = "cafe_invite"
        ),
        PhoneMessage(
            id = "msg_welcome_tarek",
            senderId = "npc_tarek",
            senderName = "طارق",
            text = "لو عايز شغل النهارده افتح الوظائف وابدأ توصيل طلبات أو نقل بضائع للجيزة والغربية.",
            timeLabel = "15:45",
            actionHint = "job_offer"
        )
    )
}
