package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GameSettings
import com.example.data.model.GameUiState
import com.example.data.model.GraphicsQuality
import com.example.data.model.OutfitStyle
import com.example.data.model.PlayerAppearance
import com.example.engine.world.EgyptianWorldData
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.EmeraldMosque
import com.example.ui.theme.HudGlass
import com.example.ui.theme.HudGlassBorder
import com.example.ui.theme.NileNavy
import com.example.ui.theme.SandstoneCream
import com.example.ui.theme.TwilightSlate

@Composable
fun PauseScreen(
    onResume: () -> Unit,
    onSave: () -> Unit,
    onMap: () -> Unit,
    onCustomize: () -> Unit,
    onSettings: () -> Unit,
    onTitle: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8080D14))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = TwilightSlate,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, BrassGold),
            modifier = Modifier.width(360.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("إيقاف مؤقت", style = MaterialTheme.typography.headlineLarge, color = BrassGold)
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NileNavy),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_resume_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "متابعة")
                    Spacer(Modifier.width(8.dp))
                    Text("متابعة اللعب", style = MaterialTheme.typography.titleMedium)
                }
                PauseRowBtn("حفظ التقدم محلياً", Icons.Rounded.Save, onSave)
                PauseRowBtn("خريطة العالم", Icons.Rounded.LocationOn, onMap)
                PauseRowBtn("تخصيص الشخصية", Icons.Rounded.Check, onCustomize)
                PauseRowBtn("الإعدادات", Icons.Rounded.Settings, onSettings)
                PauseRowBtn("الرجوع لشاشة البداية", Icons.Rounded.Home, onTitle)
            }
        }
    }
}

@Composable
private fun PauseRowBtn(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(
        color = HudGlass,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HudGlassBorder),
        modifier = Modifier.fillMaxWidth().height(48.dp).clickable(onClick = onClick)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = label, tint = BrassGold, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, color = SandstoneCream)
        }
    }
}

