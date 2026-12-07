package com.diceplanet.app.ui.member

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.diceplanet.app.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.journeyapps.barcodescanner.BarcodeEncoder
import androidx.navigation.fragment.findNavController

class MemberFragment : Fragment() {

    companion object {
        private const val EXP_PER_LEVEL = 100
        private const val MAX_LEVEL = 80
        private const val MAX_EXP = EXP_PER_LEVEL * MAX_LEVEL
    }

    private val databaseUrl =
        "https://project-diceplanet-default-rtdb.asia-southeast1.firebasedatabase.app/"

    private val auth by lazy {
        FirebaseAuth.getInstance()
    }

    private val database by lazy {
        FirebaseDatabase.getInstance(databaseUrl).reference
    }

    private lateinit var tvMemberName: TextView
    private lateinit var tvMemberId: TextView
    private lateinit var tvMemberLevel: TextView
    private lateinit var tvLevel: TextView
    private lateinit var tvExp: TextView
    private lateinit var tvExpPercent: TextView

    private lateinit var imgMemberPlanet: ImageView
    private lateinit var progressExp: ProgressBar

    private var memberId = ""
    private var memberName = ""
    private var memberLevel = 1
    private var memberExp = 0

    private data class PlanetInfo(
        val name: String,
        val image: Int
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(
            R.layout.fragment_member,
            container,
            false
        )
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        bindViews(view)

        view.findViewById<View>(R.id.btnShowQr)
            .setOnClickListener {
                showQrCode()
            }

        view.findViewById<View>(R.id.btnPrivilege)
            .setOnClickListener {
                findNavController().navigate(
                    R.id.privilegeFragment
                )
            }

        view.findViewById<View>(R.id.tvAllHistory)
            .setOnClickListener {
                showToast("ระบบประวัติสมาชิกกำลังพัฒนา")
            }

        val btnCopyMemberId =
            view.findViewById<TextView>(R.id.btnCopyMemberId)

        btnCopyMemberId.setOnClickListener {
            if (memberId.isNotBlank()) {
                val clipboard = requireContext()
                    .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

                val clip = ClipData.newPlainText("Member ID", memberId)
                clipboard.setPrimaryClip(clip)

                showToast("คัดลอก Member ID แล้ว")
            }
        }

        loadMemberData()
    }

    private fun bindViews(view: View) {
        tvMemberName = view.findViewById(R.id.tvMemberName)
        tvMemberId = view.findViewById(R.id.tvMemberId)
        tvMemberLevel = view.findViewById(R.id.tvMemberLevel)
        tvLevel = view.findViewById(R.id.tvLevel)
        tvExp = view.findViewById(R.id.tvExp)
        tvExpPercent = view.findViewById(R.id.tvExpPercent)

        imgMemberPlanet = view.findViewById(R.id.imgMemberPlanet)
        progressExp = view.findViewById(R.id.progressExp)

        progressExp.max = 100
    }

    // ------------------------------------------
    // LOAD FIREBASE DATA
    // ------------------------------------------

    private fun loadMemberData() {
        val user = auth.currentUser

        if (user == null) {
            showToast("กรุณาเข้าสู่ระบบก่อน")
            return
        }

        database.child("users")
            .child(user.uid)
            .get()
            .addOnSuccessListener { snapshot ->

                if (!isAdded || auth.currentUser?.uid != user.uid) {
                    return@addOnSuccessListener
                }

                if (!snapshot.exists()) {
                    showToast("ไม่พบข้อมูลสมาชิก")
                    return@addOnSuccessListener
                }

                memberName = snapshot.child("Username")
                    .getValue(String::class.java)
                    ?: "Member"

                memberId = snapshot.child("ID_User")
                    .getValue(String::class.java)
                    ?: user.uid

                val savedLevel = (
                        snapshot.child("Member_Level").value as? Number
                        )?.toInt() ?: 1

                memberExp = (
                        snapshot.child("Member_EXP").value as? Number
                        )?.toInt() ?: 0

                memberExp = memberExp.coerceAtLeast(0)

                // 100 EXP per level; Level is capped at 80.
                memberLevel = ((memberExp / EXP_PER_LEVEL) + 1)
                    .coerceIn(1, MAX_LEVEL)

                if (savedLevel != memberLevel) {
                    database.child("users")
                        .child(user.uid)
                        .child("Member_Level")
                        .setValue(memberLevel)
                        .addOnFailureListener { error ->
                            if (isAdded) {
                                showToast(
                                    "บันทึก Level ไม่สำเร็จ: ${error.message}"
                                )
                            }
                        }
                }

                updateMemberUI()
            }
            .addOnFailureListener { error ->
                if (!isAdded) return@addOnFailureListener

                showToast("โหลดข้อมูลไม่สำเร็จ: ${error.message}")
            }
    }

