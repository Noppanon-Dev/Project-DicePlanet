package com.diceplanet.app.ui.booking

import android.annotation.SuppressLint
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.diceplanet.app.R
import com.diceplanet.app.ui.boardgame.BoardGame
import com.diceplanet.app.ui.boardgame.BoardgameAdapter
import com.google.firebase.database.FirebaseDatabase

class Booking1_3Fragment : Fragment() {

    // =========================================================
    // Views
    // =========================================================

    private lateinit var recyclerBoardgame: RecyclerView
    private lateinit var etSearch: EditText
    private lateinit var tvGameCount: TextView
    private lateinit var tvSort: TextView
    private lateinit var tvCategoryFilter: TextView

    private lateinit var categoryFilterContainer: LinearLayout
    private lateinit var categoryCheckboxContainer: LinearLayout

    private lateinit var tvClearCategory: TextView
    private lateinit var tvApplyCategory: TextView

    private lateinit var boardgameAdapter: BoardgameAdapter

    // =========================================================
    // Firebase
    // =========================================================

    private val database by lazy {
        FirebaseDatabase.getInstance(
            "https://project-diceplanet-default-rtdb.asia-southeast1.firebasedatabase.app/"
        ).reference
    }

    private val genreMap = mutableMapOf<String, String>()

    private var gameList = mutableListOf<BoardGame>()

    // =========================================================
    // Booking Data
    // =========================================================

    private var selectedDate = ""
    private var startTime = ""
    private var endTime = ""
    private var selectedTable = ""
    private var selectedTables = arrayListOf<String>()
    private var playerCount = 0
    private var playMode = "hourly"

    // =========================================================
    // Filter / Sort
    // =========================================================

    private var currentSort = "ความนิยม"

    private val selectedCategories = mutableSetOf<String>()

    // =========================================================
    // รูปภาพเกม
    // =========================================================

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

    // =========================================================
    // Lifecycle
    // =========================================================

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        selectedDate = arguments?.getString("selectedDate") ?: ""
        startTime = arguments?.getString("startTime") ?: ""
        endTime = arguments?.getString("endTime") ?: ""
        selectedTable = arguments?.getString("selectedTable") ?: ""

        playerCount = arguments?.getInt("playerCount", 0) ?: 0
        playMode = arguments?.getString("playMode") ?: "hourly"

