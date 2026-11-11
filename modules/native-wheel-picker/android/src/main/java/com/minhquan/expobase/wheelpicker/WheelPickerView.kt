package com.minhquan.expobase.wheelpicker

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.widget.OverScroller
import expo.modules.kotlin.AppContext
import expo.modules.kotlin.viewevent.EventDispatcher
import expo.modules.kotlin.views.ExpoView
import kotlin.math.abs
import kotlin.math.roundToInt

class WheelPickerView(context: Context, appContext: AppContext) : ExpoView(context, appContext) {
    private val onValueChange by EventDispatcher()

    private var options: List<String> = emptyList()
    private var selectedIndex: Int = 0
    private var lastEmittedIndex: Int = -1

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val indicatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val flingScroller = OverScroller(context)
    private val adjustScroller = OverScroller(context)
    private var velocityTracker: VelocityTracker? = null

    private val viewConfig = ViewConfiguration.get(context)
    private val minFlingVelocity = viewConfig.scaledMinimumFlingVelocity
    private val maxFlingVelocity = viewConfig.scaledMaximumFlingVelocity
    private val touchSlop = viewConfig.scaledTouchSlop

    private var scrollYPos = 0f
    private var lastDownEventY = 0f
    private var lastMotionEventY = 0f
    private var isDragging = false
    private var previousScrollerY = 0

    private val visibleCount = 5
    private var itemHeightPx = 0f

    private var activeColor = Color.parseColor("#101828")
    private var inactiveColor = Color.parseColor("#98A2B3")
    private var indicatorColor = Color.parseColor("#F2F4F7")

