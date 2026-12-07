package com.scrollwise.app.core.accessibility

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** A running detection loop as seen by the lifecycle coordinator. */
interface EngineHandle {
    fun start()
    fun stop()
    fun offer(packageName: String)

    /** Queue an ordered, never-dropped "finalize the active reel" signal behind earlier signals. */
    fun offerFlush(reason: String)

    /** Returns once the loop has fully finished (no evaluation can still be in flight). */
    suspend fun awaitStopped()
}

/** The ACTION_SCREEN_OFF receiver registration, abstracted so the guard logic is testable. */
interface ReceiverHandle {
    fun register()
    fun unregister()
}

/**
 * Serializes the accessibility service's connect/disconnect lifecycle.
 *
 * Startup is strictly sequential and generation-guarded:
 *
 *   stop old engine -> invalidate previous connection (generation++) -> wait for the old loop to finish
 *   -> flush tracker + reset detectors -> verify this connection is still current -> start ONE engine
 *
 * Every connect/shutdown cancels the previous lifecycle job, so a stale startup coroutine can neither
 * clear a newer connection's session (its flush is cancelled or serialized before the newer flush) nor
 * start an engine after unbind/destroy (the generation check fails). The screen-off receiver is guarded
 * by a flag so it is registered at most once per active connection and always unregistered on shutdown.
 *
 * Used only on the service's main thread callbacks; [lock] protects the fields that the startup
 * coroutine also touches.
 */
class ServiceLifecycleCoordinator(
    private val scope: CoroutineScope,
    private val resetState: suspend (reason: String) -> Unit,
    private val createEngine: () -> EngineHandle,
    private val receiver: ReceiverHandle,
    private val onConnectionChanged: (Boolean) -> Unit = {}
) {
    private val lock = Any()
    private var generation = 0L
    private var lifecycleJob: Job? = null
    private var receiverRegistered = false

    @Volatile
    private var engine: EngineHandle? = null

    fun onConnected() {
        synchronized(lock) {
            val gen = ++generation
            lifecycleJob?.cancel()
            val previous = engine
            engine = null
            previous?.stop()
            registerReceiverLocked()
            onConnectionChanged(false)
            lifecycleJob = scope.launch {
                previous?.awaitStopped()
                resetState("service-connected")
                synchronized(lock) {
                    if (generation != gen) return@launch
                    val fresh = createEngine()
                    engine = fresh
                    fresh.start()
                    onConnectionChanged(true)
                }
            }
        }
    }

    fun shutdown(reason: String) {
        synchronized(lock) {
            generation++
            lifecycleJob?.cancel()
            val previous = engine
            engine = null
            previous?.stop()
            unregisterReceiverLocked()
            onConnectionChanged(false)
            lifecycleJob = scope.launch {
                previous?.awaitStopped()
                resetState(reason)
            }
        }
    }

    /** Forwards a package signal to the current engine, if any (dropped before the engine is started). */
    fun offer(packageName: String) {
        engine?.offer(packageName)
    }

    /**
     * Event-driven flush (screen off, app switch). It travels through the SAME ordered queue as package
     * evaluations, so it can never run after a newer evaluation that was queued behind it. With no
     * running engine there is no tracking by this connection to flush (startup/shutdown flush it).
     */
    fun flush(reason: String) {
        engine?.offerFlush(reason)
    }

    private fun registerReceiverLocked() {
        if (receiverRegistered) return
        receiver.register()
        receiverRegistered = true
    }

    private fun unregisterReceiverLocked() {
        if (!receiverRegistered) return
        receiverRegistered = false
        receiver.unregister()
    }
}
