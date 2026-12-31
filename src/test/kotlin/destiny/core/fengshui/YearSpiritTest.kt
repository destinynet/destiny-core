/**
 * Created by smallufo on 2026-12-31.
 */
package destiny.core.fengshui

import destiny.core.chinese.Branch
import kotlin.test.Test
import kotlin.test.assertEquals

class YearSpiritTest {

  private fun of(spirit: YearSpirit, year: Branch) = spirit.mountainsOf(year).joinToString("") { it.name }

  @Test
  fun `三殺：寅午戌在北、亥卯未在西、申子辰在南、巳酉丑在東，連夾煞共五山`() {
    val expected = mapOf("寅午戌" to "亥壬子癸丑", "亥卯未" to "申庚酉辛戌", "申子辰" to "巳丙午丁未", "巳酉丑" to "寅甲卯乙辰")
    val actual = expected.keys.associateWith { group ->
      group.map { of(YearSpirit.三殺, Branch.valueOf(it.toString())) }.distinct().single()
    }
    assertEquals(expected, actual)
  }

  @Test
  fun `太歲在年支、歲破在對面`() {
    assertEquals("午" to "子", of(YearSpirit.太歲, Branch.午) to of(YearSpirit.歲破, Branch.午))
    assertEquals("未" to "丑", of(YearSpirit.太歲, Branch.未) to of(YearSpirit.歲破, Branch.未))
    Branch.entries.forEach { assertEquals(it.opposite.name, of(YearSpirit.歲破, it)) }
  }
}
