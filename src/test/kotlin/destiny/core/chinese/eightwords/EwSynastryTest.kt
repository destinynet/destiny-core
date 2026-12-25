/**
 * Created by smallufo on 2026-12-25.
 */
package destiny.core.chinese.eightwords

import destiny.core.Scale
import destiny.core.calendar.eightwords.EightWords
import destiny.core.calendar.eightwords.Reaction
import destiny.core.chinese.Branch
import destiny.core.chinese.FiveElement
import destiny.core.chinese.StemBranch.*
import destiny.core.chinese.eightwords.BranchRelation.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EwSynastryTest {

  private val a = EightWords(甲子, 丙寅, 甲午, 甲子)
  private val b = EightWords(己丑, 辛未, 己未, 庚午)
  private val ab = EwSynastry(a, b)
  private val ba = EwSynastry(b, a)

  @Test
  fun `地支關係可以同時有好幾種`() {
    assertEquals(setOf(刑, 害), BranchRelation.between(Branch.寅, Branch.巳))
    assertEquals(setOf(六合, 刑), BranchRelation.between(Branch.巳, Branch.申))
    assertEquals(setOf(半合), BranchRelation.between(Branch.申, Branch.子))
    assertEquals(setOf(拱合), BranchRelation.between(Branch.申, Branch.辰))
    assertEquals(setOf(沖), BranchRelation.between(Branch.子, Branch.午))
    // 同支不算半合；午午自刑，子子沒有關係
    assertEquals(setOf(刑), BranchRelation.between(Branch.午, Branch.午))
    assertEquals(emptySet(), BranchRelation.between(Branch.子, Branch.子))
  }

  @Test
  fun `地支關係不分方向`() {
    for (x in Branch.entries) for (y in Branch.entries)
      assertEquals(BranchRelation.between(x, y), BranchRelation.between(y, x), "$x$y")
  }

  /** 己是甲的正財，甲是己的正官 */
  @Test
  fun `日主互看的十神有方向`() {
    assertEquals(Reaction.正財, ab.outerToInner)
    assertEquals(Reaction.正官, ab.innerToOuter)
    assertEquals(ab.outerToInner, ba.innerToOuter)
  }

  @Test
  fun `天干五合標出是哪一柱對哪一柱`() {
    assertTrue(EwSynastry.StemLink(Scale.DAY, a.day.stem, Scale.DAY, b.day.stem, FiveElement.土) in ab.stemLinks)
    assertTrue(ab.stemLinks.any { it.innerScale == Scale.MONTH && it.outerScale == Scale.MONTH && it.element == FiveElement.水 })  // 丙辛
    // 甲（年日時）對己（年日）＝ 6，加丙辛
    assertEquals(7, ab.stemLinks.size)
  }

  @Test
  fun `日支對日支：午未六合`() {
    assertEquals(setOf(六合), ab.branchLinks.single { it.innerScale == Scale.DAY && it.outerScale == Scale.DAY }.relations)
  }

  @Test
  fun `對調雙方，配對相同、方向相反`() {
    assertEquals(
      ab.branchLinks.toSet(),
      ba.branchLinks.map { EwSynastry.BranchLink(it.outerScale, it.outerBranch, it.innerScale, it.innerBranch, it.relations) }.toSet()
    )
    assertEquals(ab.stemLinks.size, ba.stemLinks.size)
    assertEquals(ab.outerSupportsInner, ba.innerSupportsOuter)
  }

  @Test
  fun `合起來才成的三合局`() {
    val x = EightWords(甲寅, 丙寅, 甲午, 甲子)
    val y = EightWords(甲戌, 丙寅, 己未, 庚午)
    // y 自己就有寅午戌：不算「合起來才成」
    assertEquals(emptyList(), EwSynastry(x, y).jointTrilogies)
    val z = EightWords(甲戌, 丁丑, 己未, 辛未)
    assertEquals(
      listOf(EwSynastry.JointTrilogy(FiveElement.火, setOf(Branch.寅, Branch.午), setOf(Branch.戌))),
      EwSynastry(x, z).jointTrilogies
    )
  }

  /** 甲木要水木生扶；己土要火土 */
  @Test
  fun `五行計數與生扶`() {
    assertEquals(8, ab.innerElements.values.sum())
    assertEquals(mapOf(FiveElement.木 to 4, FiveElement.火 to 2, FiveElement.土 to 0, FiveElement.金 to 0, FiveElement.水 to 2), ab.innerElements)
    assertEquals(0, ab.outerSupportsInner)
    assertEquals(2, ab.innerSupportsOuter)
  }
}
