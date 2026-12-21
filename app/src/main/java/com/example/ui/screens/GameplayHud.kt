package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GameUiState
import com.example.data.model.InGameModal
import com.example.engine.world.EgyptianWorldData
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldMosque
import com.example.ui.theme.HudGlass
import com.example.ui.theme.HudGlassBorder
import com.example.ui.theme.NileNavy
import com.example.ui.theme.NileTeal
import com.example.ui.theme.SandstoneCream
import com.example.ui.theme.TerracottaAccent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GameplayHud(
    state: GameUiState,
    onMoveJoystick: (x: Float, y: Float) -> Unit,
    onDriveControls: (throttle: Float, steer: Float, handbrake: Boolean) -> Unit,
    onRotateCamera: (dx: Float, dy: Float) -> Unit,
    onJump: () -> Unit,
    onToggleSprint: () -> Unit,
    onHorn: () -> Unit,
    onEnterExitVehicle: () -> Unit,
    onEnterExitHome: () -> Unit,
    onSleepAtHome: () -> Unit,
    onTalkNearby: () -> Unit,
    onCycleCamera: () -> Unit,
    onOpenModal: (InGameModal) -> Unit,
    onOpenMap: () -> Unit,
    onPause: () -> Unit,
    onToggleMute: () -> Unit,
    onPayBail: () -> Unit
) {
    val activeVeh = state.activeVehicle

    // Force physical left/right layout for touch controls (joystick LEFT, actions RIGHT),
    // while keeping every Arabic text & pill naturally RTL!
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(modifier = Modifier.fillMaxSize()) {

            // Invisible full-screen drag pad for smooth camera look behind buttons
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onRotateCamera(dragAmount.x, dragAmount.y)
                        }
                    }
            )

            // Safe area container for all HUD widgets
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                // --- TOP-LEFT: Circular Live Minimap + Cash/Rep + Mission ---
                Row(
                    modifier = Modifier.align(Alignment.TopStart),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiveMinimap(
                        state = state,
                        modifier = Modifier
                            .size(92.dp)
                            .testTag("minimap_button")
                            .clickable(onClick = onOpenMap)
                    )

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            // Cash + Reputation + Fatigue bar
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                HudPill(
                                    icon = Icons.Rounded.AccountBalanceWallet,
                                    text = "${state.player.cash} ج.م",
                                    tint = BrassGold
                                )
                                HudPill(
                                    icon = Icons.Rounded.VerifiedUser,
                                    text = "سمعة ${state.player.reputation}",
                                    tint = EmeraldMosque
                                )
                            }
                            // District name pill
                            Surface(color = HudGlass, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, HudGlassBorder)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = state.player.currentDistrict.arabicName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SandstoneCream
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    val fatigueColor = when {
                                        state.player.fatigue > 75f -> CrimsonAlert
                                        state.player.fatigue > 45f -> TerracottaAccent
                                        else -> EmeraldMosque
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(44.dp)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(Color(0x55FFFFFF))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize(fraction = 1f)
                                                .padding(end = ((state.player.fatigue / 100f) * 44f).dp)
                                                .background(fatigueColor)
                                        )
                                    }
                                }
                            }
                            // Active Mission Banner
                            if (state.activeMission != null) {
                                Surface(
                                    color = Color(0xD91A2433),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, BrassGold)
                                ) {
                                    Text(
                                        text = "مهمة: ${state.activeMission.phaseLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrassGold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            // Police pursuit / investigation warning banner
                            if (!state.pursuitWarning.isNullOrBlank() && !state.detention.isDetained) {
                                Surface(
                                    color = if (state.wantedStatus == com.example.data.model.WantedStatus.BEING_PURSUED) Color(0xE67E1C1C) else Color(0xE61F2C3D),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (state.wantedStatus == com.example.data.model.WantedStatus.BEING_PURSUED) CrimsonAlert else BrassGold
                                    )
                                ) {
                                    Text(
                                        text = state.pursuitWarning,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SandstoneCream,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // --- TOP-RIGHT: Time/Date/Ramadan Badge + Audio + Pause ---
                Row(
                    modifier = Modifier.align(Alignment.TopEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Surface(
                            color = HudGlass,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, HudGlassBorder),
                            modifier = Modifier
                                .testTag("clock_calendar_button")
                                .clickable { onOpenModal(InGameModal.CALENDAR) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.calendar.isNight || state.calendar.currentEvent.isRamadan) Icons.Rounded.Bedtime else Icons.Rounded.WbSunny,
                                    contentDescription = "الوقت",
                                    tint = BrassGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = state.calendar.formattedTime,
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = SandstoneCream
                                    )
                                    Text(
                                        text = if (state.calendar.currentEvent.isRamadan) "رمضان • ${state.calendar.weekdayName}" else "${state.calendar.weekdayName} ${state.calendar.day} ${state.calendar.monthName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (state.calendar.currentEvent.isRamadan) BrassGold else Color(0xFFB8C4D4)
                                    )
                                }
                            }
                        }
                    }

                    CircleHudIconButton(
                        icon = if (state.settings.muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        desc = "الصوت",
                        tag = "hud_mute_button",
                        onClick = onToggleMute
                    )
                    CircleHudIconButton(
                        icon = Icons.Rounded.Pause,
                        desc = "إيقاف مؤقت",
                        tag = "hud_pause_button",
                        onClick = onPause
                    )
                }

                // --- RIGHT EDGE: Quick Feature Rail (Phone, Properties, Vehicles, Jobs, Relations, Camera) ---
                Column(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    RailIconButton(Icons.Rounded.PhoneAndroid, "الهاتف", "rail_phone", state.unreadMessageCount) {
                        onOpenModal(InGameModal.PHONE)
                    }
                    RailIconButton(Icons.Rounded.Store, "الممتلكات", "rail_properties", 0) {
                        onOpenModal(InGameModal.PROPERTIES)
                    }
                    RailIconButton(Icons.Rounded.DirectionsCar, "المركبات", "rail_vehicles", 0) {
                        onOpenModal(InGameModal.VEHICLES)
                    }
                    RailIconButton(Icons.Rounded.Work, "الوظائف", "rail_jobs", 0) {
                        onOpenModal(InGameModal.JOBS)
                    }
                    RailIconButton(Icons.Rounded.Group, "العلاقات", "rail_relations", 0) {
                        onOpenModal(InGameModal.RELATIONS)
                    }
                    RailIconButton(Icons.Rounded.Security, "الشرطة والأدلة", "rail_justice", state.activeWarrantCount) {
                        onOpenModal(InGameModal.JUSTICE)
                    }
                    RailIconButton(Icons.Rounded.Videocam, "تبديل الكاميرا", "rail_camera", 0, onCycleCamera)
                }

                // --- CENTER-TOP TOAST NOTIFICATION ---
                AnimatedVisibility(
                    visible = state.toast != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 54.dp)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Surface(
                            color = Color(0xE6101B29),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, BrassGold)
                        ) {
                            Text(
                                text = state.toast?.text ?: "",
                                style = MaterialTheme.typography.titleMedium,
                                color = SandstoneCream,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // --- BOTTOM-LEFT: Virtual Joystick (on foot) OR Steering Arrows (driving) ---
                if (activeVeh == null) {
                    VirtualJoystick(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 10.dp, bottom = 6.dp)
                            .testTag("virtual_joystick"),
                        onMove = onMoveJoystick
                    )
                } else {
                    var leftHeld by remember { mutableStateOf(false) }
                    var rightHeld by remember { mutableStateOf(false) }
                    var gasHeld by remember { mutableStateOf(false) }
                    var brakeHeld by remember { mutableStateOf(false) }

                    fun pushDrive() {
                        val throttle = (if (gasHeld) 1f else 0f) + (if (brakeHeld) -1f else 0f)
                        val steer = (if (rightHeld) 1f else 0f) + (if (leftHeld) -1f else 0f)
                        onDriveControls(throttle, steer, false)
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 10.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HoldActionCircle(Icons.AutoMirrored.Rounded.ArrowBack, "يسار", "drive_left", 62.dp) {
                            leftHeld = it; pushDrive()
                        }
                        HoldActionCircle(Icons.AutoMirrored.Rounded.ArrowForward, "يمين", "drive_right", 62.dp) {
                            rightHeld = it; pushDrive()
                        }
                    }

                    // Bottom-center Speedometer Gauge
                    SpeedometerGauge(
                        kmh = (abs(activeVeh.speed) * 3.6f).roundToInt(),
                        vehicleName = activeVeh.type.arabicName,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp)
                    )

                    // Bottom-right Driving Pedals + Horn + Exit
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 56.dp, bottom = 6.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ActionChipButton(Icons.Rounded.Campaign, "كلاكس", "drive_horn", onHorn)
                            ActionChipButton(Icons.Rounded.DoorFront, "نزول", "drive_exit", onEnterExitVehicle, highlight = true)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                            HoldPedalButton("فرامل", CrimsonAlert, 58.dp, 64.dp, "drive_brake") {
                                brakeHeld = it; pushDrive()
                            }
                            HoldPedalButton("بنزين", EmeraldMosque, 62.dp, 88.dp, "drive_gas") {
                                gasHeld = it; pushDrive()
                            }
                        }
                    }
                }

                // --- BOTTOM-RIGHT: On-Foot Context Action Buttons ---
                if (activeVeh == null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 56.dp, bottom = 8.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Context-sensitive interaction pill!
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.canExitHome) {
                                ActionChipButton(Icons.Rounded.Bedtime, "نوم", "btn_sleep_home", onSleepAtHome, highlight = true)
                                ActionChipButton(Icons.Rounded.DoorFront, "خروج", "btn_exit_home", onEnterExitHome, highlight = true)
                            }
                            if (state.canEnterHome) {
                                ActionChipButton(Icons.Rounded.Home, "دخول الشقة", "btn_enter_home", onEnterExitHome, highlight = true)
                            }
                            if (state.nearbyVehicleId != null) {
                                ActionChipButton(Icons.Rounded.DirectionsCar, "ركوب", "btn_enter_vehicle", onEnterExitVehicle, highlight = true)
                            }
                            if (state.nearbyNpcId != null) {
                                ActionChipButton(Icons.AutoMirrored.Rounded.Chat, "تحدث", "btn_talk_npc", onTalkNearby, highlight = true)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                            ActionCircleButton(
                                icon = Icons.AutoMirrored.Rounded.DirectionsRun,
                                label = "جري",
                                tag = "btn_sprint",
                                active = state.player.isSprinting,
                                onClick = onToggleSprint
                            )
                            ActionCircleButton(
                                icon = Icons.Rounded.Speed,
                                label = "قفز",
                                tag = "btn_jump",
                                active = false,
                                size = 62.dp,
                                onClick = onJump
                            )
                        }
                    }
                }
                // --- DETENTION OVERLAY CARD (shown clearly inside holding cell!) ---
                if (state.detention.isDetained) {
                    val det = state.detention
                    val progress = if (det.totalSeconds > 0f) (1f - (det.remainingSeconds / det.totalSeconds)).coerceIn(0f, 1f) else 0f
                    val canAfford = state.player.cash >= det.fineAmount
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Surface(
                            color = Color(0xEC101924),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.5.dp, CrimsonAlert),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 10.dp)
                                .width(420.dp)
                                .testTag("detention_overlay_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.width(388.dp)
                                ) {
                                    Text(
                                        text = "تم احتجازك • ${det.reason}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CrimsonAlert
                                    )
                                    Text(
                                        text = "${det.remainingSeconds.roundToInt()} ث متبقية",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = BrassGold
                                    )
                                }
                                Text(
                                    text = det.evidenceSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SandstoneCream
                                )
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = BrassGold,
                                    trackColor = Color(0x33FFFFFF),
                                    modifier = Modifier.width(388.dp).height(6.dp)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.width(388.dp)
                                ) {
                                    Text(
                                        text = "سيتم الإفراج عنك تلقائيًا بعد انتهاء المدة",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFB8C4D4)
                                    )
                                    Button(
                                        onClick = onPayBail,
                                        enabled = canAfford,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = BrassGold,
                                            contentColor = NileNavy,
                                            disabledContainerColor = Color(0x44FFFFFF)
                                        ),
                                        modifier = Modifier.height(48.dp).testTag("btn_pay_bail")
                                    ) {
                                        Text("كفالة ${det.fineAmount} ج.م", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveMinimap(state: GameUiState, modifier: Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0xD90E1824))
            .border(2.5.dp, BrassGold, CircleShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val scale = 0.72f // pixels per meter
            val px = state.player.x
            val pz = state.player.z

            // Nile river shoreline band
            val riverY = cy + (EgyptianWorldData.NILE_WATER_START_Z - pz) * scale
            if (riverY > 0f) {
                drawRect(
                    color = Color(0xFF1D6E8C),
                    topLeft = Offset(0f, 0f),
                    size = Size(w, riverY.coerceAtMost(h))
                )
            }

            // Roads
            for (r in EgyptianWorldData.roads) {
                val left = cx + (r.x1 - px) * scale
                val right = cx + (r.x2 - px) * scale
                val top = cy + (r.z1 - pz) * scale
                val bot = cy + (r.z2 - pz) * scale
                drawRect(
                    color = Color(0xFF424A56),
                    topLeft = Offset(left, top),
                    size = Size((right - left).coerceAtLeast(1f), (bot - top).coerceAtLeast(1f))
                )
            }

            // Buildings
            for (b in EgyptianWorldData.buildings) {
                val bx = cx + (b.x - b.width * 0.5f - px) * scale
                val bz = cy + (b.z - b.depth * 0.5f - pz) * scale
                drawRect(
                    color = if (b.isEnterableHome) BrassGold else Color(0xFF7D7466),
                    topLeft = Offset(bx, bz),
                    size = Size((b.width * scale).coerceAtLeast(2f), (b.depth * scale).coerceAtLeast(2f))
                )
            }

            // CCTV cameras (subtle amber dots)
            for (cam in EgyptianWorldData.cctvCameras) {
                val kx = cx + (cam.x - px) * scale
                val kz = cy + (cam.z - pz) * scale
                drawCircle(color = Color(0xFFFFB703), radius = 2.0f, center = Offset(kx, kz))
            }

            // NPCs & Police Officers
            for (n in state.npcs) {
                val nx = cx + (n.x - px) * scale
                val nz = cy + (n.z - pz) * scale
                val dotColor = if (n.isPoliceOfficer) Color(0xFF3A86FF) else Color(0xFF5CE1E6)
                drawCircle(color = dotColor, radius = if (n.isPoliceOfficer) 3.4f else 2.6f, center = Offset(nx, nz))
            }

            // Mission beacon
            state.activeMission?.let { m ->
                val mx = cx + (m.targetX - px) * scale
                val mz = cy + (m.targetZ - pz) * scale
                drawCircle(color = BrassGold, radius = 5.5f, center = Offset(mx, mz))
            }

            // Player directional chevron at center
            val deg = -Math.toDegrees(state.player.yaw.toDouble()).toFloat()
            rotate(degrees = deg, pivot = Offset(cx, cy)) {
                val path = Path().apply {
                    moveTo(cx, cy - 8f)
                    lineTo(cx + 6f, cy + 7f)
                    lineTo(cx, cy + 3.5f)
                    lineTo(cx - 6f, cy + 7f)
                    close()
                }
                drawPath(path, color = Color(0xFFFFD166))
            }
        }
    }
}

