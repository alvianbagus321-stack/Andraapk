package com.example.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.Log
import com.example.JarvisApp
import com.example.model.ToolResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.UUID
import java.util.concurrent.TimeUnit

data class ShizukuStatusSnapshot(
    val installed: Boolean = false,
    val binderAlive: Boolean = false,
    val isPreV11: Boolean = false,
    val permissionGranted: Boolean = false,
    val uid: Int = -1,
    val version: Int = -1,
    val summary: String = "Memeriksa status Shizuku…"
)

/**
 * Handles ADB, Shizuku, Termux Services, Termux:API, and System Shell execution.
 * Enables JARVIS AI to autonomously leverage Termux environment & background services.
 */
object AdbShizukuManager {

    private const val TAG = "AdbShizukuManager"
    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    private const val SHIZUKU_MANAGER_PACKAGE = "moe.shizuku.manager"
    private const val TERMUX_PACKAGE = "com.termux"
    private const val TERMUX_API_PACKAGE = "com.termux.api"

    /**
     * Checks if Shizuku Manager is installed on device.
     */
    fun isShizukuInstalled(context: Context): Boolean {
        val pm = context.packageManager
        val packages = listOf(SHIZUKU_PACKAGE, SHIZUKU_MANAGER_PACKAGE)
        return packages.any { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
    }

    /**
     * Checks if Termux is installed on device.
     */
    fun isTermuxInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(TERMUX_PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    /**
     * Checks if Termux:API addon is installed on device.
     */
    fun isTermuxApiInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(TERMUX_API_PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    /**
     * Mengecek apakah TERMUX sudah diberi izin penyimpanan (hasil `termux-setup-storage`).
     * Termux menargetkan API 28 (legacy storage), jadi grant WRITE/READ_EXTERNAL_STORAGE
     * menentukan apakah Termux bisa menulis ke /storage/emulated/0 (folder IPC bersama).
     * Return: true = diberikan, false = DITOLAK (penyebab pasti timeout), null = tak terbaca.
     */
    fun isTermuxStorageGranted(context: Context): Boolean? {
        return try {
            val pm = context.packageManager
            val info = pm.getPackageInfo(TERMUX_PACKAGE, PackageManager.GET_PERMISSIONS)
            val perms = info.requestedPermissions ?: return null
            val flags = info.requestedPermissionsFlags ?: return null
            var found = false
            for (i in perms.indices) {
                if (perms[i] == "android.permission.WRITE_EXTERNAL_STORAGE" ||
                    perms[i] == "android.permission.READ_EXTERNAL_STORAGE"
                ) {
                    found = true
                    if ((flags[i] and android.content.pm.PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0) {
                        return true
                    }
                }
            }
            if (found) false else null
        } catch (_: Exception) {
            null
        }
    }

    fun isManageStorageGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun requestAllFilesAccess(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val intent = Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                val intent = Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }

    fun openShizukuManager(context: Context) {
        val packages = listOf(SHIZUKU_MANAGER_PACKAGE, SHIZUKU_PACKAGE)
        for (pkg in packages) {
            val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return
            }
        }
        try {
            val playIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$SHIZUKU_MANAGER_PACKAGE")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(playIntent)
        } catch (_: Exception) {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
        }
    }

    fun openTermux(context: Context) {
        val intent = context.packageManager.getLaunchIntentForPackage(TERMUX_PACKAGE)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } else {
            try {
                val playIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$TERMUX_PACKAGE")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(playIntent)
            } catch (_: Exception) {
                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/packages/com.termux/")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
            }
        }
    }

    // =====================================================================
    // Shizuku: eksekusi shell level ADB (uid 2000/shell) tanpa root.
    // Menggunakan rikka.shizuku.Shizuku (dependensi resmi libs.shizuku.api 13.1.5)
    // dengan sticky binder listener & permission listener.
    // =====================================================================

    private const val SHIZUKU_PERM_REQ_CODE = 8765

    @Volatile
    private var shizukuListenersRegistered = false

    private val _shizukuState = MutableStateFlow(ShizukuStatusSnapshot())
    val shizukuState: StateFlow<ShizukuStatusSnapshot> = _shizukuState.asStateFlow()

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        Log.i(TAG, "Shizuku binder received")
        refreshShizukuState()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        Log.w(TAG, "Shizuku binder dead")
        refreshShizukuState()
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_PERM_REQ_CODE) {
            Log.i(TAG, "Shizuku permission result: ${grantResult == PackageManager.PERMISSION_GRANTED}")
            refreshShizukuState()
        }
    }

    /**
     * Daftarkan sticky binder listener, dead listener, dan permission listener Shizuku.
     * Aman dipanggil berkali-kali (idempoten). Panggil dari Application.onCreate() / MainActivity.
     */
    fun initShizukuListeners(context: Context = JarvisApp.instance) {
        if (!shizukuListenersRegistered) {
            shizukuListenersRegistered = true
            try {
                Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
                Shizuku.addRequestPermissionResultListener(permissionResultListener)
            } catch (t: Throwable) {
                Log.w(TAG, "Gagal memasang listener Shizuku: ${t.message}")
                shizukuListenersRegistered = false
            }
        }
        refreshShizukuState(context)
    }

