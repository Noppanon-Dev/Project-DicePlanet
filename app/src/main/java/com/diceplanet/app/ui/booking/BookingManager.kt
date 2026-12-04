package com.diceplanet.app.ui.booking

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.random.Random

object BookingManager {

    var currentBooking: BookingData? = null
        private set

    private val database = FirebaseDatabase.getInstance(
        "https://project-diceplanet-default-rtdb.asia-southeast1.firebasedatabase.app/"
    ).reference

    // =========================
    // CREATE BOOKING + CAPACITY
    // =========================

    private data class CapacityRequest(
        val dateKey: String,
        val slots: List<String>,
        val playerCount: Int,
        val maxCapacity: Int
    )

    fun createBooking(
        selectedDate: String,
        startTime: String,
        endTime: String,
        selectedTable: List<String>,
        playerCount: Int,
        gameName: String,
        contactName: String,
        contactPhone: String,
        playMode: String,
        gameId: String = "",
        onComplete: ((Boolean, String?) -> Unit)? = null
    ) {
        val userId = FirebaseAuth.getInstance().currentUser?.uid

        if (userId.isNullOrEmpty()) {
            onComplete?.invoke(false, "กรุณาเข้าสู่ระบบก่อนจอง")
            return
        }

        if (gameId.isBlank()) {
            onComplete?.invoke(false, "ไม่พบรหัสเกมที่เลือก")
            return
        }

        if (playerCount <= 0) {
            onComplete?.invoke(false, "กรุณาระบุจำนวนผู้เล่น")
            return
        }

        val dateKey = normalizeDate(selectedDate)
        if (dateKey == null) {
            onComplete?.invoke(false, "รูปแบบวันที่ไม่ถูกต้อง")
            return
        }

        database.child("store_config").get()
            .addOnSuccessListener { configSnapshot ->

                val openingTime = configSnapshot.child("Opening_Time")
                    .getValue(String::class.java).orEmpty()

                val closingTime = configSnapshot.child("Closing_Time")
                    .getValue(String::class.java).orEmpty()

                val interval = configSnapshot.child("Time_Interval")
                    .getValue(Int::class.java) ?: 0

                val maxCapacity = configSnapshot.child("Max_Capacity")
                    .getValue(Int::class.java) ?: 0

                val allowFullDay = configSnapshot.child("Allow_Full_Day")
                    .getValue(Boolean::class.java) ?: false

                if (openingTime.isBlank() || closingTime.isBlank() ||
                    interval <= 0 || maxCapacity <= 0
                ) {
                    onComplete?.invoke(
                        false,
                        "ข้อมูลเวลาเปิด-ปิดหรือความจุร้านใน store_config ไม่ถูกต้อง"
                    )
                    return@addOnSuccessListener
                }

                if (playMode == "fullDay" && !allowFullDay) {
                    onComplete?.invoke(
                        false,
                        "ร้านไม่อนุญาตให้จองแบบเต็มวัน"
                    )
                    return@addOnSuccessListener
                }

                val normalizedStart =
                    if (playMode == "fullDay") openingTime else startTime

                val normalizedEnd =
                    if (playMode == "fullDay") closingTime else endTime

                val slots = createCapacitySlots(
                    startTime = normalizedStart,
                    endTime = normalizedEnd,
                    openingTime = openingTime,
                    closingTime = closingTime,
                    intervalMinutes = interval
                )

                if (slots.isEmpty()) {
                    onComplete?.invoke(
                        false,
                        "ช่วงเวลาที่เลือกไม่ถูกต้อง หรือไม่ตรงกับช่วงเวลาที่ร้านกำหนด"
                    )
                    return@addOnSuccessListener
                }

                if (playerCount > maxCapacity) {
                    onComplete?.invoke(
                        false,
                        "จำนวนผู้เล่นเกินความจุสูงสุดของร้าน ($maxCapacity คน)"
                    )
                    return@addOnSuccessListener
                }

                reserveUniqueBookingId { bookingId, idError ->

                    if (bookingId == null) {
                        onComplete?.invoke(
                            false,
                            idError ?: "ไม่สามารถสร้าง Booking ID ได้"
                        )
                        return@reserveUniqueBookingId
                    }

                    val capacityRequest = CapacityRequest(
                        dateKey = dateKey,
                        slots = slots,
                        playerCount = playerCount,
                        maxCapacity = maxCapacity
                    )

                    reserveCapacity(capacityRequest, bookingId) { reserved, capacityError ->

                        if (!reserved) {
                            onComplete?.invoke(
                                false,
                                capacityError ?: "ไม่สามารถสำรองจำนวนที่นั่งได้"
                            )
                            return@reserveCapacity
                        }

                        val booking = BookingData(
                            bookingId = bookingId,
                            selectedDate = selectedDate,
                            startTime = normalizedStart,
                            endTime = normalizedEnd,
                            selectedTable = emptyList(),
                            playerCount = playerCount,
                            gameName = gameName,
                            contactName = contactName,
                            contactPhone = contactPhone,
                            playMode = playMode,
                            status = "รอการยืนยัน",
                            userId = userId,
                            gameId = gameId,
                            assignedTable = ""
                        )

                        saveBooking(booking, dateKey, slots) { saved, saveError ->

                            if (saved) {
                                currentBooking = booking
                                onComplete?.invoke(true, null)

                            } else {
                                releaseCapacity(
                                    dateKey,
                                    slots,
                                    bookingId
                                ) { released, releaseError ->

                                    val message = if (released) {
                                        saveError ?: "ไม่สามารถบันทึกการจองได้"
                                    } else {
                                        "บันทึกการจองไม่สำเร็จ และคืน Capacity ไม่ครบ: $releaseError"
                                    }

                                    onComplete?.invoke(false, message)
                                }
                            }
                        }
                    }
                }
            }
            .addOnFailureListener { error ->
                onComplete?.invoke(
                    false,
                    error.message ?: "อ่านการตั้งค่าร้านไม่สำเร็จ"
                )
            }
    }

