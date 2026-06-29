package com.sigma.tiltedghosts

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.PopupMenu
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private lateinit var gameView: GameView
    private lateinit var tvScore: TextView
    private lateinit var tvLives: TextView
    private lateinit var tvStage: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Kill the default action bar
        supportActionBar?.hide()

        setContentView(R.layout.activity_main)

        gameView = findViewById(R.id.gameView)
        tvScore  = findViewById(R.id.tvScore)
        tvLives  = findViewById(R.id.tvLives)
        tvStage  = findViewById(R.id.tvStage)

        gameView.onScoreChanged = { newScore ->
            runOnUiThread { tvScore.text = "Score: $newScore" }
        }
        gameView.onLivesChanged = { newLives ->
            runOnUiThread { tvLives.text = "❤️".repeat(newLives) }
        }
        gameView.onStageChanged = { newStage ->
            runOnUiThread { tvStage.text = "Stage: $newStage" }
        }

        findViewById<ImageButton>(R.id.btnMenu).setOnClickListener { anchor ->
            PopupMenu(this, anchor).apply {
                menu.add(0, 1, 0, "Calibrate")
                menu.add(0, 2, 1, "Restart")
                setOnMenuItemClickListener { item ->
                    when (item.itemId) {
                        1 -> { gameView.calibrate(); true }
                        2 -> { gameView.restart();   true }
                        else -> false
                    }
                }
                show()
            }
        }

        gameView.setOnTouchListener { _, _ ->
            when (gameView.currentGameState()) {
                GameState.WAITING     -> gameView.startGame()
                GameState.GAME_OVER   -> gameView.restart()
                GameState.STAGE_CLEAR -> gameView.nextStage()
                GameState.PLAYING     -> {}
            }
            false
        }

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sensorManager.registerListener(
            this,
            sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
            SensorManager.SENSOR_DELAY_GAME
        )
    }

    override fun onSensorChanged(event: SensorEvent) {
        gameView.setTilt(event.values[1], event.values[0])
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onResume() {
        super.onResume()
        gameView.resume()
    }

    override fun onPause() {
        super.onPause()
        gameView.pause()
    }
}