/**
 * Created by smallufo on 2026-12-07.
 */
package destiny.core.fengshui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CompassRingsDtoTest {

  @Test
  fun `預設：地盤、度數、刻度三圈，由內而外不重疊`() {
    val rings = CompassRingsDto.of().rings
    assertEquals(listOf("earth", "degrees", "ticks"), rings.map { it.id })
    assertEquals(0.50 to 0.70, rings[0].inner to rings[0].outer)
    rings.zipWithNext().forEach { (a, b) -> assertTrue(a.outer <= b.inner + 1e-9) }
    assertEquals(1.0, rings.last().outer)
  }

  @Test
  fun `地盤：子山正中在 0 度，跨過 0 度的格子中心算得對；午在 180`() {
    val earth = CompassRingsDto.of().rings.first()
    assertEquals(24, earth.cells.size)
    val zi = earth.cells.first { it.label == "子" }
    assertEquals(352.5 to 7.5, zi.start to zi.end)
    assertEquals(0.0, zi.center)
    assertEquals(180.0, earth.cells.first { it.label == "午" }.center)
    assertEquals(90.0, earth.cells.first { it.label == "卯" }.center)
  }

  @Test
  fun `三盤：均分山名的範圍，人盤逆時針半山、天盤順時針半山`() {
    val rings = CompassRingsDto.of(MountainPlate.entries).rings
    assertEquals(listOf("earth", "human", "heaven", "degrees", "ticks"), rings.map { it.id })
    assertEquals(0.50, rings[0].inner)
    assertEquals(0.85, rings[2].outer, 1e-9)
    assertEquals(rings[0].outer, rings[1].inner, 1e-9)
    fun zi(i: Int) = rings[i].cells.first { it.label == "子" }.center
    assertEquals(352.5, zi(1))
    assertEquals(7.5, zi(2))
  }

  @Test
  fun `度數圈：每 10 度一個數字，0 在正上方`() {
    val degrees = CompassRingsDto.of().rings.first { it.id == "degrees" }
    assertEquals(36, degrees.cells.size)
    assertEquals(0.0, degrees.cells.first { it.label == "0" }.center)
    assertEquals(350.0, degrees.cells.first { it.label == "350" }.center)
  }

  @Test
  fun `至少要一個盤`() {
    assertFailsWith<IllegalArgumentException> { CompassRingsDto.of(emptyList()) }
  }
}
