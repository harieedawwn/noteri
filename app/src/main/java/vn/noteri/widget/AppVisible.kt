package vn.noteri.widget

import android.app.Activity
import android.app.Application
import android.os.Bundle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** True while any Noteri screen is on display (a rotation does not count as leaving). */
object AppVisible : Application.ActivityLifecycleCallbacks {
    private val visible = MutableStateFlow(false)
    val state: StateFlow<Boolean> = visible
    private var started = 0

    override fun onActivityStarted(activity: Activity) { started++; visible.value = true }
    override fun onActivityStopped(activity: Activity) {
        started = (started - 1).coerceAtLeast(0)
        if (started == 0 && !activity.isChangingConfigurations) visible.value = false
    }
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
