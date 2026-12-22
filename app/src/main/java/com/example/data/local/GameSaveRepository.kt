package com.example.data.local

import com.example.data.model.CalendarState
import com.example.data.model.CctvRecording
import com.example.data.model.CrimeType
import com.example.data.model.DetentionState
import com.example.data.model.EvidenceSource
import com.example.data.model.FurnitureType
import com.example.data.model.GameSettings
import com.example.data.model.GraphicsQuality
import com.example.data.model.MemoryEntry
import com.example.data.model.NpcEntity
import com.example.data.model.OutfitStyle
import com.example.data.model.PhoneMessage
import com.example.data.model.PlayerAppearance
import com.example.data.model.PlayerState
import com.example.data.model.PoliceReport
import com.example.data.model.PropertyInfo
import com.example.data.model.ReportStatus
import com.example.data.model.JobType
import com.example.data.model.WantedStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class SavedVehicleState(
    val id: String,
    val x: Float,
    val z: Float,
    val yaw: Float,
    val damageLevel: Float,
    val isPlayerOwned: Boolean
)

data class LoadedGameSnapshot(
    val player: PlayerState,
    val calendar: CalendarState,
    val ownedPropertyIds: Set<String>,
    val hiredWorkersMap: Map<String, Int>,
    val ownedFurniture: Set<FurnitureType>,
    val npcOverrides: Map<String, NpcStateEntity>,
    val messages: List<PhoneMessage>,
    val settings: GameSettings?,
    val policeReports: List<PoliceReport> = emptyList(),
    val cctvRecordings: List<CctvRecording> = emptyList(),
    val detention: DetentionState = DetentionState(),
    val wantedStatus: WantedStatus = WantedStatus.CLEAR,
    val vehicleStates: Map<String, SavedVehicleState> = emptyMap()
)

class GameSaveRepository(private val dao: GameSaveDao) {

    val hasSavedGame: Flow<Boolean> = dao.observeHasSave().map { it > 0 }

