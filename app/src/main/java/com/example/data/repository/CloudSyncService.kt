package com.example.data.repository

import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object CloudSyncService {
    // Unique secure free bucket ID for ArcMate Capture application
    private const val BUCKET_URL = "https://kvdb.io/tuS8C9J9D1J8yFas9Y6b"

    suspend fun uploadState(syncCode: String, jsonPayload: String): Boolean = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            // Remove spaces from the sync code & convert to lowercase
            val cleanCode = syncCode.trim().lowercase().replace(" ", "_")
            if (cleanCode.isBlank()) return@withContext false

            val url = URL("$BUCKET_URL/$cleanCode")
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setConnectTimeout(10000)
            connection.setReadTimeout(10000)
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")

            connection.outputStream.use { os ->
                val writer = OutputStreamWriter(os, "UTF-8")
                writer.write(jsonPayload)
                writer.flush()
            }

            val responseCode = connection.responseCode
            responseCode in 200..299
        } catch (e: Exception) {
            e.printStackTrace()
            false
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun downloadState(syncCode: String): String? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val cleanCode = syncCode.trim().lowercase().replace(" ", "_")
            if (cleanCode.isBlank()) return@withContext null

            val url = URL("$BUCKET_URL/$cleanCode")
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setConnectTimeout(10000)
            connection.setReadTimeout(10000)

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                return@withContext null
            }

            connection.inputStream.use { inputStream ->
                val reader = BufferedReader(InputStreamReader(inputStream, "UTF-8"))
                val response = StringBuilder()
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    response.append(line)
                }
                response.toString()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        } finally {
            connection?.disconnect()
        }
    }
}
