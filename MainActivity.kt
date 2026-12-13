package ir.vakilyar.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = VakilDatabase.get(this).clientDao()
        setContent {
            MaterialTheme {
                VakilyarApp(dao)
            }
        }
    }
}

@Composable
fun VakilyarApp(dao: ClientDao) {
    var selected by remember { mutableStateOf(0) }
    val titles = listOf("موکلین", "دستیار حقوقی", "پرونده‌ها", "تنظیمات")
    Scaffold(
        topBar = {
            TopAppBarCompat(title = "وکیل‌یار", subtitle = "مدیریت هوشمند دفتر وکالت")
        },
        bottomBar = {
            NavigationBar {
                val icons = listOf(Icons.Default.People, Icons.Default.AutoAwesome, Icons.Default.Folder, Icons.Default.Settings)
                titles.forEachIndexed { index, title ->
                    NavigationBarItem(
                        selected = selected == index,
                        onClick = { selected = index },
                        icon = { Icon(icons[index], contentDescription = title) },
                        label = { Text(title) }
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (selected) {
                0 -> ClientsScreen(dao)
                1 -> DraftScreen()
                2 -> PlaceholderScreen("پرونده‌ها", "در گام بعد، پرونده‌های متعدد هر موکل، گردش کار و اسناد به این بخش افزوده می‌شود.")
                else -> PlaceholderScreen("تنظیمات", "قفل برنامه، پشتیبان‌گیری، نشانی سرور و تنظیمات محرمانگی در این بخش قرار می‌گیرد.")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopAppBarCompat(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ClientsScreen(dao: ClientDao) {
    val scope = rememberCoroutineScope()
    val clients by dao.observeAll().collectAsState(initial = emptyList())
    var showAdd by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("جست‌وجوی نام موکل یا شماره تماس") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            singleLine = true
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("فهرست موکلین (${clients.size})", style = MaterialTheme.typography.titleMedium)
            FilledTonalButton(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, null)
                Text("موکل جدید")
            }
        }
        Spacer(Modifier.height(8.dp))
        val filtered = clients.filter {
            it.fullName.contains(query, true) || it.phone.contains(query)
        }
        if (filtered.isEmpty()) {
            EmptyState("هنوز موکلی ثبت نشده است", "برای شروع، گزینه «موکل جدید» را انتخاب کن.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it.id }) { client ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(client.fullName, style = MaterialTheme.typography.titleMedium)
                                if (client.phone.isNotBlank()) Text("تماس: ${client.phone}")
                                if (client.nationalId.isNotBlank()) Text("کد ملی: ${client.nationalId}")
                            }
                            IconButton(onClick = { scope.launch { dao.delete(client) } }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "حذف موکل")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddClientDialog(
            onDismiss = { showAdd = false },
            onSave = { name, nationalId, phone, address, notes ->
                scope.launch {
                    dao.insert(Client(fullName = name, nationalId = nationalId, phone = phone, address = address, notes = notes))
                    showAdd = false
                }
            }
        )
    }
}

@Composable
fun AddClientDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var nationalId by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت موکل جدید") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("نام و نام خانوادگی *") }, singleLine = true)
                OutlinedTextField(nationalId, { nationalId = it }, label = { Text("کد ملی") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(phone, { phone = it }, label = { Text("شماره تماس") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                OutlinedTextField(address, { address = it }, label = { Text("نشانی") })
                OutlinedTextField(notes, { notes = it }, label = { Text("یادداشت") })
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onSave(name.trim(), nationalId.trim(), phone.trim(), address.trim(), notes.trim()) }) {
                Text("ذخیره")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DraftScreen() {
    var documentType by remember { mutableStateOf("لایحه دفاعیه") }
    var caseFacts by remember { mutableStateOf("") }
    var legalRequest by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    val types = listOf("لایحه دفاعیه", "دادخواست حقوقی", "شکواییه", "اظهارنامه", "درخواست اجرای احکام", "لایحه تجدیدنظرخواهی")

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("دستیار هوشمند حقوقی", style = MaterialTheme.typography.titleLarge)
        Text("اطلاعاتی را که خودت انتخاب می‌کنی برای تهیه پیش‌نویس ارسال کن.", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp))
        var expanded by remember { mutableStateOf(false) }
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
            OutlinedTextField(
                value = documentType, onValueChange = {}, readOnly = true,
                label = { Text("نوع سند") }, modifier = Modifier.menuAnchor().fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                types.forEach { type ->
                    DropdownMenuItem(text = { Text(type) }, onClick = { documentType = type; expanded = false })
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = caseFacts, onValueChange = { caseFacts = it },
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            label = { Text("شرح وقایع، خواسته، دفاعیات و مدارک مرتبط") },
            minLines = 5
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = legalRequest, onValueChange = { legalRequest = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("دستور اختصاصی به دستیار (اختیاری)") },
            minLines = 2
        )
        Spacer(Modifier.height(10.dp))
        Button(
            enabled = caseFacts.isNotBlank() && !loading,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                loading = true
                error = ""
                draft = ""
                scope.launch {
                    try {
                        draft = requestLegalDraft(documentType, caseFacts, legalRequest)
                    } catch (e: Exception) {
                        error = e.message ?: "ارتباط با سرور برقرار نشد."
                    } finally {
                        loading = false
                    }
                }
            }
        ) {
            if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Icon(Icons.Default.AutoAwesome, null)
            Spacer(Modifier.width(8.dp))
            Text(if (loading) "در حال تهیه پیش‌نویس..." else "تهیه پیش‌نویس با GPT")
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        if (draft.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text("پیش‌نویس — نیازمند بررسی و تأیید وکیل", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(draft, { draft = it }, modifier = Modifier.fillMaxWidth().weight(1f), minLines = 8)
        }
    }
}

suspend fun requestLegalDraft(type: String, facts: String, instruction: String): String =
    withContext(Dispatchers.IO) {
        val json = JSONObject().apply {
            put("documentType", type)
            put("facts", facts)
            put("instruction", instruction)
        }
        val request = Request.Builder()
            .url(BuildConfig.API_BASE_URL.trimEnd('/') + "/api/legal-draft")
            .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        OkHttpClient().newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException("خطای سرور (${response.code}): $body")
            JSONObject(body).optString("draft", "پاسخی دریافت نشد.")
        }
    }

@Composable
fun PlaceholderScreen(title: String, message: String) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(message, textAlign = TextAlign.Start, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun EmptyState(title: String, message: String) {
    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(42.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