    suspend fun saveFullState(
        player: PlayerState,
        calendar: CalendarState,
        npcs: List<NpcEntity>,
        properties: List<PropertyInfo>,
        ownedFurniture: Set<FurnitureType>,
        messages: List<PhoneMessage>,
        settings: GameSettings,
        policeReports: List<PoliceReport> = emptyList(),
        cctvRecordings: List<CctvRecording> = emptyList(),
        detention: DetentionState = DetentionState(),
        wantedStatus: WantedStatus = WantedStatus.CLEAR,
        vehicleStatesCsv: String = ""
    ) {
        val ownedPropIds = properties.filter { it.isOwned }.joinToString(",") { it.id }
        val workersCsv = properties.filter { it.hiredWorkers > 0 }.joinToString(",") { "${it.id}:${it.hiredWorkers}" }
        val entity = SaveGameEntity(
            slotId = 1,
            playerName = player.appearance.name,
            outfitStyle = player.appearance.outfitStyle.name,
            topColorHex = player.appearance.topColorHex,
            pantsColorHex = player.appearance.pantsColorHex,
            skinToneHex = player.appearance.skinToneHex,
            hairColorHex = player.appearance.hairColorHex,
            hairStyleIndex = player.appearance.hairStyleIndex,
            shoeColorHex = player.appearance.shoeColorHex,
            capColorHex = player.appearance.capColorHex,
            accessory = player.appearance.accessory,
            hasCap = player.appearance.hasCap,
            hasEnteredName = player.appearance.hasEnteredName,
            age = player.appearance.age,
            x = player.x,
            y = player.y,
            z = player.z,
            yaw = player.yaw,
            isInsideHome = player.isInsideHome,
            isInsideCafe = player.isInsideCafe,
            cash = player.cash,
            reputation = player.reputation,
            fatigue = player.fatigue,
            currentVehicleId = player.currentVehicleId,
            ownedVehicleIdsCsv = player.ownedVehicleIds.joinToString(","),
            ownedClothingIdsCsv = player.ownedClothingIds.joinToString(","),
            activeJobType = player.activeJobType?.name,
            vehicleStateCsv = vehicleStatesCsv,
            ownedPropertyIdsCsv = ownedPropIds,
            hiredWorkersMapCsv = workersCsv,
            ownedFurnitureCsv = ownedFurniture.joinToString(",") { it.name },
            day = calendar.day,
            month = calendar.month,
            year = calendar.year,
            dayOfWeekIndex = calendar.dayOfWeekIndex,
            hour = calendar.hour,
            totalDaysElapsed = calendar.totalDaysElapsed,
            ramadanOverride = when (calendar.ramadanModeOverride) {
                true -> 1
                false -> 0
                null -> -1
            },
            partnerNpcId = player.partnerNpcId,
            isMarried = player.isMarried,
            childrenCsv = player.childrenNames.joinToString(","),
            wantedStatus = wantedStatus.name,
            isDetained = detention.isDetained,
            detentionReason = detention.reason,
            detentionCrimeType = detention.crimeType?.name,
            detentionEvidence = detention.evidenceSummary,
            detentionRemainingSec = detention.remainingSeconds,
            detentionTotalSec = detention.totalSeconds,
            detentionFine = detention.fineAmount,
            detentionReportId = detention.reportId
        )
        dao.savePlayer(entity)

        val npcEntities = npcs.map { npc ->
            val memStr = npc.memories.takeLast(12).joinToString("||") { m ->
                "${m.dayStamp}::${m.sentiment}::${m.text.replace("||", " ").replace("::", " ")}"
            }
            NpcStateEntity(
                npcId = npc.id,
                friendship = npc.friendship,
                trust = npc.trust,
                respect = npc.respect,
                affection = npc.affection,
                mood = npc.mood,
                knowsPlayerName = npc.knowsPlayerName,
                age = npc.age,
                refusesTrade = npc.refusesTrade,
                memoriesSerialized = memStr
            )
        }
        dao.saveNpcs(npcEntities)

        dao.clearReports()
        if (policeReports.isNotEmpty()) {
            dao.saveReports(
                policeReports.takeLast(60).map { r ->
                    PoliceReportEntity(
                        id = r.id,
                        crimeType = r.crimeType.name,
                        summary = r.summary,
                        reporterId = r.reporterId,
                        reporterName = r.reporterName,
                        targetNpcId = r.targetNpcId,
                        x = r.x,
                        z = r.z,
                        dayStamp = r.dayStamp,
                        timeLabel = r.timeLabel,
                        source = r.source.name,
                        identifiedPlayer = r.identifiedPlayer,
                        status = r.status.name
                    )
                }
            )
        }

        dao.clearRecordings()
        if (cctvRecordings.isNotEmpty()) {
            dao.saveRecordings(
                cctvRecordings.takeLast(40).map { rec ->
                    CctvRecordingEntity(
                        id = rec.id,
                        cameraId = rec.cameraId,
                        cameraLabel = rec.cameraLabel,
                        crimeType = rec.crimeType.name,
                        targetNpcId = rec.targetNpcId,
                        x = rec.x,
                        z = rec.z,
                        dayStamp = rec.dayStamp,
                        timeLabel = rec.timeLabel,
                        playerClarity = rec.playerClarity,
                        reviewCountdownSec = rec.reviewCountdownSec,
                        reviewed = rec.reviewed,
                        identifiedPlayer = rec.identifiedPlayer
                    )
                }
            )
        }

        val baseTime = System.currentTimeMillis()
        val msgEntities = messages.take(40).mapIndexed { index, m ->
            MessageEntity(
                id = m.id,
                senderId = m.senderId,
                senderName = m.senderName,
                text = m.text,
                timeLabel = m.timeLabel,
                isFromPlayer = m.isFromPlayer,
                isRead = m.isRead,
                actionHint = m.actionHint,
                timestampMs = baseTime - index * 100L
            )
        }
        dao.saveMessages(msgEntities)
        saveSettingsOnly(settings)
    }

    suspend fun saveSettingsOnly(settings: GameSettings) {
        dao.saveSettings(
            SettingsEntity(
                id = 1,
                graphicsQuality = settings.graphicsQuality.name,
                masterVolume = settings.masterVolume,
                vehicleVolume = settings.vehicleVolume,
                ambientVolume = settings.ambientVolume,
                cameraSensitivity = settings.cameraSensitivity,
                invertY = settings.invertY,
                muted = settings.muted
            )
        )
    }

