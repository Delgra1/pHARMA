package kz.pharmabeta

import android.os.Bundle
import android.content.Context
import android.media.MediaPlayer
import android.os.SystemClock
import android.net.Uri
import android.graphics.BitmapFactory
import android.content.Intent
import android.content.ActivityNotFoundException
import java.io.File
import java.io.FileOutputStream
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextAlign
import com.google.android.gms.mlkit.vision.codescanner.GmsBarcodeScanning
import com.googlecode.tesseract.android.TessBaseAPI
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Palette
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kz.pharmabeta.data.AppDatabase
import kz.pharmabeta.data.Medicine
import kz.pharmabeta.data.MedicineDao

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = AppDatabase.get(this)
        lifecycleScope.launch {
            // Seed before showing the UI so the user cannot create the first record
            // while the starter catalog is still being inserted.
            try { withContext(Dispatchers.IO) { AppDatabase.seedIfEmpty(database) } }
            catch (_: Exception) { /* The catalog can still open if seeding fails. */ }
            val dao = database.medicineDao()
            setContent {
                val prefs = getSharedPreferences("pharma_preferences", MODE_PRIVATE)
                var themeName by remember { mutableStateOf(prefs.getString("theme", null)?.takeUnless { it == "Green Calm" } ?: "Moss Apothecary") }
                var darkMode by remember { mutableStateOf(prefs.getBoolean("dark_mode", false)) }
                var easterSound by remember { mutableStateOf(prefs.getBoolean("easter_sound", true)) }
                val palette = themePalette(themeName, darkMode)
                MaterialTheme(colorScheme = palette, shapes = Shapes(
                    extraSmall = RoundedCornerShape(10.dp), small = RoundedCornerShape(16.dp),
                    medium = RoundedCornerShape(22.dp), large = RoundedCornerShape(28.dp)
                )) {
                    Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
                        Box(Modifier.fillMaxSize().mossTexture(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.primary.copy(alpha = 0.055f))) {
                            PharmaApp(dao = dao, themeName = themeName, darkMode = darkMode, easterSound = easterSound,
                                onThemeChange = { themeName = it; prefs.edit().putString("theme", it).apply() },
                                onDarkModeChange = { darkMode = it; prefs.edit().putBoolean("dark_mode", it).apply() },
                                onEasterSoundChange = { easterSound = it; prefs.edit().putBoolean("easter_sound", it).apply() },
                                onSave = { medicine ->
                                    if (medicine.id == 0L) { val id = dao.insert(medicine); dao.getById(id) }
                                    else { dao.update(medicine); dao.getById(medicine.id) }
                                }, onDelete = { dao.delete(it) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PharmaApp(
    dao: MedicineDao,
    themeName: String,
    darkMode: Boolean,
    easterSound: Boolean,
    onThemeChange: (String) -> Unit,
    onDarkModeChange: (Boolean) -> Unit,
    onEasterSoundChange: (Boolean) -> Unit,
    onSave: suspend (Medicine) -> Medicine?,
    onDelete: suspend (Medicine) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var selectedMedicine by remember { mutableStateOf<Medicine?>(null) }
    var editorTarget by remember { mutableStateOf<Medicine?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Medicine?>(null) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val medicines by dao.search(query).collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val tapTracker = remember { EasterEggTapTracker() }
    var showEasterEgg by remember { mutableStateOf(false) }
    fun handleLogoTap() {
        if (tapTracker.registerTap(SystemClock.elapsedRealtime())) {
            showEasterEgg = true
            if (easterSound) {
                try {
                    val player = MediaPlayer.create(context, kz.pharmabeta.R.raw.meow)
                    if (player != null) { player.setOnCompletionListener { it.release() }; player.start() }
                } catch (_: Exception) { Toast.makeText(context, "Секрет найден! Мяу 🐾", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(modifier = Modifier.clickable { handleLogoTap() }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primary) {
                        Icon(Icons.Filled.Medication, contentDescription = "Временная иконка",
                            tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(10.dp).size(28.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Фарма-помощник", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("MOSS APOTHECARY · BETA", style = MaterialTheme.typography.labelMedium)
                    }
                }
                HorizontalDivider()
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selectedTab == 0, { selectedTab = 0; selectedMedicine = null }, icon = { Icon(Icons.Filled.Home, null) }, label = { Text("Главная") })
                NavigationBarItem(selectedTab == 1, { selectedTab = 1; selectedMedicine = null }, icon = { Icon(Icons.Filled.Search, null) }, label = { Text("Лекарства") })
                NavigationBarItem(selectedTab == 2, { selectedTab = 2; selectedMedicine = null }, icon = { Icon(Icons.Filled.QrCodeScanner, null) }, label = { Text("Сканер") })
                NavigationBarItem(selectedTab == 3, { selectedTab = 3; selectedMedicine = null }, icon = { Icon(Icons.Filled.FavoriteBorder, null) }, label = { Text("Журнал") })
                NavigationBarItem(selectedTab == 4, { selectedTab = 4; selectedMedicine = null }, icon = { Icon(Icons.Filled.Palette, null) }, label = { Text("Вид") })
                NavigationBarItem(selectedTab == 5, { selectedTab = 5; selectedMedicine = null }, icon = { Icon(Icons.Filled.History, null) }, label = { Text("О проекте") })
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            val current = selectedMedicine
            if (current != null) {
                MedicineDetails(
                    medicine = current,
                    onBack = { selectedMedicine = null },
                    onEdit = { editorTarget = current; showEditor = true },
                    onDelete = { pendingDelete = current }
                )
            } else when (selectedTab) {
                0 -> HomeScreen(medicines.size) { selectedTab = 1 }
                1 -> {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("База лекарств", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("${medicines.size} карточек · сведения требуют проверки", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { editorTarget = null; showEditor = true }) { Icon(Icons.Filled.Add, contentDescription = "Добавить лекарство") }
                    }
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        placeholder = { Text("Название, действующее вещество, категория…") },
                        leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true
                    )
                    if (medicines.isEmpty()) {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(if (query.isBlank()) "База загружается…" else "Ничего не найдено. Попробуйте другой запрос.")
                        }
                    } else LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(medicines, key = { _, med -> med.id }) { index, med ->
                            Card(Modifier.fillMaxWidth().clickable { selectedMedicine = med }, shape = organicShape(index),
                                border = androidx.compose.foundation.BorderStroke(0.9.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))) {
                                Column(Modifier.fillMaxWidth().padding(16.dp).mossTexture(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.primary.copy(alpha = 0.045f))) {
                                    Text(med.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(med.activeIngredient, style = MaterialTheme.typography.bodyMedium)
                                    Spacer(Modifier.height(4.dp))
                                    Text(med.category, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.height(8.dp))
                                    Text(if (med.reviewed) "Источник проверен" else "⚠ Шаблон: источник не проверен", style = MaterialTheme.typography.labelSmall,
                                        color = if (med.reviewed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                2 -> ScannerScreen()
                3 -> ObservationPlaceholder()
                4 -> AppearanceSettings(themeName, darkMode, easterSound, onThemeChange, onDarkModeChange, onEasterSoundChange)
                else -> AboutScreen()
            }
        }
    }

    if (showEditor) {
        MedicineEditorDialog(
            medicine = editorTarget,
            saving = saving,
            errorMessage = errorMessage,
            onDismiss = { if (!saving) { showEditor = false; errorMessage = null } },
            onSave = { medicine ->
                scope.launch {
                    saving = true
                    errorMessage = null
                    try {
                        val saved = onSave(medicine)
                        if (saved != null) selectedMedicine = saved
                        showEditor = false
                    } catch (e: Exception) {
                        errorMessage = "Не удалось сохранить запись. Проверьте данные и попробуйте снова."
                    } finally {
                        saving = false
                    }
                }
            }
        )
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Удалить карточку?") },
            text = { Text("Карточка «${toDelete.name}» будет удалена из локальной базы этого телефона.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try { onDelete(toDelete); selectedMedicine = null; pendingDelete = null }
                        catch (e: Exception) { errorMessage = "Не удалось удалить карточку."; pendingDelete = null }
                    }
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Отмена") } }
        )
    }

    errorMessage?.let { message ->
        if (!showEditor) AlertDialog(onDismissRequest = { errorMessage = null }, title = { Text("Ошибка") }, text = { Text(message) }, confirmButton = { TextButton(onClick = { errorMessage = null }) { Text("ОК") } })
    }
    if (showEasterEgg) AlertDialog(onDismissRequest = { showEasterEgg = false },
        title = { Text("🐾 Секрет найден!") }, text = { Text("Мяу! Маленькая пасхалка фарма-помощника.", textAlign = TextAlign.Center) },
        confirmButton = { TextButton(onClick = { showEasterEgg = false }) { Text("Мяу 🐱") } })
}

@Composable
private fun MedicineEditorDialog(
    medicine: Medicine?,
    saving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (Medicine) -> Unit
) {
    var name by remember(medicine?.id) { mutableStateOf(medicine?.name.orEmpty()) }
    var ingredient by remember(medicine?.id) { mutableStateOf(medicine?.activeIngredient.orEmpty()) }
    var category by remember(medicine?.id) { mutableStateOf(medicine?.category.orEmpty()) }
    var effects by remember(medicine?.id) { mutableStateOf(medicine?.sideEffects.orEmpty()) }
    var cautions by remember(medicine?.id) { mutableStateOf(medicine?.cautions.orEmpty()) }
    var sourceName by remember(medicine?.id) { mutableStateOf(medicine?.sourceName.orEmpty()) }
    var sourceUrl by remember(medicine?.id) { mutableStateOf(medicine?.sourceUrl.orEmpty()) }
    var validationError by remember(medicine?.id) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (medicine == null) "Добавить препарат" else "Редактировать карточку") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it; validationError = null }, label = { Text("Название *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(ingredient, { ingredient = it }, label = { Text("Действующее вещество") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(category, { category = it }, label = { Text("Категория") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(effects, { effects = it }, label = { Text("Побочные эффекты / статус проверки") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(cautions, { cautions = it }, label = { Text("Предупреждения") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(sourceName, { sourceName = it }, label = { Text("Источник") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(sourceUrl, { sourceUrl = it }, label = { Text("Ссылка на источник") }, modifier = Modifier.fillMaxWidth())
                Text("Новая или изменённая карточка автоматически остаётся непроверенной. Не вводите медицинские сведения без проверки официальной инструкции.", style = MaterialTheme.typography.bodySmall)
                validationError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                if (name.isBlank()) validationError = "Укажите название препарата."
                else onSave(Medicine(
                    id = medicine?.id ?: 0L,
                    name = name.trim(), activeIngredient = ingredient.trim(), category = category.trim(),
                    sideEffects = effects.trim().ifBlank { "Не заполнено. Требуется проверка по официальной инструкции." },
                    cautions = cautions.trim().ifBlank { "Не заполнено. Требуется проверка по официальной инструкции." },
                    sourceName = sourceName.trim().ifBlank { "Источник не указан — требуется проверка" },
                    sourceUrl = sourceUrl.trim(), reviewed = false
                ))
            }) { Text(if (saving) "Сохранение…" else "Сохранить") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun HomeScreen(count: Int, onOpenCatalog: () -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Card(shape = CutCornerShape(topStart = 26.dp, topEnd = 8.dp, bottomEnd = 26.dp, bottomStart = 8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary), elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp).mossTexture(MaterialTheme.colorScheme.primary, Color(0xFFB6C99B).copy(alpha = 0.20f))) {
                    Text("Аптечный справочник", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("$count записей · ваша локальная коллекция", color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = onOpenCatalog, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.primary)) { Text("Открыть гербарий лекарств") }
                }
            }
        }
        item { InfoCard("⚠ Медицинская информация", "Все стартовые карточки требуют проверки по официальной инструкции конкретного продукта. Они не предназначены для выбора лечения или изменения дозировки.") }
        item { InfoCard("🇰🇿 Источник для проверки", "Государственный реестр лекарственных средств РК: register.ndda.kz. Наличие поискового термина в каталоге приложения не подтверждает регистрацию конкретной дозировки или производителя.") }
        item { InfoCard("🔒 Приватность", "Карточки хранятся локально на телефоне. В этой версии нет аккаунта, облачной синхронизации или отправки данных на сервер.") }
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Card(shape = organicShape(title.hashCode()), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp), border = androidx.compose.foundation.BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f))) {
        Column(Modifier.fillMaxWidth().padding(16.dp).mossTexture(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.primary.copy(alpha = 0.045f))) {
            Text(title, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun MedicineDetails(medicine: Medicine, onBack: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            TextButton(onClick = onBack) { Text("← Назад к базе") }
            Text(medicine.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(medicine.category, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Редактировать") }
                OutlinedButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Удалить") }
            }
        }
        item { InfoCard("Действующее вещество", medicine.activeIngredient.ifBlank { "Не указано" }) }
        item { InfoCard("Возможные побочные эффекты", medicine.sideEffects) }
        item { InfoCard("Предупреждения", medicine.cautions) }
        item { InfoCard("Источник", medicine.sourceName + if (medicine.sourceUrl.isBlank()) "" else "\n${medicine.sourceUrl}") }
        item {
            Text(if (medicine.reviewed) "Статус: источник проверен" else "Статус: не проверено — не использовать как медицинскую рекомендацию",
                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ObservationPlaceholder() {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Наблюдения", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        InfoCard("Следующий модуль", "Здесь появится журнал симптомов. Сейчас этот раздел ещё не реализован.")
    }
}

@Composable
private fun AboutScreen() {
    val context = LocalContext.current
    fun openOfficial(url: String) {
        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: ActivityNotFoundException) { Toast.makeText(context, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show() }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("О beta-проекте", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        InfoCard("Назначение", "Учебный Android-прототип для каталога лекарств и распознавания текста инструкций. OCR — вспомогательный инструмент: распознанный текст обязательно сверять с оригиналом.")
        InfoCard("Государственный реестр РК", "Основной источник для проверки регистрации конкретного препарата, производителя, формы выпуска и утверждённой инструкции. Откроется официальный сайт НЦЭЛС и МИ.")
        Button(onClick = { openOfficial("https://register.ndda.kz/") }, modifier = Modifier.fillMaxWidth()) { Text("Открыть Госреестр лекарств РК") }
        OutlinedButton(onClick = { openOfficial("https://www.ndda.kz/page/additional-monitoring") }, modifier = Modifier.fillMaxWidth()) { Text("Дополнительный мониторинг безопасности") }
        OutlinedButton(onClick = { openOfficial("https://www.ndda.kz/page/edit-ohls-imp") }, modifier = Modifier.fillMaxWidth()) { Text("Официальные обновления инструкций") }
        OutlinedButton(onClick = { openOfficial("https://www.ndda.kz/") }, modifier = Modifier.fillMaxWidth()) { Text("Сайт НЦЭЛС и МИ Казахстана") }
        InfoCard("Ограничение интеграции", "Официальный реестр доступен по ссылке. Публичный документированный API для автоматической загрузки карточек и инструкций в это приложение не подтверждён, поэтому приложение не выдаёт веб-поиск за синхронизацию базы и не копирует медицинские сведения автоматически.")
        InfoCard("Медицинская безопасность", "Стартовые карточки — шаблоны, а не подтверждённая база медицинских данных. Не используйте прототип для выбора лечения, дозировки или изменения назначений.")
        InfoCard("Данные", "Каталог хранится локально на устройстве. Не отправляйте фотографии рецептов или персональные медицинские документы посторонним сервисам.")
    }
}

private fun themePalette(name: String, dark: Boolean): ColorScheme {
    val light = when (name) {
        "Moss Apothecary" -> lightColorScheme(
            primary = Color(0xFF385B3D), onPrimary = Color(0xFFF7F3E8),
            secondary = Color(0xFF71865A), onSecondary = Color(0xFFFFFFFF),
            tertiary = Color(0xFF9A7654), background = Color(0xFFE9E8D9),
            surface = Color(0xFFF5F1E5), surfaceVariant = Color(0xFFDCE1CF),
            onSurface = Color(0xFF28372B), onBackground = Color(0xFF28372B),
            error = Color(0xFFB3261E)
        )
        "Deep Green" -> lightColorScheme(primary = Color(0xFF14532D), onPrimary = Color.White, secondary = Color(0xFF39734A), background = Color(0xFFF0F4ED), surface = Color(0xFFFAFCF7), error = Color(0xFFB3261E))
        "Violet" -> lightColorScheme(primary = Color(0xFF6D4AA3), onPrimary = Color.White, secondary = Color(0xFF8B72B8), background = Color(0xFFFAF8FC), surface = Color(0xFFFFFFFF), error = Color(0xFFB3261E))
        "Turquoise" -> lightColorScheme(primary = Color(0xFF087F8C), onPrimary = Color.White, secondary = Color(0xFF3F9C9A), background = Color(0xFFF4FAF9), surface = Color(0xFFFFFFFF), error = Color(0xFFB3261E))
        else -> lightColorScheme(primary = Color(0xFF247A54), onPrimary = Color.White, secondary = Color(0xFF548D6B), background = Color(0xFFF5F9F5), surface = Color(0xFFFFFFFF), error = Color(0xFFB3261E))
    }
    if (!dark) return light
    // Each theme keeps its own hue family in dark mode instead of falling back to green.
    val darkTokens = when (name) {
        "Moss Apothecary" -> Triple(Color(0xFFAFC58F), Color(0xFF1A2119), Color(0xFF283328))
        "Deep Green" -> Triple(Color(0xFF91C99B), Color(0xFF101B14), Color(0xFF1B2A20))
        "Violet" -> Triple(Color(0xFFC9B0F0), Color(0xFF1D1825), Color(0xFF2B2238))
        "Turquoise" -> Triple(Color(0xFF8BD5D0), Color(0xFF102020), Color(0xFF1A3030))
        else -> Triple(light.primary, Color(0xFF171E17), Color(0xFF222C22))
    }
    return darkColorScheme(
        primary = darkTokens.first,
        onPrimary = Color(0xFF142018),
        secondary = darkTokens.first.copy(alpha = 0.78f),
        background = darkTokens.second,
        surface = darkTokens.third,
        surfaceVariant = darkTokens.third.copy(red = (darkTokens.third.red * 0.88f).coerceIn(0f, 1f)),
        onSurface = Color(0xFFF0F0E7),
        onBackground = Color(0xFFE8EBDD),
        error = Color(0xFFFFB4AB)
    )
}

/** Asymmetric organic silhouettes: each information tile gets a subtly different outline. */
private fun organicShape(seed: Int): Shape = when ((seed and Int.MAX_VALUE) % 5) {
    0 -> RoundedCornerShape(topStart = 25.dp, topEnd = 9.dp, bottomEnd = 22.dp, bottomStart = 8.dp)
    1 -> RoundedCornerShape(topStart = 9.dp, topEnd = 25.dp, bottomEnd = 8.dp, bottomStart = 22.dp)
    2 -> CutCornerShape(topStart = 18.dp, topEnd = 5.dp, bottomEnd = 18.dp, bottomStart = 5.dp)
    3 -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 7.dp, bottomStart = 25.dp)
    else -> RoundedCornerShape(topStart = 7.dp, topEnd = 22.dp, bottomEnd = 25.dp, bottomStart = 18.dp)
}

/** Procedural tactile finish: layered paper grain, fibres, pores and irregular mineral flecks.
 *  All texture is drawn by Compose Canvas: no photos, bitmaps, illustrations or network assets. */
private fun Modifier.mossTexture(base: Color, fleck: Color): Modifier = this.drawBehind {
    drawRect(base)
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@drawBehind

    // Multi-scale deterministic grain: broad mineral clouds, fine pores and short fibres.
    // It is generated at draw time, so there are no bitmap assets or network images.
    fun noise(ix: Int, iy: Int, salt: Int): Int {
        var n = ix * 374761393 + iy * 668265263 + salt * 1442695041
        n = (n xor (n ushr 13)) * 1274126177
        return (n xor (n ushr 16)) and 0x7fffffff
    }
    val unit = 1.dp.toPx()
    val broadStep = 34.dp.toPx()
    var gy = 0
    var y = 0f
    while (y < h) {
        var gx = 0
        var x = 0f
        while (x < w) {
            val n = noise(gx, gy, 7)
            val radius = (5f + (n % 11)) * unit
            val alpha = fleck.alpha * (0.018f + (n % 7) * 0.004f)
            drawCircle(fleck.copy(alpha = alpha), radius, Offset(x, y))
            gx++
            x += broadStep
        }
        gy++
        y += broadStep
    }

    val stepX = 8.5.dp.toPx()
    val stepY = 7.5.dp.toPx()
    var row = 0
    y = 2.dp.toPx()
    while (y < h) {
        var col = 0
        x = ((row % 2) * 3.5f * unit) + 2.dp.toPx()
        while (x < w) {
            val n = noise(col, row, 31)
            val a = fleck.alpha * (0.045f + (n % 10) * 0.012f)
            val r = (0.12f + (n % 6) * 0.075f) * unit
            drawCircle(fleck.copy(alpha = a), r, Offset(x, y))
            if (n % 3 == 0) {
                val len = (2.2f + (n % 8) * 0.7f) * unit
                val rise = (((n ushr 3) % 5) - 2) * 0.22f * unit
                drawLine(fleck.copy(alpha = a * 1.45f), Offset(x, y), Offset(x + len, y + rise), strokeWidth = 0.38f * unit)
            }
            if (n % 13 == 0) {
                val pore = (0.45f + (n % 3) * 0.22f) * unit
                drawCircle(fleck.copy(alpha = fleck.alpha * 0.16f), pore, Offset(x + 1.6f * unit, y + 1.2f * unit))
            }
            if (n % 37 == 0) {
                drawLine(fleck.copy(alpha = fleck.alpha * 0.18f), Offset(x - unit, y + 2f * unit), Offset(x + 6f * unit, y + 3f * unit), strokeWidth = 0.55f * unit)
            }
            col++
            x += stepX
        }
        row++
        y += stepY
    }

    // A restrained inset rim makes the material feel layered without looking glossy.
    val edge = fleck.copy(alpha = fleck.alpha * 0.20f)
    drawLine(edge, Offset(6f * unit, 1.2f * unit), Offset(w - 6f * unit, 1.2f * unit), strokeWidth = 0.75f * unit)
    drawLine(edge.copy(alpha = edge.alpha * 0.55f), Offset(6f * unit, h - 1.2f * unit), Offset(w - 6f * unit, h - 1.2f * unit), strokeWidth = 0.65f * unit)
}


@Composable
private fun AppearanceSettings(themeName: String, darkMode: Boolean, easterSound: Boolean,
    onThemeChange: (String) -> Unit, onDarkModeChange: (Boolean) -> Unit, onEasterSoundChange: (Boolean) -> Unit) {
    val themes = listOf("Moss Apothecary", "Deep Green", "Violet", "Turquoise")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Настройки → Внешний вид", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Выбери оформление. Выбор сохраняется на этом телефоне.", style = MaterialTheme.typography.bodyMedium)
        themes.forEach { theme ->
            val colors = themePalette(theme, darkMode)
            Card(Modifier.fillMaxWidth().clickable { onThemeChange(theme) }, shape = organicShape(theme.hashCode()), elevation = CardDefaults.cardElevation(defaultElevation = 3.dp), colors = CardDefaults.cardColors(containerColor = colors.surface), border = if (themeName == theme) androidx.compose.foundation.BorderStroke(2.dp, colors.primary) else androidx.compose.foundation.BorderStroke(0.7.dp, colors.primary.copy(alpha = 0.18f))) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(color = colors.primary, shape = RoundedCornerShape(14.dp), modifier = Modifier.size(42.dp).mossTexture(colors.primary, Color(0xFFD9E3C5).copy(alpha = 0.28f))) {}
                    Column(Modifier.weight(1f)) {
                        Text(theme, fontWeight = FontWeight.Bold, color = colors.onSurface)
                        Text(when(theme) { "Moss Apothecary" -> "Мох, состаренная бумага и фактура леса"; "Deep Green" -> "Насыщенный технологичный зелёный"; "Violet" -> "Мягкие сиреневые акценты"; "Turquoise" -> "Лёгкий бирюзовый стиль"; else -> "Белый фон и спокойная зелень" }, color = colors.onSurface, style = MaterialTheme.typography.bodySmall)
                    }
                    RadioButton(selected = themeName == theme, onClick = { onThemeChange(theme) })
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("Тёмный режим", fontWeight = FontWeight.Medium); Text("Локальная настройка", style = MaterialTheme.typography.bodySmall) }
            Switch(checked = darkMode, onCheckedChange = onDarkModeChange)
        }
        HorizontalDivider()
        Text("Пасхалка", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("Звуковые эффекты пасхалки"); Text("Пять нажатий на значок вверху за 7 секунд", style = MaterialTheme.typography.bodySmall) }
            Switch(checked = easterSound, onCheckedChange = onEasterSoundChange)
        }
        Text("Медицинские предупреждения сохраняют смысл независимо от выбранной темы.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ScannerScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var resultText by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Можно выбрать одну или несколько страниц инструкции. Распознавание выполняется на устройстве.") }
    var busy by remember { mutableStateOf(false) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                busy = true
                status = "Подготовка OCR…"
                resultText = ""
                try {
                    val text = withContext(Dispatchers.IO) { recognizeInstructionPages(context, uris) }
                    resultText = text
                    status = if (text.isBlank()) "Текст не распознан. Попробуйте чёткие фотографии без бликов." else "Распознано страниц: ${uris.size}. Проверьте каждую цифру, название и единицу измерения по оригиналу."
                } catch (e: Exception) {
                    status = "Не удалось обработать изображения: ${e.message ?: "ошибка OCR"}. Исходные файлы не изменены."
                } finally { busy = false }
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Сканер лекарства", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        InfoCard("QR-код / штрихкод", "Сканер показывает содержимое кода, но не открывает ссылки автоматически. QR-код сам по себе не подтверждает подлинность препарата.")
        Button(enabled = !busy, onClick = {
            try {
                GmsBarcodeScanning.getClient(context).startScan()
                    .addOnSuccessListener { barcode -> resultText = barcode.rawValue.orEmpty(); status = if (resultText.startsWith("http://") || resultText.startsWith("https://")) "Обнаружена ссылка. Она не открыта автоматически — проверьте домен и сравните данные с Госреестром." else "Код распознан. Сверьте данные с официальной инструкцией." }
                    .addOnFailureListener { status = "Сканирование отменено или недоступно. Попробуйте ещё раз." }
            } catch (_: Exception) { status = "Сканер QR-кодов сейчас недоступен. Проверьте сервисы Google Play." }
        }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Filled.QrCodeScanner, null); Spacer(Modifier.width(8.dp)); Text("Сканировать QR-код") }
        OutlinedButton(enabled = !busy, onClick = { imagePicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.DocumentScanner, null); Spacer(Modifier.width(8.dp)); Text("Распознать страницы инструкции")
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(status, style = MaterialTheme.typography.bodyMedium)
        if (resultText.isNotBlank()) {
            Text("Результат для проверки", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Card { Column(Modifier.padding(12.dp)) { Text(resultText.take(30000)); if (resultText.length > 30000) Text("Текст сокращён для отображения.", style = MaterialTheme.typography.bodySmall) } }
            OutlinedButton(onClick = { android.content.ClipData.newPlainText("Результат сканирования", resultText).let { clip -> (context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(clip) }; Toast.makeText(context, "Текст скопирован", Toast.LENGTH_SHORT).show() }, modifier = Modifier.fillMaxWidth()) { Text("Скопировать результат") }
        }
        InfoCard("Языки OCR", "Встроены модели Tesseract для русского, казахского и английского текста. Качество зависит от фокуса, освещения, качества печати и ориентации страницы.")
        InfoCard("Важно", "OCR может ошибаться в названиях, дозировках, противопоказаниях и десятичных знаках. Он не подтверждает подлинность лекарства и не обновляет базу автоматически. Сверяйте оригинал с Госреестром РК.")
    }
}

private fun recognizeInstructionPages(context: Context, uris: List<Uri>): String {
    val dataDir = File(context.filesDir, "tesseract")
    val tessdataDir = File(dataDir, "tessdata")
    if (!tessdataDir.exists() && !tessdataDir.mkdirs()) error("не удалось создать каталог OCR")
    listOf("rus", "kaz", "eng").forEach { language ->
        val target = File(tessdataDir, "$language.traineddata")
        if (!target.exists()) {
            context.assets.open("tessdata/$language.traineddata").use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            }
        }
    }
    val api = TessBaseAPI()
    if (!api.init(dataDir.absolutePath, "rus+kaz+eng")) {
        api.end()
        error("не удалось запустить OCR-модели")
    }
    return try {
        uris.mapIndexedNotNull { index, uri ->
            val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                ?: return@mapIndexedNotNull null
            try {
                api.setImage(bitmap)
                val pageText = api.getUTF8Text().orEmpty()
                "--- Страница ${index + 1} ---\n$pageText".takeIf { pageText.isNotBlank() }
            } finally { bitmap.recycle() }
        }.joinToString("\n\n")
    } finally { api.end() }
}
