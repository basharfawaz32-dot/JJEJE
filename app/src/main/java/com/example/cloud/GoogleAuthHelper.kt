package com.example.cloud

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

fun Context?.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

sealed interface GoogleAuthOutcome {
    data class Success(val user: FirebaseUser) : GoogleAuthOutcome
    data object Cancelled : GoogleAuthOutcome
    data class Error(val messageAr: String) : GoogleAuthOutcome
}

object GoogleAuthHelper {
    private fun webClientId(context: Context): String {
        return try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            "550427041031-r0d9hck0u6e5490mm7plg9bejjq2psb8.apps.googleusercontent.com"
        }
    }

    suspend fun attemptAutoSignIn(context: Context): GoogleAuthOutcome {
        val activity = context.findActivity() ?: return GoogleAuthOutcome.Cancelled
        val credentialManager = CredentialManager.create(activity)
        val auth = FirebaseAuth.getInstance()
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId(activity))
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val user = exchangeCredentialWithFirebase(result.credential, auth)
            if (user != null) GoogleAuthOutcome.Success(user) else GoogleAuthOutcome.Cancelled
        } catch (_: NoCredentialException) {
            GoogleAuthOutcome.Cancelled
        } catch (_: GetCredentialCancellationException) {
            GoogleAuthOutcome.Cancelled
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            GoogleAuthOutcome.Cancelled
        }
    }

    suspend fun signInWithGoogleButton(context: Context): GoogleAuthOutcome {
        val activity = context.findActivity()
            ?: return GoogleAuthOutcome.Error("تعذر فتح نافذة تسجيل الدخول على هذا الجهاز.")
        val credentialManager = CredentialManager.create(activity)
        val auth = FirebaseAuth.getInstance()
        return try {
            val signInOption = GetSignInWithGoogleOption.Builder(webClientId(activity)).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val user = exchangeCredentialWithFirebase(result.credential, auth)
            if (user != null) {
                GoogleAuthOutcome.Success(user)
            } else {
                GoogleAuthOutcome.Error("لم يتم إرجاع بيانات حساب قوقل صالحة.")
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleAuthOutcome.Cancelled
        } catch (_: NoCredentialException) {
            GoogleAuthOutcome.Error("لا يوجد حساب قوقل متاح على الجهاز. أضف حساباً من الإعدادات ثم أعد المحاولة.")
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: GetCredentialException) {
            GoogleAuthOutcome.Error("تعذر إكمال تسجيل دخول قوقل: ${e.message ?: "خطأ غير متوقع"}")
        } catch (e: Exception) {
            GoogleAuthOutcome.Error("تعذر الاتصال بخدمة قوقل: ${e.message ?: "حاول لاحقاً"}")
        }
    }

    private suspend fun exchangeCredentialWithFirebase(
        credential: androidx.credentials.Credential,
        auth: FirebaseAuth
    ): FirebaseUser? {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val authResult = auth.signInWithCredential(firebaseCred).await()
            return authResult.user
        }
        return null
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                FirebaseAuth.getInstance().signOut()
            } catch (_: Throwable) {
            }
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (_: Throwable) {
            }
        }
    }
}
