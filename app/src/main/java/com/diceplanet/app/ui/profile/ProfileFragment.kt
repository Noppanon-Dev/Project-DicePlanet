package com.diceplanet.app.ui.profile

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.diceplanet.app.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class ProfileFragment : Fragment() {

    private lateinit var auth: FirebaseAuth

    private lateinit var tvLoginTitle: TextView
    private lateinit var tvLoginDescription: TextView
    private lateinit var btnLogin: Button

    private lateinit var optionLogin: View
    private lateinit var optionEditProfile: View

    private val databaseUrl =
        "https://project-diceplanet-default-rtdb.asia-southeast1.firebasedatabase.app/"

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

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        auth = FirebaseAuth.getInstance()

        // =====================================================
        // เชื่อม UI
        // =====================================================

        tvLoginTitle = view.findViewById(R.id.tvLoginTitle)
        tvLoginDescription = view.findViewById(R.id.tvLoginDescription)
        btnLogin = view.findViewById(R.id.btnLogin)

        optionLogin = view.findViewById(R.id.optionLogin)
        optionEditProfile = view.findViewById(R.id.optionEditProfile)

        // =====================================================
        // แก้ไขข้อมูลส่วนตัว
        // =====================================================

        optionEditProfile.setOnClickListener {

            if (auth.currentUser == null) {
                showToast("กรุณาเข้าสู่ระบบก่อน")
                return@setOnClickListener
            }

            findNavController().navigate(
                R.id.editProfileFragment
            )
        }

        // =====================================================
        // Notification
        // =====================================================

        view.findViewById<View>(R.id.btnNotification)
            .setOnClickListener {
                findNavController().navigate(
                    R.id.loginFragment
                )
            }

        // =====================================================
        // Setting
        // =====================================================

        view.findViewById<View>(R.id.btnSetting)
            .setOnClickListener {
                showToast("หน้าตั้งค่ายังไม่เปิดให้ใช้งาน")
            }

        // =====================================================
        // Language
        // =====================================================

        view.findViewById<View>(R.id.optionLanguage)
            .setOnClickListener {
                showToast("ฟีเจอร์เปลี่ยนภาษายังไม่เปิดให้ใช้งาน")
            }

        // =====================================================
        // Contact
        // =====================================================

        view.findViewById<View>(R.id.optionContact)
            .setOnClickListener {

                try {
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse(
                            "https://www.facebook.com/profile.php?id=61576147981845"
                        )
                    )

                    startActivity(intent)

                } catch (e: Exception) {
                    showToast("ไม่สามารถเปิดลิงก์ได้")
                }
            }

        // =====================================================
        // About
        // =====================================================

        view.findViewById<View>(R.id.optionAbout)
            .setOnClickListener {
                showToast("Dice Planet Version Beta1.0")
            }

        // =====================================================
        // Login / Logout
        // =====================================================

        btnLogin.setOnClickListener {

            if (auth.currentUser != null) {
                logout()
            } else {
                findNavController().navigate(
                    R.id.loginFragment
                )
            }
        }

        optionLogin.setOnClickListener {
            findNavController().navigate(
                R.id.loginFragment
            )
        }

        // =====================================================
        // โหลดข้อมูล Profile
        // =====================================================

        updateProfile()
    }

    override fun onResume() {
        super.onResume()

        if (::auth.isInitialized) {
            updateProfile()
        }
    }

    // =====================================================
    // Update Profile
    // =====================================================

    private fun updateProfile() {

        val currentUser = auth.currentUser

        if (currentUser == null) {
            showGuestProfile()
            return
        }

        // แสดงเมนูแก้ไขข้อมูลเมื่อเข้าสู่ระบบแล้ว
        optionEditProfile.visibility = View.VISIBLE
        optionLogin.visibility = View.GONE

        tvLoginTitle.text = "กำลังโหลดข้อมูล..."
        tvLoginDescription.text = currentUser.email ?: ""

        btnLogin.text = "ออกจากระบบ"

        val database = FirebaseDatabase
            .getInstance(databaseUrl)
            .reference

        val userRef = database
            .child("users")
            .child(currentUser.uid)

        userRef.get()
            .addOnSuccessListener { snapshot ->

                if (!isAdded ||
                    auth.currentUser?.uid != currentUser.uid
                ) {
                    return@addOnSuccessListener
                }

                val username = snapshot
                    .child("Username")
                    .getValue(String::class.java)

                val email = snapshot
                    .child("E-mail")
                    .getValue(String::class.java)
                    ?: currentUser.email
                    ?: ""

                val roleId = snapshot
                    .child("ID_Role")
                    .getValue(String::class.java)

                tvLoginTitle.text =
                    username ?: "สมาชิก Dice Planet"

                if (roleId.isNullOrEmpty()) {
                    tvLoginDescription.text = email
                    return@addOnSuccessListener
                }

                // โหลดชื่อ Role
                database
                    .child("roles")
                    .child(roleId)
                    .child("Role_Name")
                    .get()
                    .addOnSuccessListener { roleSnapshot ->

                        if (!isAdded ||
                            auth.currentUser?.uid != currentUser.uid
                        ) {
                            return@addOnSuccessListener
                        }

                        val roleName = roleSnapshot
                            .getValue(String::class.java)

                        tvLoginDescription.text =
                            if (!roleName.isNullOrEmpty()) {
                                "$email\n$roleName"
                            } else {
                                email
                            }
                    }
                    .addOnFailureListener {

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

                tvLoginTitle.text = "สมาชิก Dice Planet"
                tvLoginDescription.text =
                    currentUser.email ?: ""

                showToast(
                    "โหลดข้อมูลไม่สำเร็จ: ${error.localizedMessage}"
                )
            }
    }

    // =====================================================
    // Guest Profile
    // =====================================================

    private fun showGuestProfile() {

        tvLoginTitle.text = "เข้าสู่ระบบ"

        tvLoginDescription.text =
            "เข้าสู่ระบบเพื่อใช้งานฟีเจอร์\nและสิทธิประโยชน์ของคุณ"

        btnLogin.text = "เข้าสู่ระบบ"

        optionLogin.visibility = View.VISIBLE
        optionEditProfile.visibility = View.GONE
    }

    // =====================================================
    // Logout
    // =====================================================

    private fun logout() {

        auth.signOut()

        showGuestProfile()

        showToast("ออกจากระบบสำเร็จ")
    }

    // =====================================================
    // Toast
    // =====================================================

    private fun showToast(message: String) {

        Toast.makeText(
            requireContext(),
            message,
            Toast.LENGTH_SHORT
        ).show()
    }
}