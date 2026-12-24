package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.game.audio.SoundEngine
import com.example.game.data.GamePreferences
import com.example.game.engine.GameEngine
import com.example.game.model.BossPhase
import com.example.game.model.Enemy
import com.example.game.model.EnemyType
import com.example.game.model.GameMode
import com.example.game.model.LevelFactory
import com.example.game.model.PowerForm
import com.example.game.model.PowerUp
import com.example.game.model.PowerUpType
import com.example.game.model.Fireball
import com.example.game.model.Shockwave
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GameEngineTest {

    private lateinit var context: Context
    private lateinit var prefs: GamePreferences
    private lateinit var sound: SoundEngine
    private lateinit var engine: GameEngine

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("super_cap_3d_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        prefs = GamePreferences(context)
        sound = SoundEngine(initialEnabled = false)
        engine = GameEngine(sound, prefs) {}
    }

    @Test
    fun allWorldsHaveValidSpawnPlatformsGoalsAndBosses() {
        assertEquals(3, LevelFactory.WORLD_COUNT)
        for (idx in 0 until LevelFactory.WORLD_COUNT) {
            val level = LevelFactory.create(idx)
            assertTrue("World $idx must have platforms", level.platforms.isNotEmpty())
            assertTrue("World $idx must have coins", level.coins.isNotEmpty())
            assertTrue("World $idx must have stars", level.stars.isNotEmpty())
            assertNotNull("World $idx must have boss", level.boss)
            assertTrue("World $idx goal should start locked by boss", level.goal.lockedByBoss)
            assertTrue("World $idx killY should be below spawn Y", level.killY < level.spawn.y)

            val spawnSupport = level.platforms.any { p ->
                val top = p.y + p.sy * 0.5f
                level.spawn.x in (p.x - p.sx * 0.5f)..(p.x + p.sx * 0.5f) &&
                    level.spawn.z in (p.z - p.sz * 0.5f)..(p.z + p.sz * 0.5f) &&
                    top <= level.spawn.y
            }
            assertTrue("World $idx spawn must be above a solid platform", spawnSupport)

            val grandStar = level.stars.firstOrNull { it.isGrandStar }
            assertNotNull("World $idx must have a Grand Star", grandStar)
            assertFalse("World $idx Grand Star starts hidden until boss defeat", grandStar!!.visible)
        }
    }

    @Test
    fun playerLandsMovesJumpsAndDoubleJumps() {
        engine.startNewGame(0)
        assertEquals(GameMode.PLAYING, engine.mode)

        // Let player settle onto the opening meadow platform
        stepSeconds(0.6f)
        assertTrue("Player should land on starting ground", engine.player.grounded)
        assertEquals(0, engine.player.jumpCount)

        // Move forward (-Z when cameraYaw = 0)
        val startZ = engine.player.z
        engine.setMoveInput(0f, -1f)
        stepSeconds(0.4f)
        assertTrue("Forward input should move player toward -Z", engine.player.z < startZ - 0.5f)
        engine.setMoveInput(0f, 0f)

        // First jump
        engine.setJumpHeld(true)
        engine.step(0.02f)
        assertFalse(engine.player.grounded)
        assertEquals(1, engine.player.jumpCount)
        assertTrue(engine.player.vy > 10f)

        // Release and press jump mid-air for double jump
        engine.setJumpHeld(false)
        engine.step(0.02f)
        engine.setJumpHeld(true)
        engine.step(0.02f)
        assertEquals(2, engine.player.jumpCount)
        assertTrue("Double jump should trigger spin flip", engine.player.spinFlipAngle > 0f)
    }

    @Test
    fun pauseClearsHeldAndQueuedInputs() {
        engine.startNewGame(0)
        stepSeconds(0.5f)

        engine.setMoveInput(1f, -1f)
        engine.setJumpHeld(true)
        engine.setCameraRotateButton(1f)
        engine.pauseIfPlaying()

        assertEquals(GameMode.PAUSED, engine.mode)
        assertEquals(0f, engine.inputX, 0.0001f)
        assertEquals(0f, engine.inputY, 0.0001f)

        // Resuming should not immediately trigger a stuck jump or camera rotation
        val camBefore = engine.cameraYaw
        val zBefore = engine.player.z
        val xBefore = engine.player.x
        engine.togglePause()
        assertEquals(GameMode.PLAYING, engine.mode)
        stepSeconds(0.2f)
        assertEquals(camBefore, engine.cameraYaw, 0.001f)
        assertEquals(xBefore, engine.player.x, 0.05f)
        assertEquals(zBefore, engine.player.z, 0.05f)
        assertTrue(engine.player.grounded)
    }

    @Test
    fun coinCollectionIncreasesCoinsAndScore() {
        engine.startNewGame(0)
        val coin = engine.level.coins.first()
        engine.player.x = coin.x
        engine.player.y = coin.y - 0.7f
        engine.player.z = coin.z

        engine.step(0.02f)
        assertTrue(coin.collected)
        stepSeconds(0.16f)
        assertEquals(1, engine.hud.value.coins)
        assertTrue(engine.hud.value.score >= 50)
    }

    @Test
    fun timeoutCostsOnlyOneLifeAndResetsTimer() {
        engine.startNewGame(0)
        assertEquals(3, engine.player.lives)

        // Advance just past 300s (step dt is clamped to 0.04s)
        var steps = 0
        while (steps < 7550) {
            engine.step(0.04f)
            steps++
        }

        assertEquals("Timeout should deduct only 1 life instead of draining all lives", 2, engine.player.lives)
        assertEquals(GameMode.PLAYING, engine.mode)
        assertTrue("Timer should reset near 300s after timeout respawn", engine.hud.value.timeLeft > 290)
    }

    @Test
    fun groundPoundShockwaveIsNotHazardAndBossShockwaveIsHazard() {
        engine.startNewGame(0)
        stepSeconds(0.5f)
        val initialHp = engine.player.health

        // Add non-hazard shockwave overlapping player
        engine.shockwaves.add(
            Shockwave(
                x = engine.player.x,
                y = engine.player.y + 0.08f,
                z = engine.player.z,
                radius = 0.0f,
                maxRadius = 4f,
                speed = 1f,
                color = floatArrayOf(1f, 0.35f, 0.08f),
                isHazard = false
            )
        )
        engine.step(0.02f)
        assertEquals("Non-hazard shockwave must not hurt player", initialHp, engine.player.health)

        // Add hazard shockwave centered at player's radius ring
        engine.shockwaves.clear()
        engine.shockwaves.add(
            Shockwave(
                x = engine.player.x + 1.0f,
                y = engine.player.y,
                z = engine.player.z,
                radius = 1.0f,
                maxRadius = 8f,
                speed = 0.1f,
                color = floatArrayOf(1f, 0.9f, 0.9f),
                isHazard = true
            )
        )
        engine.step(0.02f)
        assertEquals("Hazard shockwave must hurt player even with bright color", initialHp - 1, engine.player.health)
    }

    @Test
    fun fallenPowerUpsAndFireballsAreCulledBelowKillY() {
        engine.startNewGame(0)
        engine.powerUps.add(
            PowerUp(
                id = 999,
                type = PowerUpType.MUSHROOM,
                x = 50f,
                y = engine.level.killY - 3f,
                z = 50f,
                emergeTimer = 0f
            )
        )
        engine.fireballs.add(
            Fireball(
                x = 50f,
                y = engine.level.killY - 3f,
                z = 50f,
                vx = 0f,
                vy = -1f,
                vz = 0f,
                fromPlayer = true
            )
        )

        engine.step(0.02f)
        assertTrue("Fallen mushroom power-up should be culled", engine.powerUps.isEmpty())
        assertTrue("Fallen fireball should be culled", engine.fireballs.isEmpty())
    }

    @Test
    fun slidingShellRespectsVerticalSeparation() {
        engine.startNewGame(0)
        val enemies = engine.level.enemies as MutableList<Enemy>
        val shell = Enemy(
            id = 500,
            type = EnemyType.SHELLBACK,
            x = 0f,
            y = 1.0f,
            z = 0f,
            vx = 8f,
            shellMode = true,
            shellSliding = true
        )
        val highEnemy = Enemy(
            id = 501,
            type = EnemyType.WING_SHROOM,
            x = 0.2f,
            y = 5.0f,
            z = 0f,
            patrolRange = 0f
        )
        val sameHeightEnemy = Enemy(
            id = 502,
            type = EnemyType.GLOOMSHROOM,
            x = 0.2f,
            y = 1.0f,
            z = 0f,
            patrolRange = 0f
        )
        enemies.add(shell)
        enemies.add(highEnemy)
        enemies.add(sameHeightEnemy)

        // Keep player away from test spot
        engine.player.x = 0f
        engine.player.y = 1.2f
        engine.player.z = 6f

        engine.step(0.02f)
        assertTrue("High-flying enemy must survive shell passing underneath", highEnemy.alive)
        assertFalse("Same-height enemy must be knocked out by sliding shell", sameHeightEnemy.alive)
    }

    @Test
    fun bossDefeatUnlocksGoalAndRevealsGrandStar() {
        engine.startNewGame(0)
        val boss = engine.level.boss!!
        // Move player into boss arena to activate boss
        engine.player.x = boss.arenaCenterX
        engine.player.y = boss.groundY + 1.0f
        engine.player.z = boss.arenaCenterZ + 2.5f
        engine.step(0.02f)
        assertTrue("Boss should activate inside arena", boss.active)
        assertEquals(BossPhase.PATROL, boss.phase)

        // Switch player to Fire Form and defeat boss with 3 hits while stunned
        engine.player.powerForm = PowerForm.FIRE
        repeat(boss.maxHp) {
            boss.phase = BossPhase.STUNNED
            engine.fireballs.add(
                Fireball(
                    x = boss.x,
                    y = boss.y + 1.0f,
                    z = boss.z,
                    vx = 0f,
                    vy = 0f,
                    vz = 0f,
                    fromPlayer = true
                )
            )
            engine.step(0.02f)
        }

        assertTrue("Boss should be defeated", boss.defeated)
        assertFalse("Goal should unlock after boss defeat", engine.level.goal.lockedByBoss)
        assertTrue("Grand Star should become visible", engine.level.stars.first { it.isGrandStar }.visible)
    }

    @Test
    fun retryAndNextWorldResetStateProperly() {
        engine.startNewGame(0)
        engine.player.lives = 1
        engine.retryWorld()
        assertEquals(3, engine.player.lives)
        assertEquals(0, engine.worldIndex)
        assertEquals(GameMode.PLAYING, engine.mode)

        engine.nextWorld()
        assertEquals(1, engine.worldIndex)
        engine.nextWorld()
        assertEquals(2, engine.worldIndex)
        engine.nextWorld()
        assertEquals(0, engine.worldIndex)
    }

    @Test
    fun soundEngineReleaseIsSafeAndIdempotent() {
        val activeSound = SoundEngine(initialEnabled = true)
        activeSound.release()
        activeSound.release()
        activeSound.playJump(false)
        activeSound.playCoin()
        activeSound.playVictory()
    }

    @Test
    fun preferencesPersistHighScoreStarsAndSoundToggle() {
        prefs.setSoundEnabled(false)
        val after = prefs.recordRun(worldIndex = 1, score = 1234, coins = 12, starsEarned = 2)
        assertFalse(after.soundEnabled)
        assertEquals(1234, after.highScore)
        assertEquals(2, after.starsByWorld[1])

        // Re-read from fresh instance
        val reloaded = GamePreferences(context).load()
        assertFalse(reloaded.soundEnabled)
        assertEquals(1234, reloaded.highScore)
        assertEquals(2, reloaded.starsByWorld[1])
    }

    @Test
    fun cameraPitchIsClampedAndRecenterAlignsBehindPlayer() {
        engine.startNewGame(0)
        // Pitch clamps cleanly within safe bounds
        engine.adjustCameraPitch(5f)
        assertEquals(0.72f, engine.cameraPitch, 0.001f)
        engine.adjustCameraPitch(-5f)
        assertEquals(0.18f, engine.cameraPitch, 0.001f)

        // Turn player toward +X (facingYaw = 90 deg) and offset camera
        engine.player.facingYaw = 90f
        engine.cameraYaw = 0f
        engine.recenterCamera()
        stepSeconds(1.2f)
        val expectedYaw = (-Math.PI / 2.0).toFloat()
        var diff = (expectedYaw - engine.cameraYaw) % (Math.PI.toFloat() * 2f)
        if (diff > Math.PI.toFloat()) diff -= Math.PI.toFloat() * 2f
        if (diff < -Math.PI.toFloat()) diff += Math.PI.toFloat() * 2f
        assertTrue("Camera should recenter behind player facing direction", kotlin.math.abs(diff) < 0.05f)

        // Manual drag cancels active recenter
        engine.cameraYaw = 0.5f
        engine.recenterCamera()
        engine.rotateCameraBy(0.2f)
        val afterDrag = engine.cameraYaw
        stepSeconds(0.5f)
        assertEquals(afterDrag, engine.cameraYaw, 0.001f)
    }

    private fun stepSeconds(seconds: Float, dt: Float = 0.02f) {
        val steps = (seconds / dt).toInt()
        repeat(steps) { engine.step(dt) }
    }
}
