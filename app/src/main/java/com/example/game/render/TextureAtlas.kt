package com.example.game.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.opengl.GLES20
import android.opengl.GLUtils

enum class TexId {
    WHITE,
    GRASS,
    DIRT,
    BRICK,
    QUESTION,
    USED_BLOCK,
    PIPE,
    STONE,
    CASTLE_TILE,
    LAVA,
    WOOD,
    CRUMBLE,
    CHECKER,
    GOLD
}

class TextureAtlas {
    private val handles = mutableMapOf<TexId, Int>()

    fun init() {
        handles.clear()
        handles[TexId.WHITE] = upload(makeSolid(Color.WHITE))
        handles[TexId.GRASS] = upload(makeGrassTexture())
        handles[TexId.DIRT] = upload(makeDirtTexture())
        handles[TexId.BRICK] = upload(makeBrickTexture())
        handles[TexId.QUESTION] = upload(makeQuestionTexture())
        handles[TexId.USED_BLOCK] = upload(makeUsedBlockTexture())
        handles[TexId.PIPE] = upload(makePipeTexture())
        handles[TexId.STONE] = upload(makeStoneTexture())
        handles[TexId.CASTLE_TILE] = upload(makeCastleTileTexture())
        handles[TexId.LAVA] = upload(makeLavaTexture())
        handles[TexId.WOOD] = upload(makeWoodTexture())
        handles[TexId.CRUMBLE] = upload(makeCrumbleTexture())
        handles[TexId.CHECKER] = upload(makeCheckerTexture())
        handles[TexId.GOLD] = upload(makeGoldTexture())
    }

    fun get(id: TexId): Int = handles[id] ?: handles[TexId.WHITE] ?: 0

