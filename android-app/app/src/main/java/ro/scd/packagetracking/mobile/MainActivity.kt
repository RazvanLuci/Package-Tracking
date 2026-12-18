package ro.scd.packagetracking.mobile

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var api: Api
    private lateinit var live: LiveClient
    private val io = Executors.newSingleThreadExecutor()

    // pages
    private lateinit var pageTrack: View
    private lateinit var pageMine: View
    private lateinit var pageLive: View

    // track page
    private lateinit var codeInput: EditText
    private lateinit var trackResult: TextView
    private lateinit var trackProgress: ProgressBar

    // my parcels page
    private lateinit var customerSpinner: Spinner
    private lateinit var statusSpinner: Spinner
    private lateinit var mineInfo: TextView
    private lateinit var parcelList: RecyclerView
    private val parcelAdapter = ParcelAdapter { showActions(it) }
    private var customers = JSONArray()

    // live page
    private lateinit var serverInput: EditText
    private lateinit var liveStatus: TextView
    private lateinit var liveAdapter: ArrayAdapter<String>
    private val liveLines = mutableListOf<String>()
    private var notificationId = 1

    private val statusLabels = linkedMapOf(
        "ALL" to "Toate statusurile",
        "CREATED" to "Creat", "ASSIGNED" to "Atribuit", "IN_TRANSIT" to "În tranzit",
        "OUT_FOR_DELIVERY" to "În livrare", "DELIVERED" to "Livrat", "FAILED" to "Eșuat", "CANCELLED" to "Anulat"
    )
    private val nextStatus = mapOf(
        "CREATED" to listOf("CANCELLED"),
        "ASSIGNED" to listOf("IN_TRANSIT", "CANCELLED"),
        "IN_TRANSIT" to listOf("OUT_FOR_DELIVERY"),
        "OUT_FOR_DELIVERY" to listOf("DELIVERED", "FAILED"),
        "FAILED" to listOf("CANCELLED")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        val server = prefs.getString("server", BuildConfig.DEFAULT_SERVER) ?: BuildConfig.DEFAULT_SERVER
        api = Api(server)

        bindViews(server)
        createChannel()
        requestNotificationPermission()

        live = LiveClient(
            onState = { ok, info -> runOnUiThread { liveStatus.text = (if (ok) "● " else "○ ") + info } },
            onEvent = { e -> runOnUiThread { onLiveEvent(e) } }
        )
        live.connect(server)

        findViewById<BottomNavigationView>(R.id.bottomNav).setOnItemSelectedListener {
            pageTrack.visibility = if (it.itemId == R.id.nav_track) View.VISIBLE else View.GONE
            pageMine.visibility = if (it.itemId == R.id.nav_mine) View.VISIBLE else View.GONE
            pageLive.visibility = if (it.itemId == R.id.nav_live) View.VISIBLE else View.GONE
            true
        }

        loadCustomers()
    }

    override fun onDestroy() {
        live.disconnect()
        io.shutdownNow()
        super.onDestroy()
    }

    private fun bindViews(server: String) {
        pageTrack = findViewById(R.id.pageTrack)
        pageMine = findViewById(R.id.pageMine)
        pageLive = findViewById(R.id.pageLive)

        codeInput = findViewById(R.id.codeInput)
        trackResult = findViewById(R.id.trackResult)
        trackProgress = findViewById(R.id.trackProgress)
        findViewById<Button>(R.id.trackButton).setOnClickListener { track() }

        customerSpinner = findViewById(R.id.customerSpinner)
        statusSpinner = findViewById(R.id.statusSpinner)
        mineInfo = findViewById(R.id.mineInfo)
        parcelList = findViewById(R.id.parcelList)
        parcelList.layoutManager = LinearLayoutManager(this)
        parcelList.adapter = parcelAdapter
        statusSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, statusLabels.values.toList())
        val reload = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) = loadParcels()
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        customerSpinner.onItemSelectedListener = reload
        statusSpinner.onItemSelectedListener = reload

        serverInput = findViewById(R.id.serverInput)
        serverInput.setText(server)
        liveStatus = findViewById(R.id.liveStatus)
        liveAdapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, liveLines)
        findViewById<ListView>(R.id.liveList).adapter = liveAdapter
        findViewById<Button>(R.id.connectButton).setOnClickListener { saveServerAndReconnect() }
    }

    // ---------------------------------------------------------------- 1. track a parcel

    private fun track() {
        val code = codeInput.text.toString().trim()
        if (code.isEmpty()) {
            codeInput.error = "Introdu codul coletului"
            return
        }
        trackResult.text = "Se caută..."
        trackProgress.visibility = View.GONE
        background(
            work = { api.track(code) },
            done = { v -> showTracking(v) },
            fail = { msg ->
                trackResult.text = msg
            }
        )
    }

    private fun showTracking(v: JSONObject) {
        val p = v.getJSONObject("parcel")
        val sb = StringBuilder()
        sb.append(p.getString("trackingNumber")).append("\n")
        sb.append(p.getString("description")).append(" · ").append(p.getDouble("weightKg")).append(" kg\n")
        sb.append("Status: ").append(label(p.getString("status"))).append("\n")
        sb.append("De la ").append(p.getString("senderName")).append(" către ")
            .append(p.getString("recipientName")).append(" (").append(p.getString("destinationCity")).append(")\n")
        if (!p.isNull("expectedDelivery")) sb.append("Estimat: ").append(p.getString("expectedDelivery"))
        if (p.optBoolean("overdue")) sb.append("  ⚠ ÎNTÂRZIAT")
        sb.append("\n")
        val d = v.optJSONObject("delivery")
        if (d != null) {
            sb.append("Curier: ").append(d.getString("courierName")).append(" (").append(d.getString("courierPhone"))
                .append("), vehicul ").append(d.getString("vehiclePlate")).append("\n")
        }
        sb.append("\nIstoric:\n")
        val t = v.getJSONArray("timeline")
        for (i in t.length() - 1 downTo 0) {
            val e = t.getJSONObject(i)
            sb.append("• ").append(e.getString("occurredAt").replace('T', ' ').take(16)).append("  ")
                .append(label(e.getString("status")))
            if (!e.isNull("location")) sb.append(" — ").append(e.getString("location"))
            sb.append("\n")
        }
        trackResult.text = sb.toString()
        trackProgress.progress = v.getInt("progress")
        trackProgress.visibility = View.VISIBLE
    }

    // ---------------------------------------------------------------- 2. my parcels (filtered)

    private fun loadCustomers() {
        background(
            work = { api.customers() },
            done = { arr ->
                customers = arr
                val names = (0 until arr.length()).map { arr.getJSONObject(it).getString("name") }
                customerSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names)
            },
            fail = { mineInfo.text = it }
        )
    }

    private fun loadParcels() {
        if (customers.length() == 0) return
        val customerId = customers.getJSONObject(customerSpinner.selectedItemPosition).getLong("id")
        val status = statusLabels.keys.toList()[statusSpinner.selectedItemPosition].takeIf { it != "ALL" }
        mineInfo.text = "Se încarcă..."
        background(
            work = { api.parcelsOf(customerId, status) },
            done = { arr ->
                parcelAdapter.submit(arr)
                mineInfo.text = "${arr.length()} colete (atinge un colet pentru acțiuni)"
            },
            fail = { mineInfo.text = it }
        )
    }

    // ---------------------------------------------------------------- 3. send data: change status / pay

    private fun showActions(p: JSONObject) {
        val actions = mutableListOf<Pair<String, () -> Unit>>()
        val id = p.getLong("id")
        for (s in nextStatus[p.getString("status")].orEmpty()) {
            actions += "Marchează: ${label(s)}" to { send { api.updateStatus(id, s) } }
        }
        if (!p.getBoolean("paid") && p.getString("status") != "CANCELLED") {
            actions += "Plătește ${p.getString("price")} RON (card)" to { send { api.pay(id) } }
        }
        if (actions.isEmpty()) {
            Toast.makeText(this, "Nicio acțiune disponibilă pentru acest colet", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(p.getString("trackingNumber"))
            .setItems(actions.map { it.first }.toTypedArray()) { _, which -> actions[which].second() }
            .setNegativeButton("Închide", null)
            .show()
    }

    private fun send(call: () -> Any) {
        background(
            work = { call() },
            done = {
                Toast.makeText(this, "Salvat", Toast.LENGTH_SHORT).show()
                loadParcels()
            },
            fail = { Toast.makeText(this, it, Toast.LENGTH_LONG).show() }
        )
    }

    // ---------------------------------------------------------------- live notifications

    private fun saveServerAndReconnect() {
        val url = serverInput.text.toString().trim()
        if (!url.startsWith("http")) {
            serverInput.error = "Adresa trebuie să înceapă cu http:// sau https://"
            return
        }
        getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("server", url).apply()
        api.baseUrl = url
        live.connect(url)
        loadCustomers()
    }

    private fun onLiveEvent(e: JSONObject) {
        val text = e.optString("message")
        val time = e.optString("timestamp").replace('T', ' ').take(16)
        liveLines.add(0, "$time  $text")
        liveAdapter.notifyDataSetChanged()
        showSystemNotification(e.optString("trackingNumber"), text)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL, "Evenimente colete", NotificationManager.IMPORTANCE_DEFAULT)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    private fun showSystemNotification(title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title.ifEmpty { "Colet" })
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(this).notify(notificationId++, n)
    }

    // ---------------------------------------------------------------- helpers

    private fun label(status: String) = statusLabels[status] ?: status

    /** Runs [work] off the UI thread, then reports on the UI thread. */
    private fun <T> background(work: () -> T, done: (T) -> Unit, fail: (String) -> Unit) {
        io.execute {
            try {
                val result = work()
                runOnUiThread { done(result) }
            } catch (e: ApiException) {
                runOnUiThread { fail(e.message ?: "Eroare") }
            } catch (e: Exception) {
                runOnUiThread { fail("Eroare: ${e.message}") }
            }
        }
    }

    companion object {
        private const val CHANNEL = "parcels"
    }

    private class ParcelAdapter(private val onClick: (JSONObject) -> Unit) :
        RecyclerView.Adapter<ParcelAdapter.Holder>() {

        private var data = JSONArray()

        fun submit(arr: JSONArray) {
            data = arr
            notifyDataSetChanged()
        }

        class Holder(v: View) : RecyclerView.ViewHolder(v) {
            val title: TextView = v.findViewById(R.id.title)
            val subtitle: TextView = v.findViewById(R.id.subtitle)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_parcel, parent, false))

        override fun getItemCount() = data.length()

        override fun onBindViewHolder(h: Holder, position: Int) {
            val p = data.getJSONObject(position)
            h.title.text = p.getString("trackingNumber") + " · " + p.getString("description")
            h.subtitle.text = p.getString("status") + " → " + p.getString("destinationCity") +
                    (if (p.getBoolean("paid")) " · plătit" else " · neplătit") +
                    (if (p.optBoolean("overdue")) " · ÎNTÂRZIAT" else "")
            h.itemView.setOnClickListener { onClick(p) }
        }
    }
}
