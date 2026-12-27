/**
 * Created by smallufo on 2026-12-27.
 */
package destiny.core.fengshui.sanyuan

import destiny.core.Gender
import destiny.core.fengshui.sanyuan.InclinationOptions.FiveYellow
import destiny.core.fengshui.sanyuan.InclinationOptions.SameStar
import destiny.core.fengshui.sanyuan.NineStar.Companion.toStar
import destiny.core.iching.Symbol
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 對照公開的「本命星 × 月命星 → 傾斜宮」81 格早見表 */
class NineStarInclinationTest {

  /** 列＝本命星一白到九紫，欄＝月命星一白到九紫；對角線是同星換宮後的宮，五黄同星另測 */
  private val table = listOf(
    "離巽震坤坎離艮兌乾",
    "乾乾巽震坤坎離艮兌",
    "兌乾巽巽震坤坎離艮",
    "艮兌乾震巽震坤坎離",
    "離艮兌乾＿巽震坤坎",
    "坎離艮兌乾坤巽震坤",
    "坤坎離艮兌乾艮巽震",
    "震坤坎離艮兌乾兌巽",
    "巽震坤坎離艮兌乾坎",
  )

  @Test
  fun `matches the published table`() {
    for (y in 1..9) for (m in 1..9) {
      if (y == 5 && m == 5) continue
      val got = NineStarInclination.of(y.toStar(), m.toStar(), Gender.M)
      assertEquals(Symbol.valueOf(table[y - 1][m - 1].toString()), got.palace, "本命 $y 月命 $m")
      assertEquals(y == m, got.sameStar, "本命 $y 月命 $m")
    }
  }

  @Test
  fun `gender matters only when both stars are five yellow`() {
    assertEquals(Symbol.兌, NineStarInclination.of(5.toStar(), 5.toStar(), Gender.M).palace)
    assertEquals(Symbol.乾, NineStarInclination.of(5.toStar(), 5.toStar(), Gender.F).palace)
    for (y in 1..9) for (m in 1..9) {
      if (y == 5 && m == 5) continue
      assertEquals(NineStarInclination.of(y.toStar(), m.toStar(), Gender.M), NineStarInclination.of(y.toStar(), m.toStar(), Gender.F))
    }
  }

  @Test
  fun `options can keep the same-star cases in the centre`() {
    val keepFive = InclinationOptions(fiveYellow = FiveYellow.CENTER)
    assertNull(NineStarInclination.of(5.toStar(), 5.toStar(), Gender.M, keepFive).palace)
    assertEquals(Symbol.離, NineStarInclination.of(1.toStar(), 1.toStar(), Gender.M, keepFive).palace)

    val keepAll = InclinationOptions(sameStar = SameStar.CENTER)
    for (s in 1..9) {
      val got = NineStarInclination.of(s.toStar(), s.toStar(), Gender.F, keepAll)
      assertNull(got.palace, "$s")
      assertTrue(got.sameStar)
    }
    assertEquals(Symbol.巽, NineStarInclination.of(1.toStar(), 2.toStar(), Gender.M, keepAll).palace)
  }
}
