package com.sustemfox.bessmyslennayaigra

val stageGoals = listOf(0,100,500,1000,2500,5000,10000,25000,50000,100000)
fun phaseIndex(points: Int) = stageGoals.indexOfLast { it <= points }.coerceAtLeast(0)
const val SERIES_MS = 1000L
fun multiplier(chain: Int, tapsInTwoSeconds: Int) = when {
    chain >= 35 && tapsInTwoSeconds >= 11 -> 4
    chain >= 15 && tapsInTwoSeconds >= 8 -> 3
    chain >= 5 -> 2
    else -> 1
}
// One slow interval can cost a tier but never truncates a live series.
data class Chain(val size: Int = 0, val deadline: Long = 0, val factor: Int = 1) {
    fun at(now: Long): Chain {
        val left = deadline - now
        if (left <= 0) return Chain()
        val cap = when { left <= 250 -> 2; left <= 500 -> 3; else -> 4 }
        return copy(factor = minOf(factor, cap))
    }
    fun hit(now: Long, recent: Int): Chain {
        val old = at(now)
        val n = old.size + 1
        val target = multiplier(n,recent)
        return Chain(n, now + SERIES_MS, maxOf(target,old.factor-1))
    }
}
fun eventOdds(stage: Int) = listOf(2,3,4,4,5,6,7,8,3,6)[stage]
fun pointsFor(factor: Int, doubled: Boolean, bonus: Boolean) =
    factor * (if (doubled) 2 else 1) + (if (bonus) 50 else 0)

data class DiaryEntry(val score: Int, val phrase: String, val rank: String, val count: Int = 1,
                      val date: Long = 0, val star: Boolean = false)
fun combine(old: DiaryEntry?, fresh: DiaryEntry) = old?.copy(count = old.count + fresh.count) ?: fresh
