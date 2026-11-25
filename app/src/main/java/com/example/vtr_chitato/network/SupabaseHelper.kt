package com.example.vtr_chitato.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * SupabaseHelper — Utility untuk berinteraksi dengan Supabase PostgREST REST API.
 * Menggunakan built-in HttpURLConnection + org.json agar ringan, cepat, dan tanpa dependensi eksternal.
 */
object SupabaseHelper {

    const val BASE_URL = "https://bpqiqcxpujhhentiktfx.supabase.co"
    const val API_KEY = "sb_publishable_dRcG80k2IYK2v-xwCeZJGg_c4wM1Fti"

    /**
     * Melakukan HTTP GET ke Supabase PostgREST
     * Mengembalikan JSONArray dari data yang ditemukan.
     */
    suspend fun get(endpoint: String): Result<JSONArray> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL("$BASE_URL/rest/v1/$endpoint")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("apikey", API_KEY)
                setRequestProperty("Authorization", "Bearer $API_KEY")
                setRequestProperty("Accept", "application/json")
                connectTimeout = 10000
                readTimeout = 10000
            }

            val responseCode = conn.responseCode
            if (responseCode in 200..299) {
                val reader = BufferedReader(InputStreamReader(conn.inputStream))
                val response = reader.readText()
                reader.close()
                Result.success(JSONArray(response))
            } else {
                val errorStream = conn.errorStream?.let { BufferedReader(InputStreamReader(it)).readText() }
                Result.failure(Exception("GET Error $responseCode: $errorStream"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Melakukan HTTP POST (Insert data) ke Supabase PostgREST
     */
    suspend fun post(endpoint: String, jsonBody: JSONObject): Result<String> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL("$BASE_URL/rest/v1/$endpoint")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("apikey", API_KEY)
                setRequestProperty("Authorization", "Bearer $API_KEY")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Prefer", "return=representation")
                doOutput = true
                connectTimeout = 10000
                readTimeout = 10000
            }

            OutputStreamWriter(conn.outputStream).use { writer ->
                writer.write(jsonBody.toString())
                writer.flush()
            }

            val responseCode = conn.responseCode
            if (responseCode in 200..299) {
                val response = conn.inputStream?.let { BufferedReader(InputStreamReader(it)).readText() } ?: ""
                Result.success(response)
            } else {
                val errorStream = conn.errorStream?.let { BufferedReader(InputStreamReader(it)).readText() }
                Result.failure(Exception("POST Error $responseCode: $errorStream"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Melakukan HTTP PATCH (Update data) ke Supabase PostgREST
     */
    suspend fun patch(endpoint: String, jsonBody: JSONObject): Result<String> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL("$BASE_URL/rest/v1/$endpoint")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST" // beberapa JVM HttpURLConnection perlu POST dengan X-HTTP-Method-Override atau PATCH
                setRequestProperty("X-HTTP-Method-Override", "PATCH")
                setRequestProperty("apikey", API_KEY)
                setRequestProperty("Authorization", "Bearer $API_KEY")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Prefer", "return=representation")
                doOutput = true
                connectTimeout = 10000
                readTimeout = 10000
            }

            OutputStreamWriter(conn.outputStream).use { writer ->
                writer.write(jsonBody.toString())
                writer.flush()
            }

            val responseCode = conn.responseCode
            if (responseCode in 200..299) {
                val response = conn.inputStream?.let { BufferedReader(InputStreamReader(it)).readText() } ?: ""
                Result.success(response)
            } else {
                val errorStream = conn.errorStream?.let { BufferedReader(InputStreamReader(it)).readText() }
                Result.failure(Exception("PATCH Error $responseCode: $errorStream"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Melakukan HTTP DELETE ke Supabase PostgREST
     */
    suspend fun delete(endpoint: String): Result<Boolean> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL("$BASE_URL/rest/v1/$endpoint")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                setRequestProperty("apikey", API_KEY)
                setRequestProperty("Authorization", "Bearer $API_KEY")
                connectTimeout = 10000
                readTimeout = 10000
            }

            val responseCode = conn.responseCode
            if (responseCode in 200..299) {
                Result.success(true)
            } else {
                val errorStream = conn.errorStream?.let { BufferedReader(InputStreamReader(it)).readText() }
                Result.failure(Exception("DELETE Error $responseCode: $errorStream"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }
}
