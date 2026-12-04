package com.diceplanet.app.ui.booking

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.diceplanet.app.R

class BookingFragment : Fragment() {

    private lateinit var bookingContainer: LinearLayout
    private lateinit var paginationContainer: LinearLayout
    private lateinit var btnPreviousPage: TextView
    private lateinit var btnNextPage: TextView
    private lateinit var tvPageNumber: TextView

    private var userBookings = listOf<BookingData>()
    private var currentFilter = "ทั้งหมด"
    private val pageSize = 5
    private var currentPage = 0

    // =========================
    // CREATE VIEW
    // =========================

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(
            R.layout.fragment_booking,
            container,
            false
        )
    }

    // =========================
    // VIEW CREATED
    // =========================

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        bookingContainer =
            view.findViewById(R.id.bookingContainer)

        paginationContainer =
            view.findViewById(R.id.paginationContainer)

        btnPreviousPage =
            view.findViewById(R.id.btnPreviousPage)

        btnNextPage =
            view.findViewById(R.id.btnNextPage)

        tvPageNumber =
            view.findViewById(R.id.tvPageNumber)

        val tvAddBooking =
            view.findViewById<TextView>(R.id.tvAddBooking)

        tvAddBooking.setOnClickListener {
            findNavController().navigate(R.id.booking1_1Fragment)
        }

        val tvBookingFilter =
            view.findViewById<TextView>(R.id.tvBookingFilter)

        tvBookingFilter.text = "$currentFilter ⌄"

        tvBookingFilter.setOnClickListener {
            showBookingFilter(tvBookingFilter)
        }

        // ปุ่มหน้าก่อนหน้า
        btnPreviousPage.setOnClickListener {
            if (currentPage > 0) {
                currentPage--
                showCurrentBookings()
            }
        }

        // ปุ่มหน้าถัดไป
        btnNextPage.setOnClickListener {
            val totalPages =
                (getFilteredBookings().size + pageSize - 1) / pageSize

            if (currentPage < totalPages - 1) {
                currentPage++
                showCurrentBookings()
            }
        }

        loadUserBookings()
    }

    // =========================
    // REFRESH WHEN RETURN
    // =========================

    override fun onResume() {
        super.onResume()

        if (::bookingContainer.isInitialized) {
            loadUserBookings()
        }
    }

    // =========================
    // LOAD USER BOOKINGS
    // =========================

    private fun loadUserBookings() {

        bookingContainer.removeAllViews()
        paginationContainer.visibility = View.GONE

        showMessage("กำลังโหลดรายการจอง...")

        BookingManager.getUserBookings { bookings, error ->

            if (!isAdded) return@getUserBookings

            if (error != null) {

                userBookings = emptyList()
                currentPage = 0

                showMessage(
                    "ไม่สามารถโหลดรายการจองได้\n$error"
                )

                return@getUserBookings
            }

            userBookings = bookings
            currentPage = 0

            showCurrentBookings()
        }
    }

    // =========================
    // FILTER
    // =========================

    @SuppressLint("SetTextI18n")
    private fun showBookingFilter(filterView: TextView) {

        val popupMenu = PopupMenu(
            requireContext(),
            filterView
        )

        popupMenu.menu.add("ทั้งหมด")
        popupMenu.menu.add("รอการยืนยัน")
        popupMenu.menu.add("ยืนยันแล้ว")
        popupMenu.menu.add("ยกเลิกแล้ว")

        popupMenu.setOnMenuItemClickListener { item ->

            currentFilter = item.title.toString()

            filterView.text = "$currentFilter ⌄"

            currentPage = 0

            showCurrentBookings()

            true
        }

        popupMenu.show()
    }

    // =========================
    // FILTERED BOOKINGS
    // =========================

    private fun getFilteredBookings(): List<BookingData> {

        return if (currentFilter == "ทั้งหมด") {
            userBookings
        } else {
            userBookings.filter {
                it.status == currentFilter
            }
        }
    }

    // =========================
    // SHOW BOOKINGS
    // =========================

    @SuppressLint("SetTextI18n")
    private fun showCurrentBookings() {

        bookingContainer.removeAllViews()

        val filteredBookings = getFilteredBookings()

        if (filteredBookings.isEmpty()) {

            paginationContainer.visibility = View.GONE
            currentPage = 0

            showMessage(
                if (userBookings.isEmpty()) {
                    "ยังไม่มีการจอง"
                } else {
                    "ไม่มีรายการจองในสถานะนี้"
                }
            )

            return
        }

        // คำนวณจำนวนหน้า
        val totalPages =
            (filteredBookings.size + pageSize - 1) / pageSize

        currentPage = currentPage.coerceIn(0, totalPages - 1)

        // เลือกรายการเฉพาะหน้าปัจจุบัน
        val startIndex = currentPage * pageSize

        val endIndex = minOf(
            startIndex + pageSize,
            filteredBookings.size
        )

        val currentPageBookings =
            filteredBookings.subList(startIndex, endIndex)

        // ตั้งค่าปุ่มเปลี่ยนหน้า
        paginationContainer.visibility =
            if (totalPages > 1) View.VISIBLE else View.GONE

        tvPageNumber.text = "${currentPage + 1} / $totalPages"

        btnPreviousPage.isEnabled = currentPage > 0
        btnPreviousPage.alpha =
            if (currentPage > 0) 1f else 0.4f

        btnNextPage.isEnabled = currentPage < totalPages - 1
        btnNextPage.alpha =
            if (currentPage < totalPages - 1) 1f else 0.4f

        // สร้างการ์ดเฉพาะรายการของหน้าปัจจุบัน
        currentPageBookings.forEach { booking ->

            val bookingView =
                LayoutInflater.from(requireContext())
                    .inflate(
                        R.layout.item_booking,
                        bookingContainer,
                        false
                    )

            val tvBookingId =
                bookingView.findViewById<TextView>(
                    R.id.tvBookingId
                )

            val tvBookingStatus =
                bookingView.findViewById<TextView>(
                    R.id.tvBookingStatus
                )

            val tvBookingDate =
                bookingView.findViewById<TextView>(
                    R.id.tvBookingDate
                )

            val tvBookingTime =
                bookingView.findViewById<TextView>(
                    R.id.tvBookingTime
                )

            val tvBookingTable =
                bookingView.findViewById<TextView>(
                    R.id.tvBookingTable
                )

            val tvBookingGame =
                bookingView.findViewById<TextView>(
                    R.id.tvBookingGame
                )

            val tvBookingPlayers =
                bookingView.findViewById<TextView>(
                    R.id.tvBookingPlayers
                )

            val btnViewBooking =
                bookingView.findViewById<TextView>(
                    R.id.btnViewBooking
                )

            val btnCancelBooking =
                bookingView.findViewById<TextView>(
                    R.id.btnCancelBooking
                )

            // BOOKING INFORMATION

            tvBookingId.text = booking.bookingId

            tvBookingStatus.text = booking.status

            tvBookingDate.text =
                formatDate(booking.selectedDate)

            tvBookingTime.text =
                if (booking.playMode == "fullDay") {
                    "เหมาวัน"
                } else {
                    "${booking.startTime} - ${booking.endTime}"
                }

            tvBookingTable.text =
                "โต๊ะ: ${if (booking.assignedTable.isBlank()) "รอพนักงานจัดโต๊ะ" else booking.assignedTable}"

            tvBookingGame.text =
                "เกม: ${booking.gameName}"

            tvBookingPlayers.text =
                "จำนวนผู้เล่น: ${booking.playerCount} คน"

            // VIEW DETAIL

            btnViewBooking.setOnClickListener {
                showBookingDetail(booking)
            }

            // CANCEL BUTTON

            if (booking.status == "ยกเลิกแล้ว") {

                btnCancelBooking.isEnabled = false
                btnCancelBooking.alpha = 0.5f

            } else {

                btnCancelBooking.isEnabled = true
                btnCancelBooking.alpha = 1f

                btnCancelBooking.setOnClickListener {
                    showCancelDialog(booking)
                }
            }

            bookingContainer.addView(bookingView)
        }
    }

    // =========================
    // SHOW MESSAGE
    // =========================

    private fun showMessage(message: String) {

        bookingContainer.removeAllViews()
        paginationContainer.visibility = View.GONE

        val tvMessage = TextView(requireContext())

        tvMessage.text = message
        tvMessage.textSize = 20f

        tvMessage.setTextColor(
            Color.parseColor("#777777")
        )

        tvMessage.setTypeface(
            null,
            Typeface.BOLD
        )

        tvMessage.gravity = Gravity.CENTER

        bookingContainer.addView(tvMessage)
    }

    // =========================
    // FORMAT SELECTED TABLES
    // =========================

    private fun formatSelectedTables(
        tables: List<String>
    ): String {

        return if (tables.isEmpty()) {

            "-"

        } else {

            tables.joinToString(" + ") { tableId ->

                val tableNumber = tableId
                    .removePrefix("T")
                    .toIntOrNull()

                if (tableNumber != null) {
                    "โต๊ะ $tableNumber"
                } else {
                    tableId
                }
            }
        }
    }

    // =========================
    // BOOKING DETAIL
    // =========================

    @SuppressLint("SetTextI18n")
    private fun showBookingDetail(
        booking: BookingData
    ) {

        val dialog = Dialog(requireContext())

        dialog.setContentView(
            R.layout.dialog_booking_detail
        )

        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        val tvDialogBookingId =
            dialog.findViewById<TextView>(
                R.id.tvDialogBookingId
            )

        val tvDialogStatus =
            dialog.findViewById<TextView>(
                R.id.tvDialogStatus
            )

        val tvDialogDate =
            dialog.findViewById<TextView>(
                R.id.tvDialogDate
            )

        val tvDialogTime =
            dialog.findViewById<TextView>(
                R.id.tvDialogTime
            )

        val tvDialogTable =
            dialog.findViewById<TextView>(
                R.id.tvDialogTable
            )

        val tvDialogPlayers =
            dialog.findViewById<TextView>(
                R.id.tvDialogPlayers
            )

        val tvDialogGame =
            dialog.findViewById<TextView>(
                R.id.tvDialogGame
            )

        val tvDialogContactName =
            dialog.findViewById<TextView>(
                R.id.tvDialogContactName
            )

        val tvDialogContactPhone =
            dialog.findViewById<TextView>(
                R.id.tvDialogContactPhone
            )

        val btnDialogClose =
            dialog.findViewById<TextView>(
                R.id.btnDialogClose
            )

        // INFORMATION

        tvDialogBookingId.text = booking.bookingId

        tvDialogStatus.text = booking.status

        tvDialogDate.text =
            formatDate(booking.selectedDate)

        tvDialogTime.text =
            if (booking.playMode == "fullDay") {
                "เหมาวัน"
            } else {
                "${booking.startTime} - ${booking.endTime}"
            }

        tvDialogTable.text =
            "โต๊ะ: ${if (booking.assignedTable.isBlank()) "รอพนักงานจัดโต๊ะ" else booking.assignedTable}"

        tvDialogPlayers.text =
            "${booking.playerCount} คน"

        tvDialogGame.text =
            if (booking.gameName.isNotEmpty()) {
                booking.gameName
            } else {
                "-"
            }

        tvDialogContactName.text =
            booking.contactName

        tvDialogContactPhone.text =
            booking.contactPhone

        // CLOSE

        btnDialogClose.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()

        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.88).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    // =========================
    // CANCEL BOOKING DIALOG
    // =========================

    private fun showCancelDialog(
        booking: BookingData
    ) {

        AlertDialog.Builder(requireContext())

            .setTitle("ยกเลิกการจอง")

            .setMessage(
                "คุณต้องการยกเลิกการจอง ${booking.bookingId} ใช่หรือไม่?"
            )

            .setNegativeButton(
                "ไม่",
                null
            )

            .setPositiveButton(
                "ยืนยัน"
            ) { _, _ ->

                cancelBookingFromFirebase(booking)
            }

            .show()
    }

    // =========================
    // CANCEL BOOKING
    // =========================

    private fun cancelBookingFromFirebase(
        booking: BookingData
    ) {

        BookingManager.cancelBooking(
            booking.bookingId
        ) { success, error ->

            if (!isAdded) return@cancelBooking

            if (success) {

                Toast.makeText(
                    requireContext(),
                    "ยกเลิกการจองเรียบร้อยแล้ว",
                    Toast.LENGTH_SHORT
                ).show()

                loadUserBookings()

            } else {

                Toast.makeText(
                    requireContext(),
                    error ?: "ไม่สามารถยกเลิกการจองได้",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // =========================
    // FORMAT DATE
    // =========================

    private fun formatDate(date: String): String {

        if (date.isEmpty()) {
            return "-"
        }

        val parts = date.split("/")

        if (parts.size != 3) {
            return date
        }

        val monthName = when (parts[1]) {

            "01" -> "มกราคม"
            "02" -> "กุมภาพันธ์"
            "03" -> "มีนาคม"
            "04" -> "เมษายน"
            "05" -> "พฤษภาคม"
            "06" -> "มิถุนายน"
            "07" -> "กรกฎาคม"
            "08" -> "สิงหาคม"
            "09" -> "กันยายน"
            "10" -> "ตุลาคม"
            "11" -> "พฤศจิกายน"
            "12" -> "ธันวาคม"

            else -> parts[1]
        }

        return "${parts[0]} $monthName ${parts[2]}"
    }
}