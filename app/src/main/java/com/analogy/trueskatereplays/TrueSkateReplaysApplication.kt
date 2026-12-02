package com.analogy.trueskatereplays

import android.app.Application
import android.util.Log
import com.google.firebase.auth.FirebaseAuth

class TrueSkateReplaysApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        container
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser == null) {
            auth.signInAnonymously()
                .addOnSuccessListener { result ->
                    Log.i("TrueSkateReplaysAuth", "anonymous sign-in succeeded: ${result.user?.uid}")
                }
                .addOnFailureListener { error ->
                    Log.e("TrueSkateReplaysAuth", "anonymous sign-in failed", error)
                }
        } else {
            Log.i("TrueSkateReplaysAuth", "anonymous sign-in already active: ${auth.currentUser?.uid}")
        }
    }
}
