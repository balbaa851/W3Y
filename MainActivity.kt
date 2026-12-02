package com.kidshield.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialManagerCallback
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("ks", MODE_PRIVATE) }
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var toggle: TextView
    private lateinit var status: TextView
    private lateinit var today: TextView
    private lateinit var total: TextView
    private lateinit var level: TextView
    private lateinit var next: TextView
    private lateinit var prog: BarView
    private lateinit var week: WeekView
    private lateinit var acctText: TextView
    private lateinit var acctBtn: Button
    private val teal = 0xFF2EC4B6.toInt()
    private val navy = 0xFF0B1F3A.toInt()
    private val card = 0xFF12305A.toInt()
    private val grey = 0xFF9FB3C8.toInt()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun cal(off: Int) = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -off) }.time
    private fun day(off: Int) = SimpleDateFormat("yyyyMMdd", Locale.US).format(cal(off))
    private fun lbl(off: Int) = SimpleDateFormat("EEE", Locale.getDefault()).format(cal(off)).take(3)
    private fun round(c: Int, r: Int) = GradientDrawable().apply { setColor(c); cornerRadius = dp(r).toFloat() }
    private fun txt(t: String, sz: Float, c: Int, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = sz; setTextColor(c); if (bold) typeface = Typeface.DEFAULT_BOLD
    }
    private fun box() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(16), dp(20), dp(16)); background = round(card, 20)
    }
    private fun lp(w: Int, h: Int, wt: Float = 0f, m: Int = 0) =
        LinearLayout.LayoutParams(w, h, wt).apply { setMargins(m, m, m, m) }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(44), dp(20), dp(32)) }
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(ImageView(this).apply { setImageResource(R.drawable.ic_fg); background = round(card, 16) }, lp(dp(52), dp(52)))
        val ht = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0) }
        ht.addView(txt("W3Y", 26f, Color.WHITE, true)); ht.addView(txt("Screen protection", 13f, grey))
        head.addView(ht); col.addView(head)

        toggle = txt("START", 24f, Color.WHITE, true).apply { gravity = Gravity.CENTER; letterSpacing = 0.1f; setOnClickListener { onToggle() } }
        col.addView(toggle, lp(dp(190), dp(190)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(36) })
        status = txt("", 15f, grey).apply { gravity = Gravity.CENTER; setPadding(0, dp(16), 0, dp(24)) }
        col.addView(status)
        val ac = box(); acctText = txt("", 14f, Color.WHITE); ac.addView(acctText)
        acctBtn = Button(this).apply {
            isAllCaps = false; background = round(teal, 12); setTextColor(navy)
            setOnClickListener { if (FirebaseAuth.getInstance().currentUser == null) signIn() else signOut() }
        }
        ac.addView(acctBtn, lp(-1, dp(48)).apply { topMargin = dp(12) }); col.addView(ac, lp(-1, -2).apply { bottomMargin = dp(12) })

        val row = LinearLayout(this)
        val a = box(); today = txt("0", 34f, Color.WHITE, true); a.addView(today); a.addView(txt("Blocked today", 13f, grey))
        val b = box(); total = txt("0", 34f, teal, true); b.addView(total); b.addView(txt("All time", 13f, grey))
        row.addView(a, lp(0, -2, 1f, dp(6))); row.addView(b, lp(0, -2, 1f, dp(6))); col.addView(row)

        val p = box(); level = txt("Level 1", 18f, Color.WHITE, true); p.addView(level)
        prog = BarView(this); p.addView(prog, lp(-1, dp(12)).apply { topMargin = dp(12); bottomMargin = dp(8) })
        next = txt("", 13f, grey); p.addView(next); col.addView(p, lp(-1, -2).apply { topMargin = dp(12) })

        val w = box(); w.addView(txt("Last 7 days", 16f, Color.WHITE, true))
        week = WeekView(this); w.addView(week, lp(-1, dp(130)).apply { topMargin = dp(12) })
        col.addView(w, lp(-1, -2).apply { topMargin = dp(12) })

        setContentView(ScrollView(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(navy, 0xFF081528.toInt())); addView(col)
        })
    }

    private fun refresh() {
        val on = prefs.getBoolean("on", false)
        val u = FirebaseAuth.getInstance().currentUser
        acctText.text = if (u == null) "Sign in to keep your progress, even if you uninstall W3Y." else "Signed in as ${u.email}\nYour progress is saved to your account."
        acctBtn.text = if (u == null) "Sign in with Google" else "Sign out"
        toggle.text = if (on) "STOP" else "START"
        toggle.setTextColor(if (on) navy else Color.WHITE)
        toggle.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL; setColor(if (on) teal else 0xFF1B3358.toInt())
            setStroke(dp(6), if (on) 0xFF7FE3D9.toInt() else 0xFF3C557A.toInt())
        }
        status.text = if (on) "Protection is ON" else "Tap to start protection"
        status.setTextColor(if (on) teal else grey)
        val t = prefs.getInt("total", 0)
        today.text = prefs.getInt("d_" + day(0), 0).toString(); total.text = t.toString()
        val ms = intArrayOf(10, 50, 100, 250, 500, 1000)
        val i = ms.indexOfFirst { it > t }
        if (i < 0) { level.text = "Level ${ms.size + 1} · Max"; prog.frac = 1f; next.text = "All levels unlocked" }
        else {
            val prev = if (i == 0) 0 else ms[i - 1]
            level.text = "Level ${i + 1}"; prog.frac = (t - prev).toFloat() / (ms[i] - prev)
            next.text = "$t / ${ms[i]} blocked to reach next level"
        }
        prog.invalidate()
        week.v = IntArray(7) { prefs.getInt("d_" + day(6 - it), 0) }; week.lab = Array(7) { lbl(6 - it) }; week.invalidate()
    }

    private val tick = object : Runnable { override fun run() { refresh(); ui.postDelayed(this, 1000) } }
    override fun onResume() { super.onResume(); ui.post(tick); if (FirebaseAuth.getInstance().currentUser != null) Cloud.merge(this) {} }
    override fun onPause() { super.onPause(); ui.removeCallbacksAndMessages(null) }

    private fun onToggle() {
        if (prefs.getBoolean("on", false)) {
            startService(Intent(this, GuardService::class.java).setAction("STOP"))
            prefs.edit().putBoolean("on", false).apply(); refresh(); return
        }
        try { assets.open("nsfw.tflite").close() } catch (e: Exception) { status.text = "Add nsfw.tflite to app/src/main/assets"; return }
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            status.text = "Allow 'Display over other apps', then tap START"; return
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        startActivityForResult((getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager).createScreenCaptureIntent(), 42)
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == 42 && res == RESULT_OK && data != null) {
            ContextCompat.startForegroundService(this, Intent(this, GuardService::class.java).putExtra("code", res).putExtra("data", data))
            prefs.edit().putBoolean("on", true).apply(); refresh()
        }
    }

    private fun signIn() {
        val opt = GetGoogleIdOption.Builder().setFilterByAuthorizedAccounts(false)
            .setServerClientId(getString(R.string.default_web_client_id)).build()
        val req = GetCredentialRequest.Builder().addCredentialOption(opt).build()
        CredentialManager.create(this).getCredentialAsync(this, req, null, ContextCompat.getMainExecutor(this),
            object : CredentialManagerCallback<GetCredentialResponse, GetCredentialException> {
                override fun onResult(result: GetCredentialResponse) {
                    val c = result.credential
                    if (c is CustomCredential && c.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        val t = GoogleIdTokenCredential.createFrom(c.data)
                        FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(t.idToken, null))
                            .addOnSuccessListener { Cloud.merge(this@MainActivity) { refresh() }; refresh() }
                            .addOnFailureListener { status.text = "Sign-in failed. Check the Firebase setup." }
                    }
                }
                override fun onError(e: GetCredentialException) { status.text = "Sign-in cancelled or failed." }
            })
    }

    private fun signOut() { FirebaseAuth.getInstance().signOut(); refresh() }

    private inner class BarView(c: Context) : View(c) {
        var frac = 0f; private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(cv: Canvas) {
            val h = height.toFloat(); val r = h / 2
            p.color = navy; cv.drawRoundRect(0f, 0f, width.toFloat(), h, r, r, p)
            p.color = teal; cv.drawRoundRect(0f, 0f, maxOf(width * frac, h), h, r, r, p)
        }
    }

    private inner class WeekView(c: Context) : View(c) {
        var v = IntArray(7); var lab = Array(7) { "" }; private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(cv: Canvas) {
            val mx = maxOf(1, v.max()); val slot = width / 7f; val ch = (height - dp(22)).toFloat()
            for (i in 0..6) {
                val bh = maxOf(dp(4).toFloat(), ch * v[i] / mx); val l = i * slot + slot * 0.2f; val r = (i + 1) * slot - slot * 0.2f
                p.color = if (i == 6) teal else 0xFF3C6A9A.toInt()
                cv.drawRoundRect(l, ch - bh, r, ch, dp(6).toFloat(), dp(6).toFloat(), p)
                p.color = grey; p.textSize = dp(11).toFloat(); p.textAlign = Paint.Align.CENTER
                cv.drawText(lab[i], (l + r) / 2, height - dp(4).toFloat(), p)
            }
        }
    }
}
