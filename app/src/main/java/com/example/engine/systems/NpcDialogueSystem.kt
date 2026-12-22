package com.example.engine.systems

import com.example.data.model.CalendarState
import com.example.data.model.DialogueOption
import com.example.data.model.DialogueSession
import com.example.data.model.MemoryEntry
import com.example.data.model.NpcActivity
import com.example.data.model.NpcEntity
import com.example.data.model.NpcPersonality
import com.example.data.model.PlayerState

data class DialogueResult(
    val updatedNpc: NpcEntity,
    val session: DialogueSession,
    val cashDelta: Int = 0,
    val fatigueDelta: Float = 0f,
    val repDelta: Int = 0,
    val toastMessage: String? = null,
    val worldAction: String? = null // "propose_marriage", "go_cafe", "give_job"
)

object NpcDialogueSystem {

    fun openGreeting(npc: NpcEntity, player: PlayerState, calendar: CalendarState): DialogueSession {
        val lastMem = npc.memories.lastOrNull()
        val ramadanPrefix = if (calendar.currentEvent.isRamadan) "رمضان كريم يا " else "أهلاً يا "
        val title = if (npc.knowsPlayerName || player.appearance.hasEnteredName) {
            player.appearance.name
        } else {
            when (npc.personality) {
                NpcPersonality.GRUMPY -> "باشا"
                NpcPersonality.RESERVED -> "أستاذ"
                else -> "معلم"
            }
        }

        val greeting = when {
            npc.refusesTrade ->
                "أنا لسه زعلان من اللي حصل يا $title ومش هتعامل معاك تجاريًا دلوقتي! لو عايز نرجع زي الأول اعتذر بجد."
            lastMem != null && npc.id == "npc_sayed" && lastMem.text.contains("قهوة") ->
                "يا ميت أهلاً وسهلاً يا $title! لسه فاكر قهوتك المضبوطة من المرة اللي فاتت.. أنزللك واحدة زيها؟"
            lastMem != null && lastMem.sentiment > 0 ->
                "${ramadanPrefix}$title! مبسوط إني شفتك تاني.. ${lastMem.text.take(40)}."
            lastMem != null && lastMem.sentiment < 0 ->
                "آه.. إزيك يا $title. لسه متضايق شوية من الكلام اللي فات، بس خير."
            npc.id == "npc_sayed" ->
                "${ramadanPrefix}$title! نورت قهوة البركة.. تفضل ادخل واقعد، تشرب شاي بالنعناع ولا قهوة؟"
            npc.id == "npc_youssef" ->
                "فينك يا ${player.appearance.name}! وحشتني يا صاحبي، عامل إيه في الشغل والدنيا؟"
            npc.id == "npc_hassan" ->
                "خير يا $title، عندك عربية ولا توك توك فيه مشكلة؟ أنا مش فاضي للكلام الكتير."
            npc.id == "npc_nadia" ->
                "${ramadanPrefix}$title.. لو حابب تشوف أفكار ديكور لبيتك أو نتكلم شوية، أهلاً بيك."
            npc.id == "npc_gamal" ->
                "السلام عليكم ورحمة الله يا $title. ${if (calendar.currentEvent.isRamadan) "تقبل الله صيامك وقيامك." else "ربنا يبارك في يومك."}"
            npc.id == "npc_giza_guide" ->
                "نورت أهرامات الجيزة يا $title! لو حابب تعرف تاريخ خوفو وخفرع ومنقرع وأبو الهول أو تشتغل نقل سياحي أنا هنا."
            npc.id == "npc_tanta_merchant" ->
                "أهلاً بيك في طنطا والغربية يا $title! الطريق الزراعي سهل ورايق، تحب نعمل صفقة بضائع؟"
            else ->
                "${ramadanPrefix}$title! أنا ${npc.name} (${npc.roleTitle}). محتاج مساعدة في حاجة؟"
        }

        return DialogueSession(
            npcId = npc.id,
            npcMessage = greeting,
            quickReplies = buildQuickReplies(npc, player)
        )
    }

