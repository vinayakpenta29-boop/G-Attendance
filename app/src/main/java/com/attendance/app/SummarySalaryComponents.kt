package com.attendance.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.YearMonth

@Composable
fun ModernSummaryDashboard(
    currentMonth: YearMonth,
    attendanceMap: Map<String, DayAttendance>
) {
    val daysInMonth = currentMonth.lengthOfMonth()
    val records = (1..daysInMonth).map { day ->
        val dateStr = currentMonth.atDay(day).toString()
        val r = attendanceMap[dateStr] ?: DayAttendance(dateString = dateStr, dayOfMonth = day)
        if ((r.safeWorkStatus == AttendanceStatus.ABSENT || r.safeWorkStatus == AttendanceStatus.HALF_DAY) && r.safeDabbaStatus != DabbaStatus.ABSENT) {
            r.copy(dabbaStatus = DabbaStatus.ABSENT)
        } else {
            r
        }
    }

    val absentDays = records.filter { it.safeWorkStatus == AttendanceStatus.ABSENT }
    val halfDays = records.filter { it.safeWorkStatus == AttendanceStatus.HALF_DAY }
    val holidayDays = records.filter { it.isHoliday }
    val amavasyaDays = records.filter { it.isAmavasya }
    val totalLeaves = absentDays.size + (halfDays.size * 0.5)

    val dabbaA = records.filter { it.safeDabbaStatus == DabbaStatus.ABSENT }
    val dabbaG = records.filter { it.safeDabbaStatus == DabbaStatus.G }
    val dabbaD = records.filter { it.safeDabbaStatus == DabbaStatus.D }
    val dabbaL = records.filter { it.safeDabbaStatus == DabbaStatus.L }
    val totalDabbaAbsent = dabbaA.size + dabbaG.size + dabbaD.size + dabbaL.size

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CardBg,
        border = BorderStroke(1.dp, CardBorder),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Monthly Performance Metrics",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = "Leaves tracking and allowance overview",
                fontSize = 11.sp,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricCard(
                    title = "Absent",
                    value = "${absentDays.size} Days",
                    dates = if (absentDays.isEmpty()) "None" else absentDays.joinToString(",") { "${it.dayOfMonth}" },
                    color = DangerRed,
                    bgColor = DangerBg,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = "Half-Days",
                    value = "${halfDays.size} Days",
                    dates = if (halfDays.isEmpty()) "None" else halfDays.joinToString(",") { "${it.dayOfMonth}" },
                    color = WarningAmber,
                    bgColor = WarningBg,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = "Leaves Taken",
                    value = "%.1f Days".format(totalLeaves),
                    dates = if (totalLeaves > 4) "Deduction (${totalLeaves - 4}d)" else "Free Limit: 4",
                    color = if (totalLeaves > 4) DangerRed else SuccessGreen,
                    bgColor = if (totalLeaves > 4) DangerBg else SuccessBg,
                    modifier = Modifier.weight(1f)
                )
            }

            if (holidayDays.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFFFF7ED),
                    border = BorderStroke(1.dp, Color(0xFFFED7AA)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🎉", fontSize = 12.sp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Holidays Marked (${holidayDays.size}):",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFC2410C)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = holidayDays.joinToString(" • ") {
                                val name = it.safeHolidayName
                                if (name != "Holiday") "${it.dayOfMonth} ($name)" else "${it.dayOfMonth}"
                            },
                            fontSize = 11.sp,
                            color = Color(0xFF9A3412),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (amavasyaDays.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFFAF5FF),
                    border = BorderStroke(1.dp, Color(0xFFE9D5FF)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🌑", fontSize = 12.sp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Amavasya Marked (${amavasyaDays.size}):",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmavasyaPurple
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = amavasyaDays.joinToString(" • ") {
                                val name = it.safeAmavasyaName
                                if (name != "Amavasya") "${it.dayOfMonth} ($name)" else "${it.dayOfMonth}"
                            },
                            fontSize = 11.sp,
                            color = Color(0xFF6B21A8),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Divider(color = CardBorder, thickness = 1.dp)
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Dabba Absents by Category (₹900/mo)",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DabbaMiniBadge("A", dabbaA.size, modifier = Modifier.weight(1f))
                DabbaMiniBadge("G", dabbaG.size, modifier = Modifier.weight(1f))
                DabbaMiniBadge("D", dabbaD.size, modifier = Modifier.weight(1f))
                DabbaMiniBadge("L", dabbaL.size, modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFF1F5F9),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Total Dabba Absents (A+G+D+L)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Text(
                        text = "$totalDabbaAbsent Days",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (totalDabbaAbsent > 0) DangerRed else SuccessGreen
                    )
                }
            }
        }
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    dates: String,
    color: Color,
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(1.dp, color.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = title, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = value, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = color)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = dates,
                fontSize = 9.sp,
                maxLines = 1,
                color = color.copy(alpha = 0.8f),
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun DabbaMiniBadge(code: String, count: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("\"$code\"", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
            Text(
                text = "$count",
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (count > 0) DangerRed else TextPrimary
            )
        }
    }
}

