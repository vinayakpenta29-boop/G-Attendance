package com.attendance.app

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.time.DayOfWeek
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

data class IncentiveCutoffRule(
    val id: Long = System.currentTimeMillis(),
    val minLeaves: Double,
    val maxLeaves: Double?, // null means "and above" (open-ended upper bound)
    val incentivePercent: Double
)

private const val PREF_DB_NAME = "attendance_db"
private const val KEY_INCENTIVE_CUTOFF_RULES = "incentive_cutoff_rules"

private fun loadIncentiveCutoffRules(context: Context): List<IncentiveCutoffRule> {
    return try {
        val sp = context.getSharedPreferences(PREF_DB_NAME, Context.MODE_PRIVATE)
        val json = sp.getString(KEY_INCENTIVE_CUTOFF_RULES, null)
        if (json.isNullOrBlank()) {
            emptyList()
        } else {
            val type = object : TypeToken<List<IncentiveCutoffRule>>() {}.type
            val list: List<IncentiveCutoffRule>? = Gson().fromJson(json, type)
            list?.sortedBy { it.minLeaves } ?: emptyList()
        }
    } catch (e: Exception) {
        emptyList()
    }
}

private fun saveIncentiveCutoffRules(context: Context, rules: List<IncentiveCutoffRule>) {
    try {
        val sorted = rules.sortedBy { it.minLeaves }
        val sp = context.getSharedPreferences(PREF_DB_NAME, Context.MODE_PRIVATE)
        sp.edit().putString(KEY_INCENTIVE_CUTOFF_RULES, Gson().toJson(sorted)).commit()
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

private fun formatCompactRupee(amount: Double): String {
    return when {
        amount >= 100000.0 -> "₹%.1fL".format(amount / 100000.0)
        amount >= 1000.0 -> "₹%.0fk".format(amount / 1000.0)
        else -> "₹%.0f".format(amount)
    }
}

private fun formatPercent(value: Double): String {
    return if (value % 1.0 == 0.0) {
        "%.0f%%".format(value)
    } else {
        val trimmed = "%.2f".format(value).trimEnd('0').trimEnd('.')
        "$trimmed%"
    }
}

private fun formatLeaveCount(value: Double): String {
    return if (value % 1.0 == 0.0) "%.0f".format(value) else "%.1f".format(value)
}

private fun formatRuleRange(rule: IncentiveCutoffRule): String {
    val minStr = formatLeaveCount(rule.minLeaves)
    return if (rule.maxLeaves == null) {
        "$minStr+ Leaves"
    } else {
        "$minStr – ${formatLeaveCount(rule.maxLeaves)} Leaves"
    }
}

@Composable
fun DayWiseSalesChart(
    currentMonth: YearMonth,
    records: List<DayAttendance>,
    isLineChart: Boolean = false
) {
    val activeSalesDays = remember(records) { records.filter { it.salesAmount > 0.0 } }
    val maxSales = remember(records) { (records.maxOfOrNull { it.salesAmount } ?: 0.0).coerceAtLeast(1.0) }
    val avgActiveSales = remember(activeSalesDays) {
        if (activeSalesDays.isNotEmpty()) activeSalesDays.sumOf { it.salesAmount } / activeSalesDays.size else 0.0
    }
    val peakRecord = remember(activeSalesDays) { activeSalesDays.maxByOrNull { it.salesAmount } }

    var selectedDayNum by remember(currentMonth, activeSalesDays.size) {
        mutableStateOf(peakRecord?.dayOfMonth ?: 1)
    }

    val selectedRecord = records.firstOrNull { it.dayOfMonth == selectedDayNum }
    val selectedDayName = remember(currentMonth, selectedDayNum) {
        try {
            currentMonth.atDay(selectedDayNum).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
        } catch (e: Exception) {
            ""
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Peak & Average Summary Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFECFDF5),
                border = BorderStroke(1.dp, Color(0xFFA7F3D0))
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                    Text(
                        text = "PEAK SALE${if (peakRecord != null) " (DAY ${peakRecord.dayOfMonth})" else ""}",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF065F46)
                    )
                    Text(
                        text = "₹%.0f".format(peakRecord?.salesAmount ?: 0.0),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SuccessGreen
                    )
                }
            }

            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFEEF2FF),
                border = BorderStroke(1.dp, Color(0xFFC7D2FE))
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                    Text(
                        text = "AVG / ACTIVE DAY (${activeSalesDays.size}d)",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF3730A3)
                    )
                    Text(
                        text = "₹%.0f".format(avgActiveSales),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = BrandPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Interactive Selected Day Inspector Banner
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = Color.White,
            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Day $selectedDayNum ($selectedDayName)",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "₹%.2f".format(selectedRecord?.salesAmount ?: 0.0),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if ((selectedRecord?.salesAmount ?: 0.0) > 0.0) SuccessGreen else TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Graph Area with Y-Axis Labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(135.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            // Y-Axis Scale Labels
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(formatCompactRupee(maxSales), fontSize = 8.5.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
                Text(formatCompactRupee(maxSales / 2.0), fontSize = 8.5.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
                Text("₹0", fontSize = 8.5.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
            }

            // Interactive Bar / Line Graph Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(records) {
                        detectTapGestures { offset ->
                            if (size.width > 0 && records.isNotEmpty()) {
                                val idx = ((offset.x / size.width) * records.size)
                                    .toInt()
                                    .coerceIn(0, records.size - 1)
                                selectedDayNum = records[idx].dayOfMonth
                            }
                        }
                    }
                    .pointerInput(records) {
                        detectHorizontalDragGestures { change, _ ->
                            if (size.width > 0 && records.isNotEmpty()) {
                                val idx = ((change.position.x / size.width) * records.size)
                                    .toInt()
                                    .coerceIn(0, records.size - 1)
                                selectedDayNum = records[idx].dayOfMonth
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val count = records.size
                    if (count == 0) return@Canvas

                    val gridColor = Color(0xFFE2E8F0)
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)

                    // Horizontal Gridlines (Top, Middle, Baseline)
                    drawLine(gridColor, Offset(0f, 0f), Offset(w, 0f), strokeWidth = 1.dp.toPx(), pathEffect = dashEffect)
                    drawLine(gridColor, Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = 1.dp.toPx(), pathEffect = dashEffect)
                    drawLine(Color(0xFFCBD5E1), Offset(0f, h), Offset(w, h), strokeWidth = 1.2.dp.toPx())

                    val slotWidth = w / count.toFloat()

                    if (isLineChart) {
                        // --- LINE CHART MODE ---
                        val points = records.mapIndexed { index, dayRecord ->
                            val ratio = (dayRecord.salesAmount / maxSales).toFloat().coerceIn(0f, 1f)
                            val cx = index * slotWidth + slotWidth / 2f
                            val cy = h * (1f - ratio)
                            Offset(cx, cy)
                        }

                        if (points.isNotEmpty()) {
                            val areaPath = Path().apply {
                                moveTo(points.first().x, h)
                                points.forEach { pt -> lineTo(pt.x, pt.y) }
                                lineTo(points.last().x, h)
                                close()
                            }
                            drawPath(
                                path = areaPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        BrandPrimary.copy(alpha = 0.24f),
                                        BrandPrimary.copy(alpha = 0.02f)
                                    ),
                                    startY = 0f,
                                    endY = h
                                )
                            )

                            val linePath = Path().apply {
                                moveTo(points.first().x, points.first().y)
                                for (i in 1 until points.size) {
                                    lineTo(points[i].x, points[i].y)
                                }
                            }
                            drawPath(
                                path = linePath,
                                color = BrandPrimary,
                                style = Stroke(
                                    width = 2.4.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )

                            records.forEachIndexed { index, dayRecord ->
                                val pt = points[index]
                                val isSelected = dayRecord.dayOfMonth == selectedDayNum

                                if (isSelected) {
                                    drawLine(
                                        color = Color(0xFF10B981).copy(alpha = 0.55f),
                                        start = Offset(pt.x, 0f),
                                        end = Offset(pt.x, h),
                                        strokeWidth = 1.2.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
                                    )
                                    drawCircle(
                                        color = Color(0xFF10B981).copy(alpha = 0.25f),
                                        radius = 7.5.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = Color.White,
                                        radius = 4.8.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = Color(0xFF059669),
                                        radius = 3.4.dp.toPx(),
                                        center = pt
                                    )
                                } else if (dayRecord.salesAmount > 0.0) {
                                    drawCircle(
                                        color = Color.White,
                                        radius = 3.2.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = BrandPrimary,
                                        radius = 2.2.dp.toPx(),
                                        center = pt
                                    )
                                } else {
                                    drawCircle(
                                        color = Color(0xFFCBD5E1),
                                        radius = 1.5.dp.toPx(),
                                        center = pt
                                    )
                                }
                            }
                        }
                    } else {
                        // --- BAR CHART MODE ---
                        val barWidth = (slotWidth * 0.64f).coerceAtLeast(3f)
                        val cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())

                        records.forEachIndexed { index, dayRecord ->
                            val amount = dayRecord.salesAmount
                            val isSelected = dayRecord.dayOfMonth == selectedDayNum
                            val left = index * slotWidth + (slotWidth - barWidth) / 2f

                            if (amount > 0.0) {
                                val ratio = (amount / maxSales).toFloat().coerceIn(0.03f, 1f)
                                val barHeight = h * ratio
                                val top = h - barHeight

                                val barBrush = if (isSelected) {
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF059669), Color(0xFF10B981))
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        listOf(BrandPrimary, Color(0xFF818CF8))
                                    )
                                }

                                drawRoundRect(
                                    brush = barBrush,
                                    topLeft = Offset(left, top),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = cornerRadius
                                )
                            } else {
                                drawRoundRect(
                                    color = if (isSelected) Color(0xFF94A3B8) else Color(0xFFE2E8F0),
                                    topLeft = Offset(left, h - 3.dp.toPx()),
                                    size = Size(barWidth, 3.dp.toPx()),
                                    cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                                )
                            }
                        }
                    }

                    // Average Sales Reference Line
                    if (avgActiveSales > 0.0) {
                        val avgRatio = (avgActiveSales / maxSales).toFloat().coerceIn(0f, 1f)
                        val avgY = h * (1f - avgRatio)
                        drawLine(
                            color = WarningAmber,
                            start = Offset(0f, avgY),
                            end = Offset(w, avgY),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                        )
                    }
                }
            }
        }

        // X-Axis Day Markers
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 34.dp, top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val tickDays = listOf(1, 5, 10, 15, 20, 25, records.size)
            tickDays.forEach { d ->
                Text(
                    text = "$d",
                    fontSize = 8.5.sp,
                    color = if (d == selectedDayNum) BrandPrimary else TextSecondary,
                    fontWeight = if (d == selectedDayNum) FontWeight.Bold else FontWeight.Normal
                )
            }
        }

        // Legend Hint
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height(2.dp)
                        .background(WarningAmber)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Dashed line = Daily Avg", fontSize = 9.sp, color = TextSecondary)
            }
            Text(
                text = if (isLineChart) "Tap or slide point to inspect" else "Tap or slide bar to inspect",
                fontSize = 9.sp,
                color = BrandPrimary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun IncentiveCutoffRulesDialog(
    rules: List<IncentiveCutoffRule>,
    onDismiss: () -> Unit,
    onSaveRules: (List<IncentiveCutoffRule>) -> Unit
) {
    val sortedRules = remember(rules) { rules.sortedBy { it.minLeaves } }

    var editingRuleId by remember { mutableStateOf<Long?>(null) }
    var minLeavesInput by remember {
        mutableStateOf(
            if (sortedRules.isEmpty()) "0"
            else sortedRules.last().maxLeaves?.let { formatLeaveCount(it + 0.5) } ?: ""
        )
    }
    var maxLeavesInput by remember { mutableStateOf("") }
    var isOpenEndedMax by remember { mutableStateOf(false) }
    var percentInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun resetForm(updatedList: List<IncentiveCutoffRule>) {
        editingRuleId = null
        val sorted = updatedList.sortedBy { it.minLeaves }
        minLeavesInput = if (sorted.isEmpty()) {
            "0"
        } else {
            sorted.last().maxLeaves?.let { formatLeaveCount(it + 0.5) } ?: ""
        }
        maxLeavesInput = ""
        isOpenEndedMax = false
        percentInput = ""
        errorMessage = null
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp),
            shape = RoundedCornerShape(20.dp),
            color = CardBg,
            border = BorderStroke(1.dp, CardBorder),
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Incentive Cutoff Rules",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Set leave slabs for incentive percentage",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier
                            .size(30.dp)
                            .clickable { onDismiss() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("✕", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Divider(color = CardBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(12.dp))

                // Rule Editor Card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (editingRuleId != null) "Edit Cutoff Rule" else "Add New Cutoff Rule",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandPrimary
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = minLeavesInput,
                                onValueChange = { v ->
                                    minLeavesInput = v.filter { it.isDigit() || it == '.' }
                                    errorMessage = null
                                },
                                label = { Text("From Leaves", fontSize = 11.sp) },
                                placeholder = { Text("e.g. 0", fontSize = 11.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )

                            OutlinedTextField(
                                value = if (isOpenEndedMax) "∞" else maxLeavesInput,
                                onValueChange = { v ->
                                    maxLeavesInput = v.filter { it.isDigit() || it == '.' }
                                    errorMessage = null
                                },
                                enabled = !isOpenEndedMax,
                                label = { Text("To Leaves", fontSize = 11.sp) },
                                placeholder = { Text("e.g. 6.5", fontSize = 11.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .clickable {
                                    isOpenEndedMax = !isOpenEndedMax
                                    errorMessage = null
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isOpenEndedMax,
                                onCheckedChange = {
                                    isOpenEndedMax = it
                                    errorMessage = null
                                },
                                colors = CheckboxDefaults.colors(checkedColor = BrandPrimary)
                            )
                            Text(
                                text = "And above (no upper leave limit, e.g. 15+ leaves)",
                                fontSize = 11.sp,
                                color = TextSecondary,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        OutlinedTextField(
                            value = percentInput,
                            onValueChange = { v ->
                                percentInput = v.filter { it.isDigit() || it == '.' }
                                errorMessage = null
                            },
                            label = { Text("Incentive Rate (%)", fontSize = 11.sp) },
                            placeholder = { Text("e.g. 1 or 0.75 or 0.5 or 0", fontSize = 11.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (errorMessage != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = errorMessage!!,
                                fontSize = 11.sp,
                                color = DangerRed,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (editingRuleId != null) {
                                OutlinedButton(
                                    onClick = { resetForm(sortedRules) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cancel", fontSize = 12.sp)
                                }
                            }

                            Button(
                                onClick = {
                                    val minVal = minLeavesInput.toDoubleOrNull()
                                    val maxVal = if (isOpenEndedMax) null else maxLeavesInput.toDoubleOrNull()
                                    val pctVal = percentInput.toDoubleOrNull()

                                    when {
                                        minVal == null || minVal < 0.0 -> {
                                            errorMessage = "Enter a valid 'From Leaves' value (0 or higher)."
                                        }
                                        !isOpenEndedMax && maxVal == null -> {
                                            errorMessage = "Enter 'To Leaves' or check 'And above'."
                                        }
                                        maxVal != null && maxVal < minVal -> {
                                            errorMessage = "'To Leaves' must be greater than or equal to 'From Leaves'."
                                        }
                                        pctVal == null || pctVal < 0.0 -> {
                                            errorMessage = "Enter a valid Incentive % (0 or higher)."
                                        }
                                        else -> {
                                            val newRule = IncentiveCutoffRule(
                                                id = editingRuleId ?: System.currentTimeMillis(),
                                                minLeaves = minVal,
                                                maxLeaves = maxVal,
                                                incentivePercent = pctVal
                                            )
                                            val updatedList = if (editingRuleId != null) {
                                                sortedRules.map { if (it.id == editingRuleId) newRule else it }
                                            } else {
                                                sortedRules + newRule
                                            }
                                            onSaveRules(updatedList)
                                            resetForm(updatedList)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (editingRuleId != null) "Update Rule" else "+ Add Rule",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Active Cutoff Rules (${sortedRules.size}):",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (sortedRules.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFFFBEB),
                        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "No cutoff rules set yet.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Default 1% incentive applies until you add your company's leave slabs above.",
                                fontSize = 11.sp,
                                color = Color(0xFFB45309)
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        sortedRules.forEach { rule ->
                            val rateColor = when {
                                rule.incentivePercent <= 0.0 -> DangerRed
                                rule.incentivePercent < (sortedRules.maxOfOrNull { it.incentivePercent } ?: 1.0) -> WarningAmber
                                else -> SuccessGreen
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, CardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = formatRuleRange(rule),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "Incentive Rate: ${formatPercent(rule.incentivePercent)}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = rateColor
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(0xFFEEF2FF),
                                            border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
                                            modifier = Modifier.clickable {
                                                editingRuleId = rule.id
                                                minLeavesInput = formatLeaveCount(rule.minLeaves)
                                                isOpenEndedMax = (rule.maxLeaves == null)
                                                maxLeavesInput = rule.maxLeaves?.let { formatLeaveCount(it) } ?: ""
                                                percentInput = if (rule.incentivePercent % 1.0 == 0.0) {
                                                    "%.0f".format(rule.incentivePercent)
                                                } else {
                                                    rule.incentivePercent.toString()
                                                }
                                                errorMessage = null
                                            }
                                        ) {
                                            Text(
                                                text = "Edit",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = BrandPrimary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = DangerBg,
                                            border = BorderStroke(1.dp, Color(0xFFFECACA)),
                                            modifier = Modifier.clickable {
                                                val updated = sortedRules.filterNot { it.id == rule.id }
                                                onSaveRules(updated)
                                                if (editingRuleId == rule.id) {
                                                    resetForm(updated)
                                                }
                                            }
                                        ) {
                                            Text(
                                                text = "Delete",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = DangerRed,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Done", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

@Composable
fun ModernSalesIncentiveCard(
    currentMonth: YearMonth,
    attendanceMap: Map<String, DayAttendance>
) {
    val context = LocalContext.current
    val daysInMonth = currentMonth.lengthOfMonth()

    val records = (1..daysInMonth).map { day ->
        val dateStr = currentMonth.atDay(day).toString()
        attendanceMap[dateStr] ?: DayAttendance(dateString = dateStr, dayOfMonth = day)
    }

    val totalSales = records.sumOf { it.salesAmount }
    val salesAfterGst = totalSales * 0.95

    var absentDays = 0
    var halfDays = 0
    val weekendOrHolidayLeaveDates = mutableListOf<String>()

    for (day in 1..daysInMonth) {
        val date = currentMonth.atDay(day)
        val r = attendanceMap[date.toString()] ?: DayAttendance(dateString = date.toString(), dayOfMonth = day)
        val st = r.safeWorkStatus
        val isLeaveTaken = (st == AttendanceStatus.ABSENT || st == AttendanceStatus.HALF_DAY)

        if (st == AttendanceStatus.ABSENT) absentDays++
        if (st == AttendanceStatus.HALF_DAY) halfDays++

        if (isLeaveTaken) {
            val isWeekend = (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY)
            val isHoliday = r.isHoliday
            if (isWeekend || isHoliday) {
                val reasonType = when {
                    isHoliday -> "Holiday"
                    date.dayOfWeek == DayOfWeek.SUNDAY -> "Sun"
                    else -> "Sat"
                }
                weekendOrHolidayLeaveDates.add("$day ($reasonType)")
            }
        }
    }

    val totalLeavesTaken = absentDays + (halfDays * 0.5)

    // --- USER-CONFIGURABLE INCENTIVE CUTOFF RULES ---
    var cutoffRules by remember { mutableStateOf(loadIncentiveCutoffRules(context)) }
    var showCutoffRulesDialog by remember { mutableStateOf(false) }
    var previewWithoutCutoff by remember { mutableStateOf(false) }

    val fullIncentivePercent = remember(cutoffRules) {
        if (cutoffRules.isEmpty()) 1.0 else (cutoffRules.maxOfOrNull { it.incentivePercent } ?: 1.0)
    }

    val matchedCutoffRule = remember(cutoffRules, totalLeavesTaken) {
        cutoffRules
            .sortedBy { it.minLeaves }
            .firstOrNull { rule ->
                totalLeavesTaken >= rule.minLeaves && (rule.maxLeaves == null || totalLeavesTaken <= rule.maxLeaves)
            }
    }

    val cutoffAppliedPercent = matchedCutoffRule?.incentivePercent ?: fullIncentivePercent
    val isCutoffActive = cutoffRules.isNotEmpty() && matchedCutoffRule != null && cutoffAppliedPercent < fullIncentivePercent

    // Reset preview toggle automatically if leaves drop back into full-rate range
    LaunchedEffect(isCutoffActive) {
        if (!isCutoffActive) {
            previewWithoutCutoff = false
        }
    }

    val fullIncentiveAmount = salesAfterGst * (fullIncentivePercent / 100.0)
    val cutoffIncentiveAmount = salesAfterGst * (cutoffAppliedPercent / 100.0)

    val displayedIncentivePercent = if (!isCutoffActive || previewWithoutCutoff) {
        fullIncentivePercent
    } else {
        cutoffAppliedPercent
    }

    val effectiveIncentiveAmount = if (!isCutoffActive || previewWithoutCutoff) {
        fullIncentiveAmount
    } else {
        cutoffIncentiveAmount
    }

    // --- SCHEME FEATURE (100% UNCHANGED & UNAFFECTED BY INCENTIVE CUTOFF) ---
    val standardBaseIncentiveForScheme = salesAfterGst * 0.01
    val isLeavesWithinLimit = totalLeavesTaken <= 3.0
    val hasNoWeekendHolidayLeaves = weekendOrHolidayLeaveDates.isEmpty()

    val isSchemeEligible = isLeavesWithinLimit && hasNoWeekendHolidayLeaves
    val potentialSchemeAmount = standardBaseIncentiveForScheme / 2.0

    var previewSchemeOverride by remember { mutableStateOf(false) }

    val effectiveSchemeAmount = if (isSchemeEligible) {
        potentialSchemeAmount
    } else if (previewSchemeOverride) {
        potentialSchemeAmount
    } else {
        0.0
    }

    val grandTotalIncentive = effectiveIncentiveAmount + effectiveSchemeAmount
    var showSalesList by remember { mutableStateOf(false) }
    var showLineChart by remember { mutableStateOf(false) }

    if (showCutoffRulesDialog) {
        IncentiveCutoffRulesDialog(
            rules = cutoffRules,
            onDismiss = { showCutoffRulesDialog = false },
            onSaveRules = { updatedRules ->
                cutoffRules = updatedRules.sortedBy { it.minLeaves }
                saveIncentiveCutoffRules(context, cutoffRules)
            }
        )
    }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sales & Incentive Hub", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text("Monthly turnover & commission", fontSize = 11.sp, color = TextSecondary)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFFDF2F8),
                        border = BorderStroke(1.dp, Color(0xFFFBCFE8)),
                        modifier = Modifier.clickable { showCutoffRulesDialog = true }
                    ) {
                        Text(
                            text = if (cutoffRules.isEmpty()) "Cutoff Rules" else "Rules (${cutoffRules.size})",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFBE185D),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFEEF2FF),
                        border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
                        modifier = Modifier.clickable { showSalesList = !showSalesList }
                    ) {
                        Text(
                            text = if (showSalesList) "Hide ▲" else "Day-Wise ▼",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandPrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (showSalesList) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        val salesDays = records.filter { it.salesAmount > 0 }
                        if (salesDays.isEmpty()) {
                            Text(
                                text = "No sales logged for this month yet. Tap any date to add sales.",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (showLineChart) "Daily Sales Line Graph:" else "Daily Sales Graph:",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )

                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (showLineChart) Color(0xFFEEF2FF) else Color.White,
                                    border = BorderStroke(1.dp, if (showLineChart) BrandPrimary else Color(0xFFCBD5E1)),
                                    modifier = Modifier.clickable { showLineChart = !showLineChart }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (showLineChart) "Line Chart" else "Bar Chart",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (showLineChart) BrandPrimary else TextSecondary
                                        )
                                        Box(
                                            modifier = Modifier.height(26.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Switch(
                                                checked = showLineChart,
                                                onCheckedChange = { showLineChart = it },
                                                modifier = Modifier.graphicsLayer(scaleX = 0.78f, scaleY = 0.78f),
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = Color.White,
                                                    checkedTrackColor = BrandPrimary,
                                                    uncheckedThumbColor = Color.White,
                                                    uncheckedTrackColor = Color(0xFFCBD5E1),
                                                    uncheckedBorderColor = Color.Transparent
                                                )
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            DayWiseSalesChart(
                                currentMonth = currentMonth,
                                records = records,
                                isLineChart = showLineChart
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Divider(color = CardBorder, thickness = 1.dp)
                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "Day-Wise Sales Records:",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 150.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                salesDays.forEach { d ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Day ${d.dayOfMonth} (${currentMonth.atDay(d.dayOfMonth).dayOfWeek.name.take(3)})",
                                            fontSize = 11.5.sp,
                                            color = TextSecondary
                                        )
                                        Text(
                                            text = "₹%.2f".format(d.salesAmount),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Divider(color = CardBorder, thickness = 1.dp)
            Spacer(modifier = Modifier.height(10.dp))

            InvoiceRow("Total Monthly Sales", "₹%.2f".format(totalSales))
            InvoiceRow("Sales After 5% GST (95%)", "₹%.2f".format(salesAfterGst), isSub = true)

            // Incentive Earned Row with Cutoff Rule Status
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Incentive Earned (${formatPercent(displayedIncentivePercent)})",
                        fontSize = 13.sp,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )

                    if (cutoffRules.isNotEmpty() && matchedCutoffRule != null) {
                        Text(
                            text = when {
                                previewWithoutCutoff && isCutoffActive ->
                                    "Previewing full ${formatPercent(fullIncentivePercent)} rate (without cutoff)"
                                isCutoffActive ->
                                    "Cutoff Applied: Leaves ${formatLeaveCount(totalLeavesTaken)} (${formatRuleRange(matchedCutoffRule)} • -₹%.2f)".format(
                                        fullIncentiveAmount - cutoffIncentiveAmount
                                    )
                                else ->
                                    "Full Rate Active: Leaves ${formatLeaveCount(totalLeavesTaken)} (${formatRuleRange(matchedCutoffRule)})"
                            },
                            fontSize = 10.sp,
                            color = when {
                                previewWithoutCutoff && isCutoffActive -> BrandPrimary
                                isCutoffActive -> DangerRed
                                else -> Color(0xFF047857)
                            },
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Text(
                    text = "₹%.2f".format(effectiveIncentiveAmount),
                    fontSize = 13.sp,
                    color = if (isCutoffActive && !previewWithoutCutoff && effectiveIncentiveAmount == 0.0) DangerRed else SuccessGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Toggle shown ONLY when leaves put user into a reduced cutoff slab
            if (isCutoffActive) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFEEF2FF),
                    border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Preview Incentive Without Cutoff (${formatPercent(fullIncentivePercent)})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF312E81)
                            )
                            Text(
                                text = "Switch ON to view real incentive before leave deduction",
                                fontSize = 10.sp,
                                color = Color(0xFF4338CA)
                            )
                        }
                        Switch(
                            checked = previewWithoutCutoff,
                            onCheckedChange = { previewWithoutCutoff = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = BrandPrimary
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Divider(color = Color(0xFFF1F5F9), thickness = 1.dp)
            Spacer(modifier = Modifier.height(8.dp))

            // Scheme Bonus Section (Completely Independent & Unmodified)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Scheme Bonus (50% of Incentive)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text(
                        text = if (isSchemeEligible) {
                            "Status: Eligible (Leaves: %.1f <= 3 & No Sat/Sun/Off leaves)".format(totalLeavesTaken)
                        } else {
                            buildString {
                                append("Status: Disqualified")
                                if (!isLeavesWithinLimit) append(" (Leaves: %.1f > 3)".format(totalLeavesTaken))
                                if (weekendOrHolidayLeaveDates.isNotEmpty()) append(" (Leave on: ${weekendOrHolidayLeaveDates.joinToString(", ")})")
                            }
                        },
                        fontSize = 10.5.sp,
                        color = if (isSchemeEligible) Color(0xFF047857) else DangerRed,
                        fontWeight = FontWeight.Medium
                    )
                }

                Text(
                    text = if (isSchemeEligible || previewSchemeOverride) "+₹%.2f".format(potentialSchemeAmount) else "₹0.00",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSchemeEligible || previewSchemeOverride) SuccessGreen else Color.Gray
                )
            }

            if (!isSchemeEligible) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = WarningBg,
                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Preview Scheme Amount", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF92400E))
                            Text("Switch ON to simulate potential earnings", fontSize = 10.sp, color = Color(0xFFB45309))
                        }
                        Switch(
                            checked = previewSchemeOverride,
                            onCheckedChange = { previewSchemeOverride = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = WarningAmber
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(4.dp, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF1E1B4B),
                                Color(0xFF312E81),
                                Color(0xFF4338CA)
                            )
                        )
                    )
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "GRAND TOTAL (INCENTIVE + SCHEME)",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFC7D2FE),
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "₹%.2f".format(grandTotalIncentive),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }
            }
        }
    }
}
