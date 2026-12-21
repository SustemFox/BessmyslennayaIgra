package com.sustemfox.bessmyslennayaigra

import org.junit.Assert.*
import org.junit.Test

class RulesTest {
    @Test fun boundaries() {
        assertEquals(listOf(1,2,2,3,3,4), listOf(4,5,14,15,34,35).map(::multiplier))
        assertEquals(listOf(0,1,3,9), listOf(99,100,1750,100000).map(::phaseIndex))
        assertEquals(58, pointsFor(35,true,true))
    }
    @Test fun decay() {
        val c = Chain(40,180)
        assertEquals(listOf(4,3,3,2,2,1), listOf(179L,180L,389L,390L,689L,690L).map { multiplier(c.at(it).size) })
        assertEquals(16,c.hit(185).size)
        assertEquals(1,c.hit(800).size)
    }
    @Test fun collection() {
        val a = DiaryEntry(5,"Привет","Ранг",2,100,true)
        assertEquals(a.copy(count=3), combine(a, DiaryEntry(40,"Привет","Ранг")))
        assertEquals(502, catalog.size)
        assertEquals(502, catalog.map { it.first.trim() }.toSet().size)
    }
    @Test fun variety() {
        val rolls = (1..100).map { rollPhrase(0,18,null, emptySet(), kotlin.random.Random(it)) }
        assertTrue(rolls.any { it.second == "Обычная" })
        assertTrue(rolls.any { it.second == "Сверхзвуковая" })
    }
}
