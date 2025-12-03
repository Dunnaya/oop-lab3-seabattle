package com.example.seabattlev2

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlin.random.Random

// model (logic)
enum class CellState {
    WATER, SHIP, HIT, MISS
}

class Cell(val x: Int, val y: Int) {
    var state: CellState = CellState.WATER
    var shipRef: Ship? = null
}

class Ship(val size: Int) {
    val coordinates = mutableListOf<Cell>()
    fun isSunk(): Boolean = coordinates.all { it.state == CellState.HIT }
}

class Board(val size: Int = 10) {
    val cells = Array(size) { x -> Array(size) { y -> Cell(x, y) } }
    val ships = mutableListOf<Ship>()

    fun placeShipsRandomly() {
        ships.clear()
        for (x in 0 until size) {
            for (y in 0 until size) {
                cells[x][y].state = CellState.WATER
                cells[x][y].shipRef = null
            }
        }

        val shipsToPlace = listOf(4, 3, 3, 2, 2, 2, 1, 1, 1, 1)
        for (shipSize in shipsToPlace) {
            var placed = false
            var attempts = 0
            while (!placed && attempts < 100) {
                val x = Random.nextInt(size)
                val y = Random.nextInt(size)
                val horizontal = Random.nextBoolean()
                if (canPlaceShip(x, y, shipSize, horizontal)) {
                    createAndPlaceShip(x, y, shipSize, horizontal)
                    placed = true
                }
                attempts++
            }
        }
    }

    private fun canPlaceShip(x: Int, y: Int, length: Int, horizontal: Boolean): Boolean {
        if (horizontal && x + length > size) return false
        if (!horizontal && y + length > size) return false

        val startX = x - 1
        val endX = if (horizontal) x + length else x + 1
        val startY = y - 1
        val endY = if (horizontal) y + 1 else y + length

        for (i in startX..endX) {
            for (j in startY..endY) {
                if (i in 0 until size && j in 0 until size) {
                    if (cells[i][j].state == CellState.SHIP) return false
                }
            }
        }
        return true
    }

    private fun createAndPlaceShip(x: Int, y: Int, length: Int, horizontal: Boolean) {
        val newShip = Ship(length)
        for (i in 0 until length) {
            val cell = if (horizontal) cells[x + i][y] else cells[x][y + i]
            cell.state = CellState.SHIP
            cell.shipRef = newShip
            newShip.coordinates.add(cell)
        }
        ships.add(newShip)
    }

    fun receiveAttack(x: Int, y: Int): Boolean {
        val cell = cells[x][y]
        if (cell.state == CellState.SHIP) {
            cell.state = CellState.HIT
            val ship = cell.shipRef
            if (ship != null && ship.isSunk()) {
                markSurroundingAsMiss(ship)
            }
            return true
        } else if (cell.state == CellState.WATER) {
            cell.state = CellState.MISS
            return false
        }
        return false
    }

    private fun markSurroundingAsMiss(ship: Ship) {
        for (shipCell in ship.coordinates) {
            for (dx in -1..1) {
                for (dy in -1..1) {
                    val nx = shipCell.x + dx
                    val ny = shipCell.y + dy
                    if (nx in 0 until size && ny in 0 until size) {
                        if (cells[nx][ny].state == CellState.WATER) {
                            cells[nx][ny].state = CellState.MISS
                        }
                    }
                }
            }
        }
    }

    fun isAllSunk(): Boolean = ships.all { it.isSunk() }
}

// ui / controller
class MainActivity : AppCompatActivity() {

    private lateinit var enemyGrid: GridLayout
    private lateinit var playerGrid: GridLayout
    private lateinit var tvStatus: TextView
    private lateinit var btnRestartGame: Button

    private lateinit var gameOverContainer: LinearLayout
    private lateinit var tvWinnerTitle: TextView
    private lateinit var btnNewGame: Button

    private lateinit var playerBoard: Board
    private lateinit var enemyBoard: Board

    private var isPlayerTurn = true
    private var isGameOver = false

    // priority targets for bot (if it has wounded the ship)
    private val botTargetStack = mutableListOf<Pair<Int, Int>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        enemyGrid = findViewById(R.id.enemyGrid)
        playerGrid = findViewById(R.id.playerGrid)
        tvStatus = findViewById(R.id.tvStatus)
        btnRestartGame = findViewById(R.id.btnRestartGame)

        gameOverContainer = findViewById(R.id.gameOverContainer)
        tvWinnerTitle = findViewById(R.id.tvWinnerTitle)
        btnNewGame = findViewById(R.id.btnNewGame)

        btnRestartGame.setOnClickListener { startNewGame() }
        btnNewGame.setOnClickListener { startNewGame() }

