package com.sigma.tiltedghosts

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.util.Log
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.math.abs

class GameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : SurfaceView(context, attrs), Runnable {
    companion object {
        const val TILE_SIZE = 32
    }
    private var thread: Thread? = null
    private var running = false
    private var currentDirection = Direction.RIGHT
    private var desiredDirection = Direction.RIGHT
    private var neutralX = 0f
    private var neutralY = 0f
    private var rawTiltX = 0f
    private var rawTiltY = 0f
    private var tiltX = 0f
    private var tiltY = 0f
    private var lastTime = System.currentTimeMillis()
    private var score = 0
    private val player = Player(0f, 0f)


    private fun tileCenterX(col: Int): Float {
        return col * TILE_SIZE + TILE_SIZE / 2f
    }

    private fun tileCenterY(row: Int): Float {
        return row * TILE_SIZE + TILE_SIZE / 2f
    }
    private val ghosts = mutableListOf<Ghost>()
    private val wallPaint = Paint().apply {
        color = Color.BLUE
    }
    private val playerPaint = Paint().apply {
        color = Color.YELLOW
    }
    private val ghostPaint = Paint().apply {
        color = Color.RED
    }
    private val pelletPaint = Paint().apply {
        color = Color.WHITE
    }
    private val textPaint = Paint().apply {
        color = Color.WHITE
        textSize = 25f
    }
    private val eyePaint = Paint().apply {
        color = Color.WHITE
    }
    private val pupilPaint = Paint().apply {
        color = Color.BLUE
    }
    private var mouthAngle = 25f
    private var opening = true
    private var maze = arrayOf(
        "############",
        "#..........#",
        "#.####.###.#",
        "#..........#",
        "############"
    )
    private val GHOST_UPDATE_INTERVAL = 0.5f
    private val rectF = RectF()
    private val tempPoints = mutableListOf<Pair<Float, Float>>()
    private var lastFrameTime = 0L
    private val TARGET_FRAME_TIME = 1000 / 60

    override fun run() {
        while (running) {
            val now = System.currentTimeMillis()
            val deltaTime = (now - lastTime) / 1000f
            lastTime = now

            update(deltaTime)
            drawGame()

            // Limit frame rate
            val frameTime = System.currentTimeMillis() - now
            if (frameTime < TARGET_FRAME_TIME) {
                try {
                    Thread.sleep(TARGET_FRAME_TIME - frameTime)
                } catch (e: InterruptedException) {
                    // Ignore
                }
            }
        }
    }

    fun resume() {

        running = true

        thread = Thread(this)
        thread?.start()
    }

    fun pause() {

        running = false

        thread?.join()
    }
    fun calibrate() {

        neutralX = rawTiltX
        neutralY = rawTiltY
    }
    fun setTilt(x: Float, y: Float) {

        rawTiltX = x
        rawTiltY = y

        val correctedX = x - neutralX
        val correctedY = y - neutralY

        val threshold = 2f

        if (abs(correctedX) >
            abs(correctedY)
        ) {

            if (correctedX > threshold) {
                desiredDirection = Direction.RIGHT
            }
            else if (correctedX < -threshold) {
                desiredDirection = Direction.LEFT
            }

        } else {

            if (correctedY > threshold) {
                desiredDirection = Direction.DOWN
            }
            else if (correctedY < -threshold) {
                desiredDirection = Direction.UP
            }
        }
    }