    suspend fun loadSettings(): GameSettings? {
        val s = dao.loadSettings() ?: return null
        return GameSettings(
            graphicsQuality = runCatching { GraphicsQuality.valueOf(s.graphicsQuality) }.getOrDefault(GraphicsQuality.HIGH),
            masterVolume = s.masterVolume,
            vehicleVolume = s.vehicleVolume,
            ambientVolume = s.ambientVolume,
            cameraSensitivity = s.cameraSensitivity,
            invertY = s.invertY,
            muted = s.muted
        )
    }

    suspend fun loadSnapshot(): LoadedGameSnapshot? {
        val save = dao.loadSave() ?: return null
        val npcRows = dao.loadAllNpcs().associateBy { it.npcId }
        val reportRows = dao.loadReports().mapNotNull { r ->
            val crime = runCatching { CrimeType.valueOf(r.crimeType) }.getOrNull() ?: return@mapNotNull null
            val source = runCatching { EvidenceSource.valueOf(r.source) }.getOrDefault(EvidenceSource.CIVILIAN_WITNESS)
            val status = runCatching { ReportStatus.valueOf(r.status) }.getOrDefault(ReportStatus.PENDING_REVIEW)
            PoliceReport(
                id = r.id,
                crimeType = crime,
                summary = r.summary,
                reporterId = r.reporterId,
                reporterName = r.reporterName,
                targetNpcId = r.targetNpcId,
                x = r.x,
                z = r.z,
                dayStamp = r.dayStamp,
                timeLabel = r.timeLabel,
                source = source,
                identifiedPlayer = r.identifiedPlayer,
                status = status
            )
        }
        val recRows = dao.loadRecordings().mapNotNull { rec ->
            val crime = runCatching { CrimeType.valueOf(rec.crimeType) }.getOrNull() ?: return@mapNotNull null
            CctvRecording(
                id = rec.id,
                cameraId = rec.cameraId,
                cameraLabel = rec.cameraLabel,
                crimeType = crime,
                targetNpcId = rec.targetNpcId,
                x = rec.x,
                z = rec.z,
                dayStamp = rec.dayStamp,
                timeLabel = rec.timeLabel,
                playerClarity = rec.playerClarity,
                reviewCountdownSec = rec.reviewCountdownSec,
                reviewed = rec.reviewed,
                identifiedPlayer = rec.identifiedPlayer
            )
        }
        val msgRows = dao.loadMessages().map {
            PhoneMessage(
                id = it.id,
                senderId = it.senderId,
                senderName = it.senderName,
                text = it.text,
                timeLabel = it.timeLabel,
                isFromPlayer = it.isFromPlayer,
                isRead = it.isRead,
                actionHint = it.actionHint
            )
        }
        val settings = loadSettings()
        val outfit = runCatching { OutfitStyle.valueOf(save.outfitStyle) }.getOrDefault(OutfitStyle.MECHANIC)
        val ownedVehicles = save.ownedVehicleIdsCsv.split(",").filter { it.isNotBlank() }.toSet().ifEmpty { setOf("veh_tuktuk_1") }
        val ownedClothes = save.ownedClothingIdsCsv.split(",").filter { it.isNotBlank() }.toSet()
            .ifEmpty { setOf("outfit_starter_overalls", "outfit_casual_tee") }
        val activeJob = save.activeJobType?.let { runCatching { JobType.valueOf(it) }.getOrNull() }
        val parsedVehStates = parseVehicleStates(save.vehicleStateCsv)
        val ownedProps = save.ownedPropertyIdsCsv.split(",").filter { it.isNotBlank() }.toSet()
        val workers = save.hiredWorkersMapCsv.split(",").filter { it.contains(":") }.associate {
            val parts = it.split(":")
            parts[0] to (parts.getOrNull(1)?.toIntOrNull() ?: 0)
        }
        val furniture = save.ownedFurnitureCsv.split(",").mapNotNull {
            runCatching { FurnitureType.valueOf(it) }.getOrNull()
        }.toSet().ifEmpty { setOf(FurnitureType.ORIENTAL_RUG) }
        val children = save.childrenCsv.split(",").filter { it.isNotBlank() }

        val wanted = runCatching { WantedStatus.valueOf(save.wantedStatus) }.getOrDefault(WantedStatus.CLEAR)
        val detention = if (save.isDetained && save.detentionRemainingSec > 0f) {
            DetentionState(
                isDetained = true,
                reason = save.detentionReason,
                crimeType = save.detentionCrimeType?.let { runCatching { CrimeType.valueOf(it) }.getOrNull() },
                evidenceSummary = save.detentionEvidence,
                remainingSeconds = save.detentionRemainingSec,
                totalSeconds = save.detentionTotalSec,
                fineAmount = save.detentionFine,
                reportId = save.detentionReportId
            )
        } else DetentionState()

        val player = PlayerState(
            x = save.x,
            y = save.y,
            z = save.z,
            yaw = save.yaw,
            isInsideHome = save.isInsideHome,
            isInsideCafe = save.isInsideCafe,
            cash = save.cash,
            reputation = save.reputation,
            fatigue = save.fatigue,
            currentVehicleId = save.currentVehicleId,
            ownedVehicleIds = ownedVehicles,
            ownedClothingIds = ownedClothes,
            activeJobType = activeJob,
            appearance = PlayerAppearance(
                name = save.playerName,
                outfitStyle = outfit,
                topColorHex = save.topColorHex,
                pantsColorHex = save.pantsColorHex,
                skinToneHex = save.skinToneHex,
                hairColorHex = save.hairColorHex,
                hairStyleIndex = save.hairStyleIndex,
                shoeColorHex = save.shoeColorHex,
                capColorHex = save.capColorHex,
                accessory = save.accessory,
                hasCap = save.hasCap,
                hasEnteredName = save.hasEnteredName,
                age = save.age
            ),
            partnerNpcId = save.partnerNpcId,
            isMarried = save.isMarried,
            childrenNames = children
        )
        val calendar = CalendarState(
            day = save.day,
            month = save.month,
            year = save.year,
            dayOfWeekIndex = save.dayOfWeekIndex,
            hour = save.hour,
            totalDaysElapsed = save.totalDaysElapsed,
            ramadanModeOverride = when (save.ramadanOverride) {
                1 -> true
                0 -> false
                else -> null
            }
        )
        return LoadedGameSnapshot(
            player = player,
            calendar = calendar,
            ownedPropertyIds = ownedProps,
            hiredWorkersMap = workers,
            ownedFurniture = furniture,
            npcOverrides = npcRows,
            messages = msgRows,
            settings = settings,
            policeReports = reportRows,
            cctvRecordings = recRows,
            detention = detention,
            wantedStatus = wanted,
            vehicleStates = parsedVehStates
        )
    }

