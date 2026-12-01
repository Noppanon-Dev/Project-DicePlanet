package com.diceplanet.app.ui.booking

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.diceplanet.app.R
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.FirebaseDatabase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.util.Log

class Booking1_2Fragment : Fragment() {

    private var playerCount = 0
    private var playMode = "hourly"

    private var selectedDate = ""
    private var startTime = ""
    private var endTime = ""

    private var selectedOption: TableOption? = null
    private var previouslySelectedTableIds = arrayListOf<String>()

    private var cachedTables = emptyList<TableInfo>()
    private var cachedCombinations = emptyList<TableOption>()

    private lateinit var floor1Container: LinearLayout
    private lateinit var floor2Container: LinearLayout
    private lateinit var tvPlayerCount: TextView
    private lateinit var btnNext: View

    private val database by lazy {
        FirebaseDatabase.getInstance(
            "https://project-diceplanet-default-rtdb.asia-southeast1.firebasedatabase.app/"
        ).reference
    }

    private data class TableInfo(
        val id: String,
        val name: String,
        val capacity: Int,
        val isAvailable: Boolean
    )

    private data class TableOption(
        val tableIds: List<String>,
        val label: String,
        val capacity: Int,
        val isCombination: Boolean,
        val isAvailable: Boolean
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        playerCount = arguments?.getInt("playerCount", 0) ?: 0
        playMode = arguments?.getString("playMode") ?: "hourly"

        selectedDate = arguments?.getString("selectedDate").orEmpty()
        startTime = arguments?.getString("startTime").orEmpty()
        endTime = arguments?.getString("endTime").orEmpty()

        previouslySelectedTableIds =
            arguments?.getStringArrayList("selectedTables") ?: arrayListOf()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(
            R.layout.fragment_booking1_2,
            container,
            false
        )
    }

    @SuppressLint("SetTextI18n")
    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        floor1Container = view.findViewById(R.id.floor1Container)
        floor2Container = view.findViewById(R.id.floor2Container)
        tvPlayerCount = view.findViewById(R.id.tvPlayerCount)
        btnNext = view.findViewById(R.id.btnNext)

        tvPlayerCount.text = "จำนวนผู้เล่น: $playerCount คน"

        setNextButtonEnabled(false)

        view.findViewById<View>(R.id.btnBack).setOnClickListener {

            parentFragmentManager.setFragmentResult(
                "booking1_2_result",
                createBookingBundle()
            )

            findNavController().popBackStack()
        }

        btnNext.setOnClickListener {

            if (selectedOption == null) {
                showToast("กรุณาเลือกโต๊ะ")
                return@setOnClickListener
            }

            findNavController().navigate(
                R.id.booking1_3Fragment,
                createBookingBundle()
            )
        }