        startNewGame()
    }

    private fun startNewGame() {
        gameOverContainer.visibility = View.GONE

        playerBoard = Board()
        enemyBoard = Board()

        botTargetStack.clear()

        playerBoard.placeShipsRandomly()
        enemyBoard.placeShipsRandomly()

        isPlayerTurn = true
        isGameOver = false
        tvStatus.text = "Your turn! Attack the enemy grid."

        refreshUI()
    }

    private fun refreshUI() {
        drawBoard(playerGrid, playerBoard, isEnemy = false)
        drawBoard(enemyGrid, enemyBoard, isEnemy = true)
    }

    private fun drawBoard(grid: GridLayout, board: Board, isEnemy: Boolean) {
        grid.removeAllViews()
        val buttonSize = 85

        for (y in 0 until 10) {
            for (x in 0 until 10) {
                val btn = View(this)
                val params = GridLayout.LayoutParams()
                params.width = buttonSize
                params.height = buttonSize
                params.setMargins(1, 1, 1, 1)
                btn.layoutParams = params

                val cell = board.cells[x][y]
                updateCellColor(btn, cell, isEnemy)

                if (isEnemy) {
                    btn.setOnClickListener {
                        if (isPlayerTurn && !isGameOver &&
                            cell.state != CellState.HIT && cell.state != CellState.MISS) {

                            val hit = enemyBoard.receiveAttack(x, y)
                            refreshUI()

                            if (hit) {
                                if (enemyBoard.isAllSunk()) endGame(true)
                            } else {
                                isPlayerTurn = false
                                tvStatus.text = "Computer's turn..."
                                grid.postDelayed({ botTurn() }, 500)
                            }
                        }
                    }
                }
                grid.addView(btn)
            }
        }
    }

    private fun updateCellColor(view: View, cell: Cell, isEnemy: Boolean) {
        when (cell.state) {
            CellState.WATER -> view.setBackgroundResource(R.drawable.cell_water)
            CellState.SHIP -> {
                if (isEnemy) view.setBackgroundResource(R.drawable.cell_water)
                else view.setBackgroundResource(R.drawable.cell_ship)
            }
            CellState.HIT -> view.setBackgroundResource(R.drawable.cell_hit)
            CellState.MISS -> view.setBackgroundResource(R.drawable.cell_miss)
        }
    }

    //  smart bot logic
    private fun botTurn() {
        if (isGameOver) return

        var x: Int
        var y: Int
        var validMove = false
        var attempts = 0

        while (!validMove && attempts < 200) {

            // if there are targets in the list (we finish off), take the last one added (priority)
            if (botTargetStack.isNotEmpty()) {
                val target = botTargetStack.removeAt(botTargetStack.lastIndex)
                x = target.first
                y = target.second
            } else {
                // otherwise shoot randomly
                x = Random.nextInt(10)
                y = Random.nextInt(10)
            }

            // check whether the move is valid (within the field and not yet shot)
            if (x in 0..9 && y in 0..9) {
                val cell = playerBoard.cells[x][y]

                if (cell.state != CellState.HIT && cell.state != CellState.MISS) {
                    validMove = true

                    // shoot
                    val hit = playerBoard.receiveAttack(x, y)
                    refreshUI()

                    if (hit) {
                        // if enabled -> set the following goals wisely
                        handleBotHit(x, y)

                        if (playerBoard.isAllSunk()) {
                            endGame(false)
                        } else {
                            // series of shots
                            playerGrid.postDelayed({ botTurn() }, 600)
                        }
                    } else {
                        // miss -> move transition
                        isPlayerTurn = true
                        tvStatus.text = "Your turn!"
                    }
                }
            }
            attempts++
        }
    }

    // decides where to shoot next based on where it hits
    private fun handleBotHit(currentX: Int, currentY: Int) {
        var isHorizontal = false
        var isVertical = false

        // check if there're already lined parts of the ship nearby (to understand the line)

        // horizontal check
        if ((currentX > 0 && playerBoard.cells[currentX - 1][currentY].state == CellState.HIT) ||
            (currentX < 9 && playerBoard.cells[currentX + 1][currentY].state == CellState.HIT)) {
            isHorizontal = true
        }

        // vertical check
        if ((currentY > 0 && playerBoard.cells[currentX][currentY - 1].state == CellState.HIT) ||
            (currentY < 9 && playerBoard.cells[currentX][currentY + 1].state == CellState.HIT)) {
            isVertical = true
        }

        // add goals depending on what found

        if (isHorizontal) {
            // if horizontal -> finish only left and right
            addValidTarget(currentX + 1, currentY)
            addValidTarget(currentX - 1, currentY)
        } else if (isVertical) {
            // if vertical -> only finish up and down
            addValidTarget(currentX, currentY + 1)
            addValidTarget(currentX, currentY - 1)
        } else {
            // if this is first hit and we don't know the orientation yet -> add all 4 sides
            addValidTarget(currentX + 1, currentY)
            addValidTarget(currentX - 1, currentY)
            addValidTarget(currentX, currentY + 1)
            addValidTarget(currentX, currentY - 1)
        }
    }

    // adds the coordinate to the stack if it is valid
    private fun addValidTarget(x: Int, y: Int) {
        if (x in 0..9 && y in 0..9) {
            val cell = playerBoard.cells[x][y]
            // only add if haven't shot there yet
            if (cell.state != CellState.HIT && cell.state != CellState.MISS) {
                botTargetStack.add(Pair(x, y))
            }
        }
    }

    private fun endGame(playerWon: Boolean) {
        isGameOver = true
        gameOverContainer.visibility = View.VISIBLE

        if (playerWon) {
            tvWinnerTitle.text = "VICTORY!"
            tvWinnerTitle.setTextColor(Color.GREEN)
            tvStatus.text = "You destroyed the enemy fleet!"
        } else {
            tvWinnerTitle.text = "DEFEAT."
            tvWinnerTitle.setTextColor(Color.RED)
            tvStatus.text = "Your fleet has been destroyed."
        }
    }
}