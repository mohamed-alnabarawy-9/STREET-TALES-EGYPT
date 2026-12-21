package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.GameSaveRepository
import com.example.data.local.HekayatDatabase
import com.example.data.model.ActiveMission
import com.example.data.model.CameraMode
import com.example.data.model.CrimeType
import com.example.data.model.DetentionState
import com.example.data.model.District
import com.example.data.model.FurnitureType
import com.example.data.model.GameScreen
import com.example.data.model.GameSettings
import com.example.data.model.GameUiState
import com.example.data.model.GraphicsQuality
import com.example.data.model.HudToast
import com.example.data.model.InGameModal
import com.example.data.model.JobType
import com.example.data.model.NpcActivity
import com.example.data.model.NpcEntity
import com.example.data.model.OutfitStyle
import com.example.data.model.PhoneMessage
import com.example.data.model.PlayerAppearance
import com.example.data.model.PlayerState
import com.example.data.model.ReportStatus
import com.example.data.model.VehicleEntity
import com.example.data.model.VehicleType
import com.example.data.model.WantedStatus
import com.example.engine.audio.ProceduralAudioEngine
import com.example.engine.systems.NpcDialogueSystem
import com.example.engine.systems.PoliceInvestigationSystem
import com.example.engine.systems.TimeCalendarSystem
import com.example.engine.systems.VehiclePhysicsSystem
import com.example.engine.world.EgyptianWorldData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val dao by lazy { HekayatDatabase.getInstance(application).saveDao() }
    private val saveRepo by lazy { GameSaveRepository(dao) }
    val audioEngine = ProceduralAudioEngine()
    private var audioStartJob: Job? = null

    private val _uiState = MutableStateFlow(
        GameUiState(
            vehicles = EgyptianWorldData.initialVehicles(),
            npcs = EgyptianWorldData.initialNpcs(),
            properties = EgyptianWorldData.initialProperties(),
            messages = EgyptianWorldData.initialMessages()
        )
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    // High-frequency touch input vectors (read from render/sim loop without causing Compose recomposition!)
    @Volatile var moveInputX = 0f
    @Volatile var moveInputY = 0f
    @Volatile var driveThrottle = 0f
    @Volatile var driveSteer = 0f
    @Volatile var driveHandbrake = false
    @Volatile var sprintingHeld = false

    private var simAccumulator = 0f
    private var stepAudioTimer = 0f
    private var toastClearTimer = 0f
    private var autoSaveTimer = 0f
    private var proactiveMsgDay = 1

    // Internal mutable working copy updated on GL thread & pushed cleanly to StateFlow
    @Volatile var liveState: GameUiState = _uiState.value
        private set

    init {
        viewModelScope.launch(Dispatchers.IO) {
            saveRepo.hasSavedGame.collect { has ->
                updateState { it.copy(hasSavedGame = has) }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            val savedSettings = saveRepo.loadSettings()
            if (savedSettings != null) {
                audioEngine.settings = savedSettings
                updateState { it.copy(settings = savedSettings) }
            }
        }
        startAudioDelayed(600L)
    }

    fun startAudioDelayed(delayMs: Long = 500L) {
        audioStartJob?.cancel()
        audioStartJob = viewModelScope.launch(Dispatchers.IO) {
            if (delayMs > 0L) delay(delayMs)
            audioEngine.start()
        }
    }

    fun cancelAudioStart() {
        audioStartJob?.cancel()
        audioStartJob = null
    }

    private fun updateState(transform: (GameUiState) -> GameUiState) {
        _uiState.update { current ->
            val next = transform(current)
            liveState = next
            next
        }
    }

    fun startNewGame() {
        viewModelScope.launch(Dispatchers.IO) {
            saveRepo.clearAllProgress()
        }
        val freshPlayer = PlayerState(
            x = -2f, y = 0f, z = 29f, yaw = 0.25f,
            cash = 1800,
            appearance = liveState.player.appearance
        )
        updateState {
            GameUiState(
                screen = GameScreen.PLAYING,
                player = freshPlayer,
                vehicles = EgyptianWorldData.initialVehicles(),
                npcs = EgyptianWorldData.initialNpcs(),
                properties = EgyptianWorldData.initialProperties(),
                messages = EgyptianWorldData.initialMessages(),
                settings = it.settings,
                hasSavedGame = false,
                toast = HudToast("أهلاً بيك في حكاية شارع! استكشف حي الحسين وقهوة البركة")
            )
        }
        toastClearTimer = 4.5f
        saveProgress()
    }

    fun continueSavedGame() {
        viewModelScope.launch(Dispatchers.IO) {
            val snap = saveRepo.loadSnapshot() ?: run {
                startNewGame()
                return@launch
            }
            val mergedNpcs = EgyptianWorldData.initialNpcs().map { base ->
                val ov = snap.npcOverrides[base.id] ?: return@map base
                base.copy(
                    friendship = ov.friendship,
                    trust = ov.trust,
                    respect = ov.respect,
                    affection = ov.affection,
                    mood = ov.mood,
                    knowsPlayerName = ov.knowsPlayerName,
                    age = ov.age,
                    refusesTrade = ov.refusesTrade,
                    memories = GameSaveRepository.parseMemories(ov.memoriesSerialized)
                )
            }
            val mergedProps = EgyptianWorldData.initialProperties().map { p ->
                p.copy(
                    isOwned = p.isOwned || p.id in snap.ownedPropertyIds,
                    hiredWorkers = snap.hiredWorkersMap[p.id] ?: 0
                )
            }
            val restoredSettings = snap.settings ?: liveState.settings
            audioEngine.settings = restoredSettings
            val restoredPlayer = if (snap.detention.isDetained) {
                snap.player.copy(
                    x = EgyptianWorldData.POLICE_STATION_X,
                    z = EgyptianWorldData.POLICE_STATION_Z,
                    isInsideHome = false,
                    currentVehicleId = null,
                    speed = 0f,
                    currentDistrict = District.POLICE_STATION_CELL
                )
            } else {
                snap.player
            }
            val restoreToast = if (snap.detention.isDetained) {
                "تم استعادة حالتك: ما زلت محتجزًا (${snap.detention.remainingSeconds.toInt()} ث متبقية)"
            } else {
                "تم استعادة حفظك بنجاح! نورت الشارع من تاني"
            }
            updateState {
                it.copy(
                    screen = GameScreen.PLAYING,
                    activeModal = InGameModal.NONE,
                    player = restoredPlayer,
                    calendar = snap.calendar,
                    npcs = mergedNpcs,
                    properties = mergedProps,
                    ownedFurniture = snap.ownedFurniture,
                    messages = snap.messages.ifEmpty { EgyptianWorldData.initialMessages() },
                    policeReports = snap.policeReports,
                    cctvRecordings = snap.cctvRecordings,
                    detention = snap.detention,
                    wantedStatus = snap.wantedStatus,
                    pursuingOfficerId = null,
                    pursuitWarning = if (snap.wantedStatus != WantedStatus.CLEAR && !snap.detention.isDetained) snap.wantedStatus.arabicLabel else null,
                    settings = restoredSettings,
                    toast = HudToast(restoreToast)
                )
            }
            toastClearTimer = 4.0f
        }
    }

    fun saveProgress(showToast: Boolean = false) {
        val s = liveState
        if (s.isSaving) return
        updateState { it.copy(isSaving = true) }
        viewModelScope.launch(Dispatchers.IO) {
            saveRepo.saveFullState(
                player = s.player,
                calendar = s.calendar,
                npcs = s.npcs,
                properties = s.properties,
                ownedFurniture = s.ownedFurniture,
                messages = s.messages,
                settings = s.settings,
                policeReports = s.policeReports,
                cctvRecordings = s.cctvRecordings,
                detention = s.detention,
                wantedStatus = s.wantedStatus
            )
            updateState {
                it.copy(
                    isSaving = false,
                    hasSavedGame = true,
                    toast = if (showToast) HudToast("تم حفظ تقدمك محلياً بنجاح") else it.toast
                )
            }
            if (showToast) toastClearTimer = 2.8f
        }
    }

    /** Called every GL frame; runs smooth deterministic simulation while keeping Compose silky! */
    fun stepSimulation(dt: Float, fps: Int) {
        val st = liveState
        if (st.screen != GameScreen.PLAYING || st.activeModal == InGameModal.DIALOGUE) {
            audioEngine.inVehicleType = null
            audioEngine.vehicleSpeedRatio = 0f
            return
        }

        // Advance continuous day/night cycle
        val (newCal, dayChanged) = TimeCalendarSystem.advance(st.calendar, dt)
        var player = st.player
        var properties = st.properties
        var messages = st.messages
        var npcs = st.npcs
        var vehicles = st.vehicles
        var activeMission = st.activeMission
        var toast = st.toast
        var policeReports = st.policeReports
        var cctvRecordings = st.cctvRecordings
        var detention = st.detention
        var wantedStatus = st.wantedStatus
        var pursuingOfficerId = st.pursuingOfficerId
        var pursuitWarning = st.pursuitWarning

        // Sync audio engine
        val curVeh = player.currentVehicleId?.let { vid -> vehicles.firstOrNull { it.id == vid } }
        audioEngine.inVehicleType = curVeh?.type
        audioEngine.vehicleSpeedRatio = if (curVeh != null) abs(curVeh.speed) / curVeh.type.maxSpeed else 0f
        audioEngine.isNight = newCal.isNight

        // Tick CCTV delayed reviews even while moving or detained
        val (revRecs, revReports, revWanted) = PoliceInvestigationSystem.tickCameraReviews(
            cctvRecordings, policeReports, wantedStatus, dt
        )
        if (revWanted != wantedStatus && revWanted == WantedStatus.WARRANT_ACTIVE) {
            toast = HudToast("تم مراجعة تسجيل الكاميرا وصدرت مذكرة ضبط بحقك!")
            toastClearTimer = 4.5f
        }
        cctvRecordings = revRecs
        policeReports = revReports
        wantedStatus = revWanted

        // Toast auto-clear
        if (toast != null) {
            toastClearTimer -= dt
            if (toastClearTimer <= 0f) toast = null
        }

        // Auto-save every 45 seconds
        autoSaveTimer += dt
        if (autoSaveTimer >= 45f) {
            autoSaveTimer = 0f
            saveProgress(false)
        }

        // Daily cycle events (business income, aging, proactive friend messages, birthday reminder!)
        if (dayChanged) {
            val dailyEarn = properties.filter { it.isOwned }.sumOf { it.dailyIncome + it.hiredWorkers * 180 }
            if (dailyEarn > 0) {
                player = player.copy(cash = player.cash + dailyEarn)
                toast = HudToast("أرباح مشاريعك اليومية: +$dailyEarn ج.م")
                toastClearTimer = 4f
            }
            // Annual aging check on New Year
            if (newCal.day == 1 && newCal.month == 1) {
                player = player.copy(appearance = player.appearance.copy(age = player.appearance.age + 1))
                npcs = npcs.map { it.copy(age = it.age + 1) }
            }
            // Proactive NPC message on day transitions
            if (newCal.totalDaysElapsed > proactiveMsgDay) {
                proactiveMsgDay = newCal.totalDaysElapsed
                val sender = if (player.isMarried) npcs.firstOrNull { it.id == player.partnerNpcId } else npcs.firstOrNull { it.id == "npc_youssef" }
                if (sender != null) {
                    val txt = if (player.isMarried) {
                        "حمد الله ع السلامة يا ${player.appearance.name}، متتأخرش بالليل علشان نتعشى سوا في البيت!"
                    } else if (newCal.currentEvent.isRamadan) {
                        "رمضان كريم يا صاحبي! نتجمع بعد التراويح عند عم سيد في قهوة البركة؟"
                    } else {
                        "إزيك يا ${player.appearance.name}؟ وحشتني القعدة، لو فاضي عدي عليا نشرب شاي!"
                    }
                    val newMsg = PhoneMessage(
                        id = "msg_day_${newCal.totalDaysElapsed}",
                        senderId = sender.id,
                        senderName = sender.name,
                        text = txt,
                        timeLabel = newCal.formattedTime,
                        actionHint = "cafe_invite"
                    )
                    messages = (listOf(newMsg) + messages).take(40)
                }
            }
        }

        // Player fatigue slowly builds when awake (faster late at night!)
        val fatigueRate = if (newCal.hour in 0f..5f) 0.48f else 0.14f
        player = player.copy(
            fatigue = (player.fatigue + fatigueRate * dt).coerceIn(0f, 100f),
            energy = (100f - player.fatigue).coerceIn(0f, 100f)
        )

        // Detention mode: keep player in Police Station holding cell and count down sentence
        if (detention.isDetained) {
            player = updateDetainedPlayer(player, st.cameraYaw, dt)
            val rem = (detention.remainingSeconds - dt).coerceAtLeast(0f)
            if (rem <= 0f) {
                detention = DetentionState(isDetained = false)
                policeReports = policeReports.map {
                    if (it.status == ReportStatus.ACTIVE_WARRANT) it.copy(status = ReportStatus.RESOLVED) else it
                }
                wantedStatus = WantedStatus.CLEAR
                pursuingOfficerId = null
                pursuitWarning = null
                player = player.copy(
                    x = EgyptianWorldData.POLICE_RELEASE_OUTSIDE_X,
                    z = EgyptianWorldData.POLICE_RELEASE_OUTSIDE_Z,
                    yaw = 3.14f,
                    isInsideHome = false,
                    currentVehicleId = null,
                    speed = 0f,
                    currentDistrict = EgyptianWorldData.resolveDistrict(
                        EgyptianWorldData.POLICE_RELEASE_OUTSIDE_X,
                        EgyptianWorldData.POLICE_RELEASE_OUTSIDE_Z,
                        isInsideHome = false,
                        isDetained = false
                    )
                )
                toast = HudToast("انتهت مدة الاحتجاز — تم الإفراج عنك أمام ميدان المسجد")
                toastClearTimer = 4.5f
                saveProgress(false)
            } else {
                detention = detention.copy(remainingSeconds = rem)
            }
        } else {
            // Move active player vehicle OR on-foot player
            if (curVeh != null) {
                val (updatedV, collided) = VehiclePhysicsSystem.updatePlayerVehicle(
                    curVeh, driveThrottle, driveSteer, driveHandbrake, newCal.isNight, dt
                )
                vehicles = vehicles.map { if (it.id == updatedV.id) updatedV else it }
                player = player.copy(
                    x = updatedV.x,
                    z = updatedV.z,
                    yaw = updatedV.yaw,
                    speed = abs(updatedV.speed),
                    currentDistrict = EgyptianWorldData.resolveDistrict(updatedV.x, updatedV.z, false)
                )
                if (collided && abs(curVeh.speed) > 9.5f) {
                    val eval = PoliceInvestigationSystem.evaluateCrime(
                        crime = CrimeType.RECKLESS_DRIVING,
                        crimeX = updatedV.x,
                        crimeZ = updatedV.z,
                        player = player,
                        npcs = npcs,
                        calendar = newCal,
                        existingReports = policeReports,
                        existingRecordings = cctvRecordings,
                        currentWanted = wantedStatus
                    )
                    npcs = eval.updatedNpcs
                    policeReports = eval.newReports
                    cctvRecordings = eval.newRecordings
                    wantedStatus = eval.wantedStatus
                    if (eval.witnessedByPoliceId != null) pursuingOfficerId = eval.witnessedByPoliceId
                    if (eval.repDelta != 0) {
                        player = player.copy(reputation = (player.reputation + eval.repDelta).coerceIn(0, 100))
                    }
                    toast = HudToast(
                        if (eval.witnessedByPoliceId != null || eval.witnessedByCivilians.isNotEmpty() || eval.capturedByCameras.isNotEmpty())
                            eval.feedbackMessage
                        else
                            "خلي بالك من المباني والرصيف!"
                    )
                    toastClearTimer = 3.0f
                }
            } else {
                player = updateOnFootPlayer(player, st.cameraYaw, dt)
            }
        }

        // Update AI Traffic smoothly
        vehicles = vehicles.map { v ->
            if (v.isAiTraffic && v.id != player.currentVehicleId) {
                VehiclePhysicsSystem.updateAiTraffic(v, player.x, player.z, newCal.isNight, dt)
            } else {
                v.copy(lightsOn = newCal.isNight)
            }
        }

        // Officer pursuit & arrest AI when wanted or pursued (only outside home & not detained)
        var arrestedNow = false
        if (!detention.isDetained && !player.isInsideHome &&
            (wantedStatus == WantedStatus.BEING_PURSUED || wantedStatus == WantedStatus.WARRANT_ACTIVE)
        ) {
            val officers = npcs.filter { it.isPoliceOfficer }
            val nearestOfficer = officers.minByOrNull { hypot(it.x - player.x, it.z - player.z) }
            if (nearestOfficer != null) {
                val dist = hypot(nearestOfficer.x - player.x, nearestOfficer.z - player.z)
                val seesPlayer = PoliceInvestigationSystem.isInFieldOfView(
                    nearestOfficer.x, nearestOfficer.z, nearestOfficer.yaw,
                    player.x, player.z, PoliceInvestigationSystem.OFFICER_SIGHT_RANGE * 1.15f, -0.15f
                ) && PoliceInvestigationSystem.hasLineOfSight(
                    nearestOfficer.x, nearestOfficer.z, player.x, player.z
                )
                if (wantedStatus == WantedStatus.WARRANT_ACTIVE && seesPlayer) {
                    wantedStatus = WantedStatus.BEING_PURSUED
                    pursuingOfficerId = nearestOfficer.id
                }
                if (wantedStatus == WantedStatus.BEING_PURSUED) {
                    pursuingOfficerId = nearestOfficer.id
                    pursuitWarning = "الشرطة تطاردك (${nearestOfficer.name}) — ${dist.toInt()} م"
                    if (dist <= PoliceInvestigationSystem.ARREST_DISTANCE) {
                        arrestedNow = true
                    }
                } else {
                    pursuitWarning = "مذكرة ضبط نشطة — احذر من دوريات الشرطة"
                }
            }
        } else if (!detention.isDetained && wantedStatus == WantedStatus.UNDER_INVESTIGATION) {
            pursuitWarning = "واقعة قيد التحقيق ومراجعة الكاميرات"
        } else {
            pursuitWarning = null
            if (!detention.isDetained) pursuingOfficerId = null
        }

        // Update NPCs (lightweight AI schedule + officer pursuit steering + bubble countdown)
        npcs = npcs.map { npc ->
            if (!detention.isDetained && npc.id == pursuingOfficerId && wantedStatus == WantedStatus.BEING_PURSUED) {
                updatePursuingOfficer(npc, player.x, player.z, dt)
            } else {
                updateNpc(npc, player.x, player.z, newCal.hour, dt)
            }
        }

        if (arrestedNow) {
            val newDet = PoliceInvestigationSystem.buildDetention(policeReports)
            if (newDet.isDetained) {
                detention = newDet
                driveThrottle = 0f
                driveSteer = 0f
                driveHandbrake = false
                moveInputX = 0f
                moveInputY = 0f
                player = player.copy(
                    x = EgyptianWorldData.POLICE_STATION_X,
                    z = EgyptianWorldData.POLICE_STATION_Z,
                    yaw = 3.14f,
                    speed = 0f,
                    isInsideHome = false,
                    currentVehicleId = null,
                    currentDistrict = District.POLICE_STATION_CELL
                )
                wantedStatus = WantedStatus.WARRANT_ACTIVE
                pursuingOfficerId = null
                pursuitWarning = null
                toast = HudToast("تم احتجازك: ${newDet.reason}")
                toastClearTimer = 5f
                saveProgress(false)
            }
        }

        // Check active Mission target beacon!
        if (activeMission != null && !player.isInsideHome) {
            val dist = hypot(player.x - activeMission.targetX, player.z - activeMission.targetZ)
            if (dist < 5.5f) {
                if (activeMission.stage == 0 && activeMission.jobType == JobType.DELIVERY) {
                    activeMission = activeMission.copy(
                        stage = 1,
                        targetX = EgyptianWorldData.CORNICHE_X + 14f,
                        targetZ = EgyptianWorldData.CORNICHE_Z + 5f,
                        phaseLabel = "وصّل الطلب للعميل على كورنيش النيل"
                    )
                    toast = HudToast("استلمت الطلب! انطلق إلى العلامة عند الكورنيش")
                    toastClearTimer = 4f
                } else if (activeMission.stage == 0 && activeMission.jobType == JobType.TUK_TUK_FARE) {
                    activeMission = activeMission.copy(
                        stage = 1,
                        targetX = 24f,
                        targetZ = -11f,
                        phaseLabel = "وصّل الراكب أمام محل الحاج فريد"
                    )
                    toast = HudToast("الراكب ركب معاك! اتجه لوسط البلد")
                    toastClearTimer = 4f
                } else {
                    // Complete mission!
                    player = player.copy(
                        cash = player.cash + activeMission.rewardCash,
                        reputation = (player.reputation + activeMission.rewardRep).coerceAtMost(100)
                    )
                    toast = HudToast("أحسنت! خلصت المهمة واستلمت ${activeMission.rewardCash} ج.م")
                    toastClearTimer = 4.5f
                    activeMission = null
                    saveProgress(false)
                }
            }
        }

        // Proximity checks for crisp context action buttons!
        var nearbyNpcId: String? = null
        var bestNpcDist = 4.2f
        if (!player.isInsideHome && player.currentVehicleId == null) {
            for (n in npcs) {
                val d = hypot(player.x - n.x, player.z - n.z)
                if (d < bestNpcDist) {
                    bestNpcDist = d
                    nearbyNpcId = n.id
                }
            }
        }

        var nearbyVehId: String? = null
        var bestVehDist = 4.8f
        if (!player.isInsideHome && player.currentVehicleId == null) {
            for (v in vehicles) {
                if (v.isAiTraffic) continue
                val d = hypot(player.x - v.x, player.z - v.z)
                if (d < bestVehDist) {
                    bestVehDist = d
                    nearbyVehId = v.id
                }
            }
        }

        val canEnterHome = !player.isInsideHome && player.currentVehicleId == null &&
            hypot(player.x - EgyptianWorldData.HOME_DOOR_OUTSIDE_X, player.z - EgyptianWorldData.HOME_DOOR_OUTSIDE_Z) < 4.2f
        val canExitHome = player.isInsideHome &&
            hypot(player.x - EgyptianWorldData.HOME_INTERIOR_X, player.z - (EgyptianWorldData.HOME_INTERIOR_Z + EgyptianWorldData.HOME_INTERIOR_HALF_D - 0.8f)) < 2.8f

        val interactionLabel = when {
            canExitHome -> "خروج للشارع"
            canEnterHome -> "دخول شقتك"
            nearbyVehId != null -> "ركوب ${vehicles.firstOrNull { it.id == nearbyVehId }?.type?.arabicName ?: "المركبة"}"
            nearbyNpcId != null -> "تحدث مع ${npcs.firstOrNull { it.id == nearbyNpcId }?.name ?: ""}"
            else -> null
        }

        // Throttle Compose StateFlow emission gently while keeping liveState instant for GL
        val next = st.copy(
            player = player,
            calendar = newCal,
            vehicles = vehicles,
            npcs = npcs,
            properties = properties,
            messages = messages,
            activeMission = activeMission,
            nearbyNpcId = nearbyNpcId,
            nearbyVehicleId = nearbyVehId,
            canEnterHome = canEnterHome,
            canExitHome = canExitHome,
            nearbyInteractionLabel = interactionLabel,
            toast = toast,
            fpsEstimate = fps,
            policeReports = policeReports,
            cctvRecordings = cctvRecordings,
            detention = detention,
            wantedStatus = wantedStatus,
            pursuingOfficerId = pursuingOfficerId,
            pursuitWarning = pursuitWarning
        )
        liveState = next
        simAccumulator += dt
        if (simAccumulator >= 0.05f) { // ~20Hz HUD update, 60Hz GL render!
            simAccumulator = 0f
            _uiState.value = next
        }
        if (arrestedNow) _uiState.value = next
    }

    private fun updateDetainedPlayer(p: PlayerState, camYaw: Float, dt: Float): PlayerState {
        var x = p.x
        var z = p.z
        var yaw = p.yaw
        var walkCycle = p.walkCycle
        val mag = hypot(moveInputX, moveInputY).coerceAtMost(1f)
        if (mag > 0.08f) {
            val fwdX = -sin(camYaw)
            val fwdZ = -cos(camYaw)
            val rightX = cos(camYaw)
            val rightZ = -sin(camYaw)
            val dx = fwdX * moveInputY + rightX * moveInputX
            val dz = fwdZ * moveInputY + rightZ * moveInputX
            val len = hypot(dx, dz).coerceAtLeast(0.001f)
            val nx = dx / len
            val nz = dz / len
            x += nx * 2.8f * mag * dt
            z += nz * 2.8f * mag * dt
            yaw = atan2(-nx, -nz)
            walkCycle += dt * 6.5f * mag
        }
        x = x.coerceIn(
            EgyptianWorldData.POLICE_STATION_X - EgyptianWorldData.POLICE_STATION_HALF_W + 0.65f,
            EgyptianWorldData.POLICE_STATION_X + EgyptianWorldData.POLICE_STATION_HALF_W - 0.65f
        )
        z = z.coerceIn(
            EgyptianWorldData.POLICE_STATION_Z - EgyptianWorldData.POLICE_STATION_HALF_D + 0.65f,
            EgyptianWorldData.POLICE_STATION_Z + EgyptianWorldData.POLICE_STATION_HALF_D - 1.15f
        )
        return p.copy(
            x = x, y = 0f, z = z, yaw = yaw, walkCycle = walkCycle,
            speed = 0f, currentDistrict = District.POLICE_STATION_CELL
        )
    }

    private fun updatePursuingOfficer(npc: NpcEntity, playerX: Float, playerZ: Float, dt: Float): NpcEntity {
        val bubbleTimer = (npc.bubbleTimer - dt).coerceAtLeast(0f)
        val dx = playerX - npc.x
        val dz = playerZ - npc.z
        val d = hypot(dx, dz).coerceAtLeast(0.01f)
        val nx = dx / d
        val nz = dz / d
        val speed = 4.9f
        var newX = npc.x + nx * speed * dt
        var newZ = npc.z + nz * speed * dt
        for (b in EgyptianWorldData.buildings) {
            if (!b.collides) continue
            val hw = b.width * 0.5f + 0.55f
            val hd = b.depth * 0.5f + 0.55f
            val bx = newX - b.x
            val bz = newZ - b.z
            if (abs(bx) < hw && abs(bz) < hd) {
                val ox = hw - abs(bx)
                val oz = hd - abs(bz)
                if (ox < oz) newX += if (bx > 0f) ox else -ox
                else newZ += if (bz > 0f) oz else -oz
            }
        }
        return npc.copy(
            x = newX,
            z = newZ,
            yaw = atan2(-nx, -nz),
            walkCycle = npc.walkCycle + dt * 11f,
            mood = "مطارد",
            bubbleTimer = bubbleTimer,
            lastGreetingBubble = "قف مكانك!"
        )
    }

    private fun updateOnFootPlayer(p: PlayerState, camYaw: Float, dt: Float): PlayerState {
        val fatiguePenalty = if (p.fatigue > 80f) 0.72f else 1f
        val isSprint = sprintingHeld && p.fatigue < 90f && (abs(moveInputX) > 0.1f || abs(moveInputY) > 0.1f)
        val moveSpeed = (if (isSprint) 7.4f else 4.3f) * fatiguePenalty

        var x = p.x
        var y = p.y
        var z = p.z
        var yaw = p.yaw
        var walkCycle = p.walkCycle
        var spd = 0f

        // Joystick input mapped relative to camera look direction
        val mag = hypot(moveInputX, moveInputY).coerceAtMost(1f)
        if (mag > 0.08f) {
            // moveInputY > 0 means forward (-Z when camYaw=0), moveInputX > 0 means right (+X when camYaw=0)
            val fwdX = -sin(camYaw)
            val fwdZ = -cos(camYaw)
            val rightX = cos(camYaw)
            val rightZ = -sin(camYaw)
            val dx = fwdX * moveInputY + rightX * moveInputX
            val dz = fwdZ * moveInputY + rightZ * moveInputX
            val len = hypot(dx, dz).coerceAtLeast(0.001f)
            val nx = dx / len
            val nz = dz / len

            spd = moveSpeed * mag
            x += nx * spd * dt
            z += nz * spd * dt
            yaw = atan2(-nx, -nz)
            walkCycle += dt * (if (isSprint) 12.5f else 8.2f) * mag

            // Subtle footstep audio sync
            stepAudioTimer += dt
            val stepInterval = if (isSprint) 0.30f else 0.44f
            if (stepAudioTimer >= stepInterval && p.isGrounded) {
                stepAudioTimer = 0f
                audioEngine.triggerFootstep()
            }
        }

        // Collision clamping (interior room OR exterior city)
        if (p.isInsideHome) {
            x = x.coerceIn(
                EgyptianWorldData.HOME_INTERIOR_X - EgyptianWorldData.HOME_INTERIOR_HALF_W + 0.55f,
                EgyptianWorldData.HOME_INTERIOR_X + EgyptianWorldData.HOME_INTERIOR_HALF_W - 0.55f
            )
            z = z.coerceIn(
                EgyptianWorldData.HOME_INTERIOR_Z - EgyptianWorldData.HOME_INTERIOR_HALF_D + 0.55f,
                EgyptianWorldData.HOME_INTERIOR_Z + EgyptianWorldData.HOME_INTERIOR_HALF_D - 0.55f
            )
        } else {
            x = x.coerceIn(EgyptianWorldData.WORLD_MIN_X + 1f, EgyptianWorldData.WORLD_MAX_X - 1f)
            z = z.coerceIn(EgyptianWorldData.WORLD_MIN_Z + 1f, EgyptianWorldData.WORLD_MAX_Z - 1f)
            val r = 0.52f
            for (b in EgyptianWorldData.buildings) {
                if (!b.collides) continue
                val hw = b.width * 0.5f + r
                val hd = b.depth * 0.5f + r
                val bx = x - b.x
                val bz = z - b.z
                if (abs(bx) < hw && abs(bz) < hd) {
                    val ox = hw - abs(bx)
                    val oz = hd - abs(bz)
                    if (ox < oz) x += if (bx > 0f) ox else -ox
                    else z += if (bz > 0f) oz else -oz
                }
            }
        }

        // Vertical jump physics
        var velY = p.velocityY - 19.6f * dt
        y += velY * dt
        var grounded = false
        if (y <= 0f) {
            y = 0f
            velY = 0f
            grounded = true
        }

        return p.copy(
            x = x, y = y, z = z, yaw = yaw,
            speed = spd, velocityY = velY, isGrounded = grounded,
            isSprinting = isSprint, walkCycle = walkCycle,
            currentDistrict = EgyptianWorldData.resolveDistrict(x, z, p.isInsideHome)
        )
    }

    private fun updateNpc(npc: NpcEntity, playerX: Float, playerZ: Float, hour: Float, dt: Float): NpcEntity {
        val bubbleTimer = (npc.bubbleTimer - dt).coerceAtLeast(0f)
        // LOD: skip heavy steering when far from player
        val distToPlayer = hypot(npc.x - playerX, npc.z - playerZ)
        if (distToPlayer > 72f) {
            return npc.copy(bubbleTimer = bubbleTimer, lastGreetingBubble = if (bubbleTimer > 0f) npc.lastGreetingBubble else null)
        }

        // Simple daily schedule: rest near home late at night (0..6h), work/cafe otherwise
        val tx = if (hour in 0.5f..5.5f) npc.homeX else npc.targetX
        val tz = if (hour in 0.5f..5.5f) npc.homeZ else npc.targetZ
        val dx = tx - npc.x
        val dz = tz - npc.z
        val d = hypot(dx, dz)

        return if (d > 0.6f && !npc.isSitting) {
            val speed = 1.65f
            val nx = dx / d
            val nz = dz / d
            npc.copy(
                x = npc.x + nx * speed * dt,
                z = npc.z + nz * speed * dt,
                yaw = atan2(-nx, -nz),
                walkCycle = npc.walkCycle + dt * 5.2f,
                bubbleTimer = bubbleTimer,
                lastGreetingBubble = if (bubbleTimer > 0f) npc.lastGreetingBubble else null
            )
        } else {
            // If strolling along sidewalk, occasionally pick next stroll point
            val newTx = if (npc.activity == NpcActivity.WALKING || npc.activity == NpcActivity.AT_CORNICHE) {
                if (abs(npc.targetX - npc.workX) < 3f) npc.workX + 16f else npc.workX - 8f
            } else npc.targetX
            npc.copy(
                targetX = newTx,
                bubbleTimer = bubbleTimer,
                lastGreetingBubble = if (bubbleTimer > 0f) npc.lastGreetingBubble else null
            )
        }
    }

    // --- PLAYER ACTIONS ---

    fun jump() {
        val p = liveState.player
        if (p.isGrounded && p.currentVehicleId == null) {
            updateState { it.copy(player = it.player.copy(velocityY = 7.2f, isGrounded = false)) }
        }
    }

    fun toggleSprint() {
        sprintingHeld = !sprintingHeld
        updateState { it.copy(player = it.player.copy(isSprinting = sprintingHeld)) }
    }

    fun rotateCamera(deltaX: Float, deltaY: Float) {
        val sens = liveState.settings.cameraSensitivity * 0.0055f
        val ySign = if (liveState.settings.invertY) -1f else 1f
        updateState {
            it.copy(
                cameraYaw = it.cameraYaw - deltaX * sens,
                cameraPitch = (it.cameraPitch + deltaY * sens * ySign).coerceIn(-0.18f, 0.72f)
            )
        }
    }

    fun cycleCameraMode() {
        val st = liveState
        val next = when {
            st.player.currentVehicleId != null ->
                if (st.cameraMode == CameraMode.THIRD_PERSON) CameraMode.HOOD_DRIVE else CameraMode.THIRD_PERSON
            st.cameraMode == CameraMode.THIRD_PERSON -> CameraMode.FIRST_PERSON
            else -> CameraMode.THIRD_PERSON
        }
        updateState { it.copy(cameraMode = next, toast = HudToast("المنظور: ${next.arabicLabel}")) }
        toastClearTimer = 2f
    }

    fun triggerHorn() {
        audioEngine.triggerHorn()
    }

    fun enterOrExitVehicle() {
        val st = liveState
        val currentVid = st.player.currentVehicleId
        if (currentVid != null) {
            val v = st.vehicles.firstOrNull { it.id == currentVid }
            val exitX = (v?.x ?: st.player.x) + cos(v?.yaw ?: 0f) * ((v?.type?.width ?: 1.8f) * 0.85f + 0.6f)
            val exitZ = (v?.z ?: st.player.z) - sin(v?.yaw ?: 0f) * ((v?.type?.width ?: 1.8f) * 0.85f + 0.6f)
            driveThrottle = 0f
            driveSteer = 0f
            driveHandbrake = false
            updateState {
                it.copy(
                    player = it.player.copy(x = exitX, z = exitZ, currentVehicleId = null, speed = 0f),
                    cameraMode = if (it.cameraMode == CameraMode.HOOD_DRIVE) CameraMode.THIRD_PERSON else it.cameraMode,
                    toast = HudToast("نزلت من ${v?.type?.arabicName ?: "المركبة"}")
                )
            }
            toastClearTimer = 2f
        } else {
            val targetId = st.nearbyVehicleId ?: return
            val target = st.vehicles.firstOrNull { it.id == targetId } ?: return
            updateState {
                it.copy(
                    player = it.player.copy(currentVehicleId = targetId, x = target.x, z = target.z, yaw = target.yaw),
                    cameraMode = CameraMode.THIRD_PERSON,
                    toast = HudToast("بتركب ${target.type.arabicName} — استمتع بالقيادة!")
                )
            }
            toastClearTimer = 2.5f
        }
    }

    fun enterOrExitHome() {
        val st = liveState
        if (st.player.isInsideHome) {
            updateState {
                it.copy(
                    player = it.player.copy(
                        isInsideHome = false,
                        x = EgyptianWorldData.HOME_DOOR_OUTSIDE_X,
                        z = EgyptianWorldData.HOME_DOOR_OUTSIDE_Z - 1.2f,
                        yaw = 0f,
                        currentDistrict = District.DOWNTOWN_COMMERCIAL
                    ),
                    toast = HudToast("خرجت إلى شارع وسط البلد")
                )
            }
            toastClearTimer = 2.2f
        } else {
            updateState {
                it.copy(
                    player = it.player.copy(
                        isInsideHome = true,
                        x = EgyptianWorldData.HOME_INTERIOR_X,
                        z = EgyptianWorldData.HOME_INTERIOR_Z + 2.6f,
                        yaw = 0f,
                        currentDistrict = District.PLAYER_HOME_INTERIOR
                    ),
                    cameraYaw = 0f,
                    toast = HudToast("نورت شقتك! تقدر تنام وترتاح أو تشتري أثاث جديد")
                )
            }
            toastClearTimer = 3.2f
        }
    }

    fun sleepAtHome() {
        val st = liveState
        val newCal = TimeCalendarSystem.skipToMorning(st.calendar)
        val acBonus = if (FurnitureType.AIR_CONDITIONER in st.ownedFurniture) 15f else 0f
        updateState {
            it.copy(
                calendar = newCal,
                player = it.player.copy(fatigue = (0f - acBonus).coerceAtLeast(0f), energy = 100f),
                toast = HudToast("صباح الخير! نمت وارتحت بالكامل — اليوم ${newCal.weekdayName} ${newCal.formattedTime}")
            )
        }
        toastClearTimer = 4f
        saveProgress(false)
    }

    fun openDialogueWithNearbyNpc() {
        val nid = liveState.nearbyNpcId ?: return
        openDialogueWith(nid)
    }

    fun openDialogueWith(npcId: String) {
        val st = liveState
        val npc = st.npcs.firstOrNull { it.id == npcId } ?: return
        val session = NpcDialogueSystem.openGreeting(npc, st.player, st.calendar)
        updateState { it.copy(activeModal = InGameModal.DIALOGUE, dialogue = session) }
    }

    fun sendDialogueOption(optionId: String) {
        val st = liveState
        val npcId = st.dialogue?.npcId ?: return
        val npc = st.npcs.firstOrNull { it.id == npcId } ?: return
        val res = NpcDialogueSystem.handleOption(npc, optionId, st.player, st.calendar)
        applyDialogueResult(res)
    }

    fun sendDialogueText(text: String) {
        if (text.isBlank()) return
        val st = liveState
        val npcId = st.dialogue?.npcId ?: return
        val npc = st.npcs.firstOrNull { it.id == npcId } ?: return
        val res = NpcDialogueSystem.handleFreeText(npc, text, st.player, st.calendar)
        applyDialogueResult(res)
    }

    private fun applyDialogueResult(res: com.example.engine.systems.DialogueResult) {
        updateState { st ->
            var p = st.player.copy(
                cash = (st.player.cash + res.cashDelta).coerceAtLeast(0),
                fatigue = (st.player.fatigue + res.fatigueDelta).coerceIn(0f, 100f),
                reputation = (st.player.reputation + res.repDelta).coerceIn(0, 100)
            )
            if (res.worldAction == "propose_marriage") {
                p = p.copy(
                    isMarried = true,
                    partnerNpcId = res.updatedNpc.id,
                    childrenNames = if (p.childrenNames.isEmpty()) listOf("عمر") else p.childrenNames
                )
            }
            st.copy(
                player = p,
                npcs = st.npcs.map { if (it.id == res.updatedNpc.id) res.updatedNpc else it },
                dialogue = res.session,
                toast = res.toastMessage?.let { HudToast(it) } ?: st.toast
            )
        }
        if (res.toastMessage != null) toastClearTimer = 3.5f
        if (res.worldAction == "propose_marriage") saveProgress(false)
    }

    // --- ECONOMY, VEHICLES, PROPERTIES, FURNITURE, JOBS ---

    fun startJob(job: JobType) {
        val st = liveState
        val bonus = (st.player.reputation * 2)
        val mission = when (job) {
            JobType.DELIVERY -> ActiveMission(
                id = "job_del_${System.currentTimeMillis()}",
                title = "توصيل طلبات مخبز السعادة",
                description = job.description,
                jobType = job,
                targetX = EgyptianWorldData.BAKERY_X,
                targetZ = EgyptianWorldData.BAKERY_Z - 4f,
                rewardCash = job.baseReward + bonus,
                rewardRep = 3,
                phaseLabel = "استلم الطلب من مخبز السعادة"
            )
            JobType.TUK_TUK_FARE -> ActiveMission(
                id = "job_fare_${System.currentTimeMillis()}",
                title = "مشوار توصيل راكب",
                description = job.description,
                jobType = job,
                targetX = EgyptianWorldData.CAFE_X + 6f,
                targetZ = 42f,
                rewardCash = job.baseReward + bonus,
                rewardRep = 4,
                phaseLabel = "اتجه لاستلام الراكب عند قهوة البركة"
            )
            JobType.WORKSHOP_REPAIR -> ActiveMission(
                id = "job_work_${System.currentTimeMillis()}",
                title = "مساعدة في ورشة الأسطى حسن",
                description = job.description,
                jobType = job,
                targetX = EgyptianWorldData.WORKSHOP_X + 6f,
                targetZ = EgyptianWorldData.WORKSHOP_Z,
                rewardCash = job.baseReward + bonus,
                rewardRep = 5,
                phaseLabel = "اتجه لورشة الأسطى حسن غرب المدينة"
            )
            JobType.CAFE_SERVICE -> ActiveMission(
                id = "job_cafe_${System.currentTimeMillis()}",
                title = "مساعدة عم سيد بالقهوة",
                description = job.description,
                jobType = job,
                targetX = EgyptianWorldData.CAFE_X,
                targetZ = 45f,
                rewardCash = job.baseReward + bonus,
                rewardRep = 3,
                phaseLabel = "اتجه إلى قهوة البركة لمساعدة عم سيد"
            )
        }
        updateState {
            it.copy(
                activeMission = mission,
                activeModal = InGameModal.NONE,
                toast = HudToast("بدأت مهمة: ${mission.title} — اتبع العمود الذهبي")
            )
        }
        toastClearTimer = 4f
    }

    fun buyOrSpawnVehicle(type: VehicleType) {
        val st = liveState
        val existing = st.vehicles.firstOrNull { it.type == type && it.isPlayerOwned }
        if (existing != null) {
            // Spawn owned vehicle right near player!
            val sx = if (st.player.isInsideHome) EgyptianWorldData.HOME_DOOR_OUTSIDE_X else st.player.x + 3.2f
            val sz = if (st.player.isInsideHome) EgyptianWorldData.HOME_DOOR_OUTSIDE_Z - 4.5f else st.player.z
            val moved = existing.copy(x = sx, z = sz, yaw = st.player.yaw, speed = 0f)
            updateState {
                it.copy(
                    vehicles = it.vehicles.map { v -> if (v.id == existing.id) moved else v },
                    activeModal = InGameModal.NONE,
                    toast = HudToast("تم إحضار ${type.arabicName} بجوارك!")
                )
            }
            toastClearTimer = 3f
            return
        }
        if (st.player.cash < type.buyPrice) {
            updateState { it.copy(toast = HudToast("تحتاج ${type.buyPrice} ج.م لشراء ${type.arabicName}")) }
            toastClearTimer = 3f
            return
        }
        val color = when (type) {
            VehicleType.SEDAN -> 0xFFB9252E.toInt()
            VehicleType.TUK_TUK -> 0xFF141414.toInt()
            VehicleType.MICROBUS -> 0xFFECEFF4.toInt()
            VehicleType.MOTORCYCLE -> 0xFF2266BB.toInt()
            VehicleType.TRUCK -> 0xFFD9CDB8.toInt()
            VehicleType.BUS -> 0xFF1E5AA8.toInt()
        }
        val accent = when (type) {
            VehicleType.TUK_TUK -> 0xFFF2BE22.toInt()
            VehicleType.MICROBUS -> 0xFF1E65A7.toInt()
            else -> 0xFFF0F0F0.toInt()
        }
        val newId = "owned_${type.name.lowercase()}"
        val newVeh = VehicleEntity(
            id = newId, type = type,
            x = if (st.player.isInsideHome) EgyptianWorldData.HOME_DOOR_OUTSIDE_X else st.player.x + 3.5f,
            z = if (st.player.isInsideHome) EgyptianWorldData.HOME_DOOR_OUTSIDE_Z - 5f else st.player.z,
            yaw = st.player.yaw,
            colorHex = color, accentHex = accent,
            isPlayerOwned = true
        )
        updateState {
            it.copy(
                player = it.player.copy(
                    cash = it.player.cash - type.buyPrice,
                    reputation = (it.player.reputation + 5).coerceAtMost(100),
                    ownedVehicleIds = it.player.ownedVehicleIds + newId
                ),
                vehicles = it.vehicles + newVeh,
                activeModal = InGameModal.NONE,
                toast = HudToast("مبروك! اشتريت ${type.arabicName} ووصلت بجوارك!")
            )
        }
        toastClearTimer = 4f
        saveProgress(false)
    }

    fun buyProperty(propId: String) {
        val st = liveState
        val prop = st.properties.firstOrNull { it.id == propId } ?: return
        if (prop.isOwned) return
        if (st.player.cash < prop.price) {
            updateState { it.copy(toast = HudToast("الرصيد غير كافٍ لشراء ${prop.name}")) }
            toastClearTimer = 3f
            return
        }
        updateState {
            it.copy(
                player = it.player.copy(
                    cash = it.player.cash - prop.price,
                    reputation = (it.player.reputation + 10).coerceAtMost(100)
                ),
                properties = it.properties.map { p -> if (p.id == propId) p.copy(isOwned = true) else p },
                toast = HudToast("مبروك! أصبحت مالك ${prop.name} (+${prop.dailyIncome} ج.م يومياً)")
            )
        }
        toastClearTimer = 4f
        saveProgress(false)
    }

    fun hireWorker(propId: String) {
        val st = liveState
        val prop = st.properties.firstOrNull { it.id == propId && it.isOwned } ?: return
        val cost = 1500
        if (st.player.cash < cost) {
            updateState { it.copy(toast = HudToast("تحتاج 1500 ج.م لتوظيف عامل إضافي")) }
            toastClearTimer = 3f
            return
        }
        updateState {
            it.copy(
                player = it.player.copy(cash = it.player.cash - cost),
                properties = it.properties.map { p ->
                    if (p.id == propId) p.copy(hiredWorkers = p.hiredWorkers + 1) else p
                },
                toast = HudToast("تم تعيين عامل في ${prop.name}! زاد الدخل اليومي +180 ج.م")
            )
        }
        toastClearTimer = 3.5f
        saveProgress(false)
    }

    fun buyFurniture(item: FurnitureType) {
        val st = liveState
        if (item in st.ownedFurniture) return
        if (st.player.cash < item.cost) {
            updateState { it.copy(toast = HudToast("تحتاج ${item.cost} ج.م لشراء ${item.arabicName}")) }
            toastClearTimer = 3f
            return
        }
        updateState {
            it.copy(
                player = it.player.copy(cash = it.player.cash - item.cost),
                ownedFurniture = it.ownedFurniture + item,
                toast = HudToast("تم تركيب ${item.arabicName} داخل شقتك! ادخل البيت وشوفه")
            )
        }
        toastClearTimer = 4f
        saveProgress(false)
    }

    // --- POLICE, WITNESS, CCTV & DETENTION ACTIONS ---

    fun commitCrime(crime: CrimeType, targetNpcId: String? = null) {
        val st = liveState
        if (st.detention.isDetained) {
            updateState { it.copy(toast = HudToast("أنت محتجز حاليًا ولا يمكنك تنفيذ هذا الفعل")) }
            toastClearTimer = 2.5f
            return
        }
        if (st.player.isInsideHome) {
            updateState { it.copy(toast = HudToast("اخرج إلى الشارع أولًا لاختبار هذا الموقف")) }
            toastClearTimer = 2.5f
            return
        }
        val effectiveTarget = targetNpcId ?: st.nearbyNpcId
        val eval = PoliceInvestigationSystem.evaluateCrime(
            crime = crime,
            crimeX = st.player.x,
            crimeZ = st.player.z,
            player = st.player,
            npcs = st.npcs,
            calendar = st.calendar,
            targetNpcId = effectiveTarget,
            existingReports = st.policeReports,
            existingRecordings = st.cctvRecordings,
            currentWanted = st.wantedStatus
        )
        updateState { cur ->
            cur.copy(
                player = cur.player.copy(
                    reputation = (cur.player.reputation + eval.repDelta).coerceIn(0, 100)
                ),
                npcs = eval.updatedNpcs,
                policeReports = eval.newReports,
                cctvRecordings = eval.newRecordings,
                wantedStatus = eval.wantedStatus,
                pursuingOfficerId = eval.witnessedByPoliceId ?: cur.pursuingOfficerId,
                toast = HudToast(eval.feedbackMessage)
            )
        }
        toastClearTimer = 4.8f
        saveProgress(false)
    }

    fun payBailAndRelease() {
        val st = liveState
        val det = st.detention
        if (!det.isDetained) return
        if (st.player.cash < det.fineAmount) {
            updateState { it.copy(toast = HudToast("الرصيد غير كافٍ لسداد الكفالة (${det.fineAmount} ج.م)")) }
            toastClearTimer = 3f
            return
        }
        updateState { cur ->
            cur.copy(
                player = cur.player.copy(
                    cash = cur.player.cash - det.fineAmount,
                    x = EgyptianWorldData.POLICE_RELEASE_OUTSIDE_X,
                    z = EgyptianWorldData.POLICE_RELEASE_OUTSIDE_Z,
                    yaw = 3.14f,
                    speed = 0f,
                    isInsideHome = false,
                    currentVehicleId = null,
                    currentDistrict = District.MOSQUE_PLAZA
                ),
                detention = DetentionState(isDetained = false),
                policeReports = cur.policeReports.map {
                    if (it.status == ReportStatus.ACTIVE_WARRANT) it.copy(status = ReportStatus.RESOLVED) else it
                },
                wantedStatus = WantedStatus.CLEAR,
                pursuingOfficerId = null,
                pursuitWarning = null,
                activeModal = InGameModal.NONE,
                toast = HudToast("تم سداد الكفالة (${det.fineAmount} ج.م) والإفراج عنك")
            )
        }
        toastClearTimer = 4f
        saveProgress(false)
    }

    fun fastTravel(x: Float, z: Float, label: String) {
        if (liveState.detention.isDetained) {
            updateState { it.copy(toast = HudToast("لا يمكن التنقل أثناء الاحتجاز بقسم الشرطة")) }
            toastClearTimer = 3f
            return
        }
        updateState {
            it.copy(
                player = it.player.copy(
                    x = x, z = z, isInsideHome = false, currentVehicleId = null,
                    currentDistrict = EgyptianWorldData.resolveDistrict(x, z, false)
                ),
                screen = GameScreen.PLAYING,
                activeModal = InGameModal.NONE,
                toast = HudToast("وصلت إلى $label")
            )
        }
        toastClearTimer = 2.8f
    }

    fun toggleRamadanPreview() {
        val cur = liveState.calendar.currentEvent.isRamadan
        updateState {
            it.copy(
                calendar = it.calendar.copy(ramadanModeOverride = !cur),
                toast = HudToast(if (!cur) "تم تفعيل أجواء رمضان والفوانيس والزينة في الشارع!" else "تم الرجوع للوضع العادي حسب التقويم")
            )
        }
        toastClearTimer = 3.5f
    }

    fun markMessagesRead() {
        updateState { it.copy(messages = it.messages.map { m -> m.copy(isRead = true) }) }
    }

    fun sendPhoneReply(senderId: String, senderName: String, text: String) {
        val time = liveState.calendar.formattedTime
        val reply = PhoneMessage("p_${System.currentTimeMillis()}", "player", liveState.player.appearance.name, text, time, isFromPlayer = true, isRead = true)
        val npcReply = PhoneMessage(
            "n_${System.currentTimeMillis() + 1}", senderId, senderName,
            "تمام يا صاحبي، مستنيك في الشارع أول ما تفضى!", time, isFromPlayer = false, isRead = true
        )
        updateState { it.copy(messages = listOf(npcReply, reply) + it.messages) }
    }

    fun updateAppearance(appearance: PlayerAppearance) {
        updateState { it.copy(player = it.player.copy(appearance = appearance)) }
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        val next = transform(liveState.settings)
        audioEngine.settings = next
        updateState { it.copy(settings = next) }
        viewModelScope.launch(Dispatchers.IO) {
            saveRepo.saveSettingsOnly(next)
        }
    }

    fun navigateTo(screen: GameScreen) {
        updateState { it.copy(screen = screen, activeModal = InGameModal.NONE) }
    }

    fun openModal(modal: InGameModal) {
        if (modal == InGameModal.PHONE) markMessagesRead()
        updateState { it.copy(activeModal = modal) }
    }

    fun closeModal() {
        updateState { it.copy(activeModal = InGameModal.NONE, dialogue = null) }
    }

    fun addChildMilestone(childName: String) {
        val st = liveState
        if (!st.player.isMarried) return
        val clean = childName.trim().ifEmpty { "ملك" }
        updateState {
            it.copy(
                player = it.player.copy(childrenNames = it.player.childrenNames + clean),
                toast = HudToast("ألف مبروك المولود الجديد «$clean»!")
            )
        }
        toastClearTimer = 4f
        saveProgress(false)
    }

    override fun onCleared() {
        cancelAudioStart()
        audioEngine.stop()
        super.onCleared()
    }
}
