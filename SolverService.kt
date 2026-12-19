package com.arrowy.solver

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.Toast
import java.util.concurrent.Executors
import kotlin.math.min

class SolverService : AccessibilityService() {
    private val ui = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private var btn: Button? = null
    private var running = false
    private var gamePkg: String? = null
    private var prevCount = -1

    // Ek baar mein kitne arrows tap karne hain aur har tap ke beech kitna ruknaa hai
    private val batch = 3
    private val tapGapMs = 450L
    private val settleMs = 900L

    override fun onServiceConnected() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val b = Button(this)
        b.text = "▶ START"
        b.setOnClickListener { if (running) stop("Tumne rok diya") else start() }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        lp.y = 40
        wm.addView(b, lp)
        btn = b
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() { stop("Service ruki") }

    private fun toast(t: String) = ui.post { Toast.makeText(this, t, Toast.LENGTH_LONG).show() }

    private fun start() {
        gamePkg = rootInActiveWindow?.packageName?.toString()
        running = true
        prevCount = -1
        btn?.text = "■ STOP"
        ui.postDelayed({ cycle() }, 700)
    }

    private fun stop(why: String) {
        running = false
        btn?.text = "▶ START"
        toast("Ruk gaya: $why")
    }

    private fun cycle() {
        if (!running) return
        val cur = rootInActiveWindow?.packageName?.toString()
        if (cur != null && gamePkg != null && cur != gamePkg) { stop("Game se bahar nikle (ad ya doosra app)"); return }
        takeScreenshot(Display.DEFAULT_DISPLAY, worker, object : TakeScreenshotCallback {
            override fun onSuccess(r: ScreenshotResult) {
                val hw = Bitmap.wrapHardwareBuffer(r.hardwareBuffer, r.colorSpace)
                val bmp = hw?.copy(Bitmap.Config.ARGB_8888, false)
                r.hardwareBuffer.close()
                if (bmp == null) { ui.post { stop("Screenshot nahi mila") }; return }
                process(bmp)
            }
            override fun onFailure(code: Int) { ui.post { stop("Screenshot fail ($code)") } }
        })
    }

    private fun process(bmp: Bitmap) {
        val sc = min(1.0, 720.0 / bmp.width)
        val w = (bmp.width * sc).toInt()
        val h = (bmp.height * sc).toInt()
        val small = Bitmap.createScaledBitmap(bmp, w, h, true)
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        val res = Solver.analyze(px, w, h)
        ui.post {
            if (!running) return@post
            if (res == null) { stop("Board nahi dikha (shayad ad aaya)"); return@post }
            val total = res.arrows.size
            if (total == 0) { stop("Level khatam ya arrows nahi mile"); return@post }
            val solved = Solver.solve(res.arrows, res.nx, res.ny)
            val bad = res.arrows.count { it.bad }
            if (bad > 0 || solved < total) { stop("Arrows samajh nahi aaye (ad ho sakta hai)"); return@post }
            if (prevCount in 0..total) { stop("Tap kaam nahi kar raha (ad ya kuch atka)"); return@post }
            prevCount = total
            val order = res.arrows.sortedBy { it.n }.take(batch)
            val pts = order.map {
                val p = it.path[it.path.size / 2]
                floatArrayOf(((res.x0 + p[0] * res.s) / sc).toFloat(), ((res.y0 + p[1] * res.s) / sc).toFloat())
            }
            tapSeq(pts, 0)
        }
    }

    private fun tapSeq(pts: List<FloatArray>, i: Int) {
        if (!running) return
        if (i >= pts.size) { ui.postDelayed({ cycle() }, settleMs); return }
        val path = Path()
        path.moveTo(pts[i][0], pts[i][1])
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 60))
            .build()
        val next = { ui.postDelayed({ tapSeq(pts, i + 1) }, tapGapMs); Unit }
        dispatchGesture(g, object : GestureResultCallback() {
            override fun onCompleted(d: GestureDescription?) { next() }
            override fun onCancelled(d: GestureDescription?) { next() }
        }, null)
    }
}
