package com.todoai.app.services

import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.todoai.app.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await

data class UserSession(
    val userId: String,
    val displayName: String?,
    val email: String?
)

interface AuthService {
    val session: StateFlow<UserSession?>
    suspend fun signIn(email: String, password: String)
    fun googleSignInIntent(context: Context): Intent
    suspend fun handleGoogleSignInResult(data: Intent?)
    fun signOut()
}

class LocalAuthService : AuthService {
    override val session = MutableStateFlow<UserSession?>(null)

    override suspend fun signIn(email: String, password: String) {
        session.value = UserSession("local-user", "Local User", email)
    }

    override fun googleSignInIntent(context: Context): Intent = Intent()

    override suspend fun handleGoogleSignInResult(data: Intent?) {
        session.value = UserSession("local-google-user", "Google User", "google@local")
    }

    override fun signOut() {
        session.value = null
    }
}

class FirebaseAuthService(
    private val appContext: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : AuthService {
    override val session = MutableStateFlow(auth.currentUser?.let {
        UserSession(it.uid, it.displayName, it.email)
    })

    override suspend fun signIn(email: String, password: String) {
        val result = auth.signInWithEmailAndPassword(email, password).await()
        session.value = result.user?.let { UserSession(it.uid, it.displayName, it.email) }
    }

    override fun googleSignInIntent(context: Context): Intent {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(appContext.getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        return GoogleSignIn.getClient(context, gso).signInIntent
    }

    override suspend fun handleGoogleSignInResult(data: Intent?) {
        val account = GoogleSignIn.getSignedInAccountFromIntent(data).await()
        val idToken = account.idToken ?: error("Google Sign-In returned no ID token")
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val authResult = auth.signInWithCredential(credential).await()
        session.value = authResult.user?.let { UserSession(it.uid, it.displayName, it.email) }
    }

    override fun signOut() {
        auth.signOut()
        session.value = null
    }
}
