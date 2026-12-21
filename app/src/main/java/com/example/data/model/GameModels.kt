package com.example.data.model

import kotlin.math.PI

enum class GameScreen {
    TITLE,
    PLAYING,
    PAUSED,
    CHARACTER_CUSTOMIZE,
    WORLD_MAP,
    SETTINGS,
    HELP
}

enum class InGameModal {
    NONE,
    PHONE,
    PROPERTIES,
    VEHICLES,
    JOBS,
    CALENDAR,
    RELATIONS,
    DIALOGUE,
    FAMILY,
    JUSTICE
}

enum class CameraMode(val arabicLabel: String) {
    THIRD_PERSON("منظور ثالث"),
    FIRST_PERSON("منظور أول"),
    HOOD_DRIVE("كاميرا قيادة")
}

enum class GraphicsQuality(
    val arabicLabel: String,
    val drawDistance: Float,
    val maxActiveNpcs: Int,
    val showShadows: Boolean,
    val showLanternGlow: Boolean,
    val detailBuildings: Boolean
) {
    LOW("منخفض", 85f, 6, false, false, false),
    MEDIUM("متوسط", 125f, 10, true, true, true),
    HIGH("مرتفع", 170f, 14, true, true, true),
    ULTRA("فائق", 220f, 16, true, true, true)
}

enum class District(val arabicName: String) {
    AL_HUSSAIN_SHAABI("الشارع الشعبي - حي الحسين"),
    MOSQUE_PLAZA("ميدان المسجد المملوكي"),
    DOWNTOWN_COMMERCIAL("وسط البلد التجاري"),
    NILE_CORNICHE("كورنيش النيل (طابع الإسكندرية)"),
    PLAYER_HOME_INTERIOR("داخل الشقة الخاصة"),
    POLICE_STATION_CELL("قسم الشرطة - غرفة الاحتجاز")
}

enum class CrimeType(
    val arabicName: String,
    val severity: Int,           // 1..4
    val baseSentenceSec: Float,  // real seconds in detention
    val fineEgp: Int,
    val repPenalty: Int
) {
    THEFT("سرقة بضائع من محل", 2, 28f, 450, 12),
    FRAUD("احتيال وغش في معاملة", 2, 25f, 400, 10),
    ASSAULT("اعتداء على مواطن", 3, 40f, 700, 18),
    VANDALISM("إتلاف ممتلكات عامة أو مركبة", 1, 20f, 300, 8),
    RECKLESS_DRIVING("قيادة متهورة وتصادم", 1, 18f, 250, 6)
}

enum class EvidenceSource(val arabicLabel: String) {
    POLICE_EYEWITNESS("مشاهدة مباشرة من شرطي"),
    CIVILIAN_WITNESS("بلاغ شاهد عيان"),
    CCTV_FOOTAGE("تسجيل كاميرا مراقبة")
}

enum class ReportStatus(val arabicLabel: String) {
    PENDING_REVIEW("قيد المراجعة"),
    ACTIVE_WARRANT("مذكرة ضبط نشطة"),
    DISMISSED("لا يوجد دليل كافٍ"),
    RESOLVED("تم التنفيذ وإغلاق البلاغ")
}

enum class WantedStatus(val arabicLabel: String) {
    CLEAR("سجل سليم"),
    UNDER_INVESTIGATION("قيد التحقيق"),
    WARRANT_ACTIVE("مطلوب للتحقيق"),
    BEING_PURSUED("مطاردة شرطة مباشرة")
}

data class CctvCamera(
    val id: String,
    val label: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val yawRad: Float,      // direction camera faces (0 = -Z)
    val rangeMeters: Float,
    val fovCos: Float       // cos(halfAngle)
)

data class PoliceReport(
    val id: String,
    val crimeType: CrimeType,
    val summary: String,
    val reporterId: String?,
    val reporterName: String,
    val targetNpcId: String? = null,
    val x: Float,
    val z: Float,
    val dayStamp: Int,
    val timeLabel: String,
    val source: EvidenceSource,
    val identifiedPlayer: Boolean,
    val status: ReportStatus
)