@Composable
fun WorldMapScreen(
    state: GameUiState,
    onFastTravel: (Float, Float, String) -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE60B1320))
            .safeDrawingPadding()
            .padding(18.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("خريطة العالم — حي النور ووسط البلد وكورنيش النيل", style = MaterialTheme.typography.headlineMedium, color = BrassGold)
                Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = HudGlass, contentColor = SandstoneCream), modifier = Modifier.height(48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    Spacer(Modifier.width(6.dp))
                    Text("رجوع")
                }
            }

            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Full interactive Canvas city map
                Surface(
                    color = Color(0xFF142030),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, BrassGold),
                    modifier = Modifier.weight(0.62f).fillMaxHeight()
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                        val mapMinX = -105f
                        val mapMaxX = 105f
                        val mapMinZ = -98f
                        val mapMaxZ = 75f
                        fun sx(x: Float) = ((x - mapMinX) / (mapMaxX - mapMinX)) * size.width
                        fun sz(z: Float) = ((z - mapMinZ) / (mapMaxZ - mapMinZ)) * size.height

                        // Nile water
                        drawRect(Color(0xFF1C6E8C), Offset.Zero, Size(size.width, sz(EgyptianWorldData.NILE_WATER_START_Z)))
                        // Roads
                        for (r in EgyptianWorldData.roads) {
                            drawRect(
                                Color(0xFF47505E),
                                Offset(sx(r.x1), sz(r.z1)),
                                Size((sx(r.x2) - sx(r.x1)).coerceAtLeast(3f), (sz(r.z2) - sz(r.z1)).coerceAtLeast(3f))
                            )
                        }
                        // Buildings
                        for (b in EgyptianWorldData.buildings) {
                            drawRect(
                                if (b.isEnterableHome) BrassGold else if (b.id == "mosque_main") EmeraldMosque else Color(0xFF91836E),
                                Offset(sx(b.x - b.width * 0.5f), sz(b.z - b.depth * 0.5f)),
                                Size((sx(b.x + b.width * 0.5f) - sx(b.x - b.width * 0.5f)).coerceAtLeast(3f), (sz(b.z + b.depth * 0.5f) - sz(b.z - b.depth * 0.5f)).coerceAtLeast(3f))
                            )
                        }
                        // Landmarks
                        for (pin in EgyptianWorldData.landmarks) {
                            drawCircle(BrassGold, radius = 6f, center = Offset(sx(pin.x), sz(pin.z)))
                        }
                        // Player marker
                        drawCircle(Color(0xFFFF595E), radius = 8f, center = Offset(sx(state.player.x), sz(state.player.z)))
                    }
                }

                // Landmarks list with instant Fast Travel!
                LazyColumn(modifier = Modifier.weight(0.38f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(EgyptianWorldData.landmarks) { pin ->
                        Surface(
                            color = HudGlass,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, HudGlassBorder),
                            modifier = Modifier.fillMaxWidth().clickable { onFastTravel(pin.x, pin.z, pin.name) }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(pin.name, style = MaterialTheme.typography.titleMedium, color = SandstoneCream)
                                    Text(pin.district.arabicName, style = MaterialTheme.typography.labelSmall, color = Color(0xFFB8C4D4))
                                }
                                Text("انتقال", style = MaterialTheme.typography.labelLarge, color = BrassGold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CharacterCustomizeScreen(
    current: PlayerAppearance,
    onUpdate: (PlayerAppearance) -> Unit,
    onBack: () -> Unit
) {
    var name by remember { mutableStateOf(current.name) }
    val topPalette = listOf(0xFF1F2A38.toInt(), 0xFFB8332A.toInt(), 0xFF1E8465.toInt(), 0xFFD99A26.toInt(), 0xFF3E5A8A.toInt(), 0xFFEDE8DC.toInt())
    val skinPalette = listOf(0xFFE0B490.toInt(), 0xFFC6936B.toInt(), 0xFFB27B52.toInt(), 0xFF8C5A38.toInt())

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE00C131F))
            .safeDrawingPadding()
            .padding(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("تخصيص الشخصية الرئيسية", style = MaterialTheme.typography.headlineMedium, color = BrassGold)
                Button(
                    onClick = {
                        onUpdate(current.copy(name = name.trim().ifEmpty { "أحمد" }))
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NileNavy),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("حفظ ورجوع")
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; onUpdate(current.copy(name = it)) },
                label = { Text("اسم شخصيتك") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrassGold, unfocusedBorderColor = HudGlassBorder, focusedTextColor = SandstoneCream, unfocusedTextColor = SandstoneCream),
                modifier = Modifier.width(300.dp)
            )

            Text("نوع الملابس:", style = MaterialTheme.typography.titleMedium, color = BrassGold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutfitStyle.entries.forEach { st ->
                    val selected = current.outfitStyle == st
                    Surface(
                        color = if (selected) BrassGold else HudGlass,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (selected) SandstoneCream else HudGlassBorder),
                        modifier = Modifier.height(48.dp).clickable { onUpdate(current.copy(outfitStyle = st)) }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Text(st.arabicLabel, style = MaterialTheme.typography.labelLarge, color = if (selected) NileNavy else SandstoneCream)
                        }
                    }
                }
            }

            Text("لون الملابس:", style = MaterialTheme.typography.titleMedium, color = BrassGold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                topPalette.forEach { hex ->
                    val sel = current.topColorHex == hex
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(if (sel) 3.dp else 1.dp, if (sel) BrassGold else SandstoneCream, CircleShape)
                            .clickable { onUpdate(current.copy(topColorHex = hex)) }
                    )
                }
            }

            Text("درجة البشرة:", style = MaterialTheme.typography.titleMedium, color = BrassGold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                skinPalette.forEach { hex ->
                    val sel = current.skinToneHex == hex
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(if (sel) 3.dp else 1.dp, if (sel) BrassGold else SandstoneCream, CircleShape)
                            .clickable { onUpdate(current.copy(skinToneHex = hex)) }
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("طاقية / غطاء رأس مصري:", style = MaterialTheme.typography.titleMedium, color = SandstoneCream)
                Switch(
                    checked = current.hasCap,
                    onCheckedChange = { onUpdate(current.copy(hasCap = it)) },
                    colors = SwitchDefaults.colors(checkedThumbColor = NileNavy, checkedTrackColor = BrassGold)
                )
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: GameSettings,
    fpsEstimate: Int,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE60B1320))
            .safeDrawingPadding()
            .padding(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("الإعدادات (الأداء الحالي: $fpsEstimate FPS)", style = MaterialTheme.typography.headlineMedium, color = BrassGold)
                Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NileNavy), modifier = Modifier.height(48.dp)) {
                    Text("حفظ ورجوع")
                }
            }

            Text("جودة الرسومات (تؤثر فعلياً على المسافة والظلال والإضاءة):", style = MaterialTheme.typography.titleMedium, color = BrassGold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GraphicsQuality.entries.forEach { q ->
                    val sel = settings.graphicsQuality == q
                    Surface(
                        color = if (sel) BrassGold else HudGlass,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (sel) SandstoneCream else HudGlassBorder),
                        modifier = Modifier.weight(1f).height(48.dp).clickable { onUpdate { it.copy(graphicsQuality = q) } }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(q.arabicLabel, style = MaterialTheme.typography.titleMedium, color = if (sel) NileNavy else SandstoneCream)
                        }
                    }
                }
            }

            SettingSlider("الصوت الرئيسي", settings.masterVolume) { v -> onUpdate { it.copy(masterVolume = v) } }
            SettingSlider("أصوات المركبات والمحركات", settings.vehicleVolume) { v -> onUpdate { it.copy(vehicleVolume = v) } }
            SettingSlider("أصوات الشارع والبيئة", settings.ambientVolume) { v -> onUpdate { it.copy(ambientVolume = v) } }
            SettingSlider("حساسية الكاميرا", (settings.cameraSensitivity - 0.4f) / 1.4f) { v ->
                onUpdate { it.copy(cameraSensitivity = 0.4f + v * 1.4f) }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("عكس حركة الكاميرا الرأسية:", style = MaterialTheme.typography.titleMedium, color = SandstoneCream)
                Switch(checked = settings.invertY, onCheckedChange = { v -> onUpdate { it.copy(invertY = v) } })
                Spacer(Modifier.width(18.dp))
                Text("كتم كل الأصوات:", style = MaterialTheme.typography.titleMedium, color = SandstoneCream)
                Switch(checked = settings.muted, onCheckedChange = { v -> onUpdate { it.copy(muted = v) } })
            }
        }
    }
}

