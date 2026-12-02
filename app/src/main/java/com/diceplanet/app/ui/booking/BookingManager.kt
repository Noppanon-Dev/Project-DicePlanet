package com.diceplanet.app.ui.booking

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.random.Random

object BookingManager {

    var currentBooking: BookingData? = null
        private set

    private val database = FirebaseDatabase.getInstance(
        "https://project-diceplanet-default-rtdb.asia-southeast1.firebasedatabase.app/"
    ).reference

    private data class LockRequest(
        val dateKey: String,
        val tableId: String,
        val timeSlot: String
    )

    // =========================
    // CREATE BOOKING
    // =========================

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

        if (selectedTable.isEmpty()) {
            onComplete?.invoke(false, "กรุณาเลือกโต๊ะ")
            return
        }

        // เหมาทั้งวันต้องเป็นเวลาเปิดร้านถึงปิดร้าน
        val normalizedStart = if (playMode == "fullDay") {
            "15:00"
        } else {
            startTime
        }

        val normalizedEnd = if (playMode == "fullDay") {
            "22:00"
        } else {
            endTime
        }

        val lockRequests = createLockRequests(
            selectedDate = selectedDate,
            startTime = normalizedStart,
            endTime = normalizedEnd,
            selectedTables = selectedTable
        )

        if (lockRequests.isEmpty()) {
            onComplete?.invoke(false, "วันที่หรือช่วงเวลาไม่ถูกต้อง")
            return
        }

