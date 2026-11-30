package destiny.core.astrology

import destiny.core.astrology.ZodiacDegree.Companion.toZodiacDegree
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** 宮號一律 1..12：大於 12 繞回（取下一宮），小於 1 失敗（多半是把 0 起算的位置當成宮號） */
class HouseNumberTest {

  private val cusps: Map<Int, ZodiacDegree> = (1..12).associateWith { (it * 30.0 - 30.0).toZodiacDegree() }

  @Test
  fun `1 到 12 照宮號取`() {
    assertEquals(0.0.toZodiacDegree(), cusps.getCuspDegree(1))
    assertEquals(330.0.toZodiacDegree(), cusps.getCuspDegree(12))
  }

  @Test
  fun `大於 12 繞回：第 12 宮的下一宮是第 1 宮`() {
    assertEquals(cusps.getCuspDegree(1), cusps.getCuspDegree(13))
    assertEquals(cusps.getCuspDegree(2), cusps.getCuspDegree(26))
  }

  @Test
  fun `小於 1 失敗，不繞回第 12 宮`() {
    assertFailsWith<IllegalArgumentException> { cusps.getCuspDegree(0) }
    assertFailsWith<IllegalArgumentException> { cusps.getCuspDegree(-1) }
  }
}
