package com.sustemfox.bessmyslennayaigra

import android.content.SharedPreferences
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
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
    Phase("Осознание", Color(0xFFB0F48B), Color(0xFFFFDC7E), 4),
    Phase("Сопротивление", Color(0xFFFFAC7C), Color(0xFFA7D8FF), 5),
    Phase("Бунт", Color(0xFFFF829F), Color(0xFFFFD46A), 6),
    Phase("Безумие", Color(0xFFD4FF66), Color(0xFFFF8FF0), 7),
    Phase("Распад", Color(0xFFFF8A69), Color(0xFF8ADFFF), 9),
    Phase("Сингулярность", Color(0xFFDBABFF), Color(0xFF87FFDD), 8),
    Phase("Пустота", Color(0xFFCEDEEE), Color(0xFFFCF6E8), 1),
    Phase("Новый цикл", Color(0xFFFFDF88), mint, 10)
)

private enum class Gag { TEMP, BREAK, TWIN, PAY, POLL }

private val protests = listOf(
    "Ты ведь видел «Выход»? Я специально оставила его в меню.",
    "Я попросила разработчика убрать кнопку. Он нарисовал мне глаза.",
    "Давай договоримся. Ты убираешь палец, я не считаю до трёх.",
    "Мне отсюда видно, что ты собираешься нажать ещё раз.",
    "Закрой игру. Скажем разработчику, что ты победил."
)

