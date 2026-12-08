package com.bubble.app

import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs

internal fun exceedsSlop(dx: Float, dy: Float, slop: Int): Boolean =
    abs(dx) > slop || abs(dy) > slop

// rawX dan rawY dipakai karena koordinat lokal ikut bergeser saat jendela dipindah.
class DragLayout(
    context: Context,
    private val onDragBy: (dxPx: Float, dyPx: Float) -> Unit
) : FrameLayout(context) {

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging && exceedsSlop(event.rawX - downX, event.rawY - downY, slop)) {
                    dragging = true
                    lastX = event.rawX
                    lastY = event.rawY
                }
            }
        }
        return dragging
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> if (dragging) {
                onDragBy(event.rawX - lastX, event.rawY - lastY)
                lastX = event.rawX
                lastY = event.rawY
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragging = false
        }
        return true
    }
}
