package com.aso.app

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private val desktopUa = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private lateinit var root: FrameLayout
    private lateinit var container: FrameLayout
    private lateinit var tabsRow: LinearLayout
    private lateinit var topSpacer: View
    private lateinit var bottomSpacer: View
    private var items = mutableListOf<AppItem>()
    private val webs = HashMap<String, WebView>()
    private val sigs = HashMap<String, String>()
    private var currentId: String? = null
    private var pendingLink: Uri? = null
    private var customView: View? = null
    private var customCb: WebChromeClient.CustomViewCallback? = null

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun isDesk(i: AppItem) = i.desktop || Store.desktopView(this)
    private fun sigOf(i: AppItem) = i.url + "|" + isDesk(i)
    private fun currentWeb(): WebView? = currentId?.let { webs[it] }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val barColor = Color.parseColor("#121212")

        root = FrameLayout(this)
        val main = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        topSpacer = View(this)
        main.addView(topSpacer, LinearLayout.LayoutParams(MATCH_PARENT, 0))

        container = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        main.addView(container, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        val barRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(barColor)
            gravity = Gravity.CENTER_VERTICAL
        }
        val scroll = HorizontalScrollView(this).apply {
            isFillViewport = true
            isHorizontalScrollBarEnabled = false
        }
        tabsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        scroll.addView(tabsRow, ViewGroup.LayoutParams(WRAP_CONTENT, MATCH_PARENT))
        barRow.addView(scroll, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))

        val gear = TextView(this).apply {
            text = "⚙"
            textSize = 26f
            setTextColor(Color.parseColor("#B0B0B0"))
            gravity = Gravity.CENTER
            contentDescription = "Ajustes"
            setPadding(dp(16), 0, dp(16), 0)
            setOnClickListener {
                startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            }
        }
        barRow.addView(gear, LinearLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT))
        main.addView(barRow, LinearLayout.LayoutParams(MATCH_PARENT, dp(56)))

        bottomSpacer = View(this).apply { setBackgroundColor(barColor) }
        main.addView(bottomSpacer, LinearLayout.LayoutParams(MATCH_PARENT, 0))

        root.addView(main, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val withIme = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            topSpacer.layoutParams.height = bars.top
            bottomSpacer.layoutParams.height = withIme.bottom
            topSpacer.requestLayout()
            bottomSpacer.requestLayout()
            insets
        }

        currentId = Store.lastTab(this)
        readIntent(intent)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (customView != null) { hideCustom(); return }
                val w = currentWeb()
                if (w != null && w.canGoBack()) {
                    w.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(i: Intent?) {
        if (i?.action == Intent.ACTION_VIEW && i.data != null) pendingLink = i.data
    }

    override fun onResume() {
        super.onResume()
        reload()
        pendingLink?.let { openLink(it); pendingLink = null }
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }

    override fun onDestroy() {
        webs.values.forEach { it.destroy() }
        webs.clear()
        super.onDestroy()
    }

    /** Relee la lista guardada, reconstruye las pestañas y conserva las páginas que no cambiaron. */
    private fun reload() {
        items = Store.load(this)
        for (id in webs.keys.toList()) {
            val found = items.find { it.id == id }
            if (found == null || sigs[id] != sigOf(found)) {
                webs.remove(id)?.let { w -> container.removeView(w); w.destroy() }
                sigs.remove(id)
            }
        }
        tabsRow.removeAllViews()
        items.forEach { item ->
            tabsRow.addView(makeTab(item), LinearLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT, 1f))
        }
        val target = items.find { it.id == currentId } ?: items.firstOrNull()
        if (target != null) select(target) else {
            for (i in 0 until container.childCount) container.getChildAt(i).visibility = View.GONE
        }
    }

    private fun makeTab(item: AppItem): TextView {
        val names = Store.showNames(this)
        return TextView(this).apply {
            text = if (names) "${item.ico}  ${item.name}" else item.ico
            contentDescription = item.name
            textSize = if (names) 14f else 22f
            maxLines = 1
            gravity = Gravity.CENTER
            minWidth = dp(64)
            setPadding(dp(14), 0, dp(14), 0)
            setTypeface(typeface, Typeface.BOLD)
            setOnClickListener { select(item) }
            setOnLongClickListener { tabMenu(item); true }
        }
    }

    private fun tabMenu(item: AppItem) {
        AlertDialog.Builder(this)
            .setTitle(item.name)
            .setItems(arrayOf("Recargar", "Quitar pestaña")) { _, which ->
                if (which == 0) {
                    webs[item.id]?.reload()
                } else {
                    items.remove(item)
                    Store.save(this, items)
                    reload()
                }
            }.show()
    }

    private fun select(item: AppItem) {
        currentId = item.id
        Store.setLastTab(this, item.id)
        for (i in 0 until container.childCount) container.getChildAt(i).visibility = View.GONE
        val w = webs.getOrPut(item.id) { createWeb(item) }
        w.visibility = View.VISIBLE
        styleTabs()
        topSpacer.setBackgroundColor(item.color)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars =
            onColor(item.color) == Color.BLACK
    }

    private fun styleTabs() {
        for (i in 0 until tabsRow.childCount) {
            val t = tabsRow.getChildAt(i) as TextView
            val item = items[i]
            val sel = item.id == currentId
            val bg = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(if (sel) item.color else Color.TRANSPARENT)
            }
            t.background = InsetDrawable(bg, dp(4), dp(8), dp(4), dp(8))
            t.setTextColor(if (sel) onColor(item.color) else visibleOnDark(item.color))
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWeb(item: AppItem): WebView {
        val w = WebView(this)
        val s = w.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.mediaPlaybackRequiresUserGesture = false
        s.javaScriptCanOpenWindowsAutomatically = true

        // Quita la marca de WebView para que los sitios lo traten como un Chrome normal.
        var ua = s.userAgentString.replace("; wv", "").replace(Regex("Version/\\d+\\.\\d+ "), "")
        val desk = isDesk(item)
        if (desk) {
            ua = desktopUa
            s.useWideViewPort = true
            s.loadWithOverviewMode = true
            s.setSupportZoom(true)
            s.builtInZoomControls = true
            s.displayZoomControls = false
        }
        s.userAgentString = ua

        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true)

        w.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val sch = request.url.scheme ?: ""
                // http(s) se queda dentro de la pestaña; esquemas raros (intent://, fb://) se ignoran.
                return !(sch == "http" || sch == "https")
            }
        }
        w.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (customView != null) { callback.onCustomViewHidden(); return }
                customView = view
                customCb = callback
                root.addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
                WindowCompat.getInsetsController(window, window.decorView)
                    .hide(WindowInsetsCompat.Type.systemBars())
            }

            override fun onHideCustomView() = hideCustom()
        }
        w.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            try {
                val req = DownloadManager.Request(Uri.parse(url))
                req.setMimeType(mimeType)
                CookieManager.getInstance().getCookie(url)?.let { req.addRequestHeader("cookie", it) }
                req.addRequestHeader("User-Agent", userAgent)
                req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                req.setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    URLUtil.guessFileName(url, contentDisposition, mimeType)
                )
                (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
                Toast.makeText(this, "Descargando…", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "No se pudo descargar este archivo", Toast.LENGTH_SHORT).show()
            }
        }
        w.setBackgroundColor(Color.BLACK)
        container.addView(w, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        sigs[item.id] = sigOf(item)
        w.loadUrl(if (desk) item.url else mobileUrl(item.url))
        return w
    }

    private fun norm(h: String?) = (h ?: "").removePrefix("www.").removePrefix("m.")

    /** Abre un enlace recibido de otra app en la pestaña que le corresponde (o crea una nueva). */
    private fun openLink(uri: Uri) {
        val h = norm(uri.host)
        var target = items.find { norm(Uri.parse(it.url).host) == h }
        if (target == null) {
            val n = h.substringBefore('.').replaceFirstChar { c -> c.uppercase() }
            target = AppItem(
                UUID.randomUUID().toString(),
                n.ifEmpty { "Web" },
                "${uri.scheme}://${uri.host}",
                PALETTE[0], false, "🌐"
            )
            items.add(target)
            Store.save(this, items)
            reload()
        }
        select(target)
        webs[target.id]?.loadUrl(uri.toString())
    }

    private fun hideCustom() {
        customView?.let { root.removeView(it) }
        customView = null
        customCb?.onCustomViewHidden()
        customCb = null
        WindowCompat.getInsetsController(window, window.decorView)
            .show(WindowInsetsCompat.Type.systemBars())
    }
}
