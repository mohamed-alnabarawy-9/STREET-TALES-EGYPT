package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.HudGlass
import com.example.ui.theme.HudGlassBorder
import com.example.ui.theme.NileNavy
import com.example.ui.theme.SandstoneCream

@Composable
fun TitleScreen(
    hasSavedGame: Boolean,
    isRamadan: Boolean,
    onContinue: () -> Unit,
    onNewGame: () -> Unit,
    onCustomize: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit
) {
    val alpha by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "title_alpha"
    )

    // Subtle right-side atmospheric scrim over the live 3D Egyptian street so gold title shines!
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0x550C131D),
                        Color(0xC90B121C)
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 28.dp, vertical = 16.dp)
    ) {
        // Right side (start in RTL): Game Title & Menu Buttons
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(275.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start
        ) {
            // Golden Game Title «حكاية شارع»
            Text(
                text = "حكاية شارع",
                fontFamily = CairoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 44.sp,
                color = BrassGold,
                lineHeight = 50.sp
            )
            Surface(
                color = HudGlass,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, HudGlassBorder)
            ) {
                Text(
                    text = if (isRamadan) "عيش حياتك في مصر • أجواء رمضان ☾" else "عيش حياتك في مصر",
                    style = MaterialTheme.typography.titleMedium,
                    color = SandstoneCream,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            Spacer(Modifier.height(18.dp))

            if (hasSavedGame) {
                Button(
                    onClick = onContinue,
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NileNavy),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("continue_game_button")
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = "متابعة اللعبة")
                    Spacer(Modifier.width(8.dp))
                    Text("متابعة اللعبة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
            }

            Button(
                onClick = onNewGame,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (hasSavedGame) HudGlass else BrassGold,
                    contentColor = if (hasSavedGame) SandstoneCream else NileNavy
                ),
                border = if (hasSavedGame) BorderStroke(1.dp, HudGlassBorder) else null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("start_game_button")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "ابدأ اللعبة")
                Spacer(Modifier.width(8.dp))
                Text(if (hasSavedGame) "لعبة جديدة" else "ابدأ اللعبة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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

        // Bottom-left (end in RTL): Offline indicator & version
        Surface(
            color = HudGlass,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, HudGlassBorder),
            modifier = Modifier.align(Alignment.BottomEnd)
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
                    text = "يعمل دون إنترنت • نسخة 3D أولى 1.0",
                    style = MaterialTheme.typography.labelSmall,
                    color = SandstoneCream
                )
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
        color = HudGlass,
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
        color = HudGlass,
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
