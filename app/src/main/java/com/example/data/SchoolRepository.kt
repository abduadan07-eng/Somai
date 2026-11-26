package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.cloud.OperationType
import com.example.cloud.SaasCloudClient
import com.example.cloud.handleFirestoreError
import com.example.local.LocalRecordDao
import com.example.local.LocalRecordEntity
import com.example.local.SchoolJsonCodec
import com.example.local.SchoolLocalDatabase
import com.example.model.*
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.random.Random

class SchoolRepository(
    context: Context,
    val schoolId: String = BuildConfig.SCHOOL_ID,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    ),
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val appContext = context.applicationContext
    private val localDb = SchoolLocalDatabase.getInstance(appContext, schoolId)
    val dao: LocalRecordDao = localDb.localRecordDao()
    val cloudClient = SaasCloudClient(db)

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _isOnline = MutableStateFlow(checkCurrentlyOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val listenerRegistrations = mutableListOf<ListenerRegistration>()
    private var activeListeningUid: String? = null

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = true
            repoScope.launch {
                syncPendingChanges()
            }
        }

        override fun onLost(network: Network) {
            _isOnline.value = checkCurrentlyOnline()
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            val valid = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            _isOnline.value = valid
            if (valid) {
                repoScope.launch { syncPendingChanges() }
            }
        }
    }

    init {
        try {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(req, networkCallback)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register network callback: ${e.message}")
        }
        repoScope.launch {
            ensureDefaultSchoolConfig()
        }
    }

    private fun checkCurrentlyOnline(): Boolean {
        return try {
            val active = connectivityManager.activeNetwork ?: return false
            val caps = connectivityManager.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }

    suspend fun ensureDefaultSchoolConfig() {
        val existing = dao.getRecord(schoolId, COL_CONFIG, "main")
        if (existing == null) {
            val defaultConfig = SchoolConfig(
                id = "main",
                schoolId = schoolId,
                name = BuildConfig.SCHOOL_DISPLAY_NAME,
                motto = BuildConfig.DEFAULT_MOTTO,
                academicYear = BuildConfig.DEFAULT_ACADEMIC_YEAR
            )
            dao.upsertRecord(
                LocalRecordEntity(
                    collectionName = COL_CONFIG,
                    docId = "main",
                    schoolId = schoolId,
                    jsonPayload = SchoolJsonCodec.encode(defaultConfig),
                    syncState = SyncState.SYNCED.name,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    val pendingCountFlow: Flow<Int> = dao.observePendingCount(schoolId)

    fun observeSchoolConfig(): Flow<SchoolConfig> =
        dao.observeCollection(schoolId, COL_CONFIG).map { rows ->
            rows.firstOrNull { it.docId == "main" }
                ?.let { SchoolJsonCodec.decode<SchoolConfig>(it.jsonPayload) }
                ?: SchoolConfig(id = "main", schoolId = schoolId)
        }

    inline fun <reified T> observeTypedCollection(collectionName: String): Flow<List<T>> =
        dao.observeCollection(schoolId, collectionName).map { rows ->
            rows.mapNotNull { SchoolJsonCodec.decode<T>(it.jsonPayload) }
        }

    fun observeTeachers(): Flow<List<Teacher>> = observeTypedCollection(COL_TEACHERS)
    fun observeClasses(): Flow<List<ClassRoom>> = observeTypedCollection(COL_CLASSES)
    fun observeStudents(): Flow<List<Student>> = observeTypedCollection(COL_STUDENTS)
    fun observeParents(): Flow<List<ParentProfile>> = observeTypedCollection(COL_PARENTS)
    fun observeAttendance(): Flow<List<DailyAttendance>> = observeTypedCollection(COL_ATTENDANCE)
    fun observeExamFolders(): Flow<List<ExamFolder>> = observeTypedCollection(COL_EXAM_FOLDERS)
    fun observeExaminations(): Flow<List<Examination>> = observeTypedCollection(COL_EXAMINATIONS)
    fun observeExamResults(): Flow<List<ExamResult>> = observeTypedCollection(COL_EXAM_RESULTS)
    fun observeFees(): Flow<List<Fee>> = observeTypedCollection(COL_FEES)
    fun observeFeePayments(): Flow<List<FeePayment>> = observeTypedCollection(COL_FEE_PAYMENTS)
    fun observeRemarks(): Flow<List<StudentRemark>> = observeTypedCollection(COL_REMARKS)
    fun observeNotifications(): Flow<List<SchoolNotification>> = observeTypedCollection(COL_NOTIFICATIONS)
    fun observeTimetables(): Flow<List<TimetableEntry>> = observeTypedCollection(COL_TIMETABLES)
    fun observeHomework(): Flow<List<HomeworkItem>> = observeTypedCollection(COL_HOMEWORK)

    suspend fun getSchoolConfigOnce(): SchoolConfig {
        val row = dao.getRecord(schoolId, COL_CONFIG, "main")
        return row?.let { SchoolJsonCodec.decode<SchoolConfig>(it.jsonPayload) }
            ?: SchoolConfig(id = "main", schoolId = schoolId)
    }

    suspend inline fun <reified T> upsertLocal(
        collectionName: String,
        docId: String,
        model: T
    ) {
        val json = SchoolJsonCodec.encode(model)
        dao.upsertRecord(
            LocalRecordEntity(
                collectionName = collectionName,
                docId = docId,
                schoolId = schoolId,
                jsonPayload = json,
                syncState = SyncState.PENDING_UPSERT.name,
                updatedAt = System.currentTimeMillis()
            )
        )
        triggerBackgroundSync()
    }

    suspend fun deleteLocal(collectionName: String, docId: String) {
        dao.markPendingDelete(schoolId, collectionName, docId)
        triggerBackgroundSync()
    }

    fun triggerBackgroundSync() {
        if (_isOnline.value && !auth.currentUser?.uid.isNullOrBlank()) {
            repoScope.launch {
                syncPendingChanges()
            }
        }
    }

    suspend fun syncPendingChanges(): Result<Int> {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || !_isOnline.value) {
            return Result.success(0)
        }
        _isSyncing.value = true
        var syncedCount = 0
        return try {
            val pending = dao.getPendingRecords(schoolId)
            for (item in pending) {
                val docRef = db.collection("schools")
                    .document(schoolId)
                    .collection(item.collectionName)
                    .document(item.docId)
                val path = docRef.path
                if (item.syncState == SyncState.PENDING_DELETE.name) {
                    try {
                        docRef.delete().await()
                        dao.hardDeleteRecord(schoolId, item.collectionName, item.docId)
                        syncedCount++
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        handleFirestoreError(e, OperationType.DELETE, path)
                    }
                } else {
                    val payload = buildFirestorePayload(item.collectionName, item.jsonPayload, uid)
                    if (payload != null) {
                        try {
                            docRef.set(payload).await()
                            dao.upsertRecord(
                                item.copy(
                                    syncState = SyncState.SYNCED.name,
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                            syncedCount++
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            handleFirestoreError(e, OperationType.WRITE, path)
                        }
                    }
                }
            }
            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _isSyncing.value = false
        }
    }

    fun attachCloudListeners(uid: String) {
        if (uid.isBlank()) return
        if (activeListeningUid == uid && listenerRegistrations.isNotEmpty()) return
        detachCloudListeners()
        activeListeningUid = uid

        // Listen to config/main
        val configRef = db.collection("schools").document(schoolId).collection(COL_CONFIG).document("main")
        listenerRegistrations += configRef.addSnapshotListener { snap, err ->
            if (err != null) {
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(err, OperationType.GET, configRef.path)
                }
                return@addSnapshotListener
            }
            if (snap != null && snap.exists()) {
                val cfg = snap.toObject(SchoolConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (cfg != null) {
                    repoScope.launch {
                        dao.replaceSyncedCollectionForSchool(
                            schoolId,
                            COL_CONFIG,
                            listOf(
                                LocalRecordEntity(
                                    collectionName = COL_CONFIG,
                                    docId = "main",
                                    schoolId = schoolId,
                                    jsonPayload = SchoolJsonCodec.encode(cfg),
                                    syncState = SyncState.SYNCED.name,
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                        )
                    }
                }
            }
        }

        // Listen to scoped tenant collections
        listenTypedCollection<Teacher>(COL_TEACHERS, uid)
        listenTypedCollection<ClassRoom>(COL_CLASSES, uid)
        listenTypedCollection<Student>(COL_STUDENTS, uid)
        listenTypedCollection<ParentProfile>(COL_PARENTS, uid)
        listenTypedCollection<DailyAttendance>(COL_ATTENDANCE, uid)
        listenTypedCollection<ExamFolder>(COL_EXAM_FOLDERS, uid)
        listenTypedCollection<Examination>(COL_EXAMINATIONS, uid)
        listenTypedCollection<ExamResult>(COL_EXAM_RESULTS, uid)
        listenTypedCollection<Fee>(COL_FEES, uid)
        listenTypedCollection<FeePayment>(COL_FEE_PAYMENTS, uid)
        listenTypedCollection<StudentRemark>(COL_REMARKS, uid)
        listenTypedCollection<SchoolNotification>(COL_NOTIFICATIONS, uid)

        repoScope.launch {
            syncPendingChanges()
        }
    }

    private inline fun <reified T : Any> listenTypedCollection(collectionName: String, uid: String) {
        val colRef = db.collection("schools").document(schoolId).collection(collectionName)
        val query = colRef
            .whereEqualTo("schoolId", schoolId)
            .whereArrayContains("memberUids", uid)
        val reg = query.addSnapshotListener { snap, err ->
            if (err != null) {
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(err, OperationType.LIST, colRef.path)
                }
                return@addSnapshotListener
            }
            if (snap != null) {
                val entities = snap.documents.mapNotNull { doc ->
                    val model = doc.toObject(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: return@mapNotNull null
                    LocalRecordEntity(
                        collectionName = collectionName,
                        docId = doc.id,
                        schoolId = schoolId,
                        jsonPayload = SchoolJsonCodec.encode(model),
                        syncState = SyncState.SYNCED.name,
                        updatedAt = System.currentTimeMillis()
                    )
                }
                repoScope.launch {
                    dao.replaceSyncedCollectionForSchool(schoolId, collectionName, entities)
                }
            }
        }
        listenerRegistrations += reg
    }

    fun detachCloudListeners() {
        listenerRegistrations.forEach { reg ->
            try {
                reg.remove()
            } catch (_: Exception) {
            }
        }
        listenerRegistrations.clear()
        activeListeningUid = null
    }

    private fun buildFirestorePayload(
        collectionName: String,
        jsonPayload: String,
        uid: String
    ): Map<String, Any>? {
        return when (collectionName) {
            COL_CONFIG -> {
                val c = SchoolJsonCodec.decode<SchoolConfig>(jsonPayload) ?: return null
                mapOf(
                    "schoolId" to schoolId,
                    "name" to c.name,
                    "motto" to c.motto,
                    "address" to c.address,
                    "phone" to c.phone,
                    "email" to c.email,
                    "academicYear" to c.academicYear,
                    "adminUid" to c.adminUid.ifBlank { uid },
                    "adminPasscode" to c.adminPasscode,
                    "teacherPasscode" to c.teacherPasscode,
                    "gradingScale" to mapOf(
                        "aPlus" to c.gradingScale.aPlus,
                        "a" to c.gradingScale.a,
                        "b" to c.gradingScale.b,
                        "c" to c.gradingScale.c,
                        "d" to c.gradingScale.d
                    ),
                    "ownerUid" to c.ownerUid.ifBlank { uid },
                    "memberUids" to (c.memberUids + uid).distinct(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            COL_TEACHERS -> {
                val t = SchoolJsonCodec.decode<Teacher>(jsonPayload) ?: return null
                mapOf(
                    "schoolId" to schoolId,
                    "fullName" to t.fullName,
                    "phone" to t.phone,
                    "email" to t.email,
                    "assignedClasses" to t.assignedClasses,
                    "status" to t.status,
                    "photoUrl" to t.photoUrl,
                    "ownerUid" to t.ownerUid.ifBlank { uid },
                    "memberUids" to (t.memberUids + uid).distinct(),
                    "createdAt" to (t.createdAt ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
            }
            COL_CLASSES -> {
                val c = SchoolJsonCodec.decode<ClassRoom>(jsonPayload) ?: return null
                mapOf(
                    "schoolId" to schoolId,
                    "name" to c.name,
                    "classTeacherId" to c.classTeacherId,
                    "classTeacherName" to c.classTeacherName,
                    "subjects" to c.subjects,
                    "academicYear" to c.academicYear,
                    "accessCode" to c.accessCode,
                    "studentCount" to c.studentCount,
                    "ownerUid" to c.ownerUid.ifBlank { uid },
                    "memberUids" to (c.memberUids + uid).distinct(),
                    "createdAt" to (c.createdAt ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            COL_STUDENTS -> {
                val s = SchoolJsonCodec.decode<Student>(jsonPayload) ?: return null
                mapOf(
                    "schoolId" to schoolId,
                    "fullName" to s.fullName,
                    "fatherName" to s.fatherName,
                    "motherName" to s.motherName,
                    "parentPhone" to s.parentPhone,
                    "gender" to s.gender,
                    "classId" to s.classId,
                    "className" to s.className,
                    "admissionDate" to s.admissionDate,
                    "linkingCode" to s.linkingCode,
                    "parentUids" to s.parentUids,
                    "status" to s.status,
                    "photoUrl" to s.photoUrl,
                    "ownerUid" to s.ownerUid.ifBlank { uid },
                    "memberUids" to (s.memberUids + uid).distinct(),
                    "createdAt" to (s.createdAt ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
            }
            COL_PARENTS -> {
                val p = SchoolJsonCodec.decode<ParentProfile>(jsonPayload) ?: return null
                mapOf(
                    "schoolId" to schoolId,
                    "fullName" to p.fullName,
                    "phone" to p.phone,
                    "email" to p.email,
                    "linkedStudentIds" to p.linkedStudentIds,
                    "ownerUid" to p.ownerUid.ifBlank { uid },
                    "memberUids" to (p.memberUids + uid).distinct(),
                    "createdAt" to (p.createdAt ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            COL_ATTENDANCE -> {
                val a = SchoolJsonCodec.decode<DailyAttendance>(jsonPayload) ?: return null
                mapOf(
                    "schoolId" to schoolId,
                    "classId" to a.classId,
                    "className" to a.className,
                    "date" to a.date,
                    "records" to a.records.map {
                        mapOf("studentId" to it.studentId, "studentName" to it.studentName, "status" to it.status)
                    },
                    "presentCount" to a.presentCount,
                    "absentCount" to a.absentCount,
                    "lateCount" to a.lateCount,
                    "excusedCount" to a.excusedCount,
                    "ownerUid" to a.ownerUid.ifBlank { uid },
                    "memberUids" to (a.memberUids + uid).distinct(),
                    "createdAt" to (a.createdAt ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            COL_EXAM_FOLDERS -> {
                val f = SchoolJsonCodec.decode<ExamFolder>(jsonPayload) ?: return null
                mapOf(
                    "schoolId" to schoolId,
                    "name" to f.name,
                    "examType" to f.examType,
                    "academicYear" to f.academicYear,
                    "description" to f.description,
                    "ownerUid" to f.ownerUid.ifBlank { uid },
                    "memberUids" to (f.memberUids + uid).distinct(),
                    "createdAt" to (f.createdAt ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            COL_EXAMINATIONS -> {
                val e = SchoolJsonCodec.decode<Examination>(jsonPayload) ?: return null
                mapOf(
                    "schoolId" to schoolId,
                    "folderId" to e.folderId,
                    "folderName" to e.folderName,
                    "name" to e.name,
                    "examType" to e.examType,
                    "classId" to e.classId,
                    "className" to e.className,
                    "academicYear" to e.academicYear,
                    "subjects" to e.subjects.map { mapOf("name" to it.name, "maxMarks" to it.maxMarks) },
                    "status" to e.status,
                    "ownerUid" to e.ownerUid.ifBlank { uid },
                    "memberUids" to (e.memberUids + uid).distinct(),
                    "createdAt" to (e.createdAt ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            COL_EXAM_RESULTS -> {
                val r = SchoolJsonCodec.decode<ExamResult>(jsonPayload) ?: return null
                mapOf(
                    "schoolId" to schoolId,
                    "examId" to r.examId,
                    "examName" to r.examName,
                    "folderId" to r.folderId,
                    "classId" to r.classId,
                    "className" to r.className,
                    "studentId" to r.studentId,
                    "studentName" to r.studentName,
                    "subjectMarks" to r.subjectMarks,
                    "totalObtained" to r.totalObtained,
                    "totalMax" to r.totalMax,
                    "percentage" to r.percentage,
                    "average" to r.average,
                    "grade" to r.grade,
                    "position" to r.position,
                    "teacherRemarks" to r.teacherRemarks,
                    "isPublished" to r.isPublished,
                    "ownerUid" to r.ownerUid.ifBlank { uid },
                    "memberUids" to (r.memberUids + uid).distinct(),
                    "createdAt" to (r.createdAt ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            COL_FEES -> {
                val f = SchoolJsonCodec.decode<Fee>(jsonPayload) ?: return null
                mapOf(
                    "schoolId" to schoolId,
                    "feeName" to f.feeName,
                    "classId" to f.classId,
                    "className" to f.className,
                    "amount" to f.amount,
                    "dueDate" to f.dueDate,
                    "description" to f.description,
                    "academicYear" to f.academicYear,
                    "isPublished" to f.isPublished,
                    "ownerUid" to f.ownerUid.ifBlank { uid },
                    "memberUids" to (f.memberUids + uid).distinct(),
                    "createdAt" to (f.createdAt ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            COL_FEE_PAYMENTS -> {
                val p = SchoolJsonCodec.decode<FeePayment>(jsonPayload) ?: return null
                mapOf(
                    "schoolId" to schoolId,
                    "feeId" to p.feeId,
                    "feeName" to p.feeName,
                    "classId" to p.classId,
                    "className" to p.className,
                    "studentId" to p.studentId,
                    "studentName" to p.studentName,
                    "amount" to p.amount,
                    "amountPaid" to p.amountPaid,
                    "balance" to p.balance,
                    "status" to p.status,
                    "isPublished" to p.isPublished,
                    "paymentDate" to p.paymentDate,
                    "receiptNo" to p.receiptNo,
                    "ownerUid" to p.ownerUid.ifBlank { uid },
                    "memberUids" to (p.memberUids + uid).distinct(),
                    "createdAt" to (p.createdAt ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            COL_REMARKS -> {
                val r = SchoolJsonCodec.decode<StudentRemark>(jsonPayload) ?: return null
                mapOf(
                    "schoolId" to schoolId,
                    "studentId" to r.studentId,
                    "studentName" to r.studentName,
                    "classId" to r.classId,
                    "teacherName" to r.teacherName,
                    "category" to r.category,
                    "message" to r.message,
                    "date" to r.date,
                    "ownerUid" to r.ownerUid.ifBlank { uid },
                    "memberUids" to (r.memberUids + uid).distinct(),
                    "createdAt" to (r.createdAt ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            COL_NOTIFICATIONS -> {
                val n = SchoolJsonCodec.decode<SchoolNotification>(jsonPayload) ?: return null
                mapOf(
                    "schoolId" to schoolId,
                    "targetRole" to n.targetRole,
                    "targetStudentId" to n.targetStudentId,
                    "title" to n.title,
                    "message" to n.message,
                    "receiptNo" to n.receiptNo,
                    "date" to n.date,
                    "isRead" to n.isRead,
                    "ownerUid" to n.ownerUid.ifBlank { uid },
                    "memberUids" to (n.memberUids + uid).distinct(),
                    "createdAt" to (n.createdAt ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            else -> null
        }
    }

    suspend fun generateNextStudentId(): String {
        val students = dao.getCollectionOnce(schoolId, COL_STUDENTS)
            .mapNotNull { SchoolJsonCodec.decode<Student>(it.jsonPayload) }
        return nextSequentialStudentId(students.map { it.id })
    }

    fun generateLinkingCode(): String = Random.nextInt(100000, 999999).toString()

    fun generateAccessCode(): String = Random.nextInt(1000, 9999).toString()

    fun generateId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(10)}"

    fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun generateReceiptNo(): String {
        val stamp = SimpleDateFormat("yyMMdd", Locale.US).format(Date())
        val rand = Random.nextInt(1000, 9999)
        return "RCP-$stamp-$rand"
    }

    fun calculateGrade(percentage: Double, scale: GradingScale): String =
        Companion.calculateGrade(percentage, scale)

    fun autoTeacherRemark(percentage: Double, isSomali: Boolean): String =
        Companion.autoTeacherRemark(percentage, isSomali)

    fun computeCompetitionRanks(results: List<ExamResult>): List<ExamResult> =
        Companion.computeCompetitionRanks(results)

    fun cleanup() {
        detachCloudListeners()
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val TAG = "SchoolRepository"
        const val COL_CONFIG = "config"
        const val COL_TEACHERS = "teachers"
        const val COL_CLASSES = "classes"
        const val COL_STUDENTS = "students"
        const val COL_PARENTS = "parents"
        const val COL_ATTENDANCE = "attendance"
        const val COL_EXAM_FOLDERS = "exam_folders"
        const val COL_EXAMINATIONS = "examinations"
        const val COL_EXAM_RESULTS = "exam_results"
        const val COL_FEES = "fees"
        const val COL_FEE_PAYMENTS = "fee_payments"
        const val COL_REMARKS = "remarks"
        const val COL_NOTIFICATIONS = "notifications"
        const val COL_TIMETABLES = "timetables"
        const val COL_HOMEWORK = "homework"

        fun nextSequentialStudentId(existingIds: List<String>): String {
            val maxNum = existingIds.mapNotNull { it.toIntOrNull() }.maxOrNull() ?: 0
            val next = maxNum + 1
            return if (next < 1000) String.format(Locale.US, "%03d", next) else next.toString()
        }

        fun calculateGrade(percentage: Double, scale: GradingScale): String = when {
            percentage >= scale.aPlus -> "A+"
            percentage >= scale.a -> "A"
            percentage >= scale.b -> "B"
            percentage >= scale.c -> "C"
            percentage >= scale.d -> "D"
            else -> "F"
        }

        fun autoTeacherRemark(percentage: Double, isSomali: Boolean): String {
            return if (isSomali) {
                when {
                    percentage >= 90.0 -> "Waxqabad aad u heer sareeya! Sii wad dadaalkaaga wacan."
                    percentage >= 80.0 -> "Natiijo aad u wanaagsan, hambalyo dadaalkaaga."
                    percentage >= 70.0 -> "Horumar fiican ayaad samaysay, sii xooji akhriska."
                    percentage >= 60.0 -> "Waa natiijo dhexdhexaad ah, waxaa loo baahan yahay dadaal dheeraad ah."
                    percentage >= 50.0 -> "Waad gudubtay, laakiin si adag u diyaar garow imtixaanka xiga."
                    else -> "Fadlan kordhi dadaalkaaga iyo dib u eegista casharrada."
                }
            } else {
                when {
                    percentage >= 90.0 -> "Outstanding academic achievement! Keep shining and leading."
                    percentage >= 80.0 -> "Excellent performance and consistent dedication."
                    percentage >= 70.0 -> "Very good effort. Keep pushing for even higher excellence."
                    percentage >= 60.0 -> "Good progress, with room for stronger focus on key topics."
                    percentage >= 50.0 -> "Satisfactory pass. Extra revision will boost future scores."
                    else -> "Needs focused revision and closer teacher-parent support."
                }
            }
        }

        fun computeCompetitionRanks(results: List<ExamResult>): List<ExamResult> {
            val sorted = results.sortedByDescending { it.totalObtained }
            var currentRank = 1L
            var lastScore: Double? = null
            return sorted.mapIndexed { index, res ->
                val rank = if (lastScore != null && res.totalObtained == lastScore) {
                    currentRank
                } else {
                    (index + 1).toLong().also { currentRank = it }
                }
                lastScore = res.totalObtained
                res.copy(position = rank)
            }
        }
    }
}
