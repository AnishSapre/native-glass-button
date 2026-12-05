package com.nativeglassbutton

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.nativeliquidglass.ActivitySpinner
import com.nativeliquidglass.GlassHost
import com.nativeliquidglass.GlassMenu
import com.nativeliquidglass.GlassRenderer
import com.nativeliquidglass.Spring
import com.nativeliquidglass.Symbols
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * The Android twin of the iOS 26 glass UIButton: clear glass ('glass') or glass filled with
 * the tint ('prominent'), an icon and/or title, a loading spinner, and an optional glass
 * menu. Pressing it grows the glass, magnifies what's behind it and lights it up under the
 * finger, like iOS interactive glass.
 */
@SuppressLint("ViewConstructor")
class GlassButtonView(context: Context) : View(context), GlassHost {
  override val glassRenderer = GlassRenderer(this)

  var systemImage: String? = null
    set(v) { field = v; contentChanged() }
  var title: String? = null
    set(v) { field = v; contentChanged() }
  var prominent = false
    set(v) { field = v; updateGlass() }
  var tint: Int? = null
    set(v) { field = v; updateGlass() }
  var foreground: Int? = null
    set(v) { field = v; invalidate() }
  var label: String? = null
    set(v) { field = v; updateAccessibility() }
  var disabled = false
    set(v) {
      field = v
      isEnabled = !v
      if (v) press.animateTo(0f)
      invalidate()
    }
  var loading = false
    set(v) {
      field = v
      if (v && isAttachedToWindow) spinner.start() else spinner.stop()
      contentChanged()
    }
  var menuItems: List<GlassMenu.Item> = emptyList()

  var onPress: (() -> Unit)? = null
  var onMenuSelect: ((String) -> Unit)? = null
  var onContentSize: ((Float, Float) -> Unit)? = null

