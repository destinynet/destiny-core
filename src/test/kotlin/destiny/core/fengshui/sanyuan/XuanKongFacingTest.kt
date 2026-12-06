/**
 * Created by smallufo on 2026-12-07.
 */
package destiny.core.fengshui.sanyuan

import destiny.core.fengshui.Mountain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class XuanKongFacingTest {

  @Test
  fun `正中線：下卦、不兼、不空亡；向是對宮`() {
    val r = XuanKongFacing.read(180.0)
    assertEquals(Mountain.午, r.sit)
    assertEquals(Mountain.子, r.facing)
    assertEquals(0.0, r.offset)
    assertNull(r.leaning)
    assertFalse(r.replacement)
    assertNull(r.void)
    assertEquals(0.0, r.facingDegree)
  }

  @Test
  fun `兼向：依門檻決定替卦`() {
    val r = XuanKongFacing.read(183.5)
    assertEquals(Mountain.午, r.sit)
    assertEquals(3.5, r.offset, 1e-9)
    assertEquals(Mountain.丁, r.leaning)
    assertTrue(r.replacement)
    assertFalse(XuanKongFacing.read(183.5, XuanKongConfig(replacement = ReplacementThreshold.DEG_4_5)).replacement)
    assertTrue(XuanKongFacing.read(175.0, XuanKongConfig(replacement = ReplacementThreshold.DEG_4_5)).replacement)
    assertEquals(Mountain.丙, XuanKongFacing.read(176.0).leaning)
    assertFalse(XuanKongFacing.read(187.0, XuanKongConfig(replacement = ReplacementThreshold.NEVER)).replacement)
  }

  @Test
  fun `空亡：同卦兩山之間為小空亡、兩卦之間為大空亡；寬度可調`() {
    val small = XuanKongFacing.read(187.0)
    assertEquals(VoidKind.SMALL, small.void)
    assertEquals(Mountain.丁, small.neighbor)

    val great = XuanKongFacing.read(22.0)
    assertEquals(Mountain.癸, great.sit)
    assertEquals(VoidKind.GREAT, great.void)
    assertEquals(Mountain.丑, great.neighbor)

    // 跨 0°：子山的左緣挨著壬（同屬坎）
    val wrap = XuanKongFacing.read(353.0)
    assertEquals(Mountain.子, wrap.sit)
    assertEquals(-7.0, wrap.offset, 1e-9)
    assertEquals(Mountain.壬, wrap.leaning)
    assertEquals(VoidKind.SMALL, wrap.void)

    assertNull(XuanKongFacing.read(186.8, XuanKongConfig(voidWidth = VoidWidth.DEG_0_5)).void)
    assertEquals(VoidKind.SMALL, XuanKongFacing.read(186.8, XuanKongConfig(voidWidth = VoidWidth.DEG_1)).void)
    assertNull(XuanKongFacing.read(185.9).void)
  }
}