    init {
        setWillNotDraw(false)
        isClickable = true
        isFocusable = true
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        return super.dispatchTouchEvent(event)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        return true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        if (velocityTracker == null) {
            velocityTracker = VelocityTracker.obtain()
        }
        velocityTracker?.addMovement(event)

        val currentY = event.y

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!flingScroller.isFinished) {
                    flingScroller.forceFinished(true)
                }
                if (!adjustScroller.isFinished) {
                    adjustScroller.forceFinished(true)
                }
                lastDownEventY = currentY
                lastMotionEventY = currentY
                isDragging = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val deltaY = lastMotionEventY - currentY
                if (!isDragging) {
                    if (abs(currentY - lastDownEventY) > touchSlop) {
                        isDragging = true
                        lastMotionEventY = currentY
                    }
                } else {
                    scrollYPos += deltaY
                    lastMotionEventY = currentY
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP -> {
                if (isDragging) {
                    isDragging = false
                    velocityTracker?.computeCurrentVelocity(1000, maxFlingVelocity.toFloat())
                    val velocityY = velocityTracker?.yVelocity ?: 0f

                    if (abs(velocityY) > minFlingVelocity) {
                        fling(-velocityY.toInt())
                    } else {
                        ensureScrollWheelAdjusted()
                    }
                } else {
                    val tapPos = currentY - height / 2f
                    val deltaItems = (tapPos / itemHeightPx).roundToInt()
                    if (deltaItems != 0) {
                        val targetY = (scrollYPos / itemHeightPx).roundToInt() * itemHeightPx + deltaItems * itemHeightPx
                        adjustScroll(targetY - scrollYPos)
                    } else {
                        ensureScrollWheelAdjusted()
                    }
                }
                velocityTracker?.recycle()
                velocityTracker = null
            }
            MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                ensureScrollWheelAdjusted()
                velocityTracker?.recycle()
                velocityTracker = null
            }
        }
        return true
    }

    private fun fling(velocityY: Int) {
        previousScrollerY = 0
        flingScroller.fling(
            0, 0,
            0, velocityY,
            0, 0,
            Int.MIN_VALUE, Int.MAX_VALUE
        )
        postInvalidateOnAnimation()
    }

    private fun adjustScroll(deltaY: Float) {
        previousScrollerY = 0
        adjustScroller.startScroll(0, 0, 0, deltaY.toInt(), 200)
        postInvalidateOnAnimation()
    }

    private fun ensureScrollWheelAdjusted() {
        if (itemHeightPx <= 0f || options.isEmpty()) return
        val rawIdx = (scrollYPos / itemHeightPx).roundToInt()
        val targetY = rawIdx * itemHeightPx
        val deltaY = targetY - scrollYPos

        if (abs(deltaY) > 0.5f) {
            adjustScroll(deltaY)
        } else {
            notifySelected(rawIdx)
        }
    }

    private fun notifySelected(rawIdx: Int) {
        if (options.isEmpty()) return
        val N = options.size
        val newIndex = ((rawIdx % N) + N) % N
        if (newIndex != selectedIndex) {
            selectedIndex = newIndex
            onValueChange(mapOf("selectedIndex" to newIndex))
        }
    }

    override fun computeScroll() {
        var scroller = flingScroller
        if (scroller.isFinished) {
            scroller = adjustScroller
            if (scroller.isFinished) {
                return
            }
        }

        if (scroller.computeScrollOffset()) {
            val currentScrollerY = scroller.currY
            if (previousScrollerY == 0) {
                previousScrollerY = currentScrollerY
            }
            val deltaY = currentScrollerY - previousScrollerY
            scrollYPos += deltaY
            previousScrollerY = currentScrollerY

            if (scroller.isFinished) {
                if (scroller === flingScroller) {
                    ensureScrollWheelAdjusted()
                } else {
                    val rawIdx = (scrollYPos / itemHeightPx).roundToInt()
                    notifySelected(rawIdx)
                }
            } else {
                postInvalidateOnAnimation()
            }
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (h > 0) {
            itemHeightPx = h.toFloat() / visibleCount
            scrollYPos = selectedIndex * itemHeightPx
            invalidate()
        }
    }

    fun setOptions(optionsList: List<String>) {
        if (optionsList.isEmpty()) return
        options = optionsList
        if (itemHeightPx > 0) {
            scrollYPos = selectedIndex * itemHeightPx
        }
        invalidate()
    }

    fun setSelectedIndex(index: Int) {
        selectedIndex = index
        if (itemHeightPx > 0) {
            scrollYPos = index * itemHeightPx
        }
        invalidate()
    }

    fun setTextColor(colorStr: String) {
        try {
            activeColor = Color.parseColor("#101828")
            invalidate()
        } catch (_: Exception) {
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (options.isEmpty()) return
        if (itemHeightPx <= 0f) {
            itemHeightPx = height.toFloat() / visibleCount
            if (itemHeightPx <= 0f) return
            scrollYPos = selectedIndex * itemHeightPx
        }

        val w = width.toFloat()
        val h = height.toFloat()
        val centerY = h / 2f
        val N = options.size

        // 1. Draw Center Selection Indicator Bar
        val indicatorTop = centerY - itemHeightPx / 2f
        val indicatorBottom = centerY + itemHeightPx / 2f
        indicatorPaint.color = indicatorColor
        canvas.drawRoundRect(8f, indicatorTop, w - 8f, indicatorBottom, 16f, 16f, indicatorPaint)

        // 2. Compute float index & integer center
        val currentFloatIndex = scrollYPos / itemHeightPx
        val centerIntIndex = currentFloatIndex.roundToInt()

        val currentNormalizedIndex = ((centerIntIndex % N) + N) % N
        if (currentNormalizedIndex != lastEmittedIndex) {
            lastEmittedIndex = currentNormalizedIndex
            onValueChange(mapOf("selectedIndex" to currentNormalizedIndex))
        }

        // 3. Render 5 items (-2 to +2)
        for (i in -2..2) {
            val itemRawIdx = centerIntIndex + i
            val normalizedIdx = ((itemRawIdx % N) + N) % N
            val itemText = options[normalizedIdx]

            val itemY = centerY + (itemRawIdx - currentFloatIndex) * itemHeightPx
            val dist = abs(itemRawIdx - currentFloatIndex)

            if (dist < 0.4f) {
                textPaint.color = activeColor
                textPaint.textSize = itemHeightPx * 0.48f
                textPaint.isFakeBoldText = true
            } else {
                textPaint.color = inactiveColor
                textPaint.textSize = itemHeightPx * 0.38f
                textPaint.isFakeBoldText = false
            }

            val fontMetrics = textPaint.fontMetrics
            val textBaselineY = itemY - (fontMetrics.descent + fontMetrics.ascent) / 2f
            canvas.drawText(itemText, w / 2f, textBaselineY, textPaint)
        }
    }
}
