package com.sustemfox.bessmyslennayaigra

import org.junit.Assert.*
import org.junit.Test

class RulesTest {
    @Test fun boundaries() {
        assertEquals(listOf(1,2,2,3,3,4), listOf(4,5,14,15,34,35).map { multiplier(it,12) })
        assertEquals(listOf(0,1,3,9), listOf(99,100,1750,100000).map(::phaseIndex))
        assertEquals(58, pointsFor(4,true,true))
    }
    @Test fun decay() {
        val c = Chain(40,1000,4)
        assertEquals(listOf(4,3,3,2,2,1), listOf(499L,500L,749L,750L,999L,1000L).map { c.at(it).factor })
        assertEquals(41,c.hit(850,4).size)
        assertEquals(1,c.hit(1000,1).size)
    }
    @Test fun continuousTapping() {
        for (ms in listOf(160L,250L,330L,550L,900L)) {
            val recent = ((1999L/ms)+1).toInt()
            val c = (1..100).fold(Chain()) { state,i -> state.hit(i*ms,recent) }
            assertEquals(100,c.size)
            assertEquals(when(ms) { 160L -> 4; 250L -> 3; else -> 2 },c.factor)
        }
    }
    @Test fun textAndHistory() {
        assertEquals(502,catalog.map { phraseText(it.first) }.toSet().size)
        val recent = ArrayDeque<String>()
        repeat(200) {
            val (key,rank) = rollPhrase(0,0,recent,emptySet(),kotlin.random.Random(it))
            assertEquals("Обычная",rank)
            assertFalse(key in recent)
            recent.addLast(key)
            if (recent.size>8) recent.removeFirst()
        }
    }
    @Test fun collection() {
        val a = DiaryEntry(5,"Привет","Ранг",2,100,true)
        assertEquals(a.copy(count=3), combine(a, DiaryEntry(40,"Привет","Ранг")))
        assertEquals(502, catalog.size)
        assertEquals(502, catalog.map { it.first.trim() }.toSet().size)
    }
    @Test fun variety() {
        val rolls = (1..100).map { rollPhrase(0,18,emptyList(), emptySet(), kotlin.random.Random(it)) }
        assertTrue(rolls.any { it.second == "Обычная" })
        assertTrue(rolls.any { it.second == "Сверхзвуковая" })
    }
    @Test fun storeAndReset() {
        val air = goods.first()
        val poor = Ledger(99)
        assertEquals(poor,poor.buy(air))
        assertEquals(poor,poor.reset())
        val full = Ledger(100000).buy(air)
        assertEquals(99900L,full.balance)
        assertEquals(full,full.buy(air))
        val next = full.reset()
        assertEquals(0,next.score)
        assertEquals(1,next.nothing)
        assertEquals(full.balance,next.balance)
        assertEquals(full.owned,next.owned)
        assertEquals(next,next.reset())
        val again = next.copy(score=100001).reset()
        assertEquals(2,again.nothing)
        assertEquals(200001L,again.total)
        val rich = Ledger(2000000)
        assertEquals(rich,rich.buy(goods.last()))
        assertEquals(1.0,absurdDistance(500000),0.000001)
    }
}
