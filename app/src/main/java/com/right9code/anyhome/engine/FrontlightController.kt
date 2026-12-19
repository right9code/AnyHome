package com.right9code.anyhome.engine

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.Executors

/**
 * Bigme HiBreak / B6 front light control (TI LM3630A dual-string driver).
 *
 * Mirrors the approach used by bigmelight.koplugin: write the driver nodes
 * directly when they are writable, otherwise fall back to a single `su` call.
 * Both channels are independent; Android's generic brightness is never touched.
 */
object FrontlightController {
    private const val TAG = "FrontlightController"
    private const val DEV_DIR = "/sys/bus/i2c/devices/2-0036"
    private const val COLD_PATH = "$DEV_DIR/lm3630a_cold_light"
    private const val WARM_PATH = "$DEV_DIR/lm3630a_warm_light"
    private const val PREFS_NAME = "frontlight_prefs"
    private const val KEY_LAST_COLD = "last_cold"
    private const val KEY_LAST_WARM = "last_warm"
    const val MAX_VALUE = 255

    private var appContext: Context? = null
    private var turningOff = false

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var currentCold: Int = 0
        private set

    @Volatile
    var currentWarm: Int = 0
        private set

    @Volatile
    var rootAvailable: Boolean = false
        private set

    @Volatile
    var driverAvailable: Boolean = false
        private set

    private var directIoAvailable = false
    private var syncScheduled = false

