package com.diceplanet.app.ui.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

// ประเภท Role ของผู้ใช้งาน
enum class UserRole {
    GUEST,
    MEMBER,
    STAFF,
    UNKNOWN
}

// Object สำหรับจัดการและตรวจสอบ Role ของผู้ใช้งาน
object RoleManager {

    // URL ของ Firebase Realtime Database
    private const val DATABASE_URL =
        "https://project-diceplanet-default-rtdb.asia-southeast1.firebasedatabase.app/"

    // เชื่อมต่อกับ Firebase Authentication
    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    // เชื่อมต่อกับ Firebase Realtime Database
    private val database
        get() = FirebaseDatabase
            .getInstance(DATABASE_URL)
            .reference

    // อ่าน Role ของผู้ใช้งานปัจจุบัน
    fun getCurrentRole(onResult: (UserRole) -> Unit) {

        // ตรวจสอบว่ามีผู้ใช้งาน Login อยู่หรือไม่
        val currentUser = auth.currentUser

        // ถ้าไม่ได้ Login ให้เป็น Guest
        if (currentUser == null) {
            onResult(UserRole.GUEST)
            return
        }

        // อ่านข้อมูล ID_Role จาก users/{uid}
        database.child("users")
            .child(currentUser.uid)
            .child("ID_Role")
            .addListenerForSingleValueEvent(

                object : ValueEventListener {

                    // ทำงานเมื่ออ่าน ID_Role สำเร็จ
                    override fun onDataChange(snapshot: DataSnapshot) {

                        val roleId = snapshot.getValue(String::class.java)

                        // ถ้าไม่มี ID_Role ให้เป็น UNKNOWN
                        if (roleId.isNullOrEmpty()) {
                            onResult(UserRole.UNKNOWN)
                            return
                        }

                        // นำ ID_Role ไปค้นหา Role_Name
                        database.child("roles")
                            .child(roleId)
                            .child("Role_Name")
                            .addListenerForSingleValueEvent(

                                object : ValueEventListener {

                                    // ทำงานเมื่ออ่าน Role_Name สำเร็จ
                                    override fun onDataChange(
                                        roleSnapshot: DataSnapshot
                                    ) {

                                        // ดึงชื่อ Role จาก Database
                                        val roleName =
                                            roleSnapshot.getValue(String::class.java)

                                        // แปลง Role_Name เป็น UserRole
                                        val userRole = when (roleName) {

                                            "Guest" -> UserRole.GUEST

                                            "Member" -> UserRole.MEMBER

                                            "Staff" -> UserRole.STAFF

                                            // ถ้าไม่ตรงกับ Role ที่กำหนด
                                            else -> UserRole.UNKNOWN
                                        }

                                        // ส่งผลลัพธ์กลับไปยัง MainActivity
                                        onResult(userRole)
                                    }

                                    // ไม่สามารถอ่าน Role_Name ได้
                                    override fun onCancelled(
                                        error: DatabaseError
                                    ) {
                                        onResult(UserRole.UNKNOWN)
                                    }
                                }
                            )
                    }

                    // ไม่สามารถอ่าน ID_Role ได้
                    override fun onCancelled(error: DatabaseError) {
                        onResult(UserRole.UNKNOWN)
                    }
                }
            )
    }
}