@Composable
private fun VirtualJoystick(
    modifier: Modifier,
    onMove: (Float, Float) -> Unit
) {
    val maxRadius = 46f
    var knob by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(124.dp)
            .clip(CircleShape)
            .background(Color(0x55121B28))
            .border(2.dp, HudGlassBorder, CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knob = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knob = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val cand = knob + dragAmount
                        val dist = hypot(cand.x, cand.y)
                        knob = if (dist > maxRadius) Offset(cand.x / dist * maxRadius, cand.y / dist * maxRadius) else cand
                        onMove((knob.x / maxRadius).coerceIn(-1f, 1f), (-knob.y / maxRadius).coerceIn(-1f, 1f))
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knob.x.roundToInt(), knob.y.roundToInt()) }
                .size(48.dp)
                .clip(CircleShape)
                .background(Color(0xCCF4B942))
                .border(2.dp, SandstoneCream, CircleShape)
        )
    }
}

@Composable
private fun SpeedometerGauge(kmh: Int, vehicleName: String, modifier: Modifier) {
    Surface(
        color = HudGlass,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, BrassGold),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = Color(0x44FFFFFF),
                        startAngle = 140f,
                        sweepAngle = 260f,
                        useCenter = false,
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )
                    val sweep = (kmh / 120f).coerceIn(0f, 1f) * 260f
                    drawArc(
                        color = BrassGold,
                        startAngle = 140f,
                        sweepAngle = sweep,
                        useCenter = false,
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = "$kmh",
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = SandstoneCream
                )
            }
            Spacer(Modifier.width(8.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Column {
                    Text(vehicleName, style = MaterialTheme.typography.labelLarge, color = BrassGold)
                    Text("كم / س", style = MaterialTheme.typography.labelSmall, color = SandstoneCream)
                }
            }
        }
    }
}