    fun refreshShizukuState(context: Context = JarvisApp.instance): ShizukuStatusSnapshot {
        val installed = isShizukuInstalled(context)
        val alive = isShizukuBinderAlive()
        val preV11 = if (alive) runCatching { Shizuku.isPreV11() }.getOrDefault(false) else false
        val granted = if (alive && !preV11) shizukuPermissionGranted() else false
        val uid = if (alive) runCatching { Shizuku.getUid() }.getOrDefault(-1) else -1
        val version = if (alive) runCatching { Shizuku.getVersion() }.getOrDefault(-1) else -1
        val summary = when {
            !installed -> "Shizuku belum terpasang (tap Install)"
            !alive -> "Binder Shizuku belum aktif — buka app Shizuku lalu Start, kemudian tap Cek ulang"
            preV11 -> "Versi Shizuku terlalu lama (< v11) — perbarui app Shizuku"
            !granted -> "Izin Shizuku belum diberikan ke app ini — tap Sambungkan untuk meminta izin"
            else -> "Terhubung — shell level ADB aktif (uid=$uid, v$version)"
        }
        val snap = ShizukuStatusSnapshot(
            installed = installed,
            binderAlive = alive,
            isPreV11 = preV11,
            permissionGranted = granted,
            uid = uid,
            version = version,
            summary = summary
        )
        _shizukuState.value = snap
        return snap
    }

    fun getDiagnosticDetails(context: Context = JarvisApp.instance): String {
        val s = refreshShizukuState(context)
        return buildString {
            appendLine("package: ${if (s.installed) "INSTALLED" else "MISSING"}")
            appendLine("pingBinder: ${s.binderAlive}")
            appendLine("isPreV11: ${s.isPreV11}")
            appendLine("permission: ${if (s.permissionGranted) "GRANTED" else "DENIED"}")
            appendLine("uid: ${s.uid}")
            append("version: ${s.version}")
        }
    }

    fun isShizukuBinderAlive(): Boolean = try {
        Shizuku.pingBinder()
    } catch (_: Throwable) {
        false
    }

    fun shizukuPermissionGranted(): Boolean = try {
        if (!Shizuku.pingBinder() || Shizuku.isPreV11()) return false
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) {
        false
    }

    /**
     * Screenshot level-shell via Shizuku (`screencap -p`): selalu mengikuti rotasi
     * layar dan tetap menangkap konten FLAG_SECURE (game/app yang melarang screenshot).
     */
    fun screencapPng(): ByteArray? {
        if (!isShizukuBinderAlive()) return null
        if (!shizukuPermissionGranted()) return null
        val proc = shizukuNewProcess(arrayOf("screencap", "-p")) ?: return null
        return try {
            val bytes = proc.inputStream.readBytes()
            val code = runCatching { proc.waitFor() }.getOrDefault(-1)
            if (code == 0 && bytes.size > 8) bytes else null
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { proc.destroy() }
        }
    }

