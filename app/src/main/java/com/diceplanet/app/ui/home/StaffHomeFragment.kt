
package com.diceplanet.app.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.diceplanet.app.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class StaffHomeFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(
            R.layout.fragment_staff_home,
            container,
            false
        )
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        setupDate(view)
        setupGreeting(view)
        setupShortcut(view)
        setupNotification(view)
    }

    // แสดงวันที่ปัจจุบัน
    private fun setupDate(view: View) {
        val txtDate = view.findViewById<TextView>(
            R.id.txtStaffDate
        )

        val dateFormat = SimpleDateFormat(
            "d MMMM yyyy",
            Locale("th", "TH")
        )

        txtDate.text = dateFormat.format(Date())
    }

    // แสดงคำทักทายตามเวลา
    private fun setupGreeting(view: View) {
        val txtGreeting = view.findViewById<TextView>(
            R.id.txtStaffGreeting
        )

        val hour = Calendar.getInstance()
            .get(Calendar.HOUR_OF_DAY)

        txtGreeting.text = when (hour) {
            in 5..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            else -> "Good Evening"
        }
    }

    // ตั้งค่าปุ่มเมนูลัด
    private fun setupShortcut(view: View) {

        view.findViewById<View>(R.id.btnNewTable)
            .setOnClickListener {
                showMessage("เพิ่มโต๊ะใหม่")
            }

        view.findViewById<View>(R.id.btnNewCategory)
            .setOnClickListener {
                showMessage("เพิ่มหมวดหมู่")
            }

        view.findViewById<View>(R.id.btnEditShortcut)
            .setOnClickListener {
                showMessage("แก้ไขเมนูลัด")
            }
    }

    // ปุ่มแจ้งเตือน
    private fun setupNotification(view: View) {
        view.findViewById<View>(R.id.btnStaffNotification)
            .setOnClickListener {
                showMessage("การแจ้งเตือน")
            }
    }

    // แสดงข้อความ
    private fun showMessage(message: String) {
        Toast.makeText(
            requireContext(),
            message,
            Toast.LENGTH_SHORT
        ).show()
    }
}
