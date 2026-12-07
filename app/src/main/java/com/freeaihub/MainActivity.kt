package com.freeaihub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AiModel(val name: String, val modelId: String, val description: String)
data class ChatMessage(val text: String, val fromUser: Boolean, val modelName: String)

private val models = listOf(
    AiModel("Автовыбор Free", "openrouter/free", "Автоматически выбирает доступную бесплатную модель"),
    AiModel("DeepSeek", "deepseek/deepseek-r1:free", "Если бесплатный маршрут доступен"),
    AiModel("Qwen", "qwen/qwen3-4b:free", "Если бесплатный маршрут доступен"),
    AiModel("Llama", "meta-llama/llama-3.3-70b-instruct:free", "Если бесплатный маршрут доступен"),
    AiModel("Gemma", "google/gemma-4-26b-a4b-it:free", "Бесплатный вариант Gemma")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FreeAiHubApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FreeAiHubApp() {
    val context = LocalContext.current
    val masterKey = remember {
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
    }
    val securePrefs = remember {
        EncryptedSharedPreferences.create(
            context, "secure_ai_settings", masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }
    var apiKey by remember { mutableStateOf(securePrefs.getString("openrouter_key", "") ?: "") }
    var selectedModel by remember { mutableStateOf(models.first()) }
    var expanded by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val messages = remember { mutableStateListOf<ChatMessage>() }
    val scope = rememberCoroutineScope()
    val accent = Color(0xFF9BC8FF)

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent, onPrimary = Color(0xFF10243B),
            background = Color(0xFF080D18), surface = Color(0xFF151E30),
            onSurface = Color(0xFFF2F6FF), onBackground = Color(0xFFF2F6FF),
            secondary = Color(0xFFB8A7FF)
        )
    ) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF17243B), Color(0xFF080D18), Color(0xFF090D16)))
            )
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(15.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFFB7D9FF), Color(0xFF8F8BFF)))),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.SmartToy, null, tint = Color(0xFF18243A)) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("AI Hub", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("Твои AI-модели в одном месте", color = Color(0xFFADBBD0), fontSize = 12.sp)
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, "Настройки", tint = accent)
                    }
                }

                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(Color.White.copy(alpha = 0.075f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(25.dp))
                        .padding(16.dp)
                ) {
                    Text("ВЫБРАННАЯ МОДЕЛЬ", color = Color(0xFF9EADC4), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Box {
                        Surface(
                            onClick = { expanded = true },
                            color = Color.White.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(17.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(38.dp).clip(CircleShape).background(Color(0xFF344C70)), contentAlignment = Alignment.Center) {
                                    Text(selectedModel.name.take(1), fontWeight = FontWeight.Bold, color = Color.White)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(selectedModel.name, fontWeight = FontWeight.SemiBold)
                                    Text(selectedModel.description, color = Color(0xFFADBBD0), fontSize = 12.sp)
                                }
                                Text("⌄", fontSize = 22.sp, color = accent)
                            }
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            models.forEach { model ->
                                DropdownMenuItem(
                                    text = { Column {
                                        Text(model.name, fontWeight = FontWeight.SemiBold)
                                        Text(model.description, fontSize = 11.sp, color = Color.Gray)
                                    } },
                                    onClick = { selectedModel = model; expanded = false }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("DeepSeek  ·  Qwen  ·  Llama  ·  Gemma  ·  Auto Free", color = Color(0xFF9EADC4), fontSize = 11.sp)
                }

                if (error != null) {
                    Text(error!!, color = Color(0xFFFFB4AB), modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp), fontSize = 12.sp)
                }

                if (messages.isEmpty()) {
                    Column(
                        Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            Modifier.size(78.dp).clip(RoundedCornerShape(27.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.SmartToy, null, tint = accent, modifier = Modifier.size(38.dp)) }
                        Spacer(Modifier.height(18.dp))
                        Text("С чего начнём?", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("Выбери модель и задай ей вопрос", color = Color(0xFFADBBD0), fontSize = 14.sp)
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SuggestionChip(onClick = { draft = "Объясни, как работает искусственный интеллект" }, label = { Text("Объясни ИИ") })
                            SuggestionChip(onClick = { draft = "Помоги написать код на Kotlin" }, label = { Text("Напиши код") })
                        }
                    }
                } else {
                    LazyColumn(
                        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(messages) { msg ->
                            Column(
                                Modifier.fillMaxWidth(),
                                horizontalAlignment = if (msg.fromUser) Alignment.End else Alignment.Start
                            ) {
                                Surface(
                                    color = if (msg.fromUser) Color(0xFF29466C) else Color.White.copy(alpha = 0.09f),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.widthIn(max = 320.dp)
                                ) {
                                    Column(Modifier.padding(14.dp)) {
                                        if (!msg.fromUser) Text(msg.modelName, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text(msg.text, color = Color(0xFFF2F6FF), fontSize = 14.sp)
                                    }
                                }
                            }
                        }
                        if (loading) item { Text("Модель отвечает…", color = accent, modifier = Modifier.padding(8.dp)) }
                    }
                }

                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(Color.White.copy(alpha = 0.09f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(25.dp))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { messages.clear(); error = null }) {
                        Icon(Icons.Default.Add, "Новый диалог", tint = Color(0xFFADBBD0))
                    }
                    TextField(
                        value = draft, onValueChange = { draft = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Сообщение…", color = Color(0xFF8F9DB2)) },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = accent
                        ),
                        maxLines = 4
                    )
                    IconButton(
                        enabled = draft.isNotBlank() && !loading,
                        onClick = {
                            val prompt = draft.trim()
                            if (apiKey.isBlank()) {
                                error = "Добавь API-ключ OpenRouter в настройках."
                                showSettings = true
                            } else {
                                draft = ""
                                error = null
                                messages.add(ChatMessage(prompt, true, selectedModel.name))
                                loading = true
                                val modelAtSend = selectedModel
                                scope.launch {
                                    val answer = withContext(Dispatchers.IO) {
                                        askOpenRouter(apiKey, modelAtSend, messages.filter { it.modelName == modelAtSend.name })
                                    }
                                    if (answer.isSuccess) {
                                        messages.add(ChatMessage(answer.getOrThrow(), false, modelAtSend.name))
                                    } else {
                                        error = answer.exceptionOrNull()?.message ?: "Не удалось получить ответ."
                                    }
                                    loading = false
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Default.ArrowUpward, "Отправить", tint = if (draft.isNotBlank() && !loading) accent else Color.Gray)
                    }
                }
                Text(
                    "Бесплатные модели имеют ограничения по запросам; список моделей меняется.",
                    color = Color(0xFF7F8DA3), fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 7.dp)
                )
            }
        }

        if (showSettings) {
            var keyDraft by remember { mutableStateOf(apiKey) }
            AlertDialog(
                onDismissRequest = { showSettings = false },
                icon = { Icon(Icons.Default.Key, null, tint = accent) },
                title = { Text("Подключение моделей") },
                text = {
                    Column {
                        Text("Вставь API-ключ OpenRouter. Он хранится локально в зашифрованном хранилище Android.", fontSize = 13.sp)
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = keyDraft, onValueChange = { keyDraft = it },
                            label = { Text("OpenRouter API key") },
                            placeholder = { Text("sk-or-…") },
                            singleLine = true
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Ключ создаётся в личном кабинете OpenRouter.", color = accent, fontSize = 12.sp)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        apiKey = keyDraft.trim()
                        securePrefs.edit().putString("openrouter_key", apiKey).apply()
                        showSettings = false
                    }) { Text("Сохранить") }
                },
                dismissButton = { TextButton(onClick = { showSettings = false }) { Text("Отмена") } }
            )
        }
    }
}