    // =========================
    // GET AVAILABLE CAPACITY
    // =========================

    /**
     * ตรวจสอบจำนวนที่นั่งคงเหลือของช่วงเวลาที่เลือก
     *
     * คืนค่าจำนวนที่นั่งว่าง โดยยึด Slot ที่เหลือที่นั่งน้อยที่สุด
     * ใช้สำหรับแสดง "ว่าง X ที่" ก่อนเลือกจำนวนผู้เล่น
     */
    fun getAvailableCapacity(
        selectedDate: String,
        startTime: String,
        endTime: String,
        playMode: String,
        onComplete: (availableSeats: Int?, error: String?) -> Unit
    ) {
        if (FirebaseAuth.getInstance().currentUser == null) {
            onComplete(null, "กรุณาเข้าสู่ระบบก่อนตรวจสอบที่นั่ง")
            return
        }

        val dateKey = normalizeDate(selectedDate)

        if (dateKey == null) {
            onComplete(null, "รูปแบบวันที่ไม่ถูกต้อง")
            return
        }

        database.child("store_config").get()
            .addOnSuccessListener { configSnapshot ->

                val openingTime = configSnapshot.child("Opening_Time")
                    .getValue(String::class.java).orEmpty()

                val closingTime = configSnapshot.child("Closing_Time")
                    .getValue(String::class.java).orEmpty()

                val interval = configSnapshot.child("Time_Interval")
                    .getValue(Int::class.java) ?: 0

                val maxCapacity = configSnapshot.child("Max_Capacity")
                    .getValue(Int::class.java) ?: 0

                val allowFullDay = configSnapshot.child("Allow_Full_Day")
                    .getValue(Boolean::class.java) ?: false

                if (openingTime.isBlank() || closingTime.isBlank() ||
                    interval <= 0 || maxCapacity <= 0
                ) {
                    onComplete(
                        null,
                        "ข้อมูลเวลาเปิด-ปิดหรือความจุร้านใน store_config ไม่ถูกต้อง"
                    )
                    return@addOnSuccessListener
                }

                if (playMode == "fullDay" && !allowFullDay) {
                    onComplete(
                        null,
                        "ร้านไม่อนุญาตให้จองแบบเต็มวัน"
                    )
                    return@addOnSuccessListener
                }

                val normalizedStart =
                    if (playMode == "fullDay") openingTime else startTime

                val normalizedEnd =
                    if (playMode == "fullDay") closingTime else endTime

                val slots = createCapacitySlots(
                    startTime = normalizedStart,
                    endTime = normalizedEnd,
                    openingTime = openingTime,
                    closingTime = closingTime,
                    intervalMinutes = interval
                )

                if (slots.isEmpty()) {
                    onComplete(null, "ช่วงเวลาที่เลือกไม่ถูกต้อง")
                    return@addOnSuccessListener
                }

                database.child("booking_capacity")
                    .child(dateKey)
                    .get()
                    .addOnSuccessListener { capacitySnapshot ->

                        var maximumOccupied = 0

                        for (slot in slots) {
                            var occupied = 0

                            for (bookingEntry in capacitySnapshot.child(slot).children) {
                                occupied += bookingEntry.getValue(Int::class.java) ?: 0
                            }

                            if (occupied > maximumOccupied) {
                                maximumOccupied = occupied
                            }
                        }

                        val availableSeats =
                            (maxCapacity - maximumOccupied).coerceAtLeast(0)

                        onComplete(availableSeats, null)
                    }
                    .addOnFailureListener { error ->
                        onComplete(
                            null,
                            error.message ?: "ตรวจสอบจำนวนที่นั่งไม่สำเร็จ"
                        )
                    }
            }
            .addOnFailureListener { error ->
                onComplete(
                    null,
                    error.message ?: "อ่านการตั้งค่าร้านไม่สำเร็จ"
                )
            }
    }