@Composable
private fun HudPill(icon: ImageVector, text: String, tint: Color) {
    Surface(color = HudGlass, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, HudGlassBorder)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
            Icon(icon, contentDescription = text, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, color = SandstoneCream)
        }
    }
}

@Composable
private fun CircleHudIconButton(icon: ImageVector, desc: String, tag: String, onClick: () -> Unit) {
    Surface(
        color = HudGlass,
        shape = CircleShape,
        border = BorderStroke(1.dp, HudGlassBorder),
        modifier = Modifier
            .size(48.dp)
            .testTag(tag)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = desc, tint = SandstoneCream, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun RailIconButton(
    icon: ImageVector,
    desc: String,
    tag: String,
    badgeCount: Int,
    onClick: () -> Unit
) {
    Surface(
        color = HudGlass,
        shape = CircleShape,
        border = BorderStroke(1.dp, HudGlassBorder),
        modifier = Modifier
            .size(48.dp)
            .testTag(tag)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (badgeCount > 0) {
                BadgedBox(badge = { Badge(containerColor = CrimsonAlert) { Text("$badgeCount") } }) {
                    Icon(icon, contentDescription = desc, tint = BrassGold, modifier = Modifier.size(21.dp))
                }
            } else {
                Icon(icon, contentDescription = desc, tint = BrassGold, modifier = Modifier.size(21.dp))
            }
        }
    }
}

@Composable
private fun ActionCircleButton(
    icon: ImageVector,
    label: String,
    tag: String,
    active: Boolean,
    size: androidx.compose.ui.unit.Dp = 54.dp,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) BrassGold else HudGlass,
        shape = CircleShape,
        border = BorderStroke(1.5.dp, if (active) SandstoneCream else HudGlassBorder),
        modifier = Modifier
            .size(size)
            .testTag(tag)
            .clickable(onClick = onClick)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = label, tint = if (active) NileNavy else SandstoneCream, modifier = Modifier.size(22.dp))
            Text(label, fontSize = 9.sp, fontFamily = CairoFontFamily, color = if (active) NileNavy else SandstoneCream)
        }
    }
}

