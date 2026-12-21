package com.sustemfox.bessmyslennayaigra

import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class Medal(val name: String, val note: String, val earned: Boolean)
private fun medals(p: SharedPreferences, book: Ledger): List<Medal> {
    val taps = p.getInt("total_clicks",0)
    val list = listOf(
        Medal("Установил игру", "Награда: ничего. Даже счётчик не изменился.", true),
        Medal("Проверка связи", "Нажать хотя бы один раз", taps > 0),
        Medal("Планы на вечер", "100 нажатий", taps >= 100),
        Medal("Палец года", "1 000 нажатий", taps >= 1000),
        Medal("Барабанщик", "Серия из 35 нажатий", p.getInt("chain",0) >= 35),
        Medal("Опять ты", "Открыть игровой экран 3 раза", p.getInt("sessions",0) >= 3),
        Medal("Ночная смена", "Найти ночную пасхалку", p.getStringSet("eggs_found",emptySet())?.contains("night") == true),
        Medal("Мастер бездействия", "5 минут не трогать кнопку на открытом игровом экране", p.getBoolean("idle5",false)),
        Medal("Покупатель воздуха", "Купить воздух", "air" in book.owned),
        Medal("Документ есть", "Получить сертификат существования", "paper" in book.owned),
        Medal("Полный комплект", "Скупить всё, что есть в наличии", goods.filter { it.available }.all { it.id in book.owned }),
        Medal("Я сделал выбор", "Проголосовать за продолжение игры", p.getBoolean("voted",false)),
        Medal("Всё зря", "Провести великое обнуление", book.nothing > 0)
    )
    return list + Medal("Получил 10 достижений", "Поздравляем. Одиннадцатое выдали за первые десять.",list.count { it.earned } >= 10) +
        Medal("Нашёл смысл", "Недоступно. Это предусмотрено проектом.",false)
}

@Composable private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp),content=content)
    }
}

@Composable fun Bureau(prefs: SharedPreferences, back: () -> Unit) {
    var book by remember { mutableStateOf(prefs.ledger()) }
    var tab by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Goods?>(null) }
    val awards = remember(book) { medals(prefs,book) }
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp,vertical=8.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            TextButton(onClick=back) { Text("← Меню") }
            DotText("Бюро ничего",Modifier.weight(1f).height(18.dp),mint)
        }
        Text("Баланс: ${book.balance} очк.    •    Ничего: ${book.nothing}",color=amber,modifier=Modifier.padding(vertical=10.dp))
        ScrollableTabRow(selectedTabIndex=tab,edgePadding=0.dp) {
            listOf("Магазин","Достижения","Обнуление").forEachIndexed { i,name ->
                Tab(selected=tab==i,onClick={ tab=i },text={ Text(name) })
            }
        }
        key(tab) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                when(tab) {
                    0 -> {
                        Text("Каждое очко можно потратить один раз. Уровень и счёт останутся на месте.", color=muted,fontSize=13.sp)
                        goods.forEach { item ->
                            val owned = item.id in book.owned
                            Panel {
                                Text(item.name,color=ink,fontSize=18.sp)
                                if (owned || !item.available) Text(item.receipt,color=muted)
                                if (owned) Text("В коллекции",color=mint)
                                else OutlinedButton(enabled=item.available && book.balance>=item.price,onClick={ pending=item }) {
                                    Text(if (item.available) "Купить • ${item.price} очк." else "1 000 000 • Нет в наличии")
                                }
                                if (owned && item.id=="spare") Button(onClick={}) { Text("Бесполезная кнопка") }
                            }
                        }
                    }
                    1 -> {
                        Text("Открыто ${awards.count { it.earned }} из ${awards.size-1} доступных",color=mint)
                        awards.sortedByDescending { it.earned }.forEach { medal ->
                            Panel {
                                Text((if(medal.earned) "★  " else "☆  ")+medal.name,color=if(medal.earned) amber else ink)
                                Text(medal.note,color=muted,fontSize=14.sp)
                            }
                        }
                    }
                    else -> Panel {
                        Text("Великое обнуление",color=amber,fontSize=21.sp)
                        Text("${book.score} / $RESET_COST очк.",color=ink)
                        LinearProgressIndicator(progress=(book.score.toFloat()/RESET_COST).coerceIn(0f,1f),modifier=Modifier.fillMaxWidth())
                        Text("Начать с нуля и получить 1 единицу ничего. Потратить её нельзя. Мы проверяли.",color=muted)
                        Text("За всё время: ${book.total} очк.",color=mint)
                        Button(enabled=book.score>=RESET_COST,onClick={ confirm=true }) { Text("Обменять всё на ничего") }
                    }
                }
            }
        }
    }
    val item = pending
    if (confirm || item != null) {
        fun cancel() { pending=null; confirm=false }
        AlertDialog(onDismissRequest={ cancel() },title={ Text(if(item==null) "Обнулить текущий цикл?" else item.name) },
            text={ Text(if(item==null) "Счёт ${book.score} станет 0, уровень — 1. Ты получишь 1 единицу ничего. Баланс, покупки, дневник и статистика сохранятся. Отменить нельзя."
                else "Списать ${item.price} игровых очков с баланса? Останется ${book.balance-item.price}.") },
            dismissButton={ TextButton(onClick={ cancel() }) { Text("Отмена") } },
            confirmButton={ TextButton(onClick={
                book=prefs.changeLedger { if(item==null) it.reset() else it.buy(item) }
                cancel()
            }) { Text(if(item==null) "Обнулить" else "Купить") } })
    }
}

@Composable fun SillyOptions(prefs: SharedPreferences) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick={ open=!open }) { Text(if(open) "Скрыть бесполезные настройки" else "Бесполезные настройки") }
    if (open) Panel {
        val labels = listOf("Громкость тишины","Интенсивность бессмысленности","Качество воздуха")
        var levels by remember { mutableStateOf(labels.indices.map { prefs.getInt("silly$it",50) }) }
        var enabled by remember { mutableStateOf(prefs.getBoolean("disabled",false)) }
        labels.forEachIndexed { i,name ->
            Text("$name: ${levels[i]}%",color=ink)
            Slider(value=levels[i].toFloat(),valueRange=0f..100f,onValueChange={ value -> levels=levels.toMutableList().apply { this[i]=value.toInt() } },
                onValueChangeFinished={ prefs.edit().putInt("silly$i",levels[i]).apply() })
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Включить отключённое",Modifier.weight(1f),color=ink)
            Switch(checked=enabled,onCheckedChange={ enabled=it; prefs.edit().putBoolean("disabled",it).apply() })
        }
        OutlinedButton(onClick={
            levels=List(3){50}; enabled=false
            prefs.edit().remove("silly0").remove("silly1").remove("silly2").remove("disabled").apply()
        }) { Text("Сбросить только бесполезное") }
        Text("Эти настройки ни на что не влияют.",color=muted)
    }
}