    private var rootProcess: Process? = null
    private var rootWriter: BufferedWriter? = null
    private var rootReader: BufferedReader? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        executor.execute {
            val sp = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (sp != null) {
                lastCold = sp.getInt(KEY_LAST_COLD, 0)
                lastWarm = sp.getInt(KEY_LAST_WARM, 0)
            }
            rootAvailable = hasRoot()
            driverAvailable = File(COLD_PATH).exists() && File(WARM_PATH).exists()
            // Make the nodes writable once, the way the KOReader plugin does.
            if (!isWritable()) runRoot("chmod 666 $COLD_PATH $WARM_PATH")
            directIoAvailable = isWritable()
            currentCold = readNode(COLD_PATH)
            currentWarm = readNode(WARM_PATH)
            Log.d(TAG, "cold=$currentCold warm=$currentWarm root=$rootAvailable direct=$directIoAvailable")
        }
    }

    fun refresh() {
        executor.execute {
            currentCold = readNode(COLD_PATH)
            currentWarm = readNode(WARM_PATH)
        }
    }

    private fun hasRoot(): Boolean = runRoot("id").contains("uid=0")

    private fun isWritable(): Boolean = try {
        val c = File(COLD_PATH)
        val w = File(WARM_PATH)
        c.canWrite() && w.canWrite()
    } catch (e: Exception) {
        false
    }

    private fun readNode(path: String): Int {
        try {
            val sysfs = FileInputStream(File(path)).bufferedReader().use {
                it.readLine()?.trim()?.toIntOrNull()
            }
            if (sysfs != null) return sysfs
        } catch (_: Exception) {
            // SELinux blocks direct sysfs reads for apps; fall through to root.
        }
        return runRoot("cat $path").trim().toIntOrNull() ?: 0
    }

    private fun ensureRootShell(): Pair<BufferedWriter, BufferedReader>? {
        synchronized(this) {
            val proc = rootProcess
            if (proc != null && proc.isAlive && rootWriter != null && rootReader != null) {
                return rootWriter!! to rootReader!!
            }
            closeRootShell()
            return try {
                val p = ProcessBuilder("su").redirectErrorStream(true).start()
                val w = BufferedWriter(OutputStreamWriter(p.outputStream))
                val r = BufferedReader(InputStreamReader(p.inputStream))
                val marker = "ROOT_READY_${System.nanoTime()}"
                w.write("echo $marker\n")
                w.flush()
                var ready = false
                while (true) {
                    val line = r.readLine() ?: break
                    if (line == marker) { ready = true; break }
                }
                if (!ready) {
                    p.destroy()
                    null
                } else {
                    rootProcess = p
                    rootWriter = w
                    rootReader = r
                    w to r
                }
            } catch (e: Exception) {
                Log.w(TAG, "failed to open persistent root shell", e)
                null
            }
        }
    }

    private fun closeRootShell() {
        synchronized(this) {
            try { rootWriter?.close() } catch (_: Exception) {}
            try { rootReader?.close() } catch (_: Exception) {}
            try { rootProcess?.destroy() } catch (_: Exception) {}
            rootWriter = null
            rootReader = null
            rootProcess = null
        }
    }

    private fun runRoot(cmd: String): String {
        val (writer, reader) = ensureRootShell() ?: return runRootFallback(cmd)
        val marker = "CMD_DONE_${System.nanoTime()}"
        return try {
            writer.write("$cmd; echo $marker\n")
            writer.flush()
            val sb = StringBuilder()
            while (true) {
                val line = reader.readLine() ?: throw java.io.IOException("root shell closed")
                if (line == marker) break
                if (sb.isNotEmpty()) sb.append('\n')
                sb.append(line)
            }
            sb.toString().trim()
        } catch (e: Exception) {
            Log.w(TAG, "persistent root shell failed: $cmd", e)
            closeRootShell()
            runRootFallback(cmd)
        }
    }

    private fun runRootFallback(cmd: String): String = try {
        val process = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
        val out = process.inputStream.bufferedReader().readText().trim()
        process.waitFor()
        out
    } catch (e: Exception) {
        Log.w(TAG, "root command failed: $cmd", e)
        ""
    }

    fun adjustCold(context: Context, delta: Int): Int {
        val next = (currentCold + delta).coerceIn(0, MAX_VALUE)
        setCold(context, next)
        return next
    }

    fun adjustWarm(context: Context, delta: Int): Int {
        val next = (currentWarm + delta).coerceIn(0, MAX_VALUE)
        setWarm(context, next)
        return next
    }

    fun setCold(context: Context, value: Int) {
        val v = value.coerceIn(0, MAX_VALUE)
        if (v == currentCold) return
        currentCold = v
        writeNode(COLD_PATH, v)
        scheduleSystemSync(context)
    }

    fun setWarm(context: Context, value: Int) {
        val v = value.coerceIn(0, MAX_VALUE)
        if (v == currentWarm) return
        currentWarm = v
        writeNode(WARM_PATH, v)
        scheduleSystemSync(context)
    }

    fun setBoth(context: Context, cold: Int, warm: Int) {
        setCold(context, cold)
        setWarm(context, warm)
    }

    /** Returns true when the light ends up ON. Remembers the last levels. */
    @Synchronized
    fun toggleLight(context: Context): Boolean {
        refreshNow()
        return if (currentCold > 0 || currentWarm > 0) {
            lastCold = currentCold
            lastWarm = currentWarm
            saveLast()
            turningOff = true
            setCold(context, 0)
            setWarm(context, 0)
            turningOff = false
            false
        } else {
            val c = if (lastCold > 0) lastCold else 0
            val w = if (lastWarm > 0) lastWarm else 18
            setCold(context, c)
            setWarm(context, w)
            true
        }
    }

    @Volatile
    private var lastCold = 0

    @Volatile
    private var lastWarm = 0

    private fun saveLast() {
        val sp = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return
        sp.edit()
            .putInt(KEY_LAST_COLD, lastCold)
            .putInt(KEY_LAST_WARM, lastWarm)
            .apply()
    }

    fun refreshNow() {
        currentCold = readNode(COLD_PATH)
        currentWarm = readNode(WARM_PATH)
    }

    /** Only sync Bigme's own keys so its UI reflects the change. */
    private fun scheduleSystemSync(context: Context) {
        if (!turningOff && (currentCold > 0 || currentWarm > 0)) {
            lastCold = currentCold
            lastWarm = currentWarm
            saveLast()
        }
        if (syncScheduled) return
        syncScheduled = true
        mainHandler.postDelayed({
            syncScheduled = false
            val c = currentCold
            val w = currentWarm
            executor.execute {
                try {
                    val cmd = "settings put system ColdValue $c; " +
                        "settings put system LastColdLight $c; " +
                        "settings put system WarmValue $w; " +
                        "settings put system LastWarmLight $w"
                    if (rootAvailable) {
                        runRoot(cmd)
                    } else {
                        val tokens = listOf(
                            "ColdValue" to c, "LastColdLight" to c,
                            "WarmValue" to w, "LastWarmLight" to w
                        )
                        for ((key, value) in tokens) {
                            try {
                                Settings.System.putInt(context.contentResolver, key, value)
                            } catch (_: Exception) {
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "failed to sync light settings", e)
                }
            }
        }, 200)
    }

    private fun writeNode(path: String, value: Int) {
        if (directIoAvailable) {
            try {
                FileOutputStream(File(path)).use { os ->
                    os.write(value.toString().toByteArray())
                    os.flush()
                }
                return
            } catch (e: Exception) {
                directIoAvailable = false
            }
        }
        executor.execute { runRoot("echo $value > $path") }
    }

    fun statusText(): String =
        "Cool $currentCold/$MAX_VALUE · Warm $currentWarm/$MAX_VALUE · " +
            (if (directIoAvailable) "direct" else if (rootAvailable) "root" else "no access")
}
