package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.HudGlass
import com.example.ui.theme.HudGlassBorder
import com.example.ui.theme.NileNavy
import com.example.ui.theme.SandstoneCream

@Composable
fun TitleScreen(
    playerName: String,
    hasSavedGame: Boolean,
    isRamadan: Boolean,
    onContinue: () -> Unit,
    onNewGame: () -> Unit,
    onCustomize: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit
) {
    val entranceAlpha by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "title_alpha"
    )
    val kenBurns = rememberInfiniteTransition(label = "title_ken_burns")
    val bgScale by kenBurns.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bg_scale"
    )
    val bgShiftX by kenBurns.animateFloat(
        initialValue = 0f,
        targetValue = -16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bg_shift"
    )

    // Cinematic full-bleed Egyptian street backdrop distinct from gameplay HUD
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A111B))
            .alpha(entranceAlpha)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_title_egypt_street),
            contentDescription = "مشهد سينمائي لشارع مصري عند الغروب مع الشخصية الرئيسية والمركبات والمسجد المملوكي",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = bgScale
                    scaleY = bgScale
                    translationX = bgShiftX
                }
        )

        // Atmospheric asymmetric gradient scrim (darkens left/menu area in RTL -> start is RIGHT, so mirror smartly!)
        // Wait: in RTL, Alignment.CenterStart puts menu on the RIGHT edge, while our generated image has the hero on the RIGHT
        // and clean negative space on the LEFT! Place menu on Alignment.CenterEnd (physical LEFT) so hero shines on the RIGHT!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xEB070E18),
                        0.36f to Color(0xBF0B1422),
                        0.60f to Color(0x380E1624),
                        1.0f to Color(0x18000000)
                    )
                )
        )
        // Subtle top/bottom vignette for dramatic cinema polish
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x5508101C),
                        0.22f to Color.Transparent,
                        0.78f to Color.Transparent,
                        1.0f to Color(0x99060B12)
                    )
                )
        )

        // Menu panel aligned physically on the LEFT (CenterEnd in RTL) leaving the right-side hero unobstructed!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 28.dp, vertical = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(292.dp)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                Surface(
                    color = Color(0x66101B2B),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.55f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(BrassGold, CircleShape)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "STREET TALES: EGYPT",
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = BrassGold,
                            letterSpacing = 1.4.sp
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                Text(
                    text = "حكاية شارع",
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 48.sp,
                    color = BrassGold,
                    lineHeight = 52.sp
                )

                Text(
                    text = if (isRamadan) "القاهرة • الجيزة • الغربية — رمضان ☾" else "القاهرة • الجيزة • الغربية",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = SandstoneCream
                )

                if (playerName.isNotBlank()) {
                    Text(
                        text = "أهلاً بك يا $playerName في عالمك المفتوح",
                        style = MaterialTheme.typography.bodySmall,
                        color = SandstoneCream.copy(alpha = 0.80f),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))

                if (hasSavedGame) {
                    Button(
                        onClick = onContinue,
                        colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NileNavy),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("continue_game_button")
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = "استكمال")
                        Spacer(Modifier.width(8.dp))
                        Text("استكمال", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Button(
                    onClick = onNewGame,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (hasSavedGame) Color(0x99121F30) else BrassGold,
                        contentColor = if (hasSavedGame) SandstoneCream else NileNavy
                    ),
                    border = if (hasSavedGame) BorderStroke(1.dp, BrassGold.copy(alpha = 0.55f)) else null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("start_game_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "ابدأ الحياة")
                    Spacer(Modifier.width(8.dp))
                    Text("ابدأ الحياة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(8.dp))

                TitleMenuButton("تخصيص الشخصية", Icons.Rounded.Person, "customize_button", onCustomize)
                Spacer(Modifier.height(7.dp))
                TitleMenuButton("خريطة العالم", Icons.Rounded.Map, "world_map_button", onOpenMap)
                Spacer(Modifier.height(7.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TitleMenuCompactButton("الإعدادات", Icons.Rounded.Settings, "settings_button", Modifier.weight(1f), onOpenSettings)
                    TitleMenuCompactButton("المساعدة", Icons.Rounded.HelpOutline, "help_button", Modifier.weight(1f), onOpenHelp)
                }
            }

            // Bottom-right (Start in RTL) subtle offline chip beneath the hero scene
            Surface(
                color = Color(0x990C1420),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, HudGlassBorder),
                modifier = Modifier.align(Alignment.BottomStart)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        Icons.Rounded.WifiOff,
                        contentDescription = "يعمل دون إنترنت",
                        tint = BrassGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "عالم مصري متصل دون إنترنت • 3D",
                        style = MaterialTheme.typography.labelSmall,
                        color = SandstoneCream
                    )
                }
            }
        }
    }
}

@Composable
private fun TitleMenuButton(
    label: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        color = Color(0xA60F1A29),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HudGlassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag(tag)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Icon(icon, contentDescription = label, tint = BrassGold, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, color = SandstoneCream)
        }
    }
}

@Composable
private fun TitleMenuCompactButton(
    label: String,
    icon: ImageVector,
    tag: String,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = Color(0xA60F1A29),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HudGlassBorder),
        modifier = modifier
            .height(48.dp)
            .testTag(tag)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(icon, contentDescription = label, tint = BrassGold, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = SandstoneCream, maxLines = 1)
        }
    }
}
