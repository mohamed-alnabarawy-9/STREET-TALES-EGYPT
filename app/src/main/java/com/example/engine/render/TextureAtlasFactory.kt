package com.example.engine.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLUtils
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.SignType
import kotlin.random.Random

import java.util.concurrent.ConcurrentLinkedQueue

class TextureBundle(private val context: Context, startDelayMs: Long = 250L) {
    @Volatile var asphalt: Int = 0; private set
    @Volatile var sidewalk: Int = 0; private set
    @Volatile var plazaTile: Int = 0; private set
    @Volatile var sandstoneFacade: Int = 0; private set
    @Volatile var shaabiBrickFacade: Int = 0; private set
    @Volatile var coastalFacade: Int = 0; private set
    @Volatile var mosqueAblaq: Int = 0; private set
    @Volatile var orientalRug: Int = 0; private set
    @Volatile var tvScreen: Int = 0; private set
    @Volatile var grass: Int = 0; private set
    @Volatile var signs: Map<SignType, Int> = emptyMap(); private set

    private val allIds = mutableListOf<Int>()
    private val pendingUploads = ConcurrentLinkedQueue<PendingTexture>()
    @Volatile private var released = false
    private val bakerThread: Thread

    private data class PendingTexture(val key: String, val bitmap: Bitmap, val signType: SignType? = null)

    private val arabicBold: Typeface by lazy {
        runCatching { ResourcesCompat.getFont(context, R.font.cairo) }.getOrNull() ?: Typeface.DEFAULT_BOLD
    }

