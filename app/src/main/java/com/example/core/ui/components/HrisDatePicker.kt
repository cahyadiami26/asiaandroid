package com.example.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.Ink
import com.example.ui.theme.Ink2
import com.example.ui.theme.InputCornerShape
import com.example.ui.theme.LineStrong
import com.example.ui.theme.Muted
import com.example.ui.theme.Muted2
import com.example.ui.theme.Navy900
import com.example.ui.theme.Rose600
import com.example.ui.theme.Teal500
import com.example.ui.theme.Teal600
import com.example.ui.theme.Teal700
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val utcTimeZone: TimeZone = TimeZone.getTimeZone("UTC")
private val indonesianLocale: Locale = Locale("id", "ID")
private const val MILLIS_PER_DAY = 86_400_000L

/**
 * Converts an ISO date string ("yyyy-MM-dd") to UTC start-of-day epoch millis
 * for accurate alignment with Material 3 [DatePicker].
 */
fun isoDateToUtcMillis(dateStr: String?): Long? {
    if (dateStr.isNullOrBlank()) return null
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
            timeZone = utcTimeZone
        }
        sdf.parse(dateStr.trim().take(10))?.time
    } catch (_: Exception) {
        null
    }
}

/**
 * Converts UTC epoch millis from Material 3 [DatePicker] to ISO "yyyy-MM-dd".
 */
fun utcMillisToIsoDate(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = utcTimeZone
    }
    return sdf.format(Date(millis))
}

/**
 * Formats an ISO date ("yyyy-MM-dd") for display in Indonesian, e.g. "Rab, 30 Des 2026".
 */
fun formatDisplayDate(dateStr: String?): String {
    val millis = isoDateToUtcMillis(dateStr) ?: return ""
    val sdf = SimpleDateFormat("EEE, dd MMM yyyy", indonesianLocale).apply {
        timeZone = utcTimeZone
    }
    return sdf.format(Date(millis))
}

/**
 * Returns today's date in the device timezone as ISO "yyyy-MM-dd".
 */
fun todayIsoDate(): String {
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}

/**
 * Computes inclusive calendar day count between two ISO "yyyy-MM-dd" dates.
 * Returns null if either date is invalid or endDate is before startDate.
 */
fun calculateInclusiveDays(startDate: String?, endDate: String?): Int? {
    val startMillis = isoDateToUtcMillis(startDate) ?: return null
    val endMillis = isoDateToUtcMillis(endDate) ?: return null
    if (endMillis < startMillis) return null
    return ((endMillis - startMillis) / MILLIS_PER_DAY).toInt() + 1
}

private fun isoDateYear(dateStr: String?): Int? {
    val millis = isoDateToUtcMillis(dateStr) ?: return null
    val cal = Calendar.getInstance(utcTimeZone).apply { timeInMillis = millis }
    return cal.get(Calendar.YEAR)
}

/**
 * Reusable calendar-backed date input field using Material 3 [DatePickerDialog].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HrisDatePickerField(
    value: String,
    onDateSelected: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "Pilih tanggal",
    dialogTitle: String = "Pilih $label",
    minDate: String? = null,
    maxDate: String? = null,
    enabled: Boolean = true,
    errorText: String? = null,
    testTag: String = "date_picker_field"
) {
    var showPicker by remember { mutableStateOf(false) }

    val displayText = remember(value) { formatDisplayDate(value) }
    val borderColor = when {
        !errorText.isNullOrBlank() -> Rose600
        showPicker -> Teal500
        else -> LineStrong
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Ink2,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(InputCornerShape)
                .background(if (enabled) Color.White else Color(0xFFF3F4F6))
                .border(if (showPicker) 1.5.dp else 1.dp, borderColor, InputCornerShape)
                .testTag(testTag)
                .clickable(enabled = enabled) { showPicker = true }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = displayText.ifEmpty { placeholder },
                fontSize = 14.sp,
                fontWeight = if (displayText.isNotEmpty()) FontWeight.Medium else FontWeight.Normal,
                color = if (displayText.isNotEmpty()) Ink else Muted2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = "Buka kalender untuk $label",
                tint = if (enabled) Teal600 else Muted2,
                modifier = Modifier.size(20.dp)
            )
        }
        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                fontSize = 11.sp,
                color = Rose600,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }
    }

    if (showPicker) {
        val minMillis = remember(minDate) { isoDateToUtcMillis(minDate) }
        val maxMillis = remember(maxDate) { isoDateToUtcMillis(maxDate) }
        val minYear = remember(minDate) { isoDateYear(minDate) }
        val maxYear = remember(maxDate) { isoDateYear(maxDate) }

        val initialMillis = remember(value, minMillis, maxMillis) {
            val candidate = isoDateToUtcMillis(value) ?: isoDateToUtcMillis(todayIsoDate())
            when {
                candidate == null -> null
                minMillis != null && candidate < minMillis -> minMillis
                maxMillis != null && candidate > maxMillis -> maxMillis
                else -> candidate
            }
        }

        val selectableDates = remember(minMillis, maxMillis, minYear, maxYear) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    if (minMillis != null && utcTimeMillis < minMillis) return false
                    if (maxMillis != null && utcTimeMillis > maxMillis) return false
                    return true
                }

                override fun isSelectableYear(year: Int): Boolean {
                    if (minYear != null && year < minYear) return false
                    if (maxYear != null && year > maxYear) return false
                    return true
                }
            }
        }

        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            initialDisplayedMonthMillis = initialMillis,
            selectableDates = selectableDates
        )

        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            colors = DatePickerDefaults.colors(containerColor = Color.White),
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = datePickerState.selectedDateMillis
                        if (picked != null) {
                            onDateSelected(utcMillisToIsoDate(picked))
                        }
                        showPicker = false
                    },
                    enabled = datePickerState.selectedDateMillis != null,
                    modifier = Modifier.testTag("${testTag}_confirm")
                ) {
                    Text(
                        text = "Pilih",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (datePickerState.selectedDateMillis != null) Teal700 else Muted2
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showPicker = false },
                    modifier = Modifier.testTag("${testTag}_cancel")
                ) {
                    Text(
                        text = "Batal",
                        fontSize = 14.sp,
                        color = Muted
                    )
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        text = dialogTitle,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = Muted,
                        modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)
                    )
                },
                colors = DatePickerDefaults.colors(
                    containerColor = Color.White,
                    titleContentColor = Navy900,
                    headlineContentColor = Navy900,
                    weekdayContentColor = Muted,
                    subheadContentColor = Ink2,
                    navigationContentColor = Navy900,
                    yearContentColor = Ink,
                    currentYearContentColor = Teal700,
                    selectedYearContentColor = Color.White,
                    selectedYearContainerColor = Teal600,
                    dayContentColor = Ink,
                    disabledDayContentColor = Muted2.copy(alpha = 0.45f),
                    selectedDayContentColor = Color.White,
                    selectedDayContainerColor = Teal600,
                    todayContentColor = Teal700,
                    todayDateBorderColor = Teal600
                )
            )
        }
    }
}
