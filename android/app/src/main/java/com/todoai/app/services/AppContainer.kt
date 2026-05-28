package com.todoai.app.services

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.todoai.app.BuildConfig
import com.todoai.app.data.FirebaseTaskRepository
import com.todoai.app.data.LocalTaskRepository
import com.todoai.app.data.TaskRepository

enum class BackendMode {
    FIREBASE,
    LOCAL
}

data class BackendStatus(
    val mode: BackendMode,
    val message: String
) {
    val isFirebase: Boolean
        get() = mode == BackendMode.FIREBASE
}

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val hasFirebaseResources = appContext.resources.getIdentifier(
        "google_app_id",
        "string",
        appContext.packageName
    ) != 0

    private val firebaseReady: Boolean = try {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        FirebaseApp.getApps(appContext).isNotEmpty()
    } catch (e: Exception) {
        Log.e("AppContainer", "Firebase init failed: ${e.message}")
        false
    }

    val backendStatus = BackendStatus(
        mode = if (firebaseReady) BackendMode.FIREBASE else BackendMode.LOCAL,
        message = when {
            firebaseReady -> "Firebase sync active"
            hasFirebaseResources -> "Firebase config found, but initialization failed. Tasks are local until this is fixed."
            else -> "Firebase config missing. Tasks are stored on this device."
        }
    )

    init {
        Log.i(
            "AppContainer",
            "Backend=${backendStatus.mode}; hasFirebaseResources=$hasFirebaseResources; ${backendStatus.message}"
        )
    }

    val taskRepository: TaskRepository =
        if (firebaseReady) FirebaseTaskRepository() else LocalTaskRepository(appContext)

    val authService: AuthService =
        if (firebaseReady) FirebaseAuthService(appContext) else LocalAuthService()

    val aiTaskService: AiTaskService = when {
        BuildConfig.OPENAI_API_KEY.isNotBlank() -> OpenAiTaskService(BuildConfig.OPENAI_API_KEY)
        firebaseReady -> FirebaseAiTaskService()
        else -> LocalAiTaskService()
    }

    val calendarService = AndroidCalendarService(appContext)
    val locationService = AndroidLocationService(appContext)
    val nearbyPlacesService = NearbyPlacesService(BuildConfig.OPENAI_API_KEY)
}
