package com.sustemfox.bessmyslennayaigra

val stageGoals = listOf(0,100,500,1000,2500,5000,10000,25000,50000,100000)
fun phaseIndex(points: Int) = stageGoals.indexOfLast { it <= points }.coerceAtLeast(0)
fun multiplier(chain: Int) = when {
    chain >= 35 -> 4
    chain >= 15 -> 3
    chain >= 5 -> 2
    else -> 1
}
fun comboWindow(chain: Int) = when (multiplier(chain)) {
    4 -> 180L
    3 -> 210L
    2 -> 300L
    else -> 450L
}
// Absolute deadlines keep scoring independent of animation frame rate.
data class Chain(val size: Int = 0, val deadline: Long = 0) {
    fun at(now: Long): Chain {
        var c = this
        while (c.size > 0 && now >= c.deadline) {
            val next = when (multiplier(c.size)) { 4 -> 15; 3 -> 5; else -> 0 }
            c = if (next == 0) Chain() else Chain(next, c.deadline + comboWindow(next))
        }
        return c
    }
    fun hit(now: Long): Chain {
        val n = at(now).size + 1
        return Chain(n, now + comboWindow(n))
    }
}
fun eventOdds(stage: Int) = listOf(2,3,4,4,5,6,7,8,3,6)[stage]
fun pointsFor(chain: Int, doubled: Boolean, bonus: Boolean) =
    multiplier(chain) * (if (doubled) 2 else 1) + (if (bonus) 50 else 0)

data class DiaryEntry(val score: Int, val phrase: String, val rank: String, val count: Int = 1,
                      val date: Long = 0, val star: Boolean = false)
fun combine(old: DiaryEntry?, fresh: DiaryEntry) = old?.copy(count = old.count + fresh.count) ?: fresh
