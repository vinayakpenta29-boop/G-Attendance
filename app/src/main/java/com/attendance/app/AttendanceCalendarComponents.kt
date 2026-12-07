package com.attendance.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Animated "Snake Running" outline border running clockwise around Today's box.
 */
@Composable
fun Modifier.snakeRunningBorder(
    borderWidth: Dp = 2.dp,
    cornerRadius: Dp = 8.dp,
    trackColor: Color = Color(0xFFE0E7FF),
    snakeColors: List<Color> = listOf(
        Color(0xFFEF476F),
        Color(0xFFFFD166),
        Color(0xFF06D6A0),
        Color(0xFF118AB2)
    ),
    durationMillis: Int = 2200
): Modifier {
    val infiniteTransition = rememberInfiniteTransition(label = "snake_border_anim")
    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "snake_progress"
    )

    val density = LocalDensity.current
    val strokeWidthPx = with(density) { borderWidth.toPx() }
    val cornerRadiusPx = with(density) { cornerRadius.toPx() }

    val path = remember { Path() }
    val pathMeasure = remember { PathMeasure() }

    return this.drawWithContent {
        drawContent()

        val halfStroke = strokeWidthPx / 2f
        val w = size.width
        val h = size.height

        if (w > strokeWidthPx && h > strokeWidthPx) {
            path.reset()
            path.addRoundRect(
                RoundRect(
                    rect = Rect(halfStroke, halfStroke, w - halfStroke, h - halfStroke),
                    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)
                )
            )

            pathMeasure.setPath(path, false)
            val totalLength = pathMeasure.length

            if (totalLength > 0f) {
                drawPath(
                    path = path,
                    color = trackColor,
                    style = Stroke(width = strokeWidthPx)
                )

                val snakeLength = totalLength * 0.35f
                val gapLength = totalLength - snakeLength
                val phase = progress * totalLength

                drawPath(
                    path = path,
                    brush = Brush.linearGradient(
                        colors = snakeColors,
                        start = Offset(0f, 0f),
                        end = Offset(w, h)
                    ),
                    style = Stroke(
                        width = strokeWidthPx,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(
                            intervals = floatArrayOf(snakeLength, gapLength),
                            phase = phase
                        )
                    )
                )
            }
        }
    }
}