@Composable
fun ModernSalaryInvoiceCard(report: SalaryReport) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CardBg,
        border = BorderStroke(1.dp, CardBorder),
        shadowElevation = 3.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Salary Breakdown", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text("Based on verified attendance", fontSize = 11.sp, color = TextSecondary)
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFFF1F5F9),
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Text(
                        "${report.totalMonthDays} Days",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Divider(color = CardBorder, thickness = 1.dp)
            Spacer(modifier = Modifier.height(10.dp))

            InvoiceRow("Net Monthly Salary", "₹%.2f".format(report.netMonthlySalary))
            InvoiceRow("Per Day Salary Rate", "₹%.2f".format(report.perDaySalary), isSub = true)
            InvoiceRow("Leaves Taken (Free: 4)", "%.1f Days".format(report.leaveDaysTaken), isSub = true)

            if (report.leaveBonus > 0) {
                InvoiceRow("Leaves Bonus (Unused Free Days)", "+₹%.2f".format(report.leaveBonus), color = SuccessGreen)
            } else if (report.leaveDeduction > 0) {
                InvoiceRow("Leaves Deduction (> 4 Days)", "-₹%.2f".format(report.leaveDeduction), color = DangerRed)
            }

            if (report.fifthMondayBonus > 0) {
                InvoiceRow("5th Monday Extra Day Bonus", "+₹%.2f".format(report.fifthMondayBonus), color = SuccessGreen)
            }

            if (report.schemeBonus > 0) {
                InvoiceRow("Company Scheme Bonus", "+₹%.2f".format(report.schemeBonus), color = SuccessGreen)
            }

            InvoiceRow("Dabba Allowance (Monthly)", "+₹%.2f".format(report.dabbaAllowance), color = SuccessGreen)
            InvoiceRow("Net Dabba Payable (After Missed Days)", "₹%.2f".format(report.netDabbaEarned), isSub = true)

            Spacer(modifier = Modifier.height(6.dp))
            Divider(color = Color(0xFFF1F5F9), thickness = 1.dp)
            Spacer(modifier = Modifier.height(6.dp))

            InvoiceRow("Professional Tax (PT)", "-₹%.2f".format(report.professionalTax), color = DangerRed)

            if (report.pfDeduction > 0) {
                InvoiceRow("Provident Fund (PF)", "-₹%.2f".format(report.pfDeduction), color = DangerRed)
            }

            InvoiceRow("Medical Fund", "-₹%.2f".format(report.medicalDeduction), color = DangerRed)
            InvoiceRow("Dabba Deduction (${report.dabbaAbsentDays} Days Missed)", "-₹%.2f".format(report.dabbaDeduction), color = DangerRed)

            Spacer(modifier = Modifier.height(10.dp))
            Divider(color = CardBorder, thickness = 1.dp)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Total Monthly Deductions", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Text("-₹%.2f".format(report.totalDeduction), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = DangerRed)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF064E3B),
                                Color(0xFF047857),
                                Color(0xFF059669)
                            )
                        )
                    )
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "GRAND TOTAL NET PAYOUT",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFA7F3D0),
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "₹%.2f".format(report.grandTotalSalary),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        letterSpacing = (-0.5).sp
                    )
                }
            }
        }
    }
}

@Composable
fun InvoiceRow(
    label: String,
    value: String,
    color: Color = TextPrimary,
    isSub: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = if (isSub) 12.sp else 13.sp,
            color = if (isSub) TextSecondary else TextPrimary,
            fontWeight = if (isSub) FontWeight.Normal else FontWeight.Medium
        )
        Text(
            text = value,
            fontSize = if (isSub) 12.sp else 13.sp,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
    }
}
