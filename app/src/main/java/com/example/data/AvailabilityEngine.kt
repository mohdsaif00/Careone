package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Pure domain availability engine — computes bookable slots from doctor schedule,
 * branch timezone, slot duration/buffer, and authoritative SlotLock records.
 * Used identically in production UI and JVM unit tests.
 */
object AvailabilityEngine {

    fun buildSlotKey(
        doctorId: String,
        branchId: String,
        dateIso: String,
        timeSlot: String,
    ): String {
        val compactTime = timeSlot.replace(":", "")
        val clean = "${doctorId}_${branchId}_${dateIso}_${compactTime}"
        return clean.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
    }

    fun upcomingDates(
        daysCount: Int = 7,
        timezoneId: String = "Asia/Kolkata",
        nowMillis: Long = System.currentTimeMillis(),
    ): List<DateOption> {
        val tz = TimeZone.getTimeZone(timezoneId)
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
        val dayFmt = SimpleDateFormat("EEE", Locale.US).apply { timeZone = tz }
        val numFmt = SimpleDateFormat("d MMM", Locale.US).apply { timeZone = tz }
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
        val result = mutableListOf<DateOption>()
        for (i in 0 until daysCount) {
            val date = cal.time
            val label = when (i) {
                0 -> "Today"
                1 -> "Tomorrow"
                else -> dayFmt.format(date)
            }
            result += DateOption(
                dateIso = isoFmt.format(date),
                dayLabel = label,
                shortDate = numFmt.format(date),
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return result
    }

    fun computeSlots(
        doctor: Doctor,
        branchId: String,
        dateIso: String,
        locks: List<SlotLock>,
        currentUserId: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<ComputedSlot> {
        val startMin = (doctor.workStartHour.toInt().coerceIn(0, 22)) * 60
        val endMin = (doctor.workEndHour.toInt().coerceIn(1, 24)) * 60
        val duration = doctor.slotDurationMinutes.toInt().coerceIn(15, 60)
        val buffer = doctor.bufferMinutes.toInt().coerceIn(0, 30)
        val step = (duration + buffer).coerceAtLeast(15)

        val lockMap = locks.associateBy { it.id.ifBlank { buildSlotKey(it.doctorId, it.branchId, it.dateIso, it.timeSlot) } }
        val slots = mutableListOf<ComputedSlot>()

        var minute = startMin
        while (minute + duration <= endMin) {
            val hour = minute / 60
            val min = minute % 60
            val time24 = String.format(Locale.US, "%02d:%02d", hour, min)
            val display = format12Hour(hour, min)
            val slotKey = buildSlotKey(doctor.id, branchId, dateIso, time24)
            val lock = lockMap[slotKey]

            val (status, expiresMillis) = resolveLockState(lock, nowMillis)
            slots += ComputedSlot(
                slotKey = slotKey,
                dateIso = dateIso,
                timeSlot = time24,
                displayTime = display,
                status = status,
                holderUserId = lock?.holderUserId.orEmpty(),
                holdExpiresAtMillis = expiresMillis,
            )
            minute += step
        }
        return slots
    }

    fun resolveLockState(lock: SlotLock?, nowMillis: Long): Pair<SlotStatus, Long> {
        if (lock == null) return SlotStatus.AVAILABLE to 0L
        return when (lock.status) {
            "booked" -> SlotStatus.BOOKED to 0L
            "blocked" -> SlotStatus.BLOCKED to 0L
            "held" -> {
                val expMillis = lock.holdExpiresAt?.toDate()?.time ?: 0L
                if (expMillis > nowMillis) {
                    SlotStatus.HELD to expMillis
                } else {
                    SlotStatus.AVAILABLE to 0L
                }
            }
            else -> SlotStatus.AVAILABLE to 0L
        }
    }

    fun canUserBookSlot(slot: ComputedSlot, userId: String, nowMillis: Long): Boolean =
        when (slot.status) {
            SlotStatus.AVAILABLE -> true
            SlotStatus.HELD -> slot.holderUserId == userId || slot.holdExpiresAtMillis <= nowMillis
            SlotStatus.BOOKED, SlotStatus.BLOCKED -> false
            SlotStatus.RELEASED, SlotStatus.EXPIRED -> true
        }

    fun format12Hour(hour24: Int, minute: Int): String {
        val period = if (hour24 < 12) "AM" else "PM"
        val h = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%d:%02d %s", h, minute, period)
    }

    fun generateBookingReference(seed: String = System.nanoTime().toString()): String {
        val clean = seed.filter { it.isLetterOrDigit() }.uppercase(Locale.US)
        val suffix = (clean + "9A4K").takeLast(6)
        return "HC-$suffix"
    }
}

data class DateOption(
    val dateIso: String,
    val dayLabel: String,
    val shortDate: String,
)