    private fun upload(bitmap: Bitmap): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bitmap.recycle()
        return id
    }

    private fun makeSolid(color: Int): Bitmap =
        Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    private fun makeGrassTexture(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val cell = size / 2f
        p.color = Color.rgb(66, 198, 72)
        c.drawRect(0f, 0f, cell, cell, p)
        c.drawRect(cell, cell, size.toFloat(), size.toFloat(), p)
        p.color = Color.rgb(52, 174, 60)
        c.drawRect(cell, 0f, size.toFloat(), cell, p)
        c.drawRect(0f, cell, cell, size.toFloat(), p)
        // Subtle clover/blade specks
        p.color = Color.rgb(108, 224, 98)
        val specks = arrayOf(16f to 20f, 44f to 48f, 84f to 22f, 108f to 92f, 28f to 100f, 76f to 76f)
        for ((sx, sy) in specks) c.drawCircle(sx, sy, 3.2f, p)
        return bmp
    }

    private fun makeDirtTexture(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(168, 106, 56))
        val p = Paint()
        p.color = Color.rgb(138, 82, 42)
        for (y in 0 until 4) {
            for (x in 0 until 4) {
                if ((x + y) % 2 == 0) {
                    c.drawRect(x * 32f + 3f, y * 32f + 3f, x * 32f + 29f, y * 32f + 29f, p)
                }
            }
        }
        p.color = Color.rgb(196, 132, 74)
        c.drawRect(12f, 18f, 34f, 28f, p)
        c.drawRect(78f, 52f, 104f, 64f, p)
        c.drawRect(22f, 94f, 48f, 104f, p)
        return bmp
    }

    private fun makeBrickTexture(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(72, 34, 22))
        val brick = Paint().apply { color = Color.rgb(198, 88, 48) }
        val hi = Paint().apply { color = Color.rgb(226, 118, 72) }
        val sh = Paint().apply { color = Color.rgb(142, 54, 28) }
        val rows = 4
        val rh = size / rows.toFloat()
        for (r in 0 until rows) {
            val y0 = r * rh + 3f
            val y1 = (r + 1) * rh - 3f
            val offset = if (r % 2 == 0) 0f else 32f
            for (col in -1..2) {
                val x0 = col * 64f + offset + 3f
                val x1 = x0 + 58f
                c.drawRect(x0, y0, x1, y1, brick)
                c.drawRect(x0, y0, x1, y0 + 5f, hi)
                c.drawRect(x0, y1 - 4f, x1, y1, sh)
            }
        }
        return bmp
    }

    private fun makeQuestionTexture(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(164, 96, 12))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(255, 200, 32)
        c.drawRoundRect(RectF(6f, 6f, 122f, 122f), 14f, 14f, p)
        p.color = Color.rgb(255, 224, 90)
        c.drawRoundRect(RectF(12f, 12f, 116f, 108f), 10f, 10f, p)
        p.color = Color.rgb(245, 178, 18)
        c.drawRoundRect(RectF(16f, 16f, 112f, 112f), 8f, 8f, p)
        // Corner rivets
        p.color = Color.rgb(138, 74, 8)
        for ((rx, ry) in arrayOf(22f to 22f, 106f to 22f, 22f to 106f, 106f to 106f)) {
            c.drawCircle(rx, ry, 5f, p)
        }
        // Bold ? mark with drop shadow
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 86f
            isFakeBoldText = true
        }
        textPaint.color = Color.rgb(130, 62, 6)
        c.drawText("?", 68f, 96f, textPaint)
        textPaint.color = Color.rgb(255, 252, 232)
        c.drawText("?", 64f, 92f, textPaint)
        return bmp
    }

    private fun makeUsedBlockTexture(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(92, 66, 48))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(154, 112, 76)
        c.drawRoundRect(RectF(8f, 8f, 120f, 120f), 12f, 12f, p)
        p.color = Color.rgb(122, 86, 58)
        c.drawRoundRect(RectF(18f, 18f, 110f, 110f), 8f, 8f, p)
        p.color = Color.rgb(74, 50, 34)
        for ((rx, ry) in arrayOf(24f to 24f, 104f to 24f, 24f to 104f, 104f to 104f)) {
            c.drawCircle(rx, ry, 4.5f, p)
        }
        return bmp
    }

    private fun makePipeTexture(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        for (x in 0 until size) {
            val t = x / size.toFloat()
            val highlight = kotlin.math.sin(t * kotlin.math.PI * 2.0 + 0.6).toFloat()
            val r = (24 + (highlight * 0.5f + 0.5f) * 62).toInt().coerceIn(0, 255)
            val g = (138 + (highlight * 0.5f + 0.5f) * 96).toInt().coerceIn(0, 255)
            val b = (36 + (highlight * 0.5f + 0.5f) * 44).toInt().coerceIn(0, 255)
            p.color = Color.rgb(r, g, b)
            c.drawLine(x.toFloat(), 0f, x.toFloat(), size.toFloat(), p)
        }
        // Bright specular stripe
        p.color = Color.argb(110, 210, 255, 200)
        c.drawRect(24f, 0f, 38f, size.toFloat(), p)
        return bmp
    }

    private fun makeStoneTexture(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(212, 204, 186))
        val p = Paint()
        p.color = Color.rgb(186, 176, 156)
        c.drawRect(4f, 4f, 60f, 60f, p)
        c.drawRect(68f, 68f, 124f, 124f, p)
        p.color = Color.rgb(232, 224, 208)
        c.drawRect(68f, 4f, 124f, 60f, p)
        c.drawRect(4f, 68f, 60f, 124f, p)
        return bmp
    }

    private fun makeCastleTileTexture(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(36, 32, 42))
        val p = Paint()
        p.color = Color.rgb(78, 72, 88)
        c.drawRect(4f, 4f, 60f, 60f, p)
        c.drawRect(68f, 4f, 124f, 60f, p)
        c.drawRect(4f, 68f, 60f, 124f, p)
        c.drawRect(68f, 68f, 124f, 124f, p)
        p.color = Color.rgb(98, 90, 108)
        c.drawRect(4f, 4f, 60f, 12f, p)
        c.drawRect(68f, 68f, 124f, 76f, p)
        // Subtle glowing ember seams
        p.color = Color.argb(90, 255, 110, 30)
        c.drawRect(0f, 62f, 128f, 66f, p)
        return bmp
    }

    private fun makeLavaTexture(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(218, 52, 12))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(255, 134, 18)
        for ((x, y, r) in arrayOf(
            Triple(26f, 28f, 22f),
            Triple(92f, 40f, 28f),
            Triple(54f, 96f, 30f),
            Triple(108f, 104f, 18f)
        )) {
            c.drawCircle(x, y, r, p)
        }
        p.color = Color.rgb(255, 222, 74)
        c.drawCircle(26f, 28f, 9f, p)
        c.drawCircle(92f, 40f, 12f, p)
        c.drawCircle(54f, 96f, 14f, p)
        return bmp
    }

    private fun makeWoodTexture(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(168, 104, 48))
        val p = Paint()
        for (i in 0 until 4) {
            p.color = if (i % 2 == 0) Color.rgb(188, 120, 56) else Color.rgb(154, 92, 42)
            c.drawRect(0f, i * 32f + 2f, 128f, (i + 1) * 32f - 2f, p)
            p.color = Color.rgb(92, 50, 20)
            c.drawRect(0f, (i + 1) * 32f - 2f, 128f, (i + 1) * 32f, p)
        }
        return bmp
    }

    private fun makeCrumbleTexture(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(220, 186, 118))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(122, 86, 38)
            strokeWidth = 6f
            style = Paint.Style.STROKE
        }
        c.drawRect(5f, 5f, 123f, 123f, p)
        c.drawLine(14f, 14f, 64f, 58f, p)
        c.drawLine(64f, 58f, 112f, 38f, p)
        c.drawLine(64f, 58f, 44f, 112f, p)
        c.drawLine(72f, 76f, 114f, 110f, p)
        return bmp
    }

    private fun makeCheckerTexture(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val cell = size / 4f
        for (y in 0 until 4) {
            for (x in 0 until 4) {
                p.color = if ((x + y) % 2 == 0) Color.WHITE else Color.rgb(28, 32, 42)
                c.drawRect(x * cell, y * cell, (x + 1) * cell, (y + 1) * cell, p)
            }
        }
        return bmp
    }

    private fun makeGoldTexture(): Bitmap {
        val size = 64
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(255, 204, 34))
        val p = Paint()
        p.color = Color.rgb(255, 238, 120)
        c.drawRect(6f, 6f, 58f, 22f, p)
        p.color = Color.rgb(220, 144, 10)
        c.drawRect(6f, 46f, 58f, 58f, p)
        return bmp
    }
}
