package com.danidu.liquidtesting

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.danidu.liquidtesting.liquid.LiquidGlassView
import com.danidu.liquidtesting.liquid.LiquidState
import com.danidu.liquidtesting.liquid.LiquidStyle
import com.danidu.liquidtesting.liquid.LiquidShape
import java.io.File

class MainActivity : Activity() {
    private val muted = Color.rgb(150, 157, 170)
    private val cardBg = Color.rgb(18, 20, 26)
    private val accent = Color.rgb(90, 140, 255)

    private val liquid = LiquidState()
    private var topInset = 0
    private var bottomInset = 0

    private lateinit var root: FrameLayout
    private lateinit var scroll: ScrollView
    private lateinit var pageContent: LinearLayout
    private lateinit var topBar: LinearLayout
    private lateinit var topScrim: View
    private lateinit var fabColumn: LinearLayout
    private lateinit var navBar: LiquidGlassView
    private lateinit var tunePanel: LiquidGlassView
    private val navItems = LinkedHashMap<String, LinearLayout>()
    private val shapeButtons = LinkedHashMap<LiquidShape, TextView>()
    private var currentTab = "Home"

    private val navHeight = 66
    private val navMargin = 12

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installCrashReporter()
        window.setBackgroundDrawable(ColorDrawable(Color.BLACK))
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }

        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }

        // ── source layer: everything the glass can see ──
        scroll = ScrollView(this).apply {
            setBackgroundColor(Color.BLACK)
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            clipToPadding = false
        }
        pageContent = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(pageContent)
        // Sample the full scrolling content, not the ScrollView viewport.
        // This prevents the viewport clip from cutting off glass overlays below it.
        liquid.source = pageContent
        scroll.setOnScrollChangeListener { _, _, _, _, _ -> liquid.notifyChanged() }
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))

        topScrim = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.argb(215, 0, 0, 0), Color.TRANSPARENT)
            )
        }
        root.addView(topScrim, FrameLayout.LayoutParams(-1, dp(90), Gravity.TOP))

        // ── glass layer ──
        topBar = buildTopBar()
        root.addView(topBar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        fabColumn = buildFabColumn()
        root.addView(fabColumn, FrameLayout.LayoutParams(-2, -2, Gravity.END or Gravity.BOTTOM))

        tunePanel = buildTunePanel()
        root.addView(tunePanel, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))

        navBar = buildNav()
        root.addView(navBar, FrameLayout.LayoutParams(-1, dp(navHeight), Gravity.BOTTOM))

        root.setOnApplyWindowInsetsListener { _, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val b = insets.getInsets(WindowInsets.Type.systemBars())
                topInset = b.top
                bottomInset = b.bottom
            } else {
                @Suppress("DEPRECATION")
                run {
                    topInset = insets.systemWindowInsetTop
                    bottomInset = insets.systemWindowInsetBottom
                }
            }
            applyInsets()
            insets
        }

        buildPage("Home")
        applyInsets()
        setContentView(root)
        root.requestApplyInsets()
        root.post { showLastCrashIfAny() }
    }

    private fun applyInsets() {
        topScrim.layoutParams = (topScrim.layoutParams as FrameLayout.LayoutParams).apply {
            height = topInset + dp(80)
        }
        topBar.setPadding(dp(20), topInset + dp(10), dp(20), dp(10))

        val navBottom = dp(navMargin) + bottomInset
        val aboveNav = navBottom + dp(navHeight) + dp(14)

        navBar.layoutParams = (navBar.layoutParams as FrameLayout.LayoutParams).apply {
            setMargins(dp(20), 0, dp(20), navBottom)
        }
        fabColumn.layoutParams = (fabColumn.layoutParams as FrameLayout.LayoutParams).apply {
            setMargins(0, 0, dp(16), aboveNav)
        }
        tunePanel.layoutParams = (tunePanel.layoutParams as FrameLayout.LayoutParams).apply {
            setMargins(dp(20), 0, dp(20), aboveNav)
        }
        pageContent.setPadding(dp(20), topInset + dp(80), dp(20), aboveNav + dp(24))
    }

    // ───────────────────────── glass widgets ─────────────────────────

    private fun glassPill(label: String, onClick: () -> Unit): LiquidGlassView =
        LiquidGlassView(this, liquid).apply {
            minimumHeight = dp(44)
            setPadding(dp(18), 0, dp(18), 0)
            addView(
                text(label, 13, Color.WHITE, true),
                FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)
            )
            setOnClickListener { onClick() }
        }

    private fun glassCircle(symbol: String, sizeDp: Int, onClick: () -> Unit): LiquidGlassView =
        LiquidGlassView(this, liquid).apply {
            addView(
                text(symbol, 20, Color.WHITE, true),
                FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)
            )
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
            setOnClickListener { onClick() }
        }

    private fun buildTopBar(): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(text("LIQUID", 17, Color.WHITE, true).apply {
            setShadowLayer(8f, 0f, 2f, Color.BLACK)
        })
        brand.addView(text("UI PLAYGROUND", 9, Color.argb(200, 255, 255, 255), true).apply {
            setShadowLayer(8f, 0f, 2f, Color.BLACK)
        })
        bar.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))

        lateinit var explore: LiquidGlassView
        explore = glassPill("Explore  ▾") {
            showMenu(explore, listOf("Home", "Nature", "Architecture", "Technology"))
        }.apply { backdropSource = scroll }
        bar.addView(explore, LinearLayout.LayoutParams(-2, -2))

        lateinit var more: LiquidGlassView
        more = glassCircle("⋯", 44) {
            showMenu(more, listOf("Settings", "About", "Help"))
        }.apply { backdropSource = scroll }
        bar.addView(more, (more.layoutParams as LinearLayout.LayoutParams).apply { leftMargin = dp(8) })
        return bar
    }

    private fun buildFabColumn(): LinearLayout {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val items = listOf<Pair<String, () -> Unit>>(
            "⚙" to { toggleTunePanel() },
            "♡" to { toast("Liked ♥") },
            "↑" to { scroll.smoothScrollTo(0, 0) }
        )
        items.forEachIndexed { i, (symbol, action) ->
            val b = glassCircle(symbol, 52, action)
            if (i > 0) (b.layoutParams as LinearLayout.LayoutParams).topMargin = dp(12)
            col.addView(b)
        }
        return col
    }

    private fun buildNav(): LiquidGlassView {
        val nav = LiquidGlassView(this, liquid)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        listOf("⌂" to "Home", "⌕" to "Discover", "♡" to "Saved", "◉" to "Profile")
            .forEach { (icon, label) ->
                val item = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    addView(text(icon, 21, Color.WHITE, true))
                    addView(text(label, 10, Color.WHITE, false))
                    setOnClickListener { selectTab(label) }
                }
                navItems[label] = item
                row.addView(item, LinearLayout.LayoutParams(0, -1, 1f).apply {
                    setMargins(dp(2), 0, dp(2), 0)
                })
            }
        nav.addView(row, FrameLayout.LayoutParams(-1, -1))
        updateNavSelection()
        return nav
    }

    private fun selectTab(label: String) {
        currentTab = label
        updateNavSelection()
        buildPage(label)
        toast("$label tab")
    }

    private fun updateNavSelection() {
        navItems.forEach { (label, item) ->
            val selected = label == currentTab
            item.background = if (selected) rounded(Color.argb(46, 255, 255, 255), 30) else null
            val on = Color.WHITE
            val off = Color.argb(160, 255, 255, 255)
            (item.getChildAt(0) as TextView).setTextColor(if (selected) on else off)
            (item.getChildAt(1) as TextView).apply {
                setTextColor(if (selected) on else off)
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
        }
    }

    private fun buildTunePanel(): LiquidGlassView {
        val panel = LiquidGlassView(this, liquid).apply {
            cornerRadiusDp = 28f
            visibility = View.GONE
            style = LiquidStyle(
                frostDp = 22f, refraction = 0.08f, curve = 0.15f, edge = 0.03f,
                dispersion = 0f, saturation = 1.2f, contrast = 1f,
                tint = Color.argb(130, 8, 10, 16)
            )
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(14))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(text("Glass tuning", 15, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(text("✕", 18, Color.WHITE, true).apply {
            setPadding(dp(14), dp(4), dp(4), dp(4))
            setOnClickListener { toggleTunePanel() }
        })
        col.addView(header)
        shapeSelector(col)

        val st = liquid.style
        slider(col, "Frost (dp)", st.frostDp, 0f, 30f) { st.frostDp = it }
        slider(col, "Refraction (lens width)", st.refraction, 0f, 0.5f) { st.refraction = it }
        slider(col, "Curve (lens strength)", st.curve, 0f, 1f) { st.curve = it }
        slider(col, "Dispersion", st.dispersion, 0f, 0.5f) { st.dispersion = it }
        slider(col, "Edge (rim width)", st.edge, 0f, 0.15f) { st.edge = it }
        slider(col, "Saturation", st.saturation, 0f, 2f) { st.saturation = it }
        slider(col, "Contrast", st.contrast, 0.5f, 1.5f) { st.contrast = it }

        val scrollPanel = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(col)
        }
        panel.addView(scrollPanel, FrameLayout.LayoutParams(-1, dp(340)))
        return panel
    }


    private fun shapeSelector(parent: LinearLayout) {
        parent.addView(text("Shape", 12, Color.WHITE, true).apply {
            setPadding(0, dp(12), 0, dp(4))
        })
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val options = listOf(
            LiquidShape.AUTO to "Auto",
            LiquidShape.CIRCLE to "Circle",
            LiquidShape.CAPSULE to "Capsule",
            LiquidShape.ROUNDED_RECTANGLE to "Rounded"
        )
        options.forEach { (shape, label) ->
            val button = TextView(this).apply {
                text = label
                textSize = 10f
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(9), dp(8), dp(9))
                setOnClickListener {
                    liquid.setShapeMode(shape)
                    updateShapeButtons()
                }
            }
            shapeButtons[shape] = button
            row.addView(button, LinearLayout.LayoutParams(0, -2, 1f).apply {
                setMargins(dp(2), 0, dp(2), 0)
            })
        }
        parent.addView(row)
        updateShapeButtons()
    }

    private fun updateShapeButtons() {
        shapeButtons.forEach { (shape, button) ->
            val selected = liquid.shapeMode == shape
            button.background = rounded(
                if (selected) Color.argb(75, 255, 255, 255) else Color.argb(24, 255, 255, 255),
                12
            )
            button.setTextColor(if (selected) Color.WHITE else Color.argb(175, 255, 255, 255))
            button.typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
    }

    private fun slider(parent: LinearLayout, label: String, value: Float, minV: Float, maxV: Float, onChange: (Float) -> Unit) {
        val title = text("$label  ${"%.3f".format(value)}", 12, Color.WHITE, false).apply {
            setPadding(0, dp(10), 0, 0)
        }
        val bar = SeekBar(this).apply {
            max = 1000
            progress = ((value - minV) / (maxV - minV) * 1000f).toInt()
            progressTintList = ColorStateList.valueOf(Color.WHITE)
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = minV + p / 1000f * (maxV - minV)
                    title.text = "$label  ${"%.3f".format(v)}"
                    onChange(v)
                    liquid.notifyChanged()
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        parent.addView(title)
        parent.addView(bar)
    }

    private fun toggleTunePanel() {
        val show = tunePanel.visibility != View.VISIBLE
        tunePanel.visibility = if (show) View.VISIBLE else View.GONE
        fabColumn.visibility = if (show) View.GONE else View.VISIBLE
        liquid.notifyChanged()
    }

    // ───────────────────────── page content (the source layer) ─────────────────────────

    private fun buildPage(section: String) {
        val base = (section.hashCode() and 0x3F) * 20
        pageContent.removeAllViews()
        pageContent.addView(text("Good morning 👋", 14, muted, false))
        pageContent.addView(text("Explore the little things.", 27, Color.WHITE, true).apply {
            setPadding(0, dp(4), 0, dp(16))
        })

        val filterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        filterRow.addView(text(section, 18, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        val sort = actionPill("Sort by  ▾")
        sort.setOnClickListener { showMenu(sort, listOf("Recommended", "Newest", "Popular")) }
        filterRow.addView(sort)
        pageContent.addView(filterRow)
        pageContent.addView(space(12))
        pageContent.addView(heroCard(base))
        pageContent.addView(space(22))

        pageContent.addView(text("Featured collections", 20, Color.WHITE, true))
        pageContent.addView(text("Fake images for testing scroll + glass refraction.", 12, muted, false))
        pageContent.addView(space(12))
        listOf(
            "Mountain escape" to "Nature · 6 photos",
            "Modern spaces" to "Architecture · 12 photos",
            "Soft shapes" to "Design · 8 photos",
            "Ocean stories" to "Travel · 10 photos",
            "Future lab" to "Technology · 4 photos",
            "Green corners" to "Lifestyle · 9 photos"
        ).forEachIndexed { i, item ->
            pageContent.addView(collectionCard(item.first, item.second, base + 10 + i))
            pageContent.addView(space(12))
        }

        pageContent.addView(space(10))
        pageContent.addView(text("Gallery", 20, Color.WHITE, true))
        pageContent.addView(text("Scroll under the glass buttons and watch the lens bend things.", 12, muted, false))
        pageContent.addView(space(12))
        pageContent.addView(gallery(base + 40))

        pageContent.addView(text("You're all caught up ✨", 14, muted, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, dp(8))
        })
        scroll.scrollTo(0, 0)
        liquid.notifyChanged()
    }

    private fun heroCard(seed: Int): View {
        val frame = FrameLayout(this).apply { background = ArtDrawable(seed, dp(24).toFloat()) }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        content.addView(text("EDITOR'S PICK", 10, Color.WHITE, true))
        content.addView(text("Find your\nnext inspiration.", 27, Color.WHITE, true).apply {
            setPadding(0, dp(12), 0, dp(8))
            setShadowLayer(10f, 0f, 2f, Color.argb(160, 0, 0, 0))
        })
        content.addView(text("A sample feature area with a procedural image.", 12, Color.WHITE, false))
        val button = TextView(this).apply {
            text = "Explore collection  →"
            textSize = 12f
            setTextColor(Color.BLACK)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = rounded(Color.WHITE, 30)
            setPadding(dp(15), dp(11), dp(15), dp(11))
            setOnClickListener { toast("Featured collection") }
        }
        content.addView(button, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(16) })
        frame.addView(content, FrameLayout.LayoutParams(-1, dp(240)))
        return frame
    }

    private fun collectionCard(title: String, subtitle: String, seed: Int): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(cardBg, 20)
            setPadding(dp(10), dp(10), dp(10), dp(14))
        }
        val image = View(this).apply { background = ArtDrawable(seed, dp(15).toFloat()) }
        card.addView(image, LinearLayout.LayoutParams(-1, dp(190)))

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(12), dp(4), 0)
        }
        val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        labels.addView(text(title, 16, Color.WHITE, true))
        labels.addView(text(subtitle, 11, muted, false).apply { setPadding(0, dp(4), 0, 0) })
        titleRow.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
        val open = TextView(this).apply {
            text = "↗"
            textSize = 20f
            setTextColor(accent)
            gravity = Gravity.CENTER
            background = rounded(Color.argb(40, 90, 140, 255), 30)
        }
        titleRow.addView(open, LinearLayout.LayoutParams(dp(38), dp(38)))
        card.addView(titleRow)
        card.setOnClickListener { toast("$title selected") }
        return card
    }

    private fun gallery(seed: Int): View {
        val heights = listOf(150, 230, 190, 260, 170, 220, 250, 160, 210, 180, 240, 200)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        heights.forEachIndexed { i, h ->
            val tile = View(this).apply {
                background = ArtDrawable(seed + i, dp(16).toFloat())
                setOnClickListener { toast("Photo ${i + 1}") }
            }
            val lp = LinearLayout.LayoutParams(-1, dp(h)).apply { bottomMargin = dp(10) }
            (if (i % 2 == 0) left else right).addView(tile, lp)
        }
        row.addView(left, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(5) })
        row.addView(right, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(5) })
        return row
    }

    // ───────────────────────── helpers ─────────────────────────

    private fun showMenu(anchor: View, options: List<String>) {
        val popup = PopupMenu(this, anchor)
        options.forEach { popup.menu.add(it) }
        popup.setOnMenuItemClickListener { item ->
            val chosen = item.title.toString()
            if (chosen == "Home" || chosen == "Nature" || chosen == "Architecture" || chosen == "Technology") {
                buildPage(chosen)
            } else {
                toast("$chosen selected")
            }
            true
        }
        popup.show()
    }

    private fun actionPill(label: String): TextView = TextView(this).apply {
        text = label
        textSize = 12f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        background = rounded(Color.rgb(32, 35, 44), 30)
        setPadding(dp(13), 0, dp(13), 0)
        minHeight = dp(40)
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun space(height: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(height))
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    private fun installCrashReporter() {
        val file = File(filesDir, "last_crash.txt")
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try { file.writeText(android.util.Log.getStackTraceString(e)) } catch (_: Throwable) {}
            previous?.uncaughtException(t, e)
        }
    }

    private fun showLastCrashIfAny() {
        val file = File(filesDir, "last_crash.txt")
        if (!file.exists()) return
        val msg = file.readText()
        file.delete()
        val tv = TextView(this).apply {
            text = msg
            textSize = 10f
            setTextIsSelectable(true)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        AlertDialog.Builder(this)
            .setTitle("Last crash")
            .setView(ScrollView(this).apply { addView(tv) })
            .setPositiveButton("OK", null)
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