data class CctvRecording(
    val id: String,
    val cameraId: String,
    val cameraLabel: String,
    val crimeType: CrimeType,
    val targetNpcId: String? = null,
    val x: Float,
    val z: Float,
    val dayStamp: Int,
    val timeLabel: String,
    val playerClarity: Float, // 0..1
    val reviewCountdownSec: Float,
    val reviewed: Boolean = false,
    val identifiedPlayer: Boolean = false
)

data class DetentionState(
    val isDetained: Boolean = false,
    val reason: String = "",
    val crimeType: CrimeType? = null,
    val evidenceSummary: String = "",
    val remainingSeconds: Float = 0f,
    val totalSeconds: Float = 0f,
    val fineAmount: Int = 0,
    val reportId: String? = null
)

enum class VehicleType(
    val arabicName: String,
    val maxSpeed: Float,       // m/s (scaled for fun & realism)
    val acceleration: Float,   // m/s^2
    val brakePower: Float,     // m/s^2
    val mass: Float,           // affects bounce/inertia
    val turnRate: Float,       // rad/s
    val length: Float,
    val width: Float,
    val height: Float,
    val buyPrice: Int,
    val basePitchHz: Float,
    val description: String
) {
    SEDAN("سيارة سيدان", 26f, 10.5f, 16f, 1.3f, 2.2f, 4.4f, 1.9f, 1.45f, 12000, 68f, "متوازنة ومريحة لشوارع وسط البلد والكورنيش"),
    TUK_TUK("توك توك", 15f, 9.0f, 14f, 0.55f, 3.6f, 2.6f, 1.45f, 1.85f, 4500, 95f, "سريع الالتفاف في الحواري والشوارع الشعبية"),
    MICROBUS("ميكروباص", 20f, 6.8f, 12f, 2.2f, 1.65f, 5.2f, 2.15f, 2.35f, 18000, 52f, "عملي للرحلات والمشاوير الثقيلة"),
    MOTORCYCLE("تروسيكل / موتوسيكل", 30f, 14.5f, 18f, 0.35f, 3.2f, 2.15f, 0.92f, 1.28f, 6000, 128f, "خفيف وسريع مع كشاف دائري وسوست أمامية وميلان واقعي"),
    TRUCK("عربية نقل", 17f, 5.2f, 10f, 3.5f, 1.35f, 6.0f, 2.35f, 2.65f, 22000, 44f, "قوية وثقيلة لتوصيل البضائع والمشاريع"),
    BUS("أتوبيس المدينة", 16f, 4.5f, 9f, 4.8f, 1.15f, 8.6f, 2.55f, 3.05f, 35000, 38f, "أضخم مركبة في الشارع مع صوت محرك ديزل عميق")
}

enum class OutfitStyle(val arabicLabel: String) {
    CASUAL_HOODIE("كاجوال وهودي"),
    GALABEYA("جلابية مصرية"),
    CLASSIC_SUIT("بدلة رسمية"),
    MECHANIC("أفرول ورشة"),
    SPORT("رياضي مريح")
}

enum class NpcPersonality(val arabicLabel: String) {
    SOCIAL("اجتماعي وودود"),
    SHY("خجول وهادئ"),
    GRUMPY("عصبي وسريع الانفعال"),
    CHEERFUL("مرح وصاحب نكتة"),
    CALM("حكيم وصبور"),
    BUSY("مشغول دايماً"),
    RESERVED("حذر من الغرباء")
}

enum class NpcActivity(val arabicLabel: String) {
    WORKING("في الشغل"),
    WALKING("يتمشى في الشارع"),
    SITTING_CAFE("قاعد على القهوة"),
    AT_MOSQUE("عند المسجد"),
    AT_CORNICHE("على الكورنيش"),
    SHOPPING("بيتسوق"),
    RESTING_HOME("مرتاح في البيت"),
    TALKING("يتحدث")
}

enum class JobType(
    val arabicName: String,
    val description: String,
    val baseReward: Int,
    val durationHint: String
) {
    DELIVERY("توصيل طلبات", "استلم الطلب من مخبز السعادة ووصله للعميل في الميدان أو الكورنيش", 260, "دقيقتان"),
    TUK_TUK_FARE("مشوار توصيلة", "خد مركبة أو توك توك ووصل الركاب للوجهة المطلوبة", 340, "3 دقائق"),
    WORKSHOP_REPAIR("مساعد في الورشة", "ساعد الأسطى حسن في فحص وتظبيط المركبات عند الورشة", 420, "تفاعل مباشر"),
    CAFE_SERVICE("مساعدة في القهوة", "ساعد عم سيد في تحضير الطلبات وتوزيع الشاي والقهوة", 220, "تفاعل سريع")
}

