package com.diceplanet.app.ui.profile

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.diceplanet.app.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class ProfileFragment : Fragment() {

    // Firebase Authentication
    private lateinit var auth: FirebaseAuth

    // ตัวแปรสำหรับส่วน Login
    private lateinit var tvLoginTitle: TextView
    private lateinit var tvLoginDescription: TextView
    private lateinit var btnLogin: Button
    private lateinit var optionLogin: View

    // URL ของ Firebase Realtime Database
    private val databaseUrl =
        "https://project-diceplanet-default-rtdb.asia-southeast1.firebasedatabase.app/"

    // สร้างหน้าจอ Profile
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(
            R.layout.fragment_profile,
            container,
            false
        )
    }

    // เริ่มทำงานหลังจากสร้างหน้าจอ Profile แล้ว
    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        // เชื่อมต่อ Firebase Authentication
        auth = FirebaseAuth.getInstance()

        // เชื่อม TextView และปุ่มกับ XML
        tvLoginTitle =
            view.findViewById(R.id.tvLoginTitle)

        tvLoginDescription =
            view.findViewById(R.id.tvLoginDescription)

        btnLogin =
            view.findViewById(R.id.btnLogin)

        optionLogin =
            view.findViewById(R.id.optionLogin)

        // Notification
        view.findViewById<View>(R.id.btnNotification)
            .setOnClickListener {
                findNavController().navigate(
                    R.id.loginFragment
                )
            }

        // Setting
        view.findViewById<View>(R.id.btnSetting)
            .setOnClickListener {
                showToast("หน้าตั้งค่ายังไม่เปิดให้ใช้งาน")
            }

        // Login Card
        btnLogin.setOnClickListener {
            if (auth.currentUser != null) {
                logout()
            } else {
                findNavController().navigate(
                    R.id.loginFragment
                )
            }
        }

        // Language
        view.findViewById<View>(R.id.optionLanguage)
            .setOnClickListener {
                showToast(
                    "ระบบเปลี่ยนภาษาจะเปิดให้ใช้งานภายหลัง"
                )
            }

        // Contact
        view.findViewById<View>(R.id.optionContact)
            .setOnClickListener {

                val shopUrl =
                    "https://www.facebook.com/profile.php?id=61576147981845"

                val intent = Intent(
                    Intent.ACTION_VIEW,
                    shopUrl.toUri()
                )

                startActivity(intent)
            }

        // About
        view.findViewById<View>(R.id.optionAbout)
            .setOnClickListener {
                showToast("Dice Planet Version Beta1.0")
            }

        // Login Option
        optionLogin.setOnClickListener {
            findNavController().navigate(
                R.id.loginFragment
            )
        }

        // โหลดสถานะบัญชี
        updateProfile()
    }

    // ทำงานเมื่อกลับมาหน้า Profile
    override fun onResume() {
        super.onResume()

        // ตรวจสอบสถานะอีกครั้ง
        if (::auth.isInitialized) {
            updateProfile()
        }
    }

    // โหลดข้อมูลบัญชีจาก Firebase
    private fun updateProfile() {

        val currentUser = auth.currentUser

        // ถ้ายังไม่ได้ Login ให้แสดงหน้า Guest
        if (currentUser == null) {
            showGuestProfile()
            return
        }

        // แสดงข้อมูลระหว่างรอโหลด
        tvLoginTitle.text = "กำลังโหลดข้อมูล..."

        tvLoginDescription.text =
            currentUser.email ?: ""

        btnLogin.text = "ออกจากระบบ"
        optionLogin.visibility = View.GONE

        // เชื่อมต่อ Realtime Database
        val database = FirebaseDatabase
            .getInstance(databaseUrl)
            .reference

        // ตำแหน่งข้อมูลผู้ใช้
        // users/{uid}
        val userRef = database
            .child("users")
            .child(currentUser.uid)

        // อ่านข้อมูลผู้ใช้
        userRef.get()
            .addOnSuccessListener { snapshot ->

                // ตรวจสอบว่ายังอยู่หน้า Profile
                // และยังเป็นบัญชีเดิมหรือไม่
                if (!isAdded ||
                    auth.currentUser?.uid != currentUser.uid
                ) {
                    return@addOnSuccessListener
                }

                // อ่าน Username จาก Field ใหม่
                val username = snapshot
                    .child("Username")
                    .getValue(String::class.java)

                // อ่าน Email จาก Field ใหม่
                val email = snapshot
                    .child("E-mail")
                    .getValue(String::class.java)
                    ?: currentUser.email
                    ?: ""

                // อ่าน ID_Role ของผู้ใช้
                val roleId = snapshot
                    .child("ID_Role")
                    .getValue(String::class.java)

                // แสดง Username
                tvLoginTitle.text =
                    username ?: "สมาชิก Dice Planet"

                // ถ้าไม่มี ID_Role ให้แสดงเฉพาะ Email
                if (roleId.isNullOrEmpty()) {
                    tvLoginDescription.text = email
                    return@addOnSuccessListener
                }

                // ค้นหาชื่อ Role จาก roles/{ID_Role}
                database.child("roles")
                    .child(roleId)
                    .child("Role_Name")
                    .get()
                    .addOnSuccessListener { roleSnapshot ->

                        // ตรวจสอบบัญชีอีกครั้ง
                        if (!isAdded ||
                            auth.currentUser?.uid != currentUser.uid
                        ) {
                            return@addOnSuccessListener
                        }

                        // อ่านชื่อ Role
                        val roleName = roleSnapshot
                            .getValue(String::class.java)

                        // แสดง Email และ Role
                        tvLoginDescription.text =
                            if (!roleName.isNullOrEmpty()) {
                                "$email\n$roleName"
                            } else {
                                email
                            }
                    }
                    .addOnFailureListener {

                        // ถ้าอ่าน Role ไม่สำเร็จ
                        // ยังสามารถแสดง Email ได้
                        if (isAdded &&
                            auth.currentUser?.uid == currentUser.uid
                        ) {
                            tvLoginDescription.text = email
                        }
                    }
            }
            .addOnFailureListener { error ->

                if (!isAdded ||
                    auth.currentUser?.uid != currentUser.uid
                ) {
                    return@addOnFailureListener
                }

                // ถ้าโหลดข้อมูลไม่สำเร็จ
                tvLoginTitle.text = "สมาชิก Dice Planet"

                tvLoginDescription.text =
                    currentUser.email ?: ""

                showToast(
                    "โหลดข้อมูลไม่สำเร็จ: ${error.localizedMessage}"
                )
            }
    }

    // แสดงหน้า Profile สำหรับ Guest
    private fun showGuestProfile() {

        tvLoginTitle.text = "เข้าสู่ระบบ"

        tvLoginDescription.text =
            "เข้าสู่ระบบเพื่อใช้งานฟีเจอร์\nและสิทธิประโยชน์ของคุณ"

        btnLogin.text = "เข้าสู่ระบบ"

        optionLogin.visibility = View.VISIBLE
    }

    // ออกจากระบบ
    private fun logout() {

        auth.signOut()

        // กลับไปแสดงหน้า Guest
        showGuestProfile()

        showToast("ออกจากระบบสำเร็จ")
    }

    // แสดงข้อความแจ้งเตือน
    private fun showToast(message: String) {
        context?.let {
            Toast.makeText(
                it,
                message,
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
