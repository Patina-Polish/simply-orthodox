package app.patinaandpolish.simplyorthodox.ui.catalog

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import com.google.android.material.color.MaterialColors
import com.google.android.material.R as MaterialR

/**
 * A vertical A–Z rail drawn down the side of the list. Touching or dragging
 * reports the letter under the finger via [onLetterSelected], so the host can
 * fast-scroll the list (contacts-style) and show the letter enlarged. Purely a pointer; it owns no data.
 */
class AlphabetIndexBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private val letters = ('A'..'Z').toList()

    /** The letter and the y of its center within this view. */
    var onLetterSelected: ((Char, Float) -> Unit)? = null
    var onReleased: (() -> Unit)? = null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, 11f, resources.displayMetrics,
        )
    }
    private val activeColor =
        MaterialColors.getColor(this, MaterialR.attr.colorPrimary)
    private val inactiveColor =
        MaterialColors.getColor(this, MaterialR.attr.colorOnSurfaceVariant)

    private var activeIndex = -1

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (letters.isEmpty()) return
        val cellHeight = height.toFloat() / letters.size
        val x = width / 2f
        for (i in letters.indices) {
            paint.color = if (i == activeIndex) activeColor else inactiveColor
            paint.isFakeBoldText = i == activeIndex
            val baseline = cellHeight * i + cellHeight / 2f - (paint.descent() + paint.ascent()) / 2f
            canvas.drawText(letters[i].toString(), x, baseline, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                val index = (event.y / height * letters.size).toInt()
                    .coerceIn(0, letters.size - 1)
                if (index != activeIndex) {
                    activeIndex = index
                    invalidate()
                    onLetterSelected?.invoke(letters[index], (index + 0.5f) * height / letters.size)
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                activeIndex = -1
                invalidate()
                onReleased?.invoke()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
