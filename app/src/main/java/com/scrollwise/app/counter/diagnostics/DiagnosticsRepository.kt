package com.scrollwise.app.counter.diagnostics

import com.scrollwise.app.core.utils.WallClock
import com.scrollwise.app.counter.tracker.TrackerEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/** One diagnostics line. Contains only hashes and flags, never raw screen text. */
data class DiagnosticEntry(
    val timestampMs: Long,
    val packageName: String,
    val detector: String,
    val detectorVersion: Int = 0,
    val inShortForm: Boolean,
    val keyHash: String?,
    val suppressed: Boolean,
    val isAd: Boolean,
    val classification: String,
    val dwellMs: Long,
    val counted: Boolean,
    val reason: String,
    val repeats: Int = 1
)

data class DetectorStatus(
    val detectorId: String,
    val version: Int,
    val lastSuccessWallMs: Long?,
    val failureCount: Int,
    val lastFailureWallMs: Long? = null
)

/** Overall evaluation health: whether the LAST pass succeeded, plus the cumulative failure count. */
data class HealthSnapshot(
    val lastPassOk: Boolean?,
    val totalFailures: Int,
    val lastFailureWallMs: Long?
)

@Singleton
class DiagnosticsRepository @Inject constructor(private val wall: WallClock) {

    private val _entries = MutableStateFlow<List<DiagnosticEntry>>(emptyList())
    val entries: StateFlow<List<DiagnosticEntry>> = _entries.asStateFlow()

    private val _status = MutableStateFlow<Map<String, DetectorStatus>>(emptyMap())
    val detectorStatus: StateFlow<Map<String, DetectorStatus>> = _status.asStateFlow()

    private val _health = MutableStateFlow(HealthSnapshot(null, 0, null))
    val health: StateFlow<HealthSnapshot> = _health.asStateFlow()

    private val _serviceConnected = MutableStateFlow(false)
    val serviceConnected: StateFlow<Boolean> = _serviceConnected.asStateFlow()

    /** Called once per completed evaluation: ok=true clears the CURRENT error state, ok=false adds a failure. */
    fun recordPass(ok: Boolean) {
        _health.update {
            if (ok) it.copy(lastPassOk = true)
            else it.copy(lastPassOk = false, totalFailures = it.totalFailures + 1, lastFailureWallMs = wall.nowMs())
        }
    }

    fun setServiceConnected(connected: Boolean) {
        _serviceConnected.value = connected
    }

    /** Newest first. Consecutive identical evaluations are collapsed into one line with a repeat count. */
    fun add(entry: DiagnosticEntry) {
        _entries.update { list ->
            val head = list.firstOrNull()
            if (head != null && sameShape(head, entry)) {
                listOf(entry.copy(repeats = head.repeats + 1)) + list.drop(1)
            } else {
                (listOf(entry) + list).take(MAX_ENTRIES)
            }
        }
    }

    fun onTrackerEvent(e: TrackerEvent) {
        add(
            DiagnosticEntry(
                timestampMs = wall.nowMs(),
                packageName = e.packageName,
                detector = "tracker",
                inShortForm = true,
                keyHash = e.keyHash,
                suppressed = false,
                isAd = false,
                classification = e.kind.name,
                dwellMs = e.dwellMs,
                counted = e.kind != TrackerEvent.Kind.DISCARDED,
                reason = e.reason
            )
        )
    }

    fun markDetectorSuccess(id: String, version: Int) {
        _status.update { m ->
            val old = m[id]
            m + (id to DetectorStatus(id, version, wall.nowMs(), old?.failureCount ?: 0, old?.lastFailureWallMs))
        }
    }

    fun markDetectorFailure(id: String, version: Int) {
        _status.update { m ->
            val old = m[id]
            m + (id to DetectorStatus(id, version, old?.lastSuccessWallMs, (old?.failureCount ?: 0) + 1, wall.nowMs()))
        }
    }

    fun clear() {
        _entries.value = emptyList()
        _status.value = emptyMap()
        _health.value = HealthSnapshot(null, 0, null)
    }

    /** Redacted export for sharing with the developer. */
    fun exportText(): String = buildString {
        appendLine("Scrollwise diagnostics (hashes only)")
        _health.value.let {
            appendLine("health lastPassOk=${it.lastPassOk} totalFailures=${it.totalFailures} lastFailure=${it.lastFailureWallMs}")
        }
        _status.value.values.forEach {
            appendLine("detector=${it.detectorId} v${it.version} lastOk=${it.lastSuccessWallMs} failures=${it.failureCount} lastFail=${it.lastFailureWallMs}")
        }
        _entries.value.asReversed().forEach {
            appendLine(
                "t=${it.timestampMs} pkg=${it.packageName} det=${it.detector}/v${it.detectorVersion} short=${it.inShortForm} " +
                    "key=${it.keyHash} supp=${it.suppressed} ad=${it.isAd} cls=${it.classification} " +
                    "dwell=${it.dwellMs} counted=${it.counted} reason=${it.reason} x${it.repeats}"
            )
        }
    }

    private fun sameShape(a: DiagnosticEntry, b: DiagnosticEntry): Boolean =
        a.packageName == b.packageName && a.detector == b.detector && a.detectorVersion == b.detectorVersion && a.inShortForm == b.inShortForm &&
            a.keyHash == b.keyHash && a.suppressed == b.suppressed && a.isAd == b.isAd &&
            a.classification == b.classification && a.counted == b.counted && a.reason == b.reason

    private companion object {
        const val MAX_ENTRIES = 300
    }
}
