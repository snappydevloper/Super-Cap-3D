package com.example.game.render

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.engine.GameEngine
import com.example.game.model.*
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

class WorldRenderer(private val engine: GameEngine) : GLSurfaceView.Renderer {
    private lateinit var litShader: LitShader
    private lateinit var skyShader: SkyShader
    private val textures = TextureAtlas()

    private lateinit var cubeMesh: Mesh
    private lateinit var sphereMesh: Mesh
    private lateinit var lowSphereMesh: Mesh
    private lateinit var hemiMesh: Mesh
    private lateinit var cylMesh: Mesh
    private lateinit var coneMesh: Mesh
    private lateinit var ringMesh: Mesh
    private lateinit var starMesh: Mesh
    private lateinit var skyQuad: Mesh
    private lateinit var shadowDisc: Mesh
    private lateinit var planeMesh: Mesh

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    // Per-frame GL state cache to avoid redundant driver calls
    private var lastMesh: Mesh? = null
    private var lastTexHandle: Int = -1
    private var lastUseTex: Float = -1f
    private var lastEmissive: Float = -1f
    private var lastAlpha: Float = -1f
    private var lastTexScaleX: Float = -1f
    private var lastTexScaleY: Float = -1f
    private var lastTexOffX: Float = -1f
    private var lastTexOffY: Float = -1f

    private var camX = 0f
    private var camY = 8f
    private var camZ = 16f
    private var lookX = 0f
    private var lookY = 2f
    private var lookZ = 0f
    private var aspect = 1f
    private var lastFrameNs = System.nanoTime()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        litShader = LitShader()
        skyShader = SkyShader()
        textures.init()

        cubeMesh = MeshBuilder.unitCube().apply { uploadToGpu() }
        sphereMesh = MeshBuilder.unitSphere(7, 10).apply { uploadToGpu() }
        lowSphereMesh = MeshBuilder.unitSphere(5, 7).apply { uploadToGpu() }
        hemiMesh = MeshBuilder.unitHemisphere(5, 10).apply { uploadToGpu() }
        cylMesh = MeshBuilder.unitCylinder(12).apply { uploadToGpu() }
        coneMesh = MeshBuilder.unitCone(8).apply { uploadToGpu() }
        ringMesh = MeshBuilder.unitRing(0.40f, 0.50f, 18).apply { uploadToGpu() }
        starMesh = MeshBuilder.unitStar().apply { uploadToGpu() }
        skyQuad = MeshBuilder.skyQuad().apply { uploadToGpu() }
        shadowDisc = MeshBuilder.shadowDisc(12).apply { uploadToGpu() }
        planeMesh = MeshBuilder.unitPlane().apply { uploadToGpu() }
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = width.toFloat() / height.coerceAtLeast(1)
        val fov = if (aspect < 1f) 66f else 52f
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.5f, 145f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
        lastFrameNs = now

        engine.step(dt)

