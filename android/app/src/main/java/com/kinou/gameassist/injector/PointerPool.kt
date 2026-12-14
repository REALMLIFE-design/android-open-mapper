package com.kinou.gameassist.injector

import android.view.MotionEvent

data class PointerState(
    var id: Int = 0,
    var x: Float = 0f,
    var y: Float = 0f,
    var currentPressure: Float = 1.0f,
    var active: Boolean = false
)

class PointerPool {
    companion object {
        const val MAX_POINTERS = 10
    }

    private val states = Array(MAX_POINTERS) { id ->
        PointerState(id = id, x = 0f, y = 0f)
    }

    // Pre-allocated static arrays for MotionEvent.obtain with 0 heap allocation on the hot path
    val cachedProperties = Array(MAX_POINTERS) { MotionEvent.PointerProperties() }
    val cachedCoords = Array(MAX_POINTERS) { MotionEvent.PointerCoords() }

    private var activeCount = 0

    fun getActiveCount(): Int = activeCount

    fun contains(pointerId: Int): Boolean {
        return pointerId in 0 until MAX_POINTERS && states[pointerId].active
    }

    fun get(pointerId: Int): PointerState? {
        if (pointerId in 0 until MAX_POINTERS && states[pointerId].active) {
            return states[pointerId]
        }
        return null
    }

    fun addOrUpdate(pointerId: Int, x: Float, y: Float, requestedPressure: Float? = null) {
        if (pointerId !in 0 until MAX_POINTERS) return
        val state = states[pointerId]

        if (!state.active) {
            state.active = true
            activeCount++
        }
        state.x = x
        state.y = y
        // Plain synthetic touch: fixed values, no imitation of a human finger.
        state.currentPressure = requestedPressure?.coerceIn(0f, 1f) ?: 1.0f
    }

    fun remove(pointerId: Int): PointerState? {
        if (pointerId !in 0 until MAX_POINTERS) return null
        val state = states[pointerId]
        if (state.active) {
            state.active = false
            activeCount = maxOf(0, activeCount - 1)
            return state
        }
        return null
    }

    fun clear() {
        for (i in 0 until MAX_POINTERS) {
            states[i].active = false
        }
        activeCount = 0
    }

    /**
     * Prepares PointerProperties and PointerCoords in pre-allocated buffers without any heap allocations.
     * Returns targetPointerIndex (the index of targetPointerId in the active slice [0 until activeCount]).
     */
    fun populatePointerBuffers(targetPointerId: Int): Int {
        var targetIndex = 0
        var outIndex = 0

        for (id in 0 until MAX_POINTERS) {
            val state = states[id]
            if (!state.active) continue

            cachedProperties[outIndex].id = id
            cachedProperties[outIndex].toolType = MotionEvent.TOOL_TYPE_FINGER

            cachedCoords[outIndex].x = state.x
            cachedCoords[outIndex].y = state.y
            cachedCoords[outIndex].pressure = state.currentPressure
            cachedCoords[outIndex].size = 0f
            cachedCoords[outIndex].touchMajor = 0f
            cachedCoords[outIndex].touchMinor = 0f
            cachedCoords[outIndex].toolMajor = 0f
            cachedCoords[outIndex].toolMinor = 0f

            if (id == targetPointerId) {
                targetIndex = outIndex
            }
            outIndex++
        }

        return targetIndex
    }
}
