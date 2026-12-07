package com.diceplanet.app.ui.booking

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.diceplanet.app.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class StaffBookingDetailFragment : Fragment() {

    private var bookingId: String = ""

    private lateinit var tvBookingId: TextView
    private lateinit var tvCustomerName: TextView
    private lateinit var tvCustomerPhone: TextView
    private lateinit var tvUserId: TextView
    private lateinit var tvBookingDate: TextView
    private lateinit var tvBookingTime: TextView
    private lateinit var tvPlayerCount: TextView
    private lateinit var tvGameName: TextView
    private lateinit var tvBookingStatus: TextView
    private lateinit var tvMessage: TextView
    private lateinit var etAssignedTable: EditText
    private lateinit var btnSaveAssignedTable: Button

    private val database = FirebaseDatabase.getInstance(
        "https://project-diceplanet-default-rtdb.asia-southeast1.firebasedatabase.app/"
    ).reference

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bookingId = arguments?.getString("bookingId").orEmpty()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(
            R.layout.fragment_staff_booking_detail,
            container,
            false
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        tvBookingId = view.findViewById(R.id.tvStaffBookingId)
        tvCustomerName = view.findViewById(R.id.tvStaffCustomerName)
        tvCustomerPhone = view.findViewById(R.id.tvStaffCustomerPhone)
        tvUserId = view.findViewById(R.id.tvStaffUserId)
        tvBookingDate = view.findViewById(R.id.tvStaffBookingDate)
        tvBookingTime = view.findViewById(R.id.tvStaffBookingTime)
        tvPlayerCount = view.findViewById(R.id.tvStaffPlayerCount)
        tvGameName = view.findViewById(R.id.tvStaffGameName)
        tvBookingStatus = view.findViewById(R.id.tvStaffBookingStatus)
        tvMessage = view.findViewById(R.id.tvStaffBookingMessage)
        etAssignedTable = view.findViewById(R.id.etAssignedTable)
        btnSaveAssignedTable = view.findViewById(R.id.btnSaveAssignedTable)

        if (bookingId.isBlank()) {
            showMessage("ไม่พบ Booking ID")
            btnSaveAssignedTable.isEnabled = false
            return
        }

        loadBooking()

        btnSaveAssignedTable.setOnClickListener {
            val tableName = etAssignedTable.text.toString().trim()

            if (tableName.isBlank()) {
                etAssignedTable.error = "กรุณาระบุโต๊ะ"
                return@setOnClickListener
            }

            saveAssignedTable(tableName)
        }
    }

    // โหลดรายละเอียดการจอง
    private fun loadBooking() {
        showMessage("กำลังโหลดข้อมูลการจอง...")
        btnSaveAssignedTable.isEnabled = false

        database.child("bookings")
            .child(bookingId)
            .get()
            .addOnSuccessListener { snapshot ->

                if (!isAdded) return@addOnSuccessListener

                if (!snapshot.exists()) {
                    showMessage("ไม่พบข้อมูลการจอง")
                    return@addOnSuccessListener
                }

                val customerName =
                    snapshot.child("Contact_Name").getValue(String::class.java).orEmpty()

                val customerPhone =
                    snapshot.child("Contact_Phone").getValue(String::class.java).orEmpty()

                val userId =
                    snapshot.child("ID_User").getValue(String::class.java).orEmpty()

                val selectedDate =
                    snapshot.child("Selected_Date").getValue(String::class.java).orEmpty()

                val startTime =
                    snapshot.child("Start_Time").getValue(String::class.java).orEmpty()

                val endTime =
                    snapshot.child("End_Time").getValue(String::class.java).orEmpty()

                val playMode =
                    snapshot.child("Play_Mode").getValue(String::class.java).orEmpty()

                val playerCount =
                    snapshot.child("Player_Count").getValue(Int::class.java) ?: 0

                val gameName =
                    snapshot.child("Game_Name").getValue(String::class.java).orEmpty()

                val status =
                    snapshot.child("Status").getValue(String::class.java).orEmpty()

                val assignedTable =
                    snapshot.child("Assigned_Table").getValue(String::class.java).orEmpty()

                tvBookingId.text = "Booking ID: $bookingId"
                tvCustomerName.text = "ชื่อลูกค้า: ${customerName.ifBlank { "-" }}"
                tvCustomerPhone.text = "เบอร์ติดต่อ: ${customerPhone.ifBlank { "-" }}"
                tvUserId.text = "User ID: ${userId.ifBlank { "-" }}"
                tvBookingDate.text = "วันที่: ${selectedDate.ifBlank { "-" }}"

                tvBookingTime.text = if (playMode == "fullDay") {
                    "เวลา: เหมาวัน"
                } else {
                    "เวลา: $startTime - $endTime"
                }

                tvPlayerCount.text = "จำนวนผู้เล่น: $playerCount คน"
                tvGameName.text = "บอร์ดเกม: ${gameName.ifBlank { "-" }}"
                tvBookingStatus.text = "สถานะ: ${status.ifBlank { "-" }}"

                etAssignedTable.setText(assignedTable)

                showMessage(
                    if (assignedTable.isBlank()) {
                        "รายการนี้ยังไม่ได้จัดโต๊ะ"
                    } else {
                        "โต๊ะที่จัดไว้: $assignedTable"
                    }
                )

                btnSaveAssignedTable.isEnabled = true
            }
            .addOnFailureListener { error ->
                if (!isAdded) return@addOnFailureListener
                showMessage(error.message ?: "ไม่สามารถโหลดข้อมูลได้")
                btnSaveAssignedTable.isEnabled = false
            }
    }

    // บันทึกโต๊ะที่ Staff จัดให้
    private fun saveAssignedTable(tableName: String) {
        val staffId = FirebaseAuth.getInstance().currentUser?.uid

        if (staffId.isNullOrBlank()) {
            showMessage("กรุณาเข้าสู่ระบบ")
            return
        }

        btnSaveAssignedTable.isEnabled = false
        showMessage("กำลังบันทึกข้อมูล...")

        database.child("users")
            .child(staffId)
            .child("ID_Role")
            .get()
            .addOnSuccessListener { roleSnapshot ->

                if (!isAdded) return@addOnSuccessListener

                val role = roleSnapshot.getValue(String::class.java)

                if (role != "Staff") {
                    showMessage("ไม่มีสิทธิ์จัดโต๊ะ")
                    btnSaveAssignedTable.isEnabled = true
                    return@addOnSuccessListener
                }

                database.child("bookings")
                    .child(bookingId)
                    .child("Assigned_Table")
                    .setValue(tableName)
                    .addOnSuccessListener {

                        if (!isAdded) return@addOnSuccessListener

                        showMessage("บันทึกโต๊ะที่จัดไว้: $tableName")

                        Toast.makeText(
                            requireContext(),
                            "บันทึกโต๊ะสำเร็จ",
                            Toast.LENGTH_SHORT
                        ).show()

                        btnSaveAssignedTable.isEnabled = true
                    }
                    .addOnFailureListener { error ->

                        if (!isAdded) return@addOnFailureListener

                        showMessage(error.message ?: "บันทึกโต๊ะไม่สำเร็จ")
                        btnSaveAssignedTable.isEnabled = true
                    }
            }
            .addOnFailureListener { error ->

                if (!isAdded) return@addOnFailureListener

                showMessage(error.message ?: "ตรวจสอบสิทธิ์ไม่สำเร็จ")
                btnSaveAssignedTable.isEnabled = true
            }
    }

    // แสดงข้อความ
    private fun showMessage(message: String) {
        tvMessage.text = message
    }
}