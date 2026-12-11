package com.rehab2

import android.app.Activity
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import com.rehab2.settings.L10n

/** Read-only navigation help. Never invokes a setting, saves values or bypasses a PIN. */
object SettingsGuide {
    data class Step(val title: String, val explanation: String, val target: String = "")
    data class Topic(val title: String, val steps: List<Step>)
    private const val TAG = "novarehab.settings.guide"
    private val ink = Color.rgb(22, 47, 66)
    private val blue = Color.rgb(35, 91, 135)

    fun install(activity: Activity, topic: Topic) {
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val existing = content.findViewWithTag<View>(TAG)
        if (existing != null) {
            (existing.getTag(R.id.settingsGuideController) as? Controller)?.update(topic)
            return
        }
        if (content.childCount != 1) return
        val original = content.getChildAt(0)
        content.removeView(original)
        val wrapper = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val controller = Controller(activity, topic, original)
        wrapper.addView(controller.entry, LinearLayout.LayoutParams(-1, -2))
        wrapper.addView(original, LinearLayout.LayoutParams(-1, 0, 1f))
        content.addView(wrapper, ViewGroup.LayoutParams(-1, -1))
    }

    private class Controller(val activity: Activity, var topic: Topic, val page: View) {
        fun t(key:String,vararg args:Pair<String,String>)=L10n.uiText(activity,key,*args)
        var index = 0
        val entry = Button(activity).apply {
            id = R.id.btnSettingsGuide
            tag = TAG
            setTag(R.id.settingsGuideController, this@Controller)
            isAllCaps = false
            textSize = 17f
            minHeight = dp(56)
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setTextColor(ink)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(226, 241, 252))
            setCompoundDrawablesWithIntrinsicBounds(android.R.drawable.ic_menu_help, 0, 0, 0)
            compoundDrawablePadding = dp(12)
            setOnClickListener { show() }
        }
        init { update(topic) }
        fun dp(n: Int) = (n * activity.resources.displayMetrics.density).toInt()
        fun update(next: Topic) {
            if (topic != next) index = 0
            topic = next
            entry.text = t("guide.entry","title" to t(topic.title))
            entry.contentDescription = t("guide.accessibility","title" to t(topic.title))
        }
        fun findTarget(step: Step): View? {
            if (step.target.isBlank()) return null
            val label=if(step.target.startsWith("call.") || step.target.startsWith("screen."))t(step.target) else step.target
            val id = activity.resources.getIdentifier(step.target, "id", activity.packageName)
            val byId = if (id == 0) null else page.findViewById<View>(id)
            if (byId != null && visible(byId)) return byId
            fun walk(v: View): View? {
                if (!visible(v)) return null
                if (v is TextView && v.text.toString().startsWith(label)) return v
                if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))?.let { return it }
                return null
            }
            return walk(page)
        }
        fun visible(view: View): Boolean {
            var v: View? = view
            while (v != null) { if (v.visibility != View.VISIBLE) return false; v = v.parent as? View }
            return true
        }
        fun show() {
            if (activity.isFinishing || activity.isDestroyed || topic.steps.isEmpty()) return
            index = index.coerceIn(topic.steps.indices)
            val root = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(12), dp(20), dp(12))
                setBackgroundColor(Color.WHITE)
            }
            val scroll = ScrollView(activity).apply { addView(root) }
            val progress = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = topic.steps.size
                progressTintList = android.content.res.ColorStateList.valueOf(blue)
            }
            val title = TextView(activity).apply { textSize = 23f; setTextColor(ink); setPadding(0, dp(16), 0, dp(10)); setTypeface(null, 1) }
            val explanation = TextView(activity).apply { textSize = 19f; setTextColor(ink); setPadding(0, 0, 0, dp(16)) }
            fun action(label: String) = Button(activity).apply {
                text = label; isAllCaps = false; textSize = 16f; minHeight = dp(52)
                setTextColor(Color.WHITE); backgroundTintList = android.content.res.ColorStateList.valueOf(blue)
            }
            val jump = action(t("guide.showSetting")).apply { id = R.id.btnGuideShowSetting }
            val previous = action(t("guide.previous")).apply { id = R.id.btnGuidePrevious }
            val next = action(t("guide.next")).apply { id = R.id.btnGuideNext }
            val row = LinearLayout(activity).apply {
                addView(previous, LinearLayout.LayoutParams(0, -2, 1f))
                addView(next, LinearLayout.LayoutParams(0, -2, 1f))
            }
            root.addView(progress); root.addView(title); root.addView(explanation); root.addView(jump); root.addView(row)
            val dialog = AlertDialog.Builder(activity).setTitle(t(topic.title)).setView(scroll)
                .setNegativeButton(t("guide.close"), null).create()
            fun render() {
                val step = topic.steps[index]
                title.text = "${L10n.number(index + 1,L10n.ui(activity))} / ${L10n.number(topic.steps.size,L10n.ui(activity))}   ${t(step.title)}"
                explanation.text = t(step.explanation)
                progress.progress = index + 1
                progress.contentDescription = t("guide.progress","current" to L10n.number(index+1,L10n.ui(activity)),"total" to L10n.number(topic.steps.size,L10n.ui(activity)))
                previous.isEnabled = index > 0
                next.isEnabled = index < topic.steps.lastIndex
                jump.visibility = if (findTarget(step) != null) View.VISIBLE else View.GONE
                scroll.smoothScrollTo(0, 0)
            }
            previous.setOnClickListener { if (index > 0) { index--; render() } }
            next.setOnClickListener { if (index < topic.steps.lastIndex) { index++; render() } }
            jump.setOnClickListener {
                val target = findTarget(topic.steps[index]) ?: return@setOnClickListener
                dialog.dismiss()
                target.post {
                    // requestRectangleOnScreen also works through nested scroll containers.
                    target.requestRectangleOnScreen(Rect(0, 0, target.width, target.height), false)
                    target.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED)
                    val border = GradientDrawable().apply { setColor(Color.TRANSPARENT); setStroke(dp(3), blue); cornerRadius = dp(8).toFloat(); setBounds(0, 0, target.width, target.height) }
                    target.overlay.add(border)
                    target.postDelayed({ target.overlay.remove(border) }, 3500)
                    Toast.makeText(activity, t("guide.highlighted"), Toast.LENGTH_LONG).show()
                }
            }
            render(); dialog.show()
        }
    }
}
