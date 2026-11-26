package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.localization.AppStrings
import com.example.model.ExamResult
import com.example.model.FeePayment
import com.example.model.SchoolConfig
import com.example.model.Student
import com.example.pdf.FeeReceiptPdfGenerator
import com.example.pdf.ReportCardPdfGenerator
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun StudentResultSummaryCard(
    result: ExamResult,
    strings: AppStrings,
    onPreview: () -> Unit,
    onDownloadPdf: () -> Unit,
    onPrint: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceWhite,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, BorderSoft),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.examName,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${result.studentName} • ${result.className}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
                StatusBadge(
                    text = "#${result.position} • ${result.grade}",
                    textColor = if (result.position in 1L..3L) AmberDark else NavyPrimary,
                    backgroundColor = if (result.position in 1L..3L) AmberBackground else BlueSurface
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MiniMetricBox(
                    label = strings.totalMarks,
                    value = "${result.totalObtained.toInt()}/${result.totalMax.toInt()}",
                    color = NavyPrimary,
                    modifier = Modifier.weight(1f)
                )
                MiniMetricBox(
                    label = strings.averageLabel,
                    value = "${String.format(Locale.US, "%.1f", result.percentage)}%",
                    color = GreenAccent,
                    modifier = Modifier.weight(1f)
                )
                MiniMetricBox(
                    label = strings.positionLabel,
                    value = "#${result.position}",
                    color = AmberDark,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                VibrantGradientButton(
                    text = strings.previewReport,
                    icon = Icons.Default.Visibility,
                    onClick = onPreview,
                    modifier = Modifier.weight(1.2f)
                )
                VibrantTintedButton(
                    text = "PDF",
                    icon = Icons.Default.Download,
                    onClick = onDownloadPdf,
                    tintColor = GreenAccent,
                    containerColor = GreenBackground,
                    modifier = Modifier.weight(0.9f)
                )
                VibrantTintedButton(
                    text = strings.printReport,
                    icon = Icons.Default.Print,
                    onClick = onPrint,
                    tintColor = NavyPrimary,
                    containerColor = BlueSurface,
                    modifier = Modifier.weight(0.9f)
                )
            }
        }
    }
}

