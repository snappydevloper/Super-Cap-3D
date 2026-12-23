package com.example.game.model

import kotlin.math.sqrt

data class Vec3(var x: Float = 0f, var y: Float = 0f, var z: Float = 0f) {
    fun copyOf(): Vec3 = Vec3(x, y, z)
    fun distanceXZ(other: Vec3): Float {
        val dx = x - other.x
        val dz = z - other.z
        return sqrt(dx * dx + dz * dz)
    }
}

enum class GameMode {
    TITLE,
    WORLD_SELECT,
    PLAYING,
    PAUSED,
    VICTORY,
    GAME_OVER
}

enum class WorldTheme(
    val skyTop: FloatArray,
    val skyBottom: FloatArray,
    val fogColor: FloatArray,
    val sunDir: FloatArray,
    val sunColor: FloatArray,
    val seaColor: FloatArray,
    val hasLava: Boolean
) {
    MEADOW(
        skyTop = floatArrayOf(0.12f, 0.50f, 0.94f),
        skyBottom = floatArrayOf(0.66f, 0.88f, 1.0f),
        fogColor = floatArrayOf(0.62f, 0.85f, 0.99f),
        sunDir = floatArrayOf(0.45f, 0.82f, 0.35f),
        sunColor = floatArrayOf(1.0f, 0.97f, 0.88f),
        seaColor = floatArrayOf(0.14f, 0.58f, 0.92f),
        hasLava = false
    ),
    SKY_CITADEL(
        skyTop = floatArrayOf(0.20f, 0.34f, 0.72f),
        skyBottom = floatArrayOf(1.0f, 0.72f, 0.42f),
        fogColor = floatArrayOf(0.96f, 0.72f, 0.48f),
        sunDir = floatArrayOf(-0.5f, 0.65f, 0.57f),
        sunColor = floatArrayOf(1.0f, 0.88f, 0.68f),
        seaColor = floatArrayOf(0.98f, 0.88f, 0.76f),
        hasLava = false
    ),
    EMBER_KEEP(
        skyTop = floatArrayOf(0.14f, 0.04f, 0.08f),
        skyBottom = floatArrayOf(0.55f, 0.14f, 0.06f),
        fogColor = floatArrayOf(0.40f, 0.11f, 0.06f),
        sunDir = floatArrayOf(0.3f, 0.9f, -0.3f),
        sunColor = floatArrayOf(1.0f, 0.68f, 0.40f),
        seaColor = floatArrayOf(0.98f, 0.28f, 0.05f),
        hasLava = true
    )
}

enum class PlatformType {
    GROUND,
    BRICK,
    QUESTION_COIN,
    QUESTION_MUSHROOM,
    QUESTION_FIRE,
    USED_BLOCK,
    PIPE,
    STONE,
    CASTLE_TILE,
    MOVING,
    CRUMBLE,
    WOOD,
    GOLD_TRIM,
    BRIDGE
}

data class Platform(
    val id: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    val sx: Float,
    val sy: Float,
    val sz: Float,
    val type: PlatformType,
    val startX: Float = x,
    val startY: Float = y,
    val startZ: Float = z,
    val moveAx: Float = 0f,
    val moveAy: Float = 0f,
    val moveAz: Float = 0f,
    val moveSpeed: Float = 1f,
    val movePhase: Float = 0f,
    var prevX: Float = x,
    var prevY: Float = y,
    var prevZ: Float = z,
    var bumpOffset: Float = 0f,
    var bumpVel: Float = 0f,
    var hit: Boolean = false,
    var crumbleTimer: Float = 0f,
    var crumbling: Boolean = false,
    var active: Boolean = true,
    var respawnTimer: Float = 0f
)

enum class EnemyType {
    GLOOMSHROOM,
    SHELLBACK,
    WING_SHROOM,
    PIRANHA
}

data class Enemy(
    val id: Int,
    val type: EnemyType,
    var x: Float,
    var y: Float,
    var z: Float,
    val startX: Float = x,
    val startY: Float = y,
    val startZ: Float = z,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    val patrolRange: Float = 3.5f,
    val patrolAxisZ: Boolean = false,
    var facingYaw: Float = 0f,
    var speed: Float = 2.4f,
    var alive: Boolean = true,
    var squashTimer: Float = 0f,
    var shellMode: Boolean = false,
    var shellSliding: Boolean = false,
    var animPhase: Float = 0f,
    val radius: Float = 0.55f,
    val height: Float = 0.9f
)

enum class BossKind {
    GIANT_SHROOM,
    SKY_CAPTAIN,
    KING_SHELL
}

enum class BossPhase {
    DORMANT,
    PATROL,
    TELEGRAPH_JUMP,
    LEAPING,
    BREATH_FIRE,
    STUNNED,
    HURT,
    DEFEATED
}

data class BossState(
    val kind: BossKind,
    val name: String,
    var x: Float,
    var y: Float,
    var z: Float,
    val arenaCenterX: Float,
    val arenaCenterZ: Float,
    val arenaRadius: Float,
    val groundY: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var hp: Int,
    val maxHp: Int,
    var facingYaw: Float = 180f,
    var phase: BossPhase = BossPhase.DORMANT,
    var phaseTimer: Float = 0f,
    var animTime: Float = 0f,
    var flashTimer: Float = 0f,
    var attackCount: Int = 0,
    var scale: Float = 1.6f,
    var active: Boolean = false,
    var defeated: Boolean = false,
    var defeatedTimer: Float = 0f,
    var slamTargetX: Float = x,
    var slamTargetZ: Float = z,
    var rageMode: Boolean = false
)

