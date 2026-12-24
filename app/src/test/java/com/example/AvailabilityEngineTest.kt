package com.example

import com.example.data.AvailabilityEngine
import com.example.data.Doctor
import com.example.data.SlotLock
import com.example.data.SlotStatus
import com.example.data.formatCurrencyMinor
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class AvailabilityEngineTest {

    private val demoDoctor = Doctor(
        id = "doc_1",
        tenantId = "t1",
        adminUid = "admin",
        branchIds = listOf("br_1"),
        publicName = "Dr. Sample",
        workStartHour = 9L,
        workEndHour = 12L,
        slotDurationMinutes = 30L,
        bufferMinutes = 0L,
    )

    @Test
    fun `computeSlots respects duration, booked locks, blocked locks, and expired holds`() {
        val now = 1_700_000_000_000L
        val locks = listOf(
            SlotLock(
                id = AvailabilityEngine.buildSlotKey("doc_1", "br_1", "2026-12-25", "09:00"),
                doctorId = "doc_1", branchId = "br_1", dateIso = "2026-12-25", timeSlot = "09:00",
                status = "booked", holderUserId = "user_a",
            ),
            SlotLock(
                id = AvailabilityEngine.buildSlotKey("doc_1", "br_1", "2026-12-25", "09:30"),
                doctorId = "doc_1", branchId = "br_1", dateIso = "2026-12-25", timeSlot = "09:30",
                status = "held", holderUserId = "user_b", holdExpiresAt = Timestamp(Date(now + 120_000L)),
            ),
            SlotLock(
                id = AvailabilityEngine.buildSlotKey("doc_1", "br_1", "2026-12-25", "10:00"),
                doctorId = "doc_1", branchId = "br_1", dateIso = "2026-12-25", timeSlot = "10:00",
                status = "held", holderUserId = "user_c", holdExpiresAt = Timestamp(Date(now - 10_000L)),
            ),
            SlotLock(
                id = AvailabilityEngine.buildSlotKey("doc_1", "br_1", "2026-12-25", "10:30"),
                doctorId = "doc_1", branchId = "br_1", dateIso = "2026-12-25", timeSlot = "10:30",
                status = "blocked", holderUserId = "admin",
            ),
        )

        val slots = AvailabilityEngine.computeSlots(demoDoctor, "br_1", "2026-12-25", locks, "user_me", now)
        assertEquals(6, slots.size)
        assertEquals(SlotStatus.BOOKED, slots[0].status)
        assertFalse(AvailabilityEngine.canUserBookSlot(slots[0], "user_me", now))

        assertEquals(SlotStatus.HELD, slots[1].status)
        assertFalse(AvailabilityEngine.canUserBookSlot(slots[1], "user_me", now))
        assertTrue(AvailabilityEngine.canUserBookSlot(slots[1], "user_b", now))

        // Expired hold becomes bookable again!
        assertEquals(SlotStatus.AVAILABLE, slots[2].status)
        assertTrue(AvailabilityEngine.canUserBookSlot(slots[2], "user_me", now))

        assertEquals(SlotStatus.BLOCKED, slots[3].status)
        assertFalse(AvailabilityEngine.canUserBookSlot(slots[3], "user_me", now))

        assertEquals(SlotStatus.AVAILABLE, slots[4].status)
        assertEquals(SlotStatus.AVAILABLE, slots[5].status)
    }

    @Test
    fun `bufferMinutes spaces slot start times accurately`() {
        val buffered = demoDoctor.copy(workStartHour = 9L, workEndHour = 11L, slotDurationMinutes = 30L, bufferMinutes = 10L)
        val slots = AvailabilityEngine.computeSlots(buffered, "br_1", "2026-12-25", emptyList(), "u1")
        // 09:00-09:30, 09:40-10:10, 10:20-10:50
        assertEquals(listOf("09:00", "09:40", "10:20"), slots.map { it.timeSlot })
    }

    @Test
    fun `formatCurrencyMinor renders INR integer paise cleanly`() {
        assertEquals("₹999", formatCurrencyMinor(99900L, "INR"))
        assertEquals("₹1,999", formatCurrencyMinor(199900L, "INR"))
        assertEquals("₹4,999.50", formatCurrencyMinor(499950L, "INR"))
    }
}
