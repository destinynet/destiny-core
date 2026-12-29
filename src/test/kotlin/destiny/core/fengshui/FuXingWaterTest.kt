/**
 * Created by smallufo on 2026-12-29.
 */
package destiny.core.fengshui

import destiny.core.iching.Symbol
import kotlin.test.Test
import kotlin.test.assertEquals

class FuXingWaterTest {

  /** 風水師的羅盤：立乙向，天盤由子起順時針 */
  @Test
  fun `乙向的二十四山與實際的盤相同`() {
    assertEquals("武武破文貪巨廉輔武祿破文貪破廉輔武廉破祿貪巨廉貪",
      Mountain.entries.joinToString("") { FuXingWater.star(Mountain.乙, it).name })
  }

  @Test
  fun `納甲歸卦：每卦的山`() {
    val groups = Mountain.entries.groupBy { it.stemAssignedSymbol }.mapValues { (_, v) -> v.map { it.name }.toSet() }
    val expected = mapOf(
      Symbol.乾 to "乾甲", Symbol.坤 to "坤乙", Symbol.艮 to "艮丙", Symbol.巽 to "巽辛",
      Symbol.坎 to "子癸申辰", Symbol.離 to "午壬寅戌", Symbol.震 to "卯庚亥未", Symbol.兌 to "酉丁巳丑",
    ).mapValues { (_, v) -> v.map { it.toString() }.toSet() }
    assertEquals(expected, groups)
  }

  @Test
  fun `八個向各得八星；本卦是輔、對沖的三爻全變是巨`() {
    Symbol.entries.forEach { facing ->
      val stars = FuXingWater.starsOf(facing)
      assertEquals(Symbol.entries.toSet(), stars.keys)
      assertEquals(FuXing.entries.toSet(), stars.values.toSet())
      assertEquals(FuXing.輔, stars[facing])
      assertEquals(FuXing.巨, stars[Symbol.getSymbol(*BooleanArray(3) { !facing.getBooleanValue(it + 1) })])
    }
  }
}
