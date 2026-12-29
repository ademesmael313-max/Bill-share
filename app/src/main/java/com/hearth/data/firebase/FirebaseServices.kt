package com.hearth.data.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Keeps Firebase optional until the developer supplies google-services.json. */
@Singleton
class FirebaseServices @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val isConfigured: Boolean
        get() = FirebaseApp.getApps(context).isNotEmpty()

    val auth: FirebaseAuth?
        get() = if (isConfigured) runCatching { FirebaseAuth.getInstance() }.getOrNull() else null

    val firestore: FirebaseFirestore?
        get() = if (isConfigured) runCatching { FirebaseFirestore.getInstance() }.getOrNull() else null

    val functions: FirebaseFunctions?
        get() = if (isConfigured) runCatching { FirebaseFunctions.getInstance() }.getOrNull() else null
}
