package com.scrollwise.app.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import com.scrollwise.app.brain.BrainState

class BrainMascotView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    var state: BrainState = BrainState.HEALTHY
        set(value) { field = value; invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w/2f; val cy = h/2f
        paint.style = Paint.Style.FILL
        paint.color = when(state) {
            BrainState.HEALTHY -> 0xFFFF9FB8.toInt()
            BrainState.TIRED -> 0xFFFF8E9E.toInt()
            BrainState.STRESSED -> 0xFFFF7C7C.toInt()
            BrainState.FRIED -> 0xFFEF6A5B.toInt()
            BrainState.DESTROYED -> 0xFFB44D4D.toInt()
        }
        canvas.drawOval(RectF(cx-w*.36f, cy-h*.30f, cx+w*.36f, cy+h*.30f), paint)
        canvas.drawCircle(cx-w*.22f, cy-h*.12f, w*.16f, paint)
        canvas.drawCircle(cx+w*.22f, cy-h*.12f, w*.16f, paint)
        paint.color = 0xFF202124.toInt()
        canvas.drawCircle(cx-w*.12f, cy-h*.05f, w*.035f, paint)
        canvas.drawCircle(cx+w*.12f, cy-h*.05f, w*.035f, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = w*.025f
        val mouthY = cy+h*.10f
        if (state.ordinal < BrainState.FRIED.ordinal) {
            canvas.drawArc(RectF(cx-w*.12f,mouthY-h*.05f,cx+w*.12f,mouthY+h*.08f), 10f,160f,false,paint)
        } else {
            canvas.drawLine(cx-w*.10f,mouthY,cx+w*.10f,mouthY,paint)
        }
        if (state.ordinal >= BrainState.STRESSED.ordinal) {
            paint.strokeWidth = w*.018f
            canvas.drawLine(cx,cy-h*.28f,cx-w*.05f,cy-h*.10f,paint)
            if (state.ordinal >= BrainState.FRIED.ordinal) canvas.drawLine(cx-w*.05f,cy-h*.10f,cx+w*.03f,cy+h*.02f,paint)
        }
    }
}
