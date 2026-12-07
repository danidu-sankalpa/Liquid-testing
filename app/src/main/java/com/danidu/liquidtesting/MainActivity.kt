package com.danidu.liquidtesting

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val ink = Color.rgb(24, 29, 38)
    private val muted = Color.rgb(116, 124, 137)
    private val accent = Color.rgb(47, 105, 244)
    private lateinit var pageContent: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(247, 248, 251)
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(247, 248, 251))
        }
        root.addView(buildTopBar())
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(0, 0, 0, dp(18))
        }
        pageContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
        }
        scroll.addView(pageContent)
        buildPage("Home")
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(buildBottomNavigation())
        setContentView(root)
    }

    private fun buildTopBar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(12))
            setBackgroundColor(Color.WHITE)
        }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(text("LIQUID", 17, ink, true))
        brand.addView(text("UI PLAYGROUND", 9, muted, true))
        bar.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))

        val explore = actionPill("Explore  ▾")
        explore.setOnClickListener {
            showMenu(explore, listOf("Home", "Nature", "Architecture", "Technology"))
        }
        bar.addView(explore)
        val more = actionPill("•••")
        more.gravity = Gravity.CENTER
        more.setOnClickListener { showMenu(more, listOf("Settings", "About", "Help")) }
        bar.addView(more, LinearLayout.LayoutParams(dp(48), dp(40)).apply {
            leftMargin = dp(8)
        })
        return bar
    }

    private fun buildPage(section: String) {
        pageContent.removeAllViews()
        pageContent.addView(text("Good morning 👋", 14, muted, false))
        pageContent.addView(text("Explore the little things.", 27, ink, true).apply {
            setPadding(0, dp(4), 0, dp(16))
        })
        val filterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        filterRow.addView(text(section, 18, ink, true),
            LinearLayout.LayoutParams(0, -2, 1f))
        val sort = actionPill("Sort by  ▾")
        sort.setOnClickListener { showMenu(sort, listOf("Recommended", "Newest", "Popular")) }
        filterRow.addView(sort)
        pageContent.addView(filterRow)
        pageContent.addView(space(12))
        pageContent.addView(heroCard())
        pageContent.addView(space(22))
        pageContent.addView(text("Featured collections", 20, ink, true))
        pageContent.addView(text("Sample cards for testing scrolling and layouts.", 12, muted, false))
        pageContent.addView(space(12))

        val cards = listOf(
            Triple("Mountain escape", "Nature · 6 photos", "🏔️"),
            Triple("Modern spaces", "Architecture · 12 photos", "🏙️"),
            Triple("Soft shapes", "Design · 8 photos", "🎨"),
            Triple("Ocean stories", "Travel · 10 photos", "🌊"),
            Triple("Future lab", "Technology · 4 photos", "🪐"),
            Triple("Green corners", "Lifestyle · 9 photos", "🌿")
        )
        cards.forEachIndexed { index, item ->
            pageContent.addView(collectionCard(item.first, item.second, item.third, index))
            pageContent.addView(space(12))
        }
        pageContent.addView(text("You're all caught up ✨", 14, muted, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(20))
        })
    }

    private fun heroCard(): View {
        val frame = FrameLayout(this).apply {
            background = gradient(
                intArrayOf(Color.rgb(38, 75, 120), Color.rgb(94, 147, 173)), 24
            )
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        content.addView(text("EDITOR'S PICK", 10, Color.WHITE, true))
        content.addView(text("Find your\nnext inspiration.", 27, Color.WHITE, true).apply {
            setPadding(0, dp(12), 0, dp(8))
        })
        content.addView(text(
            "A sample feature area with a beautiful gradient image placeholder.",
            12, Color.WHITE, false
        ))
        val button = TextView(this).apply {
            text = "Explore collection  →"
            textSize = 12f
            setTextColor(ink)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = rounded(Color.WHITE, 30)
            setPadding(dp(15), dp(11), dp(15), dp(11))
            setOnClickListener { toast("Featured collection") }
        }
        content.addView(button, LinearLayout.LayoutParams(-2, -2).apply {
            topMargin = dp(16)
        })
        frame.addView(content)
        val art = text("✦", 82, Color.argb(90, 255, 255, 255), true).apply {
            gravity = Gravity.CENTER
        }
        frame.addView(art, FrameLayout.LayoutParams(dp(120), dp(120),
            Gravity.END or Gravity.CENTER_VERTICAL))
        return frame
    }

    private fun collectionCard(title: String, subtitle: String, symbol: String, index: Int): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.WHITE, 20)
            setPadding(dp(10), dp(10), dp(10), dp(14))
        }
        val image = FrameLayout(this).apply { background = gradient(palette(index), 15) }
        val visual = TextView(this).apply {
            text = symbol
            textSize = 54f
            gravity = Gravity.CENTER
        }
        image.addView(visual, FrameLayout.LayoutParams(-1, -1))
        card.addView(image, LinearLayout.LayoutParams(-1, dp(158)))

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(12), dp(4), 0)
        }
        val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        labels.addView(text(title, 16, ink, true))
        labels.addView(text(subtitle, 11, muted, false).apply {
            setPadding(0, dp(4), 0, 0)
        })
        titleRow.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
        val open = TextView(this).apply {
            text = "↗"
            textSize = 20f
            setTextColor(accent)
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(239, 243, 255), 30)
        }
        titleRow.addView(open, LinearLayout.LayoutParams(dp(38), dp(38)))
        card.addView(titleRow)
        card.setOnClickListener { toast(title + " selected") }
        return card
    }

    private fun buildBottomNavigation(): View {
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(9), dp(8), dp(9))
            setBackgroundColor(Color.WHITE)
        }
        val items = listOf("⌂" to "Home", "⌕" to "Discover", "♡" to "Saved", "◉" to "Profile")
        items.forEach { pair ->
            val label = pair.second
            val selected = label == "Home"
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(0, dp(3), 0, dp(3))
                addView(text(pair.first, 21, if (selected) accent else muted, true))
                addView(text(label, 10, if (selected) accent else muted, selected))
                setOnClickListener {
                    buildPage(label)
                    toast(label + " tab")
                }
            }
            nav.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
        }
        return nav
    }

    private fun showMenu(anchor: View, options: List<String>) {
        val popup = PopupMenu(this, anchor)
        options.forEach { option -> popup.menu.add(option) }
        popup.setOnMenuItemClickListener { menuItem ->
            val chosen = menuItem.title.toString()
            if (chosen == "Home" || chosen == "Nature" ||
                chosen == "Architecture" || chosen == "Technology") {
                buildPage(chosen)
            } else {
                toast(chosen + " selected")
            }
            true
        }
        popup.show()
    }

    private fun actionPill(label: String): TextView = TextView(this).apply {
        text = label
        textSize = 12f
        setTextColor(ink)
        gravity = Gravity.CENTER
        background = rounded(Color.rgb(239, 242, 247), 30)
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

    private fun gradient(colors: IntArray, radius: Int) =
        GradientDrawable(GradientDrawable.Orientation.TL_BR, colors).apply {
            cornerRadius = dp(radius).toFloat()
        }

    private fun palette(index: Int): IntArray = when (index % 6) {
        0 -> intArrayOf(Color.rgb(89, 131, 159), Color.rgb(190, 205, 190))
        1 -> intArrayOf(Color.rgb(75, 94, 116), Color.rgb(183, 194, 198))
        2 -> intArrayOf(Color.rgb(174, 128, 117), Color.rgb(231, 197, 164))
        3 -> intArrayOf(Color.rgb(38, 112, 139), Color.rgb(140, 199, 204))
        4 -> intArrayOf(Color.rgb(79, 88, 126), Color.rgb(177, 173, 203))
        else -> intArrayOf(Color.rgb(78, 125, 104), Color.rgb(182, 204, 163))
    }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
