package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.example.model.ErrorCodes
import com.example.model.RectBounds
import com.example.model.ToolResult
import com.example.model.UiElementInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class JarvisAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "JarvisAccessService"

        private val _isConnected = MutableStateFlow(false)
        val isConnected = _isConnected.asStateFlow()

        private val _currentApp = MutableStateFlow("Unknown")
        val currentApp = _currentApp.asStateFlow()

        private val _lastNonImeApp = MutableStateFlow("Unknown")
        val lastNonImeApp = _lastNonImeApp.asStateFlow()

        @Volatile
        var instance: JarvisAccessibilityService? = null

        /** Snapshot layar terakhir untuk diff_screen (verifikasi before/after aksi). */
        @Volatile
        private var lastDiffSnapshot: ScreenSnapshot? = null
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
        Log.i(TAG, "JarvisAccessibilityService connected successfully")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString()
            if (!pkg.isNullOrBlank()) {
                _currentApp.value = pkg
                if (!isImePackage(pkg)) {
                    _lastNonImeApp.value = pkg
                }
            }
        }
    }

    fun isImePackage(pkg: String?): Boolean {
        if (pkg.isNullOrBlank()) return false
        val lower = pkg.lowercase()
        if (lower.contains("inputmethod") ||
            lower.contains("gboard") ||
            lower.contains("honeyboard") ||
            lower.contains("swiftkey") ||
            lower.contains("keyboard") ||
            lower.contains("latinime") ||
            lower.contains("swype") ||
            lower.contains("fleksy") ||
            lower.contains(".ime")
        ) return true
        return try {
            val defaultIme = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            val imePkg = defaultIme?.substringBefore('/')?.trim()
            !imePkg.isNullOrBlank() && pkg.equals(imePkg, ignoreCase = true)
        } catch (_: Exception) {
            false
        }
    }

    private fun isBoundsOnScreen(bounds: Rect, screenW: Int, screenH: Int): Boolean {
        return bounds.width() > 0 &&
            bounds.height() > 0 &&
            bounds.right > 0 &&
            bounds.bottom > 0 &&
            bounds.left < screenW &&
            bounds.top < screenH
    }

    override fun onInterrupt() {
        Log.w(TAG, "JarvisAccessibilityService interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        _isConnected.value = false
        Log.i(TAG, "JarvisAccessibilityService destroyed")
    }

    /**
     * Swipe DUA JARI serentak: di app remote desktop (StarDesk/AnyDesk/dll) gerakan dua
     * jari diteruskan sebagai RODA MOUSE di PC — halaman PC ikut ter-gulung. Berbeda
     * dengan swipe 1 jari yang menjadi mouse-drag (menyeleksi teks, TIDAK menggulung).
     * Di app Android biasa tetap berfungsi sebagai scroll biasa.
     */
    suspend fun twoFingerSwipeCoordinates(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long): ToolResult =
        suspendCoroutine { cont ->
            val safeDuration = durationMs.coerceIn(50L, 2500L)
            val off = 48f
            val p1 = Path().apply { moveTo(x1 - off, y1); lineTo(x2 - off, y2) }
            val p2 = Path().apply { moveTo(x1 + off, y1); lineTo(x2 + off, y2) }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(p1, 0, safeDuration))
                .addStroke(GestureDescription.StrokeDescription(p2, 0, safeDuration))
                .build()
            val dispatched = dispatchGesture(gesture, object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    cont.resume(
                        ToolResult(
                            status = "ok",
                            result = "Two-finger swipe (${x1.toInt()}, ${y1.toInt()})->(${x2.toInt()}, ${y2.toInt()}) in ${safeDuration}ms"
                        )
                    )
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    cont.resume(
                        ToolResult(
                            status = "error",
                            errorCode = ErrorCodes.GESTURE_FAILED,
                            message = "Two-finger swipe dibatalkan sistem",
                            retryable = true
                        )
                    )
                }
            }, null)
            if (!dispatched) {
                cont.resume(
                    ToolResult(
                        status = "error",
                        errorCode = ErrorCodes.GESTURE_FAILED,
                        message = "Gagal dispatch two-finger gesture",
                        retryable = true
                    )
                )
            }
        }

    /** Package name app yang sedang tampil di depan (termasuk IME jika sedang fokus). */
    fun foregroundPackageName(): String? = try {
        rootInActiveWindow?.packageName?.toString()
    } catch (_: Exception) {
        null
    }

    /** Package name app di depan dengan mengabaikan keyboard/IME agar app di belakang keyboard tetap terdeteksi. */
    fun foregroundNonImePackageName(): String? {
        val raw = foregroundPackageName()
        if (!raw.isNullOrBlank() && !isImePackage(raw)) return raw
        try {
            val windowList = windows
            if (!windowList.isNullOrEmpty()) {
                for (w in windowList) {
                    if (w.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                        val pkg = w.root?.packageName?.toString()
                        if (!pkg.isNullOrBlank() && !isImePackage(pkg)) {
                            return pkg
                        }
                    }
                }
            }
        } catch (_: Exception) { }
        return _lastNonImeApp.value.takeIf { it.isNotBlank() && it != "Unknown" }
    }

    /**
     * Inspects active window hierarchy and returns structured UI elements.
     * Uses windows fallback and rootInActiveWindow with interactive window support.
     */
    fun readScreenElements(): List<UiElementInfo> {
        val elements = mutableListOf<UiElementInfo>()
        val counter = AtomicInteger(1)
        val metrics = ScreenshotManager.getScreenMetrics(this)
        val screenW = metrics.widthPixels.coerceAtLeast(1)
        val screenH = metrics.heightPixels.coerceAtLeast(1)

        // Primary: rootInActiveWindow
        val root = rootInActiveWindow
        if (root != null) {
            traverseNode(root, elements, counter, 0, 30, screenW, screenH)
            if (elements.isNotEmpty()) {
                return elements
            }
        }

        // Fallback 1: check all active interactive windows (flagRetrieveInteractiveWindows)
        try {
            val windowList = windows
            if (!windowList.isNullOrEmpty()) {
                for (w in windowList) {
                    val wRoot = w.root ?: continue
                    traverseNode(wRoot, elements, counter, 0, 30, screenW, screenH)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error querying windows list: ${e.message}")
        }

        return elements
    }

    private fun traverseNode(
        node: AccessibilityNodeInfo?,
        outList: MutableList<UiElementInfo>,
        counter: AtomicInteger,
        depth: Int,
        maxDepth: Int,
        screenW: Int,
        screenH: Int
    ) {
        if (node == null || depth > maxDepth) return

        val bounds = Rect()
        node.getBoundsInScreen(bounds)

        // Filter elemen off-screen / ukuran nol / koordinat negatif penuh
        val hasBounds = isBoundsOnScreen(bounds, screenW, screenH)
        val text = node.text?.toString()?.trim() ?: ""
        val contentDesc = node.contentDescription?.toString()?.trim() ?: ""
        val viewId = node.viewIdResourceName?.toString() ?: ""
        val isClickable = node.isClickable
        val isEditable = node.isEditable
        val isScrollable = node.isScrollable

        val hasMeaningfulContent = text.isNotEmpty() || contentDesc.isNotEmpty() || viewId.isNotEmpty()
        val isInteractive = isClickable || isEditable || isScrollable || node.isCheckable

        if (hasBounds && (hasMeaningfulContent || isInteractive)) {
            val elementId = if (viewId.isNotBlank()) {
                viewId
            } else {
                "elem_${counter.getAndIncrement()}"
            }

            val rectBounds = RectBounds(
                left = bounds.left,
                top = bounds.top,
                right = bounds.right,
                bottom = bounds.bottom,
                width = bounds.width(),
                height = bounds.height(),
                centerX = bounds.centerX(),
                centerY = bounds.centerY()
            )

            outList.add(
                UiElementInfo(
                    id = elementId,
                    text = text,
                    contentDescription = contentDesc,
                    viewId = viewId,
                    className = node.className?.toString() ?: "",
                    bounds = rectBounds,
                    isClickable = isClickable,
                    isEditable = isEditable,
                    isScrollable = isScrollable,
                    packageName = node.packageName?.toString() ?: ""
                )
            )
        }

        val childCount = node.childCount
        for (i in 0 until childCount) {
            val child = node.getChild(i)
            traverseNode(child, outList, counter, depth + 1, maxDepth, screenW, screenH)
        }
    }

    /**
     * Taps the screen at given coordinates using real touch injection.
     */
    suspend fun tapCoordinates(x: Float, y: Float): ToolResult = suspendCoroutine { cont ->
        com.example.ui.JarvisOverlayManager.showTapPointer(this, x, y)
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x, y)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, 45)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        val dispatched = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                cont.resume(ToolResult(status = "ok", result = "Tapped at (${x.toInt()}, ${y.toInt()})"))
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                cont.resume(
                    ToolResult(
                        status = "error",
                        errorCode = ErrorCodes.GESTURE_FAILED,
                        message = "Tap gesture was cancelled by system at (${x.toInt()}, ${y.toInt()})",
                        retryable = true
                    )
                )
            }
        }, null)

        if (!dispatched) {
            cont.resume(
                ToolResult(
                    status = "error",
                    errorCode = ErrorCodes.GESTURE_FAILED,
                    message = "System rejected gesture dispatch for coordinates (${x.toInt()}, ${y.toInt()})",
                    retryable = true
                )
            )
        }
    }

    /**
     * Swipes between coordinates with duration.
     */
    suspend fun swipeCoordinates(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long): ToolResult =
        suspendCoroutine { cont ->
            com.example.ui.JarvisOverlayManager.showTapPointer(this, x1, y1)
            com.example.ui.JarvisOverlayManager.showTapPointer(this, x2, y2)
            val safeDuration = durationMs.coerceIn(50L, 2500L)
            val path = Path().apply {
                moveTo(x1, y1)
                lineTo(x2, y2)
            }
            val stroke = GestureDescription.StrokeDescription(path, 0, safeDuration)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()

            val dispatched = dispatchGesture(gesture, object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    cont.resume(
                        ToolResult(
                            status = "ok",
                            result = "Swiped from (${x1.toInt()}, ${y1.toInt()}) to (${x2.toInt()}, ${y2.toInt()}) in ${safeDuration}ms"
                        )
                    )
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    cont.resume(
                        ToolResult(
                            status = "error",
                            errorCode = ErrorCodes.GESTURE_FAILED,
                            message = "Swipe gesture was cancelled by system",
                            retryable = true
                        )
                    )
                }
            }, null)

            if (!dispatched) {
                cont.resume(
                    ToolResult(
                        status = "error",
                        errorCode = ErrorCodes.GESTURE_FAILED,
                        message = "System rejected swipe gesture dispatch",
                        retryable = true
                    )
                )
            }
        }

    /**
     * Tahan di (x1, y1) selama holdMs lalu seret tanpa melepas jari ke (x2, y2) dalam moveMs.
     * Berguna untuk drag-and-drop elemen (Canva, launcher icon, slider, timeline).
     */
    suspend fun holdAndDrag(
        x1: Float,
        y1: Float,
        holdMs: Long,
        x2: Float,
        y2: Float,
        moveMs: Long
    ): ToolResult = suspendCoroutine { cont ->
        com.example.ui.JarvisOverlayManager.showTapPointer(this, x1, y1)
        val safeHold = holdMs.coerceIn(100L, 4000L)
        val safeMove = moveMs.coerceIn(80L, 4000L)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val holdPath = Path().apply {
                moveTo(x1, y1)
                lineTo(x1, y1)
            }
            val holdStroke = GestureDescription.StrokeDescription(holdPath, 0L, safeHold, true)
            val holdGesture = GestureDescription.Builder().addStroke(holdStroke).build()
            val dispatched = dispatchGesture(holdGesture, object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    com.example.ui.JarvisOverlayManager.showTapPointer(this@JarvisAccessibilityService, x2, y2)
                    val movePath = Path().apply {
                        moveTo(x1, y1)
                        lineTo(x2, y2)
                    }
                    val moveStroke = holdStroke.continueStroke(movePath, 0L, safeMove, false)
                    val moveGesture = GestureDescription.Builder().addStroke(moveStroke).build()
                    val moved = dispatchGesture(moveGesture, object : GestureResultCallback() {
                        override fun onCompleted(gestureDescription: GestureDescription?) {
                            cont.resume(
                                ToolResult(
                                    status = "ok",
                                    result = "Hold & drag OK: tahan (${x1.toInt()}, ${y1.toInt()}) ${safeHold}ms → seret ke (${x2.toInt()}, ${y2.toInt()}) dalam ${safeMove}ms"
                                )
                            )
                        }

                        override fun onCancelled(gestureDescription: GestureDescription?) {
                            cont.resume(
                                ToolResult(
                                    status = "error",
                                    errorCode = ErrorCodes.GESTURE_FAILED,
                                    message = "Fase drag pada hold_and_drag dibatalkan sistem",
                                    retryable = true
                                )
                            )
                        }
                    }, null)
                    if (!moved) {
                        cont.resume(
                            ToolResult(
                                status = "error",
                                errorCode = ErrorCodes.GESTURE_FAILED,
                                message = "Sistem menolak fase drag lanjutan (continueStroke)",
                                retryable = true
                            )
                        )
                    }
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    cont.resume(
                        ToolResult(
                            status = "error",
                            errorCode = ErrorCodes.GESTURE_FAILED,
                            message = "Fase tahan (hold) pada hold_and_drag dibatalkan sistem",
                            retryable = true
                        )
                    )
                }
            }, null)
            if (!dispatched) {
                cont.resume(
                    ToolResult(
                        status = "error",
                        errorCode = ErrorCodes.GESTURE_FAILED,
                        message = "Sistem menolak gesture hold_and_drag",
                        retryable = true
                    )
                )
            }
        } else {
            // Fallback API < 26: satu stroke lambat tanpa continueStroke
            val path = Path().apply {
                moveTo(x1, y1)
                lineTo(x2, y2)
            }
            val stroke = GestureDescription.StrokeDescription(path, 0L, (safeHold + safeMove).coerceIn(100L, 6000L))
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            val dispatched = dispatchGesture(gesture, object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    cont.resume(
                        ToolResult(
                            status = "ok",
                            result = "Hold & drag (fallback API <26) OK: (${x1.toInt()}, ${y1.toInt()}) → (${x2.toInt()}, ${y2.toInt()}) total ${safeHold + safeMove}ms"
                        )
                    )
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    cont.resume(
                        ToolResult(
                            status = "error",
                            errorCode = ErrorCodes.GESTURE_FAILED,
                            message = "Hold & drag dibatalkan sistem",
                            retryable = true
                        )
                    )
                }
            }, null)
            if (!dispatched) {
                cont.resume(
                    ToolResult(
                        status = "error",
                        errorCode = ErrorCodes.GESTURE_FAILED,
                        message = "Sistem menolak gesture hold_and_drag",
                        retryable = true
                    )
                )
            }
        }
    }

    /**
     * Taps an element by ID, viewId, or label with multi-window lookup.
     */
    /**
     * Swipe mengikuti kurva Bezier kubik — gerakan menyerupai jari manusia
     * (bukan garis lurus robotik). Param bend: -1.0..1.0 = kelengkungan relatif
     * terhadap panjang swipe (positif melengkung ke kiri arah gerak, negatif ke kanan).
     */
    suspend fun bezierSwipe(
        x1: Float, y1: Float, x2: Float, y2: Float,
        durationMs: Long, bend: Float = 0.35f
    ): ToolResult = suspendCoroutine { cont ->
        com.example.ui.JarvisOverlayManager.showTapPointer(this, x1, y1)
        com.example.ui.JarvisOverlayManager.showTapPointer(this, x2, y2)
        val safeDuration = durationMs.coerceIn(80L, 3000L)
        val dx = x2 - x1
        val dy = y2 - y1
        val dist = kotlin.math.sqrt(dx * dx + dy * dy)
        // Vektor tegak lurus arah swipe
        val px = if (dist > 0f) -dy / dist else 0f
        val py = if (dist > 0f) dx / dist else 0f
        val bow = bend.coerceIn(-1f, 1f) * dist * 0.35f
        val c1x = x1 + dx * 0.30f + px * bow
        val c1y = y1 + dy * 0.30f + py * bow
        val c2x = x1 + dx * 0.70f + px * bow
        val c2y = y1 + dy * 0.70f + py * bow

        val path = Path().apply {
            moveTo(x1, y1)
            cubicTo(c1x, c1y, c2x, c2y, x2, y2)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, safeDuration)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        val dispatched = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                cont.resume(
                    ToolResult(
                        status = "ok",
                        result = "Bezier swipe OK: (${x1.toInt()}, ${y1.toInt()}) → (${x2.toInt()}, ${y2.toInt()}) bend=$bend in ${safeDuration}ms (kurva manusiawi)"
                    )
                )
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                cont.resume(
                    ToolResult(
                        status = "error",
                        errorCode = ErrorCodes.GESTURE_FAILED,
                        message = "Bezier swipe dibatalkan sistem",
                        retryable = true
                    )
                )
            }
        }, null)

        if (!dispatched) {
            cont.resume(
                ToolResult(
                    status = "error",
                    errorCode = ErrorCodes.GESTURE_FAILED,
                    message = "Sistem menolak gesture bezier swipe",
                    retryable = true
                )
            )
        }
    }

    suspend fun tapElement(identifier: String): ToolResult {
        var node: AccessibilityNodeInfo? = null

        // 1. Search in rootInActiveWindow
        val root = rootInActiveWindow
        if (root != null) {
            node = findNodeByIdentifier(root, identifier)
        }

        // 2. Fallback: search across all active interactive windows
        if (node == null) {
            try {
                for (w in (windows ?: emptyList())) {
                    val wRoot = w.root ?: continue
                    val found = findNodeByIdentifier(wRoot, identifier)
                    if (found != null) {
                        node = found
                        break
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error looking up element in windows: ${e.message}")
            }
        }

        if (node == null) {
            return ToolResult(
                status = "error",
                errorCode = ErrorCodes.ELEMENT_NOT_FOUND,
                message = "Element '$identifier' was not found on active screen",
                retryable = true
            )
        }

        // Try direct accessibility click action first
        if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return ToolResult(status = "ok", result = "Clicked element '$identifier' via accessibility action")
        }

        // Fallback: tap at the center coordinates of the node bounds
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        if (bounds.width() > 0 && bounds.height() > 0) {
            val cx = bounds.centerX().toFloat()
            val cy = bounds.centerY().toFloat()
            return tapCoordinates(cx, cy)
        }

        return ToolResult(
            status = "error",
            errorCode = ErrorCodes.ELEMENT_NOT_FOUND,
            message = "Element '$identifier' has zero bounds or is obscured",
            retryable = true
        )
    }

    /**
     * Sets text on an element using ACTION_SET_TEXT.
     * Supports verification (re-reading node text), clipboard ACTION_PASTE fallback,
     * and Shizuku `input text` fallback for WebView/Canva inputs.
     */
    fun typeText(targetId: String?, text: String, verifyText: Boolean = false): ToolResult {
        var targetNode: AccessibilityNodeInfo? = null
        val root = rootInActiveWindow

        // 1. If targetId is provided, look for it in root and other windows
        if (!targetId.isNullOrBlank()) {
            if (root != null) {
                targetNode = findNodeByIdentifier(root, targetId)
            }
            if (targetNode == null) {
                for (w in (windows ?: emptyList())) {
                    val wRoot = w.root ?: continue
                    targetNode = findNodeByIdentifier(wRoot, targetId)
                    if (targetNode != null) break
                }
            }
        }

        // 2. If no targetId or targetId node is not editable, try active focused input
        if (targetNode == null || !targetNode.isEditable) {
            val focusedNode = root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (focusedNode != null && focusedNode.isEditable) {
                targetNode = focusedNode
            }
        }

        // 3. Search active windows for input focus
        if (targetNode == null || !targetNode.isEditable) {
            for (w in (windows ?: emptyList())) {
                val wRoot = w.root ?: continue
                val focused = wRoot.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                if (focused != null && focused.isEditable) {
                    targetNode = focused
                    break
                }
            }
        }

        // 4. Fallback: find the first editable node on screen
        if (targetNode == null || !targetNode.isEditable) {
            if (root != null) {
                val editable = findFirstEditableNode(root)
                if (editable != null) targetNode = editable
            }
        }
        if (targetNode == null || !targetNode.isEditable) {
            for (w in (windows ?: emptyList())) {
                val wRoot = w.root ?: continue
                val editable = findFirstEditableNode(wRoot)
                if (editable != null) {
                    targetNode = editable
                    break
                }
            }
        }

        if (targetNode == null) {
            return ToolResult(
                status = "error",
                errorCode = ErrorCodes.ELEMENT_NOT_FOUND,
                message = "No editable input element found on screen. Tap an input field to focus it first.",
                retryable = true
            )
        }

        // Ensure the node has input focus
        targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)

        // 1. Primary standard text insertion via ACTION_SET_TEXT
        val arguments = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        var success = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
        var methodUsed = "ACTION_SET_TEXT"
        val isWebView = targetNode.className?.toString()?.contains("WebView", ignoreCase = true) == true
        val shouldVerify = verifyText || isWebView

        fun matchesExpected(node: AccessibilityNodeInfo): Boolean {
            return try {
                node.refresh()
                val actual = node.text?.toString() ?: ""
                actual == text || (text.isNotEmpty() && actual.contains(text))
            } catch (_: Exception) {
                false
            }
        }

        if (success && shouldVerify) {
            try { Thread.sleep(150L) } catch (_: Exception) { }
            if (!matchesExpected(targetNode)) {
                Log.w(TAG, "typeText verification mismatch after ACTION_SET_TEXT (isWebView=$isWebView); trying fallbacks")
                success = false
            }
        }

        // 2. Fallback: clipboard ACTION_PASTE
        if (!success) {
            try {
                val clipboard = getSystemService(CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                if (clipboard != null) {
                    val clip = android.content.ClipData.newPlainText("JARVIS_INPUT", text)
                    clipboard.setPrimaryClip(clip)
                    val pasted = targetNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
                    if (pasted) {
                        methodUsed = "ACTION_PASTE"
                        if (shouldVerify) {
                            try { Thread.sleep(150L) } catch (_: Exception) { }
                            success = matchesExpected(targetNode)
                        } else {
                            success = true
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Paste fallback failed: ${e.message}")
            }
        }

        // 3. Fallback: Shizuku `input text` (membantu di WebView/Canva canvas input)
        if (!success && AdbShizukuManager.isShizukuBinderAlive() && AdbShizukuManager.shizukuPermissionGranted()) {
            val shizukuOk = AdbShizukuManager.inputTextViaShizuku(text)
            if (shizukuOk) {
                methodUsed = "Shizuku input text"
                success = if (shouldVerify) {
                    try { Thread.sleep(180L) } catch (_: Exception) { }
                    matchesExpected(targetNode)
                } else {
                    true
                }
            }
        }

        return if (success) {
            val verifiedNote = if (shouldVerify) " (terverifikasi)" else ""
            ToolResult(status = "ok", result = "Text '$text' successfully typed via $methodUsed$verifiedNote")
        } else {
            val actualAfter = try {
                targetNode.refresh()
                targetNode.text?.toString() ?: ""
            } catch (_: Exception) { "" }
            ToolResult(
                status = "error",
                errorCode = ErrorCodes.GESTURE_FAILED,
                message = if (shouldVerify && actualAfter != text) {
                    "Teks tidak ter-commit di input (${if (isWebView) "WebView" else "node"}). Terbaca setelah input: '$actualAfter'. Pastikan field fokus atau aktifkan Shizuku untuk fallback `input text`."
                } else {
                    "Target input field rejected text input (node may be secure, WebView canvas, or read-only)"
                },
                retryable = true
            )
        }
    }

    private fun findFocusedEditableNode(): AccessibilityNodeInfo? {
        val root = rootInActiveWindow
        val focused = root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (focused != null) return focused
        try {
            for (w in (windows ?: emptyList())) {
                val f = w.root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                if (f != null) return f
            }
        } catch (_: Exception) { }
        return null
    }

    /**
     * Dispatches global system actions, editing actions, and hardware/IME key events.
     */
    fun pressKey(keycodeStr: String): ToolResult {
        val key = keycodeStr.trim().uppercase().removePrefix("KEYCODE_")

        // 1. Cek key editing/IME lebih dulu agar "BACKSPACE" tidak salah cocok ke "BACK"
        when (key) {
            "ENTER", "RETURN" -> {
                val focused = findFocusedEditableNode()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && focused != null) {
                    if (focused.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)) {
                        return ToolResult(status = "ok", result = "Executed IME ENTER on focused input")
                    }
                }
                if (AdbShizukuManager.inputKeyevent(66)) {
                    return ToolResult(status = "ok", result = "Executed KEYCODE_ENTER (66) via Shizuku")
                }
                return ToolResult(
                    status = "error",
                    errorCode = ErrorCodes.GESTURE_FAILED,
                    message = "Gagal menekan ENTER: node fokus tidak mendukung ACTION_IME_ENTER dan Shizuku tidak aktif.",
                    retryable = true
                )
            }
            "SEARCH" -> {
                val focused = findFocusedEditableNode()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && focused != null) {
                    if (focused.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)) {
                        return ToolResult(status = "ok", result = "Executed IME SEARCH on focused input")
                    }
                }
                if (AdbShizukuManager.inputKeyevent(84)) {
                    return ToolResult(status = "ok", result = "Executed KEYCODE_SEARCH (84) via Shizuku")
                }
                return ToolResult(
                    status = "error",
                    errorCode = ErrorCodes.GESTURE_FAILED,
                    message = "Gagal menekan SEARCH: aktifkan Shizuku atau ketuk tombol cari di keyboard.",
                    retryable = true
                )
            }
            "BACKSPACE", "DEL", "DELETE" -> {
                if (AdbShizukuManager.inputKeyevent(67)) {
                    return ToolResult(status = "ok", result = "Executed KEYCODE_DEL (67) via Shizuku")
                }
                val focused = findFocusedEditableNode()
                if (focused != null && focused.isEditable) {
                    val cur = focused.text?.toString() ?: ""
                    if (cur.isNotEmpty()) {
                        val trimmed = cur.dropLast(1)
                        val args = Bundle().apply {
                            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, trimmed)
                        }
                        if (focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                            return ToolResult(status = "ok", result = "Deleted 1 character via ACTION_SET_TEXT")
                        }
                    } else {
                        return ToolResult(status = "ok", result = "Input sudah kosong (tidak ada karakter untuk dihapus)")
                    }
                }
                return ToolResult(
                    status = "error",
                    errorCode = ErrorCodes.GESTURE_FAILED,
                    message = "Gagal menekan BACKSPACE: tidak ada input editable yang fokus dan Shizuku tidak aktif.",
                    retryable = true
                )
            }
            "COPY" -> {
                val focused = findFocusedEditableNode()
                if (focused != null && focused.performAction(AccessibilityNodeInfo.ACTION_COPY)) {
                    return ToolResult(status = "ok", result = "Executed ACTION_COPY on focused element")
                }
                if (AdbShizukuManager.inputKeyevent(278)) {
                    return ToolResult(status = "ok", result = "Executed KEYCODE_COPY (278) via Shizuku")
                }
                return ToolResult(status = "error", errorCode = ErrorCodes.GESTURE_FAILED, message = "Gagal COPY: tidak ada teks terpilih atau Shizuku tidak aktif.")
            }
            "PASTE" -> {
                val focused = findFocusedEditableNode()
                if (focused != null && focused.performAction(AccessibilityNodeInfo.ACTION_PASTE)) {
                    return ToolResult(status = "ok", result = "Executed ACTION_PASTE on focused element")
                }
                if (AdbShizukuManager.inputKeyevent(279)) {
                    return ToolResult(status = "ok", result = "Executed KEYCODE_PASTE (279) via Shizuku")
                }
                return ToolResult(status = "error", errorCode = ErrorCodes.GESTURE_FAILED, message = "Gagal PASTE: tidak ada input fokus atau Shizuku tidak aktif.")
            }
            "SELECT_ALL" -> {
                val focused = findFocusedEditableNode()
                val len = focused?.text?.length ?: 0
                if (focused != null && len > 0) {
                    val args = Bundle().apply {
                        putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0)
                        putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, len)
                    }
                    if (focused.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, args)) {
                        return ToolResult(status = "ok", result = "Executed SELECT_ALL (0..$len) on focused input")
                    }
                }
                return ToolResult(status = "error", errorCode = ErrorCodes.GESTURE_FAILED, message = "Gagal SELECT_ALL: tidak ada input berteks yang fokus.")
            }
            "TAB" -> return sendShizukuKey(61, "TAB")
            "SPACE" -> {
                if (AdbShizukuManager.inputKeyevent(62)) {
                    return ToolResult(status = "ok", result = "Executed KEYCODE_SPACE (62) via Shizuku")
                }
                val focused = findFocusedEditableNode()
                if (focused != null && focused.isEditable) {
                    val next = (focused.text?.toString() ?: "") + " "
                    val args = Bundle().apply {
                        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, next)
                    }
                    if (focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                        return ToolResult(status = "ok", result = "Inserted SPACE via ACTION_SET_TEXT")
                    }
                }
                return ToolResult(status = "error", errorCode = ErrorCodes.GESTURE_FAILED, message = "Gagal menekan SPACE: Shizuku tidak aktif dan tidak ada input editable fokus.")
            }
            "ESCAPE", "ESC" -> return sendShizukuKey(111, "ESCAPE")
            "VOLUME_UP", "VOL_UP" -> return sendShizukuKey(24, "VOLUME_UP")
            "VOLUME_DOWN", "VOL_DOWN" -> return sendShizukuKey(25, "VOLUME_DOWN")
            "PAGE_UP", "PGUP" -> return sendShizukuKey(92, "PAGE_UP")
            "PAGE_DOWN", "PGDN" -> return sendShizukuKey(93, "PAGE_DOWN")
            "DPAD_UP" -> return sendShizukuKey(19, "DPAD_UP")
            "DPAD_DOWN" -> return sendShizukuKey(20, "DPAD_DOWN")
            "DPAD_LEFT" -> return sendShizukuKey(21, "DPAD_LEFT")
            "DPAD_RIGHT" -> return sendShizukuKey(22, "DPAD_RIGHT")
            "DPAD_CENTER" -> return sendShizukuKey(23, "DPAD_CENTER")
        }

        // 2. Global system actions
        val action = when {
            key == "HOME" || key.contains("HOME") -> GLOBAL_ACTION_HOME
            key == "BACK" || key.contains("BACK") -> GLOBAL_ACTION_BACK
            key.contains("RECENT") || key.contains("APP_SWITCH") -> GLOBAL_ACTION_RECENTS
            key.contains("NOTIFICATION") -> GLOBAL_ACTION_NOTIFICATIONS
            key.contains("QUICK_SETTINGS") -> GLOBAL_ACTION_QUICK_SETTINGS
            key.contains("POWER") -> GLOBAL_ACTION_POWER_DIALOG
            key.contains("LOCK") -> GLOBAL_ACTION_LOCK_SCREEN
            else -> null
        }

        if (action == null) {
            return ToolResult(
                status = "error",
                errorCode = ErrorCodes.INVALID_ARGUMENTS,
                message = "Unknown or unsupported keycode action: $keycodeStr. Didukung: HOME, BACK, RECENTS, NOTIFICATIONS, QUICK_SETTINGS, POWER, LOCK, ENTER, SEARCH, BACKSPACE/DEL, TAB, SPACE, ESCAPE, VOLUME_UP/DOWN, PAGE_UP/DOWN, DPAD_*, COPY, PASTE, SELECT_ALL.",
                retryable = false
            )
        }

        val success = performGlobalAction(action)
        return if (success) {
            ToolResult(status = "ok", result = "Executed system action: $key")
        } else {
            ToolResult(
                status = "error",
                errorCode = ErrorCodes.GESTURE_FAILED,
                message = "Global action $key was not performed by system",
                retryable = true
            )
        }
    }

    private fun sendShizukuKey(code: Int, name: String): ToolResult {
        return if (AdbShizukuManager.inputKeyevent(code)) {
            ToolResult(status = "ok", result = "Executed KEYCODE_$name ($code) via Shizuku")
        } else {
            ToolResult(
                status = "error",
                errorCode = ErrorCodes.GESTURE_FAILED,
                message = "Tombol $name memerlukan Shizuku aktif untuk mengirim keyevent $code.",
                retryable = true
            )
        }
    }

    /**
     * Launches an application by package name or friendly name.
     */
    fun openApp(packageNameOrQuery: String): ToolResult {
        val targetPkg = when (packageNameOrQuery.lowercase().trim()) {
            "youtube" -> "com.google.android.youtube"
            "chrome", "browser" -> "com.android.chrome"
            "settings" -> "com.android.settings"
            "termux" -> "com.termux"
            "camera" -> "com.google.android.GoogleCamera"
            "maps" -> "com.google.android.apps.maps"
            "gmail" -> "com.google.android.gm"
            "playstore", "play store" -> "com.android.vending"
            "whatsapp" -> "com.whatsapp"
            "calculator" -> "com.google.android.calculator"
            "shizuku" -> "moe.shizuku.privileged.api"
            else -> packageNameOrQuery.trim()
        }

        var intent = packageManager.getLaunchIntentForPackage(targetPkg)

        // Fallback: search installed applications if targetPkg was partial or name-based
        if (intent == null) {
            try {
                val installed = packageManager.getInstalledApplications(0)
                val matched = installed.firstOrNull { appInfo ->
                    appInfo.packageName.contains(targetPkg, ignoreCase = true) ||
                    packageManager.getApplicationLabel(appInfo).toString().contains(targetPkg, ignoreCase = true)
                }
                if (matched != null) {
                    intent = packageManager.getLaunchIntentForPackage(matched.packageName)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed searching installed apps: ${e.message}")
            }
        }

        if (intent == null) {
            return ToolResult(
                status = "error",
                errorCode = ErrorCodes.APP_NOT_FOUND,
                message = "Application '$packageNameOrQuery' is not installed or has no launcher activity",
                retryable = false
            )
        }

        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or
            Intent.FLAG_ACTIVITY_CLEAR_TOP
        )
        return try {
            val resolvedPkg = intent.component?.packageName ?: targetPkg
            val before = currentApp.value
            if (before.equals(resolvedPkg, ignoreCase = true)) {
                return ToolResult(status = "ok", result = "✅ Aplikasi '$resolvedPkg' sudah berada di foreground.")
            }
            startActivity(intent)
            // Verifikasi foreground: tunggu accessibility event melaporkan app target (maks 3 dtk).
            // Dulu tool ini "tidak persist" karena sekadar startActivity tanpa konfirmasi.
            var now = currentApp.value
            var waitedMs = 0
            while (waitedMs < 3000 && !now.equals(resolvedPkg, ignoreCase = true)) {
                Thread.sleep(250)
                waitedMs += 250
                now = currentApp.value
            }
            if (now.equals(resolvedPkg, ignoreCase = true)) {
                ToolResult(status = "ok", result = "✅ Aplikasi '$resolvedPkg' terbuka & terverifikasi sebagai foreground (setelah ${waitedMs}ms).")
            } else {
                ToolResult(
                    status = "ok",
                    result = "⚠️ Perintah buka '$resolvedPkg' terkirim, tetapi foreground belum terkonfirmasi setelah ${waitedMs}ms (terdeteksi: '$now'). " +
                            "Verifikasi dengan 'get_current_app'/'dumpsys_window', lalu coba lagi bila perlu."
                )
            }
        } catch (e: Exception) {
            ToolResult(
                status = "error",
                errorCode = ErrorCodes.APP_NOT_FOUND,
                message = "Failed to launch '$targetPkg': ${e.message}",
                retryable = false
            )
        }
    }

    /**
     * Implements Level 1 app close (navigating to Home/Recents) as specified in §3.
     */
    fun closeApp(packageName: String): ToolResult {
        performGlobalAction(GLOBAL_ACTION_HOME)
        return ToolResult(
            status = "ok",
            result = "Minimized application '$packageName' to home screen (Level 1 UX close)"
        )
    }

    /**
     * Takes screenshot on Android 11+ via AccessibilityService fallback.
     */
    fun takeScreenshotCompat(onResult: (Bitmap?) -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        val hardwareBitmap = Bitmap.wrapHardwareBuffer(
                            screenshot.hardwareBuffer,
                            screenshot.colorSpace
                        )
                        val copy = hardwareBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                        screenshot.hardwareBuffer.close()
                        onResult(copy)
                    }

                    override fun onFailure(errorCode: Int) {
                        Log.e(TAG, "Accessibility screenshot failed with error code: $errorCode")
                        onResult(null)
                    }
                }
            )
        } else {
            onResult(null)
        }
    }

    /**
     * Traverses active window tree and collects interactive or text UI elements.
     */
    fun getScreenElements(): List<UiElementInfo> {
        val root = rootInActiveWindow ?: return emptyList()
        val metrics = ScreenshotManager.getScreenMetrics(this)
        val screenW = metrics.widthPixels.coerceAtLeast(1)
        val screenH = metrics.heightPixels.coerceAtLeast(1)
        val list = mutableListOf<UiElementInfo>()
        fun traverse(node: AccessibilityNodeInfo?) {
            if (node == null) return
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            val onScreen = isBoundsOnScreen(bounds, screenW, screenH)
            if (onScreen && (node.isClickable || !node.text.isNullOrBlank() || !node.contentDescription.isNullOrBlank())) {
                val rectBounds = RectBounds(
                    left = bounds.left,
                    top = bounds.top,
                    right = bounds.right,
                    bottom = bounds.bottom,
                    width = bounds.width(),
                    height = bounds.height(),
                    centerX = bounds.centerX(),
                    centerY = bounds.centerY()
                )
                list.add(
                    UiElementInfo(
                        id = node.viewIdResourceName ?: "element_${list.size}",
                        text = node.text?.toString() ?: "",
                        contentDescription = node.contentDescription?.toString() ?: "",
                        viewId = node.viewIdResourceName ?: "",
                        className = node.className?.toString() ?: "",
                        bounds = rectBounds,
                        isClickable = node.isClickable,
                        isEditable = node.isEditable,
                        isScrollable = node.isScrollable,
                        packageName = node.packageName?.toString() ?: ""
                    )
                )
            }
            for (i in 0 until node.childCount) {
                traverse(node.getChild(i))
            }
        }
        traverse(root)
        return list
    }

    /**
     * Mencari elemen UI yang cocok dengan teks (label tombol, judul, deskripsi, view id).
     * Pencarian case-insensitive & partial match — untuk agent loop & tap_by_text.
     */
    fun findElementsByText(query: String): List<UiElementInfo> {
        val q = query.trim()
        if (q.isBlank()) return emptyList()
        return getScreenElements().filter { el ->
            el.text.contains(q, ignoreCase = true) ||
                el.contentDescription.contains(q, ignoreCase = true) ||
                el.viewId.contains(q, ignoreCase = true)
        }
    }

    /**
     * Mengetuk elemen langsung berdasarkan teksnya — jauh lebih akurat daripada
     * tap koordinat manual (terutama setelah layar berputar/landscape).
     * Prioritas kecocokan: persis > diawali > mengandung; elemen clickable diutamakan.
     */
    suspend fun tapByText(query: String, timeoutMs: Long = 3000L): ToolResult {
        val q = query.trim()
        if (q.isBlank()) {
            return ToolResult("error", message = "Teks elemen tidak boleh kosong.")
        }
        val deadline = System.currentTimeMillis() + timeoutMs.coerceIn(0L, 20000L)
        var candidates = findElementsByText(q)
        while (candidates.isEmpty() && System.currentTimeMillis() < deadline) {
            kotlinx.coroutines.delay(250)
            candidates = findElementsByText(q)
        }
        if (candidates.isEmpty()) {
            return ToolResult(
                status = "error",
                message = "Tidak ada elemen berteks '$q' di layar${if (timeoutMs > 0) " (menunggu ${timeoutMs}ms)" else ""}. Coba 'find_by_text' dengan kata kunci lain, atau 'read_screen' untuk melihat isi layar."
            )
        }
        val target = candidates.sortedWith(
            compareByDescending<UiElementInfo> { it.isClickable }
                .thenBy { if (it.text.equals(q, true) || it.contentDescription.equals(q, true)) 0 else 1 }
                .thenBy { (it.bounds.width) * (it.bounds.height) }
        ).first()
        tapCoordinates(target.bounds.centerX.toFloat(), target.bounds.centerY.toFloat())
        return ToolResult(
            status = "ok",
            result = "👆 Tap '${(target.text.ifBlank { target.contentDescription }).ifBlank { target.viewId }}' di (${target.bounds.centerX}, ${target.bounds.centerY}) — cocok untuk '$q' (dari ${candidates.size} kandidat)."
        )
    }

    /** Snapshot ringan layar untuk diff_screen & wait_stable. */
    private data class ScreenSnapshot(val hash: Int, val summary: String, val count: Int)

    private fun snapshotScreen(): ScreenSnapshot {
        val els = getScreenElements()
        val sig = els.joinToString("|") { "${it.id}:${it.text}:${it.bounds.centerX},${it.bounds.centerY}" }
        val summary = els.take(20).joinToString("\n") { el ->
            "- '${el.text.ifBlank { el.contentDescription }}' @ (${el.bounds.centerX}, ${el.bounds.centerY})"
        }
        return ScreenSnapshot(sig.hashCode(), summary, els.size)
    }

    /**
     * Scroll otomatis sampai teks ditemukan (untuk list panjang) — menggantikan
     * swipe buta berulang. Scroll dari bawah (75% tinggi) ke atas (30%).
     */
    suspend fun scrollToText(query: String, maxSwipes: Int = 6): ToolResult {
        val q = query.trim()
        if (q.isBlank()) return ToolResult("error", message = "Parameter 'text' wajib diisi.")
        val metrics = ScreenshotManager.getScreenMetrics(this)
        val cx = metrics.widthPixels / 2f
        var swipes = 0
        var matched = findElementsByText(q)
        while (matched.isEmpty() && swipes < maxSwipes.coerceIn(1, 15)) {
            swipeCoordinates(cx, metrics.heightPixels * 0.75f, cx, metrics.heightPixels * 0.30f, 400)
            kotlinx.coroutines.delay(500)
            swipes++
            matched = findElementsByText(q)
        }
        return if (matched.isEmpty()) {
            ToolResult("error", message = "Teks '$q' tidak ditemukan setelah $swipes kali scroll.")
        } else {
            val el = matched.first()
            ToolResult(
                status = "ok",
                result = "📜 '$q' ditemukan setelah $swipes scroll @ (${el.bounds.centerX}, ${el.bounds.centerY}). Ketuk dengan tap_by_text."
            )
        }
    }

    /** Menunggu layar stabil (tidak berubah >= 2 interval 400ms) sebelum aksi berikutnya. */
    suspend fun waitForStableScreen(timeoutMs: Long = 3000L): ToolResult {
        val deadline = System.currentTimeMillis() + timeoutMs.coerceIn(500L, 15000L)
        var prev = snapshotScreen()
        var stableLoops = 0
        while (System.currentTimeMillis() < deadline && stableLoops < 2) {
            kotlinx.coroutines.delay(400)
            val cur = snapshotScreen()
            if (cur.hash == prev.hash) stableLoops++ else stableLoops = 0
            prev = cur
        }
        return ToolResult(
            status = "ok",
            result = if (stableLoops >= 2) {
                "✅ Layar stabil (${prev.count} elemen, tidak berubah >= 800ms)."
            } else {
                "⏳ Layar MASIH BERUBAH (terakhir ${prev.count} elemen). Tunggu sebentar sebelum aksi berikutnya."
            }
        )
    }

    /** Bandingkan layar saat ini vs snapshot pemanggilan sebelumnya (verifikasi before/after aksi). */
    suspend fun diffScreen(): ToolResult {
        val cur = snapshotScreen()
        val last = lastDiffSnapshot
        lastDiffSnapshot = cur
        return if (last == null) {
            ToolResult(
                status = "ok",
                result = "📸 Baseline layar disimpan (${cur.count} elemen). Lakukan aksi (tap/open_app), lalu panggil 'diff_screen' lagi untuk membandingkan before/after."
            )
        } else if (last.hash == cur.hash) {
            ToolResult(
                status = "ok",
                result = "⚠️ TIDAK ADA PERUBAHAN layar sebelum→sesudah (${cur.count} elemen sama persis). Kemungkinan aksi terakhir GAGAL/tidak berefek — coba pendekatan lain (mis. tap_by_text)."
            )
        } else {
            ToolResult(
                status = "ok",
                result = "✅ Layar BERUBAH sebelum→sesudah: ${last.count} elemen → ${cur.count} elemen.\nState terkini (20 teratas):\n${cur.summary}"
            )
        }
    }

    private fun findNodeByIdentifier(node: AccessibilityNodeInfo?, identifier: String): AccessibilityNodeInfo? {
        if (node == null) return null

        val viewId = node.viewIdResourceName?.toString() ?: ""
        val text = node.text?.toString() ?: ""
        val desc = node.contentDescription?.toString() ?: ""

        if (viewId.equals(identifier, ignoreCase = true) ||
            viewId.endsWith("/$identifier", ignoreCase = true) ||
            viewId.contains(identifier, ignoreCase = true) ||
            text.equals(identifier, ignoreCase = true) ||
            text.contains(identifier, ignoreCase = true) ||
            desc.equals(identifier, ignoreCase = true) ||
            desc.contains(identifier, ignoreCase = true)
        ) {
            return node
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            val found = findNodeByIdentifier(child, identifier)
            if (found != null) return found
        }
        return null
    }

    private fun findFirstEditableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable) return node

        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            val found = findFirstEditableNode(child)
            if (found != null) return found
        }
        return null
    }
}
