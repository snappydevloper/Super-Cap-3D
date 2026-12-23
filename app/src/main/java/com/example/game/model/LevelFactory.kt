package com.example.game.model

import kotlin.math.cos
import kotlin.math.sin

object LevelFactory {
    const val WORLD_COUNT = 3

    fun create(worldIndex: Int): LevelData = when (worldIndex) {
        0 -> buildSunnyMeadow()
        1 -> buildSkyCitadel()
        else -> buildEmberKeep()
    }

    fun metadataList(): List<Triple<String, String, String>> = listOf(
        Triple("1-1", "Sunny Meadow", "Pipes, bricks & Giant Shroom"),
        Triple("1-2", "Sky Citadel", "Springs, fire bars & Sky Captain"),
        Triple("1-3", "Ember Keep", "Boss Fight: King Shell")
    )

    private fun buildSunnyMeadow(): LevelData {
        var pid = 1
        var eid = 1
        var cid = 1
        var sid = 1
        var hid = 1
        var spid = 1
        val platforms = mutableListOf<Platform>()
        val enemies = mutableListOf<Enemy>()
        val coins = mutableListOf<Coin>()
        val stars = mutableListOf<StarCollectible>()
        val hazards = mutableListOf<Hazard>()
        val springs = mutableListOf<SpringPad>()
        val checkpoints = mutableListOf<Checkpoint>()
        val decor = mutableListOf<Vec3>()

        fun plat(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, type: PlatformType) {
            platforms.add(Platform(pid++, x, y, z, sx, sy, sz, type))
        }

        fun moving(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, ax: Float, ay: Float, az: Float, speed: Float, phase: Float = 0f) {
            platforms.add(Platform(pid++, x, y, z, sx, sy, sz, PlatformType.MOVING, moveAx = ax, moveAy = ay, moveAz = az, moveSpeed = speed, movePhase = phase))
        }

        fun coinLine(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, count: Int) {
            for (i in 0 until count) {
                val t = if (count <= 1) 0f else i.toFloat() / (count - 1)
                coins.add(Coin(cid++, x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, z0 + (z1 - z0) * t, phase = i * 0.5f))
            }
        }

        fun coinArc(cx: Float, baseY: Float, cz: Float, spanZ: Float, height: Float, count: Int) {
            for (i in 0 until count) {
                val t = if (count <= 1) 0.5f else i.toFloat() / (count - 1)
                val z = cz - spanZ * 0.5f + spanZ * t
                val y = baseY + sin(t * Math.PI).toFloat() * height
                coins.add(Coin(cid++, cx, y, z, phase = i * 0.4f))
            }
        }

        // Opening Meadow
        plat(0f, -1.5f, 0f, 12f, 3f, 18f, PlatformType.GROUND)
        // Classic brick & ? block row overhead
        plat(-2.4f, 3.2f, -4.5f, 1.35f, 1.35f, 1.35f, PlatformType.BRICK)
        plat(-1.0f, 3.2f, -4.5f, 1.35f, 1.35f, 1.35f, PlatformType.QUESTION_COIN)
        plat(0.4f, 3.2f, -4.5f, 1.35f, 1.35f, 1.35f, PlatformType.QUESTION_MUSHROOM)
        plat(1.8f, 3.2f, -4.5f, 1.35f, 1.35f, 1.35f, PlatformType.BRICK)
        coinLine(-2.2f, 1.0f, -1.5f, 2.2f, 1.0f, -1.5f, 4)

        // First patrolling Gloomshroom
        enemies.add(Enemy(eid++, EnemyType.GLOOMSHROOM, 0f, 0.5f, -5.5f, patrolRange = 3.2f, speed = 2.0f))

        // Scenic side hills / decor
        decor.add(Vec3(-11f, 0f, -14f))
        decor.add(Vec3(12f, 0f, -20f))
        decor.add(Vec3(-14f, 0f, -42f))
        decor.add(Vec3(13f, 0f, -64f))
        decor.add(Vec3(-12f, 0f, -86f))

        // Pipe Valley (progressing along -Z)
        plat(0f, -1.5f, -20f, 11f, 3f, 15f, PlatformType.GROUND)
        coinArc(0f, 1.2f, -10.8f, 4.2f, 2.2f, 5)
        // Twin green warp pipes + Piranha
        plat(-3.2f, 1.1f, -17f, 2.2f, 2.2f, 2.2f, PlatformType.PIPE)
        plat(3.2f, 1.7f, -21f, 2.2f, 3.4f, 2.2f, PlatformType.PIPE)
        enemies.add(Enemy(eid++, EnemyType.PIRANHA, 3.2f, 3.8f, -21f, patrolRange = 1.6f, speed = 1.7f, height = 1.2f))
        enemies.add(Enemy(eid++, EnemyType.SHELLBACK, 0f, 0.6f, -23.5f, patrolRange = 3.4f, speed = 2.4f))
        // Floating bonus Star above tall pipe
        stars.add(StarCollectible(sid++, 3.2f, 6.2f, -21f))
        springs.add(SpringPad(spid++, -3.2f, 2.2f, -17f, launchVy = 17.5f))

        // Elevated Brick Island with Fire Flower
        plat(0f, 0.8f, -34f, 9f, 2f, 7f, PlatformType.GROUND)
        coinArc(0f, 2.3f, -29f, 3.8f, 2.0f, 4)
        plat(0f, 4.8f, -34f, 1.4f, 1.4f, 1.4f, PlatformType.QUESTION_FIRE)
        plat(-1.5f, 4.8f, -34f, 1.4f, 1.4f, 1.4f, PlatformType.BRICK)
        plat(1.5f, 4.8f, -34f, 1.4f, 1.4f, 1.4f, PlatformType.BRICK)
        enemies.add(Enemy(eid++, EnemyType.GLOOMSHROOM, -2f, 2.3f, -33.5f, patrolRange = 2.2f, speed = 2.2f))

        // Moving Sky Platform Crossing
        moving(-1.8f, 1.8f, -43f, 4.4f, 0.9f, 4.4f, ax = 2.8f, ay = 0f, az = 0f, speed = 1.4f, phase = 0f)
        moving(1.8f, 2.5f, -50f, 4.2f, 0.9f, 4.2f, ax = -2.6f, ay = 0.6f, az = 0f, speed = 1.6f, phase = 1.4f)
        coinLine(0f, 3.3f, -43f, 0f, 4.0f, -50f, 5)
        // Side secret island for Star #2
        plat(-8.5f, 2.4f, -46.5f, 4.2f, 1.2f, 4.2f, PlatformType.WOOD)
        stars.add(StarCollectible(sid++, -8.5f, 4.6f, -46.5f))

        // Checkpoint Plaza
        plat(0f, 0.5f, -61f, 11f, 3f, 10f, PlatformType.GROUND)
        checkpoints.add(Checkpoint(1, 0f, 2.0f, -58.5f))
        plat(-3.2f, 3.2f, -62.5f, 1.4f, 1.4f, 1.4f, PlatformType.QUESTION_COIN)
        plat(3.2f, 3.2f, -62.5f, 1.4f, 1.4f, 1.4f, PlatformType.QUESTION_MUSHROOM)
        enemies.add(Enemy(eid++, EnemyType.SHELLBACK, 0f, 2.6f, -63.5f, patrolRange = 3.5f, speed = 2.6f))

        // Classic Stepped Stairs toward Boss Courtyard
        plat(0f, 1.4f, -69f, 6.5f, 1.8f, 3.6f, PlatformType.BRICK)
        plat(0f, 2.4f, -73f, 6.5f, 1.8f, 3.6f, PlatformType.BRICK)
        coinArc(0f, 3.4f, -71f, 5.2f, 2.0f, 5)

        // Courtyard Mini-Boss Arena (Giant Gloomshroom)
        plat(0f, 0.5f, -86f, 17f, 3f, 18f, PlatformType.GROUND)
        // Corner stone pillars for visual framing
        plat(-7.2f, 3.6f, -78.5f, 1.5f, 3.2f, 1.5f, PlatformType.STONE)
        plat(7.2f, 3.6f, -78.5f, 1.5f, 3.2f, 1.5f, PlatformType.STONE)
        // Helpful spring pads on sides
        springs.add(SpringPad(spid++, -6.0f, 2.0f, -86f, launchVy = 16.5f))
        springs.add(SpringPad(spid++, 6.0f, 2.0f, -86f, launchVy = 16.5f))
        // Arena coins
        for (i in 0 until 8) {
            val a = (i / 8f) * Math.PI.toFloat() * 2f
            coins.add(Coin(cid++, cos(a) * 5.2f, 3.1f, -86f + sin(a) * 5.2f, phase = i * 0.4f))
        }

        // Goal Flagpole Island behind Boss
        plat(0f, 0.5f, -101f, 9f, 3f, 9f, PlatformType.GROUND)
        stars.add(StarCollectible(sid++, 0f, 4.4f, -97.5f, isGrandStar = true, visible = false))

        val boss = BossState(
            kind = BossKind.GIANT_SHROOM,
            name = "KING GLOOMSHROOM",
            x = 0f,
            y = 2.0f,
            z = -88f,
            arenaCenterX = 0f,
            arenaCenterZ = -86f,
            arenaRadius = 7.2f,
            groundY = 2.0f,
            hp = 3,
            maxHp = 3,
            scale = 1.9f
        )

        return LevelData(
            index = 0,
            code = "1-1",
            name = "Sunny Meadow",
            subtitle = "Pipes, bricks & Giant Shroom",
            isBossLevel = false,
            theme = WorldTheme.MEADOW,
            spawn = Vec3(0f, 1.2f, 5.5f),
            killY = -9f,
            platforms = platforms,
            enemies = enemies,
            coins = coins,
            stars = stars,
            hazards = hazards,
            springs = springs,
            checkpoints = checkpoints,
            goal = GoalGate(x = 0f, y = 2.0f, z = -102f, isFlagpole = true, lockedByBoss = true),
            boss = boss,
            decorPillars = decor,
            clouds = makeClouds(WorldTheme.MEADOW)
        )
    }

