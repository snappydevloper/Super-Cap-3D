package com.example.game.engine

import com.example.game.audio.SoundEngine
import com.example.game.data.GamePreferences
import com.example.game.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.*

class GameEngine(
    private val sound: SoundEngine,
    private val prefs: GamePreferences,
    private val onHaptic: (HapticEvent) -> Unit
) {
    val stateLock = Any()

    private val _hud = MutableStateFlow(HudSnapshot())
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    @Volatile
    var mode: GameMode = GameMode.TITLE
        private set

    var worldIndex: Int = 0
        private set

    var level: LevelData = LevelFactory.create(0)
        private set

    val player = PlayerState()
    val powerUps = mutableListOf<PowerUp>()
    val fireballs = mutableListOf<Fireball>()
    val particles = mutableListOf<Particle>()
    val shockwaves = mutableListOf<Shockwave>()

    var worldTime: Float = 0f
        private set
    var cameraYaw: Float = 0f
    var cameraPitch: Float = 0.36f
    var cameraShake: Float = 0f

    // Player inputs (written from UI thread, read in GL render thread under lock or volatile)
    @Volatile var inputX: Float = 0f
    @Volatile var inputY: Float = 0f
    @Volatile private var jumpHeld: Boolean = false
    @Volatile private var jumpPressedQueued: Boolean = false
    @Volatile private var actionPressedQueued: Boolean = false
    @Volatile private var poundPressedQueued: Boolean = false
    @Volatile private var camRotateInput: Float = 0f
    @Volatile private var cameraRecenterActive: Boolean = false
    @Volatile private var cameraRecenterTargetYaw: Float = 0f

    private var score: Int = 0
    private var coinsCollected: Int = 0
    private var timeLeft: Float = 300f
    private var bannerText: String = ""
    private var bannerTimer: Float = 0f
    private var bannerSeq: Int = 0
    private var hudEmitAccum: Float = 0f
    private var nextPowerUpId: Int = 100
    private var highScore: Int = 0
    private var starsByWorld: Map<Int, Int> = emptyMap()
    private var comboCount: Int = 0

    init {
        val saved = prefs.load()
        highScore = saved.highScore
        starsByWorld = saved.starsByWorld
        sound.enabled = saved.soundEnabled
        loadWorld(0, keepMode = GameMode.TITLE)
    }

    fun startNewGame(index: Int = worldIndex) {
        synchronized(stateLock) {
            score = 0
            coinsCollected = 0
            player.lives = 3
            loadWorld(index, keepMode = GameMode.PLAYING)
            showBanner("${level.code} ${level.name.uppercase()}")
            emitHud(force = true)
        }
    }

    fun openWorldSelect() {
        synchronized(stateLock) {
            mode = GameMode.WORLD_SELECT
            emitHud(force = true)
        }
    }

    fun returnToTitle() {
        synchronized(stateLock) {
            loadWorld(0, keepMode = GameMode.TITLE)
            emitHud(force = true)
        }
    }

    fun togglePause() {
        synchronized(stateLock) {
            mode = when (mode) {
                GameMode.PLAYING -> {
                    clearInputs()
                    GameMode.PAUSED
                }
                GameMode.PAUSED -> GameMode.PLAYING
                else -> mode
            }
            emitHud(force = true)
        }
    }

    fun pauseIfPlaying() {
        synchronized(stateLock) {
            if (mode == GameMode.PLAYING) {
                clearInputs()
                mode = GameMode.PAUSED
                emitHud(force = true)
            }
        }
    }

    fun retryWorld() {
        synchronized(stateLock) {
            player.lives = 3
            score = 0
            coinsCollected = 0
            loadWorld(worldIndex, keepMode = GameMode.PLAYING)
            showBanner("READY! GO!")
            emitHud(force = true)
        }
    }

    fun nextWorld() {
        val next = (worldIndex + 1) % LevelFactory.WORLD_COUNT
        synchronized(stateLock) {
            loadWorld(next, keepMode = GameMode.PLAYING)
            showBanner("${level.code} ${level.name.uppercase()}")
            emitHud(force = true)
        }
    }

    fun toggleSound() {
        val newVal = !sound.enabled
        sound.enabled = newVal
        prefs.setSoundEnabled(newVal)
        synchronized(stateLock) { emitHud(force = true) }
    }

    fun setMoveInput(x: Float, y: Float) {
        inputX = x.coerceIn(-1f, 1f)
        inputY = y.coerceIn(-1f, 1f)
    }

    fun setJumpHeld(held: Boolean) {
        if (held && !jumpHeld) {
            jumpPressedQueued = true
        }
        jumpHeld = held
    }

    fun triggerAction() {
        actionPressedQueued = true
    }

    fun triggerGroundPound() {
        poundPressedQueued = true
    }

    fun rotateCameraBy(deltaRad: Float) {
        cameraRecenterActive = false
        cameraYaw += deltaRad
    }

    fun adjustCameraPitch(deltaRad: Float) {
        cameraPitch = (cameraPitch + deltaRad).coerceIn(0.18f, 0.72f)
    }

    fun setCameraRotateButton(dir: Float) {
        if (dir != 0f) cameraRecenterActive = false
        camRotateInput = dir
    }

    fun recenterCamera() {
        // World camera sits behind the player at facingYaw + PI (so facing -Z -> cameraYaw = 0)
        val facingRad = Math.toRadians(player.facingYaw.toDouble()).toFloat()
        cameraRecenterTargetYaw = facingRad + Math.PI.toFloat()
        cameraRecenterActive = true
    }

    private fun clearInputs() {
        inputX = 0f
        inputY = 0f
        jumpHeld = false
        jumpPressedQueued = false
        actionPressedQueued = false
        poundPressedQueued = false
        camRotateInput = 0f
    }

    private fun loadWorld(index: Int, keepMode: GameMode) {
        worldIndex = index.coerceIn(0, LevelFactory.WORLD_COUNT - 1)
        level = LevelFactory.create(worldIndex)
        mode = keepMode
        clearInputs()
        powerUps.clear()
        fireballs.clear()
        particles.clear()
        shockwaves.clear()
        timeLeft = 300f
        cameraYaw = 0f
        cameraPitch = 0.36f
        cameraShake = 0f
        cameraRecenterActive = false
        comboCount = 0

        player.x = level.spawn.x
        player.y = level.spawn.y
        player.z = level.spawn.z
        player.spawnX = level.spawn.x
        player.spawnY = level.spawn.y
        player.spawnZ = level.spawn.z
        player.vx = 0f
        player.vy = 0f
        player.vz = 0f
        player.facingYaw = 180f // Facing -Z forward into the level
        player.grounded = false
        player.jumpCount = 0
        player.isGroundPounding = false
        player.poundHangTimer = 0f
        player.spinTimer = 0f
        player.spinCooldown = 0f
        player.fireCooldown = 0f
        player.invulnTimer = 0f
        player.hurtTimer = 0f
        player.victoryTimer = 0f
        player.powerForm = PowerForm.SUPER
        player.maxHealth = 3
        player.health = 3
        player.scaleXZ = 1f
        player.scaleY = 1f
        player.onPlatformId = -1
    }

    private fun showBanner(text: String, duration: Float = 1.8f) {
        bannerText = text
        bannerTimer = duration
        bannerSeq++
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.04f)
        synchronized(stateLock) {
            if (mode == GameMode.PAUSED) return

            worldTime += dt

            // Animate clouds gently in all active/background modes
            for (c in level.clouds) {
                c.x += c.speed * dt
                if (c.x > 52f) c.x = -52f
            }

            // Always rotate coins & update camera gently on Title/World Select
            for (coin in level.coins) {
                coin.phase += dt * 3.1f
            }

            if (mode == GameMode.TITLE || mode == GameMode.WORLD_SELECT) {
                cameraYaw = sin(worldTime * 0.25f) * 0.55f
                player.walkCycle = worldTime * 2.2f
                emitHudPeriodic(dt)
                return
            }

            if (mode == GameMode.VICTORY) {
                player.victoryTimer += dt
                player.facingYaw = (180f + sin(worldTime * 3.2f) * 28f)
                level.goal.flagProgress = (level.goal.flagProgress + dt * 0.9f).coerceAtMost(1f)
                updateParticles(dt)
                updateShockwaves(dt)
                emitHudPeriodic(dt)
                return
            }

            if (mode == GameMode.GAME_OVER) {
                updateParticles(dt)
                emitHudPeriodic(dt)
                return
            }

            // PLAYING
            if (camRotateInput != 0f) {
                cameraRecenterActive = false
                cameraYaw += camRotateInput * 2.1f * dt
            } else if (cameraRecenterActive) {
                var diff = (cameraRecenterTargetYaw - cameraYaw) % (Math.PI.toFloat() * 2f)
                if (diff > Math.PI.toFloat()) diff -= Math.PI.toFloat() * 2f
                if (diff < -Math.PI.toFloat()) diff += Math.PI.toFloat() * 2f
                if (abs(diff) < 0.02f) {
                    cameraYaw = cameraRecenterTargetYaw
                    cameraRecenterActive = false
                } else {
                    cameraYaw += diff * (dt * 9.5f).coerceAtMost(1f)
                }
            }
            if (cameraShake > 0f) cameraShake = (cameraShake - dt * 2.8f).coerceAtLeast(0f)
            if (bannerTimer > 0f) {
                bannerTimer -= dt
                if (bannerTimer <= 0f) bannerText = ""
            }

            timeLeft = (timeLeft - dt).coerceAtLeast(0f)
            if (timeLeft <= 0f) {
                damagePlayer(fatal = true)
                if (mode != GameMode.PLAYING) return
                timeLeft = 300f
            }

            updatePlatforms(dt)
            updateSprings(dt)
            updatePlayer(dt)
            updatePowerUps(dt)
            updateFireballs(dt)
            updateEnemies(dt)
            updateHazards(dt)
            updateBoss(dt)
            updateCollectibles(dt)
            updateCheckpoints()
            updateGoal()
            updateParticles(dt)
            updateShockwaves(dt)

            emitHudPeriodic(dt)
        }
    }

    private fun updatePlatforms(dt: Float) {
        for (p in level.platforms) {
            p.prevX = p.x
            p.prevY = p.y
            p.prevZ = p.z

            if (p.bumpOffset != 0f || p.bumpVel != 0f) {
                p.bumpOffset += p.bumpVel * dt
                p.bumpVel -= 38f * dt
                if (p.bumpOffset <= 0f) {
                    p.bumpOffset = 0f
                    p.bumpVel = 0f
                }
            }

            when (p.type) {
                PlatformType.MOVING -> {
                    val wave = sin(worldTime * p.moveSpeed + p.movePhase)
                    p.x = p.startX + p.moveAx * wave
                    p.y = p.startY + p.moveAy * wave
                    p.z = p.startZ + p.moveAz * wave
                }
                PlatformType.CRUMBLE -> {
                    if (!p.active) {
                        p.respawnTimer -= dt
                        if (p.respawnTimer <= 0f) {
                            p.active = true
                            p.crumbling = false
                            p.crumbleTimer = 0f
                            p.y = p.startY
                        }
                    } else if (p.crumbling) {
                        p.crumbleTimer += dt
                        if (p.crumbleTimer > 0.65f) {
                            p.active = false
                            p.respawnTimer = 3.2f
                            spawnBurst(p.x, p.y, p.z, 10, 0.85f, 0.72f, 0.45f)
                        }
                    }
                }
                else -> Unit
            }
        }
    }

    private fun updateSprings(dt: Float) {
        for (s in level.springs) {
            if (s.compressTimer > 0f) {
                s.compressTimer = (s.compressTimer - dt * 4.5f).coerceAtLeast(0f)
            }
        }
    }

    private fun updatePlayer(dt: Float) {
        if (player.invulnTimer > 0f) player.invulnTimer -= dt
        if (player.hurtTimer > 0f) player.hurtTimer -= dt
        if (player.spinCooldown > 0f) player.spinCooldown -= dt
        if (player.fireCooldown > 0f) player.fireCooldown -= dt

        // Squash & stretch elastic return
        player.scaleY += (1f - player.scaleY) * (dt * 12f).coerceAtMost(1f)
        player.scaleXZ += (1f - player.scaleXZ) * (dt * 12f).coerceAtMost(1f)

        // Carry player with moving platform
        if (player.grounded && player.onPlatformId >= 0) {
            val plat = level.platforms.firstOrNull { it.id == player.onPlatformId }
            if (plat != null && plat.active) {
                player.x += (plat.x - plat.prevX)
                player.y += (plat.y - plat.prevY)
                player.z += (plat.z - plat.prevZ)
                if (plat.type == PlatformType.CRUMBLE && !plat.crumbling) {
                    plat.crumbling = true
                    plat.crumbleTimer = 0f
                }
            }
        }

        // Handle queued inputs
        if (jumpPressedQueued) {
            jumpPressedQueued = false
            player.jumpBufferTimer = 0.14f
        } else if (player.jumpBufferTimer > 0f) {
            player.jumpBufferTimer -= dt
        }

        if (actionPressedQueued) {
            actionPressedQueued = false
            performAction()
        }

        if (poundPressedQueued) {
            poundPressedQueued = false
            if (!player.grounded && !player.isGroundPounding) {
                player.isGroundPounding = true
                player.poundHangTimer = 0.16f
                player.vx *= 0.2f
                player.vz *= 0.2f
                player.vy = 0f
                player.scaleY = 1.25f
                player.scaleXZ = 0.8f
                sound.playBlockBump()
            }
        }

        // Movement relative to camera yaw
        val sinY = sin(cameraYaw)
        val cosY = cos(cameraYaw)
        // Forward in world is (-sinY, -cosY); Right is (cosY, -sinY)
        val rawForward = -inputY
        val rawRight = inputX
        var wishX = rawRight * cosY - rawForward * sinY
        var wishZ = -rawRight * sinY - rawForward * cosY
        val wishMag = sqrt(wishX * wishX + wishZ * wishZ)
        if (wishMag > 1f) {
            wishX /= wishMag
            wishZ /= wishMag
        }

        val maxSpeed = if (player.spinTimer > 0f) 11.8f else 9.0f
        val accel = if (player.grounded) 48f else 28f
        val decel = if (player.grounded) 34f else 10f

        if (!player.isGroundPounding && player.hurtTimer <= 0f) {
            if (wishMag > 0.08f) {
                val tx = wishX * maxSpeed
                val tz = wishZ * maxSpeed
                player.vx += (tx - player.vx) * (accel * dt / maxSpeed).coerceAtMost(1f)
                player.vz += (tz - player.vz) * (accel * dt / maxSpeed).coerceAtMost(1f)
                val targetYaw = Math.toDegrees(atan2(wishX.toDouble(), wishZ.toDouble())).toFloat()
                player.facingYaw = lerpAngle(player.facingYaw, targetYaw, (dt * 14f).coerceAtMost(1f))
            } else {
                val drag = (decel * dt / maxSpeed).coerceAtMost(1f)
                player.vx *= (1f - drag)
                player.vz *= (1f - drag)
                if (abs(player.vx) < 0.05f) player.vx = 0f
                if (abs(player.vz) < 0.05f) player.vz = 0f
            }
        }

        // Coyote time
        if (player.grounded) {
            player.coyoteTimer = 0.14f
        } else {
            player.coyoteTimer = (player.coyoteTimer - dt).coerceAtLeast(0f)
        }

        // Execute jump (first jump with coyote/buffer, or double jump!)
        if (player.jumpBufferTimer > 0f) {
            if (player.coyoteTimer > 0f) {
                player.vy = 13.9f
                player.grounded = false
                player.coyoteTimer = 0f
                player.jumpBufferTimer = 0f
                player.jumpCount = 1
                player.isGroundPounding = false
                player.scaleY = 1.28f
                player.scaleXZ = 0.80f
                sound.playJump(false)
                onHaptic(HapticEvent.JUMP)
                spawnBurst(player.x, player.y, player.z, 6, 0.95f, 0.95f, 0.95f, 4f)
            } else if (player.jumpCount == 1 && !player.isGroundPounding) {
                player.vy = 12.6f
                player.jumpBufferTimer = 0f
                player.jumpCount = 2
                player.spinFlipAngle = 360f
                player.scaleY = 1.24f
                player.scaleXZ = 0.84f
                sound.playJump(true)
                onHaptic(HapticEvent.JUMP)
                spawnBurst(player.x, player.y + 0.3f, player.z, 8, 1f, 0.92f, 0.45f, 6f)
            }
        }

        // Spin & flip timers
        if (player.spinTimer > 0f) {
            player.spinTimer = (player.spinTimer - dt).coerceAtLeast(0f)
        }
        if (player.spinFlipAngle > 0f) {
            player.spinFlipAngle = (player.spinFlipAngle - dt * 980f).coerceAtLeast(0f)
        }

        // Gravity & Ground Pound
        if (player.isGroundPounding) {
            if (player.poundHangTimer > 0f) {
                player.poundHangTimer -= dt
                player.vy = 0f
            } else {
                player.vy = -24.5f
            }
        } else {
            val grav = if (!jumpHeld && player.vy > 0f) 46f else 31f
            player.vy = (player.vy - grav * dt).coerceAtLeast(-26f)
        }

        val playerR = 0.42f
        val playerH = if (player.powerForm == PowerForm.SMALL) 1.15f else 1.48f

        // Move X and resolve
        player.x += player.vx * dt
        resolveHorizontal(playerR, playerH)

        // Move Z and resolve
        player.z += player.vz * dt
        resolveHorizontal(playerR, playerH)

        // Move Y and resolve
        val prevBottom = player.y
        val wasGrounded = player.grounded
        player.grounded = false
        player.onPlatformId = -1
        player.y += player.vy * dt

        for (p in level.platforms) {
            if (!p.active) continue
            val minX = p.x - p.sx * 0.5f - playerR
            val maxX = p.x + p.sx * 0.5f + playerR
            val minZ = p.z - p.sz * 0.5f - playerR
            val maxZ = p.z + p.sz * 0.5f + playerR
            if (player.x > minX && player.x < maxX && player.z > minZ && player.z < maxZ) {
                val top = p.y + p.sy * 0.5f
                val bottom = p.y - p.sy * 0.5f
                // Landing on top
                if (player.vy <= 0f && prevBottom >= top - 0.35f && player.y <= top) {
                    player.y = top
                    if (!wasGrounded) {
                        if (player.isGroundPounding) {
                            player.isGroundPounding = false
                            cameraShake = 0.45f
                            shockwaves.add(
                                Shockwave(
                                    player.x,
                                    player.y + 0.08f,
                                    player.z,
                                    0.5f,
                                    4.5f,
                                    14f,
                                    floatArrayOf(1f, 0.85f, 0.3f),
                                    isHazard = false
                                )
                            )
                            spawnBurst(player.x, player.y, player.z, 12, 1f, 0.85f, 0.4f, 9f)
                            onHaptic(HapticEvent.STOMP)
                            sound.playBlockBump()
                            // Stomp check on nearby enemies
                            for (e in level.enemies) {
                                if (e.alive && abs(e.y - player.y) < 1.2f &&
                                    hypot(e.x - player.x, e.z - player.z) < 3.4f
                                ) {
                                    defeatEnemy(e, bounce = false)
                                }
                            }
                        } else if (player.vy < -6f) {
                            player.scaleY = 0.76f
                            player.scaleXZ = 1.22f
                        }
                    }
                    player.vy = 0f
                    player.grounded = true
                    player.jumpCount = 0
                    comboCount = 0
                    player.onPlatformId = p.id
                } else if (player.vy > 0f && prevBottom + playerH <= bottom + 0.32f && player.y + playerH >= bottom) {
                    // Head bump underside!
                    player.y = bottom - playerH
                    player.vy = -1.5f
                    onHeadBumpBlock(p)
                }
            }
        }

        // Check Spring Pads
        for (s in level.springs) {
            val dx = player.x - s.x
            val dz = player.z - s.z
            if (dx * dx + dz * dz < 1.2f * 1.2f && abs(player.y - s.y) < 1.0f && player.vy <= 2f) {
                player.y = s.y + 0.35f
                player.vy = s.launchVy
                player.grounded = false
                player.jumpCount = 1
                player.isGroundPounding = false
                player.scaleY = 1.38f
                player.scaleXZ = 0.74f
                s.compressTimer = 1.0f
                sound.playSpring()
                onHaptic(HapticEvent.SPRING)
                spawnBurst(s.x, s.y + 0.2f, s.z, 10, 1f, 0.9f, 0.2f, 8f)
            }
        }

        // Walk cycle animation
        val speedXZ = hypot(player.vx, player.vz)
        if (player.grounded && speedXZ > 0.4f) {
            player.walkCycle += dt * speedXZ * 1.65f
        } else if (!player.grounded) {
            player.walkCycle += dt * 4f
        }

        // Keep out of void/lava
        if (player.y < level.killY) {
            damagePlayer(fatal = true)
        }
    }

    private fun resolveHorizontal(playerR: Float, playerH: Float) {
        for (p in level.platforms) {
            if (!p.active) continue
            val top = p.y + p.sy * 0.5f
            val bottom = p.y - p.sy * 0.5f
            if (player.y + playerH <= bottom + 0.12f || player.y >= top - 0.16f) continue

            val minX = p.x - p.sx * 0.5f - playerR
            val maxX = p.x + p.sx * 0.5f + playerR
            val minZ = p.z - p.sz * 0.5f - playerR
            val maxZ = p.z + p.sz * 0.5f + playerR
            if (player.x > minX && player.x < maxX && player.z > minZ && player.z < maxZ) {
                val pushLeft = player.x - minX
                val pushRight = maxX - player.x
                val pushBack = player.z - minZ
                val pushFront = maxZ - player.z
                val minPush = minOf(pushLeft, pushRight, pushBack, pushFront)
                when (minPush) {
                    pushLeft -> { player.x = minX; player.vx = minOf(0f, player.vx) }
                    pushRight -> { player.x = maxX; player.vx = maxOf(0f, player.vx) }
                    pushBack -> { player.z = minZ; player.vz = minOf(0f, player.vz) }
                    else -> { player.z = maxZ; player.vz = maxOf(0f, player.vz) }
                }
            }
        }
    }

    private fun onHeadBumpBlock(p: Platform) {
        if (p.type == PlatformType.QUESTION_COIN || p.type == PlatformType.QUESTION_MUSHROOM || p.type == PlatformType.QUESTION_FIRE) {
            p.bumpVel = 5.5f
            p.bumpOffset = 0.05f
            sound.playBlockBump()
            if (!p.hit) {
                p.hit = true
                when (p.type) {
                    PlatformType.QUESTION_COIN -> {
                        coinsCollected++
                        score += 100
                        sound.playCoin()
                        onHaptic(HapticEvent.COIN)
                        spawnBurst(p.x, p.y + 1.0f, p.z, 10, 1f, 0.85f, 0.1f, 10f)
                        showBanner("+100", 0.7f)
                    }
                    PlatformType.QUESTION_MUSHROOM -> {
                        sound.playPowerUp()
                        powerUps.add(
                            PowerUp(
                                id = nextPowerUpId++,
                                type = PowerUpType.MUSHROOM,
                                x = p.x,
                                y = p.y + p.sy * 0.5f + 0.4f,
                                z = p.z,
                                vx = 2.6f,
                                vy = 3.5f
                            )
                        )
                    }
                    PlatformType.QUESTION_FIRE -> {
                        sound.playPowerUp()
                        powerUps.add(
                            PowerUp(
                                id = nextPowerUpId++,
                                type = PowerUpType.FIRE_FLOWER,
                                x = p.x,
                                y = p.y + p.sy * 0.5f + 0.45f,
                                z = p.z
                            )
                        )
                    }
                }
            }
        } else if (p.type == PlatformType.BRICK) {
            p.bumpVel = 5.0f
            p.bumpOffset = 0.04f
            sound.playBlockBump()
            spawnBurst(p.x, p.y + 0.4f, p.z, 6, 0.85f, 0.42f, 0.2f, 12f)
        }
    }

    private fun performAction() {
        if (player.powerForm == PowerForm.FIRE && player.fireCooldown <= 0f) {
            // Throw bouncing 3D Fireball!
            val rad = Math.toRadians(player.facingYaw.toDouble())
            val dirX = sin(rad).toFloat()
            val dirZ = cos(rad).toFloat()
            fireballs.add(
                Fireball(
                    x = player.x + dirX * 0.65f,
                    y = player.y + 0.9f,
                    z = player.z + dirZ * 0.65f,
                    vx = dirX * 14.5f,
                    vy = 2.4f,
                    vz = dirZ * 14.5f,
                    fromPlayer = true
                )
            )
            player.fireCooldown = 0.32f
            sound.playFireball()
            onHaptic(HapticEvent.JUMP)
            spawnBurst(player.x + dirX * 0.7f, player.y + 0.9f, player.z + dirZ * 0.7f, 5, 1f, 0.55f, 0.1f, 4f)
        } else if (player.spinCooldown <= 0f) {
            // Classic Spin-Dash attack!
            player.spinTimer = 0.36f
            player.spinCooldown = 0.52f
            player.spinFlipAngle = 360f
            val rad = Math.toRadians(player.facingYaw.toDouble())
            player.vx += sin(rad).toFloat() * 5.2f
            player.vz += cos(rad).toFloat() * 5.2f
            sound.playJump(true)
            onHaptic(HapticEvent.JUMP)
            spawnBurst(player.x, player.y + 0.7f, player.z, 10, 1f, 0.95f, 0.5f, 2f)
        }
    }

    private fun updatePowerUps(dt: Float) {
        val iter = powerUps.iterator()
        while (iter.hasNext()) {
            val pu = iter.next()
            if (!pu.active) {
                iter.remove()
                continue
            }
            if (pu.emergeTimer > 0f) {
                pu.emergeTimer -= dt
                pu.y += dt * 1.4f
                continue
            }
            if (pu.type == PowerUpType.MUSHROOM) {
                pu.vy -= 24f * dt
                pu.x += pu.vx * dt
                pu.y += pu.vy * dt
                pu.z += pu.vz * dt
                // Keep mushroom resting on platforms
                for (p in level.platforms) {
                    if (!p.active) continue
                    val top = p.y + p.sy * 0.5f
                    if (pu.x > p.x - p.sx * 0.5f && pu.x < p.x + p.sx * 0.5f &&
                        pu.z > p.z - p.sz * 0.5f && pu.z < p.z + p.sz * 0.5f &&
                        pu.vy <= 0f && pu.y <= top + 0.35f && pu.y >= top - 0.8f
                    ) {
                        pu.y = top + 0.35f
                        pu.vy = 0f
                    }
                }
                if (pu.y < level.killY - 2f) {
                    pu.active = false
                    iter.remove()
                    continue
                }
            }
            // Pickup check
            val dist = hypot(pu.x - player.x, pu.z - player.z)
            if (dist < 1.15f && abs(pu.y - (player.y + 0.7f)) < 1.25f) {
                pu.active = false
                score += 500
                sound.playPowerUp()
                onHaptic(HapticEvent.POWER_UP)
                if (pu.type == PowerUpType.FIRE_FLOWER) {
                    player.powerForm = PowerForm.FIRE
                    player.health = player.maxHealth
                    showBanner("FIRE FORM!")
                    spawnBurst(pu.x, pu.y, pu.z, 16, 1f, 0.45f, 0.1f, 8f)
                } else {
                    if (player.powerForm == PowerForm.SMALL) player.powerForm = PowerForm.SUPER
                    player.health = (player.health + 1).coerceAtMost(player.maxHealth)
                    showBanner("POWER UP!")
                    spawnBurst(pu.x, pu.y, pu.z, 14, 1f, 0.25f, 0.25f, 8f)
                }
                iter.remove()
            }
        }
    }

    private fun updateFireballs(dt: Float) {
        val iter = fireballs.iterator()
        while (iter.hasNext()) {
            val fb = iter.next()
            fb.life -= dt
            if (!fb.active || fb.life <= 0f) {
                iter.remove()
                continue
            }
            fb.vy -= (if (fb.fromPlayer) 26f else 6f) * dt
            fb.x += fb.vx * dt
            fb.y += fb.vy * dt
            fb.z += fb.vz * dt
            if (fb.y < level.killY - 2f) {
                fb.active = false
                iter.remove()
                continue
            }

            // Bounce on platforms
            for (p in level.platforms) {
                if (!p.active) continue
                val top = p.y + p.sy * 0.5f
                if (fb.x > p.x - p.sx * 0.5f && fb.x < p.x + p.sx * 0.5f &&
                    fb.z > p.z - p.sz * 0.5f && fb.z < p.z + p.sz * 0.5f &&
                    fb.vy < 0f && fb.y <= top + 0.28f && fb.y >= top - 0.6f
                ) {
                    fb.y = top + 0.28f
                    if (fb.fromPlayer && fb.bouncesLeft > 0) {
                        fb.vy = 7.8f
                        fb.bouncesLeft--
                    } else {
                        fb.active = false
                    }
                }
            }

            if (fb.fromPlayer) {
                // Hit enemies
                for (e in level.enemies) {
                    if (e.alive && hypot(e.x - fb.x, e.z - fb.z) < e.radius + 0.55f &&
                        abs(e.y + 0.4f - fb.y) < 1.0f
                    ) {
                        fb.active = false
                        defeatEnemy(e, bounce = false)
                        break
                    }
                }
                // Hit boss (even damages boss during stunned or lightly staggers during patrol!)
                val b = level.boss
                if (fb.active && b != null && b.active && !b.defeated) {
                    if (hypot(b.x - fb.x, b.z - fb.z) < 1.4f * b.scale * 0.55f &&
                        abs(b.y + 1.1f - fb.y) < 2.2f
                    ) {
                        fb.active = false
                        spawnBurst(fb.x, fb.y, fb.z, 10, 1f, 0.5f, 0.1f, 6f)
                        if (b.phase == BossPhase.STUNNED || b.phase == BossPhase.PATROL) {
                            damageBoss(b)
                        } else {
                            sound.playBlockBump()
                        }
                    }
                }
            } else {
                // Boss fireball vs player
                if (hypot(player.x - fb.x, player.z - fb.z) < 0.78f &&
                    abs(player.y + 0.75f - fb.y) < 1.05f
                ) {
                    fb.active = false
                    damagePlayer(fatal = false)
                }
            }

            if (!fb.active) iter.remove()
        }
    }

    private fun updateEnemies(dt: Float) {
        for (e in level.enemies) {
            if (!e.alive) {
                if (e.squashTimer > 0f) e.squashTimer -= dt
                continue
            }
            e.animPhase += dt * 5.2f

            when (e.type) {
                EnemyType.PIRANHA -> {
                    val bob = sin(worldTime * e.speed + e.id) * 0.5f + 0.5f
                    e.y = e.startY - 1.1f + bob * e.patrolRange
                }
                EnemyType.WING_SHROOM -> {
                    val wave = sin(worldTime * 1.15f + e.id)
                    e.x = e.startX + wave * e.patrolRange
                    e.y = e.startY + sin(worldTime * 2.8f + e.id) * 0.9f
                    e.facingYaw = if (cos(worldTime * 1.15f + e.id) > 0f) 90f else -90f
                }
                EnemyType.SHELLBACK -> {
                    if (e.shellMode && e.shellSliding) {
                        e.x += e.vx * dt
                        e.z += e.vz * dt
                        if (abs(e.x - e.startX) > e.patrolRange + 3.5f) {
                            e.vx = -e.vx
                        }
                        // Sliding shell knocks out other enemies on the same height band!
                        for (other in level.enemies) {
                            if (other.id != e.id && other.alive &&
                                abs(other.y - e.y) < 1.2f &&
                                hypot(other.x - e.x, other.z - e.z) < 1.0f
                            ) {
                                defeatEnemy(other, bounce = false)
                            }
                        }
                    } else if (!e.shellMode) {
                        val s = sin(worldTime * (e.speed / e.patrolRange.coerceAtLeast(1f)) + e.id)
                        val dir = cos(worldTime * (e.speed / e.patrolRange.coerceAtLeast(1f)) + e.id)
                        if (e.patrolAxisZ) {
                            e.z = e.startZ + s * e.patrolRange
                            e.facingYaw = if (dir > 0f) 0f else 180f
                        } else {
                            e.x = e.startX + s * e.patrolRange
                            e.facingYaw = if (dir > 0f) 90f else -90f
                        }
                    }
                }
                EnemyType.GLOOMSHROOM -> {
                    val omega = e.speed / e.patrolRange.coerceAtLeast(1f)
                    val s = sin(worldTime * omega + e.id)
                    val dir = cos(worldTime * omega + e.id)
                    e.x = e.startX + s * e.patrolRange
                    e.facingYaw = if (dir > 0f) 90f else -90f
                }
            }

            // Player collision with enemy
            val distXZ = hypot(player.x - e.x, player.z - e.z)
            if (distXZ < e.radius + 0.48f &&
                player.y < e.y + e.height &&
                player.y + 1.4f > e.y - 0.1f
            ) {
                val playerFalling = player.vy < -1.0f && player.y > e.y + 0.25f
                if (player.spinTimer > 0f) {
                    defeatEnemy(e, bounce = false)
                } else if (playerFalling && e.type != EnemyType.PIRANHA) {
                    if (e.type == EnemyType.SHELLBACK && !e.shellMode) {
                        e.shellMode = true
                        e.shellSliding = false
                        player.vy = 11.2f
                        player.jumpCount = 1
                        score += 150
                        sound.playStomp()
                        onHaptic(HapticEvent.STOMP)
                        spawnBurst(e.x, e.y + 0.3f, e.z, 8, 0.3f, 0.95f, 0.3f, 6f)
                    } else if (e.shellMode && !e.shellSliding) {
                        e.shellSliding = true
                        val dir = if (player.x < e.x) 1f else -1f
                        e.vx = dir * 10.5f
                        player.vy = 10.5f
                        sound.playStomp()
                        onHaptic(HapticEvent.STOMP)
                    } else {
                        defeatEnemy(e, bounce = true)
                    }
                } else if (e.shellMode && !e.shellSliding) {
                    // Kick stationary shell!
                    e.shellSliding = true
                    val dir = if (player.x < e.x) 1f else -1f
                    e.vx = dir * 10.5f
                    score += 200
                    sound.playStomp()
                    onHaptic(HapticEvent.STOMP)
                } else {
                    damagePlayer(fatal = false)
                }
            }
        }
    }

    private fun defeatEnemy(e: Enemy, bounce: Boolean) {
        e.alive = false
        e.squashTimer = 0.45f
        comboCount++
        val pts = 200 * comboCount.coerceAtMost(4)
        score += pts
        if (bounce) {
            player.vy = if (jumpHeld) 13.4f else 10.8f
            player.jumpCount = 1
            player.isGroundPounding = false
        }
        sound.playStomp()
        onHaptic(HapticEvent.STOMP)
        spawnBurst(e.x, e.y + 0.4f, e.z, 12, 0.95f, 0.72f, 0.25f, 10f)
        if (comboCount >= 2) showBanner("COMBO x$comboCount!", 0.9f)
    }

    private fun updateHazards(dt: Float) {
        for (h in level.hazards) {
            h.angle += h.speed * dt
            if (h.type == HazardType.FIRE_BAR) {
                for (i in 1..h.count) {
                    val dist = (i.toFloat() / h.count) * h.radius
                    val fx = h.pivotX + cos(h.angle) * dist
                    val fz = h.pivotZ + sin(h.angle) * dist
                    val dPlayer = hypot(player.x - fx, player.z - fz)
                    if (dPlayer < 0.75f && abs(player.y + 0.6f - h.pivotY) < 0.9f) {
                        damagePlayer(fatal = false)
                    }
                }
            }
        }
    }

    private fun updateBoss(dt: Float) {
        val b = level.boss ?: return
        if (b.defeated) {
            b.defeatedTimer += dt
            return
        }

        b.animTime += dt
        if (b.flashTimer > 0f) b.flashTimer -= dt

        val dxToPlayer = player.x - b.x
        val dzToPlayer = player.z - b.z
        val distToPlayer = hypot(dxToPlayer, dzToPlayer)
        val distPlayerFromArena = hypot(player.x - b.arenaCenterX, player.z - b.arenaCenterZ)

        // Activate boss as soon as player enters the arena courtyard
        if (!b.active && distPlayerFromArena < b.arenaRadius + 3.2f) {
            b.active = true
            b.phase = BossPhase.PATROL
            b.phaseTimer = 2.6f
            sound.playBossRoar()
            showBanner("${b.name}!", 2.0f)
            cameraShake = 0.5f
        }
        if (!b.active) return

        val desiredYaw = Math.toDegrees(atan2(dxToPlayer.toDouble(), dzToPlayer.toDouble())).toFloat()
        if (b.phase != BossPhase.STUNNED && b.phase != BossPhase.HURT) {
            b.facingYaw = lerpAngle(b.facingYaw, desiredYaw, (dt * 4.5f).coerceAtMost(1f))
        }

        val speedMult = if (b.rageMode) 1.42f else 1.0f

        when (b.phase) {
            BossPhase.DORMANT -> Unit
            BossPhase.PATROL -> {
                b.phaseTimer -= dt
                val moveSpeed = 3.2f * speedMult
                if (distToPlayer > 0.6f) {
                    b.x += (dxToPlayer / distToPlayer) * moveSpeed * dt
                    b.z += (dzToPlayer / distToPlayer) * moveSpeed * dt
                }
                clampBossToArena(b)
                if (b.phaseTimer <= 0f) {
                    b.attackCount++
                    if (b.kind == BossKind.KING_SHELL && b.attackCount % 2 == 0) {
                        b.phase = BossPhase.BREATH_FIRE
                        b.phaseTimer = 1.6f
                        sound.playBossRoar()
                    } else {
                        b.phase = BossPhase.TELEGRAPH_JUMP
                        b.phaseTimer = 0.72f
                        b.slamTargetX = player.x.coerceIn(b.arenaCenterX - b.arenaRadius + 1.5f, b.arenaCenterX + b.arenaRadius - 1.5f)
                        b.slamTargetZ = player.z.coerceIn(b.arenaCenterZ - b.arenaRadius + 1.5f, b.arenaCenterZ + b.arenaRadius - 1.5f)
                    }
                }
            }
            BossPhase.TELEGRAPH_JUMP -> {
                b.phaseTimer -= dt
                if (b.phaseTimer <= 0f) {
                    b.phase = BossPhase.LEAPING
                    b.vy = 16.5f
                    b.vx = (b.slamTargetX - b.x) * 1.1f
                    b.vz = (b.slamTargetZ - b.z) * 1.1f
                    sound.playSpring()
                }
            }
            BossPhase.LEAPING -> {
                b.vy -= 28f * dt
                b.x += b.vx * dt
                b.y += b.vy * dt
                b.z += b.vz * dt
                clampBossToArena(b)
                if (b.y <= b.groundY) {
                    b.y = b.groundY
                    b.vy = 0f
                    b.vx = 0f
                    b.vz = 0f
                    cameraShake = 0.7f
                    sound.playBossRoar()
                    shockwaves.add(
                        Shockwave(
                            x = b.x,
                            y = b.groundY + 0.14f,
                            z = b.z,
                            radius = 1.2f,
                            maxRadius = b.arenaRadius * 1.6f,
                            speed = 9.0f * speedMult,
                            color = if (b.rageMode) floatArrayOf(1f, 0.15f, 0.15f) else floatArrayOf(1f, 0.45f, 0.08f),
                            isHazard = true
                        )
                    )
                    spawnBurst(b.x, b.groundY + 0.2f, b.z, 18, 1f, 0.55f, 0.15f, 12f)
                    // Boss gets briefly STUNNED & vulnerable after big slam!
                    b.phase = BossPhase.STUNNED
                    b.phaseTimer = if (b.rageMode) 2.9f else 3.6f
                    showBanner("STOMP NOW!", 1.2f)
                }
            }
            BossPhase.BREATH_FIRE -> {
                val prev = b.phaseTimer
                b.phaseTimer -= dt
                val fireInterval = if (b.rageMode) 0.45f else 0.7f
                if ((prev / fireInterval).toInt() != (b.phaseTimer / fireInterval).toInt()) {
                    val spread = if (b.rageMode) RAGE_FIRE_SPREAD else NORMAL_FIRE_SPREAD
                    val baseAngle = atan2(dxToPlayer, dzToPlayer)
                    for (offset in spread) {
                        val a = baseAngle + offset
                        fireballs.add(
                            Fireball(
                                x = b.x + sin(a) * 1.8f,
                                y = b.y + 1.35f,
                                z = b.z + cos(a) * 1.8f,
                                vx = sin(a) * 9.5f,
                                vy = 0.8f,
                                vz = cos(a) * 9.5f,
                                fromPlayer = false,
                                life = 2.8f
                            )
                        )
                    }
                    sound.playFireball()
                }
                if (b.phaseTimer <= 0f) {
                    b.phase = BossPhase.STUNNED
                    b.phaseTimer = 3.0f
                    showBanner("ATTACK!", 1.1f)
                }
            }
            BossPhase.STUNNED -> {
                b.phaseTimer -= dt
                if (b.phaseTimer <= 0f) {
                    b.phase = BossPhase.PATROL
                    b.phaseTimer = if (b.rageMode) 2.1f else 2.7f
                }
            }
            BossPhase.HURT -> {
                b.phaseTimer -= dt
                if (b.phaseTimer <= 0f) {
                    if (b.hp <= b.maxHp / 2 && !b.rageMode) {
                        b.rageMode = true
                        showBanner("ENRAGED!", 1.5f)
                        sound.playBossRoar()
                    }
                    b.phase = BossPhase.PATROL
                    b.phaseTimer = 2.0f
                }
            }
            BossPhase.DEFEATED -> Unit
        }

        // Player vs Boss collision
        val bossHitR = 0.92f * b.scale * 0.72f
        val bossTopY = b.y + 1.35f * b.scale * 0.72f
        if (distToPlayer < bossHitR + 0.45f && player.y < bossTopY + 0.6f && player.y + 1.2f > b.y) {
            val isStomp = player.vy < -0.5f && player.y > b.y + bossTopY * 0.42f - b.y * 0.42f
            if ((isStomp || player.spinTimer > 0f) && b.phase != BossPhase.HURT && b.phase != BossPhase.LEAPING) {
                player.vy = 15.2f
                player.jumpCount = 1
                player.isGroundPounding = false
                damageBoss(b)
            } else if (b.phase != BossPhase.STUNNED && b.phase != BossPhase.HURT) {
                damagePlayer(fatal = false)
            }
        }
    }

    private fun damageBoss(b: BossState) {
        b.hp = (b.hp - 1).coerceAtLeast(0)
        b.flashTimer = 0.55f
        cameraShake = 0.65f
        score += 500
        sound.playBossHit()
        onHaptic(HapticEvent.BOSS_HIT)
        spawnBurst(b.x, b.y + 1.5f, b.z, 22, 1f, 0.9f, 0.2f, 14f)

        if (b.hp <= 0) {
            b.defeated = true
            b.phase = BossPhase.DEFEATED
            b.active = false
            score += 2000
            level.goal.lockedByBoss = false
            // Reveal the Grand Star!
            for (s in level.stars) {
                if (s.isGrandStar) s.visible = true
            }
            shockwaves.add(
                Shockwave(
                    b.x,
                    b.groundY + 0.2f,
                    b.z,
                    0.8f,
                    14f,
                    12f,
                    floatArrayOf(1f, 0.88f, 0.2f),
                    isHazard = false
                )
            )
            spawnBurst(b.x, b.y + 1.6f, b.z, 40, 1f, 0.85f, 0.1f, 16f)
            sound.playVictory()
            showBanner("${b.name} DEFEATED!", 2.8f)
        } else {
            b.phase = BossPhase.HURT
            b.phaseTimer = 0.95f
            showBanner("HIT! ${b.hp} HP LEFT", 1.2f)
        }
    }

    private fun clampBossToArena(b: BossState) {
        val dx = b.x - b.arenaCenterX
        val dz = b.z - b.arenaCenterZ
        val d = hypot(dx, dz)
        val maxR = b.arenaRadius - 1.2f
        if (d > maxR && d > 0.001f) {
            b.x = b.arenaCenterX + (dx / d) * maxR
            b.z = b.arenaCenterZ + (dz / d) * maxR
        }
    }

    private fun updateShockwaves(dt: Float) {
        val iter = shockwaves.iterator()
        while (iter.hasNext()) {
            val sw = iter.next()
            sw.radius += sw.speed * dt
            if (sw.radius >= sw.maxRadius) {
                iter.remove()
                continue
            }
            if (mode == GameMode.PLAYING && sw.isHazard) {
                val dist = hypot(player.x - sw.x, player.z - sw.z)
                if (abs(dist - sw.radius) < 0.55f && abs(player.y - sw.y) < 0.68f) {
                    damagePlayer(fatal = false)
                }
            }
        }
    }

    private fun updateCollectibles(dt: Float) {
        for (c in level.coins) {
            if (c.collected) continue
            val d = hypot(c.x - player.x, c.z - player.z)
            if (d < 1.1f && abs(c.y - (player.y + 0.75f)) < 1.25f) {
                c.collected = true
                coinsCollected++
                score += 50
                sound.playCoin()
                onHaptic(HapticEvent.COIN)
                spawnBurst(c.x, c.y, c.z, 6, 1f, 0.88f, 0.15f, 7f)
            }
        }

        for (s in level.stars) {
            if (s.collected || !s.visible) continue
            val d = hypot(s.x - player.x, s.z - player.z)
            if (d < 1.35f && abs(s.y - (player.y + 0.8f)) < 1.5f) {
                s.collected = true
                score += if (s.isGrandStar) 1500 else 600
                sound.playStar()
                onHaptic(HapticEvent.VICTORY)
                spawnBurst(s.x, s.y, s.z, 24, 1f, 0.92f, 0.15f, 11f)
                showBanner(if (s.isGrandStar) "GRAND STAR!" else "POWER STAR!", 1.8f)
                if (s.isGrandStar && level.isBossLevel) {
                    triggerVictory()
                }
            }
        }
    }

    private fun updateCheckpoints() {
        for (cp in level.checkpoints) {
            if (!cp.activated && hypot(player.x - cp.x, player.z - cp.z) < 2.2f &&
                abs(player.y - cp.y) < 2.4f
            ) {
                cp.activated = true
                player.spawnX = cp.x
                player.spawnY = cp.y + 0.8f
                player.spawnZ = cp.z
                player.health = player.maxHealth
                sound.playCheckpoint()
                onHaptic(HapticEvent.POWER_UP)
                spawnBurst(cp.x, cp.y + 1.5f, cp.z, 18, 0.2f, 1f, 0.45f, 9f)
                showBanner("CHECKPOINT!", 1.5f)
            }
        }
    }

    private fun updateGoal() {
        val g = level.goal
        if (g.lockedByBoss) return
        val d = hypot(player.x - g.x, player.z - g.z)
        if (d < 2.1f && abs(player.y - g.y) < 5.5f) {
            triggerVictory()
        }
    }

    private fun triggerVictory() {
        if (mode == GameMode.VICTORY) return
        clearInputs()
        mode = GameMode.VICTORY
        val timeBonus = timeLeft.toInt() * 5
        score += timeBonus
        val starsEarned = level.stars.count { it.collected }.coerceAtLeast(1)
        val saved = prefs.recordRun(worldIndex, score, coinsCollected, starsEarned)
        highScore = saved.highScore
        starsByWorld = saved.starsByWorld
        sound.playVictory()
        onHaptic(HapticEvent.VICTORY)
        spawnBurst(player.x, player.y + 2.0f, player.z, 36, 1f, 0.9f, 0.2f, 11f)
        emitHud(force = true)
    }

    private fun damagePlayer(fatal: Boolean) {
        if (!fatal && player.invulnTimer > 0f) return
        onHaptic(HapticEvent.HURT)
        sound.playHurt()
        cameraShake = 0.5f

        if (!fatal) {
            player.health--
            if (player.health > 0) {
                player.invulnTimer = 1.65f
                player.hurtTimer = 0.25f
                player.grounded = false
                player.onPlatformId = -1
                player.vy = 8.2f
                val rad = Math.toRadians(player.facingYaw.toDouble())
                player.vx = -sin(rad).toFloat() * 4.5f
                player.vz = -cos(rad).toFloat() * 4.5f
                if (player.powerForm == PowerForm.FIRE) player.powerForm = PowerForm.SUPER
                spawnBurst(player.x, player.y + 0.8f, player.z, 10, 1f, 0.3f, 0.2f, 9f)
                return
            }
        }

        // Lost a life!
        player.lives--
        if (player.lives <= 0) {
            clearInputs()
            mode = GameMode.GAME_OVER
            sound.playGameOver()
            val saved = prefs.recordRun(worldIndex, score, coinsCollected, level.stars.count { it.collected })
            highScore = saved.highScore
            starsByWorld = saved.starsByWorld
            emitHud(force = true)
        } else {
            // Respawn at checkpoint with refreshed HP
            clearInputs()
            player.x = player.spawnX
            player.y = player.spawnY + 1.0f
            player.z = player.spawnZ
            player.vx = 0f
            player.vy = 0f
            player.vz = 0f
            player.grounded = false
            player.onPlatformId = -1
            player.health = player.maxHealth
            player.invulnTimer = 2.0f
            player.isGroundPounding = false
            showBanner("${player.lives} LIVES LEFT", 1.3f)
        }
    }

    private fun updateParticles(dt: Float) {
        val iter = particles.iterator()
        while (iter.hasNext()) {
            val pt = iter.next()
            pt.life -= dt
            if (pt.life <= 0f) {
                iter.remove()
                continue
            }
            pt.vy -= pt.gravity * dt
            pt.x += pt.vx * dt
            pt.y += pt.vy * dt
            pt.z += pt.vz * dt
        }
    }

    private fun spawnBurst(x: Float, y: Float, z: Float, count: Int, r: Float, g: Float, b: Float, speed: Float = 8f) {
        if (particles.size > 72) return
        val capped = count.coerceAtMost(12)
        for (i in 0 until capped) {
            val angle = (i.toFloat() / capped) * (Math.PI * 2.0).toFloat() + (worldTime * 3.1f)
            val spd = speed * (0.45f + (i % 3) * 0.28f)
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    z = z,
                    vx = cos(angle) * spd,
                    vy = spd * (0.55f + (i % 4) * 0.2f),
                    vz = sin(angle) * spd,
                    size = 0.22f + (i % 3) * 0.08f,
                    life = 0.45f + (i % 3) * 0.12f,
                    maxLife = 0.7f,
                    r = r,
                    g = g,
                    b = b
                )
            )
        }
    }

    private fun emitHudPeriodic(dt: Float) {
        hudEmitAccum += dt
        if (hudEmitAccum >= 0.12f) {
            hudEmitAccum = 0f
            emitHud(force = false)
        }
    }

    private fun emitHud(force: Boolean) {
        val b = level.boss
        val next = HudSnapshot(
            mode = mode,
            worldIndex = worldIndex,
            worldCode = level.code,
            worldName = level.name,
            score = score,
            coins = coinsCollected,
            starsCollected = level.stars.count { it.collected },
            starsTotal = level.stars.size,
            health = player.health,
            maxHealth = player.maxHealth,
            lives = player.lives,
            timeLeft = timeLeft.toInt(),
            powerForm = player.powerForm,
            bossActive = b?.active == true && !b.defeated,
            bossName = b?.name.orEmpty(),
            bossHp = b?.hp ?: 0,
            bossMaxHp = b?.maxHp ?: 0,
            bossStunned = b?.phase == BossPhase.STUNNED,
            bossRage = b?.rageMode == true,
            bossDefeated = b?.defeated == true,
            bannerText = bannerText,
            bannerSeq = bannerSeq,
            soundEnabled = sound.enabled,
            highScore = highScore,
            starsByWorld = starsByWorld,
            canShootFire = player.powerForm == PowerForm.FIRE
        )
        if (force || next != _hud.value) {
            _hud.value = next
        }
    }

    private fun lerpAngle(current: Float, target: Float, factor: Float): Float {
        var diff = (target - current) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return current + diff * factor
    }

    companion object {
        private val RAGE_FIRE_SPREAD = floatArrayOf(-0.28f, 0f, 0.28f)
        private val NORMAL_FIRE_SPREAD = floatArrayOf(-0.18f, 0.18f)
    }
}
