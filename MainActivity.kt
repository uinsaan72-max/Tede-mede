package com.arrowy.solver

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.setPadding(48, 96, 48, 48)
        val t = TextView(this)
        t.textSize = 17f
        t.text = "Arrowy Solver\n\n" +
            "1. Neeche button dabao, Accessibility mein 'Arrowy Solver' ko ON karo.\n" +
            "2. Arrowy game kholo aur koi level shuru karo.\n" +
            "3. Screen ke neeche ek START button dikhega. Usse dabao.\n\n" +
            "App arrows ko apne aap tap karega. Ad aate hi, ya board na dikhne par, ya kuch atakne par ye khud ruk jayega. STOP dabakar kabhi bhi rok sakte ho."
        val btn = Button(this)
        btn.text = "Accessibility settings kholo"
        btn.setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        l.addView(t)
        l.addView(btn)
        setContentView(l)
    }
}