    private fun buildQuickReplies(npc: NpcEntity, player: PlayerState): List<DialogueOption> {
        if (npc.refusesTrade) {
            return listOf(
                DialogueOption("apologize", "أنا آسف بجد، حقك عليا ومش هتتكرر تاني"),
                DialogueOption("ask_advice", "ممكن نتفاهم بهدوء؟")
            )
        }
        val list = mutableListOf(
            DialogueOption("ask_name", if (npc.knowsPlayerName) "إيه الأخبار النهارده؟" else "أنا اسمي ${player.appearance.name}، تشرفت بيك")
        )
        when (npc.id) {
            "npc_sayed" -> {
                list += DialogueOption("order_coffee", "هاتلي قهوة مضبوطة (25 ج.م)")
                list += DialogueOption("order_tea", "شاي بالنعناع يا عم سيد (15 ج.م)")
            }
            "npc_hassan" -> list += DialogueOption("ask_job", "عندك شغل في الورشة؟")
            "npc_youssef" -> list += DialogueOption("hangout_cafe", "يلا نقعد على القهوة يا صاحبي")
            else -> list += DialogueOption("ask_advice", "إيه رأيك في أحوال المنطقة؟")
        }
        list += DialogueOption("compliment", "كلامك محترم أوي، ربنا يكرمك")
        if (npc.canMarry && !player.isMarried && npc.affection >= 45) {
            list += DialogueOption("propose", "عايز أخطبك ونكوّن أسرة محترمة")
        }
        if (npc.personality != NpcPersonality.CALM) {
            list += DialogueOption("tease", "إنت بتتأخر ليه دايماً؟")
        }
        return list.take(5)
    }

