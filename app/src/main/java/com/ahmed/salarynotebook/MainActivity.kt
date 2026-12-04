package com.ahmed.salarynotebook

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------- Data ----------

data class Item(val id: Long, val name: String, val amount: Double, val bought: Boolean = false)
data class Month(val salary: Double = 0.0, val items: List<Item> = emptyList())
data class AppData(val currency: String = "EGP", val months: Map<String, Month> = emptyMap())

/** Saves everything on the phone (app-private storage). */
object Store {
    private const val PREFS = "salary_notebook"
    private const val KEY = "data"

    fun load(ctx: Context): AppData {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?: return AppData()
        return try {
            val root = JSONObject(raw)
            val monthsJson = root.optJSONObject("months") ?: JSONObject()
            val months = mutableMapOf<String, Month>()
            for (k in monthsJson.keys()) {
                val m = monthsJson.getJSONObject(k)
                val arr = m.optJSONArray("items") ?: JSONArray()
                val items = (0 until arr.length()).map { i ->
                    val j = arr.getJSONObject(i)
                    Item(j.getLong("id"), j.getString("name"), j.optDouble("amount", 0.0), j.optBoolean("bought", false))
                }
                months[k] = Month(m.optDouble("salary", 0.0), items)
            }
            AppData(root.optString("currency", "EGP"), months)
        } catch (e: Exception) {
            AppData()
        }
    }

    fun save(ctx: Context, d: AppData) {
        val monthsJson = JSONObject()
        for ((k, m) in d.months) {
            val arr = JSONArray()
            for (it in m.items) {
                arr.put(JSONObject().put("id", it.id).put("name", it.name).put("amount", it.amount).put("bought", it.bought))
            }
            monthsJson.put(k, JSONObject().put("salary", m.salary).put("items", arr))
        }
        val root = JSONObject().put("currency", d.currency).put("months", monthsJson)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, root.toString()).apply()
    }
}

private val numberFormat: NumberFormat = NumberFormat.getNumberInstance(Locale.US).apply { maximumFractionDigits = 2 }
fun fmt(v: Double): String = numberFormat.format(v)
fun parseAmount(s: String): Double = s.replace(",", "").trim().toDoubleOrNull() ?: 0.0
fun plain(v: Double): String = if (v == 0.0) "" else if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()

// ---------- Theme ----------

private val Ink = Color(0xFF1B2A5C)
private val MarginRed = Color(0xFFD93A40)
private val Green = Color(0xFF1D7A4C)

@Composable
fun NotebookTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) {
        darkColorScheme(
            primary = Color(0xFFDBE4FF), onPrimary = Color(0xFF0F1528),
            background = Color(0xFF0F1528), surface = Color(0xFF0F1528),
            surfaceVariant = Color(0xFF1A2444), error = Color(0xFFFF6B70),
            tertiary = Color(0xFF5FD39A)
        )
    } else {
        lightColorScheme(
            primary = Ink, onPrimary = Color.White,
            background = Color.White, surface = Color.White,
            surfaceVariant = Color(0xFFEEF3FC), error = MarginRed,
            tertiary = Green
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

// ---------- Activity ----------

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { NotebookTheme { NotebookScreen() } }
    }
}

// ---------- Screen ----------

