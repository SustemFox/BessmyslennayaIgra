package com.sustemfox.bessmyslennayaigra

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.*

private val palette = listOf(muted,mint,Color(0xFF7DD3FC),Color(0xFFC4A0FF),amber,
    Color(0xFFFF85A6),Color(0xFFBEF264),Color(0xFFFF907C))
private fun rankColor(rank: String) = palette.getOrNull(catalogRanks.indexOf(rank)) ?: amber
fun duration(ms: Long) = "${ms/3600000} ч ${ms/60000%60} м ${ms/1000%60} с"
private fun stamp(date: Long) = SimpleDateFormat("dd.MM.yy HH:mm", Locale.getDefault()).format(Date(date))

@Composable fun BackupPanel(prefs: SharedPreferences, restored: () -> Unit) {
    val context = LocalContext.current
    val backup = remember { context.getSharedPreferences("progress_backup",Context.MODE_PRIVATE) }
    var action by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val time = backup.getLong("backupAt",0)
    Text(if (time > 0) "Копия на телефоне: ${stamp(time)}" else "Локальная копия прогресса", color = ink)
    Text("Удалится вместе с приложением.", color = muted, fontSize = 12.sp)
    Row {
        TextButton(enabled = !busy, onClick = { action = 1 }) { Text("Сохранить") }
        TextButton(enabled = !busy && time > 0, onClick = { action = 2 }) { Text("Восстановить") }
    }
    if (info.isNotEmpty()) Text(info,color = amber)
    if (action != 0) {
        val saving = action == 1
        AlertDialog(onDismissRequest = { action = 0 }, title = { Text(if (saving) "Записать копию?" else "Вернуться к копии?") },
            text = { Text(if (saving) "Предыдущая копия будет заменена." else "Текущий прогресс, дневник и настройки будут заменены данными из копии.") },
            dismissButton = { TextButton(onClick = { action = 0 }) { Text("Отмена") } },
            confirmButton = { TextButton(onClick = {
                action = 0; busy = true
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        if (saving) copyProgress(prefs,backup,true) else copyProgress(backup,prefs,false)
                    }
                    busy = false
                    info = if (!ok) "Не удалось записать данные" else if (saving) "Копия сохранена" else "Прогресс восстановлен"
                    if (ok && !saving) restored()
                }
            }) { Text("Подтвердить") } })
    }
}

@Composable fun DiaryScreen(prefs: SharedPreferences, onBack: () -> Unit) {
    var cards by remember { mutableStateOf(readDiary(prefs).associateBy { it.phrase }) }
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableIntStateOf(0) }
    var filter by remember { mutableIntStateOf(0) }
    var ask by remember { mutableStateOf(false) }
    var ranks by remember { mutableStateOf(false) }
    val names = listOf("По дате","По количеству","По редкости")
    val options = listOf("Открытые","Все","★ Избранное","Закрытые")
    val rows = remember(cards, query, sort, filter) {
        val pool = catalog.map { (key,rank) -> cards[key] ?: DiaryEntry(0,key,rank,0) } +
            cards.values.filter { card -> catalog.none { it.first == card.phrase } }
        val shown = pool.filter { e ->
            val mode = when (filter) { 0 -> e.count > 0; 2 -> e.star; 3 -> e.count == 0; else -> true }
            mode && (e.rank.contains(query,true) || (e.count > 0 && phraseText(e.phrase).contains(query,true)))
        }
        when (sort) {
            1 -> shown.sortedByDescending { it.count }
            2 -> shown.sortedByDescending { catalogRanks.indexOf(it.rank) }
            else -> shown.sortedWith(compareByDescending<DiaryEntry> { it.date }.thenByDescending { it.score })
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp,vertical=8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DotText("Дневник",Modifier.weight(1f).height(21.dp),mint)
            TextButton(enabled = cards.isNotEmpty(),onClick = { ask = true }) { Text("Очистить",color=Color(0xFFFF918A)) }
        }
        TextButton(onClick = { ranks = !ranks }) { Text("Собрано ${catalog.count { it.first in cards }} / ${catalog.size}  •  Ранги ${if(ranks) "−" else "+"}") }
        OutlinedTextField(value=query,onValueChange={ query=it },modifier=Modifier.fillMaxWidth(),singleLine=true,placeholder={ Text("Фраза или ранг") })
        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(onClick={ filter=(filter+1)%options.size }) { Text(options[filter]) }
            TextButton(onClick={ sort=(sort+1)%names.size }) { Text(names[sort]) }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            if (ranks) items(catalogRanks) { rank ->
                val set = catalog.filter { it.second == rank }
                Text("$rank   ${set.count { it.first in cards }} / ${set.size}",color=rankColor(rank))
            }
            if (rows.isEmpty()) item { Text(if (cards.isEmpty()) "Нажми на кнопку в игре, чтобы открыть фразы." else "Ничего не найдено",color=muted) }
            items(rows,key={ it.phrase }) { e ->
                Surface(shape=MaterialTheme.shapes.large,color=Color(0xFF132027)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (e.count==0) "???" else phraseText(e.phrase),color=ink)
                            Text(e.rank,color=rankColor(e.rank),fontSize=13.sp)
                            if (e.count>0) Text("Впервые: ${e.score} очк." + if(e.date>0) " • ${stamp(e.date)}" else "",color=muted,fontSize=11.sp)
                        }
                        if(e.count>0) Column(horizontalAlignment=Alignment.CenterHorizontally) {
                            Text("×${e.count}",color=mint)
                            TextButton(onClick={
                                val next = e.copy(star=!e.star)
                                cards = cards + (e.phrase to next)
                                prefs.edit().card(next).apply()
                            }) { Text(if(e.star) "★" else "☆",color=amber,fontSize=22.sp) }
                        }
                    }
                }
            }
        }
        TextButton(onClick=onBack,modifier=Modifier.fillMaxWidth()) { Text("Назад") }
    }
    if(ask) AlertDialog(onDismissRequest={ ask=false },title={ Text("Очистить дневник?") },
        text={ Text("Удалятся фразы, счётчики и избранное. Очки и пасхалки останутся.") },
        confirmButton={ TextButton(onClick={ clearCards(prefs); cards=emptyMap(); ask=false }) { Text("Очистить") } },
        dismissButton={ TextButton(onClick={ ask=false }) { Text("Отмена") } })
}
