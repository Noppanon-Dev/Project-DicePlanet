package com.diceplanet.app.ui.member

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.diceplanet.app.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class PrivilegeFragment : Fragment() {

    companion object {
        private const val EXP_PER_LEVEL = 100
        private const val MAX_LEVEL = 80
        private const val DATABASE_URL =
            "https://project-diceplanet-default-rtdb.asia-southeast1.firebasedatabase.app/"
    }

    private val auth by lazy {
        FirebaseAuth.getInstance()
    }

    private val database by lazy {
        FirebaseDatabase.getInstance(DATABASE_URL).reference
    }

    private lateinit var tvLevel: TextView
    private lateinit var tvExp: TextView
    private lateinit var tvNextLevel: TextView
    private lateinit var progressExp: ProgressBar

    private lateinit var tvShirtStatus: TextView
    private lateinit var tvMugStatus: TextView

    private var memberLevel = 1
    private var memberExp = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(
            R.layout.fragment_privilege,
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

        view.findViewById<View>(R.id.btnBackPrivilege)
            .setOnClickListener {
                findNavController().navigateUp()
            }

        view.findViewById<View>(R.id.cardShirt)
            .setOnClickListener {
                showRewardDetail(
                    "Dice Planet T-Shirt",
                    10,
                    memberLevel >= 10
                )
            }

        view.findViewById<View>(R.id.cardMug)
            .setOnClickListener {
                showRewardDetail(
                    "Dice Planet Mug",
                    20,
                    memberLevel >= 20
                )
            }

        loadMemberData()
    }

    private fun bindViews(view: View) {
        tvLevel = view.findViewById(R.id.tvPrivilegeLevel)
        tvExp = view.findViewById(R.id.tvPrivilegeExp)
        tvNextLevel = view.findViewById(R.id.tvPrivilegeNextLevel)
        progressExp = view.findViewById(R.id.progressPrivilegeExp)

        tvShirtStatus = view.findViewById(R.id.tvShirtStatus)
        tvMugStatus = view.findViewById(R.id.tvMugStatus)

        progressExp.max = EXP_PER_LEVEL
    }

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

                memberExp = (
                        snapshot.child("Member_EXP").value as? Number
                        )?.toInt()?.coerceAtLeast(0) ?: 0

                memberLevel = ((memberExp / EXP_PER_LEVEL) + 1)
                    .coerceIn(1, MAX_LEVEL)

                updatePrivilegeUI()
            }
            .addOnFailureListener { error ->
                if (isAdded) {
                    showToast("โหลดข้อมูลไม่สำเร็จ: ${error.message}")
                }
            }
    }

    private fun updatePrivilegeUI() {
        tvLevel.text = "Lv. $memberLevel"
        tvExp.text = "$memberExp EXP"

        val progress = if (memberExp >= EXP_PER_LEVEL * MAX_LEVEL) {
            100
        } else {
            memberExp % EXP_PER_LEVEL
        }

        progressExp.progress = progress

        tvNextLevel.text = if (memberLevel >= MAX_LEVEL) {
            "คุณอยู่ใน Level สูงสุดแล้ว"
        } else {
            "อีก ${EXP_PER_LEVEL - progress} EXP เพื่อเลื่อน Level"
        }

        updateRewardStatus(
            tvShirtStatus,
            memberLevel >= 10,
            10
        )

        updateRewardStatus(
            tvMugStatus,
            memberLevel >= 20,
            20
        )
    }

    private fun updateRewardStatus(
        textView: TextView,
        unlocked: Boolean,
        requiredLevel: Int
    ) {
        textView.text = if (unlocked) {
            "UNLOCKED"
        } else {
            "🔒 Level $requiredLevel"
        }
    }

    private fun showRewardDetail(
        rewardName: String,
        requiredLevel: Int,
        unlocked: Boolean
    ) {
        val message = if (unlocked) {
            "คุณปลดล็อกรางวัลนี้แล้ว!\n\nกรุณาติดต่อพนักงานที่หน้าร้านเพื่อรับรางวัล"
        } else {
            "รางวัลนี้จะปลดล็อกเมื่อถึง Level $requiredLevel\n\nสะสม EXP ต่อไปเพื่อรับรางวัล"
        }

        AlertDialog.Builder(requireContext())
            .setTitle(rewardName)
            .setMessage(message)
            .setPositiveButton("เข้าใจแล้ว", null)
            .show()
    }

    private fun showToast(message: String) {
        if (!isAdded) return

        Toast.makeText(
            requireContext(),
            message,
            Toast.LENGTH_SHORT
        ).show()
    }
}