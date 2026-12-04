package de.do5jwa.radioconnect

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.pm.PackageManager
import android.os.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.delay
import java.util.UUID
import java.util.Locale

@SuppressLint("MissingPermission")
class MainActivity : ComponentActivity() {
    private fun uuid(s: String) = UUID.fromString("0000$s-0000-1000-8000-00805f9b34fb")
    private val service = uuid("ffe0")
    private val data = uuid("ffe1")
    private val cccd = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    private val adapter get() = (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter
    private val handler = Handler(Looper.getMainLooper())
    private val devices = mutableStateListOf<BluetoothDevice>()
    private var status by mutableStateOf("Disconnected")
    private var scanning by mutableStateOf(false)
    private var ready by mutableStateOf(false)
    private var busyState by mutableStateOf(false)

    private var busy: Boolean
        get() = busyState
        set(value) {
            busyState = value
            if (!value) {
                backgroundRefresh = false
            }
        }
    private var backgroundRefresh by mutableStateOf(false)
    private var pendingUserAction by mutableStateOf(false)

    private val uiBusy: Boolean
        get() = (busy && !backgroundRefresh) || pendingUserAction
    private var firmware by mutableStateOf("–")
    private var battery by mutableStateOf("–")
    private var callsign by mutableStateOf("–")
    private var frequencies by mutableStateOf(listOf("–", "–", "–"))
    private var modeOpen by mutableStateOf("")
    private data class PagerMessage(
        val seq: Int,
        val text: String
    )

    private var pagerRows by mutableStateOf(listOf<PagerMessage>())
    private var pagerSelected by mutableStateOf(setOf<Int>())
    private var pagerSelectMode by mutableStateOf(false)
    private var pagerDeleteConfirm by mutableStateOf(false)
    private var pagerVersion by mutableStateOf<Int?>(null)
    private var pagerReadVersion: Int? = null
    private var pagerDeleteQueue = listOf<Int>()
    private var pagerDeleteRemaining = listOf<Int>()
    private var pagerDeleteTotal = 0
    private var pagerDeleteCompleted = 0
    private var pagerDeleting: Int? = null
    private var pagerDeleteStatus by mutableStateOf("")
    private var logSeen = 0
    private var acarsScreen by mutableStateOf("")
    private var acarsPages = 0
    private var acarsBuffer = ""
    private var acarsFreq by mutableStateOf(listOf<String>())
    private var recipient by mutableStateOf("")
    private var messageText by mutableStateOf("")
    // RadioCore POCSAG TX
    private var pagerTxOpen by mutableStateOf(false)
    private val pagerTxSlot = 2
    private var pagerTxBaud by mutableStateOf(1200)
    private var pagerTxPower by mutableStateOf(0)
    private var pagerTxRic by mutableStateOf("")
    private var pagerTxFunction by mutableStateOf(3)
    private var pagerTxText by mutableStateOf("")
    private var pagerTxConfirm by mutableStateOf(false)
    private var pagerTxActive by mutableStateOf(false)
    private var pagerTxStatus by mutableStateOf("")
    private var pictures by mutableStateOf(mapOf<Int, String>())
    private var bitmap by mutableStateOf<Bitmap?>(null)
    private var pictureBuffer = mapOf<Int, String>()
    private val headerKeys = mutableMapOf<Int, String>()
    private val downloadedKeys = mutableMapOf<Int, String>()
    private var gallery by mutableStateOf(mapOf<Int, Bitmap>())
    private var pictureSlot = 1
    private var pictureLines = 0
    private var pictureOffset = 0
    private var pictureBytes = ByteArray(0)
    private var picturePhase by mutableStateOf(0)
    private var pictureProgress by mutableStateOf("")
    private var stationBuffer = listOf<String>()
    private var messageBuffer = listOf<String>()
    private var pagerBuffer = listOf<PagerMessage>()
    private var stations by mutableStateOf(listOf<String>())
    private var messages by mutableStateOf(listOf<String>())
    private var stationCount by mutableStateOf(0)
    private var messageCount by mutableStateOf(0)
    private var gatt: BluetoothGatt? = null
    private var ch: BluetoothGattCharacteristic? = null
    private var seq = 0
    private var pending = -1
    private var expected = -1
    private var retries = 0
    private val incoming = ArrayList<Byte>()
    private var overflow = false
    private var generation = 0
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (it.values.all { granted -> granted }) startScan() else status = "Permission required"
    }
    private val scan = object : ScanCallback() {
        override fun onScanResult(type: Int, result: ScanResult) = runOnUiThread {
            if (scanning && devices.none { it.address == result.device.address }) devices.add(result.device)
        }
        override fun onScanFailed(errorCode: Int) = runOnUiThread {
            scanning = false; status = "Scan error: $errorCode"
        }
    }
    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, code: Int, state: Int) = runOnUiThread {
            if (gatt !== g) return@runOnUiThread
            if (code == 0 && state == BluetoothProfile.STATE_CONNECTED) {
                status = "Connected – discovering services"
                if (!g.discoverServices()) fail("Service discovery failed")
            } else fail("Disconnected ($code)")
        }
        override fun onServicesDiscovered(g: BluetoothGatt, code: Int) = runOnUiThread {
            if (gatt !== g) return@runOnUiThread
            val c = g.getService(service)?.getCharacteristic(data)
            val d = c?.getDescriptor(cccd)
            if (code != 0 || c == null || d == null || !g.setCharacteristicNotification(c, true)) {
                fail("BLE data interface missing"); return@runOnUiThread
            }
            ch = c
            val ok = if (Build.VERSION.SDK_INT >= 33) {
                g.writeDescriptor(d, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                d.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                g.writeDescriptor(d)
            }
            if (!ok) fail("Could not enable notifications")
        }
        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, code: Int) = runOnUiThread {
            if (gatt !== g || d.uuid != cccd) return@runOnUiThread
            if (code != 0) fail("Notification error: $code") else {
                ready = true; refresh()
            }
        }
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            val copy = value.copyOf()
            runOnUiThread { if (gatt === g && c.uuid == data) receive(copy) }
        }
        @Deprecated("Legacy Android callback")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION") val copy = c.value?.copyOf() ?: return
            runOnUiThread { if (gatt === g && c.uuid == data) receive(copy) }
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF8ACBFF), background = Color(0xFF101923), surface = Color(0xFF101923), surfaceVariant = Color(0xFF233445), secondaryContainer = Color(0xFF25445C))) { Surface(Modifier.fillMaxSize()) { Screen() } } }
    }
    private fun search() {
        val p = if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT) else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        val missing = p.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) startScan() else permissions.launch(missing.toTypedArray())
    }
    private fun startScan() {
        if (adapter?.isEnabled != true) { status = "Enable Bluetooth"; return }
        stopScan(); devices.clear()
        val scanner = adapter?.bluetoothLeScanner ?: return
        scanning = true; status = "Searching for radio…"
        scanner.startScan(listOf(ScanFilter.Builder().setServiceUuid(ParcelUuid(service)).build()), ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scan)
        val token = ++generation
        handler.postDelayed({ if (generation == token && scanning) { stopScan(); status = "Scan finished" } }, 15000)
    }
    private fun stopScan() { if (scanning) { adapter?.bluetoothLeScanner?.stopScan(scan); scanning = false } }
    private fun connect(d: BluetoothDevice) {
        disconnect(); status = "Connecting…"
        gatt = d.connectGatt(this, false, callback, BluetoothDevice.TRANSPORT_LE)
        val token = generation
        handler.postDelayed({ if (token == generation && !ready) fail("Connection timed out") }, 20000)
    }
    private fun disconnect() {
        resetPagerDelete()
        pagerRows = emptyList()
        pendingUserAction = false
        pagerTxOpen = false
        pagerTxConfirm = false
        pagerTxActive = false
        pagerTxStatus = ""
        gallery = emptyMap(); headerKeys.clear(); downloadedKeys.clear(); pictures = emptyMap(); pagerRows = emptyList(); bitmap = null; modeOpen = ""; acarsScreen = ""; stations = emptyList(); messages = emptyList(); stationCount = 0; messageCount = 0
        generation++; stopScan(); ready = false; busy = false; pending = -1; expected = -1
        incoming.clear(); overflow = false; ch = null
        val old = gatt; gatt = null; old?.disconnect(); old?.close()
        firmware = "–"; battery = "–"; callsign = "–"; frequencies = listOf("–", "–", "–")
        status = "Disconnected"
    }
    private fun fail(message: String) { disconnect(); status = message }
    private fun refresh() {
        if (!ready || busy) return
        busy = true; retries = 0; status = "RadioCore HELLO…"; hello()
    }
    private fun hello() = request(1, byteArrayOf(1,0,0,0,0,0,0,0,0) + "RadioConnect".toByteArray())
    private fun request(type: Int, payload: ByteArray = byteArrayOf()) {
        val g = gatt ?: return
        val c = ch ?: return
        seq = (seq + 1) and 255; pending = seq; expected = type
        val frame = encode(type, seq, payload)
        val token = generation; val id = seq
        fun send(at: Int) {
            if (token != generation || pending != id) return
            if (at >= frame.size) {
                handler.postDelayed({ if (token == generation && pending == id) {
                    if (type == 1 && retries++ == 0) { incoming.clear(); overflow = false; hello() }
                    else {
                        pending = -1
                        busy = false
                        status = "No response to 0x${type.toString(16)}"
                        if (type == 0x5C || type == 0x40) {
                            pagerDeleteError()
                        }

                        if (type == 0x5A || type == 0x5B) {
                            pagerTxActive = false
                            pagerTxStatus = "No response - check radio before sending again"
                        }
                    }
                } }, 5000)
                return
            }
            val part = frame.copyOfRange(at, minOf(at + 20, frame.size))
            val ok = if (Build.VERSION.SDK_INT >= 33) g.writeCharacteristic(c, part, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE) == BluetoothStatusCodes.SUCCESS else {
                c.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                @Suppress("DEPRECATION")
                c.value = part
                @Suppress("DEPRECATION")
                g.writeCharacteristic(c)
            }
            if (!ok) {
                pending = -1
                busy = false
                status = "BLE write failed"
                if (type == 0x5C || type == 0x40) {
                    pagerDeleteError()
                }

                if (type == 0x5A || type == 0x5B) {
                    pagerTxActive = false
                    pagerTxStatus = "BLE write failed - check radio"
                }

                return
            }
            handler.postDelayed({ send(at + part.size) }, 25)
        }
        send(0)
    }
    private fun receive(bytes: ByteArray) {
        for (b in bytes) {
            if (b.toInt() == 0) {
                val body = if (overflow) null else decode(incoming.toByteArray())
                incoming.clear(); overflow = false
                if (body != null) answer(body)
            } else if (!overflow) {
                if (incoming.size < 246) incoming.add(b) else { incoming.clear(); overflow = true }
            }
        }
    }
    private fun u(b: Byte) = b.toInt() and 255
    private fun answer(b: ByteArray) {
        if (b.size < 5 || u(b[1]) != pending || u(b[0]) != (expected or 128)) return
        val type = expected; pending = -1
        if (u(b[2]) != 0) {
            if (type == 0x5C || type == 0x40) {
                pagerDeleteError()
            }
            busy = false
            status = "CMD 0x${type.toString(16).uppercase()} - Error ${u(b[2])}"

            if (type == 0x5A || type == 0x5B) {
                pagerTxActive = false
                pagerTxStatus = "Radio error: ${u(b[2])}"
            }

            return
        }
        val r = b.copyOfRange(3, b.size - 2)
        try {
            when (type) {
                1 -> {
                    require(r.size >= 4)
                    val n = u(r[3]); require(r.size >= 4 + n)
                    firmware = String(r, 4, n, Charsets.UTF_8)
                    require(u(r[0]) == 1) { "Unknown protocol version" }
                    require(u(r[2]) != 0) { "Bluetooth PIN required (not supported yet)" }
                    status = "Reading radio information…"; request(2)
                }
                2 -> {
                    require(r.isNotEmpty()); val at = 1 + u(r[0]) + 8
                    require(at < r.size); val n = u(r[at]); require(at + 1 + n <= r.size)
                    callsign = String(r, at + 1, n, Charsets.UTF_8).ifBlank { "Not configured" }
                    request(0x34)
                }
                0x40 -> readLog(r)
                0x10 -> readAcars(r)
                0x33, 0x32 -> readAcarsScreen(r)
                0x61 -> readPicture(r)
                0x54 -> { busy = false; status = if (r.firstOrNull()?.toInt() == 1) "APRS: message queued" else "APRS: waiting for APRS mode"; messageText = "" }
                0x52 -> readStations(r)
                0x53 -> readMessages(r)
                0x5A -> {
                    pagerTxStatus = "Transmission requested"
                    request(0x5B)
                }

                0x5B -> readPocsagTxStatus(r)
                0x5C -> {
                    if (pagerDeleting != null) {
                        pagerDeleting = null
                        pagerDeleteStatus = "Delete requested - verifying..."
                        pagerBuffer = emptyList()
                        logSeen = 0
                        pagerReadVersion = null
                        pagerVersion = null

                        val token = generation

                        handler.postDelayed({
                            if (generation == token &&
                                ready &&
                                busy &&
                                pending == -1 &&
                                pagerDeleteQueue.isNotEmpty()
                            ) {
                                request(0x5C)
                            }
                        }, 500)
                    } else {
                        readPagerVersion(r)
                    }
                }
                0x34 -> {
                    require(r.size == 103 && u(r[0]) == 1)
                    battery = "${u(r[3])} %"
                    frequencies = (0..2).map { i ->
                        val at = 16 + i * 29
                        if (u(r[at]) and 128 != 0) "Off" else {
                            val f = (0..3).sumOf { j -> u(r[at + 5 + j]).toLong() shl (8*j) }
                            String.format(Locale.US, "%.5f MHz", f / 100000.0)
                        }
                    }
                    busy = false; status = "RadioCore connected – data received"
                }
            }
        } catch (e: Exception) {
            busy = false
            status = e.message ?: "Invalid response"

            if (type == 0x5A || type == 0x5B) {
                pagerTxActive = false
                pagerTxStatus = "Invalid response - check radio"
            }
        }
    }
    private class Reader(val b: ByteArray) {
        var p = 0
        fun byte(): Int = b[p++].toInt() and 255
        fun short(): Int = byte() or (byte() shl 8)
        fun int(): Int = short() or (short() shl 16)
        fun text(): String { val n = byte(); require(p+n <= b.size); return String(b,p,n,Charsets.UTF_8).also { p += n } }
    }
    private fun readAprs() {
        if (!ready || busy) return
        stationBuffer = emptyList(); messageBuffer = emptyList()
        busy = true; status = "Reading APRS stations…"; request(0x52, byteArrayOf(0))
    }
    private fun readStations(r: ByteArray) {
        val d = Reader(r); stationCount = d.byte(); val rows = mutableListOf<String>()
        while (d.p < r.size) {
            val flags = d.byte(); val call = d.text(); d.byte(); d.int(); val times = d.short()
            val pos = if (flags and 1 != 0) "${d.int()/1e7}, ${d.int()/1e7}" else ""
            if (flags and 2 != 0) { d.short(); d.short() }; if (flags and 4 != 0) d.int()
            val path = d.text(); val comment = d.text()
            rows.add(listOf("$call · $times received", pos, path, comment).filter { it.isNotBlank() }.joinToString("\n"))
        }
        stationBuffer = stationBuffer + rows
        if (stationBuffer.size < stationCount && rows.isNotEmpty()) request(0x52, byteArrayOf(stationBuffer.size.toByte()))
        else { stations = stationBuffer; status = "Reading APRS messages…"; request(0x53, byteArrayOf(0,0)) }
    }
    private fun readMessages(r: ByteArray) {
        val d = Reader(r); messageCount = d.short(); val rows = mutableListOf<String>()
        val states = listOf("Unread", "Read", "Pending", "Acknowledged", "Retry", "Failed", "Rejected", "Cancelled")
        while (d.p < r.size) {
            val inbound = d.byte() and 1 != 0; val state = d.byte(); d.byte(); d.int(); val peer = d.text(); val text = d.text()
            rows.add("${if (inbound) "From" else "To"} $peer · ${states.getOrElse(state) { "Status $state" }}\n$text")
        }
        messageBuffer = messageBuffer + rows
        val n = messageBuffer.size
        if (n < messageCount && rows.isNotEmpty()) request(0x53, byteArrayOf(n.toByte(), (n shr 8).toByte()))
        else { messages = messageBuffer; busy = false; status = "APRS received: ${stations.size}/$stationCount stations, $n/$messageCount messages" }
    }
    private fun le(v: Int) = ByteArray(4) { (v ushr (8*it)).toByte() }
    private fun mhz(v: Int) = String.format(Locale.US, "%.5f MHz", (v.toLong() and 0xffffffffL)/100000.0)
    private fun openMode(mode: String) {
        if (!ready || busy) return
        modeOpen = mode
        when (mode) {
            "APRS" -> readAprs()
            "POCSAG" -> {
                pagerBuffer = emptyList()
                logSeen = 0
                pagerReadVersion = null
                pagerVersion = null
                busy = true
                status = "Reading POCSAG storage..."
                request(0x5C)
            }
            "ACARS" -> fetchAcarsScreen()
            "SSTV" -> { pictureBuffer = emptyMap(); headerKeys.clear(); pictureSlot = 1; picturePhase = 0; busy = true; status = "Checking SSTV storage…"; readHeader() }
        }
    }
    private fun resetPagerDelete() {
        pagerExpectedDeleteVersion = null
        pagerDeleteRemaining = emptyList()
        pagerDeleteTotal = 0
        pagerDeleteCompleted = 0
        pagerDeleting = null
        pagerDeleteQueue = emptyList()
        pagerSelected = emptySet()
        pagerSelectMode = false
        pagerDeleteConfirm = false
        pagerVersion = null
        pagerReadVersion = null
        pagerDeleteStatus = ""
    }

    private fun pagerDeleteError() {
        val deleting =
            pagerDeleteRemaining.isNotEmpty() ||
                    pagerDeleteQueue.isNotEmpty() ||
                    pagerDeleting != null

        val completed = pagerDeleteCompleted
        val previousStatus = pagerDeleteStatus

        resetPagerDelete()

        pagerBuffer = emptyList()
        logSeen = 0

        pagerDeleteStatus = if (deleting) {
            "Deletion interrupted - $completed confirmed"
        } else {
            previousStatus
        }

        busy = false
    }
    private fun deleteSelectedPagerMessages() {
        if (!ready || busy || pagerVersion == null) return

        val selected = pagerRows
            .filter { it.seq in pagerSelected }
            .map { it.seq }

        if (selected.isEmpty()) {
            pagerDeleteStatus = "Select messages for deletion"
            return
        }

        pagerDeleteRemaining = selected
        pagerDeleteTotal = selected.size
        pagerDeleteCompleted = 0

        deleteNextPagerMessage()
    }
    private fun deleteNextPagerMessage() {
        if (pagerDeleteRemaining.isEmpty()) {
            pagerDeleteStatus =
                "$pagerDeleteCompleted message(s) deleted"

            pagerSelected = emptySet()
            pagerSelectMode = false
            busy = false
            return
        }

        val next = pagerDeleteRemaining.first()

        if (pagerVersion == null ||
            pagerRows.none { it.seq == next }
        ) {
            pagerDeleteRemaining = emptyList()
            pagerDeleteStatus =
                "Storage changed - select messages again"
            pagerSelected = emptySet()
            pagerSelectMode = false
            busy = false
            return
        }

        pagerDeleteStatus =
            "Deleting ${pagerDeleteCompleted + 1} of $pagerDeleteTotal..."

        deletePagerMessage(next)
    }
    private var pagerExpectedDeleteVersion: Int? = null
    private fun deletePagerMessage(messageSeq: Int) {
        if (!ready || busy || pagerDeleting != null) return

        val version = pagerVersion ?: return

        if (pagerRows.none { it.seq == messageSeq }) {
            pagerDeleteStatus = "Message no longer available"
            return
        }

        pagerDeleting = messageSeq
        pagerDeleteQueue = listOf(messageSeq)
        pagerExpectedDeleteVersion = version + 2
        pagerDeleteStatus =
            "Deleting ${pagerDeleteCompleted + 1} of $pagerDeleteTotal..."
        pagerVersion = null
        busy = true

        request(0x5C, le(version) + le(messageSeq))
    }
    private fun readPagerVersion(r: ByteArray) {
        require(r.size == 4)

        val version = Reader(r).int()

        if (pagerReadVersion == null) {
            pagerReadVersion = version
            request(0x40, le(-1))
            return
        }

        val stable = pagerReadVersion == version &&
                (version and 1) == 0

        pagerReadVersion = null

        if (!stable) {
            pagerRows = pagerBuffer
            pagerVersion = null
            pagerSelected = emptySet()
            pagerDeleteQueue = emptyList()
            pagerDeleteRemaining = emptyList()
            pagerExpectedDeleteVersion = null
            pagerSelectMode = false
            pagerDeleteStatus =
                "Storage changed - deletion stopped"
            status = "POCSAG: ${pagerRows.size} messages"
            busy = false
            return
        }

        val previousRows = pagerRows
        pagerRows = pagerBuffer
        pagerVersion = version

        status = "POCSAG: ${pagerRows.size} messages"

        if (pagerDeleteQueue.isNotEmpty()) {
            val deletedSeq = pagerDeleteQueue.first()

            val expectedRows = previousRows.filter {
                it.seq != deletedSeq
            }

            val versionOk = version == pagerExpectedDeleteVersion
            val rowsOk = pagerRows.map { it.seq to it.text.substringAfter('\n') } ==
                    expectedRows.map { it.seq to it.text.substringAfter('\n') }

            val diagnostic =
                "Version: $version / $pagerExpectedDeleteVersion | " +
                        "Rows: ${pagerRows.size} / ${expectedRows.size} | " +
                        "Version OK: $versionOk | Rows OK: $rowsOk"

            val verified = versionOk && rowsOk

            pagerDeleteQueue = emptyList()
            pagerExpectedDeleteVersion = null

            if (!verified) {
                pagerDeleteRemaining = emptyList()
                pagerSelected = emptySet()
                pagerSelectMode = false
                pagerDeleteStatus =
                    "Deletion stopped - $pagerDeleteCompleted confirmed\n$diagnostic"
                busy = false
                return
            }

            pagerDeleteCompleted++

            pagerDeleteRemaining =
                pagerDeleteRemaining.filterNot {
                    it == deletedSeq
                }

            pagerSelected =
                pagerDeleteRemaining.toSet()

            busy = false
            deleteNextPagerMessage()
            return
        }

        pagerSelected = emptySet()
        busy = false
    }

    private fun readLog(r: ByteArray) {
        val d = Reader(r)
        d.int()
        val total = d.short()
        val count = d.byte()
        var last = 0

        val rows = mutableListOf<PagerMessage>()
        val now = System.currentTimeMillis()

        val dateFormat = java.text.SimpleDateFormat(
            "dd.MM.yyyy · HH:mm:ss",
            java.util.Locale.GERMANY
        )

        repeat(count) {
            last = d.int()

            val ageSeconds = d.int().toLong() and 0xFFFFFFFFL

            val source = d.byte()
            d.byte()
            val flags = d.byte()
            val freq = d.int()
            val id = d.int()
            val baud = d.short()
            val function = d.short()

            if (flags and 2 != 0) {
                d.int()
                d.int()
            }

            val name = d.text()
            val text = d.text()

            if (source == 1) {

                val receivedAt = if (ageSeconds == 0xFFFFFFFFL) {
                    "Reception time unknown"
                } else {
                    dateFormat.format(
                        java.util.Date(now - ageSeconds * 1000L)
                    )
                }

                rows.add(
                    PagerMessage(
                        seq = last,
                        text = "$receivedAt\nRIC $id · $baud Baud · function $function\n${mhz(freq)}\n$name $text".trim()
                    )
                )
            }
        }

        pagerBuffer = pagerBuffer + rows
        logSeen += count

        if (count > 0 && last != 0) {
            request(0x40, le(last))
        } else {
            request(0x5C)
        }
    }

    private fun readAcars(r: ByteArray) {
        val d = Reader(r); require(d.short() == 32 && r.size == 34)
        acarsFreq = (1..8).mapNotNull { val f = d.int(); if (f == 0) null else mhz(f) }
        busy = false; status = "ACARS frequencies received"
    }
    private fun fetchAcarsScreen() {
        if (!ready || busy) return
        acarsBuffer = ""; acarsPages = 0; busy = true
        status = "Reading radio display…"
        request(0x33, byteArrayOf(3))
    }
    private fun readAcarsScreen(r: ByteArray) {
        require(r.isNotEmpty() && u(r[0]) in 0..1)
        acarsBuffer += String(r, 1, r.size - 1, Charsets.UTF_8)
        acarsPages++
        if (u(r[0]) == 1 && acarsPages < 64) request(0x32)
        else {
            busy = false
            acarsScreen = acarsBuffer; status = if (u(r[0]) == 1) "Display output truncated" else "Display received"
        }
    }
    private fun readPocsagTxStatus(r: ByteArray) {
        require(r.size == 1)

        val state = u(r[0])

        pagerTxStatus = when (state) {
            0 -> "Idle"
            1 -> "Preparing / waiting for confirmation"
            2 -> "Transmitting..."
            3 -> "Transmission completed"
            4 -> "Transmission cancelled"
            5 -> "Transmission refused"
            6 -> "Transmission timeout"
            else -> "Unknown transmission status"
        }

        busy = false

        if (state == 1 || state == 2) {
            val token = generation

            handler.postDelayed({
                if (generation == token &&
                    ready && pagerTxActive && !busy
                ) {
                    busy = true
                    request(0x5B)
                }
            }, 500)
        } else {
            pagerTxActive = false
        }
    }
    // RadioCore: send POCSAG message via Bluetooth.
    private fun sendPocsag() {
        if (!ready || busy || pagerTxActive) return

        val ric = pagerTxRic.trim().toIntOrNull()
        val text = pagerTxText

        if (ric == null || ric !in 1..2097151) {
            pagerTxStatus = "Invalid RIC (1-2097151)"
            return
        }

        if (text.isEmpty() || text.length > 80) {
            pagerTxStatus = "Invalid message length"
            return
        }

        if (text.any { it.code !in 32..126 }) {
            pagerTxStatus = "Only ASCII characters allowed"
            return
        }

        val call = callsign.substringBefore("-")

        if (text.length + 6 + call.length > 80) {
            pagerTxStatus = "Message too long including callsign"
            return
        }

        val bytes = text.toByteArray(Charsets.US_ASCII)

        val payload = byteArrayOf(
            pagerTxSlot.toByte(),
            pagerTxPower.toByte(),
            pagerTxBaud.toByte(),
            (pagerTxBaud shr 8).toByte()
        ) + le(ric) + byteArrayOf(
            pagerTxFunction.toByte(),
            1.toByte(),
            bytes.size.toByte()
        ) + bytes

        pagerTxConfirm = false
        pagerTxActive = true
        pagerTxStatus = "Requesting transmission..."
        busy = true

        request(0x5A, payload)
    }
    private fun runUserAction(action: () -> Unit) {
        if (!ready || pendingUserAction) return

        if (!busy) {
            action()
            return
        }

        if (!backgroundRefresh) return

        pendingUserAction = true
        val token = generation

        fun waitForBluetooth() {
            if (generation != token || !ready) {
                pendingUserAction = false
                return
            }

            if (busy) {
                handler.postDelayed({
                    waitForBluetooth()
                }, 50)
            } else {
                pendingUserAction = false
                action()
            }
        }

        waitForBluetooth()
    }
    private fun sendAprs() {
        if (!ready || busy) return
        val to = recipient.trim().uppercase(Locale.ROOT)
        val text = messageText
        if (!to.matches(Regex("[A-Z0-9-]{1,9}")) || text.length !in 1..67 || text.any { it.code !in 32..126 || it in "|~{" }) { status = "Invalid callsign or text (1–67 ASCII characters)"; return }
        busy = true; status = "Queuing APRS message…"
        request(0x54, byteArrayOf(to.length.toByte()) + to.toByteArray(Charsets.US_ASCII) + byteArrayOf(text.length.toByte()) + text.toByteArray(Charsets.US_ASCII))
    }
    private fun slotAddr() = 0x15d000 + pictureSlot * 0x29000
    private fun readHeader() = request(0x61, byteArrayOf(0) + le(slotAddr()) + byteArrayOf(64))
    private fun downloadPicture(slot: Int) {
        if (!ready || busy) return
        pictureProgress = "Downloading image…"; pictureSlot = slot; picturePhase = 1; busy = true; status = "Reading image header…"; readHeader()
    }
    private fun readPixels() {
        val n = minOf(232, pictureBytes.size-pictureOffset)
        request(0x61, byteArrayOf(0) + le(slotAddr()+4096+pictureOffset) + byteArrayOf(n.toByte()))
    }
    private fun readPicture(r: ByteArray) {
        if (picturePhase <= 1) {
            require(r.size == 64)
            val valid = r.copyOfRange(0,5).contentEquals(byteArrayOf(83,83,84,86,1)) && u(r[5]) == 1
            val lines = u(r[10]) or (u(r[11]) shl 8)
            val vis = u(r[6]); val name = mapOf(8 to "Robot 36",44 to "Martin M1",60 to "Scottie S1",99 to "PD90",95 to "PD120")[vis] ?: "VIS $vis"
            if (picturePhase == 0) {
                if (valid && lines in 1..256) { pictureBuffer = pictureBuffer + (pictureSlot to "$name · $lines lines"); headerKeys[pictureSlot] = r.joinToString("") { "%02x".format(u(it)) } }
                if (pictureSlot < 3) { pictureSlot++; readHeader() } else { pictures = pictureBuffer; busy = false; gallery = gallery.filterKeys { it in pictures }; downloadedKeys.keys.retainAll(pictures.keys); status = "SSTV: ${pictures.size} images"; val next = pictures.keys.firstOrNull { downloadedKeys[it] != headerKeys[it] }; if (next != null && modeOpen == "SSTV") downloadPicture(next) }
            } else {
                require(valid && lines in 1..256) { "No complete image available" }
                pictureLines = lines; pictureBytes = ByteArray(lines*640); pictureOffset = 0; picturePhase = 2; readPixels()
            }
        } else if (picturePhase == 2) {
            require(r.size == minOf(232,pictureBytes.size-pictureOffset)); r.copyInto(pictureBytes,pictureOffset); pictureOffset += r.size
            pictureProgress = "Image $pictureSlot: ${100*pictureOffset/pictureBytes.size} %"; status = pictureProgress
            if (pictureOffset < pictureBytes.size) readPixels() else { picturePhase = 3; request(0x61, byteArrayOf(1) + le(slotAddr()+4096) + le(pictureBytes.size)) }
        } else {
            require(r.size == 4); val d = Reader(r); val crc = java.util.zip.CRC32(); crc.update(pictureBytes)
            require(crc.value.toInt() == d.int()) { "Image checksum mismatch – retrying" }
            val pixels = IntArray(320*pictureLines) { i -> val v = u(pictureBytes[2*i]) or (u(pictureBytes[2*i+1]) shl 8); val red = (v shr 11) and 31; val green = (v shr 5) and 63; val blue = v and 31; android.graphics.Color.rgb(red*255/31,green*255/63,blue*255/31) }
            val image = Bitmap.createBitmap(pixels,320,pictureLines,Bitmap.Config.ARGB_8888); bitmap = image; gallery = gallery + (pictureSlot to image); headerKeys[pictureSlot]?.let { downloadedKeys[pictureSlot] = it }; busy = false; status = "SSTV image verified"; val next = pictures.keys.firstOrNull { downloadedKeys[it] != headerKeys[it] }; if (next != null && modeOpen == "SSTV") downloadPicture(next)
        }
    }
    private fun crc(b: ByteArray): Int {
        var c = 65535
        for (v in b) { c = c xor (u(v) shl 8); repeat(8) { c = ((c shl 1) xor (if (c and 32768 != 0) 0x1021 else 0)) and 65535 } }
        return c
    }
    private fun encode(type: Int, seq: Int, payload: ByteArray): ByteArray {
        val raw = byteArrayOf(type.toByte(), seq.toByte()) + payload
        val check = crc(raw); val body = raw + byteArrayOf(check.toByte(), (check shr 8).toByte())
        val out = ArrayList<Byte>(); out.add(0); var pos = 0; var count = 1
        for (b in body) { if (b.toInt() == 0) { out[pos] = count.toByte(); pos = out.size; out.add(0); count = 1 } else { out.add(b); count++ } }
        out[pos] = count.toByte(); out.add(0); return out.toByteArray()
    }
    private fun decode(wire: ByteArray): ByteArray? {
        val out = ArrayList<Byte>(); var i = 0
        while (i < wire.size) { val n = u(wire[i++]); if (n == 0 || i + n - 1 > wire.size) return null; repeat(n-1) { out.add(wire[i++]) }; if (n != 255 && i < wire.size) out.add(0) }
        val b = out.toByteArray(); if (b.size !in 4..244) return null
        val check = u(b[b.size-2]) or (u(b.last()) shl 8)
        return if (crc(b.copyOf(b.size-2)) == check) b else null
    }
    override fun onDestroy() { disconnect(); handler.removeCallbacksAndMessages(null); super.onDestroy() }
    @Composable private fun Screen() {
        var foreground by remember { mutableStateOf(true) }
        val owner = this@MainActivity
        DisposableEffect(owner) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) foreground = false
                if (event == androidx.lifecycle.Lifecycle.Event.ON_START) foreground = true
            }
            owner.lifecycle.addObserver(observer)
            onDispose { owner.lifecycle.removeObserver(observer) }
        }
        LaunchedEffect(modeOpen, ready, foreground) {
            if (ready && foreground && modeOpen.isNotEmpty()) {
                while (true) {
                    delay(if (modeOpen == "SSTV") 12000L else 5000L)
                    if (ready && !busy &&
                        !pendingUserAction &&
                        !pagerTxActive &&
                        !pagerTxConfirm &&
                        !pagerSelectMode &&
                        !pagerDeleteConfirm
                    ) {
                        backgroundRefresh = true

                        if (pagerTxOpen) {
                            busy = true
                            request(0x34)
                        } else {
                            openMode(modeOpen)
                        }
                    }
                }
            }
        }
        BackHandler(modeOpen.isNotEmpty()) {
            when {
                pagerDeleteConfirm -> pagerDeleteConfirm = false

                pagerDeleteQueue.isNotEmpty() -> Unit

                pagerSelectMode -> {
                    pagerSelectMode = false
                    pagerSelected = emptySet()
                }

                pagerTxConfirm -> pagerTxConfirm = false
                pagerTxActive -> Unit
                pagerTxOpen -> pagerTxOpen = false
                else -> modeOpen = ""
            }
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column { Text("RadioConnect", style = MaterialTheme.typography.headlineMedium); Text("RT-950 Pro  /  v0.0.10 DEV", style = MaterialTheme.typography.labelMedium) }
                Text(if (ready) battery else "Offline", color = MaterialTheme.colorScheme.primary)
            }
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                val linked = ready && firmware != "–"
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(8.dp).background(if (linked) Color(0xFF81C784) else MaterialTheme.colorScheme.onSurfaceVariant, CircleShape))
                    Text(if (linked) "Connected" else status, color = if (linked) Color(0xFF81C784) else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                }
                if (ready) Text("$callsign  ·  RadioCore $firmware", color = MaterialTheme.colorScheme.primary)
                val notice = status.contains("failed", true) || status.contains("error", true) || status.contains("invalid", true) || status.contains("mismatch", true) || status.contains("No response", true) || status.contains("returned status", true) || status.contains("truncated", true) || status.startsWith("APRS: message queued") || status.startsWith("APRS: waiting") || status == "No complete image available"
                if (linked && notice) Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                if (busy && modeOpen == "SSTV" && picturePhase in 1..3) {
                    Text(pictureProgress, style = MaterialTheme.typography.labelSmall)
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
                }
            } }
            if (modeOpen.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(
                        onClick = {
                            if (pagerTxOpen) {
                                pagerTxOpen = false
                            } else {
                                modeOpen = ""
                            }
                        },
                        enabled = !pagerTxActive &&
                                !pagerTxConfirm &&
                                !pagerSelectMode &&
                                !pagerDeleteConfirm &&
                                pagerDeleteRemaining.isEmpty() &&
                                pagerDeleteQueue.isEmpty()
                    ) { Text("‹ Home") }
                    Text(if (foreground && ready) "↻ Live" else "Paused", Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.primary)
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (modeOpen) {
                    "" -> {
                        if (!ready) {
                            Button(onClick = { if (scanning) { stopScan(); status = "Scan finished" } else search() }, enabled = !busy && gatt == null, modifier = Modifier.fillMaxWidth()) { Text(if (scanning) "Stop scan" else "Find radio") }
                            devices.forEach { d -> OutlinedButton(onClick = { connect(d) }, enabled = gatt == null, modifier = Modifier.fillMaxWidth()) { Text(d.name ?: d.address) } }
                        } else {
                            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp)) { Text("RADIO CHANNELS", style = MaterialTheme.typography.labelMedium); frequencies.forEachIndexed { i, f -> Text("Slot ${'A'+i}     $f") } } }
                        }
                        Text("Digital modes", style = MaterialTheme.typography.titleLarge)
                        listOf(listOf("APRS" to "Stations & messages", "ACARS" to "Aircraft display"), listOf("POCSAG" to "Pager messages", "SSTV" to "Image gallery")).forEach { modes ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                modes.forEach { (mode, desc) -> Card(onClick = { runUserAction { openMode(mode) } }, enabled = ready && !uiBusy, modifier = Modifier.weight(1f).heightIn(min = 112.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) { Column(Modifier.padding(14.dp)) { Text(mode, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary); Spacer(Modifier.height(8.dp)); Text(desc, style = MaterialTheme.typography.bodySmall) } } }
                            }
                        }
                        if (gatt != null) OutlinedButton(onClick = { disconnect() }, modifier = Modifier.fillMaxWidth()) { Text("Disconnect") }
                    }
                    "APRS" -> {
                        Text("APRS", style = MaterialTheme.typography.headlineMedium)
                        Text("Messages · ${messages.size}/$messageCount", style = MaterialTheme.typography.titleMedium)
                        if (messages.isEmpty()) Text("No messages loaded")
                        messages.forEach { DataCard(it) }
                        OutlinedTextField(recipient, { recipient = it }, label = { Text("Recipient callsign") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(messageText, { messageText = it }, label = { Text("Message (67 ASCII characters max.)") }, modifier = Modifier.fillMaxWidth())
                        Button(onClick = { runUserAction { sendAprs() } }, enabled = ready && !uiBusy && recipient.isNotBlank() && messageText.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Send APRS message") }
                        Text("Heard stations · ${stations.size}/$stationCount", style = MaterialTheme.typography.titleMedium)
                        if (stations.isEmpty()) Text("No stations loaded")
                        stations.forEach { DataCard(it) }
                    }
                    "POCSAG" -> {
                        Text(
                            "POCSAG",
                            style = MaterialTheme.typography.headlineMedium
                        )

                        if (pagerTxOpen) {
                            PagerTxPanel()
                        } else {
                            Button(
                                onClick = {
                                    runUserAction {
                                        pagerTxOpen = true
                                        pagerTxStatus = ""
                                    }
                                },
                                enabled = ready && !uiBusy &&
                                        !pagerTxActive &&
                                        !pagerSelectMode &&
                                        !pagerDeleteConfirm,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("New POCSAG message")
                            }

                            Text("Messages · ${pagerRows.size}")

                            if (pagerRows.isEmpty()) {
                                Text("No pager messages loaded")
                            }

                            if (pagerRows.isNotEmpty()) {
                                if (!pagerSelectMode) {
                                    OutlinedButton(
                                        onClick = {
                                            runUserAction {
                                                if (pagerVersion != null) {
                                                    pagerSelected = emptySet()
                                                    pagerSelectMode = true
                                                }
                                            }
                                        },
                                        enabled = ready && !uiBusy,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Select messages")
                                    }
                                } else {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                pagerSelected = if (
                                                    pagerSelected.size == pagerRows.size
                                                ) {
                                                    emptySet()
                                                } else {
                                                    pagerRows.map { it.seq }.toSet()
                                                }
                                            },
                                            enabled = !uiBusy
                                        ) {
                                            Text(
                                                if (pagerSelected.size == pagerRows.size)
                                                    "Deselect all"
                                                else
                                                    "Select all"
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                pagerSelectMode = false
                                                pagerSelected = emptySet()
                                            },
                                            enabled = !uiBusy
                                        ) {
                                            Text("Cancel")
                                        }
                                    }

                                    Button(
                                        onClick = { pagerDeleteConfirm = true },
                                        enabled = ready && !uiBusy &&
                                                pagerSelected.isNotEmpty() &&
                                                pagerVersion != null,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Delete selected (${pagerSelected.size})")
                                    }
                                }
                            }

                            if (pagerDeleteStatus.isNotBlank()) {
                                Text(
                                    pagerDeleteStatus,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            pagerRows.forEach { PagerMessageCard(it) }

                            PagerDeleteDialog()
                        }
                    }
                    "ACARS" -> {
                        Text("ACARS", style = MaterialTheme.typography.headlineMedium)

                        AcarsDisplay()
                    }
                    "SSTV" -> {
                        Text("SSTV", style = MaterialTheme.typography.headlineMedium)
                        Text("Received images · ${gallery.size}/${pictures.size}")
                        if (pictures.isEmpty()) Text("No complete images found yet")
                        pictures.forEach { (slot, name) -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) { Text("Image $slot · $name"); gallery[slot]?.let { Image(it.asImageBitmap(), contentDescription = "Received SSTV image", modifier = Modifier.fillMaxWidth()) } ?: Text("Waiting for download…") } } }
                    }
                }
            }
        }
    }
    @Composable private fun AcarsDisplay() {
        if (acarsScreen.isBlank()) {
            Text("Waiting for radio display…")
            return
        }
        val lines = acarsScreen.lineSequence().toList()
        if (lines.none { it.startsWith("screen Acars ") }) {
            Text("Open ACARS on the radio to start monitoring.")
            return
        }
        // Only text drawing commands, never state, audio, bar or hint records.
        val draw = Regex("""^t\s+(\d+),(\d+),[^"]*"(.*)"\s*$""")
        val visible = lines.mapNotNull { line ->
            val m = draw.matchEntire(line) ?: return@mapNotNull null
            Triple(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3])
        }.sortedWith(compareBy({ it.second }, { it.first }))
        val header = visible.firstOrNull { it.third.contains(" AM · ") }
        val states = setOf("scanning", "receiving", "listening", "not listening", "not airband")
        val scan = visible.firstOrNull { it.third in states }?.third
        if (header != null || scan != null) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("RECEIVER", style = MaterialTheme.typography.labelMedium)
                    header?.third?.split(" AM · ", limit = 2)?.let { parts ->
                        Text(parts[0] + " MHz · AM", style = MaterialTheme.typography.titleLarge)
                        if (parts.size == 2) Text(parts[1])
                    }
                    scan?.let { Text(it.replaceFirstChar { c -> c.uppercase() }, color = MaterialTheme.colorScheme.primary) }
                }
            }
        }
        val content = visible.filter { it != header && it.third !in states && it.third.isNotBlank() }
        if (content.isEmpty()) Text("Waiting for visible ACARS text…")
        else if (content.any { it.third == "No messages yet" }) {
            DataCard("No messages yet\nWaiting for incoming ACARS signals…")
        } else {
            Text("Radio message view", style = MaterialTheme.typography.titleMedium)
            content.groupBy { it.second }.toSortedMap().values.forEach { row ->
                DataCard(row.joinToString("   ") { it.third })
            }
        }
    }
    @Composable
    private fun PagerTxPanel() {
        if (pagerTxConfirm) {
            AlertDialog(
                onDismissRequest = {
                    pagerTxConfirm = false
                },
                title = {
                    Text("Confirm POCSAG transmission")
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("VFO: ${'A' + pagerTxSlot}")
                        Text("Frequency: ${frequencies[pagerTxSlot]}")
                        Text("Power: ${listOf("LOW", "MID", "HIGH")[pagerTxPower]}")
                        Text("Baud rate: $pagerTxBaud")
                        Text("RIC: $pagerTxRic")
                        Text("Function: ${'A' + pagerTxFunction}")

                        HorizontalDivider()

                        Text(pagerTxText)

                        Text(
                            "The radio will transmit after confirmation.",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (!busy) {
                                pagerTxConfirm = false
                                sendPocsag()
                            }
                        },
                        enabled = ready && !busy && !pagerTxActive
                    ) {
                        Text("Transmit")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { pagerTxConfirm = false }
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }
        val editable = ready && !pagerTxActive && !pagerTxConfirm

        Text(
            "POCSAG Transmitter",
            style = MaterialTheme.typography.titleLarge
        )


        Text(
            "TX frequency - VFO C",
            style = MaterialTheme.typography.labelMedium
        )

        Text(
            frequencies.getOrElse(2) { "Unknown" },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Text("Baud rate")

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(512, 1200, 2400).forEach { baud ->
                FilterChip(
                    selected = pagerTxBaud == baud,
                    onClick = { pagerTxBaud = baud },
                    enabled = editable,
                    label = { Text("$baud") }
                )
            }
        }

        Text("TX power")

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("LOW", "MID", "HIGH").forEachIndexed { i, name ->
                FilterChip(
                    selected = pagerTxPower == i,
                    onClick = { pagerTxPower = i },
                    enabled = editable,
                    label = { Text(name) }
                )
            }
        }

        OutlinedTextField(
            value = pagerTxRic,
            onValueChange = {
                pagerTxRic = it.filter { c -> c in '0'..'9' }.take(7)
            },
            label = { Text("RIC / Pager address") },
            enabled = editable,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Function / Subaddress")

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("A", "B", "C", "D").forEachIndexed { i, name ->
                FilterChip(
                    selected = pagerTxFunction == i,
                    onClick = { pagerTxFunction = i },
                    enabled = editable,
                    label = { Text(name) }
                )
            }
        }

        val maxLength =
            (80 - 6 - callsign.substringBefore("-").length)
                .coerceIn(0, 80)

        OutlinedTextField(
            value = pagerTxText,
            onValueChange = { pagerTxText = it.take(maxLength) },
            label = { Text("Message") },
            enabled = editable,
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        Text("${pagerTxText.length} / $maxLength characters")

        Text(
            "Callsign appended automatically by RadioCore",
            style = MaterialTheme.typography.bodySmall
        )

        Button(
            onClick = { pagerTxConfirm = true },
            enabled = editable && !uiBusy &&
                    (pagerTxRic.toIntOrNull() ?: 0) in 1..2097151 &&
                    pagerTxText.isNotBlank() &&
                    pagerTxText.length <= maxLength &&
                    frequencies.getOrNull(pagerTxSlot)
                        ?.endsWith(" MHz") == true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Send POCSAG message")
        }

        if (pagerTxStatus.isNotBlank()) {
            Text(
                pagerTxStatus,
                color = MaterialTheme.colorScheme.primary
            )
        }

        OutlinedButton(
            onClick = { pagerTxOpen = false },
            enabled = !pagerTxActive && !pagerTxConfirm,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Back to messages")
        }
    }
    @Composable
    private fun PagerDeleteDialog() {
        if (!pagerDeleteConfirm) return

        AlertDialog(
            onDismissRequest = {
                pagerDeleteConfirm = false
            },
            title = {
                Text("Delete POCSAG messages?")
            },
            text = {
                Text(
                    "Delete ${pagerSelected.size} selected " +
                            "message(s) permanently from the radio? " +
                            "This cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pagerDeleteConfirm = false
                        deleteSelectedPagerMessages()
                    },
                    enabled = ready && !busy &&
                            pagerVersion != null &&
                            pagerSelected.isNotEmpty()
                ) {
                    Text(
                        "Delete",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pagerDeleteConfirm = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
    @Composable
    private fun PagerMessageCard(message: PagerMessage) {
        val selected = message.seq in pagerSelected

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (pagerSelectMode) {
                    Checkbox(
                        checked = selected,
                        enabled = !uiBusy && !pagerDeleteConfirm,
                        onCheckedChange = { checked ->
                            pagerSelected = if (checked) {
                                pagerSelected + message.seq
                            } else {
                                pagerSelected - message.seq
                            }
                        }
                    )
                }

                Text(
                    text = message.text,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
    @Composable private fun DataCard(value: String) {
        Card(Modifier.fillMaxWidth()) { Text(value, Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium) }
    }
}