        selectedTables =
            arguments?.getStringArrayList("selectedTables")
                ?: arrayListOf()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(
            R.layout.fragment_booking1_3,
            container,
            false
        )
    }

    @SuppressLint("SetTextI18n")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // =====================================================
        // Find Views
        // =====================================================

        recyclerBoardgame = view.findViewById(R.id.recyclerBoardgame)
        etSearch = view.findViewById(R.id.etSearch)
        tvGameCount = view.findViewById(R.id.tvGameCount)
        tvSort = view.findViewById(R.id.tvSort)
        tvCategoryFilter = view.findViewById(R.id.tvCategoryFilter)

        categoryFilterContainer =
            view.findViewById(R.id.categoryFilterContainer)

        categoryCheckboxContainer =
            view.findViewById(R.id.categoryCheckboxContainer)

        tvClearCategory = view.findViewById(R.id.tvClearCategory)
        tvApplyCategory = view.findViewById(R.id.tvApplyCategory)

        // =====================================================
        // RecyclerView
        // =====================================================

        recyclerBoardgame.layoutManager =
            LinearLayoutManager(requireContext())

        boardgameAdapter = BoardgameAdapter(emptyList()) { game ->
            openGameDetail(game)
        }

        recyclerBoardgame.adapter = boardgameAdapter

        // =====================================================
        // โหลดข้อมูล Firebase
        // =====================================================

        loadGenres()

        // =====================================================
        // Category Filter
        // =====================================================

        tvCategoryFilter.setOnClickListener {
            categoryFilterContainer.visibility =
                if (categoryFilterContainer.isVisible) {
                    View.GONE
                } else {
                    View.VISIBLE
                }
        }

        // =====================================================
        // Clear Category
        // =====================================================

        tvClearCategory.setOnClickListener {
            selectedCategories.clear()

            for (i in 0 until categoryCheckboxContainer.childCount) {
                val child = categoryCheckboxContainer.getChildAt(i)

                if (child is CheckBox) {
                    child.isChecked = false
                }
            }

            updateGameList()
        }

        // =====================================================
        // Apply Category
        // =====================================================

        tvApplyCategory.setOnClickListener {
            categoryFilterContainer.visibility = View.GONE
            updateGameList()
        }

        // =====================================================
        // Sort
        // =====================================================

        tvSort.setOnClickListener {

            val popup = PopupMenu(requireContext(), tvSort)

            popup.menu.add("ความนิยม")
            popup.menu.add("A-Z")
            popup.menu.add("Z-A")
            popup.menu.add("มาใหม่")

            popup.setOnMenuItemClickListener { item ->

                currentSort = item.title.toString()
                tvSort.text = "$currentSort  ▾"

                updateGameList()

                true
            }

            popup.show()
        }

        // =====================================================
        // Search
        // =====================================================

        etSearch.addTextChangedListener(
            object : TextWatcher {

                override fun beforeTextChanged(
                    s: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int
                ) {}

                override fun onTextChanged(
                    s: CharSequence?,
                    start: Int,
                    before: Int,
                    count: Int
                ) {
                    updateGameList()
                }

                override fun afterTextChanged(s: Editable?) {}
            }
        )

        // =====================================================
        // Back
        // =====================================================

        view.findViewById<View>(R.id.btnBack).setOnClickListener {
            findNavController().popBackStack()
        }
    }

    // =========================================================
    // โหลด Genres จาก Firebase
    // =========================================================

    private fun loadGenres() {

        database.child("genres").get()
            .addOnSuccessListener { snapshot ->

                if (!isAdded) return@addOnSuccessListener

                genreMap.clear()

                for (item in snapshot.children) {

                    val id = item.child("ID_Genre")
                        .getValue(String::class.java) ?: item.key ?: continue

                    val name = item.child("Genre_Name")
                        .getValue(String::class.java) ?: continue

                    genreMap[id] = name
                }

                if (genreMap.isEmpty()) {
                    showToast("ไม่พบข้อมูลประเภทเกม")
                    return@addOnSuccessListener
                }

                setupCategoryCheckboxes()

                // โหลดเกมหลังจากโหลดประเภทเกมสำเร็จ
                loadBoardGames()
            }
            .addOnFailureListener {

                if (!isAdded) return@addOnFailureListener

                showToast("ไม่สามารถโหลดประเภทเกมได้")
            }
    }

    // =========================================================
    // โหลด BoardGames จาก Firebase
    // =========================================================

    private fun loadBoardGames() {

        database.child("boardgames").get()
            .addOnSuccessListener { snapshot ->

                if (!isAdded) return@addOnSuccessListener

                gameList.clear()

                for (item in snapshot.children) {

                    val id = item.child("ID_Game")
                        .getValue(String::class.java) ?: item.key ?: continue

                    val name = item.child("Game_Name")
                        .getValue(String::class.java) ?: continue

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

                    val categories = item.child("Genres")
                        .children
                        .mapNotNull { genreItem ->

                            val genreId =
                                genreItem.getValue(String::class.java)

                            genreMap[genreId]
                        }

                    val game = BoardGame(
                        idGame = id,
                        name = name,
                        categories = categories,
                        players = "$minPlayers–$maxPlayers คน",
                        playTime = playTime,
                        description = description,
                        imageResId = gameImages[id]
                            ?: R.drawable.dixit,
                        popularity = popularity,
                        isNew = isNew
                    )

                    gameList.add(game)
                }

                if (gameList.isEmpty()) {
                    showToast("ไม่พบข้อมูลเกม")
                    return@addOnSuccessListener
                }

                updateGameList()
            }
            .addOnFailureListener {

                if (!isAdded) return@addOnFailureListener

                showToast("ไม่สามารถโหลดข้อมูลเกมได้")
            }
    }

    // =========================================================
    // เปิดหน้า Game Detail
    // =========================================================

    private fun openGameDetail(game: BoardGame) {

        val bundle = Bundle().apply {

            // ข้อมูลเกม

            putString("name", game.name)

            // ID เกมสำหรับเชื่อมโยงกับ Firebase
            putString("selectedGameId", game.idGame)

            putStringArray(
                "categories",
                game.categories.toTypedArray()
            )

            putString("players", game.players)
            putString("playTime", game.playTime)
            putString("description", game.description)

            putInt("imageResId", game.imageResId)

            // ระบุว่ามาจาก Booking

            putBoolean("fromBooking", true)

            // ข้อมูล Booking

            putString("selectedDate", selectedDate)
            putString("startTime", startTime)
            putString("endTime", endTime)
            putString("selectedTable", selectedTable)

            putStringArrayList(
                "selectedTables",
                ArrayList(selectedTables)
            )

            putInt("playerCount", playerCount)
            putString("playMode", playMode)
        }

        findNavController().navigate(
            R.id.boardgameDetailFragment,
            bundle
        )
    }

    // =========================================================
    // สร้าง Category Checkboxes จาก Firebase
    // =========================================================

    private fun setupCategoryCheckboxes() {

        categoryCheckboxContainer.removeAllViews()

        for (category in genreMap.values.distinct().sorted()) {

            val checkBox = CheckBox(requireContext())

            checkBox.text = category
            checkBox.textSize = 13f

            checkBox.setTextColor(
                resources.getColor(
                    android.R.color.black,
                    null
                )
            )

            checkBox.isChecked =
                selectedCategories.contains(category)

            checkBox.setOnCheckedChangeListener { _, isChecked ->

                if (isChecked) {
                    selectedCategories.add(category)
                } else {
                    selectedCategories.remove(category)
                }
            }

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )

            params.setMargins(0, 0, 12, 0)

            checkBox.layoutParams = params

            categoryCheckboxContainer.addView(checkBox)
        }
    }

    // =========================================================
    // Filter + Sort
    // =========================================================

    @SuppressLint("SetTextI18n")
    private fun updateGameList() {

        if (!::etSearch.isInitialized ||
            !::boardgameAdapter.isInitialized
        ) {
            return
        }

        val keyword = etSearch.text
            .toString()
            .trim()

        // Search

        val filteredList = gameList.filter { game ->

            val matchSearch =
                keyword.isEmpty() ||
                        game.name.contains(
                            keyword,
                            ignoreCase = true
                        ) ||
                        game.categories.any {
                            it.contains(keyword, ignoreCase = true)
                        }

            // Category

            val matchCategory =
                selectedCategories.isEmpty() ||
                        selectedCategories.all { category ->
                            game.categories.contains(category)
                        }

            matchSearch && matchCategory
        }

        // Sort

        val sortedList = when (currentSort) {

            "ความนิยม" ->
                filteredList.sortedByDescending {
                    it.popularity
                }

            "A-Z" ->
                filteredList.sortedBy {
                    it.name
                }

            "Z-A" ->
                filteredList.sortedByDescending {
                    it.name
                }

            "มาใหม่" ->
                filteredList.sortedByDescending {
                    it.isNew
                }

            else -> filteredList
        }

        // Update RecyclerView

        boardgameAdapter.updateList(sortedList)

        // Game Count

        tvGameCount.text = "ทั้งหมด ${sortedList.size} เกม"
    }

    // =========================================================
    // Utility
    // =========================================================

    private fun Any?.toIntOrZero(): Int {
        return (this as? Number)?.toInt() ?: 0
    }

    private fun Any?.toDoubleOrZero(): Double {
        return (this as? Number)?.toDouble() ?: 0.0
    }

    private fun showToast(message: String) {

        Toast.makeText(
            requireContext(),
            message,
            Toast.LENGTH_SHORT
        ).show()
    }
}