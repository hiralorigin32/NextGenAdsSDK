package com.ogmediaapps.nextgen.ads.sample.common

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.ogmediaapps.nextgen.ads.EventLogStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import androidx.core.graphics.toColorInt

class EventLogOverlay private constructor() : Application.ActivityLifecycleCallbacks {

    private var current: Activity? = null
    private var overlay: FrameLayout? = null
    private var refresh: (() -> Unit)? = null

    // Kept between screens, so the panel stays where you left it.
    private var expanded = false
    private var dragX = 0f
    private var dragY = 0f
    private var panelWidth = 0
    private var panelHeight = 0

    override fun onActivityResumed(activity: Activity) {
        if (activity.isAdActivity()) return
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        current = activity
        val view = FrameLayout(activity)
        overlay = view
        content.addView(
            view,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        val update = { render(activity, view) }
        refresh = update
        EventLogStore.addListener(update)
        update()
    }

    override fun onActivityPaused(activity: Activity) {
        if (current !== activity) return
        refresh?.let { EventLogStore.removeListener(it) }
        (overlay?.parent as? ViewGroup)?.removeView(overlay)
        overlay = null
        refresh = null
        current = null
    }

    private fun render(activity: Activity, root: FrameLayout) {
        root.removeAllViews()
        // The root only holds the panel; touches outside the panel go to the screen below.
        val panel = if (expanded) expandedPanel(activity, root) else collapsedPill(activity, root)
        panel.translationX = dragX
        panel.translationY = dragY
        root.addView(panel)
    }

    @SuppressLint("SetTextI18n")
    private fun collapsedPill(activity: Activity, root: FrameLayout): View {
        val count = EventLogStore.snapshot().size
        val pill = TextView(activity).apply {
            text = "Events  $count"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = rounded("#E6212121".toColorInt(), dp(16).toFloat())
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END)
                .apply { marginEnd = dp(8); topMargin = dp(96) }
        }
        makeDraggable(pill, root) { expanded = true; refresh?.invoke() }
        return pill
    }

    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    private fun expandedPanel(activity: Activity, root: FrameLayout): View {
        val events = EventLogStore.snapshot()

        val title = TextView(activity).apply {
            text = "Events (${events.size})  ▾"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(8), dp(8))
            addView(title)
            addView(action("Clear") { EventLogStore.clear() })
            addView(action("Close") { expanded = false; refresh?.invoke() })
        }
        // Touch the title to shrink the box back to the small pill
        makeDraggable(title, root) { expanded = false; refresh?.invoke() }

        val log = TextView(activity).apply {
            text = format(events)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.MONOSPACE
            setTextColor("#E0E0E0".toColorInt())
            setTextIsSelectable(true)
            setPadding(dp(12), dp(4), dp(12), dp(12))
        }
        val screen = activity.resources.displayMetrics
        if (panelWidth == 0) panelWidth = screen.widthPixels - dp(16)
        if (panelHeight == 0) panelHeight = (screen.heightPixels * 0.4f).toInt()

        val scroll = ScrollView(activity).apply {
            addView(log)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, panelHeight)
        }

        val panel = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded("#F2121212".toColorInt(), dp(12).toFloat())
            layoutParams = FrameLayout.LayoutParams(panelWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { setMargins(dp(8), dp(96), dp(8), 0) }
            addView(header)
            addView(scroll)
        }

        // Drag the corner to make the box bigger or smaller
        val resizeHandle = TextView(activity).apply {
            text = "◢"
            gravity = Gravity.END
            setTextColor("#80CBC4".toColorInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setPadding(dp(16), dp(2), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        var downX = 0f
        var downY = 0f
        var startWidth = 0
        var startHeight = 0
        resizeHandle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startWidth = panelWidth
                    startHeight = panelHeight
                }
                MotionEvent.ACTION_MOVE -> {
                    panelWidth = (startWidth + (event.rawX - downX)).toInt().coerceIn(dp(200), screen.widthPixels)
                    panelHeight = (startHeight + (event.rawY - downY)).toInt().coerceIn(dp(100), (screen.heightPixels * 0.9f).toInt())
                    panel.layoutParams = panel.layoutParams.apply { width = panelWidth }
                    scroll.layoutParams = scroll.layoutParams.apply { height = panelHeight }
                }
            }
            true
        }
        panel.addView(resizeHandle)
        return panel
    }

    private fun View.action(label: String, onClick: () -> Unit) = TextView(context).apply {
        text = label
        setTextColor("#80CBC4".toColorInt())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(10), dp(6), dp(10), dp(6))
        setOnClickListener { onClick() }
    }

    // Newest first. Failures are red, shown / clicked events are green.
    private fun format(events: List<EventLogStore.Event>): CharSequence {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US)
        val out = SpannableStringBuilder()
        events.takeLast(MAX_LINES).asReversed().forEach { event ->
            val start = out.length
            out.append(time.format(Date(event.timeMs))).append("  ").append(event.name)
            if (event.params.isNotEmpty()) out.append("\n    ").append(event.params)
            out.append("\n")
            val color = when {
                event.name.contains("fail", ignoreCase = true) -> "#FF8A80"
                event.name.contains("showed", ignoreCase = true) || event.name.contains("clicked", ignoreCase = true) -> "#B9F6CA"
                else -> null
            }
            if (color != null) out.setSpan(ForegroundColorSpan(color.toColorInt()), start, out.length, 0)
        }
        return out
    }

    // Moves the whole panel with the finger. A short touch without movement counts as a tap.
    @SuppressLint("ClickableViewAccessibility")
    private fun makeDraggable(handle: View, panel: View, onTap: (() -> Unit)?) {
        var downX = 0f
        var downY = 0f
        var startDragX = 0f
        var startDragY = 0f
        var moved = false
        handle.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startDragX = dragX
                    startDragY = dragY
                    moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (moved || abs(dx) > dp(6) || abs(dy) > dp(6)) {
                        moved = true
                        dragX = startDragX + dx
                        dragY = startDragY + dy
                        (panel as ViewGroup).getChildAt(0)?.apply {
                            translationX = dragX
                            translationY = dragY
                        }
                    }
                }
                MotionEvent.ACTION_UP -> if (!moved) onTap?.invoke()
            }
            true
        }
    }

    private fun rounded(color: Int, radius: Float) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
    }

    private fun Context.dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun dp(value: Int) = (value * android.content.res.Resources.getSystem().displayMetrics.density).toInt()

    // Never draw over a full-screen ad.
    private fun Activity.isAdActivity() = javaClass.name.startsWith("com.google.android")

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit

    companion object {
        private const val MAX_LINES = 500

        /** Shows the panel on every screen. Does nothing in a release build. */
        fun install(application: Application) {
            val isDebuggable = application.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
//            if (!isDebuggable) return
            application.registerActivityLifecycleCallbacks(EventLogOverlay())
        }
    }
}
