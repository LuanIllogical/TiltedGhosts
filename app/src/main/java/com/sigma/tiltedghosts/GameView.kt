package com.sigma.tiltedghosts

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.math.abs

class GameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : SurfaceView(context, attrs), Runnable {

    companion object {
        const val TILE_SIZE = 64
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
        textSize = 50f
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

        if (kotlin.math.abs(correctedX) >
            kotlin.math.abs(correctedY)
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
    private fun canMoveInDirection(
        direction: Direction
    ): Boolean {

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

        return canMoveTo(testX, testY)
    }

    override fun run() {

        while (running) {

            val now = System.currentTimeMillis()
            val deltaTime =
                (now - lastTime) / 1000f

            lastTime = now

            update(deltaTime)
            drawGame()
        }
    }

    private fun update(delta: Float) {

        if (canMoveInDirection(desiredDirection)) {
            currentDirection = desiredDirection
        }

        var newX = player.x
        var newY = player.y

        when (currentDirection) {

            Direction.LEFT ->
                newX -= player.speed * delta

            Direction.RIGHT ->
                newX += player.speed * delta

            Direction.UP ->
                newY -= player.speed * delta

            Direction.DOWN ->
                newY += player.speed * delta
        }

        if (canMoveTo(newX, player.y)) {
            player.x = newX
        }

        if (canMoveTo(player.x, newY)) {
            player.y = newY
        }
        updateGhosts(delta)
        updateMouth()
        checkPellets()
        checkGhostCollision()
    }
    private fun updateGhosts(delta: Float) {

        ghosts.forEach { ghost ->

            var newX = ghost.x
            var newY = ghost.y

            when (ghost.direction) {

                Direction.LEFT ->
                    newX -= ghost.speed * delta

                Direction.RIGHT ->
                    newX += ghost.speed * delta

                Direction.UP ->
                    newY -= ghost.speed * delta

                Direction.DOWN ->
                    newY += ghost.speed * delta
            }

            if (canGhostMoveTo(newX, newY)) {

                ghost.x = newX
                ghost.y = newY

            } else {

                val options = mutableListOf<Direction>()

                Direction.values().forEach { dir ->

                    val testX =
                        when(dir) {
                            Direction.LEFT -> ghost.x - TILE_SIZE
                            Direction.RIGHT -> ghost.x + TILE_SIZE
                            else -> ghost.x
                        }

                    val testY =
                        when(dir) {
                            Direction.UP -> ghost.y - TILE_SIZE
                            Direction.DOWN -> ghost.y + TILE_SIZE
                            else -> ghost.y
                        }

                    if (canGhostMoveTo(testX, testY)) {
                        options.add(dir)
                    }
                }

                if (options.isNotEmpty()) {
                    ghost.direction = options.random()
                }
            }
        }
    }
    private fun updateMouth() {

        if (opening) {
            mouthAngle += 2f

            if (mouthAngle > 45f)
                opening = false
        } else {

            mouthAngle -= 2f

            if (mouthAngle < 10f)
                opening = true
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
    private fun checkPellets() {

        val col =
            (player.x / TILE_SIZE).toInt()

        val row =
            (player.y / TILE_SIZE).toInt()

        if (row < 0 || row >= maze.size)
            return

        if (col < 0 || col >= maze[row].length)
            return

        if (maze[row][col] == '.') {

            score += 10

            val chars =
                maze[row].toCharArray()

            chars[col] = ' '

            maze[row] = String(chars)
        }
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

            if (row < 0 || row >= maze.size)
                return false

            if (col < 0 || col >= maze[row].length)
                return false

            if (maze[row][col] == '#')
                return false
        }

        return true
    }
    private fun canGhostMoveTo(
        x: Float,
        y: Float
    ): Boolean {

        val radius = TILE_SIZE * 0.35f

        val points = listOf(
            Pair(x - radius, y - radius),
            Pair(x + radius, y - radius),
            Pair(x - radius, y + radius),
            Pair(x + radius, y + radius)
        )

        for ((px, py) in points) {

            val col = (px / TILE_SIZE).toInt()
            val row = (py / TILE_SIZE).toInt()

            if (
                row !in maze.indices ||
                col !in maze[row].indices
            ) {
                return false
            }

            if (maze[row][col] == '#')
                return false
        }

        return true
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
    private fun drawGame() {

        if (!holder.surface.isValid)
            return

        val canvas =
            holder.lockCanvas()

        canvas.drawColor(Color.BLACK)

        drawMaze(canvas)
        drawPellets(canvas)
        drawPlayer(canvas)
        drawGhosts(canvas)
        drawUI(canvas)

        holder.unlockCanvasAndPost(canvas)
    }

    private fun drawMaze(canvas: Canvas) {

        for (row in maze.indices) {

            for (col in maze[row].indices) {

                if (maze[row][col] == '#') {

                    canvas.drawRect(
                        (col * TILE_SIZE).toFloat(),
                        (row * TILE_SIZE).toFloat(),
                        ((col + 1) * TILE_SIZE).toFloat(),
                        ((row + 1) * TILE_SIZE).toFloat(),
                        wallPaint
                    )
                }
            }
        }
    }

    private fun drawPellets(canvas: Canvas) {

        for (row in maze.indices) {

            for (col in maze[row].indices) {

                if (maze[row][col] == '.') {

                    canvas.drawCircle(
                        col * TILE_SIZE + TILE_SIZE / 2f,
                        row * TILE_SIZE + TILE_SIZE / 2f,
                        6f,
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

        ghosts.forEach { ghost ->

            ghostPaint.color = Color.RED

            val radius = TILE_SIZE * 0.4f

            canvas.drawCircle(
                ghost.x,
                ghost.y,
                radius,
                ghostPaint
            )

            val eyePaint = Paint().apply {
                color = Color.WHITE
            }

            canvas.drawCircle(
                ghost.x - radius / 3,
                ghost.y - radius / 4,
                radius / 6,
                eyePaint
            )

            canvas.drawCircle(
                ghost.x + radius / 3,
                ghost.y - radius / 4,
                radius / 6,
                eyePaint
            )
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

    fun resume() {

        running = true

        thread = Thread(this)
        thread?.start()
    }

    fun pause() {

        running = false

        thread?.join()
    }

    private fun generateMaze(
        rows: Int,
        cols: Int
    ): Array<String> {

        val maze = Array(rows) {
            CharArray(cols) { '#' }
        }

        fun carve(row: Int, col: Int) {

            maze[row][col] = '.'

            val directions = mutableListOf(
                Pair(-2, 0),
                Pair(2, 0),
                Pair(0, -2),
                Pair(0, 2)
            )

            directions.shuffle()

            for ((dr, dc) in directions) {

                val newRow = row + dr
                val newCol = col + dc

                if (
                    newRow > 0 &&
                    newRow < rows - 1 &&
                    newCol > 0 &&
                    newCol < cols - 1 &&
                    maze[newRow][newCol] == '#'
                ) {

                    maze[row + dr / 2][col + dc / 2] = '.'

                    carve(newRow, newCol)
                }
            }
        }

        carve(1, 1)
        for (row in 1 until rows - 1) {

            for (col in 1 until cols - 1) {

                if (Math.random() < 0.08) {
                    maze[row][col] = '.'
                }
            }
        }
        return Array(rows) { row ->
            String(maze[row])
        }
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
                    x = col * TILE_SIZE + TILE_SIZE / 2f,
                    y = row * TILE_SIZE + TILE_SIZE / 2f,
                    direction = Direction.values().random()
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