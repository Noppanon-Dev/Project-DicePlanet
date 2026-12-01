package com.diceplanet.app.ui.boardgame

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
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class BoardgameFragment : Fragment() {

    // =========================
    // View
    // =========================

    private lateinit var recyclerBoardgame: RecyclerView
    private lateinit var etSearch: EditText
    private lateinit var tvGameCount: TextView
    private lateinit var tvSort: TextView
    private lateinit var tvCategoryFilter: TextView
    private lateinit var boardgameAdapter: BoardgameAdapter

    private lateinit var categoryFilterContainer: LinearLayout
    private lateinit var categoryCheckboxContainer: LinearLayout
    private lateinit var tvClearCategory: TextView
    private lateinit var tvApplyCategory: TextView

    // =========================
    // Data
    // =========================

    private val gameList = mutableListOf<BoardGame>()

    private val selectedCategories =
        mutableSetOf<String>()

    private val genreMap =
        mutableMapOf<String, String>()

    private var currentSort = "ความนิยม"

    // =========================
    // Firebase
    // =========================

    private val database by lazy {
        FirebaseDatabase.getInstance(
            "https://project-diceplanet-default-rtdb.asia-southeast1.firebasedatabase.app/"
        ).reference
    }

    // =========================
    // รูปภาพใน Drawable
    // =========================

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

    // =========================
    // Create View
    // =========================

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(
            R.layout.fragment_boardgame,
            container,
            false
        )
    }

    // =========================
    // View Created
    // =========================

    @SuppressLint("SetTextI18n")
    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        recyclerBoardgame =
            view.findViewById(R.id.recyclerBoardgame)

        etSearch =
            view.findViewById(R.id.etSearch)

        tvGameCount =
            view.findViewById(R.id.tvGameCount)

        tvSort =
            view.findViewById(R.id.tvSort)

        tvCategoryFilter =
            view.findViewById(R.id.tvCategoryFilter)

        categoryFilterContainer =
            view.findViewById(R.id.categoryFilterContainer)

        categoryCheckboxContainer =
            view.findViewById(R.id.categoryCheckboxContainer)

        tvClearCategory =
            view.findViewById(R.id.tvClearCategory)

        tvApplyCategory =
            view.findViewById(R.id.tvApplyCategory)

        // =========================
        // RecyclerView
        // =========================

        recyclerBoardgame.layoutManager =
            LinearLayoutManager(requireContext())

        boardgameAdapter =
            BoardgameAdapter(emptyList()) { game ->

                val bundle = Bundle().apply {

                    putString("idGame", game.idGame)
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

        recyclerBoardgame.adapter =
            boardgameAdapter

        // =========================
        // Category จากหน้า Home
        // =========================

        val categoryFromHome =
            arguments?.getString("category")

        if (!categoryFromHome.isNullOrEmpty()) {
            selectedCategories.add(categoryFromHome)
        }

        // =========================
        // Filter UI
        // =========================

        tvCategoryFilter.setOnClickListener {

            categoryFilterContainer.visibility =
                if (categoryFilterContainer.isVisible) {
                    View.GONE
                } else {
                    View.VISIBLE
                }
        }

        tvClearCategory.setOnClickListener {

            selectedCategories.clear()

            for (
            i in 0 until
                    categoryCheckboxContainer.childCount
            ) {
                val checkBox =
                    categoryCheckboxContainer.getChildAt(i)
                            as CheckBox

                checkBox.isChecked = false
            }

            updateGameList()
        }

        tvApplyCategory.setOnClickListener {

            updateGameList()

            categoryFilterContainer.visibility =
                View.GONE
        }

        // =========================
        // Sort
        // =========================

        tvSort.setOnClickListener {

            val popup = PopupMenu(
                requireContext(),
                tvSort
            )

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

        // =========================
        // Search
        // =========================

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

                override fun afterTextChanged(
                    s: Editable?
                ) {}
            }
        )

        // =========================
        // Load Firebase
        // =========================

        loadGenres()
    }

    // =========================
    // LOAD GENRES
    // =========================

    private fun loadGenres() {

        database.child("genres")
            .addListenerForSingleValueEvent(

                object : ValueEventListener {

                    override fun onDataChange(
                        snapshot: DataSnapshot
                    ) {

                        genreMap.clear()

                        for (genreSnapshot in snapshot.children) {

                            val id =
                                genreSnapshot.child("ID_Genre")
                                    .getValue(String::class.java)
                                    ?: genreSnapshot.key
                                    ?: continue

                            val name =
                                genreSnapshot.child("Genre_Name")
                                    .getValue(String::class.java)
                                    ?: continue

                            genreMap[id] = name
                        }

                        if (genreMap.isEmpty()) {
                            showError("ไม่พบข้อมูลประเภทเกม")
                            return
                        }

                        setupCategoryCheckboxes()

                        loadBoardGames()
                    }

                    override fun onCancelled(
                        error: DatabaseError
                    ) {
                        showError(
                            "โหลดประเภทเกมไม่สำเร็จ: ${error.message}"
                        )
                    }
                }
            )
    }

    // =========================
    // LOAD BOARD GAMES
    // =========================

    private fun loadBoardGames() {

        database.child("boardgames")
            .addListenerForSingleValueEvent(

                object : ValueEventListener {

                    override fun onDataChange(
                        snapshot: DataSnapshot
                    ) {

                        gameList.clear()

                        for (gameSnapshot in snapshot.children) {

                            val idGame =
                                gameSnapshot.child("ID_Game")
                                    .getValue(String::class.java)
                                    ?: gameSnapshot.key
                                    ?: continue

                            val name =
                                gameSnapshot.child("Game_Name")
                                    .getValue(String::class.java)
                                    ?: continue

                            val description =
                                gameSnapshot.child("Description")
                                    .getValue(String::class.java)
                                    ?: ""

                            val playTime =
                                gameSnapshot.child("Play_Time")
                                    .getValue(String::class.java)
                                    ?: ""

                            val minPlayers =
                                (gameSnapshot.child("Player_Min").value
                                        as? Number)?.toInt() ?: 0

                            val maxPlayers =
                                (gameSnapshot.child("Player_Max").value
                                        as? Number)?.toInt() ?: 0

                            val popularity =
                                (gameSnapshot.child("Popularity").value
                                        as? Number)?.toDouble() ?: 0.0

                            val isNew =
                                gameSnapshot.child("Is_New")
                                    .getValue(Boolean::class.java)
                                    ?: false

                            // Genres: ["G15", "G27", ...]

                            val genreIds =
                                gameSnapshot.child("Genres")
                                    .children
                                    .mapNotNull {
                                        it.getValue(String::class.java)
                                    }

                            // แปลง Genre ID เป็นชื่อประเภท

                            val categories =
                                genreIds.mapNotNull { genreId ->
                                    genreMap[genreId]
                                }

                            val game = BoardGame(

                                idGame = idGame,

                                name = name,

                                categories = categories,

                                players = "$minPlayers–$maxPlayers คน",

                                playTime = playTime,

                                description = description,

                                imageResId =
                                    gameImages[idGame] ?: 0,

                                popularity = popularity,

                                isNew = isNew
                            )

                            gameList.add(game)
                        }

                        updateGameList()
                    }

                    override fun onCancelled(
                        error: DatabaseError
                    ) {
                        showError(
                            "โหลดข้อมูลเกมไม่สำเร็จ: ${error.message}"
                        )
                    }
                }
            )
    }

    // =========================
    // SETUP CATEGORY CHECKBOXES
    // =========================

    private fun setupCategoryCheckboxes() {

        categoryCheckboxContainer.removeAllViews()

        val allCategories =
            genreMap.values.sorted()

        for (category in allCategories) {

            val checkBox =
                CheckBox(requireContext())

            checkBox.text = category
            checkBox.textSize = 13f

            checkBox.isChecked =
                selectedCategories.contains(category)

            checkBox.setOnCheckedChangeListener { _, isChecked ->

                if (isChecked) {
                    selectedCategories.add(category)
                } else {
                    selectedCategories.remove(category)
                }
            }

            val params =
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )

            params.marginEnd = 8

            checkBox.layoutParams = params

            categoryCheckboxContainer.addView(checkBox)
        }
    }

    // =========================
    // FILTER + SORT
    // =========================

    @SuppressLint("SetTextI18n")
    private fun updateGameList() {

        if (!::boardgameAdapter.isInitialized) {
            return
        }

        val keyword =
            etSearch.text.toString().trim()

        // Search + Category

        val filteredList =
            gameList.filter { game ->

                val matchSearch =
                    keyword.isEmpty() ||
                            game.name.contains(
                                keyword,
                                ignoreCase = true
                            )

                val matchCategory =
                    selectedCategories.isEmpty() ||
                            selectedCategories.all { category ->
                                game.categories.contains(category)
                            }

                matchSearch && matchCategory
            }

        // Sort

        val sortedList =
            when (currentSort) {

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

                else ->
                    filteredList
            }

        // Update RecyclerView

        boardgameAdapter.updateList(sortedList)

        // Game Count

        tvGameCount.text =
            "ทั้งหมด ${sortedList.size} เกม"
    }

    // =========================
    // ERROR
    // =========================

    private fun showError(message: String) {

        if (!isAdded) return

        Toast.makeText(
            requireContext(),
            message,
            Toast.LENGTH_LONG
        ).show()
    }
}