package com.layfate.tinybit

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.layfate.tinybit.ui.components.CardBitmaps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.layfate.tinybit.audio.Sfx
import com.layfate.tinybit.data.GameRepository
import com.layfate.tinybit.data.PlayerStore
import com.layfate.tinybit.data.TinybitDatabase
import com.layfate.tinybit.scan.ScanPipeline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Holds the app-wide singletons (no DI framework needed at this size). */
class TinybitApplication : Application() {
    val scope = CoroutineScope(SupervisorJob())
    val repository by lazy { GameRepository(this, TinybitDatabase.create(this), PlayerStore(this)) }
    val pipeline by lazy { ScanPipeline(repository) }

    /** Sound setting mirrored synchronously for the audio thread. */
    private val soundOn by lazy {
        repository.playerState.map { it.sound }.stateIn(scope, SharingStarted.Eagerly, true)
    }
    val sfx by lazy { Sfx(this) { soundOn.value } }

    override fun onCreate() {
        super.onCreate()
        // Card layers (including every frame of the UR rainbow) are drawn off the main thread up
        // front, so the first card on screen never stalls a frame.
        scope.launch(Dispatchers.Default) { CardBitmaps.warm() }
        // The sound stream is open only while an activity is visible.
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var started = 0
            override fun onActivityStarted(activity: Activity) {
                if (started++ == 0) sfx.start()
            }
            override fun onActivityStopped(activity: Activity) {
                if (--started == 0) sfx.stop()
            }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}