    private fun update(delta: Float) {
        // Try to change direction
        if (canMoveInDirection(desiredDirection)) {
            currentDirection = desiredDirection
        }

        // Calculate new position
        var newX = player.x
        var newY = player.y

        when (currentDirection) {
            Direction.LEFT -> newX -= player.speed * delta
            Direction.RIGHT -> newX += player.speed * delta
            Direction.UP -> newY -= player.speed * delta
            Direction.DOWN -> newY += player.speed * delta
        }

        // Check X movement with proper collision
        val xCol = (newX / TILE_SIZE).toInt()
        val xRow = (player.y / TILE_SIZE).toInt()

        // Check if the new X position is valid
        if (xRow in maze.indices && xCol in maze[xRow].indices && maze[xRow][xCol] != '#') {
            // Also check the corners at the new X position
            val radius = TILE_SIZE * 0.4f
            val points = listOf(
                Pair(newX - radius, player.y - radius),
                Pair(newX + radius, player.y - radius),
                Pair(newX - radius, player.y + radius),
                Pair(newX + radius, player.y + radius)
            )

            var canMoveX = true
            for ((px, py) in points) {
                val pCol = (px / TILE_SIZE).toInt()
                val pRow = (py / TILE_SIZE).toInt()
                if (pRow !in maze.indices || pCol !in maze[pRow].indices || maze[pRow][pCol] == '#') {
                    canMoveX = false
                    break
                }
            }

            if (canMoveX) {
                player.x = newX
            }
        }

        // Check Y movement with proper collision
        val yCol = (player.x / TILE_SIZE).toInt()
        val yRow = (newY / TILE_SIZE).toInt()

        // Check if the new Y position is valid
        if (yRow in maze.indices && yCol in maze[yRow].indices && maze[yRow][yCol] != '#') {
            // Also check the corners at the new Y position
            val radius = TILE_SIZE * 0.4f
            val points = listOf(
                Pair(player.x - radius, newY - radius),
                Pair(player.x + radius, newY - radius),
                Pair(player.x - radius, newY + radius),
                Pair(player.x + radius, newY + radius)
            )

            var canMoveY = true
            for ((px, py) in points) {
                val pCol = (px / TILE_SIZE).toInt()
                val pRow = (py / TILE_SIZE).toInt()
                if (pRow !in maze.indices || pCol !in maze[pRow].indices || maze[pRow][pCol] == '#') {
                    canMoveY = false
                    break
                }
            }

            if (canMoveY) {
                player.y = newY
            }
        }

        // Snap to center when moving horizontally or vertically
        val col = (player.x / TILE_SIZE).toInt()
        val row = (player.y / TILE_SIZE).toInt()

        if (col in 0 until maze[0].length && row in 0 until maze.size) {
            if (currentDirection == Direction.LEFT || currentDirection == Direction.RIGHT) {
                // Snap Y to center of current tile
                val centerY = tileCenterY(row)
                // Only snap if close enough to center
                if (abs(player.y - centerY) < 5f) {
                    player.y = centerY
                }
            } else if (currentDirection == Direction.UP || currentDirection == Direction.DOWN) {
                // Snap X to center of current tile
                val centerX = tileCenterX(col)
                // Only snap if close enough to center
                if (abs(player.x - centerX) < 5f) {
                    player.x = centerX
                }
            }
        }

        updateGhosts(delta)
        updateMouth()
        checkPellets()
        checkGhostCollision()
    }

    private fun updateMouth() {
        if (opening) {
            mouthAngle += 2f
            if (mouthAngle > 45f) opening = false
        } else {
            mouthAngle -= 2f
            if (mouthAngle < 10f) opening = true
        }
    }

    private fun getRotationAngle(): Float {

        return when (currentDirection) {

            Direction.RIGHT -> 0f
            Direction.DOWN -> 90f
            Direction.LEFT -> 180f
            Direction.UP -> 270f
        }
    }

    private fun canMoveInDirection(direction: Direction): Boolean {
        val distance = TILE_SIZE / 2f

        val testX = when(direction) {
            Direction.LEFT -> player.x - distance
            Direction.RIGHT -> player.x + distance
            else -> player.x
        }

        val testY = when(direction) {
            Direction.UP -> player.y - distance
            Direction.DOWN -> player.y + distance
            else -> player.y
        }

        // Check if we can move in this direction
        if (canMoveTo(testX, testY)) {
            // Also check if the new position would be on a valid tile
            val col = (testX / TILE_SIZE).toInt()
            val row = (testY / TILE_SIZE).toInt()

            // For horizontal movement, also check the tile above and below
            if (direction == Direction.LEFT || direction == Direction.RIGHT) {
                val currentRow = (player.y / TILE_SIZE).toInt()
                // Allow movement if we're aligned with a corridor
                return true
            }

            // For vertical movement, also check the tile left and right
            if (direction == Direction.UP || direction == Direction.DOWN) {
                val currentCol = (player.x / TILE_SIZE).toInt()
                return true
            }

            return true
        }

        return false
    }