@Composable
fun ModernMonthNavigator(
    displayedMonth: YearMonth,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onResetMonth: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = CardBg,
        border = BorderStroke(1.dp, CardBorder),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPreviousMonth,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFF1F5F9))
            ) {
                Text("‹", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onResetMonth() }
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${displayedMonth.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${displayedMonth.year}",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                if (displayedMonth != YearMonth.now()) {
                    Text(
                        text = "Reset to current month",
                        fontSize = 11.sp,
                        color = BrandPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            IconButton(
                onClick = onNextMonth,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFF1F5F9))
            ) {
                Text("›", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
    }
}

@Composable
fun ModernLocationBanner(
    isLocationSet: Boolean,
    lat: Double,
    lng: Double,
    onSetGpsClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isLocationSet) SuccessBg else DangerBg,
        border = BorderStroke(1.dp, if (isLocationSet) Color(0xFFA7F3D0) else Color(0xFFFECACA)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(if (isLocationSet) SuccessGreen else DangerRed, CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (isLocationSet) "Workplace Location Locked" else "Workplace GPS Not Configured",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isLocationSet) Color(0xFF065F46) else Color(0xFF991B1B)
                    )
                    Text(
                        text = if (isLocationSet) "GPS: %.4f, %.4f".format(lat, lng) else "Auto-attendance will remain inactive",
                        fontSize = 11.sp,
                        color = if (isLocationSet) Color(0xFF047857) else Color(0xFFB91C1C)
                    )
                }
            }

            if (!isLocationSet) {
                Text(
                    text = "SET GPS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = DangerRed,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onSetGpsClick() }
                        .background(Color.White)
                        .border(1.dp, Color(0xFFFCA5A5), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun ModernCalendarCard(
    currentMonth: YearMonth,
    attendanceMap: Map<String, DayAttendance>,
    showGridLines: Boolean = false,
    onDayClick: (DayAttendance) -> Unit
) {
    val daysInMonth = currentMonth.lengthOfMonth()
    val weekDayHeaders = listOf(
        Triple("M", "सोम", Color(0xFF4F46E5)),
        Triple("T", "मंगळ", Color(0xFFE11D48)),
        Triple("W", "बुध", Color(0xFF059669)),
        Triple("T", "गुरु", Color(0xFFD97706)),
        Triple("F", "शुक्र", Color(0xFF0284C7)),
        Triple("S", "शनि", Color(0xFF7C3AED)),
        Triple("S", "रवि", Color(0xFFDC2626))
    )
    val todayString = LocalDate.now().toString()

    val firstDayOffset = currentMonth.atDay(1).dayOfWeek.value - 1
    val totalCells = firstDayOffset + daysInMonth
    val totalRows = (totalCells + 6) / 7

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CardBg,
        border = BorderStroke(1.dp, CardBorder),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                weekDayHeaders.forEach { (engDay, marathiDay, marathiColor) ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = engDay,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                        Text(
                            text = marathiDay,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            color = marathiColor,
                            maxLines = 1
                        )
                    }
                }
            }

            if (showGridLines) {
                Divider(
                    color = Color(0xFFCBD5E1),
                    thickness = 1.dp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                for (row in 0 until totalRows) {
                    if (showGridLines && row > 0) {
                        Divider(
                            color = Color(0xFFCBD5E1),
                            thickness = 1.dp,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (showGridLines) {
                                    Modifier.drawBehind {
                                        val colWidth = size.width / 7f
                                        for (c in 1 until 7) {
                                            val x = c * colWidth
                                            drawLine(
                                                color = Color(0xFFCBD5E1),
                                                start = Offset(x, 1.dp.toPx()),
                                                end = Offset(x, size.height - 1.dp.toPx()),
                                                strokeWidth = 1.dp.toPx()
                                            )
                                        }
                                    }
                                } else Modifier
                            ),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        for (col in 0 until 7) {
                            val cellIndex = row * 7 + col
                            if (cellIndex < firstDayOffset || cellIndex >= totalCells) {
                                Spacer(modifier = Modifier.weight(1f))
                            } else {
                                val dayNum = cellIndex - firstDayOffset + 1
                                val dateStr = currentMonth.atDay(dayNum).toString()
                                val record = attendanceMap[dateStr]?.let {
                                    if ((it.safeWorkStatus == AttendanceStatus.ABSENT || it.safeWorkStatus == AttendanceStatus.HALF_DAY) && it.safeDabbaStatus != DabbaStatus.ABSENT) {
                                        it.copy(dabbaStatus = DabbaStatus.ABSENT)
                                    } else {
                                        it
                                    }
                                } ?: DayAttendance(dateString = dateStr, dayOfMonth = dayNum)

                                val isToday = (dateStr == todayString)

                                ModernDayCell(
                                    day = record,
                                    isToday = isToday,
                                    onClick = { onDayClick(record) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ModernDayCell(
    day: DayAttendance,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bgColor, borderColor) = when {
        isToday -> Pair(Color(0xFFEEF2FF), BrandPrimary)
        day.safeWorkStatus == AttendanceStatus.PRESENT -> Pair(Color(0xFFF0FDF4), Color(0xFFBBF7D0))
        day.safeWorkStatus == AttendanceStatus.HALF_DAY -> Pair(Color(0xFFFFFBEB), Color(0xFFFDE68A))
        day.safeWorkStatus == AttendanceStatus.ABSENT -> Pair(Color(0xFFFEF2F2), Color(0xFFFECACA))
        day.isHoliday -> Pair(Color(0xFFFFF7ED), Color(0xFFFED7AA))
        day.isAmavasya -> Pair(Color(0xFFFAF5FF), Color(0xFFE9D5FF))
        else -> Pair(Color(0xFFFAFAFA), Color(0xFFF1F5F9))
    }

    val cellModifier = if (isToday) {
        modifier
            .padding(2.5.dp)
            .snakeRunningBorder(
                borderWidth = 2.dp,
                cornerRadius = 8.dp,
                trackColor = Color(0xFFE0E7FF),
                snakeColors = listOf(
                    Color(0xFFEF476F),
                    Color(0xFFFFD166),
                    Color(0xFF06D6A0),
                    Color(0xFF118AB2)
                ),
                durationMillis = 2200
            )
            .clickable { onClick() }
    } else {
        modifier
            .padding(2.5.dp)
            .clickable { onClick() }
    }

    Surface(
        modifier = cellModifier,
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = if (isToday) null else BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp, horizontal = 1.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isToday) {
                Text(
                    text = "TODAY",
                    fontSize = 7.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = BrandPrimary
                )
            } else if (day.isHoliday) {
                Text(
                    text = "HOLIDAY",
                    fontSize = 6.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFEA580C),
                    maxLines = 1
                )
            } else if (day.isAmavasya) {
                Text(
                    text = "AMAVASYA",
                    fontSize = 5.2.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AmavasyaPurple,
                    maxLines = 1
                )
            } else {
                Spacer(modifier = Modifier.height(9.dp))
            }

            Text(
                text = "${day.dayOfMonth}",
                fontSize = 12.sp,
                fontWeight = if (isToday || day.isHoliday || day.isAmavasya) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = when {
                    isToday -> BrandPrimary
                    day.isAmavasya -> AmavasyaPurple
                    else -> TextPrimary
                }
            )

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        when (day.safeWorkStatus) {
                            AttendanceStatus.PRESENT -> SuccessGreen
                            AttendanceStatus.HALF_DAY -> WarningAmber
                            AttendanceStatus.ABSENT -> DangerRed
                            else -> Color(0xFFE2E8F0)
                        }
                    )
                    .padding(horizontal = 4.dp, vertical = 0.5.dp)
            ) {
                Text(
                    text = "W: ${day.safeWorkStatus.code}",
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (day.safeWorkStatus == AttendanceStatus.NOT_MARKED) Color.DarkGray else Color.White
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "D: ${day.safeDabbaStatus.code}",
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    day.safeDabbaStatus.isAbsent -> DangerRed
                    day.safeDabbaStatus == DabbaStatus.PRESENT -> SuccessGreen
                    else -> Color(0xFF94A3B8)
                }
            )
        }
    }
}