data class Coin(
    val id: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    var collected: Boolean = false,
    var phase: Float = 0f,
    var popupVel: Float = 0f,
    var isPopup: Boolean = false,
    var life: Float = 0f
)

data class StarCollectible(
    val id: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    var collected: Boolean = false,
    var isGrandStar: Boolean = false,
    var visible: Boolean = true
)

enum class PowerUpType {
    MUSHROOM,
    FIRE_FLOWER
}

data class PowerUp(
    val id: Int,
    val type: PowerUpType,
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var active: Boolean = true,
    var emergeTimer: Float = 0.4f
)

data class Fireball(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    val fromPlayer: Boolean,
    var bouncesLeft: Int = 4,
    var life: Float = 3.2f,
    var active: Boolean = true
)

enum class HazardType {
    FIRE_BAR,
    SPIKE_BALL
}

data class Hazard(
    val id: Int,
    val type: HazardType,
    val pivotX: Float,
    val pivotY: Float,
    val pivotZ: Float,
    val radius: Float = 3.4f,
    val speed: Float = 1.7f,
    var angle: Float = 0f,
    val count: Int = 4
)

data class SpringPad(
    val id: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val launchVy: Float = 20.5f,
    var compressTimer: Float = 0f
)

data class Checkpoint(
    val id: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    var activated: Boolean = false
)

data class Shockwave(
    val x: Float,
    val y: Float,
    val z: Float,
    var radius: Float = 0.8f,
    val maxRadius: Float = 12f,
    val speed: Float = 8.5f,
    val color: FloatArray = floatArrayOf(1f, 0.35f, 0.08f),
    var active: Boolean = true,
    val isHazard: Boolean = false
)

data class Particle(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var size: Float,
    var life: Float,
    val maxLife: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val gravity: Float = 18f
)

data class Cloud(
    var x: Float,
    val y: Float,
    val z: Float,
    val scale: Float,
    val speed: Float
)

data class GoalGate(
    val x: Float,
    val y: Float,
    val z: Float,
    val isFlagpole: Boolean = true,
    var flagProgress: Float = 0f,
    var lockedByBoss: Boolean = false
)

enum class PowerForm {
    SMALL,
    SUPER,
    FIRE
}

data class PlayerState(
    var x: Float = 0f,
    var y: Float = 2f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var facingYaw: Float = 0f,
    var grounded: Boolean = false,
    var coyoteTimer: Float = 0f,
    var jumpBufferTimer: Float = 0f,
    var jumpCount: Int = 0,
    var isGroundPounding: Boolean = false,
    var poundHangTimer: Float = 0f,
    var spinTimer: Float = 0f,
    var spinCooldown: Float = 0f,
    var fireCooldown: Float = 0f,
    var invulnTimer: Float = 0f,
    var hurtTimer: Float = 0f,
    var walkCycle: Float = 0f,
    var scaleY: Float = 1f,
    var scaleXZ: Float = 1f,
    var powerForm: PowerForm = PowerForm.SUPER,
    var health: Int = 3,
    var maxHealth: Int = 3,
    var lives: Int = 3,
    var spawnX: Float = 0f,
    var spawnY: Float = 2f,
    var spawnZ: Float = 0f,
    var victoryTimer: Float = 0f,
    var spinFlipAngle: Float = 0f,
    var onPlatformId: Int = -1
)

data class LevelData(
    val index: Int,
    val code: String,
    val name: String,
    val subtitle: String,
    val isBossLevel: Boolean,
    val theme: WorldTheme,
    val spawn: Vec3,
    val killY: Float,
    val platforms: List<Platform>,
    val enemies: List<Enemy>,
    val coins: List<Coin>,
    val stars: List<StarCollectible>,
    val hazards: List<Hazard>,
    val springs: List<SpringPad>,
    val checkpoints: List<Checkpoint>,
    val goal: GoalGate,
    val boss: BossState? = null,
    val decorPillars: List<Vec3> = emptyList(),
    val clouds: List<Cloud> = emptyList()
)

enum class HapticEvent {
    JUMP,
    COIN,
    STOMP,
    HURT,
    POWER_UP,
    SPRING,
    BOSS_HIT,
    VICTORY
}

data class HudSnapshot(
    val mode: GameMode = GameMode.TITLE,
    val worldIndex: Int = 0,
    val worldCode: String = "1-1",
    val worldName: String = "Sunny Meadow",
    val score: Int = 0,
    val coins: Int = 0,
    val starsCollected: Int = 0,
    val starsTotal: Int = 3,
    val health: Int = 3,
    val maxHealth: Int = 3,
    val lives: Int = 3,
    val timeLeft: Int = 300,
    val powerForm: PowerForm = PowerForm.SUPER,
    val bossActive: Boolean = false,
    val bossName: String = "",
    val bossHp: Int = 0,
    val bossMaxHp: Int = 0,
    val bossStunned: Boolean = false,
    val bossRage: Boolean = false,
    val bossDefeated: Boolean = false,
    val bannerText: String = "",
    val bannerSeq: Int = 0,
    val soundEnabled: Boolean = true,
    val highScore: Int = 0,
    val starsByWorld: Map<Int, Int> = emptyMap(),
    val canShootFire: Boolean = false
)
