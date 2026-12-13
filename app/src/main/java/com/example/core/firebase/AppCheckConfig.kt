package com.example.core.firebase

import android.content.Context
import android.content.Intent

fun configureAppCheck(context: Context, intent: Intent?) {
    OrbitFirebaseBootstrap.ensureInitialized(context, intent)
}
