package com.example.cloud

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String,
    auth: FirebaseAuth = FirebaseAuth.getInstance()
): Exception {
    val user = auth.currentUser
    val providers = JSONArray()
    user?.providerData?.forEach { info ->
        providers.put(
            JSONObject().apply {
                put("providerId", info.providerId)
            }
        )
    }
    val payload = JSONObject().apply {
        put("error", error.message ?: error.toString())
        put("operationType", operationType.name)
        put("path", path)
        put("authInfo", JSONObject().apply {
            put("userId", user?.uid ?: JSONObject.NULL)
            put("isAuthenticated", user != null)
            put("providerCount", providers.length())
            put("providerInfo", providers)
        })
    }
    val message = payload.toString()
    Log.e("FirestoreError", message, error)
    return Exception(message, error)
}
