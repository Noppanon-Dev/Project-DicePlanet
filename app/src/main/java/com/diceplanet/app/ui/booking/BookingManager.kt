package com.diceplanet.app.ui.booking

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import kotlin.random.Random

object BookingManager {

    var currentBooking: BookingData? = null
        private set

    private val database = FirebaseDatabase.getInstance(
        "https://project-diceplanet-default-rtdb.asia-southeast1.firebasedatabase.app/"
    ).reference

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
                startTime = startTime,
                endTime = endTime,
                selectedTable = selectedTable,
                playerCount = playerCount,
                gameName = gameName,
                contactName = contactName,
                contactPhone = contactPhone,
                playMode = playMode,
                status = "รอการยืนยัน",
                userId = userId,
                gameId = gameId
            )

            saveBooking(booking, onComplete)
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
    // SAVE BOOKING
    // =========================

    private fun saveBooking(
        booking: BookingData,
        onComplete: ((Boolean, String?) -> Unit)?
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

        // ขั้นตอนที่ 1: บันทึก Booking หลักก่อน
        database.child("bookings")
            .child(bookingKey)
            .setValue(bookingData)
            .addOnSuccessListener {

                // ขั้นตอนที่ 2: บันทึกข้อมูลโต๊ะและ Availability
                val updates = mutableMapOf<String, Any?>()

                updates["booking_availability/$bookingKey"] = availabilityData

                booking.selectedTable.forEach { tableId ->
                    updates["bookings_table/$bookingKey/$tableId"] = true
                }

                database.updateChildren(updates)
                    .addOnSuccessListener {
                        currentBooking = booking
                        onComplete?.invoke(true, null)
                    }
                    .addOnFailureListener { error ->

                        // หากบันทึกข้อมูลส่วนที่สองไม่สำเร็จ
                        // พยายามลบ Booking หลักที่สร้างไว้
                        database.child("bookings")
                            .child(bookingKey)
                            .removeValue()

                        onComplete?.invoke(
                            false,
                            error.message ?: "ไม่สามารถบันทึกข้อมูลโต๊ะได้"
                        )
                    }
            }
            .addOnFailureListener { error ->
                onComplete?.invoke(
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

        val updates = hashMapOf<String, Any?>(
            "bookings/$bookingId" to null,
            "bookings_table/$bookingId" to null,
            "booking_id_registry/$bookingId" to null,
            "booking_availability/$bookingId" to null
        )

        database.updateChildren(updates)
            .addOnSuccessListener {
                if (currentBooking?.bookingId == bookingId) {
                    currentBooking = null
                }

                onComplete(true, null)
            }
            .addOnFailureListener { error ->
                onComplete(false, error.message)
            }
    }

    // =========================
    // CLEAR CURRENT BOOKING
    // =========================

    fun clearCurrentBooking() {
        currentBooking = null
    }
}