package com.quantapex.os.core.memory

import android.content.ComponentCallbacks2
import android.content.Context
import coil3.SingletonImageLoader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

enum class HeavySubsystem {
    NONE,
    VIDEO_STUDIO,
    PYTHON_PLAYGROUND,
    TEST_ENGINE,
    SPEN_CANVAS
}

/**
 * Enforces strict Low-RAM discipline on Samsung Galaxy Tab S7 FE (4GB / 6GB LPDDR4X).
 * Guarantees that inactive video WebViews, loaded test modules, offscreen bitmaps,
 * and temporary Python namespaces are explicitly reclaimed on tab switches or OS memory pressure.
 */
object HeavySubsystemCoordinator {
    private val _activeSubsystem = MutableStateFlow(HeavySubsystem.NONE)
    val activeSubsystem: StateFlow<HeavySubsystem> = _activeSubsystem.asStateFlow()

    private val cleanupHooks = ConcurrentHashMap<HeavySubsystem, () -> Unit>()

    fun registerCleanupHook(subsystem: HeavySubsystem, onRelease: () -> Unit) {
        cleanupHooks[subsystem] = onRelease
    }

    fun unregisterCleanupHook(subsystem: HeavySubsystem) {
        cleanupHooks.remove(subsystem)
    }

    fun activateSubsystem(target: HeavySubsystem, appContext: Context? = null) {
        val previous = _activeSubsystem.value
        if (previous != HeavySubsystem.NONE && previous != target) {
            cleanupHooks[previous]?.invoke()
        }
        _activeSubsystem.value = target
        if (target != HeavySubsystem.VIDEO_STUDIO && appContext != null) {
            // Trim thumbnail bitmap memory cache when leaving Video Studio
            runCatching {
                SingletonImageLoader.get(appContext).memoryCache?.clear()
            }
        }
    }

    fun releaseSubsystem(target: HeavySubsystem) {
        cleanupHooks[target]?.invoke()
        if (_activeSubsystem.value == target) {
            _activeSubsystem.value = HeavySubsystem.NONE
        }
    }

    fun onSystemTrimMemory(context: Context, level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
        ) {
            runCatching {
                SingletonImageLoader.get(context).memoryCache?.clear()
            }
            if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
                val current = _activeSubsystem.value
                if (current != HeavySubsystem.NONE) {
                    cleanupHooks[current]?.invoke()
                }
            }
        }
    }
}