    private fun canMoveTo(x: Float, y: Float): Boolean {
        val radius = TILE_SIZE * 0.4f

        val points = listOf(
            Pair(x - radius, y - radius),
            Pair(x + radius, y - radius),
            Pair(x - radius, y + radius),
            Pair(x + radius, y + radius)
        )

        for ((px, py) in points) {
            val col = (px / TILE_SIZE).toInt()
            val row = (py / TILE_SIZE).toInt()

            if (row < 0 || row >= maze.size) return false
            if (col < 0 || col >= maze[row].length) return false
            if (maze[row][col] == '#') return false
        }

        return true
    }
    private fun updateGhosts(delta: Float) {
        // Use local variables for faster access
        val mazeLocal = maze
        val tileSize = TILE_SIZE
        val ghostList = ghosts

        for (i in 0 until ghostList.size) {
            val ghost = ghostList[i]

            // Update timer
            ghost.decisionTimer += delta

            // Get current tile position
            val col = (ghost.x / tileSize).toInt()
            val row = (ghost.y / tileSize).toInt()

            // Bounds check
            if (row !in mazeLocal.indices || col !in mazeLocal[row].indices) {
                continue
            }

            val centerX = tileCenterX(col)
            val centerY = tileCenterY(row)

            val atCenter = abs(ghost.x - centerX) < 3f && abs(ghost.y - centerY) < 3f

            if (atCenter) {
                ghost.x = centerX
                ghost.y = centerY

                if (isIntersection(ghost) && ghost.decisionTimer >= GHOST_UPDATE_INTERVAL) {
                    val available = getAvailableDirections(ghost)
                    val opposite = oppositeDirection(ghost.direction)
                    val validDirections = available.filter { it != opposite }

                    if (validDirections.isNotEmpty() && Math.random() < 0.7) {
                        ghost.direction = validDirections.random()
                    } else if (available.isNotEmpty()) {
                        ghost.direction = available.random()
                    }

                    ghost.decisionTimer = 0f
                }
            }

            // Calculate new position
            var newX = ghost.x
            var newY = ghost.y

            when (ghost.direction) {
                Direction.LEFT -> newX -= ghost.speed * delta
                Direction.RIGHT -> newX += ghost.speed * delta
                Direction.UP -> newY -= ghost.speed * delta
                Direction.DOWN -> newY += ghost.speed * delta
            }

            val newCol = (newX / tileSize).toInt()
            val newRow = (newY / tileSize).toInt()

            if (newRow !in mazeLocal.indices ||
                newCol !in mazeLocal[newRow].indices ||
                mazeLocal[newRow][newCol] == '#') {

                val available = getAvailableDirections(ghost)
                val opposite = oppositeDirection(ghost.direction)
                val validDirections = available.filter { it != opposite }

                ghost.direction = if (validDirections.isNotEmpty()) {
                    validDirections.random()
                } else if (available.isNotEmpty()) {
                    available.random()
                } else {
                    opposite
                }
            } else {
                ghost.x = newX
                ghost.y = newY

                // Snap to center
                if (ghost.direction == Direction.LEFT || ghost.direction == Direction.RIGHT) {
                    val currentRow = (ghost.y / tileSize).toInt()
                    if (currentRow in mazeLocal.indices) {
                        ghost.y = tileCenterY(currentRow)
                    }
                } else if (ghost.direction == Direction.UP || ghost.direction == Direction.DOWN) {
                    val currentCol = (ghost.x / tileSize).toInt()
                    if (currentCol in mazeLocal[0].indices) {
                        ghost.x = tileCenterX(currentCol)
                    }
                }
            }
        }
    }

