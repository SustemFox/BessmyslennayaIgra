package com.sustemfox.bessmyslennayaigra

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import kotlin.math.*
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sustemfox.bessmyslennayaigra.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) = super.onCreate(savedInstanceState).also { setContent { MeaninglessApp() } }
}

val thresholdMessages = mapOf(
    50 to "Ты достиг 50. Зачем? Никто не знает.",
    100 to "Сто. Круглое число. Но смысла не прибавилось.",
    250 to "Четверть тысячи. Огурец впечатлён.",
    500 to "Полтысячи. Где-то плачет картошка.",
    1000 to "ТЫСЯЧА. Ты потратил время. Навсегда.",
    2500 to "Две с половиной тысячи. Это уже диагноз.",
    5000 to "Пять тысяч. Вселенная заметила. Ей всё равно.",
    10000 to "ДЕСЯТЬ ТЫСЯЧ. Ты легенда бессмыслицы."
)

val titles = listOf("Нажми меня", "Не трогай", "Почти готово", "Возможно, сюда", "Кнопка", "Срочно нажми", "Осторожно!", "Тут что-то есть", "Не нажимай", "Последний шанс")

enum class RandomEvent { NONE, RUN_AWAY, COLOR_SHIFT, DOUBLE_POINTS, SHRINK, UPSIDE_DOWN }

private val background = Color(0xFF090F13)
private val surface = Color(0xFF132027)
val ink = Color(0xFFECF6F3)
val muted = Color(0xFFA1B7BE)

@Composable private fun MeaninglessApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("game_state", Context.MODE_PRIVATE) }
    var page by rememberSaveable { mutableStateOf("menu") }
    var soundEnabled by remember { mutableStateOf(prefs.getBoolean("sound_enabled", true)) }
    var vibrationEnabled by remember { mutableStateOf(prefs.getBoolean("vibration_enabled", true)) }
    val activity = context as? Activity
    BackHandler {
        when (page) {
            "game", "settings", "stats", "diary", "bureau" -> page = "menu"
            else -> activity?.finish()
        }
    }
    MaterialTheme(colorScheme = darkColorScheme(primary = mint, onPrimary = background, background = background, surface = surface)) {
        Surface(Modifier.fillMaxSize(), color = background) {
            AnimatedContent(modifier = Modifier.safeDrawingPadding(), targetState = page, transitionSpec = { fadeIn(tween(280)) togetherWith fadeOut(tween(180)) }, label = "page") { current ->
                when (current) {
                    "bureau" -> Bureau(prefs) { page = "menu" }
                    "game" -> GameScreen(prefs, soundEnabled, vibrationEnabled, onBack = { page = "menu" })
                    "settings" -> SettingsScreen(prefs, soundEnabled, vibrationEnabled, { soundEnabled = it; prefs.edit().putBoolean("sound_enabled", it).apply() }, { vibrationEnabled = it; prefs.edit().putBoolean("vibration_enabled", it).apply() }, { page = "menu" })
                    "stats" -> StatsScreen(prefs, onBack = { page = "menu" })
                    "diary" -> DiaryScreen(prefs, onBack = { page = "menu" })
                    else -> MenuScreen(onBureau = { page = "bureau" }, onPlay = { page = "game" }, onSettings = { page = "settings" }, onStats = { page = "stats" }, onDiary = { page = "diary" }, onExit = { activity?.finish() })
                }
            }
        }
    }
}

@Composable private fun MenuScreen(onBureau: () -> Unit, onPlay: () -> Unit, onSettings: () -> Unit, onStats: () -> Unit, onDiary: () -> Unit, onExit: () -> Unit) {
    val pulse by rememberInfiniteTransition(label = "logo").animateFloat(initialValue = 0.96f, targetValue = 1.04f, animationSpec = androidx.compose.animation.core.infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse), label = "pulse")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Canvas(Modifier.size(88.dp).scale(pulse)) {
            val step = size.width / 13f
            for (y in -6..6) for (x in -6..6) {
                val r = x*x + y*y
                if (r <= 40) {
                    val bolt = when (y) {
                        in -4..-1 -> x in (-y/2-1)..(-y/2)
                        0 -> x in -2..2
                        in 1..4 -> x in (-y/2)..(-y/2+1)
                        else -> false
                    }
                    drawCircle(if (bolt) amber else mint.copy(alpha = if (r >= 30) .68f else .13f), step*.39f, center + Offset(x*step,y*step))
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        DotText("БЕССМЫСЛЕННАЯ", Modifier.widthIn(max = 410.dp))
        Spacer(Modifier.height(10.dp))
        DotText("ИГРА", Modifier.height(42.dp), mint)
        Text("Никакой цели. Никаких причин остановиться.", color = muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp, bottom = 32.dp))
        Column(Modifier.widthIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MenuButton("Играть", onPlay, true)
            MenuButton("Бюро ничего", onBureau)
            MenuButton("Статистика", onStats)
            MenuButton("Дневник", onDiary)
            MenuButton("Настройки", onSettings)
            TextButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) { DotText("Выход", Modifier.height(14.dp), muted) }
        }
        Text("v${BuildConfig.VERSION_NAME}  •  сделано без особой причины", color = muted, fontSize = 12.sp)
    }
}

