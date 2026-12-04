package com.frameout.core.quality

import android.os.SystemClock
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import android.graphics.Bitmap
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger

class DetectorTimeout(what: String = "detector") : Exception("$what timed out")

class DetectorCancelled : Exception("detector task was cancelled")

internal const val DETECTOR_TIMEOUT_MS = 12_000L

internal class ScanDeadline(val untilMs: Long, private val now: () -> Long = { SystemClock.elapsedRealtime() }) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<ScanDeadline> {
        fun after(budgetMs: Long, now: () -> Long = { SystemClock.elapsedRealtime() }): ScanDeadline = ScanDeadline(now() + budgetMs, now)
    }

    fun remainingMs(): Long = untilMs - now()

    fun expired(): Boolean = remainingMs() <= 0L
}

internal suspend fun scanBudgetLeft(): Long? = coroutineContext[ScanDeadline]?.remainingMs()

private class Held<T>(val value: T)

/**
 * Counts ML Kit tasks that are still running, including ones whose caller already timed out.
 * A bitmap handed to ML Kit must not be recycled while a task may still read it.
 */
internal object NativeInFlight {
    private val count = AtomicInteger()
    fun begin() { count.incrementAndGet() }
    fun end() { count.decrementAndGet() }
    fun busy(): Boolean = count.get() > 0
}

/** Recycles the bitmap only when no ML Kit task is running; otherwise leaves it to the GC. */
internal fun Bitmap.releaseWhenIdle() {
    if (!isRecycled && !NativeInFlight.busy()) recycle()
}

private val directExecutor = Executor { it.run() }

internal suspend fun <T> Task<T>.await(timeoutMs: Long = DETECTOR_TIMEOUT_MS): T {
    val left = scanBudgetLeft()
    if (left != null && left <= 0L) throw DetectorTimeout("scan budget")
    val limit = if (left == null) timeoutMs else minOf(timeoutMs, left)
    NativeInFlight.begin()
    addOnCompleteListener(directExecutor) { NativeInFlight.end() }
    return withContext(NonCancellable) {
        val held = withTimeoutOrNull(limit) {
            suspendCancellableCoroutine<Held<T>> { cont ->
                addOnSuccessListener { if (cont.isActive) cont.resume(Held(it)) }
                addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
                addOnCanceledListener { if (cont.isActive) cont.resumeWithException(DetectorCancelled()) }
            }
        }
        (held ?: throw DetectorTimeout()).value
    }
}
