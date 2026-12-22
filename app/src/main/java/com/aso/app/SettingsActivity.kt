package com.aso.app

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.CheckBox
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged

class SettingsActivity : AppCompatActivity() {

    private val bg = Color.parseColor("#121212")
    private lateinit var list: LinearLayout
    private var items = mutableListOf<AppItem>()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun hexOf(c: Int) = String.format("#%06X", 0xFFFFFF and c)
    private fun parseHex(s: String): Int? = try { Color.parseColor(s.trim()) } catch (e: Exception) { null }

    private fun paint(v: View, c: Int) {
        v.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(c)
            setStroke(dp(1), Color.parseColor("#55FFFFFF"))
        }
    }

    private fun dot(c: Int, size: Int) = View(this).apply {
        paint(this, c)
        layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
    }

    private fun pill(label: String, onClick: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 15f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        setPadding(dp(18), dp(12), dp(18), dp(12))
        background = GradientDrawable().apply {
            cornerRadius = dp(24).toFloat()
            setColor(Color.parseColor("#2A2A2A"))
        }
        setOnClickListener { onClick() }
    }

    private fun check(label: String, value: Boolean, onChange: (Boolean) -> Unit) = CheckBox(this).apply {
        text = label
        setTextColor(Color.WHITE)
        isChecked = value
        setPadding(dp(8), dp(4), dp(8), dp(4))
        setOnCheckedChangeListener { _, v -> onChange(v) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        items = Store.load(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false

        root.addView(TextView(this).apply {
            text = "←  Mis aplicaciones"
            textSize = 20f
            setTextColor(Color.WHITE)
            setPadding(dp(20), dp(16), dp(20), dp(8))
            setOnClickListener { finish() }
        })

        val opts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(12), dp(4))
        }
        opts.addView(check("Mostrar nombres en las pestañas", Store.showNames(this)) {
            Store.setShowNames(this, it)
        })
        opts.addView(check("Vista de escritorio (enlaces www.; si no, enlaces móviles m.)", Store.desktopView(this)) {
            Store.setDesktopView(this, it)
        })
        root.addView(opts)

        root.addView(TextView(this).apply {
            text = "✎ edita icono, nombre, enlace y color · ↑ ↓ ordenan · ✕ quita la pestaña"
            textSize = 13f
            setTextColor(Color.GRAY)
            setPadding(dp(20), dp(4), dp(20), dp(8))
        })

        val sv = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sv.addView(list)
        root.addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        val btns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(10), dp(12), dp(14))
        }
        val lp = { LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { setMargins(dp(6), 0, dp(6), 0) } }
        btns.addView(pill("+ Agregar") { choosePreset() }, lp())
        btns.addView(pill("Restablecer") { confirmReset() }, lp())
        root.addView(btns)

        setContentView(root)
        render()
    }

    private fun persist() {
        Store.save(this, items)
        render()
    }

    private fun render() {
        list.removeAllViews()
        items.forEachIndexed { idx, item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(20), dp(10), dp(8), dp(10))
            }
            row.addView(TextView(this).apply { text = item.ico; textSize = 22f })
            row.addView(dot(item.color, 18).apply {
                (layoutParams as LinearLayout.LayoutParams).leftMargin = dp(10)
            })

            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), 0, dp(8), 0)
            }
            col.addView(TextView(this).apply {
                text = item.name; textSize = 17f; setTextColor(Color.WHITE)
            })
            col.addView(TextView(this).apply {
                text = item.url + if (item.desktop) "  ·  escritorio" else ""
                textSize = 12f; setTextColor(Color.GRAY); maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            row.addView(col, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))

            fun act(sym: String, f: () -> Unit) = TextView(this).apply {
                text = sym; textSize = 20f; setTextColor(Color.WHITE)
                setPadding(dp(11), dp(8), dp(11), dp(8))
                setOnClickListener { f() }
            }
            row.addView(act("↑") {
                if (idx > 0) { items.add(idx - 1, items.removeAt(idx)); persist() }
            })
            row.addView(act("↓") {
                if (idx < items.size - 1) { items.add(idx + 1, items.removeAt(idx)); persist() }
            })
            row.addView(act("✎") { editor(item, false) })
            row.addView(act("✕") {
                AlertDialog.Builder(this)
                    .setMessage("¿Quitar ${item.name}?")
                    .setPositiveButton("Quitar") { _, _ -> items.remove(item); persist() }
                    .setNegativeButton("Cancelar", null).show()
            })
            list.addView(row)
        }
    }

    private fun choosePreset() {
        val names = PRESETS.map { "${it.ico}  ${it.name}" } + "🌐  Personalizada…"
        AlertDialog.Builder(this)
            .setTitle("Agregar aplicación")
            .setItems(names.toTypedArray()) { _, which ->
                val p = if (which < PRESETS.size) PRESETS[which]
                else Preset("", "https://", PALETTE[0], "🌐")
                editor(newItem(p), true)
            }.show()
    }

    private fun confirmReset() {
        AlertDialog.Builder(this)
            .setMessage("¿Volver a Facebook, Instagram, TikTok y Spotify con sus colores originales?")
            .setPositiveButton("Restablecer") { _, _ -> items = Store.defaults(); persist() }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun editor(item: AppItem, isNew: Boolean) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(8), dp(22), 0)
        }
        val ico = EditText(this).apply { hint = "Icono (un emoji o una letra)"; setText(item.ico); setSingleLine() }
        val name = EditText(this).apply { hint = "Nombre"; setText(item.name); setSingleLine() }
        val url = EditText(this).apply {
            hint = "https://…"; setText(item.url); setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }
        val hex = EditText(this).apply { hint = "#RRGGBB"; setText(hexOf(item.color)); setSingleLine() }
        val preview = dot(item.color, 28)
        hex.doAfterTextChanged { parseHex(it.toString())?.let { c -> paint(preview, c) } }

        val hexRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        hexRow.addView(hex, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        hexRow.addView(preview, LinearLayout.LayoutParams(dp(28), dp(28)).apply { leftMargin = dp(12) })

        val palRow = LinearLayout(this)
        PALETTE.forEach { c ->
            val d = dot(c, 34)
            d.setOnClickListener { hex.setText(hexOf(c)) }
            palRow.addView(d, LinearLayout.LayoutParams(dp(34), dp(34)).apply { setMargins(dp(4), dp(8), dp(4), dp(8)) })
        }
        val palScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(palRow)
        }

        val desktop = CheckBox(this).apply {
            text = "Forzar modo escritorio en esta pestaña"
            isChecked = item.desktop
        }

        box.addView(ico); box.addView(name); box.addView(url)
        box.addView(TextView(this).apply { text = "Color de la pestaña"; setPadding(0, dp(12), 0, 0) })
        box.addView(hexRow); box.addView(palScroll); box.addView(desktop)

        AlertDialog.Builder(this)
            .setTitle(if (isNew) "Nueva aplicación" else "Editar aplicación")
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("Guardar") { _, _ ->
                val n = name.text.toString().trim()
                var u = url.text.toString().trim()
                if (n.isEmpty() || u.isEmpty() || u == "https://") {
                    Toast.makeText(this, "Falta el nombre o el enlace", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (!u.startsWith("http")) u = "https://$u"
                item.ico = ico.text.toString().trim().ifEmpty { "🌐" }
                item.name = n
                item.url = u
                item.color = parseHex(hex.text.toString()) ?: item.color
                item.desktop = desktop.isChecked
                if (isNew) items.add(item)
                persist()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
