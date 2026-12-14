/**
 * Created by smallufo on 2026-12-15.
 */
package destiny.core.astrology

import destiny.core.astrology.Planet.*
import destiny.core.astrology.ZodiacDegree.Companion.toZodiacDegree
import destiny.core.astrology.classical.Dignity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SynastryReceptionTest {

  /** 星座 index (0 = 牡羊) + 度數 */
  private fun deg(signIndex: Int, d: Double) = (signIndex * 30 + d).toZodiacDegree()

  @Test
  fun `主星以刑看見客星，單向接納`() {
    // 對方月亮在牡羊 10 度；你的金星在巨蟹 12 度（月亮主管）
    val r = synastryReceptions(inner = mapOf(VENUS to deg(3, 12.0)), outer = mapOf(MOON to deg(0, 10.0))).single()
    assertSame(SynastryOvercoming.Side.OUTER, r.hostSide)
    assertSame(MOON, r.host)
    assertSame(VENUS, r.guest)
    assertSame(MOON, r.outerPoint)
    assertSame(VENUS, r.innerPoint)
    assertSame(Dignity.RULER, r.dignity)
    assertSame(Aspect.SQUARE, r.aspect)
    assertTrue(r.byDegree)
    assertFalse(r.mutual)
  }

  @Test
  fun `主星看不見客星就不算接納`() {
    // 月亮在獅子，與巨蟹相鄰，不相見
    assertTrue(synastryReceptions(inner = mapOf(VENUS to deg(3, 12.0)), outer = mapOf(MOON to deg(4, 10.0))).isEmpty())
  }

  @Test
  fun `互相接納不要求成相位，兩個方向各一筆`() {
    // 火星在處女（水星的廟）、水星在牡羊（火星的廟）：兩星座不相見
    val list = synastryReceptions(inner = mapOf(MARS to deg(5, 5.0)), outer = mapOf(MERCURY to deg(0, 5.0)))
    assertEquals(setOf(MARS to MERCURY, MERCURY to MARS), list.map { it.host to it.guest }.toSet())
    assertTrue(list.all { it.mutual && !it.byDegree })
    list.forEach { assertNull(it.aspect) }
  }

  @Test
  fun `躍升也算接納，同一顆星不算`() {
    // 土星在天秤躍升主是土星；對方木星在天秤
    val r = synastryReceptions(inner = mapOf(JUPITER to deg(6, 20.0)), outer = mapOf(SATURN to deg(0, 20.0))).single { it.host == SATURN }
    assertSame(Dignity.EXALTATION, r.dignity)
    assertSame(Aspect.OPPOSITION, r.aspect)

    assertTrue(synastryReceptions(inner = mapOf(VENUS to deg(1, 5.0)), outer = mapOf(VENUS to deg(7, 5.0))).isEmpty())
  }
}
