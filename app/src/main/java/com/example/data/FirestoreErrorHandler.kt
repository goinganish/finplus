package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

private fun maskEmail(email: String?): String? {
    val clean = email?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val atIndex = clean.indexOf('@')
    if (atIndex <= 1) return "***"
    val prefix = clean.substring(0, 1)
    val domain = clean.substring(atIndex)
    return "${prefix}***$domain"
}

private fun maskUid(uid: String?): String? {
    val clean = uid?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return if (clean.length <= 6) "***" else "${clean.take(4)}...${clean.takeLast(2)}"
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("signedIn", currentUser != null)
        put("userIdMasked", maskUid(currentUser?.uid))
        put("emailMasked", maskEmail(currentUser?.email))
        put("emailVerified", currentUser?.isEmailVerified)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val sanitizedPath = path?.replace(Regex("users/[^/]+"), "users/<redacted>")
    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", sanitizedPath)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    if (BuildConfig.DEBUG) {
        Log.e("FirestoreError", "Firestore Error: $jsonString")
    } else {
        Log.e("FirestoreError", "Firestore ${operationType.value} failed (${rootError.javaClass.simpleName})")
    }
    return jsonString
}
