package com.example.kotlin_login.core.jwt

import android.content.SharedPreferences
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class SessionPersistenceTest {

    private class FakeSharedPreferences : SharedPreferences {
        val data = mutableMapOf<String, Any?>()

        inner class Editor : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }

            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = values
            }

            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }

            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }

            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }

            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }

            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = null
            }

            override fun clear(): SharedPreferences.Editor = apply { clearAll = true }

            override fun commit(): Boolean {
                apply()
                return true
            }

            override fun apply() {
                if (clearAll) data.clear()
                for ((k, v) in pending) {
                    if (v == null) data.remove(k) else data[k] = v
                }
            }
        }

        override fun getAll(): MutableMap<String, *> = data.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            data[key] as? MutableSet<String> ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = data[key] as? Int ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = data[key] as? Long ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = data[key] as? Float ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = data[key] as? Boolean ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = Editor()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    }

    private fun buildJwt(role: String, expEpoch: Long): String {
        val header = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"alg":"HS256","typ":"JWT"}""".toByteArray())
        val payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"email":"user@duocuc.cl","roles":["$role"],"exp":$expEpoch}""".toByteArray())
        return "$header.$payload.sig"
    }

    @After
    fun tearDown() {
        SessionTokenHolder.accessToken = null
    }

    @Test
    fun `saveToken and loadValidToken persist active session and restore SessionTokenHolder`() {
        val prefs = FakeSharedPreferences()
        val futureJwt = buildJwt("volunteer", 2_000_000_000L)

        SessionPersistence.saveToken(prefs, futureJwt)
        SessionTokenHolder.accessToken = null

        val loaded = SessionPersistence.loadValidToken(prefs, nowEpochSeconds = 1_900_000_000L)
        assertEquals(futureJwt, loaded)
        assertEquals(futureJwt, SessionTokenHolder.accessToken)
        assertEquals("voluntario", JwtDecoder.resolveRoleRoute(loaded))
    }

    @Test
    fun `loadValidToken discards expired token and clears storage`() {
        val prefs = FakeSharedPreferences()
        val expiredJwt = buildJwt("admin", 1_500_000_000L)

        SessionPersistence.saveToken(prefs, expiredJwt)
        val loaded = SessionPersistence.loadValidToken(prefs, nowEpochSeconds = 1_900_000_000L)

        assertNull(loaded)
        assertNull(SessionTokenHolder.accessToken)
        assertFalse(prefs.contains("access_token"))
        assertTrue(JwtDecoder.isTokenExpired(expiredJwt, nowEpochSeconds = 1_900_000_000L))
    }

    @Test
    fun `clearToken and blank save remove stored token and resolveRoute covers all roles`() {
        val prefs = FakeSharedPreferences()
        val adminJwt = buildJwt("admin", 2_000_000_000L)

        SessionPersistence.saveToken(prefs, adminJwt)
        SessionPersistence.clearToken(prefs)
        assertFalse(prefs.contains("access_token"))
        assertNull(SessionPersistence.loadValidToken(prefs))

        SessionPersistence.saveToken(prefs, "   ")
        assertFalse(prefs.contains("access_token"))

        assertEquals("login", JwtDecoder.resolveRoleRoute(null))
        assertEquals("docente", JwtDecoder.resolveRoleRoute(buildJwt("coordinator", 2_000_000_000L)))
        assertEquals("beneficiario", JwtDecoder.resolveRoleRoute(buildJwt("attendee", 2_000_000_000L)))
        assertEquals("admin", JwtDecoder.resolveRoleRoute(adminJwt))
        assertEquals("docente", JwtDecoder.resolveRoleRoute("invalid-token"))
    }
}