@Composable
private fun MiniMetricBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.08f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun BeautifulReportCardView(
    school: SchoolConfig,
    student: Student,
    result: ExamResult,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.5.dp, BorderSoft),
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Curved Royal Blue & Gold Wave Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val goldWave = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(w, 0f)
                        lineTo(w, h * 0.82f)
                        quadraticTo(w * 0.5f, h * 1.06f, 0f, h * 0.78f)
                        close()
                    }
                    drawPath(goldWave, color = AmberWarning)

                    val navyWave = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(w, 0f)
                        lineTo(w, h * 0.74f)
                        quadraticTo(w * 0.5f, h * 0.98f, 0f, h * 0.70f)
                        close()
                    }
                    drawPath(
                        navyWave,
                        brush = Brush.horizontalGradient(listOf(NavyDark, NavyPrimary, NavyLight))
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.school_logo),
                        contentDescription = school.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .border(2.dp, AmberWarning, CircleShape)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = school.name.uppercase(Locale.US),
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${school.motto} • ${school.academicYear}",
                            color = BlueSurface,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Floating "EXAM RESULT REPORT" pill
                Surface(
                    color = NavyLight,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.5.dp, AmberWarning),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = (-4).dp)
                ) {
                    Text(
                        text = strings.officialResultHeader,
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(16.dp)) {
                // 3-column Top Section: Photo | Ice-Blue Info Box | Tiered Rosette Medal
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 64.dp, height = 78.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(2.dp, AmberWarning, RoundedCornerShape(10.dp))
                            .background(SurfaceSubtle),
                        contentAlignment = Alignment.Center
                    ) {
                        AvatarImage(
                            photoBase64 = student.photoUrl,
                            fallbackName = student.fullName,
                            size = 56.dp,
                            accentColor = NavyPrimary
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(BlueSurface)
                            .border(1.dp, BlueLight.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = student.fullName,
                            style = MaterialTheme.typography.titleSmall,
                            color = NavyDark,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${strings.studentIdLabel}: ${student.id}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NavyPrimary
                        )
                        Text(
                            text = "${strings.className}: ${result.className.ifBlank { student.className }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Text(
                            text = result.examName,
                            style = MaterialTheme.typography.bodySmall,
                            color = BlueSecondary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    PositionRosetteMedal(position = result.position)
                }

                Spacer(Modifier.height(14.dp))

                // Subject Marks Table
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, BorderSoft, RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(NavyPrimary)
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = strings.numberShort,
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.width(34.dp)
                        )
                        Text(
                            text = strings.subjectLabel,
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = strings.marksLabel,
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(72.dp)
                        )
                        Text(
                            text = strings.gradeLabel,
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(52.dp)
                        )
                    }

                    result.subjectMarks.entries.forEachIndexed { idx, (subject, marks) ->
                        val rowBg = if (idx % 2 == 0) SurfaceSubtle else SurfaceWhite
                        val grade = when {
                            marks >= 90 -> "A+"
                            marks >= 80 -> "A"
                            marks >= 70 -> "B"
                            marks >= 60 -> "C"
                            marks >= 50 -> "D"
                            else -> "F"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                modifier = Modifier.width(34.dp)
                            )
                            Text(
                                text = subject,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${marks.toInt()}/100",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(72.dp)
                            )
                            Box(
                                modifier = Modifier.width(52.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                StatusBadge(
                                    text = grade,
                                    textColor = if (marks >= 70) GreenAccent else AmberDark,
                                    backgroundColor = if (marks >= 70) GreenBackground else AmberBackground
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 3 Colorful Metric Cards
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MiniMetricBox(
                        label = strings.totalMarks,
                        value = "${result.totalObtained.toInt()}/${result.totalMax.toInt()}",
                        color = NavyPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    MiniMetricBox(
                        label = strings.averageLabel,
                        value = "${String.format(Locale.US, "%.1f", result.percentage)}% (${result.grade})",
                        color = GreenAccent,
                        modifier = Modifier.weight(1f)
                    )
                    MiniMetricBox(
                        label = strings.positionLabel,
                        value = "#${result.position}",
                        color = AmberDark,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Teacher's Reply Card with cursive vector signature
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceSubtle,
                    border = BorderStroke(1.dp, BorderSoft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.teacherReplyTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = NavyPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = result.teacherRemarks,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Canvas(modifier = Modifier.size(width = 76.dp, height = 34.dp)) {
                            val sig = Path().apply {
                                moveTo(4f, size.height * 0.72f)
                                cubicTo(
                                    size.width * 0.25f, size.height * 0.1f,
                                    size.width * 0.45f, size.height * 0.9f,
                                    size.width * 0.65f, size.height * 0.35f
                                )
                                cubicTo(
                                    size.width * 0.78f, size.height * 0.15f,
                                    size.width * 0.88f, size.height * 0.85f,
                                    size.width - 4f, size.height * 0.48f
                                )
                            }
                            drawPath(sig, color = NavyPrimary, style = Stroke(width = 3f, cap = StrokeCap.Round))
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Footer Date Pill & Circular Official Stamp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val today = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
                    StatusBadge(
                        text = "${strings.reportDateLabel}: $today",
                        textColor = NavyPrimary,
                        backgroundColor = BlueSurface
                    )
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .border(2.dp, NavyPrimary.copy(alpha = 0.7f), CircleShape)
                            .padding(3.dp)
                            .border(1.dp, NavyPrimary.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "IFTIN\nSEAL",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 8.sp,
                            lineHeight = 9.sp,
                            color = NavyPrimary,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Bottom Gold/Navy Wave Accent
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            ) {
                val w = size.width
                val h = size.height
                val path = Path().apply {
                    moveTo(0f, h)
                    lineTo(w, h)
                    lineTo(w, h * 0.25f)
                    quadraticTo(w * 0.5f, -h * 0.3f, 0f, h * 0.35f)
                    close()
                }
                drawPath(path, brush = Brush.horizontalGradient(listOf(NavyDark, NavyPrimary, AmberWarning)))
            }
        }
    }
}

@Composable
fun PositionRosetteMedal(position: Long) {
    val (medalColor, ribbonColor) = when (position) {
        1L -> AmberWarning to RedDanger
        2L -> Color(0xFF94A3B8) to NavyLight
        3L -> AmberDark to GreenAccent
        else -> NavyPrimary to BlueSecondary
    }
    Box(
        modifier = Modifier.size(width = 58.dp, height = 74.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = 26.dp.toPx()
            if (position in 1L..3L) {
                val leftRibbon = Path().apply {
                    moveTo(cx - 10.dp.toPx(), cy + 14.dp.toPx())
                    lineTo(cx - 17.dp.toPx(), size.height - 2.dp.toPx())
                    lineTo(cx - 7.dp.toPx(), size.height - 9.dp.toPx())
                    lineTo(cx - 1.dp.toPx(), size.height - 2.dp.toPx())
                    close()
                }
                val rightRibbon = Path().apply {
                    moveTo(cx + 10.dp.toPx(), cy + 14.dp.toPx())
                    lineTo(cx + 1.dp.toPx(), size.height - 2.dp.toPx())
                    lineTo(cx + 7.dp.toPx(), size.height - 9.dp.toPx())
                    lineTo(cx + 17.dp.toPx(), size.height - 2.dp.toPx())
                    close()
                }
                drawPath(leftRibbon, color = ribbonColor)
                drawPath(rightRibbon, color = ribbonColor)
            }
            drawCircle(color = medalColor, radius = 24.dp.toPx(), center = Offset(cx, cy))
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = 19.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx())
            )
        }
        Text(
            text = "#$position",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 17.dp)
        )
    }
}

private data class ConfettiParticle(
    val xFraction: Float,
    val speed: Float,
    val phase: Float,
    val radius: Float,
    val color: Color
)

@Composable
fun TopThreeConfettiOverlay(modifier: Modifier = Modifier) {
    val particles = remember {
        val palette = listOf(AmberWarning, GreenLight, BlueLight, RedDanger, VioletAccent, Color.White)
        List(48) {
            ConfettiParticle(
                xFraction = Random.nextFloat(),
                speed = 0.6f + Random.nextFloat() * 0.9f,
                phase = Random.nextFloat(),
                radius = 4f + Random.nextFloat() * 6f,
                color = palette[it % palette.size]
            )
        }
    }
    val infiniteTransition = rememberInfiniteTransition(label = "confetti")
    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "confetti_fall"
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        particles.forEach { p ->
            val yFrac = (p.phase + progress * p.speed) % 1f
            val x = p.xFraction * size.width + sin((yFrac * 12f).toDouble()).toFloat() * 14f
            val y = yFrac * size.height
            drawCircle(color = p.color, radius = p.radius, center = Offset(x, y))
        }
    }
}

@Composable
fun TopThreeCelebrationCard(
    position: Long,
    studentName: String,
    strings: AppStrings,
    onDismiss: () -> Unit
) {
    val medalTint = when (position) {
        1L -> AmberWarning
        2L -> Color(0xFF94A3B8)
        else -> AmberDark
    }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = SurfaceWhite,
        shadowElevation = 12.dp,
        border = BorderStroke(2.dp, medalTint),
        modifier = Modifier
            .padding(24.dp)
            .widthIn(max = 360.dp)
            .clickable(onClick = onDismiss)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PositionRosetteMedal(position = position)
            Spacer(Modifier.height(12.dp))
            Text(
                text = strings.congratsBannerForRank(position),
                style = MaterialTheme.typography.titleLarge,
                color = medalTint,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = studentName,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = strings.tapToContinue,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
    }
}

@Composable
fun StudentReportPreviewDialog(
    school: SchoolConfig,
    student: Student,
    result: ExamResult,
    strings: AppStrings,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showCelebration by remember(result.id) { mutableStateOf(result.position in 1L..3L) }

    LaunchedEffect(result.id) {
        if (result.position in 1L..3L) {
            delay(4000L)
            showCelebration = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NavyDark.copy(alpha = 0.72f))
                .systemBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (showCelebration) Modifier.blur(6.dp) else Modifier)
                    .padding(14.dp)
            ) {
                // Action toolbar
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceWhite
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = strings.close, tint = TextPrimary)
                        }
                        Text(
                            text = student.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val uri = ReportCardPdfGenerator.savePdfToDownloads(context, school, student, result, strings)
                                Toast.makeText(
                                    context,
                                    if (uri != null) "PDF saved to Downloads/IftinSchool" else "PDF ready",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        ) {
                            Icon(Icons.Default.Download, contentDescription = strings.downloadPdf, tint = GreenAccent)
                        }
                        IconButton(
                            onClick = {
                                ReportCardPdfGenerator.sharePdf(context, school, student, result, strings)
                            }
                        ) {
                            Icon(Icons.Default.Share, contentDescription = strings.sharePdf, tint = BlueSecondary)
                        }
                        IconButton(
                            onClick = {
                                ReportCardPdfGenerator.printReportCard(context, school, student, result, strings)
                            }
                        ) {
                            Icon(Icons.Default.Print, contentDescription = strings.printReport, tint = NavyPrimary)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    BeautifulReportCardView(
                        school = school,
                        student = student,
                        result = result,
                        strings = strings
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }

            AnimatedVisibility(
                visible = showCelebration,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { showCelebration = false },
                    contentAlignment = Alignment.Center
                ) {
                    TopThreeConfettiOverlay()
                    TopThreeCelebrationCard(
                        position = result.position,
                        studentName = student.fullName,
                        strings = strings,
                        onDismiss = { showCelebration = false }
                    )
                }
            }
        }
    }
}