@Composable
private fun ActionChipButton(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit,
    highlight: Boolean = false
) {
    Surface(
        color = if (highlight) BrassGold else HudGlass,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.5.dp, if (highlight) SandstoneCream else HudGlassBorder),
        modifier = Modifier
            .height(48.dp)
            .testTag(tag)
            .clickable(onClick = onClick)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp)
            ) {
                Icon(icon, contentDescription = label, tint = if (highlight) NileNavy else BrassGold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, color = if (highlight) NileNavy else SandstoneCream)
            }
        }
    }
}

@Composable
private fun HoldActionCircle(
    icon: ImageVector,
    desc: String,
    tag: String,
    size: androidx.compose.ui.unit.Dp,
    onPressChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Surface(
        color = if (pressed) BrassGold else HudGlass,
        shape = CircleShape,
        border = BorderStroke(1.5.dp, HudGlassBorder),
        modifier = Modifier
            .size(size)
            .testTag(tag)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        onPressChanged(true)
                        tryAwaitRelease()
                        pressed = false
                        onPressChanged(false)
                    }
                )
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = desc, tint = if (pressed) NileNavy else SandstoneCream, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun HoldPedalButton(
    label: String,
    accent: Color,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    tag: String,
    onPressChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Surface(
        color = if (pressed) accent else HudGlass,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(2.dp, accent),
        modifier = Modifier
            .width(width)
            .height(height)
            .testTag(tag)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        onPressChanged(true)
                        tryAwaitRelease()
                        pressed = false
                        onPressChanged(false)
                    }
                )
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = SandstoneCream)
        }
    }
}