enum class FurnitureType(
    val arabicName: String,
    val cost: Int,
    val description: String
) {
    SOFA_SET("طقم أنتريه فاخر", 1800, "كنب مريح باللون البيج والذهبي في الصالة"),
    SMART_TV("شاشة تلفزيون كبيرة", 2400, "تلفزيون عريض مع عرض مباشر داخل الشقة"),
    ORIENTAL_RUG("سجادة شرقية فاخرة", 900, "سجادة بنقوش مصرية دافئة وسط الصالة"),
    CHANDELIER("نجفة نحاس شرقية", 1400, "إضاءة دافئة تزيّن سقف الشقة ليلاً"),
    AIR_CONDITIONER("تكييف سبليت", 2100, "يقلل الإرهاق عند الراحة والنوم في البيت"),
    BOOKSHELF("مكتبة وديكورات", 1100, "رفوف كتب ونباتات منزلية تزيد راحة المكان")
}

enum class SeasonEvent(val arabicName: String, val isRamadan: Boolean = false, val isEid: Boolean = false) {
    NONE("يوم عادي"),
    RAMADAN("شهر رمضان المبارك", isRamadan = true),
    EID_FITR("عيد الفطر المبارك", isEid = true),
    EID_ADHA("عيد الأضحى المبارك", isEid = true),
    SHAM_EL_NESSIM("شم النسيم والربيع"),
    NEW_YEAR("بداية سنة جديدة")
}

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f)

data class PlayerAppearance(
    val name: String = "أحمد",
    val outfitStyle: OutfitStyle = OutfitStyle.CASUAL_HOODIE,
    val topColorHex: Int = 0xFF1F2A38.toInt(),
    val pantsColorHex: Int = 0xFF2F4F75.toInt(),
    val skinToneHex: Int = 0xFFC6936B.toInt(),
    val hasCap: Boolean = false,
    val age: Int = 24
)

data class PlayerState(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 26f,
    val yaw: Float = 0f, // radians; 0 faces -Z (toward Mosque/Downtown)
    val speed: Float = 0f,
    val velocityY: Float = 0f,
    val isGrounded: Boolean = true,
    val isSprinting: Boolean = false,
    val isInsideHome: Boolean = false,
    val cash: Int = 1800,
    val reputation: Int = 15, // 0..100
    val fatigue: Float = 10f, // 0..100 (high = tired)
    val energy: Float = 100f,
    val walkCycle: Float = 0f,
    val currentVehicleId: String? = null,
    val ownedVehicleIds: Set<String> = setOf("veh_tuktuk_1"),
    val appearance: PlayerAppearance = PlayerAppearance(),
    val currentDistrict: District = District.AL_HUSSAIN_SHAABI,
    val partnerNpcId: String? = null,
    val isMarried: Boolean = false,
    val childrenNames: List<String> = emptyList(),
    val lastSalaryDay: Int = 0
)

data class VehicleEntity(
    val id: String,
    val type: VehicleType,
    val x: Float,
    val z: Float,
    val yaw: Float,
    val speed: Float = 0f,
    val steerAngle: Float = 0f,
    val pitchTilt: Float = 0f,
    val rollTilt: Float = 0f,
    val wheelRotation: Float = 0f,
    val colorHex: Int,
    val accentHex: Int = 0xFF111111.toInt(),
    val isPlayerOwned: Boolean = false,
    val isAiTraffic: Boolean = false,
    val trafficLane: Int = 0,
    val trafficDirection: Float = 1f,
    val trafficRoadAxis: Char = 'X', // 'X' or 'Z'
    val lightsOn: Boolean = false,
    val brakeActive: Boolean = false,
    val suspensionOffset: Float = 0f,
    val isPoliceCar: Boolean = false
)

data class MemoryEntry(
    val dayStamp: Int,
    val text: String,
    val sentiment: Int // -2..+2
)

