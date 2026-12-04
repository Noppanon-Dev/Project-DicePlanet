package com.diceplanet.app.ui.booking

import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.diceplanet.app.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class Booking1_4Fragment : Fragment() {

    private val databaseUrl =
        "https://project-diceplanet-default-rtdb.asia-southeast1.firebasedatabase.app/"

    private var selectedDate = ""
    private var startTime = ""
    private var endTime = ""
    private var playerCount = 0
    private var gameName = ""
    private var gameId = ""
    private var playMode = "hourly"

    // ข้อมูลติดต่อ
    private var contactName = ""
    private var contactPhone = ""
    private var isContactLoaded = false

    private lateinit var tvSelectedDate: TextView
    private lateinit var tvSelectedTime: TextView
    private lateinit var tvPlayerCount: TextView
    private lateinit var tvSelectedGame: TextView
    private lateinit var tvContactName: TextView
    private lateinit var tvContactPhone: TextView

    private lateinit var btnConfirmBooking: Button
    private lateinit var btnEditContact: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        selectedDate = arguments?.getString("selectedDate") ?: ""
        startTime = arguments?.getString("startTime") ?: ""
        endTime = arguments?.getString("endTime") ?: ""
        playMode = arguments?.getString("playMode") ?: "hourly"
        playerCount = arguments?.getInt("playerCount", 0) ?: 0
        gameName = arguments?.getString("name") ?: ""
        gameId = arguments?.getString("selectedGameId") ?: ""
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(
            R.layout.fragment_booking1_4,
            container,
            false
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        tvSelectedDate = view.findViewById(R.id.tvSelectedDate)
        tvSelectedTime = view.findViewById(R.id.tvSelectedTime)
        tvPlayerCount = view.findViewById(R.id.tvPlayerCount)
        tvSelectedGame = view.findViewById(R.id.tvSelectedGame)
        tvContactName = view.findViewById(R.id.tvContactName)
        tvContactPhone = view.findViewById(R.id.tvContactPhone)

        btnConfirmBooking = view.findViewById(R.id.btnConfirmBooking)
        btnEditContact = view.findViewById(R.id.btnEditContact)

        // แสดงข้อมูลการจอง
        tvSelectedDate.text = formatDate(selectedDate)

        tvSelectedTime.text = if (playMode == "fullDay") {
            "เหมาวัน"
        } else {
            "$startTime - $endTime"
        }

        tvPlayerCount.text =
            if (playerCount > 0) "$playerCount คน" else "-"

        tvSelectedGame.text =
            if (gameName.isNotEmpty()) gameName else "-"

        // ระหว่างโหลดข้อมูล ยังไม่ให้ยืนยันการจอง
        btnConfirmBooking.isEnabled = false

        tvContactName.text = "กำลังโหลดข้อมูล..."
        tvContactPhone.text = "กำลังโหลดข้อมูล..."

        // กลับหน้าก่อนหน้า
        view.findViewById<View>(R.id.btnBack).setOnClickListener {
            findNavController().navigateUp()
        }

        // แก้ไขข้อมูลติดต่อผ่าน Dialog
        btnEditContact.setOnClickListener {
            if (!isContactLoaded) {
                Toast.makeText(
                    requireContext(),
                    "กรุณารอสักครู่ กำลังโหลดข้อมูลติดต่อ",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                showEditContactDialog()
            }
        }

        // ยืนยันการจอง
        btnConfirmBooking.setOnClickListener {
            confirmBooking()
        }
    }

    override fun onResume() {
        super.onResume()
        loadContactInfo()
    }

    // โหลดข้อมูลติดต่อจาก Firebase
    private fun loadContactInfo() {

        isContactLoaded = false
        btnConfirmBooking.isEnabled = false

        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            tvContactName.text = "-"
            tvContactPhone.text = "-"

            Toast.makeText(
                requireContext(),
                "กรุณาเข้าสู่ระบบก่อนทำการจอง",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        FirebaseDatabase.getInstance(databaseUrl)
            .reference
            .child("users")
            .child(user.uid)
            .get()
            .addOnSuccessListener { snapshot ->

                if (!isAdded) return@addOnSuccessListener

                contactName = snapshot.child("Contact_Name")
                    .getValue(String::class.java) ?: ""

                contactPhone = snapshot.child("Contact_Phone")
                    .getValue(String::class.java) ?: ""

                updateContactUI()

                isContactLoaded = true
                btnConfirmBooking.isEnabled = true
            }
            .addOnFailureListener { error ->

                if (!isAdded) return@addOnFailureListener

                isContactLoaded = false
                btnConfirmBooking.isEnabled = false

                tvContactName.text = "-"
                tvContactPhone.text = "-"

                Toast.makeText(
                    requireContext(),
                    "ไม่สามารถโหลดข้อมูลติดต่อได้: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    // อัปเดตข้อมูลบนหน้าจอ
    private fun updateContactUI() {
        tvContactName.text =
            if (contactName.isNotBlank()) contactName else "-"

        tvContactPhone.text =
            if (contactPhone.isNotBlank()) contactPhone else "-"
    }

    // Dialog สำหรับแก้ไขข้อมูลติดต่อ
    private fun showEditContactDialog() {

        val context = requireContext()

        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 16, 48, 0)
        }

        val etContactName = EditText(context).apply {
            hint = "ชื่อผู้ติดต่อ"
            setSingleLine(true)
            setText(contactName)
        }

        val etContactPhone = EditText(context).apply {
            hint = "เบอร์โทรศัพท์"
            inputType = InputType.TYPE_CLASS_PHONE
            setSingleLine(true)
            setText(contactPhone)
        }

        layout.addView(etContactName)
        layout.addView(etContactPhone)

        val dialog = AlertDialog.Builder(context)
            .setTitle("แก้ไขข้อมูลติดต่อ")
            .setView(layout)
            .setNegativeButton("ยกเลิก", null)
            .setPositiveButton("บันทึก", null)
            .create()

        dialog.setOnShowListener {

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {

                    val newName = etContactName.text.toString().trim()
                    val newPhone = etContactPhone.text.toString().trim()

                    if (newName.isBlank()) {
                        etContactName.error = "กรุณากรอกชื่อผู้ติดต่อ"
                        return@setOnClickListener
                    }

                    if (!newPhone.matches(Regex("^[0-9]{9,10}$"))) {
                        etContactPhone.error = "กรุณากรอกเบอร์โทรศัพท์ 9-10 หลัก"
                        return@setOnClickListener
                    }

                    // อัปเดตเฉพาะข้อมูลในหน้าจอและตัวแปร
                    contactName = newName
                    contactPhone = newPhone

                    updateContactUI()

                    dialog.dismiss()
                }
        }

        dialog.show()
    }

    // ยืนยันการจอง
    private fun confirmBooking() {

        if (!isContactLoaded) {
            Toast.makeText(
                requireContext(),
                "กรุณารอสักครู่ กำลังโหลดข้อมูลติดต่อ",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (contactName.isBlank() || contactPhone.isBlank()) {
            Toast.makeText(
                requireContext(),
                "กรุณากรอกข้อมูลติดต่อก่อนยืนยันการจอง",
                Toast.LENGTH_LONG
            ).show()

            showEditContactDialog()
            return
        }

        if (!contactPhone.matches(Regex("^[0-9]{9,10}$"))) {
            Toast.makeText(
                requireContext(),
                "เบอร์โทรศัพท์ไม่ถูกต้อง",
                Toast.LENGTH_SHORT
            ).show()

            showEditContactDialog()
            return
        }

        btnConfirmBooking.isEnabled = false

        BookingManager.createBooking(
            selectedDate,
            startTime,
            endTime,
            emptyList(),
            playerCount,
            gameName,
            contactName,
            contactPhone,
            playMode,
            gameId
        ) { success, error ->

            if (!isAdded) return@createBooking

            if (success) {

                findNavController().navigate(
                    R.id.booking1_5Fragment
                )

            } else {

                btnConfirmBooking.isEnabled = true

                Toast.makeText(
                    requireContext(),
                    error ?: "ไม่สามารถสร้างการจองได้",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // แปลงวันที่เป็นภาษาไทย
    private fun formatDate(date: String): String {

        val parts = date.split("/")

        if (parts.size != 3) return date

        val day = parts[0]
        val month = parts[1].toIntOrNull() ?: return date
        val year = parts[2]

        val months = listOf(
            "มกราคม",
            "กุมภาพันธ์",
            "มีนาคม",
            "เมษายน",
            "พฤษภาคม",
            "มิถุนายน",
            "กรกฎาคม",
            "สิงหาคม",
            "กันยายน",
            "ตุลาคม",
            "พฤศจิกายน",
            "ธันวาคม"
        )

        val monthName = months.getOrNull(month - 1) ?: return date

        return "$day $monthName $year"
    }
}