private fun askOpenRouter(
    apiKey: String,
    model: AiModel,
    history: List<ChatMessage>
): Result<String> = runCatching {
    val client = OkHttpClient.Builder().callTimeout(90, TimeUnit.SECONDS).build()
    val msgs = JSONArray()
    history.forEach { item ->
        msgs.put(JSONObject().put("role", if (item.fromUser) "user" else "assistant").put("content", item.text))
    }
    val payload = JSONObject().put("model", model.modelId).put("messages", msgs).put("temperature", 0.7)
    val request = Request.Builder()
        .url("https://openrouter.ai/api/v1/chat/completions")
        .header("Authorization", "Bearer $apiKey")
        .header("Content-Type", "application/json")
        .header("HTTP-Referer", "https://github.com/haram1853/Free-AI-Chat-Android")
        .header("X-Title", "Free AI Hub")
        .post(payload.toString().toRequestBody("application/json".toMediaType()))
        .build()
    client.newCall(request).execute().use { response ->
        val raw = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            val detail = runCatching { JSONObject(raw).optJSONObject("error")?.optString("message") }.getOrNull()
            throw IllegalStateException(detail?.takeIf { it.isNotBlank() } ?: "Ошибка API: HTTP ${response.code}")
        }
        val answer = JSONObject(raw).optJSONArray("choices")
            ?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
        answer?.takeIf { it.isNotBlank() } ?: throw IllegalStateException("Модель вернула пустой ответ.")
    }
}