data class NpcEntity(
    val id: String,
    val name: String,
    val roleTitle: String,
    val age: Int,
    val birthDayOfYear: Int,
    val personality: NpcPersonality,
    val homeX: Float,
    val homeZ: Float,
    val workX: Float,
    val workZ: Float,
    val x: Float,
    val z: Float,
    val targetX: Float,
    val targetZ: Float,
    val yaw: Float = 0f,
    val walkCycle: Float = 0f,
    val activity: NpcActivity = NpcActivity.WORKING,
    val outfitStyle: OutfitStyle = OutfitStyle.GALABEYA,
    val topColorHex: Int = 0xFF3E5A4C.toInt(),
    val pantsColorHex: Int = 0xFF2B2B2B.toInt(),
    val skinToneHex: Int = 0xFFBF8A63.toInt(),
    val hasHeadCover: Boolean = false,
    val isFemale: Boolean = false,
    val canMarry: Boolean = false,
    val isPoliceOfficer: Boolean = false,
    val refusesTrade: Boolean = false,
    val friendship: Int = 15, // 0..100
    val trust: Int = 15,      // 0..100
    val respect: Int = 20,    // 0..100
    val affection: Int = 0,   // 0..100
    val mood: String = "رايق",
    val knowsPlayerName: Boolean = false,
    val memories: List<MemoryEntry> = emptyList(),
    val lastGreetingBubble: String? = null,
    val bubbleTimer: Float = 0f,
    val isSitting: Boolean = false
)

data class PhoneMessage(
    val id: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val timeLabel: String,
    val isFromPlayer: Boolean = false,
    val isRead: Boolean = false,
    val actionHint: String? = null // e.g., "cafe_invite", "job_offer"
)

data class PropertyInfo(
    val id: String,
    val name: String,
    val district: District,
    val x: Float,
    val z: Float,
    val price: Int,
    val dailyIncome: Int,
    val isHome: Boolean,
    val isOwned: Boolean,
    val description: String,
    val hiredWorkers: Int = 0
)

data class ActiveMission(
    val id: String,
    val title: String,
    val description: String,
    val jobType: JobType?,
    val targetX: Float,
    val targetZ: Float,
    val rewardCash: Int,
    val rewardRep: Int,
    val phaseLabel: String = "اتجه إلى العلامة الذهبية",
    val stage: Int = 0 // 0=go to pickup, 1=go to dropoff
)

data class CalendarState(
    val day: Int = 14,
    val month: Int = 3,
    val year: Int = 2026,
    val dayOfWeekIndex: Int = 5, // 0=الأحد .. 6=السبت
    val hour: Float = 16.5f,     // starts at gorgeous Golden Hour 4:30 PM!
    val totalDaysElapsed: Int = 1,
    val ramadanModeOverride: Boolean? = null // lets player test Ramadan decorations anytime or follow calendar
) {
    val arabicWeekdays: List<String>
        get() = listOf("الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")

    val arabicMonths: List<String>
        get() = listOf(
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
        )

    val weekdayName: String get() = arabicWeekdays[dayOfWeekIndex.mod(7)]
    val monthName: String get() = arabicMonths[(month - 1).mod(12)]
    val dayOfYear: Int get() = ((month - 1) * 30 + day).coerceIn(1, 360)

    val isNight: Boolean get() = hour < 5.5f || hour >= 18.8f
    val isDuskOrDawn: Boolean get() = (hour in 5.2f..6.8f) || (hour in 17.0f..19.2f)

    val formattedTime: String
        get() {
            val h = hour.toInt().mod(24)
            val m = ((hour - hour.toInt()) * 60f).toInt().coerceIn(0, 59)
            return "%02d:%02d".format(h, m)
        }

    val currentEvent: SeasonEvent
        get() = when {
            ramadanModeOverride == true -> SeasonEvent.RAMADAN
            month == 3 && day in 1..30 -> SeasonEvent.RAMADAN
            month == 4 && day in 1..4 -> SeasonEvent.EID_FITR
            month == 4 && day == 13 -> SeasonEvent.SHAM_EL_NESSIM
            month == 6 && day in 15..19 -> SeasonEvent.EID_ADHA
            month == 1 && day == 1 -> SeasonEvent.NEW_YEAR
            else -> SeasonEvent.NONE
        }
}

data class GameSettings(
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val masterVolume: Float = 0.75f,
    val vehicleVolume: Float = 0.8f,
    val ambientVolume: Float = 0.6f,
    val cameraSensitivity: Float = 1.0f,
    val invertY: Boolean = false,
    val muted: Boolean = false
)

