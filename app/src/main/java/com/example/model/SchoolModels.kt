package com.example.model

import androidx.annotation.Keep
import com.example.BuildConfig
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.squareup.moshi.JsonClass

enum class UserRole { ADMIN, TEACHER, PARENT, STUDENT }
enum class SyncState { SYNCED, PENDING_UPSERT, PENDING_DELETE }
enum class AttendanceStatus { PRESENT, ABSENT, LATE, EXCUSED }
enum class ExamType { MONTHLY, MIDTERM, FINAL }
enum class ExamStatus { DRAFT, OPEN, SUBMITTED, PUBLISHED, LOCKED }
enum class PaymentStatus { UNPAID, PARTIALLY_PAID, PAID }
enum class RemarkCategory { GOOD_PERFORMANCE, EXCELLENT_BEHAVIOR, NEEDS_IMPROVEMENT }

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class GradingScale(
    val aPlus: Double = 90.0,
    val a: Double = 80.0,
    val b: Double = 70.0,
    val c: Double = 60.0,
    val d: Double = 50.0
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class SchoolConfig(
    @DocumentId val id: String = "main",
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val name: String = BuildConfig.SCHOOL_DISPLAY_NAME,
    val motto: String = BuildConfig.DEFAULT_MOTTO,
    val address: String = "Hodan District, Mogadishu",
    val phone: String = "+252 61 500 0000",
    val email: String = "info@iftinacademy.edu",
    val academicYear: String = BuildConfig.DEFAULT_ACADEMIC_YEAR,
    val adminUid: String = "",
    val adminPasscode: String = "IFTIN#2026",
    val teacherPasscode: String = "TEACH2026",
    val gradingScale: GradingScale = GradingScale(),
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class UserProfile(
    @DocumentId val id: String = "",
    val role: String = "PARENT",
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val teacherId: String = "",
    val parentId: String = "",
    val language: String = "so",
    val email: String = "",
    val displayName: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class Teacher(
    @DocumentId val id: String = "",
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val fullName: String = "",
    val phone: String = "",
    val email: String = "",
    val assignedClasses: List<String> = emptyList(),
    val status: String = "ACTIVE",
    val photoUrl: String? = null,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class ClassRoom(
    @DocumentId val id: String = "",
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val name: String = "",
    val classTeacherId: String = "",
    val classTeacherName: String = "",
    val subjects: List<String> = emptyList(),
    val academicYear: String = BuildConfig.DEFAULT_ACADEMIC_YEAR,
    val accessCode: String = "1234",
    val studentCount: Long = 0L,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class Student(
    @DocumentId val id: String = "",
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val fullName: String = "",
    val fatherName: String = "",
    val motherName: String = "",
    val parentPhone: String = "",
    val gender: String = "Male",
    val classId: String = "",
    val className: String = "",
    val admissionDate: String = "",
    val linkingCode: String = "",
    val parentUids: List<String> = emptyList(),
    val status: String = "ACTIVE",
    val photoUrl: String? = null,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class ParentProfile(
    @DocumentId val id: String = "",
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val fullName: String = "",
    val phone: String = "",
    val email: String = "",
    val linkedStudentIds: List<String> = emptyList(),
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class AttendanceRecordItem(
    val studentId: String = "",
    val studentName: String = "",
    val status: String = "PRESENT"
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class DailyAttendance(
    @DocumentId val id: String = "",
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val classId: String = "",
    val className: String = "",
    val date: String = "",
    val records: List<AttendanceRecordItem> = emptyList(),
    val presentCount: Long = 0L,
    val absentCount: Long = 0L,
    val lateCount: Long = 0L,
    val excusedCount: Long = 0L,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class ExamFolder(
    @DocumentId val id: String = "",
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val name: String = "",
    val examType: String = "MONTHLY",
    val academicYear: String = BuildConfig.DEFAULT_ACADEMIC_YEAR,
    val description: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class ExamSubject(
    val name: String = "",
    val maxMarks: Double = 100.0
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class Examination(
    @DocumentId val id: String = "",
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val folderId: String = "",
    val folderName: String = "",
    val name: String = "",
    val examType: String = "MONTHLY",
    val classId: String = "",
    val className: String = "",
    val academicYear: String = BuildConfig.DEFAULT_ACADEMIC_YEAR,
    val subjects: List<ExamSubject> = emptyList(),
    val status: String = "OPEN",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class ExamResult(
    @DocumentId val id: String = "",
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val examId: String = "",
    val examName: String = "",
    val folderId: String = "",
    val classId: String = "",
    val className: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val subjectMarks: Map<String, Double> = emptyMap(),
    val totalObtained: Double = 0.0,
    val totalMax: Double = 0.0,
    val percentage: Double = 0.0,
    val average: Double = 0.0,
    val grade: String = "F",
    val position: Long = 0L,
    val teacherRemarks: String = "",
    @get:PropertyName("isPublished")
    @PropertyName("isPublished")
    val isPublished: Boolean = false,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class Fee(
    @DocumentId val id: String = "",
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val feeName: String = "",
    val classId: String = "",
    val className: String = "",
    val amount: Double = 0.0,
    val dueDate: String = "",
    val description: String = "",
    val academicYear: String = BuildConfig.DEFAULT_ACADEMIC_YEAR,
    @get:PropertyName("isPublished")
    @PropertyName("isPublished")
    val isPublished: Boolean = false,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class FeePayment(
    @DocumentId val id: String = "",
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val feeId: String = "",
    val feeName: String = "",
    val classId: String = "",
    val className: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val amount: Double = 0.0,
    val amountPaid: Double = 0.0,
    val balance: Double = 0.0,
    val status: String = "UNPAID",
    @get:PropertyName("isPublished")
    @PropertyName("isPublished")
    val isPublished: Boolean = false,
    val paymentDate: String = "",
    val receiptNo: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class TimetableEntry(
    @DocumentId val id: String = "",
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val classId: String = "",
    val dayOfWeek: String = "",
    val subject: String = "",
    val timeSlot: String = "",
    val teacherName: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class HomeworkItem(
    @DocumentId val id: String = "",
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val classId: String = "",
    val title: String = "",
    val subject: String = "",
    val description: String = "",
    val dueDate: String = "",
    val teacherName: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class StudentRemark(
    @DocumentId val id: String = "",
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val studentId: String = "",
    val studentName: String = "",
    val classId: String = "",
    val teacherName: String = "",
    val category: String = "GOOD_PERFORMANCE",
    val message: String = "",
    val date: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
@JsonClass(generateAdapter = true)
data class SchoolNotification(
    @DocumentId val id: String = "",
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val targetRole: String = "PARENT",
    val targetStudentId: String = "",
    val title: String = "",
    val message: String = "",
    val receiptNo: String = "",
    val date: String = "",
    @get:PropertyName("isRead")
    @PropertyName("isRead")
    val isRead: Boolean = false,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class TenantAccessStatus(
    val schoolId: String = BuildConfig.SCHOOL_ID,
    val schoolStatus: String = "ACTIVE",
    val subscriptionPlan: String = "PRO",
    val subscriptionStatus: String = "ACTIVE",
    val expirationDateMillis: Long = Long.MAX_VALUE,
    val maxStudents: Long = 5000L,
    val isBlocked: Boolean = false,
    val blockReason: String = ""
)
