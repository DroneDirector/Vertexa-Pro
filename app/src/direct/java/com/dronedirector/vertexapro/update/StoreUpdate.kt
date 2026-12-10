package com.dronedirector.vertexapro.update

import android.app.Activity
import kotlinx.coroutines.flow.MutableStateFlow

/** Direct (APK) version: Google Play updates aren't used; the app's own updater does the job. */
object StoreUpdate {
    const val ENABLED = false

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data object UpToDate : State
        data class Downloading(val fraction: Float) : State
        data object Ready : State
        data class Failed(val message: String) : State
    }

    val state = MutableStateFlow<State>(State.Idle)
    fun check(activity: Activity, manual: Boolean) {}
    fun complete(activity: Activity) {}
}
