package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CrimeType
import com.example.data.model.FurnitureType
import com.example.data.model.GameUiState
import com.example.data.model.InGameModal
import com.example.data.model.JobType
import com.example.data.model.ReportStatus
import com.example.data.model.VehicleType
import com.example.data.model.WantedStatus
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldMosque
import com.example.ui.theme.HudGlass
import com.example.ui.theme.HudGlassBorder
import com.example.ui.theme.NileNavy
import com.example.ui.theme.SandstoneCream
import com.example.ui.theme.TerracottaAccent
import com.example.ui.theme.TwilightSlate

@Composable
fun InGameModalOverlay(
    state: GameUiState,
    onClose: () -> Unit,
    onSendOption: (String) -> Unit,
    onSendFreeText: (String) -> Unit,
    onTalkNpc: (String) -> Unit,
    onSendPhoneReply: (String, String, String) -> Unit,
    onBuyProperty: (String) -> Unit,
    onHireWorker: (String) -> Unit,
    onBuyFurniture: (FurnitureType) -> Unit,
    onBuyOrSpawnVehicle: (VehicleType) -> Unit,
    onStartJob: (JobType) -> Unit,
    onToggleRamadan: () -> Unit,
    onSleepAtHome: () -> Unit,
    onAddChild: (String) -> Unit,
    onCommitCrime: (CrimeType) -> Unit,
    onPayBail: () -> Unit,
    onBuyOrEquipClothing: (String) -> Unit
) {
    val modal = state.activeModal
    if (modal == InGameModal.NONE) return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xA6080D14))
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = TwilightSlate,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, BrassGold),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.90f)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = when (modal) {
                            InGameModal.DIALOGUE -> {
                                val npc = state.npcs.firstOrNull { it.id == state.dialogue?.npcId }
                                "${npc?.name ?: "حوار"} • ${npc?.roleTitle ?: ""}"
                            }
                            InGameModal.PHONE -> "الهاتف • الرسائل وجهات الاتصال"
                            InGameModal.PROPERTIES -> "الممتلكات والمشاريع وأثاث البيت"
                            InGameModal.VEHICLES -> "معرض وجراج المركبات"
                            InGameModal.JOBS -> "الوظائف والأنشطة المتاحة"
                            InGameModal.CALENDAR -> "التقويم والمناسبات المصرية"
                            InGameModal.RELATIONS, InGameModal.FAMILY -> "العلاقات والذكريات والأسرة"
                            InGameModal.JUSTICE -> "الشرطة والبلاغات وكاميرات المراقبة"
                            InGameModal.WARDROBE -> "محل الملابس والدولاب الخاص (${state.player.cash} ج.م)"
                            InGameModal.NONE -> ""
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = BrassGold
                    )
                    IconButton(onClick = onClose, modifier = Modifier.testTag("modal_close_button")) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = SandstoneCream)
                    }
                }

                Spacer(Modifier.height(8.dp))

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (modal) {
                        InGameModal.DIALOGUE -> DialogueModalBody(state, onSendOption, onSendFreeText)
                        InGameModal.PHONE -> PhoneModalBody(state, onTalkNpc, onSendPhoneReply)
                        InGameModal.PROPERTIES -> PropertiesModalBody(state, onBuyProperty, onHireWorker, onBuyFurniture)
                        InGameModal.VEHICLES -> VehiclesModalBody(state, onBuyOrSpawnVehicle)
                        InGameModal.JOBS -> JobsModalBody(state, onStartJob)
                        InGameModal.CALENDAR -> CalendarModalBody(state, onToggleRamadan, onSleepAtHome)
                        InGameModal.RELATIONS, InGameModal.FAMILY -> RelationsModalBody(state, onTalkNpc, onAddChild)
                        InGameModal.JUSTICE -> JusticeModalBody(state, onCommitCrime, onPayBail)
                        InGameModal.WARDROBE -> WardrobeModalBody(state, onBuyOrEquipClothing)
                        InGameModal.NONE -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogueModalBody(
    state: GameUiState,
    onSendOption: (String) -> Unit,
    onSendFreeText: (String) -> Unit
) {
    val session = state.dialogue ?: return
    val npc = state.npcs.firstOrNull { it.id == session.npcId } ?: return
    var inputText by remember { mutableStateOf("") }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // NPC status & memories panel
        Surface(
            color = HudGlass,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, HudGlassBorder),
            modifier = Modifier.weight(0.35f).fillMaxHeight()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("الطباع: ${npc.personality.arabicLabel}", style = MaterialTheme.typography.labelLarge, color = BrassGold)
                Text("المزاج: ${npc.mood} • العمر: ${npc.age}", style = MaterialTheme.typography.labelSmall, color = SandstoneCream)
                if (npc.refusesTrade) {
                    Text("حالة التعامل: يرفض البيع حتى تعتذر", style = MaterialTheme.typography.labelSmall, color = CrimsonAlert)
                }
                StatMeter("الصداقة", npc.friendship, EmeraldMosque)
                StatMeter("الثقة", npc.trust, BrassGold)
                StatMeter("الاحترام", npc.respect, Color(0xFF5CE1E6))
                if (npc.canMarry) StatMeter("المودة", npc.affection, TerracottaAccent)
                Spacer(Modifier.height(4.dp))
                Text("الذكريات المسجّلة:", style = MaterialTheme.typography.labelSmall, color = BrassGold)
                LazyColumn(modifier = Modifier.weight(1f)) {
                    if (npc.memories.isEmpty()) {
                        item { Text("لسه مفيش مواقف مسجلة بينكم.", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9FB0C4)) }
                    } else {
                        items(npc.memories.reversed().take(4)) { mem ->
                            Text("• يوم ${mem.dayStamp}: ${mem.text}", style = MaterialTheme.typography.labelSmall, color = SandstoneCream)
                        }
                    }
                }
            }
        }

        // Conversation & Egyptian dialect quick choices + free text input
        Column(modifier = Modifier.weight(0.65f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                color = Color(0xFF102030),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BrassGold),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    if (!session.lastPlayerMessage.isNullOrBlank()) {
                        Text("أنت: ${session.lastPlayerMessage}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFB8C4D4))
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(session.npcMessage, style = MaterialTheme.typography.bodyLarge, color = SandstoneCream)
                }
            }

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(session.quickReplies) { opt ->
                    Surface(
                        color = HudGlass,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, HudGlassBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable { onSendOption(opt.id) }
                    ) {
                        Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Text(opt.label, style = MaterialTheme.typography.bodyMedium, color = BrassGold)
                        }
                    }
                }
            }

            // Free text Arabic input (offline Egyptian dialect parser)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("اكتب ردك باللهجة المصرية (يعمل محلياً)...", style = MaterialTheme.typography.bodyMedium) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BrassGold,
                        unfocusedBorderColor = HudGlassBorder,
                        focusedTextColor = SandstoneCream,
                        unfocusedTextColor = SandstoneCream
                    ),
                    modifier = Modifier.weight(1f).testTag("dialogue_input")
                )
                Button(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onSendFreeText(inputText)
                            inputText = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NileNavy),
                    modifier = Modifier.height(50.dp).testTag("dialogue_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال")
                }
            }
        }
    }
}

