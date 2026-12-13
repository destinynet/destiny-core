/**
 * Created by smallufo on 2026-12-13.
 */
package destiny.core.fengshui.sanyuan

import destiny.core.Scale
import destiny.core.calendar.eightwords.Reacting
import destiny.core.chinese.Branch
import destiny.core.chinese.StemBranch
import destiny.core.fengshui.Direction8
import destiny.core.fengshui.Direction8.*
import destiny.core.fengshui.sanyuan.DirectionHazard.*
import destiny.core.fengshui.sanyuan.NineStar.*
import destiny.core.fengshui.sanyuan.NineStar.Companion.toStar
import destiny.tools.Lang
import destiny.tools.getTitle
import kotlin.test.Test
import kotlin.test.assertEquals

/** 年盤的吉凶方，對照兩份公開的「本命星別 吉方位」年表 */
class NineStarDirectionsTest {

  private fun yearPlate(year: StemBranch, center: NineStar) = NineStarModel(year, Scale.YEAR, center, NineStarFunctions.getYearStarMap(center))

  private val y2026 = yearPlate(StemBranch.丙午, 貪狼)
  private val y2027 = yearPlate(StemBranch.丁未, 右弼)

  private fun favourable(plate: NineStarModel): Map<Int, Set<Direction8>> =
    (1..9).associateWith { NineStarDirections.of(it.toStar(), plate).favourable.toSet() }

  /** https://www.athome.co.jp/contents/moving/preparing/2024-direction/ 的 2027 年一覽 */
  @Test
  fun `2027 年，九紫中宮`() {
    assertEquals(mapOf(FIVE_YELLOW to N, OPPOSITE_FIVE_YELLOW to S, BRANCH_OPPOSITION to NE), NineStarDirections.hazardsOf(y2027))
    assertEquals(
      mapOf(
        1 to setOf(E, SW), 2 to setOf(SE, SW), 3 to setOf(NW), 4 to setOf(NW), 5 to setOf(E, SE, SW, W),
        6 to setOf(E, SE, W, NW), 7 to setOf(SE, SW, NW), 8 to setOf(E, SW, W), 9 to setOf(SE, W),
      ), favourable(y2027)
    )
    // 本命殺、本命的殺
    val water = NineStarDirections.of(貪狼, y2027).hazards
    assertEquals(NW to SE, water[OWN_STAR] to water[OPPOSITE_OWN_STAR])
  }

  /**
   * https://oggi.jp/6752236 的 2026 年一覽。唯一的差異：該文一白多列了東南 ——
   * 那裡是九紫火，與一白水相剋，不合它自己寫的「相生・比和」
   */
  @Test
  fun `2026 年，一白中宮`() {
    assertEquals(mapOf(FIVE_YELLOW to S, OPPOSITE_FIVE_YELLOW to N, BRANCH_OPPOSITION to N), NineStarDirections.hazardsOf(y2026))
    assertEquals(
      mapOf(
        1 to setOf(SW, W, NE), 2 to setOf(SW, E), 3 to setOf(SE, NE), 4 to setOf(W, SE), 5 to setOf(SW, NW, E, SE),
        6 to setOf(SW, NW, E), 7 to setOf(NW, E), 8 to setOf(SW, NW, SE), 9 to setOf(W, NE, E),
      ), favourable(y2026)
    )
  }

  @Test
  fun `星在中宮就沒有對應的凶方`() {
    // 九紫在中宮 ⇒ 沒有本命殺、本命的殺
    assertEquals(setOf(FIVE_YELLOW, OPPOSITE_FIVE_YELLOW, BRANCH_OPPOSITION), NineStarDirections.of(右弼, y2027).hazards.keys)
    // 五黃在中宮 ⇒ 沒有五黃殺、暗劍殺
    assertEquals(setOf(BRANCH_OPPOSITION), NineStarDirections.hazardsOf(yearPlate(StemBranch.壬子, 廉貞)).keys)
  }

  @Test
  fun `判準可調`() {
    val strict = NineStarDirectionOptions(favourable = setOf(Reacting.SAME, Reacting.PRODUCED))
    // 西南七赤生一白（留）；西三碧、東北四綠是一白所生（退気）⇒ 去掉
    assertEquals(listOf(SW), NineStarDirections.of(貪狼, y2026, strict).favourable)
    // 不看地支的破 ⇒ 2027 年三碧所在的東北不再被剔除
    val noBreaker = NineStarDirectionOptions(hazards = DirectionHazard.entries.toSet() - BRANCH_OPPOSITION)
    assertEquals(listOf(NE, E, SW), NineStarDirections.of(貪狼, y2027, noBreaker).favourable)
  }

  @Test
  fun `地支與八方`() {
    val expected = "N NE NE E SE SE S SW SW W NW NW".split(" ").map(Direction8::valueOf)
    assertEquals(expected, Branch.entries.map { it.direction8 })
    assertEquals(listOf(S, SW, W, NW, N, NE, E, SE), Direction8.entries.map { it.opposite })
    assertEquals(listOf(N, E, S, W), Direction8.entries.filter { it.cardinal })
  }

  @Test
  fun `日文名稱`() {
    assertEquals(listOf("五黄殺", "暗剣殺", "破", "本命殺", "本命的殺"), DirectionHazard.entries.map { it.getTitle(Lang.JA) })
  }
}
