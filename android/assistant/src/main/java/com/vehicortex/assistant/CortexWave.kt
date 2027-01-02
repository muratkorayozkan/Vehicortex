package com.vehicortex.assistant

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.LinearGradient
import android.graphics.Shader
import android.view.View
import kotlin.math.sin
import kotlin.math.exp

/** A real input meter. Silence and disabled capture remain visually quiet. */
class CortexWave(context: Context, private val accent: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var level = 0f
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    fun setLevel(value: Float) { level = value.coerceIn(0f,1f); invalidate() }
    override fun onSizeChanged(w: Int,h: Int,oldw: Int,oldh: Int) {
        super.onSizeChanged(w,h,oldw,oldh)
        if (w <= 0) return
        paint.shader = LinearGradient(0f,0f,w.toFloat(),0f,
            intArrayOf(accent and 0x55ffffff,accent,accent and 0x55ffffff),
            floatArrayOf(0f,.5f,1f),Shader.TileMode.CLAMP)
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val step = width / 49f
        for (i in 0..42) {
            val x = (i+3.5f)*step
            val envelope = exp(-((i-21)/13f)*((i-21)/13f))
            val pattern = .32f + .68f * kotlin.math.abs(sin(i*.49f))
            val amplitude = height*(.018f + level*.40f*envelope*pattern)
            canvas.drawRoundRect(x-step*.21f,height/2f-amplitude,x+step*.21f,height/2f+amplitude,
                step*.21f,step*.21f,paint)
        }
    }
}
