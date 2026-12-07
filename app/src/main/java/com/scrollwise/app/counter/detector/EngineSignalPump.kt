package com.scrollwise.app.counter.detector

import com.scrollwise.app.core.utils.MonotonicClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

sealed interface EngineSignal {
    /** "Look at this package now." Bursts are coalesced to the latest package. */
    data class Evaluate(val packageName: String) : EngineSignal

    /** "Finalize the active reel." Never coalesced, never dropped, never delayed by rate limiting. */
    data class Flush(val reason: String) : EngineSignal
}

/**
 * The single ordered coroutine behind a [DetectionEngine]. Evaluations AND flushes run here, one at a
 * time, so a flush can never interleave with (or execute after) a newer evaluation that was queued
 * behind it:
 *
 *  - the channel is UNLIMITED, so a [EngineSignal.Flush] can never be lost to conflation;
 *  - [EngineSignal.Evaluate] signals are coalesced to the latest package before running;
 *  - queued flushes run BEFORE the pending evaluation (an evaluation only reads the current window, so
 *    running it after the flush is always correct);
 *  - evaluations are rate limited ([minIntervalMs] between starts), but a flush that arrives while the
 *    loop is waiting is processed immediately, so exit timing is not skewed by up to a rate-limit period.
 */
class EngineSignalPump(
    private val scope: CoroutineScope,
    private val clock: MonotonicClock,
    private val minIntervalMs: Long,
    private val onEvaluate: suspend (String) -> Unit,
    private val onFlush: suspend (String) -> Unit,
    private val onError: (Throwable) -> Unit = {}
) {
    private val signals = Channel<EngineSignal>(Channel.UNLIMITED)
    private var job: Job? = null
    private var nextEvalAtMs = 0L // only touched by the loop coroutine

    fun start() {
        job?.cancel()
        job = scope.launch { run() }
    }

    fun stop() {
        job?.cancel()
        signals.close()
    }

    suspend fun awaitStopped() {
        job?.join()
    }

    fun offerEvaluate(packageName: String) {
        signals.trySend(EngineSignal.Evaluate(packageName))
    }

    fun offerFlush(reason: String) {
        signals.trySend(EngineSignal.Flush(reason))
    }

    private suspend fun run() {
        var pendingPkg: String? = null
        while (true) {
            val pkg = pendingPkg
            if (pkg == null) {
                val received = signals.receiveCatching()
                if (received.isClosed) return
                when (val s = received.getOrNull()) {
                    is EngineSignal.Flush -> guarded { onFlush(s.reason) }
                    is EngineSignal.Evaluate -> pendingPkg = s.packageName
                    null -> Unit
                }
                continue
            }

            val remaining = nextEvalAtMs - clock.elapsedMs()
            if (remaining > 0) {
                // Rate-limit window still open: keep listening so a Flush is never held back.
                val received = withTimeoutOrNull(remaining) { signals.receiveCatching() } ?: continue
                if (received.isClosed) return
                when (val s = received.getOrNull()) {
                    is EngineSignal.Flush -> guarded { onFlush(s.reason) }
                    is EngineSignal.Evaluate -> pendingPkg = s.packageName
                    null -> Unit
                }
                continue
            }

            // Window open: drain what is already queued (flushes run, evaluations coalesce), then evaluate.
            var latest: String = pkg
            while (true) {
                val queued = signals.tryReceive()
                if (queued.isClosed) return
                when (val s = queued.getOrNull() ?: break) {
                    is EngineSignal.Flush -> guarded { onFlush(s.reason) }
                    is EngineSignal.Evaluate -> latest = s.packageName
                }
            }
            pendingPkg = null
            nextEvalAtMs = clock.elapsedMs() + minIntervalMs
            guarded { onEvaluate(latest) }
        }
    }

    private suspend fun guarded(block: suspend () -> Unit) {
        try {
            block()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            onError(t)
        }
    }
}