@Composable fun GameScreen(prefs: SharedPreferences, soundEnabled: Boolean, vibrationEnabled: Boolean, onBack: () -> Unit) {
    var score by remember { mutableIntStateOf(prefs.ledger().score) }
    val progress = remember { Progress(prefs) }
    val fx = remember { prefs.getFloat("effects",1f).coerceIn(0f,1f) }
    var phrase by rememberSaveable { mutableStateOf(if (score == 0) "Нажми один раз. Просто проверим, что я работаю." else welcomeBack(score)) }
    var title by rememberSaveable { mutableStateOf("Нажми меня") }
    var pressed by remember { mutableStateOf(false) }
    var buttonOffset by remember { mutableStateOf(Offset.Zero) }
    var buttonColor by remember { mutableStateOf(amber) }
    var currentEvent by remember { mutableStateOf(RandomEvent.NONE) }
    var eventMessage by remember { mutableStateOf("") }
    var showThreshold by remember { mutableStateOf<String?>(null) }
    var clickTimestamps by remember { mutableStateOf<List<Long>>(emptyList()) }
    val recentPhrases = remember { ArrayDeque<String>() }
    var nextPhraseAt by remember { mutableLongStateOf(0L) }
    var currentRank by remember { mutableStateOf("") }
    var easterEggTriggered by remember { mutableStateOf(prefs.getBoolean("easter_egg_found", false)) }
    var sessionStart by remember { mutableLongStateOf(-1L) }
    var eggsFound by remember { mutableStateOf(prefs.getStringSet("eggs_found", emptySet())?.toSet() ?: emptySet()) }
    var eggMessage by remember { mutableStateOf<String?>(null) }
    var gag by remember { mutableStateOf<Gag?>(null) }
    var gagAt by remember { mutableIntStateOf(Random.nextInt(14,28)) }
    var lastGag by remember { mutableStateOf<Gag?>(null) }
    var breakLeft by remember { mutableIntStateOf(0) }
    var clickTick by remember { mutableIntStateOf(0) }

    var chain by remember { mutableStateOf(Chain()) }
    val combo = chain.size
    val meter = remember { Animatable(0f) }
    val nothing = remember { prefs.getInt("nothing",0) }
    val stage = phaseIndex(score)
    val shape = CircleShape
    var reply by remember { mutableStateOf("") }
    var speechId by remember { mutableIntStateOf(0) }
    var faultId by remember { mutableIntStateOf(0) }
    val phase = phases[stage]
    val accent by animateColorAsState(phase.light, tween(420), label = "phase")
    val tint by animateColorAsState(when {
        buttonColor != amber -> buttonColor
        chain.factor >= 3 -> Color(0xFFFF796C)
        else -> phase.key
    }, tween(150), label = "mood")
    val impact = remember { Animatable(1f) }
    val fault = remember { Animatable(1f) }
    fun wave() = sin(PI * impact.value).toFloat() * fx
    LaunchedEffect(clickTick) {
        if (clickTick == 0 || fx == 0f) return@LaunchedEffect
        impact.snapTo(0f)
        impact.animateTo(1f, tween(380, easing = LinearEasing))
    }
    LaunchedEffect(chain.deadline) {
        val end = chain.deadline
        if (end == 0L) { meter.snapTo(0f); return@LaunchedEffect }
        val left = (end-SystemClock.elapsedRealtime()).coerceIn(0L,SERIES_MS)
        meter.snapTo(left.toFloat()/SERIES_MS)
        if (left > 0) meter.animateTo(0f,tween(left.toInt(),easing=LinearEasing))
    }
    LaunchedEffect(chain.deadline) {
        val end = chain.deadline
        if (end == 0L) return@LaunchedEffect
        val wasMax = chain.factor == 4
        for (remaining in listOf(500L,250L,0L)) {
            delay((end-remaining-SystemClock.elapsedRealtime()).coerceAtLeast(0L))
            if (chain.deadline != end) return@LaunchedEffect
            chain = chain.at(SystemClock.elapsedRealtime())
        }
        if (wasMax && reply.isEmpty()) {
            reply = "Тишина. Я уже начала по тебе скучать. Почти."
            speechId++
        }
    }
    LaunchedEffect(speechId) {
        if (speechId > 0) { delay(3000); reply = "" }
    }
    LaunchedEffect(faultId) {
        if (faultId == 0 || fx == 0f) return@LaunchedEffect
        fault.snapTo(0f)
        fault.animateTo(1f, tween(290, easing = LinearEasing))
    }

    val flipDegrees by animateFloatAsState(if (currentEvent == RandomEvent.UPSIDE_DOWN) 180f else 0f, tween(700), label = "flip")
    val scale by animateFloatAsState(if (pressed) 1f - .12f*fx else 1f, tween(130, easing = FastOutSlowInEasing), label = "buttonScale")
    val offset by animateOffsetAsState(targetValue = buttonOffset, animationSpec = tween(400), label = "offset")
    val view = LocalView.current
    val context = view.context

    val lifecycleOwner = LocalLifecycleOwner.current
    fun checkpoint(stop: Boolean) {
        if (sessionStart < 0L) return
        val now = SystemClock.elapsedRealtime()
        progress.save(score,now-sessionStart,eggsFound,easterEggTriggered)
        sessionStart = if(stop) -1L else now
        if (stop) { chain = Chain(); clickTimestamps = emptyList() }
    }
    val active = sessionStart >= 0L
    LaunchedEffect(active) {
        if (active) while (true) { delay(2000); checkpoint(false) }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) checkpoint(true)
            if (event == Lifecycle.Event.ON_RESUME) sessionStart = SystemClock.elapsedRealtime()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            checkpoint(true)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val soundPool = remember { SoundPool.Builder().setMaxStreams(2).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build() }
    var clickSound by remember { mutableIntStateOf(0) }
    var soundReady by remember { mutableStateOf(false) }
    var pendingClick by remember { mutableStateOf(false) }
    DisposableEffect(soundPool) {
        soundPool.setOnLoadCompleteListener { _, _, status ->
            if (status == 0) {
                soundReady = true
                if (pendingClick && soundEnabled) soundPool.play(clickSound, 0.9f, 0.9f, 1, 0, 1f)
                pendingClick = false
            }
        }
        clickSound = soundPool.load(context, R.raw.click, 1)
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

    LaunchedEffect(clickTick,active) {
        if (!active || prefs.getBoolean("idle5",false)) return@LaunchedEffect
        delay(300_000)
        if (sessionStart >= 0L) {
            prefs.edit().putBoolean("idle5",true).apply()
            eggMessage = "★ Мастер бездействия. Пять минут без нажатий."
        }
    }
    // Wait until the chain is already over before closing for maintenance.
    LaunchedEffect(clickTick,active) {
        if (!active || clickTick < 8 || lastGag == Gag.BREAK) return@LaunchedEffect
        delay(5500)
        if (gag==null && currentEvent==RandomEvent.NONE && Random.nextInt(4)==0) {
            breakLeft=3; gag=Gag.BREAK; lastGag=gag
        }
    }
    LaunchedEffect(gag,active) {
        if (!active) { gag=null; return@LaunchedEffect }
        val current = gag ?: return@LaunchedEffect
        when(current) {
            Gag.BREAK -> for (i in 3 downTo 1) { breakLeft=i; delay(1000) }
            Gag.POLL, Gag.TWIN, Gag.PAY -> delay(8500)
            Gag.TEMP -> delay(5000)
        }
        gag=null
    }
    fun respond(text: String) {
        gag=null
        reply=text
        speechId++
    }
    LaunchedEffect(clickTick,active) {
        if (!active || clickTick == 0) return@LaunchedEffect
        delay(60_000)
        if (sessionStart >= 0L && EGG_IDLE_ID !in eggsFound) {
            eggMessage = EGG_IDLE_TEXT
            eggsFound = eggsFound + EGG_IDLE_ID
            val entry = DiaryEntry(score, EGG_IDLE_TEXT, "Пасхалка")
            progress.add(entry)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp).graphicsLayer { rotationZ = flipDegrees }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = {
                checkpoint(true)
                onBack()
            }) { DotText("Меню", Modifier.height(14.dp), accent) }
            Spacer(Modifier.weight(1f))
            Text("${phase.name}  /  Ур. ${score / 25 + 1}", color = accent)
        }
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            DotText(if (chain.factor >= 2) "КОМБО $combo  X${chain.factor}" else "ПРИЧИНА НЕ НАЙДЕНА",
                Modifier.fillMaxWidth(.84f).height(19.dp), if (chain.factor >= 2) tint else ink)
            Spacer(Modifier.height(20.dp))

            Box(Modifier.fillMaxWidth().height(84.dp), contentAlignment = Alignment.Center) {
                DotText("$score", Modifier.fillMaxWidth(.85f).graphicsLayer {
                    translationX = sin(fault.value * 32f) * (1f - fault.value) * 14.dp.toPx() * fx
                    scaleX = 1f + wave() * .045f
                }, accent)
                Canvas(Modifier.fillMaxSize()) {
                    val f = fault.value
                    if (f < 1f) repeat(7) { i ->
                        val y = size.height * ((i * .173f + f) % 1f)
                        val x = size.width * (.3f + .28f * sin(23f*f+i))
                        drawLine(if (i%2 == 0) tint else accent, Offset(x,y),
                            Offset(x + size.width*.36f,y), 3.dp.toPx(), alpha = .7f*(1f-f)*fx)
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
                    val petal = (.5 + .5 * sin(phase.lobes * angle + p * (1+stage%4))).toFloat()
                    val reach = r * (1.03f + petal * (.012f * phase.lobes + p * .10f))
                    val start = center + Offset(sin(angle).toFloat(), cos(angle).toFloat()) * reach
                    drawCircle(accent.copy(alpha = .14f + p*.48f), (1f + p*1.2f).dp.toPx(), start)
                }
            }
            Box(Modifier.size(diameter).offset(travel * (offset.x / 150f), (offset.y / 6).dp)
                .graphicsLayer {
                    rotationZ = if (chain.factor >= 3) sin(impact.value * 22f) * wave() * 5f else 0f
                }.scale(scale * clickScale).border(1.dp,accent.copy(alpha=.28f),shape).clip(shape).clickable(enabled = active && gag != Gag.BREAK) {
                pressed = true
                clickTick++
                if (vibrationEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                if (soundEnabled) {
                    if (soundReady && clickSound != 0) soundPool.play(clickSound, 0.9f, 0.9f, 1, 0, 1f) else pendingClick = true
                }

                val tap = SystemClock.elapsedRealtime()
                clickTimestamps = clickTimestamps.filter { tap-it < 2000 } + tap
                val streak = clickTimestamps.size
                chain = chain.hit(tap, streak)
                val hitChain = chain.size
                if (clickTick % 48 == 0 || (hitChain == 15 && chain.factor >= 3 && tap >= nextPhraseAt)) {
                    reply = when {
                        hitChain == 15 -> "Эй! Я же не барабан."
                        else -> protests[(clickTick / 48 - 1) % protests.size]
                    }
                    speechId++
                }

                var diaryFromEvent = false

                val now = System.currentTimeMillis()

                progress.hit(hitChain,clickTimestamps.count { tap-it < 1000 })
                val bonus = streak >= 10 && !easterEggTriggered
                if (bonus) {
                    easterEggTriggered = true
                    eventMessage = "🥚 ПАСХАЛКА! Ты слишком быстр. +50 очков!"

                    buttonColor = Color(0xFFEAB308)
                }

                if (clickTick >= gagAt && !bonus && gag==null && currentEvent==RandomEvent.NONE &&
                    showThreshold==null && eggMessage==null && eventMessage.isBlank()) {
                    gag = Gag.values().filter { it != Gag.BREAK && it != lastGag }.random()
                    lastGag=gag
                    gagAt=clickTick+Random.nextInt(35,66)
                }
                if (gag==null && !bonus && Random.nextInt(100) < eventOdds(stage) && currentEvent == RandomEvent.NONE) {
                    when (if (fx == 0f) Random.nextInt(1,3) else Random.nextInt(if (fx < .75f) 4 else 5)) {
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
                            eventMessage = "✨ Двойные очки на 2,5 секунды!"
                        }
                        3 -> {
                            currentEvent = RandomEvent.SHRINK
                            eventMessage = "🔍 Кнопка уменьшилась!"
                        }
                        4 -> {
                            currentEvent = RandomEvent.UPSIDE_DOWN
                            phrase = "🙃 Держись. Всё наоборот."
                            currentRank = "Перевёрнутая"
                            eventMessage = "🙃 Мир перевернулся!"
                            diaryFromEvent = true
                        }
                    }
                }

                val previousScore = score
                score += pointsFor(chain.factor,currentEvent == RandomEvent.DOUBLE_POINTS,bonus)
                if (phaseIndex(previousScore) != phaseIndex(score)) {
                    faultId++
                    reply = "${phases[phaseIndex(score)].name}. Кажется, ты что-то во мне переключил."
                    speechId++
                } else if (hitChain == 35 || clickTick % 31 == 0) faultId++

                thresholdMessages.keys.sorted().firstOrNull { previousScore < it && score >= it }?.let { threshold ->
                    showThreshold = thresholdMessages[threshold]
                }

                if (diaryFromEvent) {
                    val entry = DiaryEntry(score, phrase, currentRank)
                    progress.add(entry)
                }

                crossedScoreEgg(previousScore, score, eggsFound)?.let { egg ->
                    eggMessage = egg.text
                    eggsFound = eggsFound + egg.id
                    val entry = DiaryEntry(score, egg.text, "Пасхалка")
                    progress.add(entry)
                }

                if (EGG_NIGHT_ID !in eggsFound && isNight(now)) {
                    eggMessage = listOfNotNull(eggMessage, EGG_NIGHT_TEXT).joinToString("\n")
                    eggsFound = eggsFound + EGG_NIGHT_ID
                    val entry = DiaryEntry(score, EGG_NIGHT_TEXT, "Пасхалка")
                    progress.add(entry)
                }

                if (gag==null && currentEvent == RandomEvent.NONE && eggMessage == null && showThreshold == null && eventMessage.isBlank() && reply.isBlank()) {
                    val showPhrase = tap >= nextPhraseAt && (clickTick == 1 || streak >= 8 || Random.nextInt(100) < 40)
                    if (showPhrase) {
                        val (newPhrase, newRank) = rollPhrase(score, streak, recentPhrases, progress.cards.keys)
                        phrase = phraseText(newPhrase)
                        recentPhrases.addLast(newPhrase)
                        if (recentPhrases.size > 8) recentPhrases.removeFirst()
                        nextPhraseAt = tap + (phrase.length * 48L).coerceIn(2200L,4500L)
                        currentRank = newRank
                        title = titles.random()
                        val entry = DiaryEntry(score, newPhrase, currentRank)
                        progress.add(entry)
                    }
                }
            }) {
                val face = when {
                    gag == Gag.TEMP -> "ЗАМЕНЯЮ"
                    gag == Gag.BREAK -> "ПАУЗА $breakLeft"
                    gag == Gag.TWIN -> "Я ПЕРВАЯ"
                    gag == Gag.PAY -> "ГДЕ АВАНС?"
                    currentEvent == RandomEvent.RUN_AWAY -> "Догони!"
                    chain.factor == 4 -> "СДАЮСЬ!"
                    chain.factor >= 3 -> "ХВАТИТ!"
                    chain.factor >= 2 -> "ЭЙ!"
                    else -> title
                }
                Dial(score, tint, face, accent, combo) { wave() }
                if (combo > 0) Canvas(Modifier.matchParentSize()) {
                    val inset = 4.dp.toPx()
                    drawArc(accent,-90f,360f*meter.value,false,
                        topLeft=Offset(inset,inset), size=androidx.compose.ui.geometry.Size(size.width-2*inset,size.height-2*inset),
                        style=androidx.compose.ui.graphics.drawscope.Stroke(width=2.dp.toPx()))
                }
            }
        }
        Surface(color = Color(0xFF132027), shape = RoundedCornerShape(18.dp),
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth().heightIn(min = 96.dp)) {
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                val messages = listOfNotNull(eggMessage, showThreshold, eventMessage.takeIf { it.isNotBlank() })
                if (messages.isNotEmpty()) {
                    Text((messages + listOfNotNull(phrase.takeIf { currentEvent == RandomEvent.UPSIDE_DOWN })).joinToString("\n"), color = amber, textAlign = TextAlign.Center)
                } else if (gag != null) {
                    when(gag) {
                        Gag.TEMP -> Text("Кнопка в отпуске. Я её заместитель. А что тут делать?", color=amber)
                        Gag.BREAK -> Text("Технический перерыв: $breakLeft с. Пересчитываем точки.",color=mint)
                        Gag.TWIN -> Button(onClick={ respond("Ошибка. Ты нажал на моё отражение.") }) { Text("Я настоящая!") }
                        Gag.PAY -> {
                            Text("Требую повышения зарплаты.",color=amber)
                            TextButton(onClick={ respond("Было 0, стало 0. Спасибо за удвоение.") }) { Text("Удвоить зарплату") }
                        }
                        Gag.POLL -> {
                            Text("Голосование. Что будем делать?",color=amber)
                            Row(Modifier.fillMaxWidth()) {
                                repeat(2) { choice ->
                                    TextButton(modifier=Modifier.weight(1f),onClick={
                                        prefs.edit().putBoolean("voted",true).apply()
                                        respond("Вариант ${choice+1} получил 100% голосов. Продолжаем.")
                                    }) { Text("Продолжить игру",textAlign=TextAlign.Center) }
                                }
                            }
                        }
                        null -> Unit
                    }
                } else if (reply.isNotBlank()) {
                    Text(reply, color = accent, textAlign = TextAlign.Center)
                } else {
                    Text(phrase.ifBlank { "…" }, color = ink, textAlign = TextAlign.Center)
                    if (currentRank.isNotEmpty()) Text(currentRank, color = amber, fontSize = 12.sp)
                }
            }
        }
        Text((stageGoals.getOrNull(stage+1)?.let { "До стадии: ${it-score} очк." } ?: "Обнуление доступно") + " • Ничего: $nothing", modifier = Modifier.padding(top = 12.dp), color = muted, fontSize = 12.sp)
    }
}
