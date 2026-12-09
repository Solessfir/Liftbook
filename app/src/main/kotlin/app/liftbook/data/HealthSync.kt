package app.liftbook.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.room3.withWriteTransaction
import app.liftbook.data.db.BodyWeightEntity
import app.liftbook.data.db.LiftbookDatabase
import app.liftbook.data.model.BodyWeightSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/** Optional Health Connect link: writes finished gym sessions, reads body weight. */
class HealthSync(
    private val context: Context,
    private val db: LiftbookDatabase,
    private val settings: SettingsStore,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val writeSessions = HealthPermission.getWritePermission(ExerciseSessionRecord::class)
    private val readWeight = HealthPermission.getReadPermission(WeightRecord::class)
    val permissions = setOf(writeSessions, readWeight)
    private val lock = Mutex()

    fun available(): Boolean = HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    /** Pushes sessions that ended since the last run and refreshes body weight; a no-op when switched off. */
    suspend fun sync() = lock.withLock {
        if (!settings.healthConnect.first() || !available()) return@withLock
        val client = HealthConnectClient.getOrCreate(context)
        // Permissions can be revoked in system settings at any time.
        val granted = runCatching { client.permissionController.getGrantedPermissions() }.getOrNull() ?: return@withLock
        if (writeSessions in granted) runCatching { pushSessions(client) }
        if (readWeight in granted) runCatching { pullWeights(client) }
    }

    private suspend fun pushSessions(client: HealthConnectClient) {
        val dao = db.sessionDao()
        val z = zone()
        for (session in dao.unsynced()) {
            val span = dao.setSpan(session.workoutId)
            val duration = sessionDuration(session, span.firstAt, span.lastAt)
            val end = session.endedAt
            if (duration == null || end == null) {
                // Bulk-logged after the fact: there is no real time to report.
                dao.markSynced(session.id, NotWritten)
                continue
            }
            val record = ExerciseSessionRecord(
                startTime = session.startedAt,
                startZoneOffset = z.rules.getOffset(session.startedAt),
                endTime = end,
                endZoneOffset = z.rules.getOffset(end),
                // A stable client id makes a retry update the same record instead of adding another.
                metadata = Metadata.manualEntry(clientRecordId = "liftbook-session-${session.id}"),
                exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
                title = "Liftbook",
            )
            val id = client.insertRecords(listOf(record)).recordIdsList.first()
            dao.markSynced(session.id, id)
        }
    }

    private suspend fun pullWeights(client: HealthConnectClient) {
        val z = zone()
        val from = LocalDate.now(z).minusDays(WeightDays)
        val latestPerDay = HashMap<LocalDate, Pair<java.time.Instant, Int>>()
        var page: String? = null
        do {
            val response = client.readRecords(
                ReadRecordsRequest(
                    WeightRecord::class,
                    TimeRangeFilter.after(from.atStartOfDay(z).toInstant()),
                    pageToken = page,
                ),
            )
            for (r in response.records) {
                val date = r.time.atZone(z).toLocalDate()
                val prev = latestPerDay[date]
                if (prev == null || r.time > prev.first) latestPerDay[date] = r.time to (r.weight.inKilograms * 1000).roundToInt()
            }
            page = response.pageToken
        } while (page != null)

        val dao = db.statsDao()
        db.withWriteTransaction {
            dao.deleteHealthWeights(from)
            // A weight typed into Liftbook wins over the one from Health Connect on the same day.
            val manual = dao.manualWeightDates(from).toHashSet()
            for ((date, entry) in latestPerDay) {
                if (date in manual) continue
                dao.insertBodyWeight(BodyWeightEntity(date = date, grams = entry.second, source = BodyWeightSource.HealthConnect))
            }
        }
    }

    private companion object {
        const val NotWritten = ""
        const val WeightDays = 365L
    }
}
