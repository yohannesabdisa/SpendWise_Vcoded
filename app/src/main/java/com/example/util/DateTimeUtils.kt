package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class WeekDayInfo(
    val isoDate: String,
    val dayShort: String,
    val dayNumber: String,
    val isToday: Boolean
)

object DateTimeUtils {
    private val addisTimeZone: TimeZone = TimeZone.getTimeZone("Africa/Addis_Ababa")
    private val isoRegex = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")

    private fun newIsoFormatter(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = addisTimeZone
            isLenient = false
        }

    private fun newDisplayDateFormatter(): SimpleDateFormat =
        SimpleDateFormat("MMM d, yyyy", Locale.US).apply {
            timeZone = addisTimeZone
        }

    private fun newHeaderDateFormatter(): SimpleDateFormat =
        SimpleDateFormat("EEEE, MMM d", Locale.US).apply {
            timeZone = addisTimeZone
        }

    fun addisCalendar(): Calendar = Calendar.getInstance(addisTimeZone, Locale.US)

    fun todayIsoDate(): String = newIsoFormatter().format(addisCalendar().time)

    fun currentMonthPrefix(): String = todayIsoDate().substring(0, 7)

    fun currentMonthRange(): Pair<String, String> {
        val cal = addisCalendar()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val start = newIsoFormatter().format(cal.time)
        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
        val end = newIsoFormatter().format(cal.time)
        return start to end
    }

    fun currentMinutesOfDay(): Long {
        val cal = addisCalendar()
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        return (hour * 60 + minute).toLong()
    }

    fun greetingForCurrentHour(): String {
        val hour = addisCalendar().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Hello"
        }
    }

    fun formatHeaderDate(): String = newHeaderDateFormatter().format(addisCalendar().time)

    fun isValidIsoDate(isoDate: String): Boolean {
        if (!isoRegex.matches(isoDate)) return false
        return try {
            newIsoFormatter().parse(isoDate) != null
        } catch (_: Exception) {
            false
        }
    }

    fun formatDisplayDate(isoDate: String): String {
        if (!isValidIsoDate(isoDate)) return isoDate
        return try {
            val date = newIsoFormatter().parse(isoDate) ?: return isoDate
            newDisplayDateFormatter().format(date)
        } catch (_: Exception) {
            isoDate
        }
    }

    fun millisToIsoDate(utcMillis: Long): String {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
            timeInMillis = utcMillis
        }
        val localCal = addisCalendar().apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return newIsoFormatter().format(localCal.time)
    }

    fun isoDateToUtcMillis(isoDate: String): Long? {
        if (!isValidIsoDate(isoDate)) return null
        return try {
            val parts = isoDate.split("-")
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
                clear()
                set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt(), 0, 0, 0)
            }
            cal.timeInMillis
        } catch (_: Exception) {
            null
        }
    }

    fun shiftIsoDate(isoDate: String, deltaDays: Int): String {
        val parsed = try {
            newIsoFormatter().parse(isoDate)
        } catch (_: Exception) {
            null
        }
        val cal = addisCalendar()
        if (parsed != null) {
            cal.time = parsed
        }
        cal.add(Calendar.DAY_OF_YEAR, deltaDays)
        return newIsoFormatter().format(cal.time)
    }

    fun weekDaysAround(anchorIsoDate: String): List<WeekDayInfo> {
        val today = todayIsoDate()
        val cal = addisCalendar()
        val parsed = try {
            newIsoFormatter().parse(anchorIsoDate)
        } catch (_: Exception) {
            null
        }
        if (parsed != null) {
            cal.time = parsed
        }
        // Align to Monday
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val offsetToMonday = when (dayOfWeek) {
            Calendar.SUNDAY -> -6
            else -> Calendar.MONDAY - dayOfWeek
        }
        cal.add(Calendar.DAY_OF_YEAR, offsetToMonday)

        val isoFmt = newIsoFormatter()
        val dayShortFmt = SimpleDateFormat("EEE", Locale.US).apply { timeZone = addisTimeZone }
        val dayNumFmt = SimpleDateFormat("d", Locale.US).apply { timeZone = addisTimeZone }

        return (0 until 7).map {
            val d = cal.time
            val iso = isoFmt.format(d)
            val info = WeekDayInfo(
                isoDate = iso,
                dayShort = dayShortFmt.format(d),
                dayNumber = dayNumFmt.format(d),
                isToday = iso == today
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
            info
        }
    }

    fun formatMinutesAsTime(totalMinutes: Long): String {
        val clamped = totalMinutes.coerceIn(0L, 1440L).toInt()
        val hour24 = (clamped / 60) % 24
        val minute = clamped % 60
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, minute, amPm)
    }

    fun formatDuration(minutes: Long): String {
        val safe = minutes.coerceAtLeast(0L)
        val hrs = safe / 60
        val mins = safe % 60
        return when {
            hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
            hrs > 0 -> "${hrs}h"
            else -> "${mins}m"
        }
    }

    fun formatEtb(amount: Double, currencyCode: String = "ETB"): String {
        val symbols = DecimalFormatSymbols(Locale.US)
        val formatter = DecimalFormat("#,##0.##", symbols)
        val absValue = kotlin.math.abs(amount)
        val formatted = formatter.format(absValue)
        return if (amount < 0) "-$formatted $currencyCode" else "$formatted $currencyCode"
    }
}