@Composable
private fun SettingSlider(label: String, value: Float, onChanged: (Float) -> Unit) {
    Column {
        Text("$label: ${(value.coerceIn(0f, 1f) * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = SandstoneCream)
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onChanged,
            colors = SliderDefaults.colors(thumbColor = BrassGold, activeTrackColor = BrassGold)
        )
    }
}

@Composable
fun HelpScreen(onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE80B1320))
            .safeDrawingPadding()
            .padding(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("دليل التحكم والشفافية التقنية", style = MaterialTheme.typography.headlineMedium, color = BrassGold)
                Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NileNavy), modifier = Modifier.height(48.dp)) {
                    Text("رجوع")
                }
            }
            Text("• الحركة: استخدم عصا التحكم اليسرى للمشي، واضغط (جري) أو (قفز) من اليمين، واسحب وسط الشاشة لتدوير الكاميرا.", style = MaterialTheme.typography.bodyLarge, color = SandstoneCream)
            Text("• القيادة: اقترب من أي مركبة (توك توك، سيدان، ميكروباص، موتوسيكل، نقل، أتوبيس) واضغط (ركوب).", style = MaterialTheme.typography.bodyLarge, color = SandstoneCream)
            Text("• البيت: توجه إلى عمارة النور واضغط (دخول الشقة) لاستكشاف غرفتك وشراء أثاث يظهر فعلياً في 3D والنوم حتى الصباح.", style = MaterialTheme.typography.bodyLarge, color = SandstoneCream)
            Text("• الحوارات والشخصيات: تعمل بنظام ذكي محلي باللهجة المصرية وذاكرة محفوظة محلياً داخل قاعدة بيانات Room دون الحاجة لأي إنترنت أو API مدفوع.", style = MaterialTheme.typography.bodyLarge, color = EmeraldMosque)
            Text("• حدود النسخة الأولى: تم بناؤها بمحرك OpenGL ES 2.0 أصلي مع خامات وإضاءة إجرائية (بدون موديلات خارجية مدفوعة أو Firebase مدفوع). لتحسين الواقعية إلى مستوى Unreal/Unity AAA ستحتاج ملفات موديلات 3D (.glb/.fbx) وأصوات مسجلة حقيقية.", style = MaterialTheme.typography.bodyMedium, color = BrassGold)
        }
    }
}

@Composable
fun PortraitGuardOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NileNavy)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.ScreenRotation, contentDescription = "دوّر الهاتف", tint = BrassGold, modifier = Modifier.size(64.dp))
            Text(
                text = "من فضلك دوّر الهاتف للوضع الأفقي",
                fontFamily = CairoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = BrassGold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "لعبة «حكاية شارع» مصممة للعب بالوضع الأفقي فقط.",
                style = MaterialTheme.typography.bodyLarge,
                color = SandstoneCream,
                textAlign = TextAlign.Center
            )
        }
    }
}