    suspend fun clearAllProgress() {
        dao.clearPlayerSave()
        dao.clearNpcs()
        dao.clearMessages()
        dao.clearReports()
        dao.clearRecordings()
    }

    companion object {
        fun parseMemories(serialized: String): List<MemoryEntry> {
            if (serialized.isBlank()) return emptyList()
            return serialized.split("||").mapNotNull { chunk ->
                val parts = chunk.split("::")
                if (parts.size < 3) null
                else MemoryEntry(
                    dayStamp = parts[0].toIntOrNull() ?: 1,
                    sentiment = parts[1].toIntOrNull() ?: 0,
                    text = parts.subList(2, parts.size).joinToString("::")
                )
            }
        }

        fun serializeVehicleStates(vehicles: List<com.example.data.model.VehicleEntity>): String =
            vehicles.filter { !it.isAiTraffic }.joinToString("||") { v ->
                "${v.id}::${v.x}::${v.z}::${v.yaw}::${v.damageLevel}::${if (v.isPlayerOwned) 1 else 0}"
            }

        fun parseVehicleStates(csv: String): Map<String, SavedVehicleState> {
            if (csv.isBlank()) return emptyMap()
            return csv.split("||").mapNotNull { chunk ->
                val p = chunk.split("::")
                if (p.size < 6) null
                else {
                    val x = p[1].toFloatOrNull() ?: return@mapNotNull null
                    val z = p[2].toFloatOrNull() ?: return@mapNotNull null
                    val yaw = p[3].toFloatOrNull() ?: return@mapNotNull null
                    val dmg = p[4].toFloatOrNull() ?: 0f
                    SavedVehicleState(p[0], x, z, yaw, dmg, p[5] == "1")
                }
            }.associateBy { it.id }
        }
    }
}
