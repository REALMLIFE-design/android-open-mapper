package com.kinou.gameassist.engine

import com.kinou.gameassist.data.model.JoystickConfig
import com.kinou.gameassist.injector.ShizukuTouchInjector
import kotlin.math.hypot

class MovementProcessor(
    private val injector: ShizukuTouchInjector,
    @Volatile var config: JoystickConfig = JoystickConfig()
) {
    companion object {
        const val POINTER_JOYSTICK = 0
    }

    @Volatile private var isActive = false

    fun process(
        lx: Float,
        ly: Float,
        isAimingOrCameraActive: Boolean = false,
        isFiring: Boolean = false
    ) {
        // Snapshot local immuable de la config pour toute la frame :
        // évite de mixer plusieurs snapshots si setProfile() échange la référence.
        val cfg = config
        if (!cfg.enabled) {
            if (isActive) release()
            return
        }

        val screenW = injector.screenWidth
        val screenH = injector.screenHeight

        val centerX = cfg.centerX * screenW
        val centerY = cfg.centerY * screenH
        val radiusPx = cfg.radius * screenH

        val innerDeadzone = cfg.deadzone
        val outerDeadzone = cfg.outerDeadzone.coerceIn(innerDeadzone + 0.05f, 1.0f)

        // Automatic strafe is disabled: the joystick follows the physical stick only.
        val effectiveLx = lx
        val effectiveLy = ly

        val mag = hypot(effectiveLx, effectiveLy)

        if (mag > innerDeadzone) {
            val normalizedMag = ((mag - innerDeadzone) / (outerDeadzone - innerDeadzone)).coerceIn(0f, 1f)
            val dirX = effectiveLx / mag
            val dirY = effectiveLy / mag

            // Sprint acceleration factor
            val sprintFactor = if (mag >= cfg.sprintThreshold) 1.25f else 1.0f
            val currentRadius = radiusPx * normalizedMag * sprintFactor

            val targetX = centerX + (dirX * currentRadius)
            val targetY = centerY + (dirY * currentRadius)

            if (!isActive) {
                injector.touchDown(POINTER_JOYSTICK, centerX, centerY)
                isActive = true
            }
            injector.touchMove(POINTER_JOYSTICK, targetX, targetY)
        } else {
            if (isActive) {
                release()
            }
        }
    }

    fun release() {
        synchronized(this) {
            if (isActive) {
                val cfg = config
                val screenW = injector.screenWidth
                val screenH = injector.screenHeight
                val centerX = cfg.centerX * screenW
                val centerY = cfg.centerY * screenH
                injector.touchUp(POINTER_JOYSTICK, centerX, centerY)
                isActive = false
            }
        }
    }
}