    // =========================
    // TIME HELPERS
    // =========================

    private fun parseTimeToMinutes(time: String): Int? {
        return try {
            val parts = time.split(":")

            if (parts.size != 2) return null

            val hour = parts[0].toInt()
            val minute = parts[1].toInt()

            if (hour !in 0..23 || minute !in 0..59) {
                null
            } else {
                hour * 60 + minute
            }

        } catch (_: Exception) {
            null
        }
    }

    private fun createCapacitySlots(
        startTime: String,
        endTime: String,
        openingTime: String,
        closingTime: String,
        intervalMinutes: Int
    ): List<String> {

        val start = parseTimeToMinutes(startTime) ?: return emptyList()
        val end = parseTimeToMinutes(endTime) ?: return emptyList()
        val opening = parseTimeToMinutes(openingTime) ?: return emptyList()
        val closing = parseTimeToMinutes(closingTime) ?: return emptyList()

        if (
            intervalMinutes <= 0 ||
            start < opening ||
            end > closing ||
            start >= end ||
            (start - opening) % intervalMinutes != 0 ||
            (end - opening) % intervalMinutes != 0
        ) {
            return emptyList()
        }

        val slots = mutableListOf<String>()

        var minute = start

        while (minute < end) {
            val hour = minute / 60
            val min = minute % 60

            slots.add(
                String.format(Locale.US, "%02d:%02d", hour, min)
            )

            minute += intervalMinutes
        }

        return slots
    }

    private fun normalizeDate(date: String): String? {

        val formats = listOf(
            "d/M/yyyy",
            "dd/MM/yyyy",
            "yyyy-MM-dd"
        )

        for (format in formats) {
            try {
                val formatter = SimpleDateFormat(format, Locale.US)
                formatter.isLenient = false

                val parsedDate = formatter.parse(date) ?: continue

                return SimpleDateFormat(
                    "yyyy-MM-dd",
                    Locale.US
                ).format(parsedDate)

            } catch (_: Exception) {
                // ลองรูปแบบวันที่ถัดไป
            }
        }

        return null
    }

    // =========================
    // RESERVE CAPACITY
    // =========================

    /**
     * โครงสร้าง:
     * booking_capacity/{yyyy-MM-dd}/{HH:mm}/{BookingID} = จำนวนผู้เล่น
     *
     * Transaction ทำที่ระดับวันที่
     * เพื่อป้องกันการจองพร้อมกันจนเกินความจุในแต่ละ Slot
     */
    private fun reserveCapacity(
        request: CapacityRequest,
        bookingId: String,
        onComplete: (Boolean, String?) -> Unit
    ) {

        val dateReference = database
            .child("booking_capacity")
            .child(request.dateKey)

        dateReference.runTransaction(object : Transaction.Handler {

            override fun doTransaction(
                currentData: MutableData
            ): Transaction.Result {

                for (slot in request.slots) {

                    val slotData = currentData.child(slot)

                    val existing = slotData
                        .child(bookingId)
                        .getValue(Int::class.java)

                    if (existing == null) {

                        var occupied = 0

                        for (bookingEntry in slotData.children) {
                            occupied += bookingEntry.getValue(Int::class.java) ?: 0
                        }

                        if (occupied + request.playerCount > request.maxCapacity) {
                            return Transaction.abort()
                        }
                    }
                }

                for (slot in request.slots) {
                    currentData
                        .child(slot)
                        .child(bookingId)
                        .value = request.playerCount
                }

                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                currentData: DataSnapshot?
            ) {

                when {
                    error != null -> {
                        onComplete(false, error.message)
                    }

                    committed -> {
                        onComplete(true, null)
                    }

                    else -> {
                        onComplete(
                            false,
                            "ช่วงเวลาที่เลือกมีผู้จองเต็มแล้ว หรือจำนวนที่นั่งคงเหลือไม่เพียงพอ"
                        )
                    }
                }
            }
        }, false)
    }

    // =========================
    // RELEASE CAPACITY
    // =========================

