package com.sukisu.nova.ui.screen.filemanager

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.TextView
import kotlin.math.abs

/** Arrow presses repeat after the initial hold. A short tap generates exactly one key. */
internal class TerminalKeyView(context: Context, label: String) : TextView(context) {
    private val arrow = label in setOf("▲", "▼", "◀", "▶")
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var repeated = false
    var send: () -> Unit = {}

    init {
        text = label
        gravity = Gravity.CENTER
        textSize = if (arrow) 9f else 12f
        typeface = if (arrow || label == "⋮" || label == "⇄") Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        maxLines = 1
        setHorizontallyScrolling(false)
        setPadding(0, 0, 0, 0)
        background = RippleDrawable(ColorStateList.valueOf(0x40ffffff), null, null)
        setOnClickListener { send() }
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!isPressed) return
            performClick()
            postDelayed(this, if (repeated) 50L else 350L)
            repeated = true
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!arrow) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                isPressed = true
                repeated = false
                postDelayed(tick, 150L)
            }
            MotionEvent.ACTION_MOVE -> {
                if (abs(event.x - downX) > slop || abs(event.y - downY) > slop) cancelHold()
            }
            MotionEvent.ACTION_UP -> {
                if (isPressed && !repeated) performClick()
                cancelHold()
            }
            MotionEvent.ACTION_CANCEL -> cancelHold()
        }
        return true
    }

    private fun cancelHold() {
        removeCallbacks(tick)
        isPressed = false
    }

    override fun onDetachedFromWindow() {
        cancelHold()
        super.onDetachedFromWindow()
    }
}
