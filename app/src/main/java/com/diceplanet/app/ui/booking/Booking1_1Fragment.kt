package com.diceplanet.app.ui.booking

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.graphics.Color
import java.util.Locale

import android.widget.Button
import android.widget.CalendarView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController

import com.diceplanet.app.R

class Booking1_1Fragment : Fragment() {

    private lateinit var calendarView: CalendarView

    private lateinit var tvSelectedDate: TextView
    private lateinit var tvSelectedTime: TextView
    private lateinit var tvAvailableSeats: TextView
    private lateinit var tvPlayerCount: TextView

    private lateinit var btnDecreasePlayer: Button
    private lateinit var btnIncreasePlayer: Button
    private lateinit var btnNext: Button
    private lateinit var btnBack: ImageButton

    private lateinit var btnHourly: LinearLayout
    private lateinit var btnFullDay: LinearLayout

    private lateinit var hourlySection: LinearLayout
    private lateinit var fullDaySection: LinearLayout

    private lateinit var btnStartTime: Button
    private lateinit var btnEndTime: Button

    private lateinit var ivHourly: ImageView
    private lateinit var ivFullDay: ImageView
    private lateinit var ivFullDaySection: ImageView
    private lateinit var ivPriceTag: ImageView

    private var selectedDate = ""
    private var playerCount = 0
    private var startTime = "20:00"
    private var endTime = "22:00"
    private var playMode = "hourly"