@Composable
fun BeautifulFeeReceiptView(
    school: SchoolConfig,
    payment: FeePayment,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val isPaid = payment.status == "PAID"
    val statusColor = when (payment.status) {
        "PAID" -> GreenAccent
        "PARTIALLY_PAID" -> AmberDark
        else -> RedDanger
    }
    val statusBg = when (payment.status) {
        "PAID" -> GreenBackground
        "PARTIALLY_PAID" -> AmberBackground
        else -> RedBackground
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.5.dp, BorderSoft),
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(NavyDark, NavyPrimary)))
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.school_logo),
                        contentDescription = school.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, AmberWarning, CircleShape)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = school.name.uppercase(Locale.US),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.officialReceiptTitle,
                            color = AmberWarning,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(strings.receiptNo, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            text = payment.receiptNo.ifBlank { "-" },
                            style = MaterialTheme.typography.titleMedium,
                            color = NavyPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    StatusBadge(
                        text = strings.paymentStatusLabel(payment.status),
                        textColor = statusColor,
                        backgroundColor = statusBg
                    )
                }

                HorizontalDivider(color = BorderSoft)

                ReceiptRow(strings.fullName, "${payment.studentName} (${payment.studentId})")
                ReceiptRow(strings.className, payment.className)
                ReceiptRow(strings.feeName, payment.feeName)
                ReceiptRow(strings.attendanceDate, payment.paymentDate.ifBlank { "-" })

                HorizontalDivider(color = BorderSoft)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MiniMetricBox(
                        label = strings.totalBilled,
                        value = "$${String.format(Locale.US, "%.2f", payment.amount)}",
                        color = NavyPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    MiniMetricBox(
                        label = strings.amountPaid,
                        value = "$${String.format(Locale.US, "%.2f", payment.amountPaid)}",
                        color = GreenAccent,
                        modifier = Modifier.weight(1f)
                    )
                    MiniMetricBox(
                        label = strings.balanceLabel,
                        value = "$${String.format(Locale.US, "%.2f", payment.balance)}",
                        color = if (payment.balance > 0) RedDanger else GreenAccent,
                        modifier = Modifier.weight(1f)
                    )
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .border(2.dp, statusColor, CircleShape)
                            .padding(4.dp)
                            .border(1.dp, statusColor.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isPaid) "PAID\nSEAL" else "PARTIAL\nSEAL",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            lineHeight = 10.sp,
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceiptRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun FeeReceiptPreviewDialog(
    school: SchoolConfig,
    payment: FeePayment,
    strings: AppStrings,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NavyDark.copy(alpha = 0.72f))
                .systemBarsPadding()
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(shape = RoundedCornerShape(14.dp), color = SurfaceWhite) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = strings.close)
                        }
                        Text(
                            text = payment.receiptNo.ifBlank { strings.viewReceipt },
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val uri = FeeReceiptPdfGenerator.saveReceiptToDownloads(context, school, payment, strings)
                                Toast.makeText(
                                    context,
                                    if (uri != null) "Receipt PDF saved to Downloads/IftinSchool" else "PDF ready",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        ) {
                            Icon(Icons.Default.Download, contentDescription = strings.downloadPdf, tint = GreenAccent)
                        }
                        IconButton(
                            onClick = {
                                FeeReceiptPdfGenerator.shareReceipt(context, school, payment, strings)
                            }
                        ) {
                            Icon(Icons.Default.Share, contentDescription = strings.sharePdf, tint = BlueSecondary)
                        }
                        IconButton(
                            onClick = {
                                FeeReceiptPdfGenerator.printReceipt(context, school, payment, strings)
                            }
                        ) {
                            Icon(Icons.Default.Print, contentDescription = strings.printReport, tint = NavyPrimary)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    BeautifulFeeReceiptView(school = school, payment = payment, strings = strings)
                }
            }
        }
    }
}
