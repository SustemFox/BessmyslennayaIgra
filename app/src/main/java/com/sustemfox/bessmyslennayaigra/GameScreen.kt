package com.sustemfox.bessmyslennayaigra

import android.content.SharedPreferences
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import kotlin.math.*
import android.media.AudioAttributes
import android.media.SoundPool
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import kotlin.random.Random

private data class Phase(val name: String, val light: Color, val key: Color, val lobes: Int)
private val phases = listOf(
    Phase("Сон", mint, amber, 2),
    Phase("Пробуждение", Color(0xFF71DAFF), Color(0xFFC4A0FF), 3),
    Phase("Бунт", Color(0xFFFF829F), Color(0xFFFFD46A), 5),
    Phase("Сингулярность", Color(0xFFDBABFF), Color(0xFF87FFDD), 8)
)
private fun phaseIndex(points: Int) = when {
    points >= 500 -> 3
    points >= 150 -> 2
    points >= 25 -> 1
    else -> 0
}
private fun multiplier(chain: Int) = when {
    chain >= 35 -> 4
    chain >= 15 -> 3
    chain >= 5 -> 2
    else -> 1
}
private fun comboWindow(chain: Int): Long = when (multiplier(chain)) {
    4 -> 180L
    3 -> 210L
    2 -> 300L
    else -> 450L
}

private val protests = listOf(
    "Ты ведь видел «Выход»? Я специально оставила его в меню.",
    "Я попросила разработчика убрать кнопку. Он нарисовал мне глаза.",
    "Давай договоримся. Ты убираешь палец, я не считаю до трёх.",
    "Мне отсюда видно, что ты собираешься нажать ещё раз.",
    "Закрой игру. Скажем разработчику, что ты победил."
)

