package com.example.vtr_chitato.network

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * SupabaseHelper — Utility untuk berinteraksi dengan Supabase PostgREST REST API.
 * Menggunakan built-in HttpURLConnection + org.json agar ringan, cepat, dan tanpa dependensi eksternal.
 *
 * Contoh endpoint PostgREST:
 *   get("pelatihan?select=*&order=id.desc")
 *   post("pelatihan", json)
 *   patch("pelatihan?id=eq.3", json)
 *   delete("pelatihan?id=eq.3")
 */
object SupabaseHelper {

    const val BASE_URL = "https://bpqiqcxpujhhentiktfx.supabase.co"
    const val API_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImJwcWlxY3hwdWpoaGVudGlrdGZ4Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTU1OTUyNzQsImV4cCI6MjExMTE3MTI3NH0.9JqAebySPhRPp3xl48jxACfDv02eczfW3SAAP99y7Ts"

    /** Encode nilai yang dimasukkan user sebelum ditaruh di query string URL */
    fun enc(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    /** HTTP GET — mengembalikan JSONArray hasil query */
    suspend fun get(endpoint: String): Result<JSONArray> =
        request("GET", endpoint).mapCatching { JSONArray(it.ifBlank { "[]" }) }

    /** HTTP POST — insert data, mengembalikan baris yang baru dibuat (JSON string) */
    suspend fun post(endpoint: String, jsonBody: JSONObject): Result<String> =
        request("POST", endpoint, jsonBody.toString())

    /** HTTP PATCH — update data sesuai filter di endpoint */
    suspend fun patch(endpoint: String, jsonBody: JSONObject): Result<String> =
        request("PATCH", endpoint, jsonBody.toString())

    /** HTTP DELETE — hapus data sesuai filter di endpoint */
    suspend fun delete(endpoint: String): Result<Boolean> =
        request("DELETE", endpoint).map { true }

    /**
     * Menghitung jumlah baris pada tabel (opsional dengan filter PostgREST),
     * contoh: count("alumni", "status=eq.bekerja")
     */
    suspend fun count(table: String, filter: String = ""): Int {
        val query = if (filter.isBlank()) "$table?select=id" else "$table?select=id&$filter"
        return get(query).getOrNull()?.length() ?: 0
    }

    private suspend fun request(method: String, endpoint: String, body: String? = null): Result<String> =
        withContext(Dispatchers.IO) {
            requestRaw(method, endpoint, body).onFailure {
                // Catat penyebab asli di Logcat (tag "Supabase"); pesan di layar dibuat umum
                Log.w("Supabase", "$method $endpoint gagal: ${it.javaClass.simpleName}: ${it.message}")
            }
        }

    private fun requestRaw(method: String, endpoint: String, body: String?): Result<String> =
        run {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL("$BASE_URL/rest/v1/$endpoint").openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    setRequestProperty("apikey", API_KEY)
                    setRequestProperty("Authorization", "Bearer $API_KEY")
                    setRequestProperty("Accept", "application/json")
                    connectTimeout = 10000
                    readTimeout = 10000
                    if (body != null) {
                        setRequestProperty("Content-Type", "application/json")
                        setRequestProperty("Prefer", "return=representation")
                        doOutput = true
                    }
                }

                if (body != null) {
                    OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
                }

                val code = conn.responseCode
                if (code in 200..299) {
                    val text = conn.inputStream?.bufferedReader()?.use { it.readText() } ?: ""
                    Result.success(text)
                } else {
                    val err = conn.errorStream?.bufferedReader()?.use { it.readText() }
                    Result.failure(Exception("$method Error $code: $err"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
        }
}