        reserveUniqueBookingId { bookingId, error ->

            if (bookingId == null) {
                onComplete?.invoke(
                    false,
                    error ?: "ไม่สามารถสร้าง Booking ID ได้"
                )
                return@reserveUniqueBookingId
            }

            val booking = BookingData(
                bookingId = bookingId,
                selectedDate = selectedDate,
                startTime = normalizedStart,
                endTime = normalizedEnd,
                selectedTable = selectedTable.distinct(),
                playerCount = playerCount,
                gameName = gameName,
                contactName = contactName,
                contactPhone = contactPhone,
                playMode = playMode,
                status = "รอการยืนยัน",
                userId = userId,
                gameId = gameId
            )

            // ล็อกโต๊ะก่อนบันทึก Booking
            acquireLocks(
                requests = lockRequests,
                bookingId = bookingId,
                userId = userId,
                onComplete = { success, lockError ->

                    if (!success) {
                        onComplete?.invoke(
                            false,
                            lockError ?: "โต๊ะหรือช่วงเวลานี้ถูกจองแล้ว"
                        )
                        return@acquireLocks
                    }

                    saveBooking(booking) { saved, saveError ->

                        if (saved) {
                            currentBooking = booking
                            onComplete?.invoke(true, null)
                        } else {
                            // บันทึก Booking ไม่สำเร็จ คืนล็อกที่ได้มา
                            releaseLocks(
                                requests = lockRequests,
                                bookingId = bookingId,
                                userId = userId
                            ) { lockReleased, lockError ->

                                val message = if (lockReleased) {
                                    saveError ?: "ไม่สามารถบันทึกการจองได้"
                                } else {
                                    "บันทึกการจองไม่สำเร็จ และคืน Lock ไม่ครบ: $lockError"
                                }

                                onComplete?.invoke(false, message)
                            }
                        }
                    }
                }
            )
        }
    }

    // =========================
    // CREATE LOCK REQUESTS
    // =========================

    private fun createLockRequests(
        selectedDate: String,
        startTime: String,
        endTime: String,
        selectedTables: List<String>
    ): List<LockRequest> {

        val dateKey = normalizeDate(selectedDate) ?: return emptyList()

        val startHour = startTimeToHour(startTime) ?: return emptyList()
        val endHour = startTimeToHour(endTime) ?: return emptyList()

        if (startHour < 15 || endHour > 22 || startHour >= endHour) {
            return emptyList()
        }

        val requests = mutableListOf<LockRequest>()

        selectedTables.distinct().sorted().forEach { tableId ->

            for (hour in startHour until endHour) {

                val timeSlot = String.format(
                    Locale.US,
                    "%02d_00",
                    hour
                )

                requests.add(
                    LockRequest(
                        dateKey = dateKey,
                        tableId = tableId,
                        timeSlot = timeSlot
                    )
                )
            }
        }

        return requests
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
                // ทดลองรูปแบบวันที่ถัดไป
            }
        }

        return null
    }

    private fun startTimeToHour(time: String): Int? {

        return try {
            val parts = time.split(":")
            if (parts.size != 2) return null

            val hour = parts[0].toInt()
            val minute = parts[1].toInt()

            if (hour !in 0..23 || minute != 0) {
                null
            } else {
                hour
            }

        } catch (_: Exception) {
            null
        }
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
    // ACQUIRE LOCKS
    // =========================

    private fun acquireLocks(
        requests: List<LockRequest>,
        bookingId: String,
        userId: String,
        onComplete: (Boolean, String?) -> Unit
    ) {

        val acquiredLocks = mutableListOf<LockRequest>()

        fun acquireNext(index: Int) {

            if (index >= requests.size) {
                onComplete(true, null)
                return
            }

            val request = requests[index]

            val lockReference = database
                .child("booking_locks")
                .child(request.dateKey)
                .child(request.tableId)
                .child(request.timeSlot)

            lockReference.runTransaction(
                object : Transaction.Handler {

                    override fun doTransaction(
                        currentData: MutableData
                    ): Transaction.Result {

                        // มีคนล็อกช่องนี้แล้ว
                        if (currentData.value != null) {
                            return Transaction.abort()
                        }

                        currentData.value = mapOf(
                            "ID_User" to userId,
                            "ID_Booking" to bookingId
                        )

                        return Transaction.success(currentData)
                    }

                    override fun onComplete(
                        error: DatabaseError?,
                        committed: Boolean,
                        currentData: DataSnapshot?
                    ) {

                        if (error == null && committed) {

                            acquiredLocks.add(request)
                            acquireNext(index + 1)

                        } else {

                            // ล็อกไม่สำเร็จ คืนล็อกก่อนหน้าทั้งหมด
                            releaseLocks(
                                requests = acquiredLocks,
                                bookingId = bookingId,
                                userId = userId
                            ) { releaseSuccess, releaseError ->

                                val message = if (releaseSuccess) {
                                    error?.message ?: "โต๊ะหรือช่วงเวลานี้ถูกจองแล้ว"
                                } else {
                                    "ไม่สามารถล็อกโต๊ะได้ และคืน Lock ไม่ครบ: $releaseError"
                                }

                                onComplete(false, message)
                            }
                        }
                    }
                },
                false
            )
        }

        acquireNext(0)
    }

    // =========================
    // RELEASE LOCKS
    // =========================

    private fun releaseLocks(
        requests: List<LockRequest>,
        bookingId: String,
        userId: String,
        onComplete: (Boolean, String?) -> Unit
    ) {

        if (requests.isEmpty()) {
            onComplete(true, null)
            return
        }

        var completedCount = 0
        val errors = mutableListOf<String>()

        requests.forEach { request ->

            val lockReference = database
                .child("booking_locks")
                .child(request.dateKey)
                .child(request.tableId)
                .child(request.timeSlot)

            lockReference.runTransaction(
                object : Transaction.Handler {

                    override fun doTransaction(
                        currentData: MutableData
                    ): Transaction.Result {

                        // ไม่มี Lock อยู่แล้ว ถือว่าปลดเรียบร้อย
                        if (currentData.value == null) {
                            return Transaction.success(currentData)
                        }

                        val currentUser = currentData
                            .child("ID_User")
                            .getValue(String::class.java)

                        val currentBooking = currentData
                            .child("ID_Booking")
                            .getValue(String::class.java)

                        // ลบเฉพาะ Lock ของ Booking และ User นี้เท่านั้น
                        if (
                            currentUser == userId &&
                            currentBooking == bookingId
                        ) {
                            currentData.value = null
                            return Transaction.success(currentData)
                        }

                        // ไม่ลบ Lock ที่เป็นของ Booking อื่น
                        return Transaction.abort()
                    }

                    override fun onComplete(
                        error: DatabaseError?,
                        committed: Boolean,
                        currentData: DataSnapshot?
                    ) {

                        if (error != null) {
                            errors.add(
                                "${request.tableId}/${request.timeSlot}: ${error.message}"
                            )
                        } else if (!committed) {
                            errors.add(
                                "${request.tableId}/${request.timeSlot}: Lock ไม่ตรงกับ Booking นี้"
                            )
                        }

                        completedCount++

                        if (completedCount == requests.size) {
                            if (errors.isEmpty()) {
                                onComplete(true, null)
                            } else {
                                onComplete(false, errors.joinToString("\n"))
                            }
                        }
                    }
                },
                false
            )
        }
    }

    // =========================
    // SAVE BOOKING
    // =========================

    private fun saveBooking(
        booking: BookingData,
        onComplete: (Boolean, String?) -> Unit
    ) {

        val bookingKey = booking.bookingId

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
            "Status" to booking.status
        )

        val availabilityData = mapOf(
            "ID_User" to booking.userId,
            "Selected_Date" to booking.selectedDate,
            "Start_Time" to booking.startTime,
            "End_Time" to booking.endTime,
            "Status" to booking.status,
            "Tables" to booking.selectedTable.associateWith { true }
        )

        database.child("bookings")
            .child(bookingKey)
            .setValue(bookingData)
            .addOnSuccessListener {

                val updates = mutableMapOf<String, Any?>()

                updates["booking_availability/$bookingKey"] =
                    availabilityData

                booking.selectedTable.forEach { tableId ->
                    updates["bookings_table/$bookingKey/$tableId"] = true
                }

                database.updateChildren(updates)
                    .addOnSuccessListener {
                        onComplete(true, null)
                    }
                    .addOnFailureListener { error ->

                        database.child("bookings")
                            .child(bookingKey)
                            .removeValue()
                            .addOnCompleteListener {

                                onComplete(
                                    false,
                                    error.message
                                        ?: "ไม่สามารถบันทึกข้อมูลโต๊ะได้"
                                )
                            }
                    }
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

        database.child("bookings")
            .orderByChild("ID_User")
            .equalTo(userId)
            .addListenerForSingleValueEvent(
                object : ValueEventListener {

                    override fun onDataChange(snapshot: DataSnapshot) {

                        val bookingSnapshots = snapshot.children.toList()

                        if (bookingSnapshots.isEmpty()) {
                            onComplete(emptyList(), null)
                            return
                        }

                        val result = mutableListOf<BookingData>()
                        var completedCount = 0
                        var hasError = false

                        bookingSnapshots.forEach { bookingSnapshot ->

                            val bookingId = bookingSnapshot
                                .child("ID_Booking")
                                .getValue(String::class.java) ?: ""

                            if (bookingId.isBlank()) {

                                completedCount++

                                if (completedCount == bookingSnapshots.size) {
                                    onComplete(result, null)
                                }

                                return@forEach
                            }

                            database.child("bookings_table")
                                .child(bookingId)
                                .addListenerForSingleValueEvent(
                                    object : ValueEventListener {

                                        override fun onDataChange(
                                            tableSnapshot: DataSnapshot
                                        ) {

                                            if (hasError) return

                                            val selectedTables =
                                                tableSnapshot.children.mapNotNull {
                                                    it.key
                                                }

                                            val booking = BookingData(
                                                bookingId = bookingId,

                                                selectedDate = bookingSnapshot
                                                    .child("Selected_Date")
                                                    .getValue(String::class.java) ?: "",

                                                startTime = bookingSnapshot
                                                    .child("Start_Time")
                                                    .getValue(String::class.java) ?: "",

                                                endTime = bookingSnapshot
                                                    .child("End_Time")
                                                    .getValue(String::class.java) ?: "",

                                                selectedTable = selectedTables,

                                                playerCount = bookingSnapshot
                                                    .child("Player_Count")
                                                    .getValue(Int::class.java) ?: 0,

                                                gameName = bookingSnapshot
                                                    .child("Game_Name")
                                                    .getValue(String::class.java) ?: "",

                                                contactName = bookingSnapshot
                                                    .child("Contact_Name")
                                                    .getValue(String::class.java) ?: "",

                                                contactPhone = bookingSnapshot
                                                    .child("Contact_Phone")
                                                    .getValue(String::class.java) ?: "",

                                                playMode = bookingSnapshot
                                                    .child("Play_Mode")
                                                    .getValue(String::class.java) ?: "hourly",

                                                status = bookingSnapshot
                                                    .child("Status")
                                                    .getValue(String::class.java) ?: "",

                                                userId = userId,

                                                gameId = bookingSnapshot
                                                    .child("ID_Game")
                                                    .getValue(String::class.java) ?: ""
                                            )

                                            result.add(booking)
                                            completedCount++

                                            if (completedCount == bookingSnapshots.size) {
                                                onComplete(result, null)
                                            }
                                        }

                                        override fun onCancelled(
                                            error: DatabaseError
                                        ) {

                                            if (hasError) return

                                            hasError = true
                                            onComplete(emptyList(), error.message)
                                        }
                                    }
                                )
                        }
                    }

                    override fun onCancelled(error: DatabaseError) {
                        onComplete(emptyList(), error.message)
                    }
                }
            )
    }

    // =========================
    // CANCEL BOOKING
    // =========================




    fun cancelBooking(
        bookingId: String,
        onComplete: (Boolean, String?) -> Unit
    ) {

        val userId = FirebaseAuth.getInstance().currentUser?.uid

        if (userId.isNullOrEmpty()) {
            onComplete(false, "กรุณาเข้าสู่ระบบก่อน")
            return
        }

        if (bookingId.isBlank()) {
            onComplete(false, "ไม่พบรหัสการจอง")
            return
        }

        // ค้นหา Booking ของผู้ใช้
        database.child("bookings")
            .orderByChild("ID_User")
            .equalTo(userId)
            .addListenerForSingleValueEvent(
                object : ValueEventListener {

                    override fun onDataChange(snapshot: DataSnapshot) {

                        val bookingSnapshot = snapshot.children
                            .firstOrNull { it.key == bookingId }

                        if (bookingSnapshot == null) {
                            onComplete(false, "ไม่พบข้อมูลการจอง")
                            return
                        }

                        val ownerId = bookingSnapshot
                            .child("ID_User")
                            .getValue(String::class.java)

                        if (ownerId != userId) {
                            onComplete(
                                false,
                                "คุณไม่มีสิทธิ์ยกเลิกการจองนี้"
                            )
                            return
                        }

                        val selectedDate = bookingSnapshot
                            .child("Selected_Date")
                            .getValue(String::class.java) ?: ""

                        val startTime = bookingSnapshot
                            .child("Start_Time")
                            .getValue(String::class.java) ?: ""

                        val endTime = bookingSnapshot
                            .child("End_Time")
                            .getValue(String::class.java) ?: ""

                        // อ่านโต๊ะที่ถูกจองก่อนลบข้อมูล Booking
                        database.child("bookings_table")
                            .child(bookingId)
                            .addListenerForSingleValueEvent(
                                object : ValueEventListener {

                                    override fun onDataChange(
                                        tableSnapshot: DataSnapshot
                                    ) {

                                        val tables = tableSnapshot.children
                                            .mapNotNull { it.key }

                                        if (tables.isEmpty()) {
                                            onComplete(
                                                false,
                                                "ไม่พบข้อมูลโต๊ะที่จอง ไม่สามารถระบุ Lock ที่ต้องปลดได้"
                                            )
                                            return
                                        }

                                        // สร้างรายการ Lock ที่ต้องปลด
                                        val lockRequests = createLockRequests(
                                            selectedDate = selectedDate,
                                            startTime = startTime,
                                            endTime = endTime,
                                            selectedTables = tables
                                        )

                                        if (lockRequests.isEmpty()) {
                                            onComplete(
                                                false,
                                                "วันที่หรือช่วงเวลาของ Booking ไม่ถูกต้อง จึงไม่สามารถปลด Lock ได้"
                                            )
                                            return
                                        }

                                        // ปลด Lock ก่อนลบข้อมูล Booking
                                        releaseLocks(
                                            requests = lockRequests,
                                            bookingId = bookingId,
                                            userId = userId
                                        ) { releaseSuccess, releaseError ->

                                            if (!releaseSuccess) {
                                                onComplete(
                                                    false,
                                                    "ไม่สามารถปลด Lock ได้:\n$releaseError"
                                                )
                                                return@releaseLocks
                                            }

                                            // ลบข้อมูล Booking หลังจากปลด Lock สำเร็จแล้ว
                                            // เก็บ booking_id_registry ไว้เพื่อป้องกัน ID ซ้ำ
                                            val updates = hashMapOf<String, Any?>(
                                                "bookings/$bookingId" to null,
                                                "bookings_table/$bookingId" to null,
                                                "booking_availability/$bookingId" to null,
                                                "booking_id_registry/$bookingId" to null
                                            )

                                            database.updateChildren(updates)
                                                .addOnSuccessListener {

                                                    if (currentBooking?.bookingId == bookingId) {
                                                        currentBooking = null
                                                    }

                                                    onComplete(true, null)
                                                }
                                                .addOnFailureListener { error ->
                                                    onComplete(
                                                        false,
                                                        "ปลด Lock สำเร็จแล้ว แต่ลบข้อมูล Booking ไม่สำเร็จ: ${error.message}"
                                                    )
                                                }
                                        }
                                    }

                                    override fun onCancelled(
                                        error: DatabaseError
                                    ) {
                                        onComplete(false, error.message)
                                    }
                                }
                            )
                    }

                    override fun onCancelled(
                        error: DatabaseError
                    ) {
                        onComplete(false, error.message)
                    }
                }
            )
    }


    // =========================
    // CLEAR CURRENT BOOKING
    // =========================

    fun clearCurrentBooking() {
        currentBooking = null
    }
}