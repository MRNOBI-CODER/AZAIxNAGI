package com.azai.commander.services

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import com.azai.commander.R
import com.azai.commander.data.AzaiState
import com.azai.commander.data.AzaiStateBus
import com.azai.commander.ui.MainActivity
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class AzaiOverlayManager(
    private val context: Context,
    private val onTapOrb: () -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: AzaiFloatingBubbleView? = null
    private var params: WindowManager.LayoutParams? = null
    var visualStyle: String = "NAGI"
        set(value) {
            field = value
            overlayView?.visualStyle = value
        }

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (!Settings.canDrawOverlays(context)) return
        if (overlayView != null) return

        val density = context.resources.displayMetrics.density
        val sizePx = (86 * density).toInt()

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val lp = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = context.resources.displayMetrics.widthPixels - sizePx - (10 * density).toInt()
            y = (context.resources.displayMetrics.heightPixels * 0.38f).toInt()
        }

        val view = AzaiFloatingBubbleView(context).apply {
            this.visualStyle = this@AzaiOverlayManager.visualStyle
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var downTime = 0L
        var moved = false

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = lp.x
                    initialY = lp.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    downTime = System.currentTimeMillis()
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) moved = true
                    lp.x = initialX + dx
                    lp.y = initialY + dy
                    windowManager.updateViewLayout(view, lp)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val duration = System.currentTimeMillis() - downTime
                    if (!moved) {
                        if (duration > 500) {
                            val intent = Intent(context, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }
                            context.startActivity(intent)
                        } else {
                            onTapOrb()
                        }
                    } else {
                        val screenW = context.resources.displayMetrics.widthPixels
                        val targetX = if (lp.x + sizePx / 2 < screenW / 2) (8 * density).toInt() else screenW - sizePx - (8 * density).toInt()
                        lp.x = targetX
                        windowManager.updateViewLayout(view, lp)
                    }
                    true
                }
                else -> false
            }
        }

        params = lp
        overlayView = view
        windowManager.addView(view, lp)
        view.startAnimation()
        AzaiStateBus.setOverlayShowing(true)
    }

    fun hide() {
        overlayView?.stopAnimation()
        overlayView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {}
        }
        overlayView = null
        AzaiStateBus.setOverlayShowing(false)
    }
}

/**
 * Premium Live-Animated Floating Bubble (AZAI v13.5):
 * - Automatically switches between OG Nagi (Cyan Aura) and Awakened Flow Nagi (Crimson Aura) in Egoist Mode.
 * - Zero spinning-wheel ("chakri") arcs: uses volumetric breathing glow, expanding sonar waves & rising plasma motes.
 */
private class AzaiFloatingBubbleView(context: Context) : View(context) {
    var visualStyle: String = "NAGI"
    private var phase: Float = 0f
    private var animator: ValueAnimator? = null

    private val normalBitmap: Bitmap? = try {
        BitmapFactory.decodeResource(context.resources, R.drawable.azai_nagi_orb_small)
    } catch (_: Exception) {
        null
    }

    private val egoistBitmap: Bitmap? = try {
        BitmapFactory.decodeResource(context.resources, R.drawable.azai_nagi_egoist)
    } catch (_: Exception) {
        null
    }

    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val motePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shaderMatrix = Matrix()