    private fun buildSkyCitadel(): LevelData {
        var pid = 1
        var eid = 1
        var cid = 1
        var sid = 1
        var hid = 1
        var spid = 1
        val platforms = mutableListOf<Platform>()
        val enemies = mutableListOf<Enemy>()
        val coins = mutableListOf<Coin>()
        val stars = mutableListOf<StarCollectible>()
        val hazards = mutableListOf<Hazard>()
        val springs = mutableListOf<SpringPad>()
        val checkpoints = mutableListOf<Checkpoint>()

        fun plat(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, type: PlatformType) {
            platforms.add(Platform(pid++, x, y, z, sx, sy, sz, type))
        }

        fun moving(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, ax: Float, ay: Float, az: Float, speed: Float, phase: Float = 0f) {
            platforms.add(Platform(pid++, x, y, z, sx, sy, sz, PlatformType.MOVING, moveAx = ax, moveAy = ay, moveAz = az, moveSpeed = speed, movePhase = phase))
        }

        fun crumble(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float) {
            platforms.add(Platform(pid++, x, y, z, sx, sy, sz, PlatformType.CRUMBLE))
        }

        // Start sky terrace
        plat(0f, -1f, 2f, 10f, 2f, 10f, PlatformType.STONE)
        plat(0f, 3.2f, -1f, 1.4f, 1.4f, 1.4f, PlatformType.QUESTION_FIRE)
        plat(-2.2f, 0f, -6f, 2f, 2f, 2f, PlatformType.GOLD_TRIM)
        springs.add(SpringPad(spid++, 0f, 0f, -1.5f, launchVy = 18.0f))

        // Crumbling sky bridge
        crumble(0f, 1.0f, -9f, 4.4f, 0.9f, 4.0f)
        crumble(0f, 1.4f, -14.5f, 4.4f, 0.9f, 4.0f)
        crumble(0f, 1.8f, -20f, 4.4f, 0.9f, 4.0f)
        for (i in 0..5) {
            coins.add(Coin(cid++, 0f, 2.8f + i * 0.16f, -7.5f - i * 2.5f, phase = i * 0.35f))
        }

        // Fire-Bar Island
        plat(0f, 1.2f, -31f, 11f, 2.2f, 11f, PlatformType.STONE)
        plat(0f, 2.8f, -31f, 1.5f, 1.1f, 1.5f, PlatformType.GOLD_TRIM)
        hazards.add(Hazard(hid++, HazardType.FIRE_BAR, 0f, 3.2f, -31f, radius = 4.4f, speed = 1.6f, count = 4))
        stars.add(StarCollectible(sid++, 0f, 5.2f, -31f))
        enemies.add(Enemy(eid++, EnemyType.WING_SHROOM, 0f, 4.2f, -25.5f, patrolRange = 3.8f, speed = 2.4f))

        // Vertical Spring Ascent
        plat(0f, 1.2f, -43f, 7f, 2.0f, 6f, PlatformType.STONE)
        springs.add(SpringPad(spid++, 0f, 2.2f, -43f, launchVy = 21.5f))
        plat(0f, 6.2f, -51f, 8.5f, 2.0f, 8f, PlatformType.STONE)
        // High coin halo
        for (i in 0 until 6) {
            val a = (i / 6f) * Math.PI.toFloat() * 2f
            coins.add(Coin(cid++, cos(a) * 2.6f, 8.2f, -51f + sin(a) * 2.6f, phase = i * 0.5f))
        }
        enemies.add(Enemy(eid++, EnemyType.SHELLBACK, 0f, 7.8f, -51f, patrolRange = 2.8f, speed = 2.6f))

        // Checkpoint floating terrace
        plat(0f, 6.0f, -62f, 9f, 2f, 8f, PlatformType.STONE)
        checkpoints.add(Checkpoint(1, 0f, 7.0f, -60f))
        plat(-2.8f, 10.2f, -62f, 1.4f, 1.4f, 1.4f, PlatformType.QUESTION_MUSHROOM)
        plat(2.8f, 10.2f, -62f, 1.4f, 1.4f, 1.4f, PlatformType.QUESTION_COIN)

        // Swaying twin lifts + Fire Bar gauntlet
        moving(-2.6f, 6.5f, -71f, 4.2f, 0.9f, 4.2f, ax = 3.0f, ay = 0.8f, az = 0f, speed = 1.7f, phase = 0f)
        moving(2.6f, 7.2f, -78f, 4.2f, 0.9f, 4.2f, ax = -3.0f, ay = 0.6f, az = 0f, speed = 1.7f, phase = 1.8f)
        enemies.add(Enemy(eid++, EnemyType.WING_SHROOM, 0f, 9.2f, -74.5f, patrolRange = 4.2f, speed = 2.6f))
        // Off-axis Star #2 platform
        plat(7.8f, 7.8f, -74.5f, 4.0f, 1.2f, 4.0f, PlatformType.GOLD_TRIM)
        stars.add(StarCollectible(sid++, 7.8f, 10.0f, -74.5f))

        // Sky Captain Shell Arena
        plat(0f, 6.0f, -94f, 17f, 2.6f, 17f, PlatformType.STONE)
        plat(-7.4f, 8.8f, -86.6f, 1.6f, 3.0f, 1.6f, PlatformType.GOLD_TRIM)
        plat(7.4f, 8.8f, -86.6f, 1.6f, 3.0f, 1.6f, PlatformType.GOLD_TRIM)
        springs.add(SpringPad(spid++, -5.8f, 7.3f, -94f, launchVy = 17.5f))
        springs.add(SpringPad(spid++, 5.8f, 7.3f, -94f, launchVy = 17.5f))

        // Star Gate island
        plat(0f, 6.4f, -109f, 9f, 2.4f, 9f, PlatformType.GOLD_TRIM)
        stars.add(StarCollectible(sid++, 0f, 9.6f, -105.5f, isGrandStar = true, visible = false))

        val boss = BossState(
            kind = BossKind.SKY_CAPTAIN,
            name = "SKY CAPTAIN SHELL",
            x = 0f,
            y = 7.3f,
            z = -96f,
            arenaCenterX = 0f,
            arenaCenterZ = -94f,
            arenaRadius = 7.0f,
            groundY = 7.3f,
            hp = 4,
            maxHp = 4,
            scale = 1.95f
        )

        return LevelData(
            index = 1,
            code = "1-2",
            name = "Sky Citadel",
            subtitle = "Springs, fire bars & Sky Captain",
            isBossLevel = false,
            theme = WorldTheme.SKY_CITADEL,
            spawn = Vec3(0f, 1.5f, 4.5f),
            killY = -8f,
            platforms = platforms,
            enemies = enemies,
            coins = coins,
            stars = stars,
            hazards = hazards,
            springs = springs,
            checkpoints = checkpoints,
            goal = GoalGate(x = 0f, y = 7.6f, z = -110f, isFlagpole = false, lockedByBoss = true),
            boss = boss,
            clouds = makeClouds(WorldTheme.SKY_CITADEL)
        )
    }

