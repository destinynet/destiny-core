/**
 * Created by smallufo on 2026-12-26.
 */
package destiny.core.chinese.eightwords

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DayMasterStrengthTest {

  @Test
  fun `門檻邊界`() {
    assertEquals(DayMasterStrength.VERY_WEAK, DayMasterStrength.ofOrNull(0.0))
    assertEquals(DayMasterStrength.VERY_WEAK, DayMasterStrength.ofOrNull(0.5))
    assertEquals(DayMasterStrength.WEAK, DayMasterStrength.ofOrNull(1.0))
    assertEquals(DayMasterStrength.WEAK, DayMasterStrength.ofOrNull(2.0))
    assertNull(DayMasterStrength.ofOrNull(2.5))
    assertNull(DayMasterStrength.ofOrNull(5.5))
    assertEquals(DayMasterStrength.STRONG, DayMasterStrength.ofOrNull(6.0))
  }
}