@Composable
fun NotebookScreen() {
    val ctx = LocalContext.current
    var data by remember { mutableStateOf(Store.load(ctx)) }
    var ym by remember { mutableStateOf(YearMonth.now()) }
    val key = ym.toString()
    val month = data.months[key] ?: Month()
    val prevMonth = data.months[ym.minusMonths(1).toString()]

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<Item?>(null) }
    var newName by remember { mutableStateOf("") }
    var newAmount by remember { mutableStateOf("") }
    var salaryText by remember(key) { mutableStateOf(plain(month.salary)) }
    var currencyText by remember { mutableStateOf(data.currency) }

    fun update(d: AppData) {
        data = d
        Store.save(ctx, d)
    }

    fun updateMonth(k: String, change: (Month) -> Month) {
        val m = data.months[k] ?: Month()
        update(data.copy(months = data.months + (k to change(m))))
    }

    fun addItem() {
        if (newName.isBlank()) return
        val item = Item(System.currentTimeMillis(), newName.trim(), parseAmount(newAmount))
        updateMonth(key) { m -> m.copy(items = m.items + item) }
        newName = ""
        newAmount = ""
    }

    val planned = month.items.sumOf { it.amount }
    val bought = month.items.filter { it.bought }.sumOf { it.amount }
    val remaining = month.salary - planned
    val usedFraction = when {
        month.salary > 0 -> (planned / month.salary).toFloat().coerceIn(0f, 1f)
        planned > 0 -> 1f
        else -> 0f
    }
    val colors = MaterialTheme.colorScheme

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Surface(shadowElevation = 8.dp, color = colors.surface) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newName, onValueChange = { newName = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Item") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )
                    OutlinedTextField(
                        value = newAmount, onValueChange = { newAmount = it },
                        modifier = Modifier.width(112.dp),
                        placeholder = { Text("Amount") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { addItem() })
                    )
                    Button(onClick = { addItem() }) { Text("Add") }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 16.dp,
                start = 16.dp, end = 16.dp
            )
        ) {
            // Title + month switcher
            item {
                Text("My salary notebook", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { ym = ym.minusMonths(1) }) { Text("‹", fontSize = 28.sp) }
                    Text(
                        ym.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
                        modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 20.sp
                    )
                    TextButton(onClick = { ym = ym.plusMonths(1) }) { Text("›", fontSize = 28.sp) }
                }
            }

            // Summary card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Text("Remaining from salary", fontSize = 14.sp)
                        Text(
                            "${fmt(remaining)} ${data.currency}",
                            fontSize = 42.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1,
                            color = if (remaining < 0) colors.error else colors.primary
                        )
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { usedFraction },
                            modifier = Modifier.fillMaxWidth().height(10.dp),
                            color = if (remaining < 0) colors.error else colors.primary,
                            trackColor = colors.background
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth()) {
                            Stat("Salary", fmt(month.salary), Modifier.weight(1f))
                            Stat("Planned", fmt(planned), Modifier.weight(1f))
                            Stat("Bought", fmt(bought), Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = salaryText,
                                onValueChange = { t ->
                                    salaryText = t
                                    updateMonth(key) { m -> m.copy(salary = parseAmount(t)) }
                                },
                                modifier = Modifier.weight(1f),
                                label = { Text("This month's salary") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                            )
                            OutlinedTextField(
                                value = currencyText,
                                onValueChange = { t ->
                                    currencyText = t.take(5)
                                    update(data.copy(currency = currencyText.trim()))
                                },
                                modifier = Modifier.width(90.dp),
                                label = { Text("Currency") }, singleLine = true
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    "What I'll buy this month", fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                )
            }

            if (month.items.isEmpty()) {
                item {
                    Column(Modifier.padding(vertical = 12.dp)) {
                        Text("Nothing written yet. Add your first item at the bottom.", color = colors.primary.copy(alpha = 0.7f))
                        if (prevMonth != null && prevMonth.items.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(onClick = {
                                val base = System.currentTimeMillis()
                                updateMonth(key) { m ->
                                    m.copy(
                                        salary = if (m.salary == 0.0) prevMonth.salary else m.salary,
                                        items = prevMonth.items.mapIndexed { i, it -> it.copy(id = base + i, bought = false) }
                                    )
                                }
                                salaryText = plain(if (month.salary == 0.0) prevMonth.salary else month.salary)
                            }) { Text("Copy last month's list") }
                        }
                    }
                }
            }

            items(month.items, key = { it.id }) { item ->
                Row(
                    Modifier.fillMaxWidth().clickable { editing = item }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = item.bought,
                        onCheckedChange = { checked ->
                            updateMonth(key) { m -> m.copy(items = m.items.map { if (it.id == item.id) it.copy(bought = checked) else it }) }
                        }
                    )
                    Text(
                        item.name, modifier = Modifier.weight(1f), fontSize = 17.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                        textDecoration = if (item.bought) TextDecoration.LineThrough else null,
                        color = if (item.bought) colors.primary.copy(alpha = 0.5f) else colors.primary
                    )
                    Text(fmt(item.amount), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                    TextButton(onClick = {
                        val k = key
                        val index = month.items.indexOfFirst { it.id == item.id }
                        updateMonth(k) { m -> m.copy(items = m.items.filter { it.id != item.id }) }
                        scope.launch {
                            snackbar.currentSnackbarData?.dismiss()
                            val r = snackbar.showSnackbar("Deleted \"${item.name}\"", actionLabel = "Undo", duration = SnackbarDuration.Short)
                            if (r == SnackbarResult.ActionPerformed) {
                                updateMonth(k) { m ->
                                    val list = m.items.toMutableList()
                                    list.add(index.coerceIn(0, list.size), item)
                                    m.copy(items = list)
                                }
                            }
                        }
                    }) { Text("✕", fontSize = 18.sp, color = colors.error) }
                }
                HorizontalDivider(color = colors.surfaceVariant)
            }

            if (month.items.isNotEmpty()) {
                item {
                    Text(
                        "Tick an item when you buy it. Tap an item to change it.",
                        fontSize = 13.sp, color = colors.primary.copy(alpha = 0.6f),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }

    // Edit dialog
    editing?.let { target ->
        var name by remember(target.id) { mutableStateOf(target.name) }
        var amount by remember(target.id) { mutableStateOf(plain(target.amount)) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Edit item") },
            text = {
                Column {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Item") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = amount, onValueChange = { amount = it }, label = { Text("Amount") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    updateMonth(key) { m ->
                        m.copy(items = m.items.map {
                            if (it.id == target.id) it.copy(name = name.trim().ifEmpty { it.name }, amount = parseAmount(amount)) else it
                        })
                    }
                    editing = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.primary)
    }
}