    private var availableSeats = 0
    private var isCheckingCapacity = false
    private var capacityRequestId = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(
            R.layout.fragment_booking1_1,
            container,
            false
        )
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {

        // รับค่าจากหน้าก่อนหน้า
        selectedDate = arguments?.getString("selectedDate", "") ?: ""
        playerCount = arguments?.getInt("playerCount", 0) ?: 0
        startTime = arguments?.getString("startTime", "15:00") ?: "15:00"
        endTime = arguments?.getString("endTime", "22:00") ?: "22:00"
        playMode = arguments?.getString("playMode", "hourly") ?: "hourly"

        // เชื่อม View
        calendarView = view.findViewById(R.id.calendarView)

        tvSelectedDate = view.findViewById(R.id.tvSelectedDate)
        tvSelectedTime = view.findViewById(R.id.tvSelectedTime)
        tvAvailableSeats = view.findViewById(R.id.tvAvailableSeats)
        tvPlayerCount = view.findViewById(R.id.tvPlayerCount)

        btnDecreasePlayer = view.findViewById(R.id.btnDecreasePlayer)
        btnIncreasePlayer = view.findViewById(R.id.btnIncreasePlayer)
        btnNext = view.findViewById(R.id.btnNext)
        btnBack = view.findViewById(R.id.btnBack)

        btnHourly = view.findViewById(R.id.btnHourly)
        btnFullDay = view.findViewById(R.id.btnFullDay)

        hourlySection = view.findViewById(R.id.hourlySection)
        fullDaySection = view.findViewById(R.id.fullDaySection)

        btnStartTime = view.findViewById(R.id.btnStartTime)
        btnEndTime = view.findViewById(R.id.btnEndTime)

        ivHourly = view.findViewById(R.id.ivHourly)
        ivFullDay = view.findViewById(R.id.ivFullDay)
        ivFullDaySection = view.findViewById(R.id.ivFullDaySection)
        ivPriceTag = view.findViewById(R.id.ivPriceTag)

        // รับผลลัพธ์จากหน้าถัดไปเมื่อย้อนกลับ
        parentFragmentManager.setFragmentResultListener(
            "booking1_2_result",
            viewLifecycleOwner
        ) { _, bundle ->

            selectedDate = bundle.getString("selectedDate", selectedDate)
            startTime = bundle.getString("startTime", startTime)
            endTime = bundle.getString("endTime", endTime)
            playerCount = bundle.getInt("playerCount", playerCount)
            playMode = bundle.getString("playMode", playMode)

            if (selectedDate.isNotEmpty()) {
                tvSelectedDate.text = selectedDate

                val parts = selectedDate.split("/")

                if (parts.size == 3) {
                    val day = parts[0].toInt()
                    val month = parts[1].toInt() - 1
                    val year = parts[2].toInt()

                    val calendar = java.util.Calendar.getInstance()
                    calendar.set(year, month, day)

                    calendarView.date = calendar.timeInMillis
                }
            }

            btnStartTime.text = startTime
            btnEndTime.text = endTime

            updatePlayerCount()
            updateSelectedTime()
            refreshAvailableCapacity()
        }

        // แสดงค่าที่บันทึกไว้
        tvSelectedDate.text =
            if (selectedDate.isEmpty()) "-" else selectedDate

        btnStartTime.text = startTime
        btnEndTime.text = endTime

        updatePlayerCount()

        // สี Icon
        ivFullDaySection.setColorFilter(
            ContextCompat.getColor(
                requireContext(),
                R.color.yellow
            )
        )

        ivPriceTag.setColorFilter(
            ContextCompat.getColor(
                requireContext(),
                R.color.red
            )
        )

        // ตั้งวันที่บน Calendar
        if (selectedDate.isNotEmpty()) {
            val parts = selectedDate.split("/")

            if (parts.size == 3) {
                val day = parts[0].toInt()
                val month = parts[1].toInt() - 1
                val year = parts[2].toInt()

                val calendar = java.util.Calendar.getInstance()
                calendar.set(year, month, day)

                calendarView.date = calendar.timeInMillis
            }
        }

        // เลือกวันที่
        calendarView.setOnDateChangeListener { _, year, month, dayOfMonth ->

            selectedDate = "$dayOfMonth/${month + 1}/$year"

            tvSelectedDate.text = selectedDate

            refreshAvailableCapacity()
        }

        // เลือกรายชั่วโมง
        btnHourly.setOnClickListener {

            hourlySection.visibility = View.VISIBLE
            fullDaySection.visibility = View.GONE

            playMode = "hourly"

            updateSelectedTime()

            btnHourly.setBackgroundResource(
                R.drawable.bg_booking_option_selected
            )

            btnFullDay.setBackgroundResource(
                R.drawable.bg_booking_option
            )

            ivHourly.setColorFilter(
                ContextCompat.getColor(
                    requireContext(),
                    R.color.purple
                )
            )

            ivFullDay.setColorFilter(Color.BLACK)

            refreshAvailableCapacity()
        }

        // เลือกเหมาวัน
        btnFullDay.setOnClickListener {

            hourlySection.visibility = View.GONE
            fullDaySection.visibility = View.VISIBLE

            playMode = "fullDay"

            tvSelectedTime.text = "เวลาที่เลือกคือ เหมาทั้งวัน"

            btnFullDay.setBackgroundResource(
                R.drawable.bg_booking_option_selected
            )

            btnHourly.setBackgroundResource(
                R.drawable.bg_booking_option
            )

            ivHourly.setColorFilter(Color.BLACK)

            ivFullDay.setColorFilter(
                ContextCompat.getColor(
                    requireContext(),
                    R.color.yellow
                )
            )

            refreshAvailableCapacity()
        }

        // เลือกเวลาเริ่มต้น
        btnStartTime.setOnClickListener {

            val startTimes = arrayOf(
                "15:00",
                "16:00",
                "17:00",
                "18:00",
                "19:00",
                "20:00",
                "21:00"
            )

            AlertDialog.Builder(requireContext())
                .setTitle("เลือกเวลาเริ่มต้น")
                .setItems(startTimes) { _, which ->

                    startTime = startTimes[which]
                    btnStartTime.text = startTime

                    val startHour = startTime
                        .substringBefore(":")
                        .toInt()

                    val endHour = endTime
                        .substringBefore(":")
                        .toInt()

                    if (endHour <= startHour) {

                        endTime = String.format(
                            Locale.US,
                            "%02d:00",
                            startHour + 1
                        )

                        btnEndTime.text = endTime
                    }

                    updateSelectedTime()
                    refreshAvailableCapacity()
                }
                .show()
        }

        // เลือกเวลาสิ้นสุด
        btnEndTime.setOnClickListener {

            val startHour = startTime
                .substringBefore(":")
                .toInt()

            val endTimes = mutableListOf<String>()

            for (hour in (startHour + 1)..22) {

                endTimes.add(
                    String.format(
                        Locale.US,
                        "%02d:00",
                        hour
                    )
                )
            }

            AlertDialog.Builder(requireContext())
                .setTitle("เลือกเวลาสิ้นสุด")
                .setItems(endTimes.toTypedArray()) { _, which ->

                    endTime = endTimes[which]
                    btnEndTime.text = endTime

                    updateSelectedTime()
                    refreshAvailableCapacity()
                }
                .show()
        }

        // ลดจำนวนผู้เล่น
        btnDecreasePlayer.setOnClickListener {

            if (playerCount > 0) {
                playerCount--
            }

            updatePlayerCount()
        }

        // เพิ่มจำนวนผู้เล่น
        btnIncreasePlayer.setOnClickListener {

            if (!isCheckingCapacity &&
                playerCount < availableSeats
            ) {
                playerCount++
            }

            updatePlayerCount()
        }

        // ย้อนกลับ
        btnBack.setOnClickListener {

            findNavController().navigateUp()
        }

        // ถัดไป
        btnNext.setOnClickListener {

            if (selectedDate.isEmpty()) {
                tvSelectedDate.error = "กรุณาเลือกวันที่"
                tvSelectedDate.requestFocus()
                return@setOnClickListener
            }

            if (playerCount <= 0) {
                tvPlayerCount.error = "กรุณาระบุจำนวนผู้เล่น"
                tvPlayerCount.requestFocus()
                return@setOnClickListener
            }

            if (isCheckingCapacity) {
                return@setOnClickListener
            }

            if (playerCount > availableSeats) {
                tvPlayerCount.error = "จำนวนผู้เล่นเกินที่นั่งว่าง"
                return@setOnClickListener
            }

            if (availableSeats <= 0) {
                tvAvailableSeats.error = "ช่วงเวลานี้ไม่มีที่นั่งว่าง"
                return@setOnClickListener
            }

            val bundle = Bundle().apply {
                putString("selectedDate", selectedDate)
                putString("startTime", startTime)
                putString("endTime", endTime)
                putInt("playerCount", playerCount)
                putString("playMode", playMode)
            }

            findNavController().navigate(
                R.id.booking1_3Fragment,
                bundle
            )
        }

        // เริ่มต้นตามรูปแบบการเล่นที่เลือกไว้
        if (playMode == "fullDay") {
            btnFullDay.performClick()
        } else {
            btnHourly.performClick()
        }

        updateSelectedTime()
        refreshAvailableCapacity()
    }