val mint = Color(0xFF64F5CB)
val amber = Color(0xFFFFB85B)

@Composable private fun MenuButton(text: String, action: () -> Unit, primary: Boolean = false) {
    val tint = if (primary) background else mint
    Surface(onClick = action, modifier = Modifier.fillMaxWidth().height(if (primary) 64.dp else 54.dp),
        shape = RoundedCornerShape(16.dp), color = if (primary) mint else surface,
        border = BorderStroke(1.dp, mint.copy(alpha = .16f))) {
        Box(Modifier.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.align(Alignment.CenterStart).size(16.dp)) {
                val d = size.width / 5
                for (y in 0..4) for (x in 0..4) {
                    if (if (primary) x <= 4 - 2*abs(y-2) else x%2 == 0 && y%2 == 0)
                        drawCircle(tint, d*.4f, Offset((x+.5f)*d,(y+.5f)*d))
                }
            }
            DotText(text, Modifier.fillMaxWidth(.8f).height(if (primary) 22.dp else 17.dp), if (primary) background else ink)
        }
    }
}

@Composable fun Dial(score: Int, tint: Color, label: String, accent: Color, combo: Int, pulse: () -> Float) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2
            drawRect(Brush.radialGradient(listOf(tint.copy(alpha=.21f), surface), radius=r))
            val wave = pulse()
            val stage = phaseIndex(score)
            repeat(100) { i ->
                val angle = 2 * PI * i / 100
                val unit = Offset(sin(angle).toFloat(), -cos(angle).toFloat())
                val scatter = ((i * 37 + score % 100) % 29) / 29f
                val distance = .80f + wave * (scatter - .64f) * .42f + .045f * sin(angle * (stage+2)).toFloat()
                drawCircle(tint.copy(alpha=.68f), r*(.012f + .009f*wave), center + unit*(r*distance))
                if (i % 4 == 0) {
                    val lit = i/4 < score % 25
                    val pos = center + unit*(r*.935f)
                    if (lit) drawCircle(accent.copy(alpha=.17f), r*.058f, pos)
                    drawCircle(if (lit) accent else Color(0xFF385057), r*.031f, pos)
                }
            }
            // Two LED eyes: sleepy, startled, then furious.
            for (side in listOf(-1, 1)) {
                for (x in -2..2) for (y in -1..1) {
                    if (combo < 3 && y != 0) continue
                    val slant = if (combo >= 6) -x * side * .65f else 0f
                    val pos = center + Offset((side*.2f + x*.034f)*r, (-.48f + (y+slant)*.034f)*r)
                    drawCircle(tint, r*.015f, pos)
                }
            }
        }
        val words = label.split(' ')
        val lines = if (label.length <= 8) label else (1 until words.size)
            .map { words.take(it).joinToString(" ") + "\n" + words.drop(it).joinToString(" ") }
            .minByOrNull { it.lines().maxOf { part -> part.length } } ?: label
        DotText(lines, Modifier.offset(y = 9.dp).fillMaxWidth(.66f).heightIn(max = 58.dp), tint)
    }
}

@Composable private fun SettingsScreen(prefs: SharedPreferences, sound: Boolean, vibration: Boolean, onSound: (Boolean) -> Unit, onVibration: (Boolean) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var bestScore by remember { mutableLongStateOf(prefs.ledger().total) }
    var fx by remember { mutableFloatStateOf(prefs.getFloat("effects",1f)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
        DotText("НАСТРОЙКИ", Modifier.heightIn(max = 28.dp), mint)
        Spacer(Modifier.height(22.dp))
        SettingToggle("Звук клика", "Аркадный звук при нажатии", sound, onSound)
        Spacer(Modifier.height(12.dp))
        SettingToggle("Вибрация", "Тактильный отклик при нажатии", vibration, onVibration)
        Spacer(Modifier.height(22.dp))
        Text("Интенсивность эффектов: ${(fx*100).roundToInt()}%", color=ink)
        Slider(value=fx,onValueChange={ fx=it },steps=3,onValueChangeFinished={ prefs.edit().putFloat("effects",fx).apply() })
        SillyOptions(prefs)
        BackupPanel(prefs) {
            bestScore = prefs.ledger().total
            fx = prefs.getFloat("effects",1f)
            onSound(prefs.getBoolean("sound_enabled",true))
            onVibration(prefs.getBoolean("vibration_enabled",true))
        }
        Surface(shape = RoundedCornerShape(18.dp), color = surface) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text("Всего очков", color = muted, fontSize = 14.sp)
                DotText("$bestScore", Modifier.padding(vertical = 8.dp).heightIn(max = 32.dp), amber)
                Text("единиц бессмысленности. Хотя он бессмысленный, как и всё здесь.", color = muted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = {
                val shareText = "Я набрал $bestScore очков в Бессмысленной Игре! Никакой цели, никаких причин остановиться. 🎮⚡"
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(intent, "Поделиться результатом"))
            }) { Text("📤 Поделиться") }
            TextButton(onClick = {
                val played = prefs.getLong("time_played_ms", 0).coerceAtLeast(0L)
                val statsText = "📊 Моя статистика в Бессмысленной Игре:\n• Всего кликов: ${prefs.getInt("total_clicks", 0)}\n• Всего очков: $bestScore\n• Время в игре: ${played / 60000} мин ${played / 1000 % 60} сек"
                clipboardManager.setText(AnnotatedString(statsText))
            }) { Text("📋 Копировать") }
        }
        Spacer(Modifier.height(22.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(54.dp)) { DotText("Назад", Modifier.height(16.dp), mint) }
    }
}

