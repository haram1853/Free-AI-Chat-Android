package com.freeaihub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.blur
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
    AiModel("Auto Free", "openrouter/free", "Автоматический выбор бесплатной модели"),
    AiModel("DeepSeek", "deepseek/deepseek-r1:free", "Рассуждения и анализ"),
    AiModel("Qwen", "qwen/qwen3-4b:free", "Универсальная модель"),
    AiModel("Llama", "meta-llama/llama-3.3-70b-instruct:free", "Универсальные ответы"),
    AiModel("Gemma", "google/gemma-3-12b-it:free", "Модель Google")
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
    val selectedModels = remember { mutableStateListOf(models.first()) }
    var showSettings by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val messages = remember { mutableStateListOf<ChatMessage>() }
    val scope = rememberCoroutineScope()
    val accent = Color(0xFFB8D7FF)
    val muted = Color(0xFFAAB9D0)

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent, onPrimary = Color(0xFF10243B),
            background = Color(0xFF080D18), surface = Color(0xFF18243A),
            onSurface = Color(0xFFF2F6FF), onBackground = Color(0xFFF2F6FF),
            secondary = Color(0xFFC5B7FF)
        )
    ) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF243B5C), Color(0xFF101A2D), Color(0xFF080D18), Color(0xFF11182A))
                )
            )
        ) {
            // Soft ambient light behind the translucent glass surfaces.
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 70.dp, end = 12.dp)
                    .size(190.dp).blur(65.dp)
                    .background(Color(0xFF668EDB).copy(alpha = 0.30f), CircleShape)
            )
            Box(
                Modifier.align(Alignment.BottomStart).padding(bottom = 100.dp, start = 0.dp)
                    .size(220.dp).blur(75.dp)
                    .background(Color(0xFF8C75D8).copy(alpha = 0.22f), CircleShape)
            )

            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(46.dp).clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFFD8EAFF), Color(0xFF8F9DFF)))),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.SmartToy, null, tint = Color(0xFF18243A)) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("AI Hub", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("Несколько ИИ — один диалог", color = muted, fontSize = 12.sp)
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, "Настройки", tint = accent)
                    }
                }

                // Liquid Glass model selector with independent multi-selection.
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 15.dp)
                        .clip(RoundedCornerShape(27.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.20f),
                                    Color(0xFFB8D7FF).copy(alpha = 0.075f),
                                    Color.White.copy(alpha = 0.035f)
                                )
                            )
                        )
                        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.07f))), RoundedCornerShape(27.dp))
                        .padding(15.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("МОДЕЛИ В ЭТОМ ЧАТЕ", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("${selectedModels.size} выбрано", color = accent, fontSize = 11.sp)
                    }
                    Spacer(Modifier.height(9.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        models.forEach { model ->
                            val isSelected = selectedModels.any { it.modelId == model.modelId }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (isSelected) {
                                        if (selectedModels.size > 1) selectedModels.removeAll { it.modelId == model.modelId }
                                    } else {
                                        selectedModels.add(model)
                                    }
                                },
                                label = { Text(model.name, fontSize = 12.sp) },
                                leadingIcon = if (isSelected) {
                                    { Text("✓", color = accent, fontWeight = FontWeight.Bold) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF789BCB).copy(alpha = 0.30f),
                                    selectedLabelColor = Color.White,
                                    containerColor = Color.White.copy(alpha = 0.055f),
                                    labelColor = muted
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true, selected = isSelected,
                                    borderColor = Color.White.copy(alpha = 0.15f),
                                    selectedBorderColor = accent.copy(alpha = 0.65f)
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    Text(
                        "Командный режим: модели отвечают по очереди и учитывают ответы предыдущих участников.",
                        color = muted, fontSize = 11.sp
                    )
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
                            Modifier.size(82.dp).clip(RoundedCornerShape(28.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                                .border(1.dp, Color.White.copy(alpha = 0.17f), RoundedCornerShape(28.dp)),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.SmartToy, null, tint = accent, modifier = Modifier.size(40.dp)) }
                        Spacer(Modifier.height(18.dp))
                        Text("Собери команду из ИИ", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("Каждая следующая модель увидит предыдущие ответы", color = muted, fontSize = 13.sp)
                        Spacer(Modifier.height(18.dp))
                        SuggestionChip(
                            onClick = { draft = "Сравните свои подходы и объясните, как работает искусственный интеллект." },
                            label = { Text("Сравнить ответы") }
                        )
                    }
                } else {
                    LazyColumn(
                        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 15.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        items(messages) { msg ->
                            Column(
                                Modifier.fillMaxWidth(),
                                horizontalAlignment = if (msg.fromUser) Alignment.End else Alignment.Start
                            ) {
                                Surface(
                                    color = if (msg.fromUser) Color(0xFF426A9D).copy(alpha = 0.72f)
                                    else Color.White.copy(alpha = 0.105f),
                                    shape = RoundedCornerShape(21.dp),
                                    modifier = Modifier.widthIn(max = 340.dp)
                                        .border(1.dp, Color.White.copy(alpha = if (msg.fromUser) 0.18f else 0.14f), RoundedCornerShape(21.dp))
                                ) {
                                    Column(Modifier.padding(14.dp)) {
                                        if (!msg.fromUser) {
                                            Text(msg.modelName, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.height(4.dp))
                                        }
                                        Text(msg.text, color = Color(0xFFF2F6FF), fontSize = 14.sp)
                                    }
                                }
                            }
                        }
                        if (loading) {
                            item {
                                Text(
                                    "Команда моделей обсуждает вопрос…",
                                    color = accent,
                                    modifier = Modifier.padding(8.dp),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 9.dp)
                        .clip(RoundedCornerShape(27.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(1.dp, Color.White.copy(alpha = 0.21f), RoundedCornerShape(27.dp))
                        .padding(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { messages.clear(); error = null }) {
                        Icon(Icons.Default.Add, "Новый диалог", tint = muted)
                    }
                    TextField(
                        value = draft, onValueChange = { draft = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Сообщение…", color = Color(0xFF9AA9C0)) },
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
                                val selectedAtSend = selectedModels.toList()
                                val historySnapshot = messages.toList() + ChatMessage(prompt, true, "Ты")
                                messages.add(ChatMessage(prompt, true, "Ты"))
                                loading = true
                                scope.launch {
                                    // Team mode: models answer one by one. Each next model receives
                                    // the earlier models' answers as additional context.
                                    val teamAnswers = mutableListOf<ChatMessage>()
                                    for (model in selectedAtSend) {
                                        val colleaguesContext = teamAnswers.map { answer ->
                                            ChatMessage(
                                                "Ответ модели ${answer.modelName}:\n${answer.text}",
                                                true,
                                                "Команда"
                                            )
                                        }
                                        val modelHistory = historySnapshot + colleaguesContext
                                        val result = withContext(Dispatchers.IO) {
                                            askOpenRouter(apiKey, model, modelHistory)
                                        }
                                        val answerText = result.getOrElse {
                                            "Не удалось получить ответ: ${it.message ?: "ошибка запроса"}"
                                        }
                                        val answer = ChatMessage(answerText, false, model.name)
                                        teamAnswers.add(answer)
                                        messages.add(answer)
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
                    "Бесплатные модели и лимиты зависят от OpenRouter.",
                    color = Color(0xFF8493AA), fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 6.dp)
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
                        Text("Ключ создаётся в личном кабинете OpenRouter. Некоторые бесплатные модели могут быть временно недоступны.", color = accent, fontSize = 12.sp)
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
        msgs.put(
            JSONObject()
                .put("role", if (item.fromUser) "user" else "assistant")
                .put("content", item.text)
        )
    }
    val payload = JSONObject()
        .put("model", model.modelId)
        .put("messages", msgs)
        .put("temperature", 0.7)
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
