package com.dronedirector.vertexapro.update

import android.app.Activity
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Google Play version: updates come from Google Play's in-app updates only.
 * A normal update downloads in the background with Play's download bar; when it's ready the app
 * offers "Restart to update". An update Play marks as urgent opens Play's full "Update now" screen.
 */
object StoreUpdate {
    const val ENABLED = true

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data object UpToDate : State
        data class Downloading(val fraction: Float) : State
        data object Ready : State
        data class Failed(val message: String) : State
    }

    val state = MutableStateFlow<State>(State.Idle)
    private var listening = false

    fun check(activity: Activity, manual: Boolean) {
        val mgr = AppUpdateManagerFactory.create(activity)
        if (!listening) {
            listening = true
            mgr.registerListener(InstallStateUpdatedListener { s ->
                when (s.installStatus()) {
                    InstallStatus.DOWNLOADING -> {
                        val total = s.totalBytesToDownload()
                        state.value = State.Downloading(if (total > 0) s.bytesDownloaded().toFloat() / total else 0f)
                    }
                    InstallStatus.DOWNLOADED -> state.value = State.Ready
                    InstallStatus.FAILED -> state.value = State.Failed("Google Play couldn't download the update.")
                    InstallStatus.CANCELED -> state.value = State.Idle
                    else -> {}
                }
            })
        }
        if (manual) state.value = State.Checking
        mgr.appUpdateInfo.addOnSuccessListener { info ->
            when {
                info.installStatus() == InstallStatus.DOWNLOADED -> state.value = State.Ready
                info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS ->
                    mgr.startUpdateFlow(info, activity, AppUpdateOptions.defaultOptions(AppUpdateType.IMMEDIATE))
                info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE -> {
                    val urgent = info.updatePriority() >= 4 && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
                    val type = if (urgent || !info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) AppUpdateType.IMMEDIATE else AppUpdateType.FLEXIBLE
                    if (info.isUpdateTypeAllowed(type)) mgr.startUpdateFlow(info, activity, AppUpdateOptions.defaultOptions(type))
                    if (state.value is State.Checking) state.value = State.Idle
                }
                else -> if (manual) state.value = State.UpToDate
            }
        }.addOnFailureListener { e ->
            if (manual) state.value = State.Failed("Couldn't reach Google Play (${e.message ?: "offline"}).")
        }
    }

    /** Installs a downloaded update and restarts the app. */
    fun complete(activity: Activity) {
        AppUpdateManagerFactory.create(activity).completeUpdate()
    }
}
