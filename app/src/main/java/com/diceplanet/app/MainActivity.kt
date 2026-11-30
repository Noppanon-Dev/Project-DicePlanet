package com.diceplanet.app

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowInsetsControllerCompat
import androidx.navigation.NavController
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import com.diceplanet.app.ui.auth.RoleManager
import com.diceplanet.app.ui.auth.UserRole
import com.google.android.material.bottomnavigation.BottomNavigationView

// หน้าหลักของแอป ใช้ควบคุมการเปลี่ยนหน้าและ Bottom Navigation
class MainActivity : AppCompatActivity() {

    // ตัวควบคุมการเปลี่ยนหน้าในแอป
    private lateinit var navController: NavController

    // ตัวควบคุมเมนูด้านล่างของแอป
    private lateinit var bottomNavigation: BottomNavigationView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // แสดง Layout หลักของแอป
        setContentView(R.layout.activity_main)

        // กำหนดไอคอน Status Bar ให้เป็นสีเข้ม
        WindowInsetsControllerCompat(
            window,
            window.decorView
        ).isAppearanceLightStatusBars = true

        // ค้นหา Navigation Host จาก Layout
        val navHostFragment =
            supportFragmentManager.findFragmentById(
                R.id.nav_host_fragment
            ) as NavHostFragment

        // เชื่อมต่อ NavController
        navController = navHostFragment.navController

        // เชื่อมต่อ Bottom Navigation
        bottomNavigation =
            findViewById(R.id.bottom_navigation)

        // ==========================================
        // Bottom Navigation
        // ==========================================

        bottomNavigation.setOnItemSelectedListener { item ->

            when (item.itemId) {

                R.id.homeFragment -> {
                    openHomeByRole()
                    true
                }

                R.id.boardgameFragment -> {
                    navigateTo(R.id.boardgameFragment)
                    true
                }

                R.id.bookingFragment -> {
                    openProtectedDestination(
                        R.id.bookingFragment
                    )
                    true
                }

                R.id.memberFragment -> {
                    openProtectedDestination(
                        R.id.memberFragment
                    )
                    true
                }

                R.id.profileFragment -> {
                    navigateTo(R.id.profileFragment)
                    true
                }

                else -> false
            }
        }

        // ==========================================
        // ตรวจสอบ Destination เมื่อเปลี่ยนหน้า
        // ==========================================

        navController.addOnDestinationChangedListener {
                _, destination, _ ->

            // ซ่อน Bottom Navigation ในหน้า Login และ Register
            bottomNavigation.visibility =
                if (
                    destination.id == R.id.loginFragment ||
                    destination.id == R.id.registerFragment
                ) {
                    View.GONE
                } else {
                    View.VISIBLE
                }

            // กำหนดเมนูที่เลือกตามหน้าปัจจุบัน
            when (destination.id) {

                R.id.homeFragment,
                R.id.staffHomeFragment -> {

                    bottomNavigation.menu
                        .findItem(R.id.homeFragment)
                        .isChecked = true
                }

                R.id.boardgameFragment,
                R.id.boardgameDetailFragment -> {

                    bottomNavigation.menu
                        .findItem(R.id.boardgameFragment)
                        .isChecked = true
                }

                R.id.bookingFragment,
                R.id.booking1_1Fragment,
                R.id.booking1_2Fragment,
                R.id.booking1_3Fragment,
                R.id.booking1_4Fragment,
                R.id.booking1_5Fragment -> {

                    bottomNavigation.menu
                        .findItem(R.id.bookingFragment)
                        .isChecked = true
                }

                R.id.memberFragment,
                R.id.privilegeFragment -> {

                    bottomNavigation.menu
                        .findItem(R.id.memberFragment)
                        .isChecked = true
                }

                R.id.profileFragment -> {

                    bottomNavigation.menu
                        .findItem(R.id.profileFragment)
                        .isChecked = true
                }
            }
        }
    }

    // ==========================================
    // เปิดหน้า Home ตาม Role
    // ==========================================

    private fun openHomeByRole() {

        RoleManager.getCurrentRole { role ->

            if (isFinishing || isDestroyed) {
                return@getCurrentRole
            }

            when (role) {

                UserRole.GUEST,
                UserRole.MEMBER -> {
                    navigateTo(R.id.homeFragment)
                }

                UserRole.STAFF -> {
                    navigateTo(R.id.staffHomeFragment)
                }

                UserRole.UNKNOWN -> {

                    Toast.makeText(
                        this,
                        "ไม่สามารถตรวจสอบสิทธิ์ผู้ใช้ได้",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    // ==========================================
    // เปลี่ยนหน้าแบบปกติ
    // ==========================================

    private fun navigateTo(destinationId: Int) {

        // ตรวจสอบว่าปัจจุบันอยู่หน้าเดิมหรือไม่
        if (navController.currentDestination?.id == destinationId) {
            return
        }

        // ตรวจสอบว่าปลายทางมีอยู่ใน Navigation Graph
        val destination =
            navController.graph.findNode(destinationId)

        if (destination == null) {
            Toast.makeText(
                this,
                "ไม่พบหน้าที่ต้องการเปิด",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        // เปลี่ยนไปยังหน้าที่กำหนด
        navController.navigate(
            destinationId,
            null,
            NavOptions.Builder()
                .setLaunchSingleTop(true)
                .build()
        )
    }

    // ==========================================
    // ตรวจสอบสิทธิ์ก่อนเข้า Booking และ Member
    // ==========================================

    private fun openProtectedDestination(
        destinationId: Int
    ) {

        RoleManager.getCurrentRole { role ->

            if (isFinishing || isDestroyed) {
                return@getCurrentRole
            }

            when (role) {

                // ผู้ใช้ Guest ต้องเข้าสู่ระบบก่อน
                UserRole.GUEST -> {

                    navigateTo(R.id.loginFragment)
                }

                // Member และ Staff สามารถเข้าใช้งานได้
                UserRole.MEMBER,
                UserRole.STAFF -> {

                    navigateTo(destinationId)
                }

                // ไม่สามารถตรวจสอบสิทธิ์
                UserRole.UNKNOWN -> {

                    Toast.makeText(
                        this,
                        "ไม่สามารถตรวจสอบสิทธิ์ผู้ใช้ได้",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }
}
