package uz.xs.vpn

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.VpnService
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val red = Color.rgb(232, 20, 34)
    private val dark = Color.rgb(25, 18, 20)
    private val card = Color.rgb(35, 28, 31)
    private val white = Color.WHITE
    private val muted = Color.rgb(205, 195, 198)
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var root: LinearLayout
    private lateinit var list: LinearLayout
    private val tunnels = mutableListOf<SavedTunnel>()
    private var selectedId: String? = null
    private var pendingConfig: Pair<String, String>? = null
    private var backend: GoBackend? = null
    private var activeTunnel: AppTunnel? = null

    data class SavedTunnel(val id: String, val name: String, val configText: String)
    class AppTunnel(private val tunnelName: String) : Tunnel {
        override fun getName(): String = tunnelName
        override fun onStateChange(newState: Tunnel.State) {}
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        backend = GoBackend(applicationContext)
        buildScreen()
        loadSaved()
        renderTunnels()
    }

    private fun buildScreen() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(red)
            setPadding(dp(18), dp(20), dp(18), dp(18))
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = TextView(this).apply {
            text = "XS"
            textSize = 34f
            setTextColor(white)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        }
        val plus = Button(this).apply {
            text = "+"
            textSize = 28f
            setTextColor(white)
            setBackgroundColor(dark)
            setOnClickListener { openConfigPicker() }
        }
        header.addView(brand, LinearLayout.LayoutParams(0, dp(60), 1f))
        header.addView(plus, LinearLayout.LayoutParams(dp(58), dp(54)))
        content.addView(header)
        content.addView(label("Tunnels", 27f, white).apply {
            setPadding(0, dp(24), 0, dp(14))
        })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(list)
        content.addView(label("XS VPN", 24f, white).apply {
            setPadding(0, dp(30), 0, dp(4))
        })
        content.addView(label("Fast. Secure. Reliable.", 15f, white))
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(label("HOME                     SERVERS                     SETTINGS", 13f, white).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(8))
        })
        setContentView(root)
    }

    private fun renderTunnels() {
        list.removeAllViews()
        if (tunnels.isEmpty()) {
            val empty = label("No tunnels yet. Tap + to import a .conf file.", 15f, white)
            empty.setPadding(dp(12), dp(22), dp(12), dp(22))
            list.addView(empty)
            return
        }
        tunnels.forEach { item ->
            val panel = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                setBackgroundColor(card)
            }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val title = label(item.name, 18f, white).apply { typeface = Typeface.DEFAULT_BOLD }
            row.addView(title, LinearLayout.LayoutParams(0, dp(42), 1f))
            val choose = Button(this).apply {
                text = if (selectedId == item.id) "SELECTED" else "SELECT"
                setTextColor(white); setBackgroundColor(red)
                setOnClickListener { selectedId = item.id; renderTunnels() }
            }
            row.addView(choose)
            panel.addView(row)
            panel.addView(label("WireGuard · Imported configuration", 13f, muted))
            if (selectedId == item.id) {
                val isActive = activeTunnel?.getName() == item.name
                panel.addView(label(if (isActive) "Connected" else "Disconnected", 14f,
                    if (isActive) Color.rgb(80, 220, 125) else red).apply {
                    setPadding(0, dp(12), 0, dp(8))
                })
                val connect = Button(this).apply {
                    text = if (isActive) "DISCONNECT" else "CONNECT"
                    setTextColor(white)
                    setBackgroundColor(red)
                    setOnClickListener { toggleTunnel(item) }
                }
                panel.addView(connect)
                val remove = Button(this).apply {
                    text = "DELETE TUNNEL"
                    setOnClickListener {
                        if (activeTunnel?.getName() == item.name) stopTunnel()
                        getSharedPreferences("xs", MODE_PRIVATE).edit().remove(item.id).apply()
                        tunnels.remove(item)
                        if (selectedId == item.id) selectedId = tunnels.firstOrNull()?.id
                        renderTunnels()
                    }
                }
                panel.addView(remove)
            }
            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.bottomMargin = dp(14)
            list.addView(panel, lp)
        }
    }

    private fun toggleTunnel(item: SavedTunnel) {
        val current = activeTunnel
        if (current?.getName() == item.name) {
            io.execute {
                try {
                    backend?.setState(current, Tunnel.State.DOWN, null)
                    activeTunnel = null
                    runOnUiThread { renderTunnels(); toast("VPN disconnected") }
                } catch (e: Exception) { runOnUiThread { toast("Disconnect failed: ${e.message}") } }
            }
            return
        }
        val parsed = try { Config.parse(item.configText.reader()) }
        catch (e: Exception) { toast("Invalid WireGuard config: ${e.message}"); return }
        val permissionIntent = VpnService.prepare(this)
        if (permissionIntent != null) {
            pendingConfig = item.name to item.configText
            @Suppress("DEPRECATION")
            startActivityForResult(permissionIntent, VPN_PERMISSION_REQUEST)
        } else {
            connectParsed(item.name, parsed)
        }
    }

    private fun connectParsed(name: String, config: Config) {
        io.execute {
            try {
                val tunnel = AppTunnel(name)
                backend?.setState(tunnel, Tunnel.State.UP, config)
                activeTunnel = tunnel
                runOnUiThread { renderTunnels(); toast("VPN connected") }
            } catch (e: Exception) {
                runOnUiThread { toast("Connection failed: ${e.message}") }
            }
        }
    }

    private fun stopTunnel() {
        val t = activeTunnel ?: return
        io.execute {
            try {
                backend?.setState(t, Tunnel.State.DOWN, null)
                activeTunnel = null
                runOnUiThread { renderTunnels() }
            } catch (e: Exception) { runOnUiThread { toast("Disconnect failed: ${e.message}") } }
        }
    }

    private fun openConfigPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/plain", "application/octet-stream"))
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, FILE_REQUEST)
    }

    @Deprecated("Using platform activity result for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == FILE_REQUEST && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                contentResolver.openInputStream(uri)?.use { stream ->
                    val text = BufferedReader(InputStreamReader(stream)).readText()
                    if (!text.contains("[Interface]") || !text.contains("[Peer]")) {
                        toast("This file does not look like a WireGuard .conf file")
                        return
                    }
                    val baseName = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')
                    val name = (baseName ?: "XS Tunnel").take(32)
                    val id = "tunnel_" + System.currentTimeMillis()
                    tunnels.add(SavedTunnel(id, name, text))
                    getSharedPreferences("xs", MODE_PRIVATE).edit().putString(id, "$name\\n$text").apply()
                    selectedId = id
                    renderTunnels()
                    toast("Tunnel imported")
                } ?: toast("Could not read selected file")
            } catch (e: Exception) { toast("Import failed: ${e.message}") }
        } else if (requestCode == VPN_PERMISSION_REQUEST && resultCode == RESULT_OK) {
            val pending = pendingConfig ?: return
            pendingConfig = null
            try { connectParsed(pending.first, Config.parse(pending.second.reader())) }
            catch (e: Exception) { toast("Invalid config: ${e.message}") }
        } else if (requestCode == VPN_PERMISSION_REQUEST) {
            toast("VPN permission was not granted")
        }
    }

    private fun loadSaved() {
        val prefs = getSharedPreferences("xs", MODE_PRIVATE)
        prefs.all.forEach { (id, raw) ->
            val value = raw as? String ?: return@forEach
            val split = value.indexOf('\n')
            if (split > 0) tunnels.add(SavedTunnel(id, value.substring(0, split), value.substring(split + 1)))
        }
        selectedId = tunnels.firstOrNull()?.id
    }

    private fun label(text: String, size: Float, color: Int) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
    }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    override fun onDestroy() {
        io.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val FILE_REQUEST = 1001
        private const val VPN_PERMISSION_REQUEST = 1002
    }
}