        synchronized(engine.stateLock) {
            val theme = engine.level.theme
            val t = engine.worldTime

            val dist = if (aspect < 1f) 14.5f else 12.6f
            val pitch = if (engine.mode == GameMode.TITLE) 0.25f else engine.cameraPitch
            val yaw = engine.cameraYaw
            val targetX = engine.player.x
            val targetY = engine.player.y + (if (engine.mode == GameMode.TITLE) 1.8f else 2.1f)
            val targetZ = engine.player.z

            val idealX = targetX + sin(yaw) * cos(pitch) * dist
            val idealY = targetY + sin(pitch) * dist
            val idealZ = targetZ + cos(yaw) * cos(pitch) * dist

            val dCamX = idealX - camX
            val dCamY = idealY - camY
            val dCamZ = idealZ - camZ
            if (dCamX * dCamX + dCamY * dCamY + dCamZ * dCamZ > 900f) {
                camX = idealX
                camY = idealY
                camZ = idealZ
                lookX = targetX
                lookY = targetY
                lookZ = targetZ
            } else {
                val smooth = (dt * 7.5f).coerceAtMost(1f)
                camX += dCamX * smooth
                camY += dCamY * smooth
                camZ += dCamZ * smooth
                val lookSmooth = (dt * 10f).coerceAtMost(1f)
                lookX += (targetX - lookX) * lookSmooth
                lookY += (targetY - lookY) * lookSmooth
                lookZ += (targetZ - lookZ) * lookSmooth
            }

            val shake = engine.cameraShake
            val sx = if (shake > 0f) sin(t * 68f) * shake * 0.45f else 0f
            val sy = if (shake > 0f) cos(t * 59f) * shake * 0.35f else 0f

            Matrix.setLookAtM(viewMatrix, 0, camX + sx, camY + sy, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
            Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

            // 1. Sky Gradient Background (opaque, no depth write)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glUseProgram(skyShader.programId)
            GLES20.glEnableVertexAttribArray(skyShader.aPos)
            GLES20.glEnableVertexAttribArray(skyShader.aNormal)
            GLES20.glEnableVertexAttribArray(skyShader.aUv)
            GLES20.glUniform3fv(skyShader.uTopColor, 1, theme.skyTop, 0)
            GLES20.glUniform3fv(skyShader.uBottomColor, 1, theme.skyBottom, 0)
            skyQuad.bind(skyShader.aPos, skyShader.aNormal, skyShader.aUv)
            skyQuad.drawOnly()
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)

            // 2. Bind Lit Toybox Shader & reset state cache for OPAQUE pass (Early-Z enabled!)
            GLES20.glUseProgram(litShader.programId)
            GLES20.glEnableVertexAttribArray(litShader.aPos)
            GLES20.glEnableVertexAttribArray(litShader.aNormal)
            GLES20.glEnableVertexAttribArray(litShader.aUv)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glUniform3fv(litShader.uLightDir, 1, theme.sunDir, 0)
            GLES20.glUniform3fv(litShader.uLightColor, 1, theme.sunColor, 0)
            GLES20.glUniform3fv(litShader.uFogColor, 1, theme.fogColor, 0)
            GLES20.glUniform1f(litShader.uFogStart, 34f)
            GLES20.glUniform1f(litShader.uFogEnd, 110f)
            GLES20.glUniform3f(litShader.uCamPosLoc, camX, camY, camZ)
            GLES20.glUniform1i(litShader.uSampler, 0)

            resetCache()

            // 3. Draw Distant Sea / Lava Plane (opaque)
            drawSea(theme, t)

            // 4. Draw Clouds & Decor Hills / Castle Pillars
            drawDecor(t)

            // 5. Draw Platforms & Pipes (distance culled)
            for (p in engine.level.platforms) {
                if (!p.active || !isNear(p.x, p.z, 86f)) continue
                drawPlatform(p, t)
            }

            // 6. Draw Spring Pads
            for (s in engine.level.springs) {
                if (isNear(s.x, s.z, 76f)) drawSpring(s)
            }

            // 7. Draw Checkpoints
            for (cp in engine.level.checkpoints) {
                if (isNear(cp.x, cp.z, 76f)) drawCheckpoint(cp, t)
            }

            // 8. Draw Goal Flagpole / Star Gate
            drawGoal(engine.level.goal, t)

            // 9. Draw Coins, Stars, Power-Ups
            for (c in engine.level.coins) {
                if (!c.collected && isNear(c.x, c.z, 68f)) drawCoin(c)
            }
            for (s in engine.level.stars) {
                if (!s.collected && s.visible) drawStar(s, t)
            }
            for (pu in engine.powerUps) {
                if (pu.active) drawPowerUp(pu, t)
            }

            // 10. Draw Hazards (Fire Bars)
            for (h in engine.level.hazards) {
                if (isNear(h.pivotX, h.pivotZ, 76f)) drawHazard(h, t)
            }

            // 11. Draw Enemies
            for (e in engine.level.enemies) {
                if ((e.alive || e.squashTimer > 0f) && isNear(e.x, e.z, 72f)) drawEnemy(e, t)
            }

            // 12. Draw Boss
            engine.level.boss?.let {
                if ((!it.defeated || it.defeatedTimer < 1.4f) && isNear(it.x, it.z, 95f)) drawBoss(it, t)
            }

            // 13. Draw Hero
            drawPlayer(engine.player, t)

            // 14. Draw Fireballs
            for (fb in engine.fireballs) drawFireball(fb, t)

            // 15. Translucent pass: Shockwaves, Particles, Ground Shadows
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glDepthMask(false)
            for (sw in engine.shockwaves) drawShockwave(sw)
            for (pt in engine.particles) drawParticle(pt)
            drawGroundShadows()
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)

            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        }
    }

    private fun resetCache() {
        lastMesh = null
        lastTexHandle = -1
        lastUseTex = -1f
        lastEmissive = -1f
        lastAlpha = -1f
        lastTexScaleX = -1f
        lastTexScaleY = -1f
        lastTexOffX = -1f
        lastTexOffY = -1f
    }

    private fun isNear(x: Float, z: Float, maxDist: Float): Boolean {
        val dx = x - camX
        val dz = z - camZ
        return (dx * dx + dz * dz) <= maxDist * maxDist
    }

    private fun drawMesh(
        mesh: Mesh,
        tex: TexId,
        r: Float, g: Float, b: Float,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        rotX: Float = 0f, rotY: Float = 0f, rotZ: Float = 0f,
        useTex: Float = 0f,
        texScaleX: Float = 1f, texScaleY: Float = 1f,
        texOffX: Float = 0f, texOffY: Float = 0f,
        emissive: Float = 0f,
        alpha: Float = 1f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(litShader.uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(litShader.uColor, r, g, b)

        if (useTex != lastUseTex) {
            GLES20.glUniform1f(litShader.uUseTex, useTex)
            lastUseTex = useTex
        }
        if (texScaleX != lastTexScaleX || texScaleY != lastTexScaleY) {
            GLES20.glUniform2f(litShader.uTexScale, texScaleX, texScaleY)
            lastTexScaleX = texScaleX
            lastTexScaleY = texScaleY
        }
        if (texOffX != lastTexOffX || texOffY != lastTexOffY) {
            GLES20.glUniform2f(litShader.uTexOffset, texOffX, texOffY)
            lastTexOffX = texOffX
            lastTexOffY = texOffY
        }
        if (emissive != lastEmissive) {
            GLES20.glUniform1f(litShader.uEmissive, emissive)
            lastEmissive = emissive
        }
        if (alpha != lastAlpha) {
            GLES20.glUniform1f(litShader.uAlpha, alpha)
            lastAlpha = alpha
        }
        if (useTex > 0.5f) {
            val handle = textures.get(tex)
            if (handle != lastTexHandle) {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, handle)
                lastTexHandle = handle
            }
        }
        if (mesh !== lastMesh) {
            mesh.bind(litShader.aPos, litShader.aNormal, litShader.aUv)
            lastMesh = mesh
        }
        mesh.drawOnly()
    }

    private fun drawSea(theme: WorldTheme, t: Float) {
        val seaY = if (theme.hasLava) -4.2f else -10.5f
        val tex = if (theme.hasLava) TexId.LAVA else TexId.WHITE
        val useTex = if (theme.hasLava) 1f else 0f
        val emissive = if (theme.hasLava) 0.85f else 0.14f
        val c = theme.seaColor
        drawMesh(
            planeMesh, tex,
            if (theme.hasLava) 1f else c[0],
            if (theme.hasLava) 1f else c[1],
            if (theme.hasLava) 1f else c[2],
            0f, seaY, -55f,
            180f, 1f, 200f,
            useTex = useTex,
            texScaleX = 16f, texScaleY = 18f,
            texOffX = t * 0.08f, texOffY = t * 0.05f,
            emissive = emissive
        )
    }

    private fun drawDecor(t: Float) {
        val theme = engine.level.theme
        for (c in engine.level.clouds) {
            if (!isNear(c.x, c.z, 92f)) continue
            val s = c.scale
            drawMesh(lowSphereMesh, TexId.WHITE, 1f, 0.99f, 0.97f, c.x, c.y, c.z, s * 2.1f, s * 1.1f, s * 1.3f, emissive = 0.25f)
            drawMesh(lowSphereMesh, TexId.WHITE, 0.96f, 0.97f, 1f, c.x - s * 0.9f, c.y - s * 0.2f, c.z, s * 1.3f, s * 0.9f, s * 1.1f, emissive = 0.2f)
            drawMesh(lowSphereMesh, TexId.WHITE, 0.96f, 0.97f, 1f, c.x + s * 0.9f, c.y - s * 0.2f, c.z, s * 1.4f, s * 0.9f, s * 1.1f, emissive = 0.2f)
        }
        for (pos in engine.level.decorPillars) {
            if (!isNear(pos.x, pos.z, 95f)) continue
            if (theme == WorldTheme.MEADOW) {
                drawMesh(hemiMesh, TexId.GRASS, 1f, 1f, 1f, pos.x, -9.5f, pos.z, 13f, 21f, 13f, useTex = 1f, texScaleX = 2f, texScaleY = 2f)
            } else if (theme == WorldTheme.EMBER_KEEP) {
                drawMesh(cubeMesh, TexId.CASTLE_TILE, 1f, 1f, 1f, pos.x, 4f, pos.z, 3.2f, 22f, 3.2f, useTex = 1f, texScaleX = 1f, texScaleY = 5f)
                drawMesh(lowSphereMesh, TexId.WHITE, 1f, 0.55f, 0.1f, pos.x, 15.6f + sin(t * 9f + pos.z) * 0.15f, pos.z, 1.3f, 1.8f, 1.3f, emissive = 0.95f)
            }
        }
    }

    private fun drawPlatform(p: Platform, t: Float) {
        val by = p.y + p.bumpOffset
        val shakeX = if (p.crumbling) sin(t * 52f) * 0.14f else 0f
        when (p.type) {
            PlatformType.GROUND -> {
                drawMesh(cubeMesh, TexId.DIRT, 1f, 1f, 1f, p.x, by - 0.18f, p.z, p.sx - 0.08f, p.sy - 0.36f, p.sz - 0.08f, useTex = 1f, texScaleX = p.sx * 0.25f, texScaleY = p.sy * 0.25f)
                drawMesh(cubeMesh, TexId.GRASS, 1f, 1f, 1f, p.x, by + p.sy * 0.5f - 0.28f, p.z, p.sx + 0.08f, 0.58f, p.sz + 0.08f, useTex = 1f, texScaleX = p.sx * 0.35f, texScaleY = p.sz * 0.35f)
            }
            PlatformType.BRICK -> {
                drawMesh(cubeMesh, TexId.BRICK, 1f, 1f, 1f, p.x, by, p.z, p.sx, p.sy, p.sz, useTex = 1f, texScaleX = (p.sx / 1.4f).coerceAtLeast(1f), texScaleY = (p.sy / 1.4f).coerceAtLeast(1f))
            }
            PlatformType.QUESTION_COIN, PlatformType.QUESTION_MUSHROOM, PlatformType.QUESTION_FIRE -> {
                val tex = if (p.hit) TexId.USED_BLOCK else TexId.QUESTION
                val pulse = if (p.hit) 1f else 1f + sin(t * 5.2f) * 0.025f
                drawMesh(cubeMesh, tex, 1f, 1f, 1f, p.x, by, p.z, p.sx * pulse, p.sy * pulse, p.sz * pulse, useTex = 1f, emissive = if (p.hit) 0f else 0.14f)
            }
            PlatformType.PIPE -> {
                drawMesh(cylMesh, TexId.PIPE, 1f, 1f, 1f, p.x, by - 0.15f, p.z, p.sx * 0.88f, p.sy - 0.2f, p.sz * 0.88f, useTex = 1f)
                drawMesh(cylMesh, TexId.PIPE, 1f, 1f, 1f, p.x, by + p.sy * 0.5f - 0.28f, p.z, p.sx * 1.08f, 0.56f, p.sz * 1.08f, useTex = 1f)
                drawMesh(cylMesh, TexId.WHITE, 0.05f, 0.12f, 0.05f, p.x, by + p.sy * 0.5f + 0.01f, p.z, p.sx * 0.82f, 0.04f, p.sz * 0.82f)
            }
            PlatformType.STONE -> {
                drawMesh(cubeMesh, TexId.STONE, 1f, 1f, 1f, p.x, by, p.z, p.sx, p.sy, p.sz, useTex = 1f, texScaleX = p.sx * 0.3f, texScaleY = p.sz * 0.3f)
            }
            PlatformType.CASTLE_TILE -> {
                drawMesh(cubeMesh, TexId.CASTLE_TILE, 1f, 1f, 1f, p.x, by, p.z, p.sx, p.sy, p.sz, useTex = 1f, texScaleX = p.sx * 0.25f, texScaleY = p.sz * 0.25f)
            }
            PlatformType.MOVING -> {
                drawMesh(cubeMesh, TexId.GOLD, 1f, 1f, 1f, p.x, by, p.z, p.sx, p.sy, p.sz, useTex = 1f)
                drawMesh(cubeMesh, TexId.WHITE, 0.2f, 0.72f, 1f, p.x, by - 0.08f, p.z, p.sx * 0.85f, p.sy * 0.6f, p.sz * 0.85f, emissive = 0.25f)
            }
            PlatformType.CRUMBLE -> {
                drawMesh(cubeMesh, TexId.CRUMBLE, 1f, if (p.crumbling) 0.75f else 1f, if (p.crumbling) 0.65f else 1f, p.x + shakeX, by, p.z, p.sx, p.sy, p.sz, useTex = 1f)
            }
            PlatformType.WOOD, PlatformType.BRIDGE -> {
                drawMesh(cubeMesh, TexId.WOOD, 1f, 1f, 1f, p.x, by, p.z, p.sx, p.sy, p.sz, useTex = 1f, texScaleX = p.sx * 0.35f, texScaleY = p.sz * 0.35f)
            }
            PlatformType.GOLD_TRIM -> {
                drawMesh(cubeMesh, TexId.GOLD, 1f, 1f, 1f, p.x, by, p.z, p.sx, p.sy, p.sz, useTex = 1f, emissive = 0.1f)
            }
            PlatformType.USED_BLOCK -> {
                drawMesh(cubeMesh, TexId.USED_BLOCK, 1f, 1f, 1f, p.x, by, p.z, p.sx, p.sy, p.sz, useTex = 1f)
            }
        }
    }

    private fun drawSpring(s: SpringPad) {
        val h = 0.55f - s.compressTimer * 0.28f
        drawMesh(cylMesh, TexId.GOLD, 1f, 1f, 1f, s.x, s.y + h * 0.4f, s.z, 1.35f, h * 0.7f, 1.35f, useTex = 1f)
        drawMesh(cylMesh, TexId.WHITE, 0.95f, 0.22f, 0.18f, s.x, s.y + h, s.z, 1.65f, 0.28f, 1.65f, emissive = 0.18f)
        drawMesh(starMesh, TexId.GOLD, 1f, 0.92f, 0.2f, s.x, s.y + h + 0.17f, s.z, 0.7f, 0.7f, 0.7f, rotX = 90f, emissive = 0.4f)
    }

    private fun drawCheckpoint(cp: Checkpoint, t: Float) {
        drawMesh(cylMesh, TexId.STONE, 0.85f, 0.85f, 0.9f, cp.x, cp.y + 1.55f, cp.z, 0.18f, 3.1f, 0.18f)
        val colR = if (cp.activated) 0.15f else 0.95f
        val colG = if (cp.activated) 0.92f else 0.25f
        val colB = if (cp.activated) 0.35f else 0.22f
        val wave = sin(t * 6f) * 8f
        drawMesh(cubeMesh, TexId.CHECKER, colR, colG, colB, cp.x + 0.65f, cp.y + 2.55f, cp.z, 1.2f, 0.75f, 0.1f, rotY = wave, useTex = 0f, emissive = 0.25f)
        drawMesh(lowSphereMesh, TexId.GOLD, 1f, 0.88f, 0.15f, cp.x, cp.y + 3.2f, cp.z, 0.42f, 0.42f, 0.42f, emissive = 0.35f)
    }

    private fun drawGoal(g: GoalGate, t: Float) {
        val lockTint = if (g.lockedByBoss) 0.45f else 1f
        if (g.isFlagpole) {
            drawMesh(cubeMesh, TexId.STONE, 1f, 1f, 1f, g.x, g.y + 0.3f, g.z, 1.8f, 0.6f, 1.8f, useTex = 1f)
            drawMesh(cylMesh, TexId.GOLD, lockTint, lockTint, lockTint, g.x, g.y + 4.4f, g.z, 0.24f, 8.2f, 0.24f, useTex = 1f)
            drawMesh(lowSphereMesh, TexId.GOLD, 1f, 0.92f, 0.2f, g.x, g.y + 8.7f, g.z, 0.65f, 0.65f, 0.65f, emissive = 0.45f)
            val flagY = g.y + 7.2f - g.flagProgress * 4.8f
            drawMesh(cubeMesh, TexId.CHECKER, 1f, 1f, 1f, g.x + 1.05f, flagY, g.z, 1.9f, 1.2f, 0.14f, rotY = sin(t * 4f) * 10f, useTex = 1f, emissive = if (g.lockedByBoss) 0f else 0.2f)
        } else {
            drawMesh(cubeMesh, TexId.GOLD, lockTint, lockTint, lockTint, g.x - 2.4f, g.y + 2.4f, g.z, 0.8f, 4.8f, 0.8f, useTex = 1f)
            drawMesh(cubeMesh, TexId.GOLD, lockTint, lockTint, lockTint, g.x + 2.4f, g.y + 2.4f, g.z, 0.8f, 4.8f, 0.8f, useTex = 1f)
            drawMesh(cubeMesh, TexId.GOLD, lockTint, lockTint, lockTint, g.x, g.y + 4.9f, g.z, 5.8f, 0.8f, 0.9f, useTex = 1f)
            if (!g.lockedByBoss) {
                drawMesh(starMesh, TexId.GOLD, 1f, 0.92f, 0.18f, g.x, g.y + 2.6f, g.z, 2.2f, 2.2f, 2.2f, rotY = t * 95f, emissive = 0.72f)
            }
        }
    }

    private fun drawCoin(c: Coin) {
        val bob = sin(c.phase) * 0.14f
        drawMesh(cylMesh, TexId.GOLD, 1f, 0.92f, 0.15f, c.x, c.y + bob, c.z, 0.68f, 0.16f, 0.68f, rotX = 90f, rotY = Math.toDegrees(c.phase.toDouble()).toFloat() * 1.4f, useTex = 1f, emissive = 0.45f)
    }

    private fun drawStar(s: StarCollectible, t: Float) {
        val sz = if (s.isGrandStar) 2.25f else 1.45f
        val bob = sin(t * 3.8f + s.id) * 0.25f
        drawMesh(starMesh, TexId.GOLD, 1f, 0.95f, 0.18f, s.x, s.y + bob, s.z, sz, sz, sz, rotY = t * 110f, emissive = 0.75f)
    }

    private fun drawPowerUp(pu: PowerUp, t: Float) {
        val bob = sin(t * 6f) * 0.08f
        if (pu.type == PowerUpType.MUSHROOM) {
            drawMesh(cylMesh, TexId.WHITE, 1f, 0.92f, 0.82f, pu.x, pu.y + 0.1f + bob, pu.z, 0.48f, 0.42f, 0.48f)
            drawMesh(hemiMesh, TexId.WHITE, 0.96f, 0.18f, 0.16f, pu.x, pu.y + 0.26f + bob, pu.z, 0.88f, 0.72f, 0.88f, emissive = 0.18f)
            drawMesh(lowSphereMesh, TexId.WHITE, 1f, 1f, 1f, pu.x + 0.24f, pu.y + 0.42f + bob, pu.z, 0.24f, 0.24f, 0.24f)
            drawMesh(lowSphereMesh, TexId.WHITE, 1f, 1f, 1f, pu.x - 0.24f, pu.y + 0.42f + bob, pu.z, 0.24f, 0.24f, 0.24f)
        } else {
            drawMesh(cylMesh, TexId.WHITE, 0.2f, 0.82f, 0.25f, pu.x, pu.y + 0.1f, pu.z, 0.16f, 0.55f, 0.16f)
            drawMesh(lowSphereMesh, TexId.WHITE, 1f, 0.92f, 0.2f, pu.x, pu.y + 0.5f + bob, pu.z, 0.5f, 0.5f, 0.5f, emissive = 0.55f)
            for (i in 0..3) {
                val a = t * 5f + i * 1.57f
                drawMesh(lowSphereMesh, TexId.WHITE, 1f, 0.35f, 0.08f, pu.x + cos(a) * 0.32f, pu.y + 0.5f + bob, pu.z + sin(a) * 0.32f, 0.26f, 0.26f, 0.26f, emissive = 0.65f)
            }
        }
    }

    private fun drawHazard(h: Hazard, t: Float) {
        if (h.type == HazardType.FIRE_BAR) {
            drawMesh(cubeMesh, TexId.CASTLE_TILE, 0.3f, 0.3f, 0.35f, h.pivotX, h.pivotY, h.pivotZ, 0.7f, 0.7f, 0.7f)
            for (i in 1..h.count) {
                val dist = (i.toFloat() / h.count) * h.radius
                val fx = h.pivotX + cos(h.angle) * dist
                val fz = h.pivotZ + sin(h.angle) * dist
                val pulse = 0.72f + sin(t * 14f + i) * 0.08f
                drawMesh(lowSphereMesh, TexId.WHITE, 1f, 0.42f, 0.06f, fx, h.pivotY, fz, pulse, pulse, pulse, emissive = 0.92f)
                drawMesh(lowSphereMesh, TexId.WHITE, 1f, 0.9f, 0.25f, fx, h.pivotY, fz, pulse * 0.52f, pulse * 0.52f, pulse * 0.52f, emissive = 1f)
            }
        }
    }

    private fun drawEnemy(e: Enemy, t: Float) {
        val squash = if (!e.alive) 0.25f else 1f
        val yOff = if (!e.alive) -0.15f else 0f
        when (e.type) {
            EnemyType.GLOOMSHROOM, EnemyType.WING_SHROOM -> {
                val wobble = sin(e.animPhase) * 0.1f
                drawMesh(lowSphereMesh, TexId.WHITE, 0.28f, 0.16f, 0.08f, e.x - 0.22f, e.y + 0.16f, e.z, 0.32f, 0.24f * squash, 0.42f)
                drawMesh(lowSphereMesh, TexId.WHITE, 0.28f, 0.16f, 0.08f, e.x + 0.22f, e.y + 0.16f, e.z, 0.32f, 0.24f * squash, 0.42f)
                drawMesh(cylMesh, TexId.WHITE, 0.94f, 0.80f, 0.58f, e.x, e.y + 0.38f * squash + yOff, e.z, 0.56f, 0.44f * squash, 0.56f)
                drawMesh(hemiMesh, TexId.WHITE, 0.58f, 0.28f, 0.12f, e.x, e.y + 0.45f * squash + yOff, e.z, 0.98f, 0.82f * squash, 0.98f, rotZ = wobble * 25f)
                if (e.alive) {
                    drawMesh(lowSphereMesh, TexId.WHITE, 1f, 1f, 1f, e.x - 0.16f, e.y + 0.62f, e.z + 0.36f, 0.18f, 0.24f, 0.14f)
                    drawMesh(lowSphereMesh, TexId.WHITE, 1f, 1f, 1f, e.x + 0.16f, e.y + 0.62f, e.z + 0.36f, 0.18f, 0.24f, 0.14f)
                    drawMesh(lowSphereMesh, TexId.WHITE, 0.08f, 0.08f, 0.1f, e.x - 0.16f, e.y + 0.61f, e.z + 0.43f, 0.09f, 0.12f, 0.09f)
                    drawMesh(lowSphereMesh, TexId.WHITE, 0.08f, 0.08f, 0.1f, e.x + 0.16f, e.y + 0.61f, e.z + 0.43f, 0.09f, 0.12f, 0.09f)
                }
                if (e.type == EnemyType.WING_SHROOM && e.alive) {
                    val flap = sin(t * 14f) * 32f
                    drawMesh(cubeMesh, TexId.WHITE, 1f, 1f, 1f, e.x - 0.65f, e.y + 0.72f, e.z, 0.62f, 0.16f, 0.42f, rotZ = flap)
                    drawMesh(cubeMesh, TexId.WHITE, 1f, 1f, 1f, e.x + 0.65f, e.y + 0.72f, e.z, 0.62f, 0.16f, 0.42f, rotZ = -flap)
                }
            }
            EnemyType.SHELLBACK -> {
                val shellRot = if (e.shellSliding) t * 540f else e.facingYaw
                drawMesh(hemiMesh, TexId.WHITE, 0.14f, 0.76f, 0.28f, e.x, e.y + 0.18f, e.z, 1.0f, 0.92f * squash, 1.0f, rotY = shellRot)
                drawMesh(cylMesh, TexId.WHITE, 0.96f, 0.92f, 0.72f, e.x, e.y + 0.18f, e.z, 1.04f, 0.16f, 1.04f, rotY = shellRot)
                if (!e.shellMode && e.alive) {
                    val rad = Math.toRadians(e.facingYaw.toDouble())
                    val fx = sin(rad).toFloat()
                    val fz = cos(rad).toFloat()
                    drawMesh(lowSphereMesh, TexId.WHITE, 0.98f, 0.84f, 0.42f, e.x + fx * 0.48f, e.y + 0.42f, e.z + fz * 0.48f, 0.42f, 0.44f, 0.42f)
                }
            }
            EnemyType.PIRANHA -> {
                drawMesh(cylMesh, TexId.WHITE, 0.16f, 0.72f, 0.22f, e.x, e.y - 0.55f, e.z, 0.34f, 1.3f, 0.34f)
                drawMesh(sphereMesh, TexId.WHITE, 0.94f, 0.16f, 0.14f, e.x, e.y + 0.25f, e.z, 0.95f, 0.85f, 0.95f)
                drawMesh(lowSphereMesh, TexId.WHITE, 1f, 1f, 1f, e.x + 0.26f, e.y + 0.45f, e.z + 0.2f, 0.24f, 0.24f, 0.24f)
                drawMesh(lowSphereMesh, TexId.WHITE, 1f, 1f, 1f, e.x - 0.26f, e.y + 0.45f, e.z + 0.2f, 0.24f, 0.24f, 0.24f)
                drawMesh(cubeMesh, TexId.WHITE, 1f, 1f, 1f, e.x, e.y + 0.25f, e.z + 0.38f, 0.65f, 0.16f, 0.26f)
            }
        }
    }

    private fun drawBoss(b: BossState, t: Float) {
        val flash = b.flashTimer > 0f && ((t * 22f).toInt() % 2 == 0)
        val sc = b.scale * (if (b.defeated) (1f - b.defeatedTimer * 0.6f).coerceAtLeast(0.05f) else 1f)
        val crouch = if (b.phase == BossPhase.TELEGRAPH_JUMP) 0.72f else 1f
        val rad = Math.toRadians(b.facingYaw.toDouble())
        val fx = sin(rad).toFloat()
        val fz = cos(rad).toFloat()

        val shellR = when {
            flash -> 1f
            b.rageMode -> 0.85f
            b.kind == BossKind.GIANT_SHROOM -> 0.56f
            b.kind == BossKind.SKY_CAPTAIN -> 0.18f
            else -> 0.14f
        }
        val shellG = when {
            flash -> 1f
            b.rageMode -> 0.18f
            b.kind == BossKind.GIANT_SHROOM -> 0.18f
            b.kind == BossKind.SKY_CAPTAIN -> 0.45f
            else -> 0.52f
        }
        val shellB = when {
            flash -> 1f
            b.rageMode -> 0.14f
            b.kind == BossKind.GIANT_SHROOM -> 0.62f
            b.kind == BossKind.SKY_CAPTAIN -> 0.92f
            else -> 0.20f
        }

        val walkBob = sin(t * 7f) * 0.12f * sc
        drawMesh(lowSphereMesh, TexId.WHITE, 0.95f, 0.75f, 0.32f, b.x - 0.36f * sc, b.y + 0.22f * sc + walkBob.coerceAtLeast(0f), b.z, 0.42f * sc, 0.32f * sc, 0.52f * sc, rotY = b.facingYaw)
        drawMesh(lowSphereMesh, TexId.WHITE, 0.95f, 0.75f, 0.32f, b.x + 0.36f * sc, b.y + 0.22f * sc + (-walkBob).coerceAtLeast(0f), b.z, 0.42f * sc, 0.32f * sc, 0.52f * sc, rotY = b.facingYaw)

        drawMesh(hemiMesh, TexId.WHITE, shellR, shellG, shellB, b.x, b.y + 0.24f * sc, b.z, 1.25f * sc, 1.15f * sc * crouch, 1.25f * sc, rotY = b.facingYaw, emissive = if (b.rageMode) 0.22f else 0.05f)
        drawMesh(cylMesh, TexId.GOLD, 1f, 0.88f, 0.22f, b.x, b.y + 0.28f * sc, b.z, 1.28f * sc, 0.18f * sc, 1.28f * sc, useTex = 1f)

        if (b.kind != BossKind.GIANT_SHROOM) {
            for (i in 0..4) {
                val a = (i / 5f) * 6.28f + rad.toFloat()
                drawMesh(coneMesh, TexId.WHITE, 1f, 0.96f, 0.88f, b.x + cos(a) * 0.42f * sc, b.y + 0.82f * sc * crouch, b.z + sin(a) * 0.42f * sc, 0.22f * sc, 0.38f * sc, 0.22f * sc)
            }
        }

        val hx = b.x + fx * 0.52f * sc
        val hz = b.z + fz * 0.52f * sc
        val hy = b.y + 0.68f * sc * crouch
        drawMesh(sphereMesh, TexId.WHITE, 0.96f, 0.78f, 0.34f, hx, hy, hz, 0.68f * sc, 0.62f * sc, 0.68f * sc)
        val rx = cos(rad).toFloat()
        val rz = -sin(rad).toFloat()
        drawMesh(lowSphereMesh, TexId.WHITE, 1f, 0.95f, 0.2f, hx + fx * 0.28f * sc + rx * 0.16f * sc, hy + 0.08f * sc, hz + fz * 0.28f * sc + rz * 0.16f * sc, 0.16f * sc, 0.18f * sc, 0.16f * sc, emissive = 0.85f)
        drawMesh(lowSphereMesh, TexId.WHITE, 1f, 0.95f, 0.2f, hx + fx * 0.28f * sc - rx * 0.16f * sc, hy + 0.08f * sc, hz + fz * 0.28f * sc - rz * 0.16f * sc, 0.16f * sc, 0.18f * sc, 0.16f * sc, emissive = 0.85f)

        drawMesh(cylMesh, TexId.GOLD, 1f, 0.88f, 0.15f, hx, hy + 0.36f * sc, hz, 0.44f * sc, 0.22f * sc, 0.44f * sc, useTex = 1f, emissive = 0.38f)

        if (b.phase == BossPhase.STUNNED) {
            for (i in 0..2) {
                val a = t * 5.2f + i * 2.094f
                drawMesh(starMesh, TexId.GOLD, 1f, 0.95f, 0.2f, b.x + cos(a) * 0.95f * sc, b.y + 1.48f * sc, b.z + sin(a) * 0.95f * sc, 0.55f, 0.55f, 0.55f, rotY = t * 240f, emissive = 0.85f)
            }
            val arrowBob = sin(t * 9f) * 0.35f
            drawMesh(coneMesh, TexId.GOLD, 1f, 0.92f, 0.1f, b.x, b.y + 2.35f * sc + arrowBob, b.z, 0.9f, 1.1f, 0.9f, rotX = 180f, emissive = 0.9f)
        }
    }

    private fun drawPlayer(p: PlayerState, t: Float) {
        if (p.invulnTimer > 0f && ((t * 18f).toInt() % 2 == 0)) return

        val yaw = p.facingYaw + (if (p.spinTimer > 0f) p.spinTimer * 1800f else 0f)
        val rad = Math.toRadians(yaw.toDouble())
        val fx = sin(rad).toFloat()
        val fz = cos(rad).toFloat()
        val rx = cos(rad).toFloat()
        val rz = -sin(rad).toFloat()

        val sy = p.scaleY * (if (p.powerForm == PowerForm.SMALL) 0.82f else 1.0f)
        val sxz = p.scaleXZ * (if (p.powerForm == PowerForm.SMALL) 0.86f else 1.0f)

        val shirtR = if (p.powerForm == PowerForm.FIRE) 1f else 0.92f
        val shirtG = if (p.powerForm == PowerForm.FIRE) 0.96f else 0.14f
        val shirtB = if (p.powerForm == PowerForm.FIRE) 0.96f else 0.14f

        val overallR = if (p.powerForm == PowerForm.FIRE) 0.94f else 0.12f
        val overallG = if (p.powerForm == PowerForm.FIRE) 0.14f else 0.34f
        val overallB = if (p.powerForm == PowerForm.FIRE) 0.14f else 0.88f

        val speed = hypot(p.vx, p.vz)
        val swing = if (p.grounded && speed > 0.5f) sin(p.walkCycle) * 0.24f else 0.14f
        val flipOffset = if (p.spinFlipAngle > 0f) sin(Math.toRadians(p.spinFlipAngle.toDouble())).toFloat() * 0.22f else 0f

        val baseY = p.y + flipOffset

        drawMesh(lowSphereMesh, TexId.WHITE, 0.38f, 0.20f, 0.08f, p.x - rx * 0.18f * sxz + fx * swing, baseY + 0.14f * sy, p.z - rz * 0.18f * sxz + fz * swing, 0.28f * sxz, 0.24f * sy, 0.42f * sxz, rotY = yaw)
        drawMesh(lowSphereMesh, TexId.WHITE, 0.38f, 0.20f, 0.08f, p.x + rx * 0.18f * sxz - fx * swing, baseY + 0.14f * sy, p.z + rz * 0.18f * sxz - fz * swing, 0.28f * sxz, 0.24f * sy, 0.42f * sxz, rotY = yaw)

        drawMesh(cylMesh, TexId.WHITE, overallR, overallG, overallB, p.x, baseY + 0.52f * sy, p.z, 0.56f * sxz, 0.54f * sy, 0.50f * sxz, rotY = yaw)
        drawMesh(lowSphereMesh, TexId.GOLD, 1f, 0.9f, 0.1f, p.x + fx * 0.25f * sxz + rx * 0.14f * sxz, baseY + 0.62f * sy, p.z + fz * 0.25f * sxz + rz * 0.14f * sxz, 0.11f, 0.11f, 0.11f, emissive = 0.25f)
        drawMesh(lowSphereMesh, TexId.GOLD, 1f, 0.9f, 0.1f, p.x + fx * 0.25f * sxz - rx * 0.14f * sxz, baseY + 0.62f * sy, p.z + fz * 0.25f * sxz - rz * 0.14f * sxz, 0.11f, 0.11f, 0.11f, emissive = 0.25f)

        drawMesh(sphereMesh, TexId.WHITE, shirtR, shirtG, shirtB, p.x, baseY + 0.72f * sy, p.z, 0.62f * sxz, 0.42f * sy, 0.52f * sxz)

        val armLift = if (!p.grounded) 0.26f else -swing * 0.8f
        drawMesh(lowSphereMesh, TexId.WHITE, 1f, 1f, 1f, p.x - rx * 0.40f * sxz - fx * swing * 0.6f, baseY + (0.68f + armLift) * sy, p.z - rz * 0.40f * sxz - fz * swing * 0.6f, 0.24f * sxz, 0.24f * sy, 0.24f * sxz)
        drawMesh(lowSphereMesh, TexId.WHITE, 1f, 1f, 1f, p.x + rx * 0.40f * sxz + fx * swing * 0.6f, baseY + (0.68f + armLift) * sy, p.z + rz * 0.40f * sxz + fz * swing * 0.6f, 0.24f * sxz, 0.24f * sy, 0.24f * sxz)

        drawMesh(sphereMesh, TexId.WHITE, 1f, 0.82f, 0.66f, p.x, baseY + 1.08f * sy, p.z, 0.60f * sxz, 0.58f * sy, 0.60f * sxz)
        drawMesh(lowSphereMesh, TexId.WHITE, 0.98f, 0.72f, 0.56f, p.x + fx * 0.30f * sxz, baseY + 1.05f * sy, p.z + fz * 0.30f * sxz, 0.19f * sxz, 0.17f * sy, 0.19f * sxz)
        drawMesh(cubeMesh, TexId.WHITE, 0.28f, 0.15f, 0.06f, p.x + fx * 0.26f * sxz, baseY + 0.98f * sy, p.z + fz * 0.26f * sxz, 0.34f * sxz, 0.10f * sy, 0.12f * sxz, rotY = yaw)
        drawMesh(lowSphereMesh, TexId.WHITE, 0.08f, 0.12f, 0.18f, p.x + fx * 0.24f * sxz + rx * 0.12f * sxz, baseY + 1.15f * sy, p.z + fz * 0.24f * sxz + rz * 0.12f * sxz, 0.08f, 0.12f, 0.08f)
        drawMesh(lowSphereMesh, TexId.WHITE, 0.08f, 0.12f, 0.18f, p.x + fx * 0.24f * sxz - rx * 0.12f * sxz, baseY + 1.15f * sy, p.z + fz * 0.24f * sxz - rz * 0.12f * sxz, 0.08f, 0.12f, 0.08f)

        drawMesh(hemiMesh, TexId.WHITE, shirtR, shirtG, shirtB, p.x, baseY + 1.18f * sy, p.z, 0.68f * sxz, 0.58f * sy, 0.68f * sxz, rotY = yaw)
        drawMesh(cubeMesh, TexId.WHITE, shirtR, shirtG, shirtB, p.x + fx * 0.26f * sxz, baseY + 1.22f * sy, p.z + fz * 0.26f * sxz, 0.54f * sxz, 0.08f * sy, 0.34f * sxz, rotY = yaw)
        drawMesh(lowSphereMesh, TexId.WHITE, 1f, 0.96f, 0.9f, p.x + fx * 0.28f * sxz, baseY + 1.36f * sy, p.z + fz * 0.28f * sxz, 0.22f * sxz, 0.20f * sy, 0.14f * sxz, emissive = 0.22f)
    }

    private fun drawFireball(fb: Fireball, t: Float) {
        val colG = if (fb.fromPlayer) 0.52f else 0.22f
        val colB = if (fb.fromPlayer) 0.08f else 0.05f
        val sz = if (fb.fromPlayer) 0.46f else 0.72f
        drawMesh(lowSphereMesh, TexId.WHITE, 1f, colG, colB, fb.x, fb.y, fb.z, sz, sz, sz, rotY = t * 400f, emissive = 0.95f)
    }

    private fun drawShockwave(sw: Shockwave) {
        val alpha = (1f - sw.radius / sw.maxRadius).coerceIn(0f, 1f) * 0.85f
        val sz = sw.radius * 2f
        drawMesh(ringMesh, TexId.WHITE, sw.color[0], sw.color[1], sw.color[2], sw.x, sw.y, sw.z, sz, 1f, sz, emissive = 0.95f, alpha = alpha)
    }

    private fun drawParticle(pt: Particle) {
        val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
        drawMesh(cubeMesh, TexId.WHITE, pt.r, pt.g, pt.b, pt.x, pt.y, pt.z, pt.size, pt.size, pt.size, rotX = pt.life * 320f, rotY = pt.life * 260f, emissive = 0.65f, alpha = alpha)
    }

    private fun drawGroundShadows() {
        findGroundYBelow(engine.player.x, engine.player.y + 0.3f, engine.player.z)?.let { gy ->
            val height = (engine.player.y - gy).coerceAtLeast(0f)
            val s = (1.15f - height * 0.08f).coerceIn(0.4f, 1.15f)
            val alpha = (0.48f - height * 0.04f).coerceIn(0.14f, 0.48f)
            drawMesh(shadowDisc, TexId.WHITE, 0f, 0f, 0f, engine.player.x, gy + 0.03f, engine.player.z, s, 1f, s, alpha = alpha)
        }
        for (e in engine.level.enemies) {
            if (!e.alive || e.type == EnemyType.PIRANHA || !isNear(e.x, e.z, 55f)) continue
            findGroundYBelow(e.x, e.y + 0.4f, e.z)?.let { gy ->
                drawMesh(shadowDisc, TexId.WHITE, 0f, 0f, 0f, e.x, gy + 0.03f, e.z, 1.05f, 1f, 1.05f, alpha = 0.36f)
            }
        }
        engine.level.boss?.let { b ->
            if (!b.defeated) {
                val h = (b.y - b.groundY).coerceAtLeast(0f)
                val s = (b.scale * 1.45f) * (1f + h * 0.04f)
                drawMesh(shadowDisc, TexId.WHITE, 0f, 0f, 0f, b.x, b.groundY + 0.04f, b.z, s, 1f, s, alpha = 0.50f)
            }
        }
    }

    private fun findGroundYBelow(x: Float, y: Float, z: Float): Float? {
        var best: Float? = null
        for (p in engine.level.platforms) {
            if (!p.active) continue
            val top = p.y + p.sy * 0.5f
            if (top <= y + 0.1f &&
                x >= p.x - p.sx * 0.5f && x <= p.x + p.sx * 0.5f &&
                z >= p.z - p.sz * 0.5f && z <= p.z + p.sz * 0.5f
            ) {
                if (best == null || top > best) best = top
            }
        }
        return best
    }
}
