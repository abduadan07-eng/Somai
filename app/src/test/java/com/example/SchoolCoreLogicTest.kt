package com.example

import com.example.data.SchoolRepository
import com.example.local.SchoolJsonCodec
import com.example.localization.LocalizationProvider
import com.example.model.DailyAttendance
import com.example.model.AttendanceRecordItem
import com.example.model.ExamResult
import com.example.model.FeePayment
import com.example.model.GradingScale
import com.example.model.Student
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class SchoolCoreLogicTest {

    @Test
    fun `moshi codec round trips firebase timestamp and student payload`() {
        val nowMillis = 1_760_000_000_000L
        val student = Student(
            id = "001",
            schoolId = "iftin_school_2026",
            fullName = "Amina Hassan",
            fatherName = "Hassan Ali",
            motherName = "Halima Farah",
            parentPhone = "+252615112233",
            gender = "Female",
            classId = "cls_grade8",
            className = "Grade 8A",
            admissionDate = "2026-09-01",
            linkingCode = "482910",
            parentUids = listOf("uid_parent_1"),
            createdAt = Timestamp(Date(nowMillis)),
            updatedAt = Timestamp(Date(nowMillis + 5000L))
        )

        val json = SchoolJsonCodec.encode(student)
        val decoded = SchoolJsonCodec.decode<Student>(json)
        assertNotNull(decoded)
        assertEquals("001", decoded!!.id)
        assertEquals("Amina Hassan", decoded.fullName)
        assertEquals(nowMillis, decoded.createdAt?.toDate()?.time)
        assertEquals(nowMillis + 5000L, decoded.updatedAt?.toDate()?.time)
    }

    @Test
    fun `moshi codec round trips exam result and fee payment models`() {
        val result = ExamResult(
            id = "exm_1_001",
            schoolId = "iftin_school_2026",
            examId = "exm_1",
            examName = "Midterm Form 1",
            classId = "cls_1",
            className = "Form 1",
            studentId = "001",
            studentName = "Amina Hassan",
            subjectMarks = mapOf("Somali" to 92.0, "Math" to 88.0),
            totalObtained = 180.0,
            totalMax = 200.0,
            percentage = 90.0,
            average = 90.0,
            grade = "A+",
            position = 1L,
            isPublished = true
        )
        val decodedResult = SchoolJsonCodec.decode<ExamResult>(SchoolJsonCodec.encode(result))
        assertNotNull(decodedResult)
        assertEquals(92.0, decodedResult!!.subjectMarks["Somali"] ?: 0.0, 0.001)
        assertEquals(1L, decodedResult.position)
        assertTrue(decodedResult.isPublished)

        val payment = FeePayment(
            id = "fee_1_001",
            schoolId = "iftin_school_2026",
            feeId = "fee_1",
            feeName = "March Tuition",
            studentId = "001",
            studentName = "Amina Hassan",
            amount = 50.0,
            amountPaid = 30.0,
            balance = 20.0,
            status = "PARTIALLY_PAID",
            isPublished = true,
            receiptNo = "RCP-260301-1234"
        )
        val decodedPayment = SchoolJsonCodec.decode<FeePayment>(SchoolJsonCodec.encode(payment))
        assertNotNull(decodedPayment)
        assertEquals(20.0, decodedPayment!!.balance, 0.001)
        assertEquals("PARTIALLY_PAID", decodedPayment.status)
    }

    @Test
    fun `competition ranking assigns standard 1-1-3-4-4-6 ties`() {
        val scores = listOf(95.0, 95.0, 88.0, 82.0, 82.0, 70.0)
        val input = scores.mapIndexed { idx, total ->
            ExamResult(
                id = "ex_$idx",
                studentId = "00${idx + 1}",
                studentName = "Student $idx",
                totalObtained = total
            )
        }
        val ranked = SchoolRepository.computeCompetitionRanks(input)
        assertEquals(listOf(1L, 1L, 3L, 4L, 4L, 6L), ranked.map { it.position })
    }

    @Test
    fun `sequential student id formatting and grading scale work accurately`() {
        assertEquals("001", SchoolRepository.nextSequentialStudentId(emptyList()))
        assertEquals("002", SchoolRepository.nextSequentialStudentId(listOf("001")))
        assertEquals("1000", SchoolRepository.nextSequentialStudentId(listOf("001", "999")))
        assertEquals("1001", SchoolRepository.nextSequentialStudentId(listOf("999", "1000")))

        val scale = GradingScale()
        assertEquals("A+", SchoolRepository.calculateGrade(90.0, scale))
        assertEquals("A", SchoolRepository.calculateGrade(85.0, scale))
        assertEquals("B", SchoolRepository.calculateGrade(70.0, scale))
        assertEquals("C", SchoolRepository.calculateGrade(62.0, scale))
        assertEquals("D", SchoolRepository.calculateGrade(50.0, scale))
        assertEquals("F", SchoolRepository.calculateGrade(49.9, scale))
        assertTrue(SchoolRepository.autoTeacherRemark(92.0, true).isNotBlank())
        assertTrue(SchoolRepository.autoTeacherRemark(40.0, false).isNotBlank())
    }

    @Test
    fun `bilingual weekday date formatting supports somali and english`() {
        val somali = LocalizationProvider.somali.formatWeekdayDate("2026-04-06") // Monday
        val english = LocalizationProvider.english.formatWeekdayDate("2026-04-06")
        assertEquals("Isniin 06/04/2026", somali)
        assertEquals("Monday 06/04/2026", english)
    }

    @Test
    fun `daily attendance model serialization preserves status items`() {
        val att = DailyAttendance(
            id = "cls1_2026-04-06",
            schoolId = "iftin_school_2026",
            classId = "cls1",
            className = "Grade 1",
            date = "2026-04-06",
            records = listOf(
                AttendanceRecordItem("001", "Amina", "PRESENT"),
                AttendanceRecordItem("002", "Ali", "ABSENT")
            ),
            presentCount = 1L,
            absentCount = 1L
        )
        val decoded = SchoolJsonCodec.decode<DailyAttendance>(SchoolJsonCodec.encode(att))
        assertNotNull(decoded)
        assertEquals(2, decoded!!.records.size)
        assertEquals("ABSENT", decoded.records[1].status)
    }
}