    private fun buildEmberKeep(): LevelData {
        var pid = 1
        var eid = 1
        var cid = 1
        var sid = 1
        var hid = 1
        var spid = 1
        val platforms = mutableListOf<Platform>()
        val enemies = mutableListOf<Enemy>()
        val coins = mutableListOf<Coin>()
        val stars = mutableListOf<StarCollectible>()
        val hazards = mutableListOf<Hazard>()
        val springs = mutableListOf<SpringPad>()
        val checkpoints = mutableListOf<Checkpoint>()
        val decor = mutableListOf<Vec3>()

        fun plat(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, type: PlatformType) {
            platforms.add(Platform(pid++, x, y, z, sx, sy, sz, type))
        }

        fun moving(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, ax: Float, ay: Float, az: Float, speed: Float, phase: Float = 0f) {
            platforms.add(Platform(pid++, x, y, z, sx, sy, sz, PlatformType.MOVING, moveAx = ax, moveAy = ay, moveAz = az, moveSpeed = speed, movePhase = phase))
        }

        // Castle entry drawbridge above bubbling lava
        plat(0f, -1f, 3f, 10f, 3f, 10f, PlatformType.CASTLE_TILE)
        plat(-2f, 3.2f, 0f, 1.4f, 1.4f, 1.4f, PlatformType.QUESTION_FIRE)
        plat(2f, 3.2f, 0f, 1.4f, 1.4f, 1.4f, PlatformType.QUESTION_MUSHROOM)

        // Towering castle pillars flanking the lava hall
        for (i in 0..5) {
            val pz = -8f - i * 14f
            decor.add(Vec3(-11f, -2f, pz))
            decor.add(Vec3(11f, -2f, pz))
        }

        // First Lava Bridge with twin Fire Bar
        plat(0f, -0.5f, -9.5f, 8.5f, 2f, 10f, PlatformType.CASTLE_TILE)
        plat(0f, 1.0f, -9.5f, 1.4f, 1.0f, 1.4f, PlatformType.GOLD_TRIM)
        hazards.add(Hazard(hid++, HazardType.FIRE_BAR, 0f, 1.5f, -9.5f, radius = 3.8f, speed = 1.9f, count = 4))
        for (i in 0..3) {
            coins.add(Coin(cid++, 0f, 1.7f, -5.5f - i * 2.5f, phase = i * 0.4f))
        }

        // Moving basalt ferries over magma
        moving(-2.4f, 0.2f, -20f, 4.4f, 1.0f, 4.4f, ax = 3.0f, ay = 0f, az = 0f, speed = 1.5f, phase = 0f)
        moving(2.4f, 0.8f, -27f, 4.4f, 1.0f, 4.4f, ax = -3.0f, ay = 0.5f, az = 0f, speed = 1.6f, phase = 1.5f)
        stars.add(StarCollectible(sid++, -6.2f, 3.0f, -23.5f))
        plat(-6.2f, 0.6f, -23.5f, 3.6f, 1.4f, 3.6f, PlatformType.GOLD_TRIM)

        // Pre-Boss Armory & Checkpoint
        plat(0f, -0.5f, -38f, 11f, 3f, 9f, PlatformType.CASTLE_TILE)
        checkpoints.add(Checkpoint(1, 0f, 1.0f, -36f))
        plat(0f, 4.2f, -39f, 1.4f, 1.4f, 1.4f, PlatformType.QUESTION_FIRE)
        enemies.add(Enemy(eid++, EnemyType.SHELLBACK, 0f, 1.6f, -40f, patrolRange = 3.2f, speed = 2.6f))
        stars.add(StarCollectible(sid++, 3.8f, 2.8f, -38f))

        // Grand Drawbridge into King Shell's Arena
        plat(0f, -0.2f, -47f, 6.2f, 1.4f, 6.5f, PlatformType.BRIDGE)

        // HUGE KING SHELL BOSS ARENA
        plat(0f, -0.5f, -64f, 21f, 3.2f, 21f, PlatformType.CASTLE_TILE)
        // Corner brazier columns
        plat(-9.5f, 3.0f, -54.5f, 2.0f, 4.0f, 2.0f, PlatformType.GOLD_TRIM)
        plat(9.5f, 3.0f, -54.5f, 2.0f, 4.0f, 2.0f, PlatformType.GOLD_TRIM)
        plat(-9.5f, 3.0f, -73.5f, 2.0f, 4.0f, 2.0f, PlatformType.GOLD_TRIM)
        plat(9.5f, 3.0f, -73.5f, 2.0f, 4.0f, 2.0f, PlatformType.GOLD_TRIM)

        // Four corner Spring Pads to leap high over King Shell's shockwaves & stomp him!
        springs.add(SpringPad(spid++, -7.2f, 1.1f, -57f, launchVy = 17.5f))
        springs.add(SpringPad(spid++, 7.2f, 1.1f, -57f, launchVy = 17.5f))
        springs.add(SpringPad(spid++, -7.2f, 1.1f, -71f, launchVy = 17.5f))
        springs.add(SpringPad(spid++, 7.2f, 1.1f, -71f, launchVy = 17.5f))

        // Ring of gold coins inside arena
        for (i in 0 until 8) {
            val a = (i / 8f) * Math.PI.toFloat() * 2f
            coins.add(Coin(cid++, cos(a) * 6.4f, 2.3f, -64f + sin(a) * 6.4f, phase = i * 0.45f))
        }

        // Grand Star Sanctuary behind throne
        plat(0f, -0.2f, -80f, 8.5f, 3.0f, 8.5f, PlatformType.GOLD_TRIM)
        stars.add(StarCollectible(sid++, 0f, 3.5f, -79f, isGrandStar = true, visible = false))

        val kingShell = BossState(
            kind = BossKind.KING_SHELL,
            name = "KING SHELL",
            x = 0f,
            y = 1.1f,
            z = -66f,
            arenaCenterX = 0f,
            arenaCenterZ = -64f,
            arenaRadius = 9.0f,
            groundY = 1.1f,
            hp = 5,
            maxHp = 5,
            scale = 2.35f
        )

        return LevelData(
            index = 2,
            code = "1-3",
            name = "Ember Keep",
            subtitle = "Boss Fight: King Shell",
            isBossLevel = true,
            theme = WorldTheme.EMBER_KEEP,
            spawn = Vec3(0f, 1.6f, 5.5f),
            killY = -4.2f,
            platforms = platforms,
            enemies = enemies,
            coins = coins,
            stars = stars,
            hazards = hazards,
            springs = springs,
            checkpoints = checkpoints,
            goal = GoalGate(x = 0f, y = 1.3f, z = -81.5f, isFlagpole = false, lockedByBoss = true),
            boss = kingShell,
            decorPillars = decor,
            clouds = makeClouds(WorldTheme.EMBER_KEEP)
        )
    }

    private fun makeClouds(theme: WorldTheme): List<Cloud> {
        if (theme == WorldTheme.EMBER_KEEP) return emptyList()
        val list = mutableListOf<Cloud>()
        for (i in 0 until 14) {
            val side = if (i % 2 == 0) -1f else 1f
            list.add(
                Cloud(
                    x = side * (16f + (i % 5) * 6.5f),
                    y = 11f + (i % 4) * 4.5f,
                    z = 8f - i * 9.5f,
                    scale = 2.2f + (i % 3) * 1.1f,
                    speed = 0.8f + (i % 4) * 0.35f
                )
            )
        }
        return list
    }
}