@Composable
private fun PhoneModalBody(
    state: GameUiState,
    onTalkNpc: (String) -> Unit,
    onSendPhoneReply: (String, String, String) -> Unit
) {
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Messages thread
        Column(modifier = Modifier.weight(0.6f).fillMaxHeight()) {
            Text("الرسائل الواردة والدعوات", style = MaterialTheme.typography.titleMedium, color = BrassGold)
            Spacer(Modifier.height(6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                items(state.messages) { msg ->
                    Surface(
                        color = if (msg.isFromPlayer) Color(0xFF1F3B4D) else HudGlass,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, HudGlassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(msg.senderName, style = MaterialTheme.typography.labelLarge, color = BrassGold)
                                Text(msg.timeLabel, style = MaterialTheme.typography.labelSmall, color = Color(0xFFB8C4D4))
                            }
                            Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = SandstoneCream)
                            if (!msg.isFromPlayer) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "رد سريع: تمام جاي!",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldMosque,
                                    modifier = Modifier.clickable { onSendPhoneReply(msg.senderId, msg.senderName, "تمام يا غالي جايلك!") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Contacts list
        Column(modifier = Modifier.weight(0.4f).fillMaxHeight()) {
            Text("جهات الاتصال", style = MaterialTheme.typography.titleMedium, color = BrassGold)
            Spacer(Modifier.height(6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.npcs) { npc ->
                    Surface(
                        color = HudGlass,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, HudGlassBorder),
                        modifier = Modifier.fillMaxWidth().height(48.dp).clickable { onTalkNpc(npc.id) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Text(npc.name, style = MaterialTheme.typography.labelLarge, color = SandstoneCream)
                            Text("اتصال / حوار", style = MaterialTheme.typography.labelSmall, color = BrassGold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PropertiesModalBody(
    state: GameUiState,
    onBuyProperty: (String) -> Unit,
    onHireWorker: (String) -> Unit,
    onBuyFurniture: (FurnitureType) -> Unit
) {
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Properties & Businesses
        Column(modifier = Modifier.weight(0.55f).fillMaxHeight()) {
            Text("العقارات والمشاريع (الرصيد: ${state.player.cash} ج.م)", style = MaterialTheme.typography.titleMedium, color = BrassGold)
            Spacer(Modifier.height(6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.properties) { prop ->
                    Surface(color = HudGlass, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, if (prop.isOwned) EmeraldMosque else HudGlassBorder)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(prop.name, style = MaterialTheme.typography.titleMedium, color = SandstoneCream)
                                if (prop.isOwned) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "مملوك", tint = EmeraldMosque, modifier = Modifier.size(18.dp))
                                } else {
                                    Text("${prop.price} ج.م", style = MaterialTheme.typography.labelLarge, color = BrassGold)
                                }
                            }
                            Text(prop.description, style = MaterialTheme.typography.labelSmall, color = Color(0xFFB8C4D4))
                            if (!prop.isOwned) {
                                Spacer(Modifier.height(6.dp))
                                Button(
                                    onClick = { onBuyProperty(prop.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NileNavy),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Store, contentDescription = "شراء", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("شراء (${prop.dailyIncome} ج.م/يوم)")
                                }
                            } else if (!prop.isHome) {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("الدخل: ${prop.dailyIncome + prop.hiredWorkers * 180} ج.م/يوم • عمال: ${prop.hiredWorkers}", style = MaterialTheme.typography.labelSmall, color = EmeraldMosque)
                                    Button(
                                        onClick = { onHireWorker(prop.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldMosque, contentColor = SandstoneCream),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("توظيف عامل (1500)")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Home Furniture (PHYSICALLY rendered inside 3D Apartment!)
        Column(modifier = Modifier.weight(0.45f).fillMaxHeight()) {
            Text("أثاث الشقة (يظهر داخل البيت 3D)", style = MaterialTheme.typography.titleMedium, color = BrassGold)
            Spacer(Modifier.height(6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FurnitureType.entries) { item ->
                    val owned = item in state.ownedFurniture
                    Surface(color = HudGlass, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, if (owned) EmeraldMosque else HudGlassBorder)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.arabicName, style = MaterialTheme.typography.titleMedium, color = SandstoneCream)
                                Text(item.description, style = MaterialTheme.typography.labelSmall, color = Color(0xFFB8C4D4))
                            }
                            Spacer(Modifier.width(6.dp))
                            if (owned) {
                                Text("مركّب", style = MaterialTheme.typography.labelLarge, color = EmeraldMosque)
                            } else {
                                Button(
                                    onClick = { onBuyFurniture(item) },
                                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NileNavy),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("${item.cost} ج.م")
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
private fun VehiclesModalBody(
    state: GameUiState,
    onBuyOrSpawnVehicle: (VehicleType) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text("11 نوع مركبة مختلفة — رصيدك: ${state.player.cash} ج.م (لا يمكنك ركوب مركبات غير مملوكة دون شراء أو مواجهة)", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB8C4D4))
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(VehicleType.entries) { type ->
                val veh = state.vehicles.firstOrNull { it.type == type }
                val owned = state.vehicles.any { it.type == type && it.isPlayerOwned }
                val ownerLabel = if (owned) "مملوكة لك" else "المالك الحالي: ${veh?.ownerName?.ifEmpty { "معرض السيارات" } ?: "معرض السيارات"}"
                Surface(color = HudGlass, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, if (owned) EmeraldMosque else HudGlassBorder)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(type.arabicName, style = MaterialTheme.typography.titleMedium, color = BrassGold)
                            Text(type.description, style = MaterialTheme.typography.labelSmall, color = SandstoneCream)
                            Text(
                                "$ownerLabel • سرعة: ${(type.maxSpeed * 3.6f).toInt()} كم/س • عرض: ${type.width}م",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (owned) EmeraldMosque else Color(0xFFB8C4D4)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = { onBuyOrSpawnVehicle(type) },
                            colors = ButtonDefaults.buttonColors(containerColor = if (owned) EmeraldMosque else BrassGold, contentColor = if (owned) SandstoneCream else NileNavy),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.DirectionsCar, contentDescription = type.arabicName, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (owned) "إحضار بجوارك" else "شراء ${type.buyPrice} ج.م")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WardrobeModalBody(
    state: GameUiState,
    onBuyOrEquipClothing: (String) -> Unit
) {
    val items = com.example.engine.world.EgyptianWorldData.clothingCatalog
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "اختر من دولابك مجاناً أو اشترِ ملابس جديدة بالجنيه المصري من محل الحاج فريد.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFB8C4D4)
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items) { item ->
                val owned = item.id in state.player.ownedClothingIds || item.priceEgp == 0
                val wearing = state.player.appearance.outfitStyle == item.outfitStyle &&
                    state.player.appearance.topColorHex == item.topColorHex
                Surface(
                    color = HudGlass,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (wearing) BrassGold else if (owned) EmeraldMosque else HudGlassBorder)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(Color(item.topColorHex), RoundedCornerShape(10.dp))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(item.name, style = MaterialTheme.typography.titleMedium, color = BrassGold)
                                Text(item.description, style = MaterialTheme.typography.labelSmall, color = SandstoneCream)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = { onBuyOrEquipClothing(item.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = when {
                                    wearing -> EmeraldMosque
                                    owned -> HudGlass
                                    else -> BrassGold
                                },
                                contentColor = if (wearing || owned) SandstoneCream else NileNavy
                            ),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                when {
                                    wearing -> "ترتديها الآن"
                                    owned -> "ارتداء"
                                    else -> "شراء ${item.priceEgp} ج.م"
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JobsModalBody(state: GameUiState, onStartJob: (JobType) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(JobType.entries) { job ->
            val reward = job.baseReward + state.player.reputation * 2
            Surface(color = HudGlass, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, HudGlassBorder)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(job.arabicName, style = MaterialTheme.typography.titleMedium, color = BrassGold)
                        Text(job.description, style = MaterialTheme.typography.bodyMedium, color = SandstoneCream)
                        Text("الأجر مع مكافأة السمعة: +$reward ج.م • المدة: ${job.durationHint}", style = MaterialTheme.typography.labelSmall, color = EmeraldMosque)
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = { onStartJob(job) },
                        colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NileNavy),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Work, contentDescription = job.arabicName, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ابدأ الشغل")
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarModalBody(
    state: GameUiState,
    onToggleRamadan: () -> Unit,
    onSleepAtHome: () -> Unit
) {
    val c = state.calendar
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(color = HudGlass, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, BrassGold)) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${c.weekdayName} ${c.day} ${c.monthName} ${c.year} — الساعة ${c.formattedTime}", style = MaterialTheme.typography.headlineMedium, color = BrassGold)
                Text("المناسبة الحالية: ${c.currentEvent.arabicName}", style = MaterialTheme.typography.titleMedium, color = SandstoneCream)
                Text("عمر شخصيتك: ${state.player.appearance.age} سنة • اليوم رقم ${c.totalDaysElapsed} من حكايتك", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB8C4D4))
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onToggleRamadan,
                colors = ButtonDefaults.buttonColors(containerColor = if (c.currentEvent.isRamadan) EmeraldMosque else BrassGold, contentColor = if (c.currentEvent.isRamadan) SandstoneCream else NileNavy),
                modifier = Modifier.weight(1f).height(50.dp).testTag("toggle_ramadan_button")
            ) {
                Text(if (c.currentEvent.isRamadan) "إيقاف معاينة زينة رمضان" else "تشغيل زينة وفوانيس رمضان في الشارع ☾")
            }
            Button(
                onClick = onSleepAtHome,
                colors = ButtonDefaults.buttonColors(containerColor = HudGlass, contentColor = SandstoneCream),
                border = BorderStroke(1.dp, HudGlassBorder),
                modifier = Modifier.weight(0.6f).height(50.dp)
            ) {
                Icon(Icons.Rounded.Bedtime, contentDescription = "نوم")
                Spacer(Modifier.width(6.dp))
                Text("نوم حتى الصباح")
            }
        }

        Text("أقرب أعياد ميلاد الشخصيات في التقويم:", style = MaterialTheme.typography.titleMedium, color = BrassGold)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(state.npcs.take(5)) { npc ->
                val m = ((npc.birthDayOfYear - 1) / 30) + 1
                val d = ((npc.birthDayOfYear - 1) % 30) + 1
                Text("• عيد ميلاد ${npc.name}: يوم $d / شهر $m", style = MaterialTheme.typography.bodyMedium, color = SandstoneCream)
            }
        }
    }
}

@Composable
private fun RelationsModalBody(
    state: GameUiState,
    onTalkNpc: (String) -> Unit,
    onAddChild: (String) -> Unit
) {
    var childName by remember { mutableStateOf("ملك") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        // Family Status Banner
        Surface(color = Color(0xFF1A2936), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, if (state.player.isMarried) TerracottaAccent else HudGlassBorder)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(if (state.player.isMarried) Icons.Rounded.Favorite else Icons.Rounded.Home, contentDescription = "الأسرة", tint = BrassGold)
                    Column {
                        Text(
                            text = if (state.player.isMarried) {
                                val partner = state.npcs.firstOrNull { it.id == state.player.partnerNpcId }?.name ?: "شريكتك"
                                "متزوج من $partner • الأبناء: ${state.player.childrenNames.joinToString("، ")}"
                            } else "الحالة الاجتماعية: أعزب (ارفع المودة مع نادية أو سلمى أو منى للزواج)",
                            style = MaterialTheme.typography.titleMedium, color = SandstoneCream
                        )
                    }
                }
                if (state.player.isMarried) {
                    Button(
                        onClick = { onAddChild(childName) },
                        colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NileNavy),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = "إضافة طفل", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مولود جديد")
                    }
                }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            items(state.npcs) { npc ->
                Surface(color = HudGlass, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, HudGlassBorder)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${npc.name} — ${npc.roleTitle} (${npc.age} سنة)", style = MaterialTheme.typography.titleMedium, color = BrassGold)
                            val tradeNote = if (npc.refusesTrade) " • يرفض التعامل" else ""
                            Text("طباع: ${npc.personality.arabicLabel} • صداقة: ${npc.friendship}% • ثقة: ${npc.trust}% • ذكريات: ${npc.memories.size}$tradeNote", style = MaterialTheme.typography.labelSmall, color = if (npc.refusesTrade) CrimsonAlert else SandstoneCream)
                        }
                        Button(
                            onClick = { onTalkNpc(npc.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldMosque, contentColor = SandstoneCream),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("تحدث")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JusticeModalBody(
    state: GameUiState,
    onCommitCrime: (CrimeType) -> Unit,
    onPayBail: () -> Unit
) {
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Left column: Status + Police Reports + CCTV Recordings
        Column(modifier = Modifier.weight(0.58f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                color = if (state.wantedStatus == WantedStatus.BEING_PURSUED) Color(0xFF4A1818) else HudGlass,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (state.wantedStatus == WantedStatus.CLEAR) EmeraldMosque else CrimsonAlert)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (state.wantedStatus == WantedStatus.CLEAR) Icons.Rounded.Security else Icons.Rounded.Warning,
                            contentDescription = "الحالة القانونية",
                            tint = if (state.wantedStatus == WantedStatus.CLEAR) EmeraldMosque else CrimsonAlert
                        )
                        Column {
                            Text("الحالة القانونية: ${state.wantedStatus.arabicLabel}", style = MaterialTheme.typography.titleMedium, color = SandstoneCream)
                            Text("السمعة الحالية: ${state.player.reputation} • مذكرات الضبط النشطة: ${state.activeWarrantCount}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFB8C4D4))
                        }
                    }
                    if (state.detention.isDetained) {
                        Button(
                            onClick = onPayBail,
                            enabled = state.player.cash >= state.detention.fineAmount,
                            colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NileNavy),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("كفالة ${state.detention.fineAmount}")
                        }
                    }
                }
            }

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    Text("البلاغات الرسمية (${state.policeReports.size})", style = MaterialTheme.typography.titleMedium, color = BrassGold)
                }
                if (state.policeReports.isEmpty()) {
                    item {
                        Text("سجلك نظيف تمامًا — لا توجد بلاغات أو أدلة ضدك.", style = MaterialTheme.typography.bodyMedium, color = EmeraldMosque)
                    }
                } else {
                    items(state.policeReports.reversed()) { rep ->
                        Surface(
                            color = HudGlass,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                when (rep.status) {
                                    ReportStatus.ACTIVE_WARRANT -> CrimsonAlert
                                    ReportStatus.RESOLVED -> EmeraldMosque
                                    else -> HudGlassBorder
                                }
                            )
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${rep.crimeType.arabicName} • ${rep.status.arabicLabel}", style = MaterialTheme.typography.labelLarge, color = BrassGold)
                                    Text(rep.timeLabel, style = MaterialTheme.typography.labelSmall, color = Color(0xFFB8C4D4))
                                }
                                Text("${rep.source.arabicLabel}: ${rep.summary}", style = MaterialTheme.typography.labelSmall, color = SandstoneCream)
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    Text("تسجيلات كاميرات المراقبة (${state.cctvRecordings.size})", style = MaterialTheme.typography.titleMedium, color = BrassGold)
                }
                if (state.cctvRecordings.isEmpty()) {
                    item {
                        Text("لا توجد تسجيلات كاميرات مرتبطة بمخالفات.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB8C4D4))
                    }
                } else {
                    items(state.cctvRecordings.reversed()) { rec ->
                        Surface(color = HudGlass, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, HudGlassBorder)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Videocam, contentDescription = "كاميرا مراقبة", tint = BrassGold, modifier = Modifier.size(18.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${rec.cameraLabel} — ${rec.crimeType.arabicName}", style = MaterialTheme.typography.labelLarge, color = SandstoneCream)
                                    val statusText = if (rec.reviewed) {
                                        if (rec.identifiedPlayer) "تم الفحص: وضوح عالٍ (${(rec.playerClarity * 100).toInt()}%) — صدرت مذكرة"
                                        else "تم الفحص: غير واضح (${(rec.playerClarity * 100).toInt()}%) — أُغلق"
                                    } else {
                                        "قيد المراجعة بعد ${rec.reviewCountdownSec.toInt()} ث • الوضوح ${(rec.playerClarity * 100).toInt()}%"
                                    }
                                    Text(statusText, style = MaterialTheme.typography.labelSmall, color = if (rec.identifiedPlayer) CrimsonAlert else Color(0xFFB8C4D4))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right column: Interactive world actions to test real LOS/FOV/CCTV/blind-spot mechanics
        Column(modifier = Modifier.weight(0.42f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("تجربة مواقف الشارع (حقيقية)", style = MaterialTheme.typography.titleMedium, color = BrassGold)
            Text(
                "النتيجة تتوقف على مكانك الفعلي فقط: أمام شرطي أو شاهد عيان أو كاميرا مراقبة أو في نقطة عمياء بلا أدلة.",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFB8C4D4)
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                items(
                    listOf(CrimeType.THEFT, CrimeType.FRAUD, CrimeType.VANDALISM, CrimeType.ASSAULT)
                ) { crime ->
                    Surface(
                        color = HudGlass,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, HudGlassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(crime.arabicName, style = MaterialTheme.typography.titleMedium, color = SandstoneCream)
                            Text("العقوبة عند الثبوت: ${crime.baseSentenceSec.toInt()} ث • كفالة ${crime.fineEgp} ج.م", style = MaterialTheme.typography.labelSmall, color = Color(0xFFB8C4D4))
                            Button(
                                onClick = { onCommitCrime(crime) },
                                enabled = !state.detention.isDetained,
                                colors = ButtonDefaults.buttonColors(containerColor = TerracottaAccent, contentColor = SandstoneCream),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_crime_${crime.name.lowercase()}")
                            ) {
                                Text("تنفيذ الفعل في موقعك الحالي")
                            }
                        }
                    }
                }
            }
            val refusing = state.npcs.filter { it.refusesTrade }
            if (refusing.isNotEmpty()) {
                Surface(color = Color(0xFF3A1F1F), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, CrimsonAlert)) {
                    Text(
                        "شخصيات ترفض التعامل: ${refusing.joinToString("، ") { it.name }} (اعتذر في الحوار لإعادة الثقة)",
                        style = MaterialTheme.typography.labelSmall,
                        color = SandstoneCream,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatMeter(label: String, value: Int, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = SandstoneCream)
            Text("$value%", style = MaterialTheme.typography.labelSmall, color = color)
        }
        LinearProgressIndicator(
            progress = { (value / 100f).coerceIn(0f, 1f) },
            color = color,
            trackColor = Color(0x33FFFFFF),
            modifier = Modifier.fillMaxWidth().height(6.dp)
        )
    }
}