    init {
        // Bake procedural Bitmaps off the GL/UI thread after initial window sync completes so cold launch never stalls.
        bakerThread = Thread({
            if (startDelayMs > 0L) {
                try {
                    Thread.sleep(startDelayMs)
                } catch (_: InterruptedException) {
                    return@Thread
                }
            }
            if (released) return@Thread
            enqueue("asphalt", bakeAsphalt())
            if (released) return@Thread
            enqueue("sidewalk", bakeSidewalk())
            if (released) return@Thread
            enqueue("plazaTile", bakePlazaTile())
            if (released) return@Thread
            enqueue("sandstoneFacade", bakeFacade(Color.rgb(206, 182, 146), Color.rgb(154, 126, 92), false, 4))
            if (released) return@Thread
            enqueue("shaabiBrickFacade", bakeFacade(Color.rgb(168, 92, 62), Color.rgb(112, 56, 38), true, 4))
            if (released) return@Thread
            enqueue("coastalFacade", bakeFacade(Color.rgb(225, 214, 194), Color.rgb(180, 155, 128), false, 5))
            if (released) return@Thread
            enqueue("mosqueAblaq", bakeMosqueAblaq())
            if (released) return@Thread
            enqueue("orientalRug", bakeOrientalRug())
            if (released) return@Thread
            enqueue("tvScreen", bakeTvScreen())
            if (released) return@Thread
            enqueue("grass", bakeGrass())

            enqueueSign(SignType.CAFE_EL_BARAKA, "قهوة البركة", "شاي بالنعناع · قهوة ع الفحم · رايقة", "#103D2D", "#F4B942", "#FAF3E0")
            enqueueSign(SignType.BAKERY_EL_SAADA, "مخبز ومطعم السعادة", "فول · طعمية · عيش بلدي سخن", "#D4A024", "#3E1E0E", "#2A1508")
            enqueueSign(SignType.PHARMACY_EL_NOUR, "صيدلية النور", "خدمة ٢٤ ساعة ☾", "#F7F7F7", "#C62828", "#1D3557")
            enqueueSign(SignType.GROCERY_ABU_MOHAMED, "بقالة أبو محمد", "تموين · ألبان · طلبات البيت", "#9E1F24", "#FFD166", "#FFFFFF")
            enqueueSign(SignType.WORKSHOP_HASSAN, "ورشة الأسطى حسن", "ميكانيكا · كاوتش · توك توك", "#183B5E", "#F4A261", "#FFFFFF")
            enqueueSign(SignType.CLOTHES_FARID, "الحاج فريد للملابس", "أحدث الموديلات والجلابية المصرية", "#5E1728", "#F4B942", "#FAF3E0")
            enqueueSign(SignType.GAS_NILE, "محطة وقود النيل", "بنزين · زيت · غسيل سيارات", "#0F5B47", "#F2C94C", "#FFFFFF")
            enqueueSign(SignType.MARKET_KHAN, "سوق خان الخليلي", "تحف · نحاس · فوانيس مصرية", "#6E2318", "#FFD166", "#FFF5E1")
            enqueueSign(SignType.PLAYER_HOME, "عمارة النور - شقتك", "اضغط دخول لترتيب البيت والراحة", "#1B2838", "#F4B942", "#FAF3E0")
        }, "HekayatTextureBaker").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
            start()
        }
    }

    private fun enqueue(key: String, bmp: Bitmap) {
        if (released) {
            bmp.recycle()
            return
        }
        pendingUploads.add(PendingTexture(key, bmp))
    }

    private fun enqueueSign(type: SignType, title: String, subtitle: String, bg: String, border: String, sub: String) {
        if (released) return
        pendingUploads.add(PendingTexture(type.name, bakeSign(title, subtitle, bg, border, sub), signType = type))
    }

    /** Uploads a small batch of baked textures per GL frame to prevent stalling SurfaceSyncGroup. */
    fun uploadPendingBatch(maxCount: Int = 2) {
        var uploaded = 0
        while (uploaded < maxCount) {
            val item = pendingUploads.poll() ?: break
            val id = upload(item.bitmap)
            when (item.key) {
                "asphalt" -> asphalt = id
                "sidewalk" -> sidewalk = id
                "plazaTile" -> plazaTile = id
                "sandstoneFacade" -> sandstoneFacade = id
                "shaabiBrickFacade" -> shaabiBrickFacade = id
                "coastalFacade" -> coastalFacade = id
                "mosqueAblaq" -> mosqueAblaq = id
                "orientalRug" -> orientalRug = id
                "tvScreen" -> tvScreen = id
                "grass" -> grass = id
                else -> item.signType?.let { st ->
                    signs = signs + (st to id)
                }
            }
            uploaded++
        }
    }

    private fun upload(bmp: Bitmap): Int {
        val id = IntArray(1)
        GLES20.glGenTextures(1, id, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        bmp.recycle()
        allIds += id[0]
        return id[0]
    }

    fun release(deleteGl: Boolean = true) {
        released = true
        bakerThread.interrupt()
        while (true) {
            val p = pendingUploads.poll() ?: break
            p.bitmap.recycle()
        }
        if (deleteGl && allIds.isNotEmpty()) {
            GLES20.glDeleteTextures(allIds.size, allIds.toIntArray(), 0)
        }
        allIds.clear()
    }

    private fun bakeAsphalt(): Bitmap {
        val b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(Color.rgb(52, 55, 60))
        val p = Paint()
        val rng = Random(42)
        for (i in 0 until 1200) {
            val v = rng.nextInt(32, 84)
            p.color = Color.argb(120, v, v, v + 2)
            val x = rng.nextFloat() * 256f
            val y = rng.nextFloat() * 256f
            c.drawRect(x, y, x + 2f, y + 2f, p)
        }
        // Subtle weathered crack lines
        p.color = Color.argb(55, 25, 27, 30)
        p.strokeWidth = 1.5f
        c.drawLine(40f, 0f, 52f, 128f, p)
        c.drawLine(190f, 80f, 205f, 256f, p)
        return b
    }

    private fun bakeSidewalk(): Bitmap {
        val b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(Color.rgb(184, 173, 152))
        val p = Paint()
        val rng = Random(7)
        val cell = 32
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val shift = rng.nextInt(-14, 14)
                p.color = Color.rgb(
                    (182 + shift).coerceIn(120, 220),
                    (170 + shift).coerceIn(115, 210),
                    (148 + shift).coerceIn(100, 195)
                )
                c.drawRect(x * cell + 1f, y * cell + 1f, (x + 1) * cell - 1f, (y + 1) * cell - 1f, p)
            }
        }
        p.color = Color.rgb(130, 120, 104)
        p.strokeWidth = 2f
        for (i in 0..8) {
            c.drawLine(i * cell.toFloat(), 0f, i * cell.toFloat(), 256f, p)
            c.drawLine(0f, i * cell.toFloat(), 256f, i * cell.toFloat(), p)
        }
        return b
    }

    private fun bakePlazaTile(): Bitmap {
        val b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(Color.rgb(212, 192, 156))
        val p = Paint()
        for (y in 0 until 4) {
            for (x in 0 until 4) {
                p.color = if ((x + y) % 2 == 0) Color.rgb(218, 200, 166) else Color.rgb(196, 174, 138)
                c.drawRect(x * 64f + 2f, y * 64f + 2f, (x + 1) * 64f - 2f, (y + 1) * 64f - 2f, p)
            }
        }
        return b
    }

    private fun bakeFacade(baseColor: Int, trimColor: Int, isBrick: Boolean, floors: Int): Bitmap {
        val b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(baseColor)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(baseColor)

        if (isBrick) {
            val rowH = 10
            for (r in 0 until 26) {
                val offset = if (r % 2 == 0) 0 else 12
                for (x in -24 until 256 step 24) {
                    val j = rng.nextInt(-18, 16)
                    p.color = Color.rgb(
                        (Color.red(baseColor) + j).coerceIn(50, 230),
                        (Color.green(baseColor) + j / 2).coerceIn(30, 190),
                        (Color.blue(baseColor) + j / 2).coerceIn(25, 160)
                    )
                    c.drawRect(x + offset + 1f, r * rowH + 1f, x + offset + 23f, (r + 1) * rowH - 1f, p)
                }
            }
        } else {
            // Limestone ashlar courses
            p.color = Color.argb(40, 80, 65, 45)
            p.strokeWidth = 1.5f
            for (y in 0 until 256 step 24) c.drawLine(0f, y.toFloat(), 256f, y.toFloat(), p)
        }

        // Cornice & floor ledges
        val floorH = 256f / floors
        for (f in 0 until floors) {
            val fy = f * floorH
            p.color = trimColor
            c.drawRect(0f, fy, 256f, fy + 6f, p)

            // Windows with wooden louvered shutters (shish) + wrought iron balcony hints
            val cols = 3
            val colW = 256f / cols
            for (col in 0 until cols) {
                val wx = col * colW + colW * 0.24f
                val wy = fy + floorH * 0.22f
                val ww = colW * 0.52f
                val wh = floorH * 0.56f
                // Shutters frame
                p.color = Color.rgb(88, 62, 42)
                c.drawRect(wx - 4f, wy - 3f, wx + ww + 4f, wy + wh + 4f, p)
                // Glass pane (cool dusk blue so night glow shader lights it warmly!)
                p.color = if (rng.nextFloat() > 0.4f) Color.rgb(72, 108, 138) else Color.rgb(42, 62, 82)
                c.drawRect(wx, wy, wx + ww, wy + wh, p)
                // Window mullions
                p.color = Color.rgb(65, 45, 30)
                c.drawRect(wx + ww * 0.48f, wy, wx + ww * 0.54f, wy + wh, p)
                c.drawRect(wx, wy + wh * 0.48f, wx + ww, wy + wh * 0.54f, p)
                // Small Egyptian balcony railing bar on upper floors
                if (f < floors - 1) {
                    p.color = Color.rgb(34, 34, 38)
                    c.drawRect(wx - 7f, wy + wh - 6f, wx + ww + 7f, wy + wh + 8f, p)
                    p.color = trimColor
                    c.drawRect(wx - 9f, wy + wh + 6f, wx + ww + 9f, wy + wh + 12f, p)
                }
            }
        }
        return b
    }

    private fun bakeMosqueAblaq(): Bitmap {
        val b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val stripeH = 16
        for (i in 0 until 16) {
            p.color = if (i % 2 == 0) Color.rgb(228, 206, 162) else Color.rgb(196, 136, 92)
            c.drawRect(0f, i * stripeH.toFloat(), 256f, (i + 1) * stripeH.toFloat(), p)
        }
        // Carved arched mosque windows
        p.color = Color.rgb(48, 56, 72)
        for (x in listOf(48f, 128f, 208f)) {
            c.drawCircle(x, 124f, 18f, p)
            c.drawRect(x - 18f, 124f, x + 18f, 178f, p)
            p.color = Color.rgb(214, 172, 86)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 3f
            c.drawCircle(x, 124f, 20f, p)
            p.style = Paint.Style.FILL
            p.color = Color.rgb(48, 56, 72)
        }
        // Decorative upper merlon frieze
        p.color = Color.rgb(212, 168, 76)
        c.drawRect(0f, 0f, 256f, 12f, p)
        return b
    }

    private fun bakeOrientalRug(): Bitmap {
        val b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(Color.rgb(122, 26, 28))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 10f
        p.color = Color.rgb(224, 178, 82)
        c.drawRect(14f, 14f, 242f, 242f, p)
        p.strokeWidth = 4f
        p.color = Color.rgb(26, 62, 82)
        c.drawRect(30f, 30f, 226f, 226f, p)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(224, 178, 82)
        c.drawCircle(128f, 128f, 44f, p)
        p.color = Color.rgb(28, 72, 88)
        c.drawCircle(128f, 128f, 28f, p)
        p.color = Color.rgb(156, 38, 36)
        c.drawCircle(128f, 128f, 14f, p)
        return b
    }

    private fun bakeTvScreen(): Bitmap {
        val b = Bitmap.createBitmap(256, 128, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, 128f, Color.rgb(24, 96, 168), Color.rgb(230, 152, 72), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, 256f, 128f, p)
        p.shader = null
        // Cairo Nile sunset silhouette on TV screen
        p.color = Color.rgb(255, 220, 120)
        c.drawCircle(128f, 70f, 22f, p)
        p.color = Color.rgb(18, 28, 42)
        c.drawRect(0f, 88f, 256f, 128f, p)
        c.drawRect(118f, 38f, 138f, 92f, p)
        return b
    }

    private fun bakeGrass(): Bitmap {
        val b = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(Color.rgb(66, 108, 56))
        val p = Paint()
        val rng = Random(9)
        for (i in 0 until 800) {
            p.color = Color.rgb(rng.nextInt(48, 86), rng.nextInt(88, 132), rng.nextInt(38, 72))
            val x = rng.nextFloat() * 128f
            val y = rng.nextFloat() * 128f
            c.drawRect(x, y, x + 3f, y + 3f, p)
        }
        return b
    }

    private fun bakeSign(title: String, subtitle: String, bgHex: String, borderHex: String, subHex: String): Bitmap {
        val b = Bitmap.createBitmap(512, 160, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val bg = Color.parseColor(bgHex)
        val border = Color.parseColor(borderHex)
        val sub = Color.parseColor(subHex)

        c.drawColor(bg)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 10f
        p.color = border
        c.drawRoundRect(RectF(8f, 8f, 504f, 152f), 16f, 16f, p)

        p.style = Paint.Style.FILL
        p.color = border
        p.typeface = arabicBold
        p.textAlign = Paint.Align.CENTER
        p.textSize = 54f
        c.drawText(title, 256f, 82f, p)

        p.color = sub
        p.textSize = 26f
        c.drawText(subtitle, 256f, 126f, p)
        return b
    }
}