    // อัปเดตข้อความเวลา
    private fun updateSelectedTime() {

        tvSelectedTime.text =
            if (playMode == "fullDay") {
                "เวลาที่เลือกคือ เหมาทั้งวัน"
            } else {
                "เวลาที่เลือกคือ $startTime - $endTime"
            }
    }

    // อัปเดตจำนวนผู้เล่น
    private fun updatePlayerCount() {

        if (playerCount < 0) {
            playerCount = 0
        }

        tvPlayerCount.text = playerCount.toString()

        btnDecreasePlayer.isEnabled =
            playerCount > 0

        btnIncreasePlayer.isEnabled =
            !isCheckingCapacity &&
                    playerCount < availableSeats
    }

    // ตรวจสอบจำนวนที่นั่งว่าง
    private fun refreshAvailableCapacity() {

        if (selectedDate.isEmpty()) {

            availableSeats = 0
            isCheckingCapacity = false

            tvAvailableSeats.text =
                "เลือกวันที่เพื่อดูจำนวนที่นั่งว่าง"

            updatePlayerCount()
            return
        }

        // ใช้ Request ID ป้องกันผลลัพธ์เก่าทับผลลัพธ์ใหม่
        capacityRequestId++
        val currentRequestId = capacityRequestId

        isCheckingCapacity = true

        tvAvailableSeats.text = "กำลังตรวจสอบที่นั่งว่าง..."

        updatePlayerCount()

        BookingManager.getAvailableCapacity(
            selectedDate,
            startTime,
            endTime,
            playMode
        ) { seats, error ->

            if (!isAdded ||
                currentRequestId != capacityRequestId
            ) {
                return@getAvailableCapacity
            }

            isCheckingCapacity = false

            if (error != null || seats == null) {

                availableSeats = 0

                tvAvailableSeats.text =
                    "ตรวจสอบที่นั่งไม่สำเร็จ"

            } else {

                availableSeats = seats.coerceAtLeast(0)

                tvAvailableSeats.text =
                    if (availableSeats > 0) {
                        "ที่นั่งว่าง $availableSeats ที่"
                    } else {
                        "ที่นั่งเต็มแล้ว (ว่าง 0 ที่)"
                    }

                // หากจำนวนผู้เล่นมากกว่าที่นั่งว่าง
                // ปรับจำนวนลงให้เท่ากับที่นั่งว่าง
                if (playerCount > availableSeats) {
                    playerCount = availableSeats
                }
            }

            updatePlayerCount()
        }
    }
}