    // Optimize getAvailableDirections
    private fun getAvailableDirections(ghost: Ghost): List<Direction> {
        val options = mutableListOf<Direction>()
        val col = (ghost.x / TILE_SIZE).toInt()
        val row = (ghost.y / TILE_SIZE).toInt()

        if (row !in maze.indices || col !in maze[row].indices) {
            return listOf(ghost.direction)
        }

        // Check each direction
        if (row > 0 && maze[row - 1][col] != '#') options.add(Direction.UP)
        if (row < maze.size - 1 && maze[row + 1][col] != '#') options.add(Direction.DOWN)
        if (col > 0 && maze[row][col - 1] != '#') options.add(Direction.LEFT)
        if (col < maze[row].length - 1 && maze[row][col + 1] != '#') options.add(Direction.RIGHT)

        if (options.isEmpty()) {
            options.add(oppositeDirection(ghost.direction))
        }

        return options
    }
    private fun isIntersection(ghost: Ghost): Boolean {
        val available = getAvailableDirections(ghost)
        // An intersection is when there are 3 or more directions available,
        // or 2 directions that aren't opposite (a turn)
        if (available.size >= 3) return true
        if (available.size == 2) {
            // Check if the two directions are opposite (straight line) or not (turn)
            val dir1 = available[0]
            val dir2 = available[1]
            return dir1 != oppositeDirection(dir2)
        }
        return false
    }

    private fun oppositeDirection(
        direction: Direction
    ): Direction {

        return when (direction) {
            Direction.LEFT -> Direction.RIGHT
            Direction.RIGHT -> Direction.LEFT
            Direction.UP -> Direction.DOWN
            Direction.DOWN -> Direction.UP
        }
    }
    private fun checkGhostCollision() {

        ghosts.forEach { ghost ->

            val dx = ghost.x - player.x
            val dy = ghost.y - player.y

            val distance =
                kotlin.math.sqrt(dx * dx + dy * dy)

            if (distance < TILE_SIZE * 0.6f) {

                score = 0

                val (row, col) = findSpawnTile()

                player.x =
                    col * TILE_SIZE + TILE_SIZE / 2f

                player.y =
                    row * TILE_SIZE + TILE_SIZE / 2f
            }
        }
    }
    private fun checkPellets() {
        val col = (player.x / TILE_SIZE).toInt()
        val row = (player.y / TILE_SIZE).toInt()

        if (row !in maze.indices || col !in maze[row].indices) {
            return
        }

        if (maze[row][col] == '.') {
            score += 10
            val chars = maze[row].toCharArray()
            chars[col] = ' '
            maze[row] = String(chars)
        }
    }
    private fun drawGame() {
        val holder = holder
        if (!holder.surface.isValid) return

        val canvas = holder.lockCanvas()
        if (canvas == null) return

        try {
            canvas.drawColor(Color.BLACK)

            // Draw in order of efficiency
            drawMaze(canvas)
            drawPellets(canvas)
            drawGhosts(canvas)
            drawPlayer(canvas)
            drawUI(canvas)
        } finally {
            holder.unlockCanvasAndPost(canvas)
        }
    }

    private fun drawMaze(canvas: Canvas) {
        // Use batch drawing for walls
        for (row in maze.indices) {
            val rowStr = maze[row]
            for (col in rowStr.indices) {
                if (rowStr[col] == '#') {
                    val left = col * TILE_SIZE.toFloat()
                    val top = row * TILE_SIZE.toFloat()
                    canvas.drawRect(left, top, left + TILE_SIZE, top + TILE_SIZE, wallPaint)
                }
            }
        }
    }

    private fun drawPellets(canvas: Canvas) {
        val halfTile = TILE_SIZE / 2f

        for (row in maze.indices) {
            val rowStr = maze[row]
            for (col in rowStr.indices) {
                if (rowStr[col] == '.') {
                    canvas.drawCircle(
                        col * TILE_SIZE + halfTile,
                        row * TILE_SIZE + halfTile,
                        3f,
                        pelletPaint
                    )
                }
            }
        }
    }

