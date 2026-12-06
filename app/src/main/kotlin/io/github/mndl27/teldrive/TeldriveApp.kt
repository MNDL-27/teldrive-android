package io.github.mndl27.teldrive

import android.app.Application
import android.os.StrictMode
import io.github.mndl27.teldrive.di.AppContainer
import io.github.mndl27.teldrive.di.DefaultAppContainer

/**
 * Android application root.
 *
 * The application owns exactly one [AppContainer] and exposes it through [container], so
 * repositories and ViewModels receive their collaborators through constructor injection instead of
 * a `CompositionLocal` (decision `D-21`). The container is created at the end of [onCreate], which
 * means it exists before the launch activity starts.
 */
class TeldriveApp : Application() {

    /**
     * The application-scoped dependency container.
     *
     * Assigned exactly once during [onCreate] and replaced only by the application itself.
     */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build(),
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().penaltyLog().build(),
            )
        }
        container = DefaultAppContainer(this)
    }
}