  private val d = resources.displayMetrics.density
  private val iconSize = 30f * d
  private val gap = 6f * d
  private val padH = 16f * d
  private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    textSize = 17f * resources.displayMetrics.scaledDensity
    typeface = if (Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.DEFAULT, 400, false) else Typeface.DEFAULT
  }
  private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val spinner = ActivitySpinner(this)
  private var reportedW = -1f
  private var reportedH = -1f

  private val press =
      Spring(stiffness = 560f, dampingRatio = 0.6f) { v ->
        val grow = min(0.16f, 9f * d / max(1f, max(width, height).toFloat()))
        glassRenderer.scale = 1f + grow * v
        glassRenderer.zoom = 1f + 0.08f * v
        glassRenderer.setTouch(glassRenderer.touchX, glassRenderer.touchY, v.coerceIn(0f, 1f))
      }

  private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
  private var tracking = false

  init {
    isClickable = true
    isFocusable = true
    updateGlass()
  }

  private val isDark get() = glassRenderer.isDark
  private val systemBlue get() = if (isDark) Color.rgb(10, 132, 255) else Color.rgb(0, 122, 255)

  private fun updateGlass() {
    // Prominent glass is the tint (system blue by default) seen through glass.
    glassRenderer.tintColor =
        if (prominent) {
          val t = tint ?: systemBlue
          Color.argb(min(Color.alpha(t), 200), Color.red(t), Color.green(t), Color.blue(t))
        } else 0
    invalidate()
  }

  private fun contentColor(): Int {
    // Like iOS 26 glass buttons: the primary label colour unless a tint is given.
    val label = if (isDark) Color.WHITE else Color.BLACK
    val base =
        if (prominent) foreground ?: Color.WHITE
        else tint ?: label
    return if (disabled) Color.argb((Color.alpha(base) * 0.35f).toInt(), Color.red(base), Color.green(base), Color.blue(base))
    else base
  }

  private fun hasIcon() = loading || Symbols.has(systemImage)

  private fun contentWidth(): Float {
    val text = title?.let { textPaint.measureText(it) } ?: 0f
    val icon = if (hasIcon()) iconSize else 0f
    val between = if (text > 0f && icon > 0f) gap else 0f
    return text + icon + between
  }

  private fun contentChanged() {
    updateAccessibility()
    reportContentSize()
    invalidate()
  }

  fun reportContentSize() {
    val h = if (height > 0) height / d else 44f
    val inner = contentWidth()
    val iconOnly = title.isNullOrEmpty()
    val w = if (iconOnly) h else ceil((inner + padH * 2) / d)
    if (w != reportedW || h != reportedH) {
      reportedW = w
      reportedH = h
      onContentSize?.invoke(w, h)
    }
  }

  private fun updateAccessibility() {
    contentDescription = label ?: title ?: systemImage
  }

  override fun getAccessibilityClassName(): CharSequence = "android.widget.Button"

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    glassRenderer.attach()
    if (loading) spinner.start()
  }

  override fun onDetachedFromWindow() {
    glassRenderer.detach()
    spinner.stop()
    press.stop()
    super.onDetachedFromWindow()
  }

  override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
    super.onSizeChanged(w, h, oldw, oldh)
    reportContentSize()
  }

  override fun onConfigurationChanged(newConfig: android.content.res.Configuration?) {
    super.onConfigurationChanged(newConfig)
    updateGlass()
  }

  override fun onDraw(canvas: Canvas) {
    val w = width.toFloat()
    val h = height.toFloat()
    glassRenderer.draw(canvas, w, h)

    val save = canvas.save()
    val s = glassRenderer.scale
    if (s != 1f) canvas.scale(s, s, w / 2f, h / 2f)
    val color = contentColor()
    val cw = contentWidth()
    var x = (w - cw) / 2f
    val cy = h / 2f
    if (hasIcon()) {
      if (loading) spinner.draw(canvas, x + iconSize / 2f, cy, iconSize * 0.95f, color)
      else {
        iconPaint.color = color
        Symbols.draw(canvas, systemImage!!, x + iconSize / 2f, cy, iconSize, iconPaint)
      }
      x += iconSize + gap
    }
    title?.takeIf { it.isNotEmpty() }?.let {
      textPaint.color = color
      val avail = w - padH * 2 - (if (hasIcon()) iconSize + gap else 0f)
      val text = TextUtils.ellipsize(it, textPaint, max(0f, avail), TextUtils.TruncateAt.END).toString()
      if (!hasIcon()) x = (w - textPaint.measureText(text)) / 2f
      canvas.drawText(text, x, cy - (textPaint.descent() + textPaint.ascent()) / 2f, textPaint)
    }
    canvas.restoreToCount(save)
  }

  @SuppressLint("ClickableViewAccessibility")
  override fun onTouchEvent(event: MotionEvent): Boolean {
    if (disabled) return false
    when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        tracking = true
        parent?.requestDisallowInterceptTouchEvent(false)
        glassRenderer.touchX = event.x
        glassRenderer.touchY = event.y
        press.animateTo(1f)
      }
      MotionEvent.ACTION_MOVE -> {
        if (!tracking) return true
        glassRenderer.touchX = event.x
        glassRenderer.touchY = event.y
        val outside = event.x < -touchSlop || event.y < -touchSlop || event.x > width + touchSlop || event.y > height + touchSlop
        press.animateTo(if (outside) 0f else 1f)
        invalidate()
      }
      MotionEvent.ACTION_UP -> {
        val inside = tracking && event.x >= -touchSlop && event.y >= -touchSlop && event.x <= width + touchSlop && event.y <= height + touchSlop
        tracking = false
        press.animateTo(0f, initialVelocity = -2f)
        if (inside) performClick()
      }
      MotionEvent.ACTION_CANCEL -> {
        tracking = false
        press.animateTo(0f)
      }
    }
    return true
  }

  override fun performClick(): Boolean {
    super.performClick()
    if (menuItems.isNotEmpty()) {
      GlassMenu.show(this, menuItems, glassRenderer.scheme) { id -> onMenuSelect?.invoke(id) }
    } else {
      onPress?.invoke()
    }
    return true
  }
}