    private fun drawPlayer(canvas: Canvas) {

        val radius = TILE_SIZE * 0.45f

        val rect = RectF(
            player.x - radius,
            player.y - radius,
            player.x + radius,
            player.y + radius
        )

        canvas.save()

        canvas.rotate(
            getRotationAngle(),
            player.x,
            player.y
        )

        canvas.drawArc(
            rect,
            mouthAngle,
            360f - mouthAngle * 2,
            true,
            playerPaint
        )

        canvas.restore()
    }

    private fun drawGhosts(canvas: Canvas) {
        val radius = TILE_SIZE * 0.4f
        val tileSize = TILE_SIZE.toFloat()

        for (ghost in ghosts) {
            // Draw body
            val rect = rectF
            rect.set(
                ghost.x - radius,
                ghost.y - radius,
                ghost.x + radius,
                ghost.y + radius
            )
            canvas.drawArc(rect, 0f, 180f, true, ghostPaint)

            // Draw eyes (reusing paint objects)
            val eyeRadius = radius / 4
            val pupilRadius = radius / 8

            canvas.drawCircle(ghost.x - radius / 2.5f, ghost.y - radius / 3, eyeRadius, eyePaint)
            canvas.drawCircle(ghost.x - radius / 2.5f, ghost.y - radius / 3, pupilRadius, pupilPaint)
            canvas.drawCircle(ghost.x + radius / 2.5f, ghost.y - radius / 3, eyeRadius, eyePaint)
            canvas.drawCircle(ghost.x + radius / 2.5f, ghost.y - radius / 3, pupilRadius, pupilPaint)
        }
    }

    private fun drawUI(canvas: Canvas) {

        canvas.drawText(
            "Score: $score",
            20f,
            60f,
            textPaint
        )
    }
    private fun generateMaze(
        rows: Int,
        cols: Int
    ): Array<String> {

        val cellRows = rows / 3
        val cellCols = cols / 3

        val cells = Array(cellRows) {
            Array(cellCols) { Cell() }
        }

        val visited = Array(cellRows) {
            BooleanArray(cellCols)
        }

        fun dfs(r: Int, c: Int) {

            visited[r][c] = true

            val dirs = mutableListOf(
                Triple(-1, 0, Direction.UP),
                Triple(1, 0, Direction.DOWN),
                Triple(0, -1, Direction.LEFT),
                Triple(0, 1, Direction.RIGHT)
            )

            dirs.shuffle()

            for ((dr, dc, dir) in dirs) {

                val nr = r + dr
                val nc = c + dc

                if (
                    nr !in 0 until cellRows ||
                    nc !in 0 until cellCols ||
                    visited[nr][nc]
                ) continue

                cells[r][c].connections.add(dir)

                cells[nr][nc].connections.add(
                    when (dir) {
                        Direction.UP -> Direction.DOWN
                        Direction.DOWN -> Direction.UP
                        Direction.LEFT -> Direction.RIGHT
                        Direction.RIGHT -> Direction.LEFT
                    }
                )

                dfs(nr, nc)
            }
        }

        dfs(0, 0)

        repeat(cellRows * cellCols / 2) {

            val r = (0 until cellRows).random()
            val c = (0 until cellCols).random()

            val candidates = mutableListOf<Pair<Int, Int>>()

            if (r > 0) candidates.add(r - 1 to c)
            if (r < cellRows - 1) candidates.add(r + 1 to c)
            if (c > 0) candidates.add(r to c - 1)
            if (c < cellCols - 1) candidates.add(r to c + 1)

            val (nr, nc) = candidates.random()

            when {
                nr < r -> {
                    cells[r][c].connections.add(Direction.UP)
                    cells[nr][nc].connections.add(Direction.DOWN)
                }
                nr > r -> {
                    cells[r][c].connections.add(Direction.DOWN)
                    cells[nr][nc].connections.add(Direction.UP)
                }
                nc < c -> {
                    cells[r][c].connections.add(Direction.LEFT)
                    cells[nr][nc].connections.add(Direction.RIGHT)
                }
                else -> {
                    cells[r][c].connections.add(Direction.RIGHT)
                    cells[nr][nc].connections.add(Direction.LEFT)
                }
            }
        }

        val maze = Array(rows) {
            CharArray(cols) { '#' }
        }

        for (r in 0 until cellRows) {

            for (c in 0 until cellCols) {

                val centerR = r * 3 + 1
                val centerC = c * 3 + 1

                if (
                    centerR >= rows - 1 ||
                    centerC >= cols - 1
                ) continue

                maze[centerR][centerC] = '.'

                val conns = cells[r][c].connections

                if (Direction.UP in conns)
                    maze[centerR - 1][centerC] = '.'

                if (Direction.DOWN in conns)
                    maze[centerR + 1][centerC] = '.'

                if (Direction.LEFT in conns)
                    maze[centerR][centerC - 1] = '.'

                if (Direction.RIGHT in conns)
                    maze[centerR][centerC + 1] = '.'
            }
        }

        repeat(100) {

            for (r in 1 until rows - 1) {

                for (c in 1 until cols - 1) {

                    if (maze[r][c] != '.') continue

                    var exits = 0

                    if (maze[r - 1][c] == '.') exits++
                    if (maze[r + 1][c] == '.') exits++
                    if (maze[r][c - 1] == '.') exits++
                    if (maze[r][c + 1] == '.') exits++

                    if (exits == 1 && Math.random() < 0.7) {

                        val walls = mutableListOf<Pair<Int, Int>>()

                        if (maze[r - 1][c] == '#') walls.add(r - 1 to c)
                        if (maze[r + 1][c] == '#') walls.add(r + 1 to c)
                        if (maze[r][c - 1] == '#') walls.add(r to c - 1)
                        if (maze[r][c + 1] == '#') walls.add(r to c + 1)

                        if (walls.isNotEmpty()) {

                            val (wr, wc) = walls.random()
                            maze[wr][wc] = '.'
                        }
                    }
                }
            }
        }

        return Array(rows) { String(maze[it]) }
    }