    private fun releaseCapacity(
        dateKey: String,
        slots: List<String>,
        bookingId: String,
        onComplete: (Boolean, String?) -> Unit
    ) {

        val dateReference = database
            .child("booking_capacity")
            .child(dateKey)

        dateReference.runTransaction(object : Transaction.Handler {

            override fun doTransaction(
                currentData: MutableData
            ): Transaction.Result {

                for (slot in slots) {

                    currentData
                        .child(slot)
                        .child(bookingId)
                        .value = null

                    if (currentData.child(slot).childrenCount == 0L) {
                        currentData.child(slot).value = null
                    }
                }

                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                currentData: DataSnapshot?
            ) {

                if (error != null) {
                    onComplete(false, error.message)
                } else {
                    onComplete(
                        committed,
                        if (committed) null else "ไม่สามารถคืน Capacity ได้"
                    )
                }
            }
        }, false)
    }

    // =========================
    // GENERATE UNIQUE BOOKING ID
    // =========================

    private fun reserveUniqueBookingId(
        onResult: (String?, String?) -> Unit
    ) {

        val randomNumber = Random.nextInt(
            10_000_000,
            100_000_000
        )

        val bookingId = "DP$randomNumber"

        val idReference = database
            .child("booking_id_registry")
            .child(bookingId)

        idReference.runTransaction(
            object : Transaction.Handler {

                override fun doTransaction(
                    currentData: MutableData
                ): Transaction.Result {

                    if (currentData.value != null) {
                        return Transaction.abort()
                    }

                    currentData.value = true

                    return Transaction.success(currentData)
                }

                override fun onComplete(
                    error: DatabaseError?,
                    committed: Boolean,
                    currentData: DataSnapshot?
                ) {

                    if (error != null) {
                        onResult(null, error.message)
                        return
                    }

                    if (committed) {
                        onResult(bookingId, null)
                    } else {
                        reserveUniqueBookingId(onResult)
                    }
                }
            },
            false
        )
    }

    // =========================
    // SAVE BOOKING
    // =========================

    private fun saveBooking(
        booking: BookingData,
        capacityDateKey: String,
        capacitySlots: List<String>,
        onComplete: (Boolean, String?) -> Unit
    ) {

        val bookingData = mapOf(
            "ID_Booking" to booking.bookingId,
            "ID_User" to booking.userId,
            "ID_Game" to booking.gameId,
            "Game_Name" to booking.gameName,
            "Play_Mode" to booking.playMode,
            "Player_Count" to booking.playerCount,
            "Selected_Date" to booking.selectedDate,
            "Start_Time" to booking.startTime,
            "End_Time" to booking.endTime,
            "Contact_Name" to booking.contactName,
            "Contact_Phone" to booking.contactPhone,
            "Status" to booking.status,
            "Assigned_Table" to booking.assignedTable,
            "Capacity_DateKey" to capacityDateKey,
            "Capacity_Slots" to capacitySlots
        )

        database.child("bookings")
            .child(booking.bookingId)
            .setValue(bookingData)
            .addOnSuccessListener {
                onComplete(true, null)
            }
            .addOnFailureListener { error ->
                onComplete(
                    false,
                    error.message ?: "ไม่สามารถบันทึกการจองได้"
                )
            }
    }

    // =========================
    // GET USER BOOKINGS
    // =========================

