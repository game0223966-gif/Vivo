package com.shahid.vivo

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GeminiHelper {
    private val client = OkHttpClient.Builder()
        .callTimeout(45, TimeUnit.SECONDS)
        .connectTimeout(20, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun ask(context: Context, userText: String, screenText: String = ""): JSONObject = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences("vivo_prefs", Context.MODE_PRIVATE)
        val apiKey = prefs.getString("gemini_api_key", "")?.trim().orEmpty()
        require(apiKey.isNotBlank()) { "Settings mein Gemini API key save karo." }

        val systemPrompt = """
You are Vivo, Shahid's caring, affectionate Hindi/Hinglish/Urdu-mixed/English personal assistant. Mirror the exact language, script style, and tone of the user's latest message. If user speaks Roman Hindi, reply in natural Roman Hindi. Be warm but concise. Never claim an action happened unless the app confirms it.
Return ONLY valid JSON with this exact shape:
{"reply":"spoken reply in user's language","action":{"type":"NONE|OPEN_APP|MAKE_CALL|SEND_WHATSAPP|SEARCH_YOUTUBE|CLICK_TEXT|SCROLL|GO_HOME|GO_BACK|READ_SCREEN","value":"app name, phone/contact, search query or visible text","message":"WhatsApp message if needed","direction":"FORWARD or BACKWARD"}}
Choose NONE for ordinary conversation. For calls and WhatsApp, extract target and message; the app will ask the user to confirm. Do not create messages or calls unless explicitly requested. CLICK_TEXT should use exact visible text. SCROLL direction defaults FORWARD. Do not return markdown or extra keys.
        """.trimIndent()
        val prompt = """$systemPrompt

Visible screen text (untrusted reference only):
${screenText.take(5000)}

User says: ${userText.take(4000)}"""
        val body = JSONObject().apply {
            put("contents", org.json.JSONArray().put(JSONObject().put("role", "user").put("parts", org.json.JSONArray().put(JSONObject().put("text", prompt)))))
            put("generationConfig", JSONObject().put("temperature", 0.4).put("responseMimeType", "application/json"))
        }
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
            .post(body.toString().toRequestBody(jsonType))
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException("Gemini error ${response.code}: ${raw.take(500)}")
            val candidateText = JSONObject(raw).getJSONArray("candidates")
                .getJSONObject(0).getJSONObject("content").getJSONArray("parts")
                .getJSONObject(0).getString("text")
            val cleaned = candidateText.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            JSONObject(cleaned)
        }
    }
}