    private fun spawnGhosts(count: Int) {
        ghosts.clear()

        repeat(count) {
            var row: Int
            var col: Int

            do {
                row = (1 until maze.size - 1).random()
                col = (1 until maze[row].length - 1).random()
            } while (maze[row][col] != '.')

            ghosts.add(
                Ghost(
                    x = tileCenterX(col),
                    y = tileCenterY(row),
                    direction = Direction.values().random(),
                    decisionTimer = 0f
                )
            )
        }
    }

    override fun onSizeChanged(
        w: Int,
        h: Int,
        oldw: Int,
        oldh: Int
    ) {
        super.onSizeChanged(w, h, oldw, oldh)

        val cols = (w / TILE_SIZE)
        val rows = (h / TILE_SIZE)

        maze = generateMaze(
            if (rows % 2 == 0) rows - 1 else rows,
            if (cols % 2 == 0) cols - 1 else cols
        )

        val (spawnRow, spawnCol) = findSpawnTile()

        player.x =
            spawnCol * TILE_SIZE + TILE_SIZE / 2f

        player.y =
            spawnRow * TILE_SIZE + TILE_SIZE / 2f

        calibrate();
        spawnGhosts(4);
    }

    private fun findSpawnTile(): Pair<Int, Int> {

        val centerRow = maze.size / 2
        val centerCol = maze[0].length / 2

        for (radius in 0..maxOf(centerRow, centerCol)) {

            for (row in (centerRow - radius)..(centerRow + radius)) {

                for (col in (centerCol - radius)..(centerCol + radius)) {

                    if (
                        row in maze.indices &&
                        col in maze[row].indices &&
                        maze[row][col] == '.'
                    ) {
                        return Pair(row, col)
                    }
                }
            }
        }

        return Pair(1, 1)
    }
}

enum class Direction {
    UP,
    DOWN,
    LEFT,
    RIGHT
}
private data class Cell(
    val connections: MutableSet<Direction> = mutableSetOf()
)