package com.analogy.trueskatereplays.sdk.android

import android.content.Context
import com.analogy.trueskatereplays.sdk.core.AppAuthProvider
import com.analogy.trueskatereplays.sdk.core.AppIdentity
import com.analogy.trueskatereplays.sdk.core.AppIdentityProvider
import com.analogy.trueskatereplays.sdk.core.UserIdentity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class FirebaseIdentityProvider(
    private val context: Context,
    private val auth: FirebaseAuth,
) : AppIdentityProvider {
    private val preferences = context.getSharedPreferences("trueskatereplays_identity", Context.MODE_PRIVATE)
    private val _identity = MutableStateFlow(mapUser(auth.currentUser))
    private val listener = FirebaseAuth.AuthStateListener { instance -> _identity.value = mapUser(instance.currentUser) }

    init {
        auth.addAuthStateListener(listener)
    }

    override fun observeIdentity(): Flow<UserIdentity> = _identity.asStateFlow()

    override suspend fun ensureSignedIn(): UserIdentity {
        auth.currentUser?.let { return mapUser(it) }
        return try {
            mapUser(auth.signInAnonymously().awaitTask().user)
        } catch (error: Exception) {
            UserIdentity.anonymous(localUid())
        }
    }

    override suspend fun signInWithGoogleToken(idToken: String): UserIdentity {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        return mapUser(auth.signInWithCredential(credential).awaitTask().user)
    }

    override suspend fun signOut(): UserIdentity {
        auth.signOut()
        val fallback = UserIdentity.anonymous(localUid())
        _identity.value = fallback
        return fallback
    }

    fun close() {
        auth.removeAuthStateListener(listener)
    }

    private fun mapUser(user: FirebaseUser?): UserIdentity {
        if (user == null) return UserIdentity.anonymous(localUid())
        return UserIdentity(
            appIdentity = AppIdentity(
                uid = user.uid,
                displayName = user.displayName,
                provider = AppAuthProvider.FIREBASE,
                isAnonymous = user.isAnonymous,
            ),
        )
    }

    private fun localUid(): String {
        val stored = preferences.getString("local_uid", null)
        if (stored != null) return stored
        val generated = UUID.randomUUID().toString()
        preferences.edit().putString("local_uid", generated).apply()
        return generated
    }
}
