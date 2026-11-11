package com.minhquan.expobase.custominlinepdf

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import kotlin.math.max
import kotlin.math.min

class TouchImageView(context: Context) : ImageView(context) {

    var onSingleTap: (() -> Unit)? = null
    var maxScaleFactor: Float = 5.0f

    private val touchMatrix = Matrix()
    private val matrixValues = FloatArray(9)

    private var currentScale = 1.0f
    private val minScale = 1.0f

    private val scaleDetector: ScaleGestureDetector
    private val gestureDetector: GestureDetector

    private var viewWidth = 0
    private var viewHeight = 0
    private var bmWidth = 0
    private var bmHeight = 0

    init {
        scaleType = ScaleType.MATRIX

        scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                var scaleFactor = detector.scaleFactor
                val origScale = currentScale
                currentScale *= scaleFactor

                if (currentScale > maxScaleFactor) {
                    currentScale = maxScaleFactor
                    scaleFactor = maxScaleFactor / origScale
                } else if (currentScale < minScale) {
                    currentScale = minScale
                    scaleFactor = minScale / origScale
                }

                if (bmWidth * currentScale <= viewWidth || bmHeight * currentScale <= viewHeight) {
                    touchMatrix.postScale(scaleFactor, scaleFactor, viewWidth / 2f, viewHeight / 2f)
                } else {
                    touchMatrix.postScale(scaleFactor, scaleFactor, detector.focusX, detector.focusY)
                }

                fixTranslation()
                imageMatrix = touchMatrix
                return true
            }
        })

        gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                onSingleTap?.invoke()
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                val targetScale = if (currentScale > 1.2f) minScale else min(2.5f, maxScaleFactor)
                animateZoom(currentScale, targetScale, e.x, e.y)
                return true
            }

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
                if (currentScale > minScale) {
                    touchMatrix.postTranslate(-distanceX, -distanceY)
                    fixTranslation()
                    imageMatrix = touchMatrix
                    return true
                }
                return false
            }
        })
    }

    override fun setImageBitmap(bm: Bitmap?) {
        super.setImageBitmap(bm)
        if (bm != null) {
            bmWidth = bm.width
            bmHeight = bm.height
            fitToScreen()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        viewWidth = w
        viewHeight = h
        fitToScreen()
    }

    fun resetZoom() {
        currentScale = 1.0f
        fitToScreen()
    }

    private fun fitToScreen() {
        if (bmWidth == 0 || bmHeight == 0 || viewWidth == 0 || viewHeight == 0) return

        touchMatrix.reset()
        val scaleX = viewWidth.toFloat() / bmWidth.toFloat()
        val scaleY = viewHeight.toFloat() / bmHeight.toFloat()
        val scale = min(scaleX, scaleY)

        val redundantXSpace = viewWidth.toFloat() - (scale * bmWidth.toFloat())
        val redundantYSpace = viewHeight.toFloat() - (scale * bmHeight.toFloat())

        touchMatrix.postScale(scale, scale)
        touchMatrix.postTranslate(redundantXSpace / 2f, redundantYSpace / 2f)
        currentScale = 1.0f
        imageMatrix = touchMatrix
    }

    private fun fixTranslation() {
        touchMatrix.getValues(matrixValues)
        val transX = matrixValues[Matrix.MTRANS_X]
        val transY = matrixValues[Matrix.MTRANS_Y]

        val fixTransX = getFixTranslation(transX, viewWidth.toFloat(), bmWidth * currentScale)
        val fixTransY = getFixTranslation(transY, viewHeight.toFloat(), bmHeight * currentScale)

        if (fixTransX != 0f || fixTransY != 0f) {
            touchMatrix.postTranslate(fixTransX, fixTransY)
        }
    }

    private fun getFixTranslation(trans: Float, viewSize: Float, contentSize: Float): Float {
        val minTrans: Float
        val maxTrans: Float

        if (contentSize <= viewSize) {
            minTrans = 0f
            maxTrans = viewSize - contentSize
        } else {
            minTrans = viewSize - contentSize
            maxTrans = 0f
        }

        if (trans < minTrans) return -trans + minTrans
        if (trans > maxTrans) return -trans + maxTrans
        return 0f
    }

    private fun animateZoom(fromScale: Float, toScale: Float, focusX: Float, focusY: Float) {
        val animator = ValueAnimator.ofFloat(fromScale, toScale)
        animator.duration = 250
        animator.interpolator = DecelerateInterpolator()

        var lastScale = fromScale
        animator.addUpdateListener { animation ->
            val scale = animation.animatedValue as Float
            val deltaScale = scale / lastScale
            lastScale = scale
            currentScale = scale

            touchMatrix.postScale(deltaScale, deltaScale, focusX, focusY)
            fixTranslation()
            imageMatrix = touchMatrix
        }
        animator.start()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Prevent parent ViewPager / GestureHandler from stealing touch when zoomed in or multi-touching
        if (event.pointerCount > 1 || currentScale > 1.05f) {
            parent?.requestDisallowInterceptTouchEvent(true)
        } else if (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL) {
            parent?.requestDisallowInterceptTouchEvent(false)
        }

        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        return true
    }
}
