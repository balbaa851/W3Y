package com.kidshield.app

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

object Cloud {
    private fun doc(uid: String) = FirebaseFirestore.getInstance().collection("users").document(uid)

    fun push(c: Context) {
        val u = FirebaseAuth.getInstance().currentUser ?: return
        val p = c.getSharedPreferences("ks", Context.MODE_PRIVATE)
        val days = HashMap<String, Int>()
        for ((k, v) in p.all) if (k.startsWith("d_") && v is Int) days[k.substring(2)] = v
        doc(u.uid).set(mapOf("total" to p.getInt("total", 0), "days" to days))
    }

    // Keeps the higher number for every day, so nothing is lost on reinstall or a second phone.
    fun merge(c: Context, done: () -> Unit) {
        val u = FirebaseAuth.getInstance().currentUser ?: return
        doc(u.uid).get().addOnSuccessListener { s ->
            val p = c.getSharedPreferences("ks", Context.MODE_PRIVATE); val e = p.edit()
            e.putInt("total", maxOf((s.getLong("total") ?: 0L).toInt(), p.getInt("total", 0)))
            (s.get("days") as? Map<*, *>)?.forEach { (k, v) ->
                val key = "d_$k"; e.putInt(key, maxOf((v as? Number)?.toInt() ?: 0, p.getInt(key, 0)))
            }
            e.apply(); push(c); done()
        }.addOnFailureListener { done() }
    }
}