data class DialogueSession(
    val npcId: String,
    val npcMessage: String,
    val lastPlayerMessage: String? = null,
    val quickReplies: List<DialogueOption> = emptyList()
)

data class DialogueOption(
    val id: String,
    val label: String
)

data class WorldBuildingBox(
    val id: String,
    val x: Float,       // center X
    val z: Float,       // center Z
    val width: Float,   // along X
    val depth: Float,   // along Z
    val height: Float,
    val style: BuildingStyle,
    val signType: SignType = SignType.NONE,
    val signFace: Char = 'S', // 'N','S','E','W'
    val label: String = "",
    val hasAwning: Boolean = false,
    val awningColorHex: Int = 0xFF174A36.toInt(),
    val isEnterableHome: Boolean = false,
    val collides: Boolean = true
)

enum class BuildingStyle {
    DOWNTOWN_SANDSTONE,
    SHAABI_BRICK,
    CORNICHE_COASTAL,
    MOSQUE_MAIN,
    MOSQUE_MINARET,
    MARKET_STALL,
    GAS_STATION_CANOPY,
    PLAYER_BUILDING,
    KHAN_ARCH
}

enum class SignType {
    NONE,
    CAFE_EL_BARAKA,
    BAKERY_EL_SAADA,
    PHARMACY_EL_NOUR,
    GROCERY_ABU_MOHAMED,
    WORKSHOP_HASSAN,
    CLOTHES_FARID,
    GAS_NILE,
    MARKET_KHAN,
    PLAYER_HOME
}

data class SpeedBump(val x: Float, val z: Float, val width: Float, val depth: Float)

data class StreetLamp(val x: Float, val z: Float, val height: Float = 6.2f)

data class PalmTree(val x: Float, val z: Float, val height: Float = 8.5f, val phase: Float = 0f)

data class LandmarkPin(
    val id: String,
    val name: String,
    val district: District,
    val x: Float,
    val z: Float,
    val category: String // "cafe", "mosque", "home", "shop", "workshop", "corniche", "market"
)

data class HudToast(val text: String, val id: Long = System.nanoTime())

data class GameUiState(
    val screen: GameScreen = GameScreen.TITLE,
    val activeModal: InGameModal = InGameModal.NONE,
    val player: PlayerState = PlayerState(),
    val calendar: CalendarState = CalendarState(),
    val cameraMode: CameraMode = CameraMode.THIRD_PERSON,
    val settings: GameSettings = GameSettings(),
    val vehicles: List<VehicleEntity> = emptyList(),
    val npcs: List<NpcEntity> = emptyList(),
    val properties: List<PropertyInfo> = emptyList(),
    val ownedFurniture: Set<FurnitureType> = setOf(FurnitureType.ORIENTAL_RUG),
    val messages: List<PhoneMessage> = emptyList(),
    val activeMission: ActiveMission? = null,
    val dialogue: DialogueSession? = null,
    val nearbyNpcId: String? = null,
    val nearbyVehicleId: String? = null,
    val canEnterHome: Boolean = false,
    val canExitHome: Boolean = false,
    val nearbyInteractionLabel: String? = null,
    val toast: HudToast? = null,
    val hasSavedGame: Boolean = false,
    val isSaving: Boolean = false,
    val fpsEstimate: Int = 60,
    val cameraYaw: Float = 0f,
    val cameraPitch: Float = 0.22f,
    val policeReports: List<PoliceReport> = emptyList(),
    val cctvRecordings: List<CctvRecording> = emptyList(),
    val detention: DetentionState = DetentionState(),
    val wantedStatus: WantedStatus = WantedStatus.CLEAR,
    val pursuingOfficerId: String? = null,
    val pursuitWarning: String? = null
) {
    val activeVehicle: VehicleEntity?
        get() = player.currentVehicleId?.let { vid -> vehicles.firstOrNull { it.id == vid } }

    val unreadMessageCount: Int
        get() = messages.count { !it.isRead && !it.isFromPlayer }

    val activeWarrantCount: Int
        get() = policeReports.count { it.status == ReportStatus.ACTIVE_WARRANT }
}

const val TWO_PI = (PI * 2.0).toFloat()
const val HALF_PI = (PI * 0.5).toFloat()
