package com.diceplanet.app.ui.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.diceplanet.app.R
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class EditProfileFragment : Fragment() {

    private lateinit var auth: FirebaseAuth

    private lateinit var etUsername: EditText
    private lateinit var etEmail: EditText
    private lateinit var etCurrentPassword: EditText
    private lateinit var etNewPassword: EditText
    private lateinit var etContactName: EditText
    private lateinit var etContactPhone: EditText

    private lateinit var btnSaveProfile: Button
    private lateinit var btnBack: ImageView

    private val databaseUrl =
        "https://project-diceplanet-default-rtdb.asia-southeast1.firebasedatabase.app/"

    private var isSaving = false

    // เก็บข้อมูลเดิมไว้เปรียบเทียบ
    private var originalUsername = ""
    private var originalEmail = ""
    private var originalContactName = ""
    private var originalContactPhone = ""

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(
            R.layout.fragment_edit_profile,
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

        // Connect UI
        etUsername = view.findViewById(R.id.etUsername)
        etEmail = view.findViewById(R.id.etEmail)
        etCurrentPassword = view.findViewById(R.id.etCurrentPassword)
        etNewPassword = view.findViewById(R.id.etNewPassword)
        etContactName = view.findViewById(R.id.etContactName)
        etContactPhone = view.findViewById(R.id.etContactPhone)

        btnSaveProfile = view.findViewById(R.id.btnSaveProfile)
        btnBack = view.findViewById(R.id.btnBack)

        // Back
        btnBack.setOnClickListener {
            findNavController().navigateUp()
        }

        // Check Login
        if (auth.currentUser == null) {
            showToast("กรุณาเข้าสู่ระบบก่อน")
            findNavController().navigateUp()
            return
        }

        // Load Profile
        loadProfile()

        // Save Profile
        btnSaveProfile.setOnClickListener {
            saveProfile()
        }
    }

    // =========================================================
    // Load Profile
    // =========================================================

    private fun loadProfile() {

        val user = auth.currentUser ?: return

        val userRef = FirebaseDatabase
            .getInstance(databaseUrl)
            .reference
            .child("users")
            .child(user.uid)

        userRef.get()
            .addOnSuccessListener { snapshot ->

                if (!isAdded ||
                    auth.currentUser?.uid != user.uid
                ) return@addOnSuccessListener

                originalUsername = snapshot.child("Username")
                    .getValue(String::class.java) ?: ""

                originalEmail = user.email ?: ""

                etEmail.setText(originalEmail)

                originalContactName = snapshot.child("Contact_Name")
                    .getValue(String::class.java) ?: ""

                originalContactPhone = snapshot.child("Contact_Phone")
                    .getValue(String::class.java) ?: ""

                etUsername.setText(originalUsername)
                etEmail.setText(
                    snapshot.child("E-mail")
                        .getValue(String::class.java)
                        ?: originalEmail
                )

                etContactName.setText(originalContactName)
                etContactPhone.setText(originalContactPhone)
            }
            .addOnFailureListener { error ->

                if (!isAdded) return@addOnFailureListener

                showToast(
                    "โหลดข้อมูลไม่สำเร็จ: ${error.localizedMessage}"
                )
            }
    }

    // =========================================================
    // Save Profile
    // =========================================================

    private fun saveProfile() {

        if (isSaving) return

        val user = auth.currentUser

        if (user == null) {
            showToast("กรุณาเข้าสู่ระบบใหม่")
            return
        }

        val username = etUsername.text.toString().trim()
        val newEmail = etEmail.text.toString().trim()
        val currentPassword = etCurrentPassword.text.toString()
        val newPassword = etNewPassword.text.toString()

        val contactName = etContactName.text.toString().trim()
        val contactPhone = etContactPhone.text.toString().trim()

        val oldEmail = user.email?.trim() ?: ""

        // ตรวจสอบว่ามีการเปลี่ยนแปลงหรือไม่
        val usernameChanged = username != originalUsername
        val emailChanged = !newEmail.equals(oldEmail.trim(), ignoreCase = true)
        val contactNameChanged = contactName != originalContactName
        val contactPhoneChanged = contactPhone != originalContactPhone
        val passwordChanged = newPassword.isNotEmpty()

        // เก็บเฉพาะข้อมูลที่เปลี่ยน
        val updates = hashMapOf<String, Any>()

        // =====================================================
        // Validate Username เฉพาะเมื่อเปลี่ยน
        // =====================================================

        if (usernameChanged) {

            if (username.isEmpty()) {
                etUsername.error = "กรุณากรอก Username"
                etUsername.requestFocus()
                return
            }

            if (username.length < 3) {
                etUsername.error = "Username ต้องมีอย่างน้อย 3 ตัวอักษร"
                etUsername.requestFocus()
                return
            }

            updates["Username"] = username
        }

        // =====================================================
        // Validate Email เฉพาะเมื่อเปลี่ยน
        // =====================================================

        if (emailChanged) {

            if (newEmail.isEmpty()) {
                etEmail.error = "กรุณากรอก E-mail"
                etEmail.requestFocus()
                return
            }

            if (!android.util.Patterns.EMAIL_ADDRESS
                    .matcher(newEmail).matches()
            ) {
                etEmail.error = "รูปแบบ E-mail ไม่ถูกต้อง"
                etEmail.requestFocus()
                return
            }

            updates["E-mail"] = newEmail
        }

        // =====================================================
        // Validate Contact Name เฉพาะเมื่อเปลี่ยน
        // =====================================================

        if (contactNameChanged) {

            if (contactName.isEmpty()) {
                etContactName.error = "กรุณากรอกชื่อผู้ติดต่อ"
                etContactName.requestFocus()
                return
            }

            updates["Contact_Name"] = contactName
        }

        // =====================================================
        // Validate Contact Phone เฉพาะเมื่อเปลี่ยน
        // =====================================================

        if (contactPhoneChanged) {

            if (!contactPhone.matches(Regex("^[0-9]{9,10}$"))) {
                etContactPhone.error = "กรุณากรอกเบอร์โทรศัพท์ 9-10 หลัก"
                etContactPhone.requestFocus()
                return
            }

            updates["Contact_Phone"] = contactPhone
        }

        // =====================================================
        // Validate New Password
        // =====================================================

        if (passwordChanged && newPassword.length < 6) {
            etNewPassword.error = "รหัสผ่านต้องมีอย่างน้อย 6 ตัวอักษร"
            etNewPassword.requestFocus()
            return
        }

        // =====================================================
        // Check Changes
        // =====================================================

        if (updates.isEmpty() && !passwordChanged) {
            showToast("ไม่มีข้อมูลที่เปลี่ยนแปลง")
            return
        }

        // =====================================================
        // Re-authentication
        // ต้องยืนยันตัวตนเฉพาะเมื่อเปลี่ยน Email หรือ Password
        // =====================================================

        if (emailChanged || passwordChanged) {

            if (currentPassword.isEmpty()) {
                etCurrentPassword.error =
                    "กรุณากรอกรหัสผ่านปัจจุบัน"
                etCurrentPassword.requestFocus()
                return
            }

            if (oldEmail.isEmpty()) {
                showToast("ไม่พบ E-mail ของบัญชีนี้")
                return
            }

            isSaving = true
            setLoading(true)

            val credential = EmailAuthProvider.getCredential(
                oldEmail,
                currentPassword
            )

            user.reauthenticate(credential)
                .addOnSuccessListener {

                    if (!isAdded) return@addOnSuccessListener

                    updateAuthentication(
                        user.uid,
                        newEmail,
                        newPassword,
                        emailChanged,
                        passwordChanged,
                        updates
                    )
                }
                .addOnFailureListener { error ->

                    if (!isAdded) return@addOnFailureListener

                    finishSaving()

                    etCurrentPassword.error =
                        "รหัสผ่านปัจจุบันไม่ถูกต้อง"

                    showToast(
                        "ยืนยันตัวตนไม่สำเร็จ: ${error.localizedMessage}"
                    )
                }

        } else {

            // ถ้าเปลี่ยนเฉพาะข้อมูลทั่วไป ไม่ต้องใช้ Password
            isSaving = true
            setLoading(true)

            updateDatabase(user.uid, updates)
        }
    }

    // =========================================================
    // Update Firebase Authentication
    // =========================================================

    private fun updateAuthentication(
        uid: String,
        newEmail: String,
        newPassword: String,
        emailChanged: Boolean,
        passwordChanged: Boolean,
        updates: HashMap<String, Any>
    ) {

        val user = auth.currentUser ?: run {
            finishSaving()
            return
        }

        fun updatePasswordIfNeeded() {

            if (!passwordChanged) {
                updateDatabase(uid, updates)
                return
            }

            user.updatePassword(newPassword)
                .addOnSuccessListener {

                    if (!isAdded) return@addOnSuccessListener

                    updateDatabase(uid, updates)
                }
                .addOnFailureListener { error ->

                    if (!isAdded) return@addOnFailureListener

                    finishSaving()

                    showToast(
                        "เปลี่ยนรหัสผ่านไม่สำเร็จ: ${error.localizedMessage}"
                    )
                }
        }

        if (emailChanged) {

            user.updateEmail(newEmail)
                .addOnSuccessListener {

                    if (!isAdded) return@addOnSuccessListener

                    updatePasswordIfNeeded()
                }
                .addOnFailureListener { error ->

                    if (!isAdded) return@addOnFailureListener

                    finishSaving()

                    showToast(
                        "เปลี่ยน E-mail ไม่สำเร็จ: ${error.localizedMessage}"
                    )
                }

        } else {

            updatePasswordIfNeeded()
        }
    }

    // =========================================================
    // Update Realtime Database
    // =========================================================

    private fun updateDatabase(
        uid: String,
        updates: HashMap<String, Any>
    ) {

        if (updates.isEmpty()) {
            finishSaving()
            showToast("เปลี่ยนข้อมูลสำเร็จ")
            findNavController().navigateUp()
            return
        }

        FirebaseDatabase
            .getInstance(databaseUrl)
            .reference
            .child("users")
            .child(uid)
            .updateChildren(updates)
            .addOnSuccessListener {

                if (!isAdded) return@addOnSuccessListener

                finishSaving()

                showToast("บันทึกข้อมูลสำเร็จ")

                findNavController().navigateUp()
            }
            .addOnFailureListener { error ->

                if (!isAdded) return@addOnFailureListener

                finishSaving()

                showToast(
                    "บันทึกข้อมูลไม่สำเร็จ: ${error.localizedMessage}"
                )
            }
    }

    // =========================================================
    // Loading State
    // =========================================================

    private fun setLoading(loading: Boolean) {

        btnSaveProfile.isEnabled = !loading

        btnSaveProfile.text =
            if (loading) "กำลังบันทึก..."
            else "บันทึกข้อมูล"
    }

    private fun finishSaving() {
        isSaving = false
        setLoading(false)
    }

    // =========================================================
    // Toast
    // =========================================================

    private fun showToast(message: String) {

        Toast.makeText(
            requireContext(),
            message,
            Toast.LENGTH_SHORT
        ).show()
    }
}