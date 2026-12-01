package com.frameout.app.viewer

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val HISTORY_LIMIT = 60
private const val HISTORY_MERGE_MS = 500L
private const val KIND_MARKS = 1
private const val KIND_FILTER = 2
private const val KIND_STRENGTH = 3
private const val KIND_ADJUST = 4
private const val KIND_GEOMETRY = 5
private const val KIND_CROP = 6

internal class EditHistoryTracker(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<ViewerState>
) {
    var lastSnap: EditSnap? = null
    private var job: Job? = null
    private var lastKind = 0
    private var lastChangeAt = 0L

    fun start() {
        job?.cancel()
        lastSnap = state.value.snap()
        lastKind = 0
        lastChangeAt = 0L
        job = scope.launch {
            state.map { it.snap() }.distinctUntilChanged().collect { record(it) }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        lastSnap = null
    }

    private fun record(now: EditSnap) {
        val before = lastSnap ?: return
        if (now == before) return
        lastSnap = now
        val kind = historyKind(before, now)
        val at = SystemClock.uptimeMillis()
        val merge = kind != KIND_FILTER && kind == lastKind && at - lastChangeAt < HISTORY_MERGE_MS
        lastKind = kind
        lastChangeAt = at
        state.update { s ->
            if (s.tool == EditTool.None) s else {
                val stack = if (merge) s.draft.history else (s.draft.history + before).takeLast(HISTORY_LIMIT)
                s.copy(draft = s.draft.copy(history = stack, redo = emptyList()))
            }
        }
    }
}

private fun historyKind(a: EditSnap, b: EditSnap): Int = when {
    a.marks != b.marks -> KIND_MARKS
    a.filter != b.filter -> KIND_FILTER
    a.filterStrength != b.filterStrength -> KIND_STRENGTH
    a.brightness != b.brightness || a.contrast != b.contrast || a.saturation != b.saturation -> KIND_ADJUST
    a.rotation != b.rotation || a.flipH != b.flipH || a.flipV != b.flipV -> KIND_GEOMETRY
    else -> KIND_CROP
}