    /**
     * Tunggu binder Shizuku aktif setelah resume / restart layanan Shizuku.
     */
    fun waitForBinder(timeoutMs: Long = 1000L): Boolean {
        initShizukuListeners()
        if (isShizukuBinderAlive()) {
            refreshShizukuState()
            return true
        }
        try {
            Shizuku.getBinder()
        } catch (_: Throwable) {
        }
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (isShizukuBinderAlive()) {
                refreshShizukuState()
                return true
            }
            try {
                Thread.sleep(100)
            } catch (_: InterruptedException) {
                return false
            }
        }
        refreshShizukuState()
        return isShizukuBinderAlive()
    }

    /** Status koneksi Shizuku yang akurat (membedakan paket, binder, preV11, dan izin). */
    fun diagnose(context: Context = JarvisApp.instance): String = refreshShizukuState(context).summary

    /**
     * Minta izin Shizuku bila terhubung tapi belum diizinkan.
     * @return Pair(permissionGrantedNow, message)
     */
    fun requestPermissionWithStatus(context: Context = JarvisApp.instance): Pair<Boolean, String> {
        initShizukuListeners(context)
        if (!isShizukuInstalled(context)) {
            return false to "Shizuku belum terpasang (paket moe.shizuku.privileged.api tidak ditemukan)"
        }
        if (!waitForBinder(1000L)) {
            return false to "Binder Shizuku belum aktif (pingBinder=false). Buka app Shizuku → Start, lalu tap Cek ulang"
        }
        if (runCatching { Shizuku.isPreV11() }.getOrDefault(false)) {
            return false to "Versi Shizuku terlalu lama (< v11). Perbarui app Shizuku."
        }
        if (shizukuPermissionGranted()) {
            val s = refreshShizukuState(context)
            return true to s.summary
        }
        val requested = shizukuRequestPermission()
        return if (requested) {
            false to "Dialog izin Shizuku dibuka — pilih Izinkan, lalu tap Cek ulang"
        } else {
            false to "Gagal meminta izin Shizuku. Periksa Shizuku → Application management."
        }
    }

    /** Minta izin Shizuku bila terhubung tapi belum diizinkan. @return true=bisa dipakai sekarang. */
    fun requestPermissionIfDenied(): Boolean = requestPermissionWithStatus().first

    /**
     * Kirim keyevent Android via Shizuku (`input keyevent`).
     */
    fun inputKeyevent(keycode: Int): Boolean {
        if (!waitForBinder(600)) return false
        if (!shizukuPermissionGranted()) return false
        val proc = shizukuNewProcess(arrayOf("input", "keyevent", keycode.toString())) ?: return false
        return try {
            val code = runCatching { proc.waitFor() }.getOrDefault(-1)
            code == 0
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { proc.destroy() }
        }
    }

    /**
     * Input teks level-ADB via Shizuku (`input text`), berguna sebagai fallback di WebView/kanvas.
     */
    fun inputTextViaShizuku(text: String): Boolean {
        if (!waitForBinder(500) || !shizukuPermissionGranted()) return false
        val escaped = text.replace(" ", "%s")
        val proc = shizukuNewProcess(arrayOf("input", "text", escaped)) ?: return false
        return try {
            val code = runCatching { proc.waitFor() }.getOrDefault(-1)
            code == 0
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { proc.destroy() }
        }
    }

    /**
     * Jalankan `dumpsys window` via Shizuku (uid shell) ketika shell app biasa diblokir SELinux.
     */
    fun dumpsysWindowViaShizuku(): String? {
        if (!waitForBinder(500) || !shizukuPermissionGranted()) return null
        val res = executeShizukuShell("dumpsys window 2>/dev/null | grep -E 'mCurrentFocus|mFocusedApp|mRotation|mDisplayWidth|mDisplayHeight' | head -20")
        return if (res.status == "ok" && !res.result.isNullOrBlank() && !res.result.startsWith("(sukses")) {
            res.result
        } else {
            null
        }
    }

    // ================= TERMUX-ADB (PENGGANTI SHIZUKU) =================

    /** Termux-ADB siap? (Termux terpasang + binary adb ada -> setup_adb.sh sudah dijalankan) */
    fun isTermuxAdbReady(): Boolean =
        isTermuxInstalled(JarvisApp.instance) &&
            File("/data/data/com.termux/files/usr/bin/adb").exists()

    private const val ADB_OUT_DIR = "/sdcard/JARVIS"

    /**
     * Jalankan `adb shell <cmd>` lewat Termux RUN_COMMAND (pengganti Shizuku).
     */
    fun termuxAdbShell(cmd: String, outFile: String? = null): Boolean {
        val ctx = JarvisApp.instance
        if (!isTermuxAdbReady()) return false
        val redirect = if (outFile != null) " > '$outFile' 2>&1" else ""
        return try {
            sendTermuxRunCommandIntent(
                ctx,
                "/data/data/com.termux/files/usr/bin/bash",
                arrayOf("-c", "adb shell $cmd$redirect")
            )
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Jalankan perintah di lingkungan Termux asli via `com.termux.RUN_COMMAND` dan baca hasilnya
     * lewat file IPC di `/sdcard/JARVIS/termux_ipc` (dipakai fallback bila exec langsung terblokir SELinux).
     */
    fun runTermuxCommandWithOutput(command: String, timeoutMs: Long = 20_000L): Pair<Int, String>? {
        val ctx = JarvisApp.instance
        if (!isTermuxInstalled(ctx) || !isManageStorageGranted()) return null
        val ipcDir = File(ADB_OUT_DIR, "termux_ipc").apply { mkdirs() }
        val jobId = UUID.randomUUID().toString().take(8)
        val outFile = File(ipcDir, "t_${jobId}.out")
        val rcFile = File(ipcDir, "t_${jobId}.rc")
        val doneFile = File(ipcDir, "t_${jobId}.done")
        val script = "export PATH=/data/data/com.termux/files/usr/bin:\$PATH; ($command) > '${outFile.absolutePath}' 2>&1; printf '%s' \"\$?\" > '${rcFile.absolutePath}'; touch '${doneFile.absolutePath}'"
        val sent = sendTermuxRunCommandIntent(
            ctx,
            "/data/data/com.termux/files/usr/bin/bash",
            arrayOf("-lc", script)
        )
        if (!sent) return null
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (doneFile.exists()) {
                val out = runCatching { outFile.readText() }.getOrDefault("").trim()
                val rc = runCatching { rcFile.readText().trim().toInt() }.getOrDefault(0)
                runCatching { outFile.delete(); rcFile.delete(); doneFile.delete() }
                return rc to out
            }
            try {
                Thread.sleep(200)
            } catch (_: InterruptedException) {
                break
            }
        }
        runCatching { outFile.delete(); rcFile.delete(); doneFile.delete() }
        return null
    }

    /** screencap level-ADB via Termux: tembak + tunggu file PNG muncul (maks ~6 dtk). */
    suspend fun termuxScreencapPng(timeoutMs: Long = 6000L): ByteArray? = withContext(Dispatchers.IO) {
        val out = File(ADB_OUT_DIR, "adb_screen.png")
        runCatching { out.delete() }
        if (!termuxAdbShell("exec-out screencap -p", out.absolutePath)) return@withContext null
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (out.exists() && out.length() > 8) {
                delay(150)
                return@withContext runCatching { out.readBytes() }.getOrNull()
            }
            delay(200)
        }
        null
    }

    /** adb shell dengan output TEKS (dibaca balik dari /sdcard/JARVIS/adb_out.txt). */
    suspend fun termuxAdbShellWithOutput(cmd: String, timeoutMs: Long = 6000L): String? = withContext(Dispatchers.IO) {
        val out = File(ADB_OUT_DIR, "adb_out.txt")
        runCatching { out.delete() }
        if (!termuxAdbShell(cmd, out.absolutePath)) return@withContext null
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (out.exists() && out.length() > 0) {
                delay(150)
                return@withContext runCatching { out.readText() }.getOrNull()
            }
            delay(200)
        }
        null
    }

    /** screencap hanya bila binder hidup + izin ada (menunggu binder sebentar). @return bytes PNG/null. */
    fun screencapIfPermitted(): ByteArray? {
        if (!waitForBinder(600)) return null
        if (!shizukuPermissionGranted()) return null
        return screencapPng()
    }

    private fun shizukuRequestPermission(): Boolean = try {
        Shizuku.requestPermission(SHIZUKU_PERM_REQ_CODE)
        true
    } catch (t: Throwable) {
        Log.w(TAG, "Shizuku.requestPermission gagal: ${t.message}")
        false
    }

    /**
     * Shizuku 13.x: `newProcess(String[] cmd, String[] env, String dir)` bersifat private static
     * di `rikka.shizuku.Shizuku` — parameter ke-2 bertipe `String[]` (BUKAN Map!).
     */
    private fun shizukuNewProcess(cmd: Array<String>): Process? = try {
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        method.isAccessible = true
        method.invoke(null, cmd, null, null) as? Process
    } catch (t: Throwable) {
        Log.w(TAG, "Shizuku.newProcess gagal: ${t.message}")
        null
    }

    fun requestShizukuPermission(): ToolResult {
        val ctx = JarvisApp.instance
        initShizukuListeners(ctx)
        if (!isShizukuInstalled(ctx)) {
            return ToolResult(
                "error",
                errorCode = "SHIZUKU_NOT_INSTALLED",
                message = "❌ Shizuku tidak terpasang di perangkat ini (paket moe.shizuku.privileged.api tidak ditemukan).\n" +
                    "Pasang dari Play Store atau https://shizuku.rikka.app/"
            )
        }
        if (!waitForBinder(1000L)) {
            return ToolResult(
                "error",
                errorCode = "SHIZUKU_BINDER_DEAD",
                message = "❌ Shizuku terpasang, tetapi layanan/binder belum aktif (pingBinder=false).\n" +
                    "Buka app Shizuku → tekan Start (Wireless Debugging atau via PC), lalu ulangi."
            )
        }
        if (shizukuPermissionGranted()) {
            return ToolResult("ok", result = "✅ Izin Shizuku sudah aktif (uid=${runCatching { Shizuku.getUid() }.getOrDefault(-1)}). Siap menjalankan perintah.")
        }
        return if (shizukuRequestPermission()) {
            ToolResult("ok", result = "🔑 Dialog izin Shizuku diminta — setujui di layar, lalu panggil adb_via_shizuku lagi.")
        } else {
            ToolResult("error", errorCode = "SHIZUKU_PERMISSION_REQUEST_FAILED", message = "Gagal memanggil dialog izin Shizuku.")
        }
    }

    /** Jalankan perintah dengan uid shell (setara adb shell) via Shizuku. */
    fun executeShizukuShell(command: String): ToolResult {
        val cleanCmd = command.trim()
        if (cleanCmd.isEmpty()) {
            return ToolResult("error", message = "Perintah shell tidak boleh kosong")
        }
        val ctx = JarvisApp.instance
        initShizukuListeners(ctx)
        if (!isShizukuInstalled(ctx)) {
            return ToolResult(
                "error",
                errorCode = "SHIZUKU_NOT_INSTALLED",
                message = "❌ Shizuku tidak terpasang di perangkat ini.\n" +
                    "Pasang Shizuku dari Play Store atau https://shizuku.rikka.app/"
            )
        }
        if (!waitForBinder(1000L)) {
            return ToolResult(
                "error",
                errorCode = "SHIZUKU_BINDER_DEAD",
                message = "❌ Shizuku terpasang, tetapi binder belum terhubung (pingBinder=false).\n" +
                    "Buka app Shizuku → pastikan status Running, lalu tap Sambungkan / Cek ulang di Dashboard Andra Control."
            )
        }
        if (runCatching { Shizuku.isPreV11() }.getOrDefault(false)) {
            return ToolResult(
                "error",
                errorCode = "SHIZUKU_OUTDATED",
                message = "❌ Versi Shizuku terlalu lama (< v11). Perbarui aplikasi Shizuku."
            )
        }
        if (!shizukuPermissionGranted()) {
            return ToolResult(
                "error",
                errorCode = "SHIZUKU_PERMISSION_DENIED",
                message = "❌ Binder Shizuku aktif, tetapi izin untuk Andra Control belum diberikan (checkSelfPermission != GRANTED).\n" +
                    "Panggil {\"tool\":\"adb_via_shizuku\",\"params\":{\"action\":\"permission\"}} atau aktifkan di Shizuku → Application management."
            )
        }
        return try {
            val process = shizukuNewProcess(arrayOf("sh", "-c", cleanCmd))
                ?: return ToolResult(
                    "error",
                    errorCode = "SHIZUKU_NEWPROCESS_FAILED",
                    message = "❌ Gagal memanggil Shizuku.newProcess(). Pastikan izin Shizuku aktif dan aplikasi sudah diperbarui."
                )
            val output = StringBuilder()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val errReader = BufferedReader(InputStreamReader(process.errorStream))
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                output.appendLine(line)
                if (output.length > 20000) { output.appendLine("... [output dipotong]"); break }
            }
            var errLine: String?
            while (errReader.readLine().also { errLine = it } != null) {
                output.appendLine(errLine)
                if (output.length > 20000) break
            }
            val finished = process.waitFor(25, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return ToolResult("error", message = "Perintah timeout setelah 25 detik.")
            }
            val exitCode = process.exitValue()
            val text = output.toString().trim()
            if (exitCode == 0) {
                ToolResult(status = "ok", result = if (text.isNotBlank()) text else "(sukses, tanpa output)")
            } else {
                ToolResult("error", errorCode = "SHIZUKU_EXIT_$exitCode", message = "Exit $exitCode:\n$text")
            }
        } catch (e: Throwable) {
            ToolResult("error", message = "Gagal menjalankan via Shizuku: ${e.message}")
        }
    }

    /**
     * Executes shell command on Android with Termux / Linux environment.
     */
    fun executeShell(command: String, workingDir: File? = null): ToolResult {
        val cleanCmd = command.trim()
        if (cleanCmd.isEmpty()) {
            return ToolResult("error", message = "Perintah shell tidak boleh kosong")
        }

        return try {
            val context = JarvisApp.instance
            val scriptsDir = File(context.filesDir, "scripts").apply { if (!exists()) mkdirs() }
            val workDir = workingDir ?: scriptsDir

            val termuxPy3 = File("/data/data/com.termux/files/usr/bin/python3")
            val termuxPy = File("/data/data/com.termux/files/usr/bin/python")

            var processedCmd = cleanCmd
            if (processedCmd.startsWith("python3 ") || processedCmd == "python3" || processedCmd.startsWith("python ") || processedCmd == "python") {
                val pyBinaryPath = when {
                    termuxPy3.exists() -> termuxPy3.absolutePath
                    termuxPy.exists() -> termuxPy.absolutePath
                    else -> null
                }
                if (pyBinaryPath != null) {
                    processedCmd = if (processedCmd.startsWith("python3")) {
                        processedCmd.replaceFirst("python3", pyBinaryPath)
                    } else {
                        processedCmd.replaceFirst("python", pyBinaryPath)
                    }
                }
            }

            val pathEnv = listOf(
                "/data/data/com.termux/files/usr/bin",
                "/data/data/com.termux/files/usr/bin/applets",
                "/system/bin",
                "/system/xbin",
                "/vendor/bin",
                "/sbin",
                "/product/bin",
                "/apex/com.android.runtime/bin",
                "/apex/com.android.art/bin"
            ).joinToString(":")

            val builder = ProcessBuilder("sh", "-c", processedCmd)
                .directory(workDir)
                .redirectErrorStream(true)

            val env = builder.environment()
            env["PATH"] = pathEnv + ":" + (env["PATH"] ?: "")
            env["HOME"] = "/data/data/com.termux/files/home"
            env["PREFIX"] = "/data/data/com.termux/files/usr"
            env["LD_LIBRARY_PATH"] = "/data/data/com.termux/files/usr/lib"
            env["TMPDIR"] = context.cacheDir.absolutePath
            env["TERM"] = "xterm-256color"

            val process = builder.start()
            val output = StringBuilder()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            var line: String?

            while (reader.readLine().also { line = it } != null) {
                output.appendLine(line)
                if (output.length > 20000) {
                    output.appendLine("... [Output terminal dipotong untuk kestabilan]")
                    break
                }
            }

            val finished = process.waitFor(25, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return ToolResult("error", message = "Perintah timeout setelah 25 detik.")
            }

            val exitCode = process.exitValue()
            val resultText = output.toString().trim()

            if (exitCode == 0) {
                val finalOutput = if (resultText.isNotBlank()) resultText else "(Perintah sukses dieksekusi tanpa output, exit code: 0)"
                ToolResult(status = "ok", result = finalOutput)
            } else {
                val isPyNotFound = resultText.contains("python: inaccessible or not found", ignoreCase = true) ||
                        resultText.contains("python3: inaccessible or not found", ignoreCase = true) ||
                        (exitCode == 127 && cleanCmd.contains("python"))

                val customErrMsg = if (isPyNotFound) {
                    val termuxNote = if (isTermuxInstalled(JarvisApp.instance)) {
                        "Termux terpasang — buka Termux lalu ketik: pkg update && pkg install python"
                    } else {
                        "Termux TIDAK terpasang di perangkat ini. Pasang dari F-Droid: https://f-droid.org/packages/com.termux/ lalu di Termux: pkg install python"
                    }
                    "❌ PERINTAH PYTHON TIDAK DITEMUKAN / DITOLAK SISTEM (Exit Code $exitCode)\n\n" +
                    "Cara Mengatasi:\n" +
                    "1. $termuxNote\n" +
                    "2. Atau gunakan tool 'termux_python' bawaan JARVIS (ada pre-check + panduan).\n\n" +
                    "Detail Error: $resultText"
                } else {
                    "Perintah selesai dengan kode $exitCode:\n$resultText"
                }

                ToolResult(
                    status = if (resultText.isNotBlank()) "ok" else "error",
                    result = if (resultText.isNotBlank()) resultText else null,
                    errorCode = "SHELL_EXIT_$exitCode",
                    message = customErrMsg
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Shell execution exception: ${e.message}", e)
            ToolResult(
                status = "error",
                errorCode = "SHELL_EXCEPTION",
                message = "Gagal menjalankan shell: ${e.localizedMessage ?: e.message}"
            )
        }
    }

    /**
     * Termux Service Manager: Controls background daemon, services, and Python agent process.
     */
    fun manageTermuxService(action: String, serviceName: String = "jarvis_agent"): ToolResult {
        val context = JarvisApp.instance
        val act = action.lowercase().trim()
        val sName = serviceName.trim().ifBlank { "jarvis_agent" }

        return when (act) {
            "status", "check" -> {
                // Toybox Android tidak punya "ps aux" (dulu error: ps: bad aux) — pakai "ps -A".
                val statusCmd = "ps -A 2>/dev/null | grep -E 'python|node|termux|ssh|agent' | grep -v grep || echo '__NO_AGENT__'"
                val res = executeShell(statusCmd)
                val out = res.result ?: ""
                if (!isTermuxInstalled(context)) {
                    ToolResult(
                        "ok",
                        result = "ℹ️ Status Termux Service:\n" +
                                "Termux TIDAK terpasang di perangkat ini, sehingga tidak ada service Termux yang bisa dikelola.\n" +
                                "Proses agent JARVIS sendiri berjalan di dalam app (uid ${android.os.Process.myUid()}).\n" +
                                "Untuk fitur penuh (python/pkg/service): pasang Termux dari F-Droid → https://f-droid.org/packages/com.termux/"
                    )
                } else if (out.contains("__NO_AGENT__") || out.isBlank()) {
                    ToolResult("ok", result = "ℹ️ Status Termux Service:\nTidak ada background service python/agent yang sedang aktif saat ini.")
                } else {
                    ToolResult("ok", result = "🟢 Termux Service Status:\n$out")
                }
            }

            "start", "run_agent", "up" -> {
                // If Termux app is installed, also send RunCommand Intent for background execution
                val commandStr = "cd /data/data/com.termux/files/home 2>/dev/null || true; nohup python3 agent.py > agent.log 2>&1 & echo 'JARVIS Agent Service started in background (PID: '$!')'"
                val shellRes = executeShell(commandStr)
                if (isTermuxInstalled(context)) {
                    sendTermuxRunCommandIntent(context, "/data/data/com.termux/files/usr/bin/python3", arrayOf("agent.py"))
                }
                ToolResult("ok", result = "🚀 Memulai Termux Service '$sName':\n${shellRes.result ?: shellRes.message ?: "Service diluncurkan di background."}")
            }

            "stop", "down", "kill" -> {
                val killCmd = "pkill -f '$sName' || pkill -f 'agent.py' || echo 'No active service found matching $sName'"
                val res = executeShell(killCmd)
                ToolResult("ok", result = "🛑 Menghentikan Termux Service '$sName':\n${res.result ?: res.message ?: "Service dihentikan."}")
            }

            "restart" -> {
                val restartCmd = "pkill -f '$sName' 2>/dev/null || true; sleep 1; nohup python3 agent.py > agent.log 2>&1 & echo 'Service restarted'"
                val res = executeShell(restartCmd)
                ToolResult("ok", result = "🔄 Restart Termux Service '$sName':\n${res.result ?: res.message ?: "Service berhasil di-restart."}")
            }

            "list" -> {
                val listCmd = "ls -la /data/data/com.termux/files/usr/var/service 2>/dev/null || echo 'Direktori service: Tidak ada service runit khusus terdaftar. Anda dapat menjalankan service custom via start/run_agent.'"
                val res = executeShell(listCmd)
                ToolResult("ok", result = "📋 Daftar Termux Services:\n${res.result ?: res.message}")
            }

            else -> {
                ToolResult("error", message = "Aksi service '$action' tidak dikenali. Pilih: status, start, stop, restart, list, run_agent")
            }
        }
    }

    /**
     * Termux:API Unified Runner
     */
    fun executeTermuxApi(command: String, args: String = ""): ToolResult {
        val cleanCmd = command.lowercase().trim().removePrefix("termux-")
        val fullApiCmd = if (args.isNotBlank()) "termux-$cleanCmd $args" else "termux-$cleanCmd"

        val res = executeShell(fullApiCmd)
        if (res.status == "ok" && !res.result.isNullOrBlank() && !res.result.contains("not found")) {
            return ToolResult("ok", result = "📱 Termux:API ($cleanCmd):\n${res.result}")
        }

        // Graceful fallback for essential features if termux-api binary is not in PATH
        val context = JarvisApp.instance
        return kotlinx.coroutines.runBlocking {
            when (cleanCmd) {
                "battery", "battery-status" -> ToolManager.executeCustomLogic(context, "battery", org.json.JSONObject())
                "vibrate" -> {
                    val duration = try { args.trim().split(" ").last().toLong() } catch (_: Exception) { 300L }
                    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                    vibrator?.vibrate(duration)
                    ToolResult("ok", result = "📳 Perangkat digetarkan selama ${duration}ms")
                }
                "torch" -> {
                    val enable = args.contains("on", ignoreCase = true) || args.contains("1")
                    val params = org.json.JSONObject().put("enable", enable)
                    ToolManager.executeCustomLogic(context, "flashlight_toggle", params)
                }
                "toast" -> {
                    val message = args.ifBlank { "Pesan dari JARVIS Termux" }
                    android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
                    ToolResult("ok", result = "💬 Toast ditampilkan: \"$message\"")
                }
                "clipboard-get" -> ToolManager.executeCustomLogic(context, "clipboard_read", org.json.JSONObject())
                "clipboard-set" -> {
                    val params = org.json.JSONObject().put("text", args)
                    ToolManager.executeCustomLogic(context, "clipboard_write", params)
                }
                "notification" -> {
                    val params = org.json.JSONObject().put("title", "Termux API").put("message", args)
                    ToolManager.executeCustomLogic(context, "send_notification", params)
                }
                else -> res
            }
        }
    }

    /**
     * Termux Package Manager Tool (pkg install, update, list, search)
     */
    fun executeTermuxPkg(action: String, packageName: String = ""): ToolResult {
        val act = action.lowercase().trim()
        val pkg = packageName.trim()

        // Guard: 'pkg' hanya ada di Termux asli. Tanpa ini error mentah "pkg: not found".
        if (!isTermuxInstalled(JarvisApp.instance)) {
            return ToolResult(
                "error",
                errorCode = "TERMUX_NOT_INSTALLED",
                message = "❌ Termux TIDAK terpasang di perangkat ini — 'pkg' tidak tersedia.\n\n" +
                        "Cara mengatasi:\n" +
                        "1. Pasang Termux dari F-Droid: https://f-droid.org/packages/com.termux/\n" +
                        "2. Buka Termux, jalankan: pkg update && pkg install <nama-paket>\n" +
                        "3. Setelah terpasang, panggil tool ini lagi."
            )
        }

        val cmd = when (act) {
            "install", "add" -> {
                if (pkg.isBlank()) return ToolResult("error", message = "Nama package tidak boleh kosong untuk install")
                "/data/data/com.termux/files/usr/bin/pkg install -y $pkg"
            }
            "update", "upgrade" -> "/data/data/com.termux/files/usr/bin/pkg update -y"
            "list", "list-installed" -> "/data/data/com.termux/files/usr/bin/pkg list-installed"
            "search", "find" -> {
                if (pkg.isBlank()) return ToolResult("error", message = "Keyword pencarian package tidak boleh kosong")
                "/data/data/com.termux/files/usr/bin/pkg search $pkg"
            }
            "uninstall", "remove" -> {
                if (pkg.isBlank()) return ToolResult("error", message = "Nama package tidak boleh kosong untuk uninstall")
                "/data/data/com.termux/files/usr/bin/pkg uninstall -y $pkg"
            }
            else -> "/data/data/com.termux/files/usr/bin/pkg $act $pkg"
        }

        val direct = executeShell(cmd)
        val combined = "${direct.result.orEmpty()} ${direct.message.orEmpty()}"
        if (direct.status == "ok" && !combined.contains("inaccessible or not found", ignoreCase = true)) {
            return direct
        }
        // Fallback resmi: jalankan di dalam proses Termux via com.termux.RUN_COMMAND (bypass isolasi SELinux)
        val shortCmd = cmd.replace("/data/data/com.termux/files/usr/bin/pkg", "pkg")
        val viaTermux = runTermuxCommandWithOutput(shortCmd, timeoutMs = 45_000L)
        if (viaTermux != null) {
            val (rc, out) = viaTermux
            return if (rc == 0) {
                ToolResult("ok", result = if (out.isNotBlank()) out else "(pkg selesai tanpa output)")
            } else {
                ToolResult("error", errorCode = "TERMUX_PKG_EXIT_$rc", message = "Exit $rc via Termux RUN_COMMAND:\n$out")
            }
        }
        return direct
    }

    /**
     * Direct Python Execution in Termux (dengan fallback otomatis via com.termux.RUN_COMMAND)
     */
    fun executeTermuxPython(code: String, filename: String = "script.py"): ToolResult {
        val cleanCode = code.trim()
        if (cleanCode.isEmpty()) {
            return ToolResult("error", message = "Kode Python tidak boleh kosong")
        }

        val context = JarvisApp.instance
        val scriptsDir = File(context.filesDir, "scripts").apply { if (!exists()) mkdirs() }
        val scriptFile = File(scriptsDir, filename.ifBlank { "inline_${System.currentTimeMillis()}.py" })

        // Pre-check di shell lokal
        val probe = executeShell("command -v python3 || command -v python || ls /data/data/com.termux/files/usr/bin/python3 2>/dev/null || echo '__NO_PYTHON__'")
        val directAvailable = !probe.result.isNullOrBlank() && !probe.result.contains("__NO_PYTHON__")

        if (directAvailable) {
            return try {
                scriptFile.writeText(cleanCode)
                scriptFile.setExecutable(true)
                val direct = executeShell("python3 \"${scriptFile.absolutePath}\"", scriptsDir)
                val combined = "${direct.result.orEmpty()} ${direct.message.orEmpty()}"
                if (direct.status == "ok" && !combined.contains("inaccessible or not found", ignoreCase = true)) {
                    direct
                } else {
                    runPythonViaTermuxIpc(cleanCode, filename) ?: direct
                }
            } catch (e: Exception) {
                ToolResult("error", message = "Gagal menjalankan script Python: ${e.message}")
            }
        }

        // Fallback via Termux RUN_COMMAND (diperlukan bila SELinux memblokir akses /data/data/com.termux dari app)
        if (isTermuxInstalled(context)) {
            runPythonViaTermuxIpc(cleanCode, filename)?.let { return it }
        }

        val termuxHint = if (isTermuxInstalled(context)) {
            "Termux terpasang — pastikan 'allow-external-apps=true' di ~/.termux/termux.properties, aktifkan izin penyimpanan (termux-setup-storage), lalu jalankan: pkg install python"
        } else {
            "Termux BELUM terpasang di perangkat ini. Pasang dari F-Droid: https://f-droid.org/packages/com.termux/ lalu di Termux jalankan: pkg install python"
        }
        return ToolResult(
            "error",
            errorCode = "PYTHON_NOT_FOUND",
            message = "❌ Interpreter python3 tidak ditemukan di shell lokal maupun via RUN_COMMAND Termux.\n\n" +
                "Cara mengatasi:\n" +
                "1. $termuxHint\n" +
                "2. Lalu panggil lagi tool ini atau tool 'termux_command'."
        )
    }

    private fun runPythonViaTermuxIpc(cleanCode: String, filename: String): ToolResult? {
        if (!isManageStorageGranted()) return null
        val sharedDir = File(ADB_OUT_DIR, "termux_ipc").apply { mkdirs() }
        val safeName = filename.ifBlank { "inline_${System.currentTimeMillis()}.py" }.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val sharedScript = File(sharedDir, safeName)
        runCatching { sharedScript.writeText(cleanCode) }.getOrNull() ?: return null
        val viaTermux = runTermuxCommandWithOutput("python3 '${sharedScript.absolutePath}'", timeoutMs = 30_000L)
        return viaTermux?.let { (rc, out) ->
            if (rc == 0) {
                ToolResult("ok", result = if (out.isNotBlank()) out else "(python3 selesai tanpa output)")
            } else {
                ToolResult("error", errorCode = "TERMUX_PYTHON_EXIT_$rc", message = "Exit $rc via Termux python3:\n$out")
            }
        }
    }

    /**
     * Termux File Operations (read, write, list, delete, mkdir)
     */
    fun executeTermuxFile(action: String, path: String, content: String = ""): ToolResult {
        val act = action.lowercase().trim()
        val targetPath = path.trim()
        if (targetPath.isBlank()) {
            return ToolResult("error", message = "Path file/direktori tidak boleh kosong")
        }

        return when (act) {
            "read", "cat" -> executeShell("cat \"$targetPath\"")
            "list", "ls" -> executeShell("ls -la \"$targetPath\"")
            "mkdir" -> executeShell("mkdir -p \"$targetPath\" && echo 'Direktori dibuat: $targetPath'")
            "delete", "rm" -> executeShell("rm -rf \"$targetPath\" && echo 'File/direktori dihapus: $targetPath'")
            "write", "save" -> {
                val context = JarvisApp.instance
                try {
                    val file = if (targetPath.startsWith("/")) File(targetPath) else File(context.filesDir, targetPath)
                    file.parentFile?.mkdirs()
                    file.writeText(content)
                    ToolResult("ok", result = "📁 Berhasil menyimpan konten (${content.length} karakter) ke file: ${file.absolutePath}")
                } catch (e: Exception) {
                    executeShell("cat << 'EOF' > \"$targetPath\"\n$content\nEOF\necho 'File disimpan via shell'")
                }
            }
            else -> ToolResult("error", message = "Aksi file '$action' tidak dikenali. Pilih: read, write, list, delete, mkdir")
        }
    }

    /**
     * Sends execution request directly to Termux via Intent broadcast
     */
    fun sendTermuxRunCommandIntent(context: Context, executablePath: String, arguments: Array<String> = emptyArray()): Boolean {
        return try {
            val intent = Intent().apply {
                setClassName(TERMUX_PACKAGE, "com.termux.app.RunCommandService")
                action = "com.termux.RUN_COMMAND"
                putExtra("com.termux.RUN_COMMAND_PATH", executablePath)
                putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arguments)
                putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home")
                putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
            }
            try {
                context.startService(intent)
            } catch (ise: IllegalStateException) {
                // Pembatasan background-start (Android 8+/MIUI): coba jalur foreground.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    throw ise
                }
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to send Termux RUN_COMMAND intent: ${e.message}")
            lastTermuxIntentError = "${e.javaClass.simpleName}: ${e.message}"
            false
        }
    }

    /** Pesan error terakhir saat gagal mengirim intent RUN_COMMAND ke Termux (untuk diagnosa). */
    @Volatile
    var lastTermuxIntentError: String? = null
        private set
}
