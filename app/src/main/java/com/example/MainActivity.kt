package com.example

import android.content.Context
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.audio.SoundEngine
import com.example.game.data.GamePreferences
import com.example.game.engine.GameEngine
import com.example.game.model.GameMode
import com.example.game.model.HapticEvent
import com.example.game.render.WorldRenderer
import com.example.ui.components.GameControlsOverlay
import com.example.ui.components.GameHud
import com.example.ui.screens.*
import com.example.ui.theme.SuperCapTheme

import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : ComponentActivity() {
    private lateinit var soundEngine: SoundEngine
    private lateinit var gameEngine: GameEngine
    private lateinit var glView: GLSurfaceView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = GamePreferences(this)
        soundEngine = SoundEngine(prefs.load().soundEnabled)
        gameEngine = GameEngine(soundEngine, prefs) { event -> triggerHaptic(event) }

        glView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            preserveEGLContextOnPause = true
            setRenderer(WorldRenderer(gameEngine))
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            var lastScaled = false
            var lastRenderW = 0
            var lastRenderH = 0
            var pendingResize: Runnable? = null
            addOnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
                val lw = right - left
                val lh = bottom - top
                if (lw <= 0 || lh <= 0) return@addOnLayoutChangeListener
                val shortSide = minOf(lw, lh)
                val shouldScale = shortSide > 720
                val rw = if (shouldScale) (lw * (720f / shortSide)).toInt().coerceAtLeast(360) else 0
                val rh = if (shouldScale) (lh * (720f / shortSide)).toInt().coerceAtLeast(360) else 0
                if (shouldScale == lastScaled && rw == lastRenderW && rh == lastRenderH) {
                    return@addOnLayoutChangeListener
                }
                if (!shouldScale && !lastScaled) {
                    // Already using native layout size; never call setFixedSize unnecessarily
                    return@addOnLayoutChangeListener
                }
                lastScaled = shouldScale
                lastRenderW = rw
                lastRenderH = rh
                pendingResize?.let { removeCallbacks(it) }
                val resizeTask = Runnable {
                    if (!isAttachedToWindow) return@Runnable
                    if (shouldScale) {
                        holder.setFixedSize(rw, rh)
                    } else {
                        holder.setSizeFromLayout()
                    }
                }
                pendingResize = resizeTask
                // Post outside layout pass so ViewRootImpl SurfaceSyncGroup is never stalled
                post(resizeTask)
            }
        }

        setContent {
            SuperCapTheme {
                val hud by gameEngine.hud.collectAsStateWithLifecycle()

                BackHandler(enabled = hud.mode == GameMode.PLAYING) {
                    gameEngine.togglePause()
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Full-bleed real-time 3D OpenGL ES world
                    AndroidView(
                        factory = { glView },
                        modifier = Modifier.fillMaxSize()
                    )

                    when (hud.mode) {
                        GameMode.TITLE -> TitleScreenOverlay(
                            hud = hud,
                            onPlay = { gameEngine.startNewGame(0) },
                            onOpenWorlds = { gameEngine.openWorldSelect() },
                            onToggleSound = { gameEngine.toggleSound() }
                        )
                        GameMode.WORLD_SELECT -> WorldSelectOverlay(
                            hud = hud,
                            onSelectWorld = { idx -> gameEngine.startNewGame(idx) },
                            onBack = { gameEngine.returnToTitle() }
                        )
                        GameMode.PLAYING -> {
                            GameControlsOverlay(
                                canShootFire = hud.canShootFire,
                                onMoveChange = { x, y -> gameEngine.setMoveInput(x, y) },
                                onJumpChange = { held -> gameEngine.setJumpHeld(held) },
                                onActionTap = { gameEngine.triggerAction() },
                                onPoundTap = { gameEngine.triggerGroundPound() },
                                onCameraDrag = { dx -> gameEngine.rotateCameraBy(dx) },
                                onCameraPitchDrag = { dy -> gameEngine.adjustCameraPitch(dy) },
                                onCameraTurnButton = { dir -> gameEngine.setCameraRotateButton(dir) },
                                onCameraRecenter = { gameEngine.recenterCamera() }
                            )
                            GameHud(
                                hud = hud,
                                onPause = { gameEngine.togglePause() },
                                onToggleSound = { gameEngine.toggleSound() }
                            )
                        }
                        GameMode.PAUSED -> {
                            GameHud(
                                hud = hud,
                                onPause = { gameEngine.togglePause() },
                                onToggleSound = { gameEngine.toggleSound() }
                            )
                            PauseOverlay(
                                onResume = { gameEngine.togglePause() },
                                onRetry = { gameEngine.retryWorld() },
                                onWorlds = { gameEngine.openWorldSelect() },
                                onMenu = { gameEngine.returnToTitle() }
                            )
                        }
                        GameMode.VICTORY -> VictoryOverlay(
                            hud = hud,
                            onNextWorld = { gameEngine.nextWorld() },
                            onRetry = { gameEngine.retryWorld() },
                            onMenu = { gameEngine.returnToTitle() }
                        )
                        GameMode.GAME_OVER -> GameOverOverlay(
                            hud = hud,
                            onRetry = { gameEngine.retryWorld() },
                            onWorlds = { gameEngine.openWorldSelect() },
                            onMenu = { gameEngine.returnToTitle() }
                        )
                    }
                }
            }
        }

        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onResume() {
        super.onResume()
        WindowCompat.getInsetsController(window, window.decorView)
            .hide(WindowInsetsCompat.Type.systemBars())
        glView.onResume()
    }

    override fun onPause() {
        super.onPause()
        gameEngine.pauseIfPlaying()
        glView.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        soundEngine.release()
    }

    private fun triggerHaptic(event: HapticEvent) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vibrator.hasVibrator()) return

            val (ms, amp) = when (event) {
                HapticEvent.JUMP -> 16L to 70
                HapticEvent.COIN -> 12L to 60
                HapticEvent.STOMP -> 28L to 140
                HapticEvent.SPRING -> 24L to 120
                HapticEvent.POWER_UP -> 42L to 160
                HapticEvent.HURT -> 65L to 220
                HapticEvent.BOSS_HIT -> 75L to 255
                HapticEvent.VICTORY -> 90L to 200
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, amp))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(ms)
            }
        } catch (_: Throwable) {
        }
    }
}
