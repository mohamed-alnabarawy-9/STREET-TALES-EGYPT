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
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import com.example.data.model.CameraMode
import com.example.data.model.GameUiState
import com.example.data.model.InGameModal
import com.example.data.model.InteractType
import com.example.data.model.WantedStatus
import com.example.engine.world.EgyptianWorldData
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldMosque
import com.example.ui.theme.HudGlass
import com.example.ui.theme.HudGlassBorder
import com.example.ui.theme.NileNavy
import com.example.ui.theme.SandstoneCream
import com.example.ui.theme.TerracottaAccent
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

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
    onToggleVehicleDoor: () -> Unit,
    onPerformFocusInteract: () -> Unit,
    onEnterExitHome: () -> Unit,
    onSleepAtHome: () -> Unit,
    onTalkNearby: () -> Unit,
    onCycleCamera: () -> Unit,
    onOpenModal: (InGameModal) -> Unit,
    onOpenMap: () -> Unit,
    onPause: () -> Unit,
    onToggleMute: () -> Unit,
    onPayBail: () -> Unit,
    onAcceptCall: () -> Unit,
    onDismissCall: () -> Unit
) {
    val activeVeh = state.activeVehicle

    // Physical LTR layout for touch controls (joystick/wheel LEFT, actions RIGHT), Arabic text naturally RTL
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

            // Subtle Center Crosshair Reticle when on foot (crisper in first-person mode)
            if (activeVeh == null && !state.detention.isDetained && state.activeModal == InGameModal.NONE) {
                val hasTarget = state.focusPromptType != InteractType.NONE
                val isFirstPerson = state.cameraMode == CameraMode.FIRST_PERSON
                Box(
                    modifier = Modifier.align(Alignment.Center),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(if (isFirstPerson) 24.dp else 18.dp)) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val dotColor = if (hasTarget) BrassGold else Color(0xCCFFFFFF)
                        drawCircle(color = Color(0x88000000), radius = if (hasTarget) 6f else 4.2f, center = c)
                        drawCircle(color = dotColor, radius = if (hasTarget) 4.2f else 2.8f, center = c)
                        if (isFirstPerson || hasTarget) {
                            val r = if (hasTarget) 9.5f else 7.5f
                            drawCircle(
                                color = dotColor.copy(alpha = 0.72f),
                                radius = r,
                                center = c,
                                style = Stroke(width = 1.6f)
                            )
                        }
                    }
                }
            }

            // Safe area container for all HUD widgets
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                // --- TOP-LEFT: Live Minimap + Cash/Rep/District + Mission + Police Banner ---
                Row(
                    modifier = Modifier.align(Alignment.TopStart),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiveMinimap(
                        state = state,
                        modifier = Modifier
                            .size(90.dp)
                            .testTag("minimap_button")
                            .clickable(onClick = onOpenMap)
                    )

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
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
                            Surface(
                                color = HudGlass,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, HudGlassBorder)
                            ) {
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
                                            .width(42.dp)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(Color(0x55FFFFFF))
                                    ) {
                                        val fillFrac = (1f - (state.player.fatigue / 100f)).coerceIn(0.05f, 1f)
                                        Box(
                                            modifier = Modifier
                                                .width((42f * fillFrac).dp)
                                                .height(6.dp)
                                                .background(fatigueColor)
                                        )
                                    }
                                }
                            }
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
                            if (!state.pursuitWarning.isNullOrBlank() && !state.detention.isDetained) {
                                Surface(
                                    color = if (state.wantedStatus == WantedStatus.BEING_PURSUED) Color(0xE67E1C1C) else Color(0xE61F2C3D),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (state.wantedStatus == WantedStatus.BEING_PURSUED) CrimsonAlert else BrassGold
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

                // --- TOP-RIGHT: Date/Time (starts 1 يناير 2027) + Audio + Pause ---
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
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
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
                                        text = if (state.calendar.currentEvent.isRamadan) {
                                            "رمضان • ${state.calendar.formattedDate}"
                                        } else {
                                            "${state.calendar.weekdayName} ${state.calendar.formattedDate}"
                                        },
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

                // --- RIGHT EDGE: Quick Feature Rail ---
                Column(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    RailIconButton(Icons.Rounded.PhoneAndroid, "الهاتف", "rail_phone", state.unreadMessageCount) {
                        onOpenModal(InGameModal.PHONE)
                    }
                    RailIconButton(Icons.Rounded.Checkroom, "الملابس والدولاب", "rail_wardrobe", 0) {
                        onOpenModal(InGameModal.WARDROBE)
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

                // --- INCOMING CALL BANNER (top-center when active) ---
                AnimatedVisibility(
                    visible = state.activeCall != null && state.activeModal == InGameModal.NONE,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp)
                ) {
                    val call = state.activeCall
                    if (call != null) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Surface(
                                color = Color(0xF2101A28),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.5.dp, EmeraldMosque),
                                modifier = Modifier
                                    .width(340.dp)
                                    .testTag("incoming_call_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "مكالمة واردة • ${call.callerName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = BrassGold,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = if (call.accepted) call.message else call.callerRole,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SandstoneCream
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (!call.accepted) {
                                            Surface(
                                                color = EmeraldMosque,
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("btn_accept_call")
                                                    .clickable(onClick = onAcceptCall)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Rounded.Call, contentDescription = "قبول المكالمة", tint = Color.White, modifier = Modifier.size(22.dp))
                                                }
                                            }
                                        }
                                        Surface(
                                            color = CrimsonAlert,
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("btn_dismiss_call")
                                                .clickable(onClick = onDismissCall)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.CallEnd, contentDescription = "إنهاء أو رفض المكالمة", tint = Color.White, modifier = Modifier.size(22.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // --- CENTER-TOP TOAST NOTIFICATION ---
                AnimatedVisibility(
                    visible = state.toast != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = if (state.activeCall != null) 78.dp else 54.dp)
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

                // --- BOTTOM-LEFT: Virtual Joystick (on foot) OR Circular Self-Centering Steering Wheel (driving) ---
                if (activeVeh == null) {
                    VirtualJoystick(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 10.dp, bottom = 6.dp)
                            .testTag("virtual_joystick"),
                        onMove = onMoveJoystick
                    )
                } else {
                    var gasHeld by remember { mutableStateOf(false) }
                    var brakeHeld by remember { mutableStateOf(false) }
                    var handbrakeHeld by remember { mutableStateOf(false) }
                    var steerValue by remember { mutableFloatStateOf(0f) }

                    fun pushDrive() {
                        val throttle = (if (gasHeld) 1f else 0f) + (if (brakeHeld) -1f else 0f)
                        onDriveControls(throttle, steerValue, handbrakeHeld)
                    }

                    VirtualSteeringWheel(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 8.dp, bottom = 4.dp)
                            .testTag("virtual_steering_wheel"),
                        onSteerChanged = {
                            steerValue = it
                            pushDrive()
                        }
                    )

                    // Bottom-center Speedometer Gauge + Damage Bar
                    SpeedometerGauge(
                        kmh = (abs(activeVeh.speed) * 3.6f).roundToInt(),
                        vehicleName = activeVeh.type.arabicName,
                        damageLevel = activeVeh.damageLevel,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp)
                    )

                    // Bottom-right Driving Pedals + Horn + Door + Exit
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 56.dp, bottom = 6.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (activeVeh.type.hasDoors) {
                                ActionChipButton(
                                    icon = Icons.Rounded.DoorFront,
                                    label = if (activeVeh.doorOpen) "إغلاق الباب" else "فتح الباب",
                                    tag = "drive_door",
                                    onClick = onToggleVehicleDoor
                                )
                            }
                            ActionChipButton(Icons.Rounded.Campaign, "كلاكس", "drive_horn", onHorn)
                            ActionChipButton(Icons.Rounded.DoorFront, "نزول", "drive_exit", onEnterExitVehicle, highlight = true)
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            HoldPedalButton("يدوي", TerracottaAccent, 52.dp, 54.dp, "drive_handbrake") {
                                handbrakeHeld = it; pushDrive()
                            }
                            HoldPedalButton("فرامل", CrimsonAlert, 58.dp, 64.dp, "drive_brake") {
                                brakeHeld = it; pushDrive()
                            }
                            HoldPedalButton("بنزين", EmeraldMosque, 64.dp, 88.dp, "drive_gas") {
                                gasHeld = it; pushDrive()
                            }
                        }
                    }
                }

                // --- BOTTOM-RIGHT: On-Foot Contextual Interaction Prompts + Sprint/Jump ---
                if (activeVeh == null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 56.dp, bottom = 8.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Primary crosshair focus prompt (only shown when player looks at & is close to a real object!)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.focusPromptType != InteractType.NONE && !state.focusPromptLabel.isNullOrBlank()) {
                                val icon = when (state.focusPromptType) {
                                    InteractType.NPC_TALK -> Icons.AutoMirrored.Rounded.Chat
                                    InteractType.HOME_ENTER, InteractType.HOME_EXIT,
                                    InteractType.CAFE_ENTER, InteractType.CAFE_EXIT,
                                    InteractType.VEHICLE_DOOR -> Icons.Rounded.DoorFront
                                    InteractType.CAFE_CHAIR_SIT, InteractType.CAFE_CHAIR_STAND -> Icons.Rounded.Chair
                                    InteractType.VEHICLE_ENTER -> Icons.Rounded.DirectionsCar
                                    InteractType.VEHICLE_LOCKED_NOT_OWNED -> Icons.Rounded.Lock
                                    InteractType.CLOTHES_SHOP -> Icons.Rounded.Checkroom
                                    InteractType.NONE -> Icons.Rounded.Home
                                }
                                val isLocked = state.focusPromptType == InteractType.VEHICLE_LOCKED_NOT_OWNED
                                ActionChipButton(
                                    icon = icon,
                                    label = state.focusPromptLabel,
                                    tag = "btn_focus_interact",
                                    onClick = onPerformFocusInteract,
                                    highlight = !isLocked
                                )
                            } else {
                                // Quick fallback controls inside home for sleeping/exiting
                                if (state.canExitHome) {
                                    ActionChipButton(Icons.Rounded.Bedtime, "نوم", "btn_sleep_home", onSleepAtHome, highlight = true)
                                    ActionChipButton(Icons.Rounded.DoorFront, "خروج", "btn_exit_home", onEnterExitHome, highlight = true)
                                } else if (state.canEnterHome) {
                                    ActionChipButton(Icons.Rounded.Home, "دخول الشقة", "btn_enter_home", onEnterExitHome, highlight = true)
                                } else if (state.nearbyNpcId != null) {
                                    ActionChipButton(Icons.AutoMirrored.Rounded.Chat, "تحدث", "btn_talk_npc", onTalkNearby, highlight = true)
                                }
                            }
                            if (state.canExitHome && state.focusPromptType != InteractType.NONE) {
                                ActionChipButton(Icons.Rounded.Bedtime, "نوم", "btn_sleep_home", onSleepAtHome, highlight = false)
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

                // --- DETENTION OVERLAY CARD ---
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

/**
 * Circular virtual steering wheel that rotates smoothly under touch drag
 * and gradually self-centers back to 0° when released!
 */
@Composable
private fun VirtualSteeringWheel(
    modifier: Modifier,
    onSteerChanged: (Float) -> Unit
) {
    val maxAngleDeg = 135f
    var wheelAngleDeg by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var lastTouchAngleDeg by remember { mutableFloatStateOf(0f) }

    // Gradual realistic self-centering spring when released
    LaunchedEffect(isDragging) {
        if (!isDragging) {
            var lastNs = 0L
            while (abs(wheelAngleDeg) > 0.6f) {
                val frameNs = withFrameNanos { it }
                if (lastNs != 0L) {
                    val dt = ((frameNs - lastNs) / 1_000_000_000f).coerceIn(0.005f, 0.05f)
                    val returnRate = (dt * 7.5f).coerceAtMost(1f)
                    wheelAngleDeg *= (1f - returnRate)
                    onSteerChanged((wheelAngleDeg / maxAngleDeg).coerceIn(-1f, 1f))
                }
                lastNs = frameNs
            }
            wheelAngleDeg = 0f
            onSteerChanged(0f)
        }
    }

    Box(
        modifier = modifier
            .size(134.dp)
            .clip(CircleShape)
            .pointerInput(Unit) {
                val center = Offset(size.width / 2f, size.height / 2f)
                detectDragGestures(
                    onDragStart = { start ->
                        isDragging = true
                        lastTouchAngleDeg = Math.toDegrees(atan2((start.y - center.y).toDouble(), (start.x - center.x).toDouble())).toFloat()
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onDrag = { change, _ ->
                        change.consume()
                        val pos = change.position
                        val curDeg = Math.toDegrees(atan2((pos.y - center.y).toDouble(), (pos.x - center.x).toDouble())).toFloat()
                        var delta = curDeg - lastTouchAngleDeg
                        while (delta > 180f) delta -= 360f
                        while (delta < -180f) delta += 360f
                        lastTouchAngleDeg = curDeg
                        wheelAngleDeg = (wheelAngleDeg + delta).coerceIn(-maxAngleDeg, maxAngleDeg)
                        onSteerChanged((wheelAngleDeg / maxAngleDeg).coerceIn(-1f, 1f))
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f - 6f

            // Subtle backing ring
            drawCircle(color = Color(0x660E1824), radius = r + 6f, center = c)

            rotate(degrees = wheelAngleDeg, pivot = c) {
                // Outer leather steering rim
                drawCircle(color = Color(0xFF1F2630), radius = r, center = c, style = Stroke(width = 16f))
                drawCircle(color = Color(0xFF3E4959), radius = r, center = c, style = Stroke(width = 2.5f))

                // Red top-center alignment stripe
                drawArc(
                    color = CrimsonAlert,
                    startAngle = -100f,
                    sweepAngle = 20f,
                    useCenter = false,
                    topLeft = Offset(c.x - r, c.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 16f, cap = StrokeCap.Butt)
                )

                // Three sporty spokes
                drawLine(Color(0xFF2C3542), c, Offset(c.x - r * 0.92f, c.y + r * 0.14f), strokeWidth = 12f, cap = StrokeCap.Round)
                drawLine(Color(0xFF2C3542), c, Offset(c.x + r * 0.92f, c.y + r * 0.14f), strokeWidth = 12f, cap = StrokeCap.Round)
                drawLine(Color(0xFF2C3542), c, Offset(c.x, c.y + r * 0.94f), strokeWidth = 14f, cap = StrokeCap.Round)

                // Center horn boss with brass emblem
                drawCircle(color = Color(0xFF1B2330), radius = r * 0.30f, center = c)
                drawCircle(color = BrassGold, radius = r * 0.30f, center = c, style = Stroke(width = 2.5f))
                drawCircle(color = BrassGold, radius = r * 0.11f, center = c)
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
            val scale = 0.56f // slightly wider view showing Nile bridge & Haram road cues
            val px = state.player.x
            val pz = state.player.z

            // Nile river channel band
            val riverTop = cy + (EgyptianWorldData.NILE_WATER_END_Z - pz) * scale
            val riverBot = cy + (EgyptianWorldData.NILE_WATER_START_Z - pz) * scale
            if (riverBot > 0f && riverTop < h) {
                drawRect(
                    color = Color(0xFF1D6E8C),
                    topLeft = Offset(0f, riverTop.coerceAtLeast(0f)),
                    size = Size(w, (riverBot.coerceAtMost(h) - riverTop.coerceAtLeast(0f)).coerceAtLeast(1f))
                )
            }

            // Roads (narrow alleys rendered thin amber-brown)
            for (r in EgyptianWorldData.roads) {
                val left = cx + (r.x1 - px) * scale
                val right = cx + (r.x2 - px) * scale
                val top = cy + (r.z1 - pz) * scale
                val bot = cy + (r.z2 - pz) * scale
                drawRect(
                    color = if (r.isNarrowAlley) Color(0xFF9C7A54) else Color(0xFF424A56),
                    topLeft = Offset(left, top),
                    size = Size((right - left).coerceAtLeast(1f), (bot - top).coerceAtLeast(1f))
                )
            }

            // Buildings (pyramids warm gold-sand)
            for (b in EgyptianWorldData.buildings) {
                val bx = cx + (b.x - b.width * 0.5f - px) * scale
                val bz = cy + (b.z - b.depth * 0.5f - pz) * scale
                val bColor = when {
                    b.isEnterableHome -> BrassGold
                    b.isEnterableCafe -> EmeraldMosque
                    b.style == com.example.data.model.BuildingStyle.PYRAMID_GREAT -> Color(0xFFD6B26E)
                    else -> Color(0xFF7D7466)
                }
                drawRect(
                    color = bColor,
                    topLeft = Offset(bx, bz),
                    size = Size((b.width * scale).coerceAtLeast(2f), (b.depth * scale).coerceAtLeast(2f))
                )
            }

            // CCTV cameras
            for (cam in EgyptianWorldData.cctvCameras) {
                val kx = cx + (cam.x - px) * scale
                val kz = cy + (cam.z - pz) * scale
                drawCircle(color = Color(0xFFFFB703), radius = 1.8f, center = Offset(kx, kz))
            }

            // NPCs & Police Officers
            for (n in state.npcs) {
                val nx = cx + (n.x - px) * scale
                val nz = cy + (n.z - pz) * scale
                val dotColor = if (n.isPoliceOfficer) Color(0xFF3A86FF) else Color(0xFF5CE1E6)
                drawCircle(color = dotColor, radius = if (n.isPoliceOfficer) 3.2f else 2.4f, center = Offset(nx, nz))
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
private fun SpeedometerGauge(
    kmh: Int,
    vehicleName: String,
    damageLevel: Float,
    modifier: Modifier
) {
    Surface(
        color = HudGlass,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, if (damageLevel > 0.5f) CrimsonAlert else BrassGold),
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
                    val statusText = if (damageLevel > 0.12f) "كم / س • ضرر ${(damageLevel * 100).roundToInt()}%" else "كم / س"
                    Text(
                        statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (damageLevel > 0.4f) CrimsonAlert else SandstoneCream
                    )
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
                    Icon(icon, contentDescription = desc, tint = BrassGold, modifier = Modifier.size(20.dp))
                }
            } else {
                Icon(icon, contentDescription = desc, tint = BrassGold, modifier = Modifier.size(20.dp))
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