        loadTablesFromFirebase()
    }

    /**
     * โหลดโต๊ะ, ความสัมพันธ์การรวมโต๊ะ และรายการจองจาก Firebase
     *
     * การตรวจสอบว่างจะอิงวันและช่วงเวลาที่ผู้ใช้เลือก
     * ไม่ใช้ Tables.Status เป็นตัวตัดสินเพียงอย่างเดียว
     */
    private fun loadTablesFromFirebase() {

        floor1Container.removeAllViews()
        floor2Container.removeAllViews()

        setNextButtonEnabled(false)

        val requestedStart = parseBookingDateTime(
            selectedDate,
            startTime
        )

        val requestedEnd = parseBookingDateTime(
            selectedDate,
            endTime
        )

        if (requestedStart == null || requestedEnd == null) {

            showEmptyMessage(
                "ข้อมูลวันที่หรือเวลาไม่ถูกต้อง กรุณากลับไปตรวจสอบ"
            )

            return
        }

        if (!requestedEnd.after(requestedStart)) {

            showEmptyMessage(
                "เวลาสิ้นสุดต้องมากกว่าเวลาเริ่มต้น"
            )

            return
        }

        val tablesTask = database.child("tables").get()

        val combinationsTask =
            database.child("tables_combination").get()

        val bookingsTask =
            database.child("booking_availability").get()

        val bookingTablesTask =
            database.child("bookings_table").get()

        // ตรวจสอบสิทธิ์การอ่าน Firebase แยกแต่ละ Node
        tablesTask
            .addOnSuccessListener {
                Log.d("BOOKING_PERMISSION", "tables: SUCCESS (${it.childrenCount})")
            }
            .addOnFailureListener {
                Log.e("BOOKING_PERMISSION", "tables: FAILED", it)
            }

        combinationsTask
            .addOnSuccessListener {
                Log.d("BOOKING_PERMISSION", "tables_combination: SUCCESS (${it.childrenCount})")
            }
            .addOnFailureListener {
                Log.e("BOOKING_PERMISSION", "tables_combination: FAILED", it)
            }

        bookingsTask
            .addOnSuccessListener {
                Log.d("BOOKING_PERMISSION", "bookings: SUCCESS (${it.childrenCount})")
            }
            .addOnFailureListener {
                Log.e("BOOKING_PERMISSION", "bookings: FAILED", it)
            }

        bookingTablesTask
            .addOnSuccessListener {
                Log.d("BOOKING_PERMISSION", "bookings_table: SUCCESS (${it.childrenCount})")
            }
            .addOnFailureListener {
                Log.e("BOOKING_PERMISSION", "bookings_table: FAILED", it)
            }

        com.google.android.gms.tasks.Tasks.whenAllSuccess<DataSnapshot>(
            listOf(
                tablesTask,
                combinationsTask,
                bookingsTask,
                bookingTablesTask
            )
        ).addOnSuccessListener { snapshots ->

            if (!isAdded) return@addOnSuccessListener

            val tablesSnapshot = snapshots[0]
            val combinationsSnapshot = snapshots[1]
            val bookingsSnapshot = snapshots[2]
            val bookingTablesSnapshot = snapshots[3]

            val bookedTableIds = findBookedTableIds(
                bookingsSnapshot = bookingsSnapshot,
                bookingTablesSnapshot = bookingTablesSnapshot,
                requestedStart = requestedStart,
                requestedEnd = requestedEnd
            )

            val tables = readTables(
                snapshot = tablesSnapshot,
                bookedTableIds = bookedTableIds
            )

            val combinations = readCombinations(
                snapshot = combinationsSnapshot,
                tables = tables
            )

            cachedTables = tables
            cachedCombinations = combinations

            renderTableOptions(
                tables = cachedTables,
                combinations = cachedCombinations
            )

        }.addOnFailureListener { error ->

            if (!isAdded) return@addOnFailureListener

            showToast(
                "โหลดข้อมูลโต๊ะไม่สำเร็จ: ${
                    error.localizedMessage ?: "กรุณาลองใหม่"
                }"
            )

            showEmptyMessage(
                "ไม่สามารถโหลดข้อมูลโต๊ะได้"
            )
        }
    }

    /**
     * ค้นหาโต๊ะที่มี Booking ทับซ้อนกับช่วงเวลาที่ลูกค้าเลือก
     */
    private fun findBookedTableIds(
        bookingsSnapshot: DataSnapshot,
        bookingTablesSnapshot: DataSnapshot,
        requestedStart: Date,
        requestedEnd: Date
    ): Set<String> {

        val overlappingBookingIds = mutableSetOf<String>()

        for (bookingSnapshot in bookingsSnapshot.children) {

            val bookingId =
                bookingSnapshot.child("ID_Booking")
                    .getValue(String::class.java)
                    ?: bookingSnapshot.key
                    ?: continue

            val status = bookingSnapshot.child("Status")
                .getValue(String::class.java)
                .orEmpty()

            if (isInactiveBookingStatus(status)) {
                continue
            }

            val bookingDate =
                bookingSnapshot.child("Selected_Date")
                    .getValue(String::class.java)
                    .orEmpty()

            val bookingStartTime =
                bookingSnapshot.child("Start_Time")
                    .getValue(String::class.java)
                    .orEmpty()

            val bookingEndTime =
                bookingSnapshot.child("End_Time")
                    .getValue(String::class.java)
                    .orEmpty()

            val existingStart = parseBookingDateTime(
                bookingDate,
                bookingStartTime
            ) ?: continue

            val existingEnd = parseBookingDateTime(
                bookingDate,
                bookingEndTime
            ) ?: continue

            if (!existingEnd.after(existingStart)) {
                continue
            }

            val isOverlapping =
                existingStart.before(requestedEnd) &&
                        existingEnd.after(requestedStart)

            if (isOverlapping) {
                overlappingBookingIds.add(bookingId)
            }
        }

        val bookedTableIds = mutableSetOf<String>()

        for (linkSnapshot in bookingTablesSnapshot.children) {

            val bookingId =
                linkSnapshot.child("ID_Booking")
                    .getValue(String::class.java)
                    ?: continue

            val tableId =
                linkSnapshot.child("ID_Table")
                    .getValue(String::class.java)
                    ?: continue

            if (bookingId in overlappingBookingIds) {
                bookedTableIds.add(tableId)
            }
        }

        return bookedTableIds
    }

    /**
     * อ่านข้อมูลโต๊ะจาก Firebase
     */
    private fun readTables(
        snapshot: DataSnapshot,
        bookedTableIds: Set<String>
    ): List<TableInfo> {

        return snapshot.children.mapNotNull { item ->

            val id = item.child("ID_Table")
                .getValue(String::class.java)
                ?: item.key
                ?: return@mapNotNull null

            val name = item.child("Table_Name")
                .getValue(String::class.java)
                ?: id

            val capacity =
                (item.child("Capacity").value as? Number)
                    ?.toInt()
                    ?: 0

            if (capacity <= 0) {

                null

            } else {

                TableInfo(
                    id = id,
                    name = name,
                    capacity = capacity,
                    isAvailable = id !in bookedTableIds
                )
            }

        }.sortedBy { it.id }
    }

    /**
     * อ่านความสัมพันธ์ของโต๊ะรวม
     */
    private fun readCombinations(
        snapshot: DataSnapshot,
        tables: List<TableInfo>
    ): List<TableOption> {

        val tableMap = tables.associateBy { it.id }

        return snapshot.children.mapNotNull { item ->

            val firstId = item.child("ID_Table_1")
                .getValue(String::class.java)
                ?: return@mapNotNull null

            val secondId = item.child("ID_Table_2")
                .getValue(String::class.java)
                ?: return@mapNotNull null

            val firstTable =
                tableMap[firstId] ?: return@mapNotNull null

            val secondTable =
                tableMap[secondId] ?: return@mapNotNull null

            TableOption(
                tableIds = listOf(firstId, secondId),

                label = "${firstTable.name} + ${secondTable.name}",

                capacity = firstTable.capacity + secondTable.capacity,

                isCombination = true,

                isAvailable =
                    firstTable.isAvailable &&
                            secondTable.isAvailable
            )

        }.sortedBy { it.tableIds.joinToString() }
    }

    /**
     * แสดงตัวเลือกโต๊ะเดี่ยวและโต๊ะรวม
     */
    private fun renderTableOptions(
        tables: List<TableInfo>,
        combinations: List<TableOption>
    ) {

        val singleOptions = tables.map { table ->

            TableOption(
                tableIds = listOf(table.id),
                label = table.name,
                capacity = table.capacity,
                isCombination = false,
                isAvailable = table.isAvailable
            )
        }

        val allOptions = singleOptions + combinations

        // เลือกโต๊ะที่รองรับจำนวนผู้เล่น
        // และมีจำนวนที่นั่งเหลือเกินน้อยที่สุด
        val eligibleOptions = allOptions
            .filter {
                it.isAvailable &&
                        it.capacity >= playerCount &&
                        playerCount > 0
            }
            .sortedWith(
                compareBy<TableOption> {
                    it.capacity - playerCount
                }.thenBy {
                    it.tableIds.size
                }
            )

        // คืนค่าการเลือกเดิม ถ้าโต๊ะยังว่าง
        val restoredOption = eligibleOptions.firstOrNull {

            it.tableIds.toSet() ==
                    previouslySelectedTableIds.toSet()
        }

        selectedOption =
            restoredOption ?: eligibleOptions.firstOrNull()

        floor1Container.removeAllViews()
        floor2Container.removeAllViews()

        addOptionsInRows(
            container = floor1Container,
            options = singleOptions
        )

        addOptionsInRows(
            container = floor2Container,
            options = combinations
        )

        if (selectedOption == null) {

            setNextButtonEnabled(false)

            if (allOptions.isEmpty()) {

                showEmptyMessage(
                    "ยังไม่มีข้อมูลโต๊ะในระบบ"
                )

            } else {

                showToast(
                    "ไม่มีโต๊ะว่างที่รองรับจำนวนผู้เล่นนี้"
                )
            }

        } else {

            setNextButtonEnabled(true)
        }
    }

    /**
     * จัดเรียงโต๊ะเป็นแถว
     */
    private fun addOptionsInRows(
        container: LinearLayout,
        options: List<TableOption>
    ) {

        container.orientation = LinearLayout.VERTICAL

        options.chunked(3).forEach { rowOptions ->

            val row = LinearLayout(requireContext()).apply {

                orientation = LinearLayout.HORIZONTAL

                gravity = android.view.Gravity.CENTER

                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }

            rowOptions.forEach { option ->

                row.addView(
                    createTableView(option)
                )
            }

            container.addView(row)
        }
    }

    /**
     * สร้าง View ของโต๊ะแต่ละตัว
     */
    @SuppressLint("SetTextI18n")
    private fun createTableView(
        option: TableOption
    ): View {

        val tableView = LayoutInflater.from(requireContext())
            .inflate(
                R.layout.item_booking_table,
                null,
                false
            )

        val tableItem = tableView.findViewById<LinearLayout>(
            R.id.tableItem
        )

        val tvTableName = tableView.findViewById<TextView>(
            R.id.tvTableName
        )

        val tvTableCapacity = tableView.findViewById<TextView>(
            R.id.tvTableCapacity
        )

        tvTableName.text = option.label

        tvTableCapacity.text =
            "${option.capacity} ที่นั่ง"

        val canSelect =
            option.isAvailable &&
                    option.capacity >= playerCount

        val isSelected =
            selectedOption?.tableIds?.toSet() ==
                    option.tableIds.toSet()

        when {

            isSelected -> {

                tableItem.setBackgroundResource(
                    R.drawable.bg_status_selected
                )

                setTableTextColor(
                    tableItem,
                    android.R.color.white
                )
            }

            !option.isAvailable -> {

                tableItem.setBackgroundResource(
                    R.drawable.bg_status_booked
                )

                setTableTextColor(
                    tableItem,
                    android.R.color.white
                )

                tableItem.isEnabled = false
                tableItem.isClickable = false
            }

            !canSelect -> {

                tableItem.alpha = 0.35f

                tableItem.isEnabled = false
                tableItem.isClickable = false
            }

            else -> {

                tableItem.setBackgroundResource(
                    R.drawable.bg_status_available
                )
            }
        }

        if (option.isCombination) {

            tableItem.layoutParams =
                LinearLayout.LayoutParams(
                    dp(116),
                    dp(72)
                ).apply {

                    setMargins(
                        dp(4),
                        dp(6),
                        dp(4),
                        dp(6)
                    )
                }

            tvTableName.textSize = 13f
        }

        if (canSelect) {

            tableItem.setOnClickListener {

                selectedOption = option

                previouslySelectedTableIds =
                    ArrayList(option.tableIds)

                updateSelectionAppearance()
            }
        }

        return tableView
    }

    /**
     * อัปเดตสีของโต๊ะเมื่อมีการเปลี่ยนตัวเลือก
     */
    private fun updateSelectionAppearance() {

        floor1Container.removeAllViews()
        floor2Container.removeAllViews()

        val singleOptions = cachedTables.map { table ->

            TableOption(
                tableIds = listOf(table.id),
                label = table.name,
                capacity = table.capacity,
                isCombination = false,
                isAvailable = table.isAvailable
            )
        }

        addOptionsInRows(
            floor1Container,
            singleOptions
        )

        addOptionsInRows(
            floor2Container,
            cachedCombinations
        )

        setNextButtonEnabled(
            selectedOption != null
        )
    }

    /**
     * เปลี่ยนสีข้อความภายในโต๊ะ
     */
    private fun setTableTextColor(
        tableItem: LinearLayout,
        colorRes: Int
    ) {

        for (index in 0 until tableItem.childCount) {

            val child = tableItem.getChildAt(index)

            if (child is TextView) {

                child.setTextColor(
                    ContextCompat.getColor(
                        requireContext(),
                        colorRes
                    )
                )
            }
        }
    }

    /**
     * ส่งข้อมูลไปหน้า Booking1_3
     */
    private fun createBookingBundle(): Bundle {

        val option = selectedOption

        return Bundle().apply {

            putString("selectedDate", selectedDate)

            putString("startTime", startTime)

            putString("endTime", endTime)

            putInt("playerCount", playerCount)

            putString("playMode", playMode)

            // ชื่อโต๊ะสำหรับแสดงผล
            putString(
                "selectedTable",
                option?.label.orEmpty()
            )

            // ID โต๊ะจริงสำหรับเชื่อม Firebase
            putStringArrayList(
                "selectedTables",
                ArrayList(
                    option?.tableIds ?: emptyList()
                )
            )
        }
    }

    /**
     * แปลงวันที่และเวลาเป็น Date
     */
    private fun parseBookingDateTime(
        selectedDate: String,
        time: String
    ): Date? {

        if (
            selectedDate.isBlank() ||
            time.isBlank()
        ) {
            return null
        }

        return try {

            SimpleDateFormat(
                "d/M/yyyy HH:mm",
                Locale.US
            ).apply {

                isLenient = false

            }.parse(
                "$selectedDate $time"
            )

        } catch (_: Exception) {

            null
        }
    }

    /**
     * ตรวจสอบสถานะ Booking ที่ไม่ถือว่าครองโต๊ะแล้ว
     */
    private fun isInactiveBookingStatus(
        status: String
    ): Boolean {

        return status.equals("Cancelled", true) ||
                status.equals("Canceled", true) ||
                status.equals("Completed", true) ||
                status.equals("Finished", true) ||
                status == "ยกเลิกแล้ว" ||
                status == "ยกเลิก" ||
                status == "เสร็จสิ้น"
    }

    /**
     * เปิดหรือปิดปุ่มถัดไป
     */
    private fun setNextButtonEnabled(
        enabled: Boolean
    ) {

        btnNext.isEnabled = enabled

        btnNext.alpha =
            if (enabled) 1f else 0.5f
    }

    /**
     * แสดงข้อความเมื่อไม่มีข้อมูล
     */
    private fun showEmptyMessage(
        message: String
    ) {

        floor1Container.removeAllViews()
        floor2Container.removeAllViews()

        setNextButtonEnabled(false)

        val textView = TextView(requireContext()).apply {

            text = message

            textSize = 14f

            setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    android.R.color.darker_gray
                )
            )

            gravity = android.view.Gravity.CENTER

            setPadding(
                dp(12),
                dp(16),
                dp(12),
                dp(16)
            )
        }

        floor1Container.addView(textView)
    }

    /**
     * แจ้งเตือน
     */
    private fun showToast(
        message: String
    ) {

        Toast.makeText(
            requireContext(),
            message,
            Toast.LENGTH_LONG
        ).show()
    }

    /**
     * แปลง dp เป็น pixel
     */
    private fun dp(
        value: Int
    ): Int {

        return (
                value * resources.displayMetrics.density
                ).toInt()
    }
}