    // ------------------------------------------
    // PLANET RANK
    // Order: smallest to largest planet
    // ------------------------------------------

    private fun getPlanetInfo(level: Int): PlanetInfo {
        return when (level.coerceIn(1, MAX_LEVEL)) {
            in 1..9 -> PlanetInfo(
                "MERCURY",
                R.drawable.planet_mercury
            )

            in 10..19 -> PlanetInfo(
                "MARS",
                R.drawable.planet_mars
            )

            in 20..29 -> PlanetInfo(
                "VENUS",
                R.drawable.planet_venus
            )

            in 30..39 -> PlanetInfo(
                "EARTH",
                R.drawable.planet_earth
            )

            in 40..49 -> PlanetInfo(
                "NEPTUNE",
                R.drawable.planet_neptune
            )

            in 50..59 -> PlanetInfo(
                "URANUS",
                R.drawable.planet_uranus
            )

            in 60..69 -> PlanetInfo(
                "SATURN",
                R.drawable.planet_saturn
            )

            in 70..80 -> PlanetInfo(
                "JUPITER",
                R.drawable.planet_jupiter
            )

            else -> PlanetInfo(
                "UNKNOW",
                R.drawable.planet_earth
            )
        }
    }

    // ------------------------------------------
    // UPDATE MEMBER UI
    // ------------------------------------------

    private fun updateMemberUI() {
        val planet = getPlanetInfo(memberLevel)

        tvMemberName.text = memberName
        tvMemberId.text = memberId

        tvMemberLevel.text = planet.name
        tvLevel.text = "LEVEL $memberLevel"

        imgMemberPlanet.setImageResource(planet.image)

        tvExp.text = "$memberExp EXP"

        // Show progress within the current level.
        // At 8,000 EXP, Level 80 is fully completed.
        val progressPercent = if (memberExp >= MAX_EXP) {
            100
        } else {
            memberExp % EXP_PER_LEVEL
        }

        progressExp.progress = progressPercent
        tvExpPercent.text = "$progressPercent%"
    }

    // ------------------------------------------
    // QR CODE
    // ------------------------------------------

    private fun showQrCode() {
        if (memberId.isBlank()) {
            showToast("ไม่พบรหัสสมาชิก")
            return
        }

        try {
            val qrContent = "DICEPLANET:$memberId"

            val bitMatrix = MultiFormatWriter().encode(
                qrContent,
                BarcodeFormat.QR_CODE,
                700,
                700
            )

            val bitmap: Bitmap =
                BarcodeEncoder().createBitmap(bitMatrix)

            val dialogView = layoutInflater.inflate(
                R.layout.dialog_member_qr,
                null
            )

            val imgQrCode = dialogView.findViewById<ImageView>(
                R.id.imgQrCode
            )

            val tvQrMemberId = dialogView.findViewById<TextView>(
                R.id.tvQrMemberId
            )

            val btnCloseQr = dialogView.findViewById<View>(
                R.id.btnCloseQr
            )

            imgQrCode.setImageBitmap(bitmap)
            tvQrMemberId.text = memberId

            val dialog = AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .create()

            btnCloseQr.setOnClickListener {
                dialog.dismiss()
            }

            dialog.show()

            dialog.window?.setBackgroundDrawableResource(
                android.R.color.transparent
            )

            dialog.window?.setLayout(
                (resources.displayMetrics.widthPixels * 0.9).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )

        } catch (error: Exception) {
            showToast("สร้าง QR Code ไม่สำเร็จ: ${error.message}")
        }
    }

    // ------------------------------------------
    // TOAST
    // ------------------------------------------

    private fun showToast(message: String) {
        if (!isAdded) return

        Toast.makeText(
            requireContext(),
            message,
            Toast.LENGTH_SHORT
        ).show()
    }
}