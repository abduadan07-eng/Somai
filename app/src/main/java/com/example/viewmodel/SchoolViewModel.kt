package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SchoolRepository
import com.example.localization.AppStrings
import com.example.localization.LocalizationProvider
import com.example.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class PortalRoute {
    WELCOME,
    ADMIN,
    TEACHER,
    PARENT,
    STUDENT
}

class SchoolViewModel(
    private val repository: SchoolRepository
) : ViewModel() {

    private val _language = MutableStateFlow("so")
    val language: StateFlow<String> = _language.asStateFlow()

    val strings: StateFlow<AppStrings> = _language
        .map { LocalizationProvider.get(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, LocalizationProvider.somali)

    private val _currentPortal = MutableStateFlow(PortalRoute.WELCOME)
    val currentPortal: StateFlow<PortalRoute> = _currentPortal.asStateFlow()

    private val _isAdminUnlocked = MutableStateFlow(false)
    val isAdminUnlocked: StateFlow<Boolean> = _isAdminUnlocked.asStateFlow()

    private val _isTeacherPortalUnlocked = MutableStateFlow(false)
    val isTeacherPortalUnlocked: StateFlow<Boolean> = _isTeacherPortalUnlocked.asStateFlow()

    private val _unlockedClassIds = MutableStateFlow<Set<String>>(emptySet())
    val unlockedClassIds: StateFlow<Set<String>> = _unlockedClassIds.asStateFlow()

    private val _selectedTeacherClassId = MutableStateFlow<String?>(null)
    val selectedTeacherClassId: StateFlow<String?> = _selectedTeacherClassId.asStateFlow()

    private val _activeParentId = MutableStateFlow<String?>(null)
    val activeParentId: StateFlow<String?> = _activeParentId.asStateFlow()

    private val _tenantStatus = MutableStateFlow(TenantAccessStatus(schoolId = repository.schoolId))
    val tenantStatus: StateFlow<TenantAccessStatus> = _tenantStatus.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _currentUser = MutableStateFlow(Firebase.auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _currentUser.value = user
        if (user != null) {
            repository.attachCloudListeners(user.uid)
            refreshTenantStatus()
        } else {
            repository.detachCloudListeners()
        }
    }

    val isOnline: StateFlow<Boolean> = repository.isOnline
    val isSyncing: StateFlow<Boolean> = repository.isSyncing

    val pendingSyncCount: StateFlow<Int> = repository.pendingCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val schoolConfig: StateFlow<SchoolConfig> = repository.observeSchoolConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SchoolConfig())

    val teachers: StateFlow<List<Teacher>> = repository.observeTeachers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val classes: StateFlow<List<ClassRoom>> = repository.observeClasses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val students: StateFlow<List<Student>> = repository.observeStudents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val parents: StateFlow<List<ParentProfile>> = repository.observeParents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val attendanceRecords: StateFlow<List<DailyAttendance>> = repository.observeAttendance()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val examFolders: StateFlow<List<ExamFolder>> = repository.observeExamFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val examinations: StateFlow<List<Examination>> = repository.observeExaminations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val examResults: StateFlow<List<ExamResult>> = repository.observeExamResults()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val fees: StateFlow<List<Fee>> = repository.observeFees()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val feePayments: StateFlow<List<FeePayment>> = repository.observeFeePayments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val remarks: StateFlow<List<StudentRemark>> = repository.observeRemarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<SchoolNotification>> = repository.observeNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        Firebase.auth.addAuthStateListener(authListener)
        Firebase.auth.currentUser?.uid?.let { uid ->
            repository.attachCloudListeners(uid)
            refreshTenantStatus()
        }
    }

    fun toggleLanguage() {
        _language.value = if (_language.value == "so") "en" else "so"
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun navigateTo(portal: PortalRoute) {
        _currentPortal.value = portal
    }

    fun refreshTenantStatus() {
        viewModelScope.launch {
            _tenantStatus.value = repository.cloudClient.fetchTenantAccessStatus(repository.schoolId)
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            val res = repository.syncPendingChanges()
            res.onSuccess { count ->
                if (count > 0) {
                    _statusMessage.value = if (_language.value == "so") {
                        "$count xog ah ayaa la diray"
                    } else {
                        "Synced $count changes to cloud"
                    }
                }
            }
        }
    }

    suspend fun prepareSignOut() {
        repository.detachCloudListeners()
    }

    // --- Gates & Auth ---
    fun verifyAdminPasscode(passcode: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val cfg = repository.getSchoolConfigOnce()
            val localMatch = passcode.trim() == cfg.adminPasscode
            val cloud = repository.cloudClient.verifySchoolMembership(repository.schoolId, "ADMIN", passcode.trim())
            val ok = localMatch && cloud.success
            if (ok) {
                _isAdminUnlocked.value = true
                _currentPortal.value = PortalRoute.ADMIN
            }
            onResult(ok)
        }
    }

    fun verifyTeacherPortalPasscode(passcode: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val cfg = repository.getSchoolConfigOnce()
            val localMatch = passcode.trim() == cfg.teacherPasscode
            val cloud = repository.cloudClient.verifySchoolMembership(repository.schoolId, "TEACHER", passcode.trim())
            val ok = localMatch && cloud.success
            if (ok) {
                _isTeacherPortalUnlocked.value = true
            }
            onResult(ok)
        }
    }

    fun verifyClassAccessCode(classId: String, accessCode: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val cls = classes.value.firstOrNull { it.id == classId }
            val localMatch = cls != null && accessCode.trim() == cls.accessCode
            val cloud = repository.cloudClient.verifyTeacherClassAccess(repository.schoolId, classId, accessCode.trim())
            val ok = localMatch && cloud.success
            if (ok) {
                _unlockedClassIds.value = _unlockedClassIds.value + classId
                _selectedTeacherClassId.value = classId
            }
            onResult(ok)
        }
    }

    fun selectTeacherClass(classId: String) {
        _selectedTeacherClassId.value = classId
    }

    fun lockTeacherPortal() {
        _isTeacherPortalUnlocked.value = false
        _unlockedClassIds.value = emptySet()
        _selectedTeacherClassId.value = null
        _currentPortal.value = PortalRoute.WELCOME
    }

    // --- School Config ---
    fun saveSchoolConfig(updated: SchoolConfig) {
        viewModelScope.launch {
            val uid = _currentUser.value?.uid.orEmpty()
            val saved = updated.copy(
                id = "main",
                schoolId = repository.schoolId,
                adminUid = updated.adminUid.ifBlank { uid },
                ownerUid = updated.ownerUid.ifBlank { uid },
                memberUids = (updated.memberUids + uid).filter { it.isNotBlank() }.distinct()
            )
            repository.upsertLocal(SchoolRepository.COL_CONFIG, "main", saved)
            _statusMessage.value = strings.value.settingsSaved
        }
    }

    // --- Teachers ---
    fun saveTeacher(
        existing: Teacher?,
        fullName: String,
        phone: String,
        email: String,
        photoUrl: String?
    ) {
        viewModelScope.launch {
            val id = existing?.id?.takeIf { it.isNotBlank() } ?: repository.generateId("tch")
            val uid = _currentUser.value?.uid.orEmpty()
            val teacher = (existing ?: Teacher()).copy(
                id = id,
                schoolId = repository.schoolId,
                fullName = fullName.trim(),
                phone = phone.trim(),
                email = email.trim(),
                status = "ACTIVE",
                photoUrl = photoUrl,
                ownerUid = existing?.ownerUid?.ifBlank { uid } ?: uid,
                memberUids = ((existing?.memberUids ?: emptyList()) + uid).filter { it.isNotBlank() }.distinct()
            )
            repository.upsertLocal(SchoolRepository.COL_TEACHERS, id, teacher)
        }
    }

    fun deleteTeacher(teacherId: String) {
        viewModelScope.launch {
            repository.deleteLocal(SchoolRepository.COL_TEACHERS, teacherId)
        }
    }

    // --- Classes ---
    fun saveClassRoom(
        existing: ClassRoom?,
        name: String,
        teacher: Teacher?,
        accessCode: String
    ) {
        viewModelScope.launch {
            val id = existing?.id?.takeIf { it.isNotBlank() } ?: repository.generateId("cls")
            val uid = _currentUser.value?.uid.orEmpty()
            val code = accessCode.trim().ifBlank { existing?.accessCode ?: repository.generateAccessCode() }
            val cfg = repository.getSchoolConfigOnce()
            val studentCount = students.value.count { it.classId == id }.toLong()
            val room = (existing ?: ClassRoom()).copy(
                id = id,
                schoolId = repository.schoolId,
                name = name.trim(),
                classTeacherId = teacher?.id ?: existing?.classTeacherId.orEmpty(),
                classTeacherName = teacher?.fullName ?: existing?.classTeacherName.orEmpty(),
                academicYear = cfg.academicYear,
                accessCode = code,
                studentCount = studentCount,
                ownerUid = existing?.ownerUid?.ifBlank { uid } ?: uid,
                memberUids = ((existing?.memberUids ?: emptyList()) + uid).filter { it.isNotBlank() }.distinct()
            )
            repository.upsertLocal(SchoolRepository.COL_CLASSES, id, room)
        }
    }

    fun deleteClassRoom(classId: String) {
        viewModelScope.launch {
            repository.deleteLocal(SchoolRepository.COL_CLASSES, classId)
        }
    }

    // --- Students ---
    fun saveStudent(
        existing: Student?,
        fullName: String,
        fatherName: String,
        motherName: String,
        parentPhone: String,
        gender: String,
        classRoom: ClassRoom,
        photoUrl: String?
    ) {
        viewModelScope.launch {
            val id = existing?.id?.takeIf { it.isNotBlank() } ?: repository.generateNextStudentId()
            val linkingCode = existing?.linkingCode?.takeIf { it.isNotBlank() } ?: repository.generateLinkingCode()
            val uid = _currentUser.value?.uid.orEmpty()
            val student = (existing ?: Student()).copy(
                id = id,
                schoolId = repository.schoolId,
                fullName = fullName.trim(),
                fatherName = fatherName.trim(),
                motherName = motherName.trim(),
                parentPhone = parentPhone.trim(),
                gender = gender,
                classId = classRoom.id,
                className = classRoom.name,
                admissionDate = existing?.admissionDate?.takeIf { it.isNotBlank() } ?: repository.todayIso(),
                linkingCode = linkingCode,
                status = "ACTIVE",
                photoUrl = photoUrl,
                ownerUid = existing?.ownerUid?.ifBlank { uid } ?: uid,
                memberUids = ((existing?.memberUids ?: emptyList()) + uid).filter { it.isNotBlank() }.distinct()
            )
            repository.upsertLocal(SchoolRepository.COL_STUDENTS, id, student)

            // Update class studentCount
            val updatedCount = students.value.count { it.classId == classRoom.id && it.id != id } + 1
            repository.upsertLocal(
                SchoolRepository.COL_CLASSES,
                classRoom.id,
                classRoom.copy(studentCount = updatedCount.toLong())
            )
        }
    }

    fun deleteStudent(student: Student) {
        viewModelScope.launch {
            repository.deleteLocal(SchoolRepository.COL_STUDENTS, student.id)
            val cls = classes.value.firstOrNull { it.id == student.classId }
            if (cls != null) {
                val newCount = (students.value.count { it.classId == cls.id && it.id != student.id }).coerceAtLeast(0)
                repository.upsertLocal(SchoolRepository.COL_CLASSES, cls.id, cls.copy(studentCount = newCount.toLong()))
            }
        }
    }

    // --- Attendance ---
    fun saveAttendance(
        classRoom: ClassRoom,
        date: String,
        statusByStudentId: Map<String, String>
    ) {
        viewModelScope.launch {
            val classStudents = students.value.filter { it.classId == classRoom.id }.sortedBy { it.id }
            val items = classStudents.map { st ->
                AttendanceRecordItem(
                    studentId = st.id,
                    studentName = st.fullName,
                    status = statusByStudentId[st.id] ?: "PRESENT"
                )
            }
            val docId = "${classRoom.id}_$date"
            val uid = _currentUser.value?.uid.orEmpty()
            val att = DailyAttendance(
                id = docId,
                schoolId = repository.schoolId,
                classId = classRoom.id,
                className = classRoom.name,
                date = date,
                records = items,
                presentCount = items.count { it.status == "PRESENT" }.toLong(),
                absentCount = items.count { it.status == "ABSENT" }.toLong(),
                lateCount = items.count { it.status == "LATE" }.toLong(),
                excusedCount = items.count { it.status == "EXCUSED" }.toLong(),
                ownerUid = uid,
                memberUids = listOfNotNull(uid.takeIf { it.isNotBlank() })
            )
            repository.upsertLocal(SchoolRepository.COL_ATTENDANCE, docId, att)
            _statusMessage.value = strings.value.attendanceSaved
        }
    }

    // --- Exam Folders & Exams ---
    fun createExamFolder(name: String, examType: String, description: String) {
        viewModelScope.launch {
            val id = repository.generateId("fld")
            val cfg = repository.getSchoolConfigOnce()
            val uid = _currentUser.value?.uid.orEmpty()
            val folder = ExamFolder(
                id = id,
                schoolId = repository.schoolId,
                name = name.trim(),
                examType = examType,
                academicYear = cfg.academicYear,
                description = description.trim(),
                ownerUid = uid,
                memberUids = listOfNotNull(uid.takeIf { it.isNotBlank() })
            )
            repository.upsertLocal(SchoolRepository.COL_EXAM_FOLDERS, id, folder)
        }
    }

    fun deleteExamFolder(folderId: String) {
        viewModelScope.launch {
            repository.deleteLocal(SchoolRepository.COL_EXAM_FOLDERS, folderId)
        }
    }

    fun createClassExam(
        folder: ExamFolder,
        classRoom: ClassRoom,
        examName: String,
        subjectsRaw: String
    ) {
        viewModelScope.launch {
            val subjectList = subjectsRaw.split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .map { ExamSubject(name = it, maxMarks = 100.0) }
            if (subjectList.isEmpty()) return@launch
            val id = repository.generateId("exm")
            val cfg = repository.getSchoolConfigOnce()
            val uid = _currentUser.value?.uid.orEmpty()
            val exam = Examination(
                id = id,
                schoolId = repository.schoolId,
                folderId = folder.id,
                folderName = folder.name,
                name = examName.trim(),
                examType = folder.examType,
                classId = classRoom.id,
                className = classRoom.name,
                academicYear = cfg.academicYear,
                subjects = subjectList,
                status = "OPEN",
                ownerUid = uid,
                memberUids = listOfNotNull(uid.takeIf { it.isNotBlank() })
            )
            repository.upsertLocal(SchoolRepository.COL_EXAMINATIONS, id, exam)
        }
    }

    fun saveExamMarksAndRank(
        exam: Examination,
        marksByStudent: Map<String, Map<String, Double>>,
        remarksByStudent: Map<String, String>
    ) {
        viewModelScope.launch {
            val cfg = repository.getSchoolConfigOnce()
            val uid = _currentUser.value?.uid.orEmpty()
            val classStudents = students.value.filter { it.classId == exam.classId }
            val totalMax = exam.subjects.sumOf { it.maxMarks }.coerceAtLeast(1.0)
            val isSomali = _language.value == "so"

            val rawResults = classStudents.map { st ->
                val studentSubjectMarks = marksByStudent[st.id] ?: emptyMap()
                val sanitized = exam.subjects.associate { sub ->
                    val score = (studentSubjectMarks[sub.name] ?: 0.0).coerceIn(0.0, sub.maxMarks)
                    sub.name to score
                }
                val obtained = sanitized.values.sum()
                val pct = (obtained / totalMax) * 100.0
                val avg = if (exam.subjects.isNotEmpty()) obtained / exam.subjects.size else 0.0
                val grade = repository.calculateGrade(pct, cfg.gradingScale)
                val customRemark = remarksByStudent[st.id]?.trim().orEmpty()
                val finalRemark = customRemark.ifBlank { repository.autoTeacherRemark(pct, isSomali) }
                val docId = "${exam.id}_${st.id}"

                ExamResult(
                    id = docId,
                    schoolId = repository.schoolId,
                    examId = exam.id,
                    examName = exam.name,
                    folderId = exam.folderId,
                    classId = exam.classId,
                    className = exam.className,
                    studentId = st.id,
                    studentName = st.fullName,
                    subjectMarks = sanitized,
                    totalObtained = obtained,
                    totalMax = totalMax,
                    percentage = pct,
                    average = avg,
                    grade = grade,
                    position = 0L,
                    teacherRemarks = finalRemark,
                    isPublished = exam.status == "PUBLISHED" || exam.status == "LOCKED",
                    ownerUid = uid,
                    memberUids = listOfNotNull(uid.takeIf { it.isNotBlank() })
                )
            }

            val ranked = repository.computeCompetitionRanks(rawResults)
            ranked.forEach { res ->
                repository.upsertLocal(SchoolRepository.COL_EXAM_RESULTS, res.id, res)
            }
        }
    }

    fun updateExamStatus(exam: Examination, newStatus: String) {
        viewModelScope.launch {
            val updatedExam = exam.copy(status = newStatus)
            repository.upsertLocal(SchoolRepository.COL_EXAMINATIONS, exam.id, updatedExam)

            if (newStatus == "PUBLISHED" || newStatus == "LOCKED") {
                val relatedResults = examResults.value.filter { it.examId == exam.id }
                relatedResults.forEach { res ->
                    if (!res.isPublished) {
                        repository.upsertLocal(
                            SchoolRepository.COL_EXAM_RESULTS,
                            res.id,
                            res.copy(isPublished = true)
                        )
                    }
                }
            }
        }
    }

    // --- Fees & Payments ---
    fun createFeeFolder(
        feeName: String,
        classRoom: ClassRoom,
        amount: Double,
        dueDate: String,
        description: String
    ) {
        viewModelScope.launch {
            val id = repository.generateId("fee")
            val cfg = repository.getSchoolConfigOnce()
            val uid = _currentUser.value?.uid.orEmpty()
            val fee = Fee(
                id = id,
                schoolId = repository.schoolId,
                feeName = feeName.trim(),
                classId = classRoom.id,
                className = classRoom.name,
                amount = amount,
                dueDate = dueDate.trim().ifBlank { repository.todayIso() },
                description = description.trim(),
                academicYear = cfg.academicYear,
                isPublished = false,
                ownerUid = uid,
                memberUids = listOfNotNull(uid.takeIf { it.isNotBlank() })
            )
            repository.upsertLocal(SchoolRepository.COL_FEES, id, fee)
        }
    }

    fun submitFeeToParents(fee: Fee) {
        viewModelScope.launch {
            val uid = _currentUser.value?.uid.orEmpty()
            val publishedFee = fee.copy(isPublished = true)
            repository.upsertLocal(SchoolRepository.COL_FEES, fee.id, publishedFee)

            val classStudents = students.value.filter { it.classId == fee.classId }
            val existingPayments = feePayments.value.filter { it.feeId == fee.id }.associateBy { it.studentId }

            classStudents.forEach { st ->
                val paymentId = "${fee.id}_${st.id}"
                val prev = existingPayments[st.id]
                val payment = (prev ?: FeePayment()).copy(
                    id = paymentId,
                    schoolId = repository.schoolId,
                    feeId = fee.id,
                    feeName = fee.feeName,
                    classId = fee.classId,
                    className = fee.className,
                    studentId = st.id,
                    studentName = st.fullName,
                    amount = fee.amount,
                    amountPaid = prev?.amountPaid ?: 0.0,
                    balance = (fee.amount - (prev?.amountPaid ?: 0.0)).coerceAtLeast(0.0),
                    status = prev?.status ?: "UNPAID",
                    isPublished = true,
                    ownerUid = prev?.ownerUid?.ifBlank { uid } ?: uid,
                    memberUids = ((prev?.memberUids ?: emptyList()) + uid).filter { it.isNotBlank() }.distinct()
                )
                repository.upsertLocal(SchoolRepository.COL_FEE_PAYMENTS, paymentId, payment)

                val notifId = repository.generateId("ntf")
                val notif = SchoolNotification(
                    id = notifId,
                    schoolId = repository.schoolId,
                    targetRole = "PARENT",
                    targetStudentId = st.id,
                    title = "${fee.feeName} (${st.fullName})",
                    message = if (_language.value == "so") {
                        "Biil cusub oo ah $${String.format("%.2f", fee.amount)} ayaa loo diray ${st.fullName}."
                    } else {
                        "New fee of $${String.format("%.2f", fee.amount)} issued for ${st.fullName}."
                    },
                    date = repository.todayIso(),
                    isRead = false,
                    ownerUid = uid,
                    memberUids = listOfNotNull(uid.takeIf { it.isNotBlank() })
                )
                repository.upsertLocal(SchoolRepository.COL_NOTIFICATIONS, notifId, notif)
            }
            _statusMessage.value = strings.value.feeSubmittedNotice
        }
    }

    fun recordFeePayment(
        fee: Fee,
        student: Student,
        amountPaidNow: Double,
        onReceiptReady: (FeePayment) -> Unit = {}
    ) {
        viewModelScope.launch {
            val uid = _currentUser.value?.uid.orEmpty()
            val paymentId = "${fee.id}_${student.id}"
            val existing = feePayments.value.firstOrNull { it.id == paymentId }
            val newPaid = (amountPaidNow).coerceIn(0.0, fee.amount)
            val newBalance = (fee.amount - newPaid).coerceAtLeast(0.0)
            val status = when {
                newBalance <= 0.001 -> "PAID"
                newPaid > 0.0 -> "PARTIALLY_PAID"
                else -> "UNPAID"
            }
            val receiptNo = existing?.receiptNo?.takeIf { it.isNotBlank() } ?: repository.generateReceiptNo()
            val payment = FeePayment(
                id = paymentId,
                schoolId = repository.schoolId,
                feeId = fee.id,
                feeName = fee.feeName,
                classId = fee.classId,
                className = fee.className,
                studentId = student.id,
                studentName = student.fullName,
                amount = fee.amount,
                amountPaid = newPaid,
                balance = newBalance,
                status = status,
                isPublished = true,
                paymentDate = repository.todayIso(),
                receiptNo = receiptNo,
                ownerUid = uid,
                memberUids = listOfNotNull(uid.takeIf { it.isNotBlank() })
            )
            repository.upsertLocal(SchoolRepository.COL_FEE_PAYMENTS, paymentId, payment)

            val notifId = repository.generateId("ntf")
            val notif = SchoolNotification(
                id = notifId,
                schoolId = repository.schoolId,
                targetRole = "PARENT",
                targetStudentId = student.id,
                title = "${strings.value.receiptNo}: $receiptNo",
                message = if (_language.value == "so") {
                    "Waxaa la bixiyay $${String.format("%.2f", newPaid)} oo ah ${fee.feeName} (${student.fullName})."
                } else {
                    "Payment of $${String.format("%.2f", newPaid)} received for ${fee.feeName} (${student.fullName})."
                },
                receiptNo = receiptNo,
                date = repository.todayIso(),
                isRead = false,
                ownerUid = uid,
                memberUids = listOfNotNull(uid.takeIf { it.isNotBlank() })
            )
            repository.upsertLocal(SchoolRepository.COL_NOTIFICATIONS, notifId, notif)
            onReceiptReady(payment)
        }
    }

    // --- Remarks ---
    fun addStudentRemark(
        student: Student,
        teacherName: String,
        category: String,
        message: String
    ) {
        viewModelScope.launch {
            val id = repository.generateId("rmk")
            val uid = _currentUser.value?.uid.orEmpty()
            val remark = StudentRemark(
                id = id,
                schoolId = repository.schoolId,
                studentId = student.id,
                studentName = student.fullName,
                classId = student.classId,
                teacherName = teacherName.ifBlank { "Class Teacher" },
                category = category,
                message = message.trim(),
                date = repository.todayIso(),
                ownerUid = uid,
                memberUids = listOfNotNull(uid.takeIf { it.isNotBlank() })
            )
            repository.upsertLocal(SchoolRepository.COL_REMARKS, id, remark)
            _statusMessage.value = strings.value.remarkSaved
        }
    }

    // --- Parent Portal ---
    fun createOrSelectParentProfile(fullName: String, phone: String) {
        viewModelScope.launch {
            val id = repository.generateId("par")
            val uid = _currentUser.value?.uid.orEmpty()
            val profile = ParentProfile(
                id = id,
                schoolId = repository.schoolId,
                fullName = fullName.trim(),
                phone = phone.trim(),
                email = _currentUser.value?.email.orEmpty(),
                linkedStudentIds = emptyList(),
                ownerUid = uid,
                memberUids = listOfNotNull(uid.takeIf { it.isNotBlank() })
            )
            repository.upsertLocal(SchoolRepository.COL_PARENTS, id, profile)
            _activeParentId.value = id
        }
    }

    fun selectActiveParent(parentId: String) {
        _activeParentId.value = parentId
    }

    fun linkStudentToParent(
        parent: ParentProfile,
        studentIdOrCode: String,
        linkingCode: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val cleanId = studentIdOrCode.trim()
            val cleanCode = linkingCode.trim()
            val matched = students.value.firstOrNull { st ->
                (st.id.equals(cleanId, ignoreCase = true) || cleanId.isBlank()) &&
                    st.linkingCode == cleanCode
            } ?: students.value.firstOrNull { st ->
                st.id.equals(cleanId, ignoreCase = true) && st.linkingCode == cleanCode
            }

            if (matched == null) {
                onResult(false, strings.value.childNotFound)
                return@launch
            }

            repository.cloudClient.linkStudentToParent(
                schoolId = repository.schoolId,
                studentId = matched.id,
                linkingCode = matched.linkingCode,
                parentId = parent.id
            )

            val updatedParent = parent.copy(
                linkedStudentIds = (parent.linkedStudentIds + matched.id).distinct()
            )
            repository.upsertLocal(SchoolRepository.COL_PARENTS, parent.id, updatedParent)

            val uid = _currentUser.value?.uid.orEmpty()
            if (uid.isNotBlank() && uid !in matched.parentUids) {
                repository.upsertLocal(
                    SchoolRepository.COL_STUDENTS,
                    matched.id,
                    matched.copy(
                        parentUids = (matched.parentUids + uid).distinct(),
                        memberUids = (matched.memberUids + uid).distinct()
                    )
                )
            }
            onResult(true, strings.value.childLinkedSuccess)
        }
    }

    override fun onCleared() {
        super.onCleared()
        Firebase.auth.removeAuthStateListener(authListener)
        repository.cleanup()
    }
}
