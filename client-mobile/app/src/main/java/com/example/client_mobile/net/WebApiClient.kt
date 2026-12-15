package com.example.client_mobile.net

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * REST-клиент web-сервера (Spring Boot, по умолчанию 10.0.2.2:8080 из эмулятора).
 * Регистрация и вход возвращают JWT, с которым приложение идёт в Netty-сервер.
 */
class WebApiClient(private val baseUrl: String) {

    data class AuthResult(val token: String, val userId: Long, val username: String)

    class ApiException(val status: Int, message: String) : Exception(message)

    private val mapper = ObjectMapper()

    suspend fun register(username: String, password: String): AuthResult =
        withContext(Dispatchers.IO) {
            val body = mapper.createObjectNode()
                .put("username", username)
                .put("password", password)
            authResult(post("/auth/register", body.toString()))
        }

    suspend fun login(username: String, password: String): AuthResult =
        withContext(Dispatchers.IO) {
            val body = mapper.createObjectNode()
                .put("username", username)
                .put("password", password)
            authResult(post("/auth/login", body.toString()))
        }

    private fun authResult(json: String): AuthResult {
        val node = mapper.readTree(json)
        return AuthResult(
            token = node.path("token").asText(),
            userId = node.path("user").path("id").asLong(),
            username = node.path("user").path("username").asText()
        )
    }

    private fun post(path: String, body: String): String = request("POST", path, body)

    private fun request(method: String, path: String, body: String?): String {
        val url = URL(baseUrl.trimEnd('/') + path)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 5_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }

        try {
            if (body != null) {
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""

            if (status !in 200..299) {
                val message = try {
                    mapper.readTree(text).path("message").asText("HTTP $status")
                } catch (_: Exception) {
                    "HTTP $status"
                }
                throw ApiException(status, message)
            }
            return text
        } finally {
            conn.disconnect()
        }
    }
}
