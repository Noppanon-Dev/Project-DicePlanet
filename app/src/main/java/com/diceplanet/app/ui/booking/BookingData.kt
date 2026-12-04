package com.diceplanet.app.ui.booking

data class BookingData(
    val bookingId: String,
    val selectedDate: String,
    val startTime: String,
    val endTime: String,
    val selectedTable: List<String>,
    val playerCount: Int,
    val gameName: String,
    val contactName: String,
    val contactPhone: String,
    val playMode: String = "hourly",
    var status: String = "รอการยืนยัน",

    // ข้อมูลผู้ใช้และเกม
    val userId: String = "",
    val gameId: String = "",

    // โต๊ะที่ Staff จัดให้ (ไม่ใช่โต๊ะที่ลูกค้าเลือกตอนจอง)
    val assignedTable: String = ""
)
