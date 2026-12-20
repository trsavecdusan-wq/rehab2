package org.novarehab.trial1100.inspect

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.MotionEvent
import android.widget.*
import com.rehab2.aac.*

class DemoActivity : Activity() {
    private val history = ArrayDeque<String>()
    private val press = AacTilePress()
    private var page = "home"
    private var uk = false
    private var checking = false
    private fun title(item: AacItem) = if (uk) item.uk else item.sl
    private fun back() {
        page = AacFixedTopRow.previous(history) ?: "home"
        draw()
    }
    @Deprecated("Lab navigation")
    override fun onBackPressed() {
        if (history.isEmpty()) finish() else back()
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        draw()
    }
    override fun onPause() {
        press.cancel()
        super.onPause()
    }
    private fun draw() {
        press.cancel()
        val canvas = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(17,38,64))
            setPadding(8,8,8,8)
        }
        fun caption(s: String) = TextView(this).apply {
            setTextColor(Color.WHITE)
            text = s
            gravity = Gravity.CENTER
            textSize = 17f
            setPadding(0,12,0,12)
            canvas.addView(this, -1, -2)
        }
        caption(if (uk) "REHAB TEST 1100 · Без звуку" else "REHAB TEST 1100 · Brez zvoka")
        val bar = LinearLayout(this)
        fun control(s: String, click: () -> Unit) {
            bar.addView(Button(this).apply {
                text = s
                setOnClickListener { click() }
            }, LinearLayout.LayoutParams(0,-2,1f))
        }
        control("SL / UK") { uk = !uk; draw() }
        control(if (uk) "ВИХІД" else "IZHOD") { finish() }
        control(if (uk) "ЗВІРИТИ" else "PREVERI") {
            if (!checking) {
                checking = true
                val language = uk
                val pm = packageManager
                val display = android.app.AlertDialog.Builder(this)
                    .setTitle(if (uk) "Лише перевірка · Без оновлення" else "Samo preverjanje · Brez nadgradnje")
                    .setMessage("…")
                    .setPositiveButton(if (uk) "ЗАКРИТИ" else "ZAPRI", null)
                    .show()
                Thread {
                    val result = InstalledRehab.read(pm, language)
                    runOnUiThread {
                        checking = false
                        if (!isFinishing && !isDestroyed && display.isShowing) display.setMessage(result)
                    }
                }.start()
            }
        }
        val panel = AacFixedTopRow.page(Trial.pages.getValue(page), Trial.fixed, 5, 0)
        val message = caption(if (uk) "Пробні дані · Без викликів" else "Vzorčni podatki · Brez klicev")
        repeat(5) { line ->
            val row = LinearLayout(this)
            canvas.addView(row, LinearLayout.LayoutParams(-1,0,1f))
            repeat(5) { col ->
                val item = panel.items.getOrNull(line * 5 + col)
                val cell = TextView(this)
                row.addView(cell, LinearLayout.LayoutParams(0,-1,1f).apply { setMargins(3,3,3,3) })
                if (item != null) cell.apply {
                    val label = title(item)
                    text = item.symbol + "\n" + label + if (item.id in Trial.pages) " ›" else ""
                    contentDescription = label
                    gravity = Gravity.CENTER
                    isFocusable = true
                    setTextColor(Color.rgb(15,35,60))
                    setBackgroundColor(when {
                        item.id == "no" -> Color.rgb(255,209,196)
                        line == 0 -> Color.rgb(181,242,219)
                        item.id in Trial.pages -> Color.rgb(159,216,255)
                        else -> Color.WHITE
                    })
                    setAutoSizeTextTypeUniformWithConfiguration(8,20,1,android.util.TypedValue.COMPLEX_UNIT_SP)
                    setOnClickListener {
                        when {
                            item.id == "no" && history.isNotEmpty() -> back()
                            item.id in Trial.pages -> {
                                history.addLast(page)
                                page = item.id
                                draw()
                            }
                            else -> message.text = "✓  " + label
                        }
                    }
                    setOnTouchListener { view, event ->
                        val up = event.actionMasked == MotionEvent.ACTION_UP
                        val allowed = press.answer(view, event.getPointerId(0), event.pointerCount,
                            event.rawX, event.rawY, event.x >= 0 && event.x < width &&
                            event.y >= 0 && event.y < height, event.actionMasked != MotionEvent.ACTION_CANCEL,
                            event.actionMasked == MotionEvent.ACTION_DOWN, up)
                        if (allowed) view.performClick()
                        true
                    }
                }
            }
        }
        canvas.addView(bar,-1,-2)
        setContentView(canvas)
    }
}