@Composable private fun SettingToggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = surface) { Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(title, color = ink, fontWeight = FontWeight.Bold); Text(subtitle, color = muted, fontSize = 13.sp) }; Switch(checked = checked, onCheckedChange = onChange) } }
}

@Composable private fun StatsScreen(prefs: SharedPreferences, onBack: () -> Unit) {
    val totalClicks = prefs.getInt("total_clicks", 0)
    val timePlayed = prefs.getLong("time_played_ms", 0).coerceAtLeast(0L)
    val cards = remember { readDiary(prefs).map { it.phrase }.toSet() }
    val clicksPerMinute = if (timePlayed > 0) (totalClicks * 60000f / timePlayed).roundToInt() else 0
    val bestScore = prefs.getInt("best_score", 0)
    val book = remember { prefs.ledger() }
    val thresholdReached = thresholdMessages.keys.count { it <= bestScore }
    val eggsFound = (prefs.getStringSet("eggs_found", emptySet())?.size ?: 0) +
        (if (prefs.getBoolean("easter_egg_found", false)) 1 else 0)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
        DotText("СТАТИСТИКА", Modifier.heightIn(max = 28.dp), mint)
        Spacer(Modifier.height(22.dp))
        StatCard("Всего кликов", "$totalClicks", "нажатия без учёта множителей")
        Spacer(Modifier.height(12.dp))
        StatCard("Время в игре", duration(timePlayed), "Сегодня: ${duration(todayTime(prefs))}")
        Spacer(Modifier.height(12.dp))
        StatCard("Лучшая серия", "${prefs.getInt("chain",0)}", "Пик: ${prefs.getInt("peak",0)} нажатий за секунду")
        Spacer(Modifier.height(12.dp))
        StatCard("Игровые сессии", "${prefs.getInt("sessions",0)}", "Серии, пик и сессии считаются с 2.0")
        Spacer(Modifier.height(12.dp))
        StatCard("Коллекция", "${catalog.count { it.first in cards }}/${catalog.size}", "Без специальных записей")
        Spacer(Modifier.height(12.dp))
        StatCard("Кликов в минуту", "$clicksPerMinute", "в среднем за всё время игры")
        Spacer(Modifier.height(12.dp))
        StatCard("Всего очков", "${book.total}", "За этот цикл: ${book.score} • Лучший цикл: $bestScore")
        Spacer(Modifier.height(12.dp))
        StatCard("Пройдено порогов", "$thresholdReached/${thresholdMessages.size}", "Следующий: ${thresholdMessages.keys.filter { it > bestScore }.minOrNull()?.toString() ?: "все пройдены"}")
        Spacer(Modifier.height(12.dp))
        StatCard("Найдено пасхалок", "$eggsFound/${scoreEggs.size + 3}", "включая серию быстрых нажатий")
        Spacer(Modifier.height(22.dp))
        DotText("Бесполезные факты",Modifier.heightIn(max=19.dp),amber)
        Spacer(Modifier.height(12.dp))
        StatCard("Путь пальца, км", "%.6f".format(absurdDistance(totalClicks)), "Оценка: 2 мм на нажатие, не измерение")
        Spacer(Modifier.height(12.dp))
        StatCard("Можно было передумать", "$totalClicks", "По одному шансу перед каждым нажатием")
        Spacer(Modifier.height(12.dp))
        StatCard("Секунд в обмен на ничего", "${timePlayed/1000}", "Получено единиц ничего: ${book.nothing}")
        Spacer(Modifier.height(12.dp))
        StatCard("Смысла найдено", "0 из 100", "0% • Погрешность тоже нулевая")
        Spacer(Modifier.height(18.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(54.dp)) { DotText("Назад", Modifier.height(16.dp), mint) }
    }
}

@Composable private fun StatCard(title: String, value: String, subtitle: String) {
    Surface(shape = RoundedCornerShape(18.dp), color = surface) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Text(title, color = muted, fontSize = 14.sp)
            DotText(value, Modifier.padding(vertical = 8.dp).heightIn(max = 28.dp), mint)
            Text(subtitle, color = muted, fontSize = 12.sp)
        }
    }
}
