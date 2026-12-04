package com.diceplanet.app.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.diceplanet.app.R
import com.diceplanet.app.ui.boardgame.BoardGame
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class HomeFragment : Fragment() {

    // =====================================================
    // Firebase
    // =====================================================

    private val database by lazy {
        FirebaseDatabase.getInstance(
            "https://project-diceplanet-default-rtdb.asia-southeast1.firebasedatabase.app/"
        ).reference
    }

    private val auth by lazy {
        FirebaseAuth.getInstance()
    }

    private val gameImages = mapOf(
        "BG001" to R.drawable.dixit,
        "BG002" to R.drawable.catan,
        "BG003" to R.drawable.azul,
        "BG004" to R.drawable.wingspan,
        "BG005" to R.drawable.ticket_to_ride,
        "BG006" to R.drawable.pandemic,
        "BG007" to R.drawable.carcassonne,
        "BG008" to R.drawable.seven_wonders,
        "BG009" to R.drawable.splendor,
        "BG010" to R.drawable.terraforming_mars,
        "BG011" to R.drawable.codenames,
        "BG012" to R.drawable.sushi_go,
        "BG013" to R.drawable.king_of_tokyo,
        "BG014" to R.drawable.root,
        "BG015" to R.drawable.quacks_of_quedlinburg,
        "BG016" to R.drawable.everdell,
        "BG017" to R.drawable.dune_imperium,
        "BG018" to R.drawable.werewolf,
        "BG019" to R.drawable.uno,
        "BG020" to R.drawable.gloomhaven
    )

    // =====================================================
    // Game Cards
    // =====================================================

    private lateinit var game1: View
    private lateinit var game2: View
    private lateinit var game3: View

    private var popularGames = mutableListOf<BoardGame>()

    // =====================================================
    // Create View
    // =====================================================

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {

        return inflater.inflate(
            R.layout.fragment_home,
            container,
            false
        )
    }

    // =====================================================
    // View Created
    // =====================================================

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        // =========================
        // User Header
        // =========================

        val tvLogin =
            view.findViewById<TextView>(R.id.tvLogin)

        tvLogin.setOnClickListener {
            if (auth.currentUser == null) {
                findNavController().navigate(
                    R.id.loginFragment
                )
            }
        }

        // =========================
        // ดูทั้งหมด
        // =========================

        val tvAllCategory =
            view.findViewById<TextView>(R.id.tvAllCategory)

        tvAllCategory.setOnClickListener {
            openBoardgame()
        }

        // =========================
        // หมวดหมู่เด่น
        // =========================

        view.findViewById<View>(R.id.categoryFamily)
            .setOnClickListener {
                openBoardgame("Family")
            }

        view.findViewById<View>(R.id.categoryPuzzle)
            .setOnClickListener {
                openBoardgame("Puzzle")
            }

        view.findViewById<View>(R.id.categoryParty)
            .setOnClickListener {
                openBoardgame("Party Game")
            }

        view.findViewById<View>(R.id.categoryStrategy)
            .setOnClickListener {
                openBoardgame("Strategy")
            }

        view.findViewById<View>(R.id.categoryFantasy)
            .setOnClickListener {
                openBoardgame("Fantasy")
            }

        // =========================
        // เกมยอดนิยม
        // =========================

        game1 = view.findViewById(R.id.gameCard1)
        game2 = view.findViewById(R.id.gameCard2)
        game3 = view.findViewById(R.id.gameCard3)

        loadPopularGames()

        // =========================
        // ดูเกมทั้งหมด
        // =========================

        val tvAllGames =
            view.findViewById<TextView>(R.id.tvAllGames)

        tvAllGames.setOnClickListener {
            openBoardgame()
        }
    }

    // =====================================================
    // อัปเดต User Header เมื่อกลับมาหน้า Home
    // =====================================================

    override fun onResume() {
        super.onResume()

        loadUserInfo()
    }

    // =====================================================
    // โหลดข้อมูลผู้ใช้จาก Firebase
    // =====================================================

    private fun loadUserInfo() {

        val tvLogin = view?.findViewById<TextView>(R.id.tvLogin)
            ?: return

        val tvRole = view?.findViewById<TextView>(R.id.tvRole)
            ?: return

        val user = auth.currentUser

        // ยังไม่ได้ Login
        if (user == null) {

            tvLogin.text = "กรุณาเข้าสู่ระบบ"
            tvRole.visibility = View.GONE

            tvLogin.isClickable = true

            return
        }

        // กำลังโหลดข้อมูล
        tvLogin.text = "กำลังโหลดข้อมูล..."
        tvRole.visibility = View.GONE

        database.child("users")
            .child(user.uid)
            .get()
            .addOnSuccessListener { snapshot ->

                if (!isAdded || view == null) return@addOnSuccessListener

                val username = snapshot.child("Username")
                    .getValue(String::class.java)
                    .orEmpty()

                val role = snapshot.child("ID_Role")
                    .getValue(String::class.java)
                    .orEmpty()

                if (username.isBlank()) {
                    tvLogin.text = "ไม่พบข้อมูลผู้ใช้"
                    tvRole.visibility = View.GONE
                    return@addOnSuccessListener
                }

                // แสดงชื่อผู้ใช้
                tvLogin.text = "สวัสดี, $username"

                // แสดง Role
                tvRole.text = when (role) {
                    "Staff" -> "Staff"
                    "Member" -> "Member"
                    else -> role.ifBlank { "User" }
                }

                tvRole.visibility = View.VISIBLE

                // ปิดการคลิกไปหน้า Login เมื่อเข้าสู่ระบบแล้ว
                tvLogin.isClickable = false
            }
            .addOnFailureListener {

                if (!isAdded || view == null) return@addOnFailureListener

                tvLogin.text = "ไม่สามารถโหลดข้อมูลได้"
                tvRole.visibility = View.GONE
            }
    }

    // =====================================================
    // โหลดเกมยอดนิยมจาก Firebase
    // =====================================================

    private fun loadPopularGames() {

        database.child("boardgames").get()
            .addOnSuccessListener { snapshot ->

                if (!isAdded) return@addOnSuccessListener

                popularGames.clear()

                for (item in snapshot.children) {

                    val id = item.child("ID_Game")
                        .getValue(String::class.java)
                        ?: item.key
                        ?: continue

                    val name = item.child("Game_Name")
                        .getValue(String::class.java)
                        ?: continue

                    val description = item.child("Description")
                        .getValue(String::class.java) ?: ""

                    val playTime = item.child("Play_Time")
                        .getValue(String::class.java) ?: ""

                    val minPlayers = item.child("Player_Min")
                        .value.toIntOrZero()

                    val maxPlayers = item.child("Player_Max")
                        .value.toIntOrZero()

                    val popularity = item.child("Popularity")
                        .value.toDoubleOrZero()

                    val isNew = item.child("Is_New")
                        .getValue(Boolean::class.java) ?: false

                    val game = BoardGame(
                        idGame = id,
                        name = name,
                        categories = emptyList(),
                        players = "$minPlayers–$maxPlayers คน",
                        playTime = playTime,
                        description = description,
                        imageResId = gameImages[id]
                            ?: R.drawable.dixit,
                        popularity = popularity,
                        isNew = isNew
                    )

                    popularGames.add(game)
                }

                // เรียงตามความนิยมและเลือก 3 เกมแรก
                popularGames = popularGames
                    .sortedByDescending { it.popularity }
                    .take(3)
                    .toMutableList()

                setupPopularGameCards()
            }
            .addOnFailureListener {

                if (!isAdded) return@addOnFailureListener

                Toast.makeText(
                    requireContext(),
                    "ไม่สามารถโหลดเกมยอดนิยมได้",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    // =====================================================
    // ตั้งค่าการ์ดเกมยอดนิยม
    // =====================================================

    private fun setupPopularGameCards() {

        setupGameCard(
            game1,
            popularGames.getOrNull(0),
            R.id.imgGame1,
            R.id.tvGameName1
        )

        setupGameCard(
            game2,
            popularGames.getOrNull(1),
            R.id.imgGame2,
            R.id.tvGameName2
        )

        setupGameCard(
            game3,
            popularGames.getOrNull(2),
            R.id.imgGame3,
            R.id.tvGameName3
        )
    }

    // =====================================================
    // เปิดหน้า Board Game
    // =====================================================

    private fun openBoardgame(category: String? = null) {

        val bundle = category?.let {
            Bundle().apply {
                putString("category", it)
            }
        }

        findNavController().navigate(
            R.id.boardgameFragment,
            bundle
        )
    }

    // =====================================================
    // ตั้งค่าการ์ดเกม
    // =====================================================

    private fun setupGameCard(
        card: View,
        game: BoardGame?,
        imageId: Int,
        nameId: Int
    ) {

        if (game == null) {
            card.visibility = View.GONE
            return
        }

        card.visibility = View.VISIBLE

        // รูปเกม
        val imageView =
            card.findViewById<ImageView>(imageId)

        imageView.setImageResource(game.imageResId)

        // ชื่อเกม
        val gameName =
            card.findViewById<TextView>(nameId)

        gameName.text = game.name

        // กดการ์ดเกม
        card.setOnClickListener {

            val bundle = Bundle().apply {

                putString("name", game.name)

                putStringArray(
                    "categories",
                    game.categories.toTypedArray()
                )

                putString("players", game.players)
                putString("playTime", game.playTime)
                putString("description", game.description)

                putInt("imageResId", game.imageResId)
            }

            findNavController().navigate(
                R.id.boardgameDetailFragment,
                bundle
            )
        }
    }

    // =====================================================
    // Utility
    // =====================================================

    private fun Any?.toIntOrZero(): Int {
        return (this as? Number)?.toInt() ?: 0
    }

    private fun Any?.toDoubleOrZero(): Double {
        return (this as? Number)?.toDouble() ?: 0.0
    }
}