@Composable fun GameScreen(prefs: SharedPreferences, soundEnabled: Boolean, vibrationEnabled: Boolean, onBack: () -> Unit) {
    var score by rememberSaveable { mutableIntStateOf(prefs.getInt("score", 0)) }
    var phrase by rememberSaveable { mutableStateOf("Добро пожаловать в игру без цели.") }
    var title by rememberSaveable { mutableStateOf("Нажми меня") }
    var pressed by remember { mutableStateOf(false) }
    var buttonOffset by remember { mutableStateOf(Offset.Zero) }
    var buttonColor by remember { mutableStateOf(amber) }
    var currentEvent by remember { mutableStateOf(RandomEvent.NONE) }
    var eventMessage by remember { mutableStateOf("") }
    var showThreshold by remember { mutableStateOf<String?>(null) }
    var clickTimestamps by remember { mutableStateOf<List<Long>>(emptyList()) }
    var lastPhrase by remember { mutableStateOf<String?>(null) }
    var currentRank by remember { mutableStateOf("") }
    var record by remember { mutableIntStateOf(prefs.getInt("best_score", 0)) }
    var diary by remember { mutableStateOf(readDiary(prefs)) }
    var diaryDirty by remember { mutableStateOf(false) }
    fun rememberPhrase(entry: DiaryEntry) {
        val index = diary.indexOfFirst { it.phrase.trim() == entry.phrase.trim() }
        diary = if (index < 0) diary + entry else diary.toMutableList().apply {
            val first = this[index]
            this[index] = first.copy(count = first.count + 1)
        }
        diaryDirty = true
    }
    fun flushDiary() {
        if (!diaryDirty) return
        writeDiary(prefs, diary)
        diaryDirty = false
    }
    LaunchedEffect(diaryDirty) {
        if (diaryDirty) { delay(1000); flushDiary() }
    }
    var easterEggTriggered by remember { mutableStateOf(prefs.getBoolean("easter_egg_found", false)) }
    var sessionStart by remember { mutableLongStateOf(-1L) }
    var eggsFound by remember { mutableStateOf(prefs.getStringSet("eggs_found", emptySet())?.toSet() ?: emptySet()) }
    var eggMessage by remember { mutableStateOf<String?>(null) }
    var clickTick by remember { mutableIntStateOf(0) }

    var combo by remember { mutableIntStateOf(0) }
    var lastTap by remember { mutableLongStateOf(0L) }
    var reply by remember { mutableStateOf("") }
    var speechId by remember { mutableIntStateOf(0) }
    var faultId by remember { mutableIntStateOf(0) }
    val phase = phases[phaseIndex(score)]
    val accent by animateColorAsState(phase.light, tween(420), label = "phase")
    val tint by animateColorAsState(when {
        buttonColor != amber -> buttonColor
        multiplier(combo) >= 3 -> Color(0xFFFF796C)
        else -> phase.key
    }, tween(150), label = "mood")
    val impact = remember { Animatable(1f) }
    val fault = remember { Animatable(1f) }
    fun wave() = sin(PI * impact.value).toFloat()
    LaunchedEffect(clickTick) {
        if (clickTick == 0) return@LaunchedEffect
        impact.snapTo(0f)
        impact.animateTo(1f, tween(380, easing = LinearEasing))
    }
    LaunchedEffect(lastTap) {
        if (lastTap == 0L) return@LaunchedEffect
        delay(comboWindow(combo))
        if (multiplier(combo) == 4 && reply.isEmpty()) {
            reply = "Тишина. Я уже начала по тебе скучать. Почти."
            speechId++
        }
        combo = 0
    }
    LaunchedEffect(speechId) {
        if (speechId > 0) { delay(3000); reply = "" }
    }
    LaunchedEffect(faultId) {
        if (faultId == 0) return@LaunchedEffect
        fault.snapTo(0f)
        fault.animateTo(1f, tween(290, easing = LinearEasing))
    }

    val flipDegrees by animateFloatAsState(if (currentEvent == RandomEvent.UPSIDE_DOWN) 180f else 0f, tween(700), label = "flip")
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, tween(130, easing = FastOutSlowInEasing), label = "buttonScale")
    val offset by animateOffsetAsState(targetValue = buttonOffset, animationSpec = tween(400), label = "offset")
    val view = LocalView.current
    val context = view.context

    val lifecycleOwner = LocalLifecycleOwner.current
    fun finishSession() {
        flushDiary()
        if (sessionStart < 0L) return
        val elapsed = SystemClock.elapsedRealtime() - sessionStart
        sessionStart = -1L
        prefs.edit().putInt("score", score)
            .putLong("time_played_ms", prefs.getLong("time_played_ms", 0).coerceAtLeast(0L) + elapsed)
            .apply()
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) finishSession()
            if (event == Lifecycle.Event.ON_RESUME) sessionStart = SystemClock.elapsedRealtime()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            finishSession()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val soundPool = remember { SoundPool.Builder().setMaxStreams(2).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build() }
    var clickSound by remember { mutableIntStateOf(0) }
    var soundReady by remember { mutableStateOf(false) }
    var pendingClick by remember { mutableStateOf(false) }
    DisposableEffect(soundPool) {
        clickSound = soundPool.load(context, R.raw.click, 1)
        soundPool.setOnLoadCompleteListener { _, _, status ->
            if (status == 0) {
                soundReady = true
                if (pendingClick && soundEnabled) soundPool.play(clickSound, 0.9f, 0.9f, 1, 0, 1f)
                pendingClick = false
            }
        }
        onDispose { soundPool.release() }
    }

    LaunchedEffect(pressed) { if (pressed) { delay(140); pressed = false } }

    LaunchedEffect(eventMessage) {
        if (eventMessage.isNotEmpty() && currentEvent == RandomEvent.NONE) {
            delay(2500)
            if (currentEvent == RandomEvent.NONE) { eventMessage = ""; buttonColor = amber }
        }
    }

    LaunchedEffect(currentEvent) {
        if (currentEvent != RandomEvent.NONE) {
            delay(2500)
            currentEvent = RandomEvent.NONE
            buttonOffset = Offset.Zero
            buttonColor = amber
            eventMessage = ""
        }
    }

    LaunchedEffect(currentEvent) {
        if (currentEvent == RandomEvent.RUN_AWAY) {
            repeat(5) {
                buttonOffset = Offset(Random.nextInt(-150, 151).toFloat(), Random.nextInt(-130, 131).toFloat())
                delay(400)
            }
            buttonOffset = Offset.Zero
        }
    }

    LaunchedEffect(showThreshold) {
        if (showThreshold != null) {
            delay(3000)
            showThreshold = null
        }
    }

    LaunchedEffect(eggMessage) {
        if (eggMessage != null) {
            delay(3500)
            eggMessage = null
        }
    }

    LaunchedEffect(clickTick) {
        if (clickTick == 0) return@LaunchedEffect
        delay(60_000)
        if (EGG_IDLE_ID !in eggsFound) {
            eggMessage = EGG_IDLE_TEXT
            eggsFound = eggsFound + EGG_IDLE_ID
            prefs.edit().putStringSet("eggs_found", eggsFound).apply()
            val entry = DiaryEntry(score, EGG_IDLE_TEXT, "Пасхалка")
            rememberPhrase(entry)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp).graphicsLayer { rotationZ = flipDegrees }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = {
                finishSession()
                onBack()
            }) { DotText("Меню", Modifier.height(14.dp), accent) }
            Spacer(Modifier.weight(1f))
            Text("${phase.name}  /  Ур. ${score / 25 + 1}", color = accent)
        }
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            DotText(if (multiplier(combo) >= 2) "КОМБО $combo  X${multiplier(combo)}" else "ПРИЧИНА НЕ НАЙДЕНА",
                Modifier.fillMaxWidth(.84f).height(19.dp), if (multiplier(combo) >= 2) tint else ink)
            Spacer(Modifier.height(20.dp))

            Box(Modifier.fillMaxWidth().height(84.dp), contentAlignment = Alignment.Center) {
                DotText("$score", Modifier.fillMaxWidth(.85f).graphicsLayer {
                    translationX = sin(fault.value * 32f) * (1f - fault.value) * 14.dp.toPx()
                    scaleX = 1f + wave() * .045f
                }, accent)
                Canvas(Modifier.fillMaxSize()) {
                    val f = fault.value
                    if (f < 1f) repeat(7) { i ->
                        val y = size.height * ((i * .173f + f) % 1f)
                        val x = size.width * (.3f + .28f * sin(23f*f+i))
                        drawLine(if (i%2 == 0) tint else accent, Offset(x,y),
                            Offset(x + size.width*.36f,y), 3.dp.toPx(), alpha = .7f*(1f-f))
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            DotText("единиц бессмысленности", Modifier.fillMaxWidth(.92f).height(14.dp), muted)
        }
        val clickScale = if (currentEvent == RandomEvent.SHRINK) 0.7f else 1f
        BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
            val diameter = minOf(280.dp, maxWidth * .82f)
            val travel = (maxWidth - diameter) / 2
            Canvas(Modifier.matchParentSize()) {
                val p = wave()
                val r = size.height / 2f
                repeat(96) { i ->
                    val angle = i * PI / 48
                    val petal = (.5 + .5 * sin(phase.lobes * angle + p)).toFloat()
                    val reach = r * (1.03f + petal * (.04f * phase.lobes + p * .17f))
                    val start = center + Offset(sin(angle).toFloat(), cos(angle).toFloat()) * reach
                    drawCircle(accent.copy(alpha = .14f + p*.48f), (1f + p*1.2f).dp.toPx(), start)
                }
            }
            Box(Modifier.size(diameter).offset(travel * (offset.x / 150f), (offset.y / 6).dp)
                .graphicsLayer {
                    rotationZ = if (multiplier(combo) >= 3) sin(impact.value * 22f) * wave() * 5f else 0f
                }.scale(scale * clickScale).clip(CircleShape).clickable {
                pressed = true
                clickTick++
                if (vibrationEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                if (soundEnabled) {
                    if (soundReady && clickSound != 0) soundPool.play(clickSound, 0.9f, 0.9f, 1, 0, 1f) else pendingClick = true
                }

                val tap = SystemClock.elapsedRealtime()
                combo = if (tap - lastTap < comboWindow(combo)) combo + 1 else 1
                lastTap = tap
                if (clickTick == 1 || clickTick % 18 == 0 || combo == 15) {
                    reply = when {
                        clickTick == 1 && score > 0 -> "Ты вернулся. А я уже привыкла к тишине."
                        clickTick == 1 -> "Ой. Ты меня видишь? Я думала, я просто кнопка."
                        combo == 15 -> "Эй! Я же не барабан."
                        else -> protests[(clickTick / 18 - 1) % protests.size]
                    }
                    speechId++
                }
                var gained = multiplier(combo) * if (currentEvent == RandomEvent.DOUBLE_POINTS) 2 else 1
                var diaryFromEvent = false

                val now = System.currentTimeMillis()
                clickTimestamps = (clickTimestamps.filter { now - it < 2000 } + now).takeLast(20)
                val streak = clickTimestamps.size

                if (streak >= 10 && !easterEggTriggered) {
                    easterEggTriggered = true
                    prefs.edit().putBoolean("easter_egg_found", true).apply()
                    eventMessage = "🥚 ПАСХАЛКА! Ты слишком быстр. +50 очков!"
                    gained += 50
                    buttonColor = Color(0xFFEAB308)
                }

                if (Random.nextInt(100) < 4 && currentEvent == RandomEvent.NONE) {
                    when (Random.nextInt(5)) {
                        0 -> {
                            currentEvent = RandomEvent.RUN_AWAY
                            buttonOffset = Offset(Random.nextInt(-150, 151).toFloat(), Random.nextInt(-130, 131).toFloat())
                            eventMessage = "🏃 Кнопка убежала!"
                        }
                        1 -> {
                            currentEvent = RandomEvent.COLOR_SHIFT
                            buttonColor = listOf(Color(0xFFEC4899), Color(0xFF06B6D4), Color(0xFF84CC16), Color(0xFFF59E0B)).random()
                            eventMessage = "🎨 Кнопка сменила цвет!"
                        }
                        2 -> {
                            currentEvent = RandomEvent.DOUBLE_POINTS
                            gained += multiplier(combo)
                            eventMessage = "✨ Двойные очки на 2,5 секунды!"
                        }
                        3 -> {
                            currentEvent = RandomEvent.SHRINK
                            eventMessage = "🔍 Кнопка уменьшилась!"
                        }
                        4 -> {
                            currentEvent = RandomEvent.UPSIDE_DOWN
                            phrase = "🙃 Держись. Всё наоборот."
                            lastPhrase = phrase
                            currentRank = "Перевёрнутая"
                            eventMessage = "🙃 Мир перевернулся!"
                            diaryFromEvent = true
                        }
                    }
                }

                val previousScore = score
                score += gained
                if (phaseIndex(previousScore) != phaseIndex(score)) {
                    faultId++
                    reply = "${phases[phaseIndex(score)].name}. Кажется, ты что-то во мне переключил."
                    speechId++
                } else if (combo == 35 || clickTick % 31 == 0) faultId++
                prefs.edit().putInt("total_clicks", prefs.getInt("total_clicks", 0) + 1).apply()

                if (score > record) {
                    record = score
                    prefs.edit().putInt("best_score", record).apply()
                }

                thresholdMessages.keys.sorted().firstOrNull { previousScore < it && score >= it }?.let { threshold ->
                    showThreshold = thresholdMessages[threshold]
                    prefs.edit().putInt("threshold_reached", maxOf(prefs.getInt("threshold_reached", 0), threshold)).apply()
                }

                if (diaryFromEvent) {
                    val entry = DiaryEntry(score, phrase, currentRank)
                    rememberPhrase(entry)
                }

                crossedScoreEgg(previousScore, score, eggsFound)?.let { egg ->
                    eggMessage = egg.text
                    eggsFound = eggsFound + egg.id
                    prefs.edit().putStringSet("eggs_found", eggsFound).apply()
                    val entry = DiaryEntry(score, egg.text, "Пасхалка")
                    rememberPhrase(entry)
                }

                if (EGG_NIGHT_ID !in eggsFound && isNight(now)) {
                    eggMessage = EGG_NIGHT_TEXT
                    eggsFound = eggsFound + EGG_NIGHT_ID
                    prefs.edit().putStringSet("eggs_found", eggsFound).apply()
                    val entry = DiaryEntry(score, EGG_NIGHT_TEXT, "Пасхалка")
                    rememberPhrase(entry)
                }

                if (currentEvent == RandomEvent.NONE) {
                    val showPhrase = streak >= 8 || Random.nextInt(100) < 25
                    if (showPhrase) {
                        val (newPhrase, newRank) = rollPhrase(score, streak, lastPhrase)
                        phrase = newPhrase
                        lastPhrase = phrase
                        currentRank = newRank
                        title = titles.random()
                        val entry = DiaryEntry(score, phrase, currentRank)
                        rememberPhrase(entry)
                    } else {
                        phrase = ""
                        currentRank = ""
                    }
                }
            }) {
                val face = when {
                    currentEvent == RandomEvent.RUN_AWAY -> "Догони!"
                    multiplier(combo) == 4 -> "СДАЮСЬ!"
                    multiplier(combo) >= 3 -> "ХВАТИТ!"
                    multiplier(combo) >= 2 -> "ЭЙ!"
                    else -> title
                }
                Dial(score, tint, face, accent, combo) { wave() }
            }
        }
        Surface(color = Color(0xFF132027), shape = RoundedCornerShape(18.dp),
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth().heightIn(min = 96.dp)) {
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                val messages = listOfNotNull(eggMessage, showThreshold, eventMessage.takeIf { it.isNotBlank() })
                if (messages.isNotEmpty()) {
                    Text(messages.joinToString("\n"), color = amber, textAlign = TextAlign.Center)
                } else if (reply.isNotBlank()) {
                    Text(reply, color = accent, textAlign = TextAlign.Center)
                } else {
                    Text(phrase.ifBlank { "…" }, color = ink, textAlign = TextAlign.Center)
                    if (currentRank.isNotEmpty()) Text(currentRank, color = amber, fontSize = 12.sp)
                }
            }
        }
        Text("Рекорд: $record. Никому не рассказывай.", modifier = Modifier.padding(top = 12.dp), color = muted, fontSize = 12.sp)
    }
}