    fun handleOption(
        npc: NpcEntity,
        optionId: String,
        player: PlayerState,
        calendar: CalendarState
    ): DialogueResult {
        val day = calendar.totalDaysElapsed
        return when (optionId) {
            "apologize" -> {
                val updated = npc.copy(
                    trust = (npc.trust + 12).coerceAtMost(100),
                    respect = (npc.respect + 8).coerceAtMost(100),
                    friendship = (npc.friendship + 6).coerceAtMost(100),
                    refusesTrade = false,
                    mood = "هادي نسبيًا",
                    memories = addMemory(npc, MemoryEntry(day, "اعتذر اللاعب ووعد بعدم تكرار الخطأ", 1)),
                    lastGreetingBubble = "المسامح كريم يا ابني",
                    bubbleTimer = 4f
                )
                DialogueResult(
                    updated,
                    DialogueSession(
                        npc.id,
                        "المسامح كريم يا ${player.appearance.name}. عشان خاطرك هنرجع نتعامل سوا، بس خلي بالك على سمعتك وتصرفاتك.",
                        "أنا آسف بجد، حقك عليا",
                        buildQuickReplies(updated, player)
                    ),
                    repDelta = 2,
                    toastMessage = "${npc.name} قبل اعتذارك وعادت الثقة للتعامل"
                )
            }
            "ask_name" -> {
                val updated = npc.copy(
                    knowsPlayerName = true,
                    friendship = (npc.friendship + 5).coerceAtMost(100),
                    trust = (npc.trust + 4).coerceAtMost(100),
                    memories = addMemory(npc, MemoryEntry(day, "تعرّف على اسم اللاعب (${player.appearance.name})", 1)),
                    lastGreetingBubble = "تشرفنا يا ${player.appearance.name}!",
                    bubbleTimer = 4f
                )
                DialogueResult(
                    updated,
                    DialogueSession(
                        npc.id,
                        "أهلاً بيك يا ${player.appearance.name}! اسم جميل والله، خلاص افتكرتك يا غالي.",
                        "أنا اسمي ${player.appearance.name}",
                        buildQuickReplies(updated, player)
                    )
                )
            }
            "order_coffee" -> {
                if (npc.refusesTrade) {
                    return DialogueResult(
                        npc,
                        DialogueSession(
                            npc.id,
                            "مش هقدر أخدمك أو أتعامل معاك قبل ما تعتذر على اللي حصل.",
                            "هاتلي قهوة مضبوطة",
                            buildQuickReplies(npc, player)
                        ),
                        toastMessage = "${npc.name} يرفض البيع حتى تعتذر"
                    )
                }
                if (player.cash < 25) {
                    DialogueResult(
                        npc,
                        DialogueSession(
                            npc.id,
                            "يا ابني جيبك فاضي، مفيش مشكلة خليها المرة الجاية أو خلص مشوار شغل الأول!",
                            "هاتلي قهوة مضبوطة",
                            buildQuickReplies(npc, player)
                        ),
                        toastMessage = "تحتاج 25 ج.م لطلب القهوة"
                    )
                } else {
                    val updated = npc.copy(
                        knowsPlayerName = true,
                        friendship = (npc.friendship + 8).coerceAtMost(100),
                        trust = (npc.trust + 6).coerceAtMost(100),
                        mood = "مبسوط",
                        memories = addMemory(npc, MemoryEntry(day, "طلب قهوة مضبوطة وقعد على القهوة", 2)),
                        lastGreetingBubble = "أحلى قهوة مضبوطة!",
                        bubbleTimer = 4.5f
                    )
                    DialogueResult(
                        updated,
                        DialogueSession(
                            npc.id,
                            "من عينيا! أحلى قهوة مضبوطة بوش تقيل، خد نفسك وارتاح شوية يا ${player.appearance.name}.",
                            "هاتلي قهوة مضبوطة (25 ج.م)",
                            buildQuickReplies(updated, player)
                        ),
                        cashDelta = -25,
                        fatigueDelta = -18f,
                        repDelta = 1,
                        toastMessage = "شربت قهوة مضبوطة (-25 ج.م، -إرهاق)"
                    )
                }
            }
            "order_tea" -> {
                if (npc.refusesTrade) {
                    return DialogueResult(
                        npc,
                        DialogueSession(
                            npc.id,
                            "لما تعتذر وتصلّح غلطتك الأول هعملك الشاي.",
                            "شاي بالنعناع",
                            buildQuickReplies(npc, player)
                        ),
                        toastMessage = "${npc.name} يرفض التعامل حتى تعتذر"
                    )
                }
                if (player.cash < 15) {
                    DialogueResult(
                        npc,
                        DialogueSession(npc.id, "معكش 15 جنيه دلوقتي يا غالي، لما تظبط أمورك تعالى اشربها.", null, buildQuickReplies(npc, player))
                    )
                } else {
                    val updated = npc.copy(
                        friendship = (npc.friendship + 6).coerceAtMost(100),
                        memories = addMemory(npc, MemoryEntry(day, "شرب شاي بالنعناع في القهوة", 1))
                    )
                    DialogueResult(
                        updated,
                        DialogueSession(
                            npc.id,
                            "شاي بالنعناع طازة لعيونك! ربنا يروق بالك دايماً.",
                            "شاي بالنعناع (15 ج.م)",
                            buildQuickReplies(updated, player)
                        ),
                        cashDelta = -15,
                        fatigueDelta = -12f,
                        toastMessage = "شربت شاي بالنعناع (-15 ج.م)"
                    )
                }
            }
            "hangout_cafe" -> {
                val updated = npc.copy(
                    friendship = (npc.friendship + 10).coerceAtMost(100),
                    trust = (npc.trust + 5).coerceAtMost(100),
                    targetX = -16f,
                    targetZ = 48.2f,
                    activity = NpcActivity.SITTING_CAFE,
                    memories = addMemory(npc, MemoryEntry(day, "اتفقنا نقعد سوا على قهوة البركة", 2)),
                    lastGreetingBubble = "يلا بينا على القهوة!",
                    bubbleTimer = 5f
                )
                DialogueResult(
                    updated,
                    DialogueSession(
                        npc.id,
                        "يا سلام ده إنت جيت في وقتك! يلا أنا رايح على قهوة البركة دلوقتي، حصلني!",
                        "يلا نقعد على القهوة يا صاحبي",
                        buildQuickReplies(updated, player)
                    ),
                    worldAction = "go_cafe",
                    toastMessage = "يوسف متجه إلى قهوة البركة معك"
                )
            }
            "ask_job" -> {
                val updated = npc.copy(
                    respect = (npc.respect + 6).coerceAtMost(100),
                    memories = addMemory(npc, MemoryEntry(day, "سأل عن شغل في الورشة", 1))
                )
                DialogueResult(
                    updated,
                    DialogueSession(
                        npc.id,
                        "لو إيدك خفيفة في الشغل افتح قائمة الوظائف واختار (مساعد في الورشة) وهظبطلك يومية محترمة.",
                        "عندك شغل في الورشة؟",
                        buildQuickReplies(updated, player)
                    ),
                    worldAction = "give_job"
                )
            }
            "compliment" -> {
                val boost = if (npc.personality == NpcPersonality.GRUMPY) 5 else 10
                val affBoost = if (npc.canMarry) 12 else 0
                val updated = npc.copy(
                    friendship = (npc.friendship + boost).coerceAtMost(100),
                    trust = (npc.trust + 5).coerceAtMost(100),
                    respect = (npc.respect + 7).coerceAtMost(100),
                    affection = (npc.affection + affBoost).coerceAtMost(100),
                    mood = "مبسوط",
                    memories = addMemory(npc, MemoryEntry(day, "قال كلام محترم وطيب", 2)),
                    lastGreetingBubble = "ربنا يبارك فيك يا ذوق!",
                    bubbleTimer = 4f
                )
                val msg = if (npc.canMarry) {
                    "تسلم أوي على ذوقك يا ${player.appearance.name}.. كلامك ده فرحني جداً."
                } else {
                    "الله يبارك فيك يا أصيل! الناس الحلوة لسه بخير في الشارع ده."
                }
                DialogueResult(
                    updated,
                    DialogueSession(npc.id, msg, "كلامك محترم أوي", buildQuickReplies(updated, player)),
                    repDelta = 1
                )
            }
            "tease" -> {
                val delta = if (npc.personality == NpcPersonality.GRUMPY) -10 else -4
                val updated = npc.copy(
                    friendship = (npc.friendship + delta).coerceAtLeast(0),
                    mood = if (delta < -6) "متضايق" else "مكشر",
                    memories = addMemory(npc, MemoryEntry(day, "حصل نقاش حاد خفيف", -1)),
                    lastGreetingBubble = "يا عم خف هزار شوية!",
                    bubbleTimer = 4f
                )
                DialogueResult(
                    updated,
                    DialogueSession(
                        npc.id,
                        if (npc.personality == NpcPersonality.GRUMPY) "اتكلم بأدب شوية أنا مش فاضي لهزارك!"
                        else "يا عم الدنيا زحمة والشغل كتير، خلي بالك من كلامك.",
                        "إنت بتتأخر ليه دايماً؟",
                        buildQuickReplies(updated, player)
                    )
                )
            }
            "propose" -> {
                val updated = npc.copy(
                    affection = 100,
                    trust = 100,
                    friendship = 100,
                    memories = addMemory(npc, MemoryEntry(day, "تمت الخطوبة والاتفاق على الزواج!", 2)),
                    lastGreetingBubble = "ألف مبروك لينا!",
                    bubbleTimer = 6f
                )
                DialogueResult(
                    updated,
                    DialogueSession(
                        npc.id,
                        "يا ${player.appearance.name}، إنت شخص محترم وطموح وأنا موافقة نبدأ حياتنا سوا وأهلي مرحبين بيك! ألف مبروك لينا!",
                        "عايز أخطبك ونكوّن أسرة محترمة",
                        buildQuickReplies(updated, player)
                    ),
                    repDelta = 10,
                    worldAction = "propose_marriage",
                    toastMessage = "ألف مبروك! تم الزواج وتكوين أسرة مع ${npc.name}"
                )
            }
            else -> {
                val updated = npc.copy(
                    friendship = (npc.friendship + 3).coerceAtMost(100),
                    memories = addMemory(npc, MemoryEntry(day, "دردشة سريعة عن أحوال الشارع", 1))
                )
                val info = when {
                    calendar.currentEvent.isRamadan -> "الشارع مولّع فوانيس السنة دي! بعد الفطار القهوة والأسواق بتبقى زي العسل."
                    calendar.isNight -> "الليل على الكورنيش هادي وجميل، خد بالك لو راجع متأخر علشان الإرهاق."
                    else -> "البلد ماشية كويس والحمد لله. لو معاك فلوس فكّر تشتري حصة في قهوة أو محل عشان الدخل اليومي."
                }
                DialogueResult(
                    updated,
                    DialogueSession(npc.id, info, "إيه رأيك في أحوال المنطقة؟", buildQuickReplies(updated, player))
                )
            }
        }
    }

