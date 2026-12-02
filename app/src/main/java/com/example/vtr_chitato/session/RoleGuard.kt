package com.example.vtr_chitato.session

import android.app.Activity
import android.widget.Toast

/**
 * Penjaga hak akses halaman (RBAC). Dipanggil di awal onCreate:
 *   if (!requireRole(this, session, setOf(SessionManager.ROLE_ADMIN))) return
 * Jika role tidak diizinkan, halaman langsung ditutup.
 */
fun requireRole(activity: Activity, session: SessionManager, allowed: Set<String>?): Boolean {
    if (allowed == null || session.role in allowed) return true
    Toast.makeText(activity, "Anda tidak memiliki akses ke halaman ini.", Toast.LENGTH_SHORT).show()
    activity.finish()
    return false
}