    fun startAnimation() {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2800L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun stopAnimation() {
        animator?.cancel()
        animator = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val baseR = width * 0.34f
        val state = AzaiStateBus.state.value
        val audio = AzaiStateBus.audioLevel.value
        val isEgoist = AzaiStateBus.isEgoistMode.value

        val primaryColor = if (isEgoist) {
            when (state) {
                AzaiState.SPEAKING -> Color.parseColor("#FF1E42")
                AzaiState.LISTENING -> Color.parseColor("#F1F5F9")
                AzaiState.EXECUTING -> Color.parseColor("#FFB703")
                else -> Color.parseColor("#FF1E42")
            }
        } else {
            when (state) {
                AzaiState.LISTENING -> Color.parseColor("#00E5FF")
                AzaiState.SPEAKING -> Color.parseColor("#38BDF8")
                AzaiState.THINKING -> Color.parseColor("#8B5CF6")
                AzaiState.EXECUTING -> Color.parseColor("#FFB703")
                AzaiState.ERROR -> Color.parseColor("#FF4D4D")
                else -> Color.parseColor("#00E5FF")
            }
        }

        val breathe = (sin(phase * 2.0 * PI).toFloat() * 0.5f + 0.5f)
        val pulseR = baseR * (1.0f + audio * 0.14f + breathe * 0.06f)

        // 1. Living Volumetric Breathing Aura
        corePaint.shader = RadialGradient(
            cx, cy, pulseR * 1.48f,
            intArrayOf(
                Color.argb(175, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor)),
                Color.argb(75, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor)),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.56f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, pulseR * 1.46f, corePaint)

        // 2. Dual Smooth Expanding Energy Waves (No spinning wheel / chakri!)
        for (w in 0..1) {
            val p = (phase + w * 0.5f) % 1f
            val r = baseR * (1.02f + p * 0.44f)
            val alpha = ((1f - p) * (160f + audio * 80f)).toInt().coerceIn(0, 255)
            wavePaint.color = Color.argb(alpha, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor))
            wavePaint.strokeWidth = 3.2f * (1f - p * 0.5f)
            canvas.drawCircle(cx, cy, r, wavePaint)
        }

        // 3. Rising Plasma Energy Motes (8 floating particles)
        for (m in 0 until 8) {
            val life = (phase + m * 0.125f) % 1f
            val angle = (m * 45.0) * (PI / 180.0)
            val spread = baseR * (0.95f + (m % 2) * 0.18f)
            val mx = cx + cos(angle).toFloat() * spread + sin(life * 2.0 * PI + m).toFloat() * 3.5f
            val my = cy + sin(angle).toFloat() * (spread * 0.7f) - life * (baseR * 0.55f)
            val a = (sin(life * PI).toFloat() * 220f).toInt().coerceIn(0, 255)
            motePaint.color = if (m % 2 == 0) {
                Color.argb(a, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor))
            } else {
                Color.argb(a, 241, 245, 249)
            }
            canvas.drawCircle(mx, my, 2.4f + audio * 2f, motePaint)
        }

        // 4. Circular Clipped Portrait (OG Nagi <-> Awakened Flow Nagi)
        val activeBmp = if (isEgoist) (egoistBitmap ?: normalBitmap) else (normalBitmap ?: egoistBitmap)
        if (visualStyle == "NAGI" && activeBmp != null) {
            val shader = BitmapShader(activeBmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val scale = (baseR * 2f) / minOf(activeBmp.width, activeBmp.height).toFloat()
            shaderMatrix.reset()
            shaderMatrix.setScale(scale, scale)
            shaderMatrix.postTranslate(cx - (activeBmp.width * scale) / 2f, cy - (activeBmp.height * scale) / 2f)
            shader.setLocalMatrix(shaderMatrix)
            imgPaint.shader = shader
            canvas.drawCircle(cx, cy, baseR, imgPaint)

            // Sleek Audio-Reactive Border Glow
            wavePaint.color = primaryColor
            wavePaint.strokeWidth = 3.2f + audio * 2.5f
            canvas.drawCircle(cx, cy, baseR, wavePaint)
        } else {
            corePaint.shader = null
            corePaint.color = Color.parseColor("#090E1C")
            canvas.drawCircle(cx, cy, baseR, corePaint)
            corePaint.color = primaryColor
            corePaint.alpha = 210
            canvas.drawCircle(cx, cy, baseR * (0.48f + audio * 0.22f + breathe * 0.08f), corePaint)
            corePaint.color = Color.WHITE
            corePaint.alpha = 235
            canvas.drawCircle(cx, cy, baseR * 0.16f, corePaint)
        }
    }
}