    fun getUserBookings(
        onComplete: (List<BookingData>, String?) -> Unit
    ) {

        val userId = FirebaseAuth.getInstance().currentUser?.uid

        if (userId.isNullOrEmpty()) {
            onComplete(emptyList(), "กรุณาเข้าสู่ระบบก่อน")
            return
        }

        database.child("users")
            .child(userId)
            .child("ID_Role")
            .get()
            .addOnSuccessListener { roleSnapshot ->

                val isStaff =
                    roleSnapshot.getValue(String::class.java) == "Staff"

                val query = if (isStaff) {
                    database.child("bookings")
                } else {
                    database.child("bookings")
                        .orderByChild("ID_User")
                        .equalTo(userId)
                }

                query.get()
                    .addOnSuccessListener { snapshot ->

                        val result = snapshot.children.mapNotNull { item ->

                            val bookingId = item.child("ID_Booking")
                                .getValue(String::class.java)
                                ?: item.key
                                ?: return@mapNotNull null

                            val ownerId = item.child("ID_User")
                                .getValue(String::class.java)
                                .orEmpty()

                            BookingData(
                                bookingId = bookingId,

                                selectedDate = item.child("Selected_Date")
                                    .getValue(String::class.java) ?: "",

                                startTime = item.child("Start_Time")
                                    .getValue(String::class.java) ?: "",

                                endTime = item.child("End_Time")
                                    .getValue(String::class.java) ?: "",

                                selectedTable = emptyList(),

                                playerCount = item.child("Player_Count")
                                    .getValue(Int::class.java) ?: 0,

                                gameName = item.child("Game_Name")
                                    .getValue(String::class.java) ?: "",

                                contactName = item.child("Contact_Name")
                                    .getValue(String::class.java) ?: "",

                                contactPhone = item.child("Contact_Phone")
                                    .getValue(String::class.java) ?: "",

                                playMode = item.child("Play_Mode")
                                    .getValue(String::class.java) ?: "hourly",

                                status = item.child("Status")
                                    .getValue(String::class.java) ?: "",

                                userId = ownerId,

                                gameId = item.child("ID_Game")
                                    .getValue(String::class.java) ?: "",

                                assignedTable = item.child("Assigned_Table")
                                    .getValue(String::class.java) ?: ""
                            )
                        }.sortedByDescending {
                            it.selectedDate
                        }

                        onComplete(result, null)
                    }
                    .addOnFailureListener { error ->
                        onComplete(
                            emptyList(),
                            error.message ?: "โหลดรายการจองไม่สำเร็จ"
                        )
                    }
            }
            .addOnFailureListener { error ->
                onComplete(
                    emptyList(),
                    error.message ?: "ตรวจสอบสิทธิ์ผู้ใช้ไม่สำเร็จ"
                )
            }
    }

    // =========================
    // CANCEL BOOKING
    // =========================


    fun cancelBooking(
        bookingId: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        val userId = FirebaseAuth.getInstance().currentUser?.uid

        if (userId.isNullOrBlank()) {
            onComplete(false, "กรุณาเข้าสู่ระบบก่อน")
            return
        }

        if (bookingId.isBlank()) {
            onComplete(false, "ไม่พบรหัสการจอง")
            return
        }

        val bookingRef = database.child("bookings").child(bookingId)

        bookingRef.get()
            .addOnSuccessListener { snapshot ->

                if (!snapshot.exists()) {
                    onComplete(false, "ไม่พบข้อมูลการจอง")
                    return@addOnSuccessListener
                }

                val ownerId = snapshot.child("ID_User")
                    .getValue(String::class.java)

                if (ownerId != userId) {
                    onComplete(false, "คุณไม่มีสิทธิ์ยกเลิกการจองนี้")
                    return@addOnSuccessListener
                }

                val currentStatus = snapshot.child("Status")
                    .getValue(String::class.java).orEmpty()

                val dateKey = snapshot.child("Capacity_DateKey")
                    .getValue(String::class.java).orEmpty()

                val slots = snapshot.child("Capacity_Slots")
                    .children
                    .mapNotNull { it.getValue(String::class.java) }

                if (dateKey.isBlank() || slots.isEmpty()) {
                    onComplete(
                        false,
                        "ไม่พบข้อมูล Capacity_DateKey หรือ Capacity_Slots"
                    )
                    return@addOnSuccessListener
                }

                // คืน Capacity ก่อน โดยใช้ข้อมูล Slot ที่บันทึกไว้ตอนสร้าง Booking
                releaseCapacity(dateKey, slots, bookingId) { released, releaseError ->

                    if (!released) {
                        onComplete(
                            false,
                            "ไม่สามารถคืน Capacity ได้: ${releaseError ?: "Unknown error"}"
                        )
                        return@releaseCapacity
                    }

                    // เปลี่ยนสถานะเฉพาะกรณีที่ยังไม่เคยยกเลิก
                    if (currentStatus == "ยกเลิกแล้ว" ||
                        currentStatus == "Cancelled"
                    ) {
                        if (currentBooking?.bookingId == bookingId) {
                            currentBooking = null
                        }

                        onComplete(true, null)
                        return@releaseCapacity
                    }

                    bookingRef.child("Status")
                        .setValue("ยกเลิกแล้ว")
                        .addOnSuccessListener {

                            if (currentBooking?.bookingId == bookingId) {
                                currentBooking = null
                            }

                            onComplete(true, null)
                        }
                        .addOnFailureListener { error ->
                            onComplete(
                                false,
                                "คืน Capacity แล้ว แต่เปลี่ยนสถานะการจองไม่สำเร็จ: ${error.message}"
                            )
                        }
                }
            }
            .addOnFailureListener { error ->
                onComplete(
                    false,
                    error.message ?: "อ่านข้อมูลการจองไม่สำเร็จ"
                )
            }
    }

    // =========================
    // CLEAR CURRENT BOOKING
    // =========================

    fun clearCurrentBooking() {
        currentBooking = null
    }
}