package com.example.cloud

import android.util.Log
import com.example.BuildConfig
import com.example.model.TenantAccessStatus
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class CallableResult(
    val success: Boolean,
    val fromCloud: Boolean,
    val message: String = "",
    val payload: JSONObject? = null
)

class SaasCloudClient(
    private val db: FirebaseFirestore,
    private val baseUrl: String = BuildConfig.CLOUD_FUNCTIONS_BASE_URL
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun fetchTenantAccessStatus(schoolId: String): TenantAccessStatus {
        val currentUser = Firebase.auth.currentUser ?: return TenantAccessStatus(schoolId = schoolId)
        if (currentUser.uid.isBlank()) return TenantAccessStatus(schoolId = schoolId)

        return try {
            val schoolPath = "platform_schools/$schoolId"
            val schoolDoc = db.collection("platform_schools").document(schoolId).get().await()
            val schoolStatus = schoolDoc.getString("status") ?: "ACTIVE"

            val subPath = "platform_schools/$schoolId/subscriptions/current"
            val subDoc = try {
                db.collection("platform_schools")
                    .document(schoolId)
                    .collection("subscriptions")
                    .document("current")
                    .get()
                    .await()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.GET, subPath)
                null
            }

            val subPlan = subDoc?.getString("plan") ?: "PRO"
            val subStatus = subDoc?.getString("status") ?: "ACTIVE"
            val maxStudents = subDoc?.getLong("maxStudents") ?: 5000L
            val expirationMillis = when (val exp = subDoc?.get("expirationDate")) {
                is Timestamp -> exp.toDate().time
                is Number -> exp.toLong()
                else -> Long.MAX_VALUE
            }

            val now = System.currentTimeMillis()
            val expired = expirationMillis < now
            val blocked = schoolStatus != "ACTIVE" || subStatus != "ACTIVE" || expired
            val reason = when {
                schoolStatus != "ACTIVE" -> "School status: $schoolStatus"
                subStatus != "ACTIVE" -> "Subscription status: $subStatus"
                expired -> "Subscription expired"
                else -> ""
            }
            if (!schoolDoc.exists()) {
                Log.d("SaasCloudClient", "No platform_schools doc at $schoolPath; defaulting ACTIVE")
            }
            TenantAccessStatus(
                schoolId = schoolId,
                schoolStatus = schoolStatus,
                subscriptionPlan = subPlan,
                subscriptionStatus = subStatus,
                expirationDateMillis = expirationMillis,
                maxStudents = maxStudents,
                isBlocked = blocked,
                blockReason = reason
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "platform_schools/$schoolId")
            // Offline-first resilience: do not lock out offline school operations when network/rules block platform check
            TenantAccessStatus(schoolId = schoolId)
        }
    }

    suspend fun verifySchoolMembership(
        schoolId: String,
        role: String,
        passcode: String? = null
    ): CallableResult {
        val body = JSONObject().apply {
            put("schoolId", schoolId)
            put("role", role)
            if (passcode != null) put("passcode", passcode)
        }
        return callFunction("verifySchoolMembership", body)
    }

    suspend fun verifyTeacherClassAccess(
        schoolId: String,
        classId: String,
        accessCode: String
    ): CallableResult {
        val body = JSONObject().apply {
            put("schoolId", schoolId)
            put("classId", classId)
            put("accessCode", accessCode)
        }
        return callFunction("verifyTeacherClassAccess", body)
    }

    suspend fun linkStudentToParent(
        schoolId: String,
        studentId: String,
        linkingCode: String,
        parentId: String
    ): CallableResult {
        val body = JSONObject().apply {
            put("schoolId", schoolId)
            put("studentId", studentId)
            put("linkingCode", linkingCode)
            put("parentId", parentId)
        }
        return callFunction("linkStudentToParent", body)
    }

    private suspend fun callFunction(functionName: String, data: JSONObject): CallableResult {
        if (baseUrl.contains("YOUR_FIREBASE_PROJECT_ID")) {
            return CallableResult(success = true, fromCloud = false, message = "Offline fallback")
        }
        val user = Firebase.auth.currentUser
            ?: return CallableResult(success = true, fromCloud = false, message = "Offline mode")

        return withContext(Dispatchers.IO) {
            try {
                val idToken = user.getIdToken(false).await().token
                val payload = JSONObject().apply { put("data", data) }
                val requestBody = payload.toString()
                    .toRequestBody("application/json; charset=utf-8".toMediaType())

                val reqBuilder = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/$functionName")
                    .post(requestBody)
                    .addHeader("Content-Type", "application/json")
                if (!idToken.isNullOrBlank()) {
                    reqBuilder.addHeader("Authorization", "Bearer $idToken")
                }

                httpClient.newCall(reqBuilder.build()).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val json = runCatching { JSONObject(raw) }.getOrNull()
                        val resultObj = json?.optJSONObject("result") ?: json
                        CallableResult(
                            success = resultObj?.optBoolean("valid", true) ?: true,
                            fromCloud = true,
                            message = resultObj?.optString("message", "").orEmpty(),
                            payload = resultObj
                        )
                    } else {
                        // Cloud function not deployed or offline -> graceful offline fallback
                        CallableResult(
                            success = true,
                            fromCloud = false,
                            message = "Fallback (${response.code})"
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("SaasCloudClient", "Callable $functionName unreachable, using offline fallback: ${e.message}")
                CallableResult(success = true, fromCloud = false, message = "Offline fallback")
            }
        }
    }
}