    /** Offline smart Egyptian dialect free-text parser */
    fun handleFreeText(
        npc: NpcEntity,
        rawText: String,
        player: PlayerState,
        calendar: CalendarState
    ): DialogueResult {
        val text = rawText.trim()
        val lower = text.lowercase()
        val day = calendar.totalDaysElapsed

        return when {
            lower.contains("قهوة") || lower.contains("شاي") -> {
                if (npc.id == "npc_sayed") handleOption(npc, "order_coffee", player, calendar)
                else handleOption(npc, "hangout_cafe", player, calendar)
            }
            lower.contains("اسمي") || lower.contains("أهلا") || lower.contains("سلام") || lower.contains("ازيك") || lower.contains("إزيك") -> {
                val updated = npc.copy(
                    knowsPlayerName = true,
                    friendship = (npc.friendship + 4).coerceAtMost(100),
                    memories = addMemory(npc, MemoryEntry(day, "سلّم وقال: ${text.take(28)}", 1))
                )
                DialogueResult(
                    updated,
                    DialogueSession(
                        npc.id,
                        "أهلاً وسهلاً يا ${player.appearance.name}! الحمد لله تمام، إنت عامل إيه؟ (ملاحظة: رد محلي ذكي يعمل بدون إنترنت)",
                        text,
                        buildQuickReplies(updated, player)
                    )
                )
            }
            lower.contains("شغل") || lower.contains("وظيفة") || lower.contains("فلوس") ->
                handleOption(npc, "ask_job", player, calendar)
            lower.contains("بحبك") || lower.contains("زواج") || lower.contains("خطوبة") -> {
                if (npc.canMarry && !player.isMarried) {
                    if (npc.affection >= 45) handleOption(npc, "propose", player, calendar)
                    else {
                        val updated = npc.copy(
                            affection = (npc.affection + 15).coerceAtMost(100),
                            memories = addMemory(npc, MemoryEntry(day, "عبّر عن مشاعره باحترام", 2))
                        )
                        DialogueResult(
                            updated,
                            DialogueSession(
                                npc.id,
                                "كلامك لطيف أوي، خلينا نتعرف على بعض أكتر الأول وبعدين ربنا ييسرها!",
                                text,
                                buildQuickReplies(updated, player)
                            )
                        )
                    }
                } else {
                    DialogueResult(
                        npc,
                        DialogueSession(npc.id, "ربنا يكرمك يا صاحبي، دايماً غالي عليّا كأخ!", text, buildQuickReplies(npc, player))
                    )
                }
            }
            lower.contains("غبي") || lower.contains("زبالة") || lower.contains("وحش") ->
                handleOption(npc, "tease", player, calendar)
            lower.contains("شكرا") || lower.contains("شكراً") || lower.contains("حبيبي") || lower.contains("تسلم") ->
                handleOption(npc, "compliment", player, calendar)
            else -> {
                val updated = npc.copy(
                    friendship = (npc.friendship + 2).coerceAtMost(100),
                    memories = addMemory(npc, MemoryEntry(day, "قال: ${text.take(30)}", 0))
                )
                DialogueResult(
                    updated,
                    DialogueSession(
                        npc.id,
                        "سمعتك يا ${if (npc.knowsPlayerName) player.appearance.name else "صاحبي"}! موضوع مهم فعلاً.. أنا ${npc.roleTitle} وشايف إن الصبر والجدعنة هما أهم حاجة في الشارع.",
                        text,
                        buildQuickReplies(updated, player)
                    )
                )
            }
        }
    }

    private fun addMemory(npc: NpcEntity, entry: MemoryEntry): List<MemoryEntry> {
        return (npc.memories + entry).takeLast(12)
    }
}
