/**
 * Created by smallufo on 2026-12-25.
 */
package destiny.core.chinese.eightwords

import destiny.core.Scale
import destiny.core.calendar.eightwords.IEightWords
import destiny.core.calendar.eightwords.Reaction
import destiny.core.chinese.Branch
import destiny.core.chinese.FiveElement
import destiny.core.chinese.SimpleBranch
import destiny.core.chinese.Stem
import destiny.core.chinese.trilogy

/** 兩個地支之間的關係；一對地支可以同時有好幾種（例如 寅巳 既刑又害） */
enum class BranchRelation {
  六合,

  /** 三合局中的兩支，且含四正（子午卯酉） */
  半合,

  /** 三合局中的兩支，但缺四正 */
  拱合,
  沖,
  刑,
  害;

  companion object {
    fun between(a: Branch, b: Branch): Set<BranchRelation> = buildSet {
      if (a.combined == b) add(六合)
      if (a != b && a.trilogy() == b.trilogy()) add(if (a in CARDINALS || b in CARDINALS) 半合 else 拱合)
      if (a.opposite == b) add(沖)
      if (a.isPunishedWith(b)) add(刑)
      if (a.harmed == b) add(害)
    }

    private val CARDINALS = setOf(Branch.子, Branch.卯, Branch.午, Branch.酉)
  }
}

/**
 * 兩張八字互看的事實（只有計算，不含解讀）。[inner] 是「我」，[outer] 是「對方」。
 *
 * 大運流年與命局的互動是另一回事（`FlowPattern`），它的另一邊是大運流年，裝不下對方的四柱。
 */
data class EwSynastry(val inner: IEightWords, val outer: IEightWords) {

  /** 兩邊各一柱的天干五合 */
  data class StemLink(val innerScale: Scale, val innerStem: Stem, val outerScale: Scale, val outerStem: Stem, val element: FiveElement)

  /** 兩邊各一柱的地支關係，[relations] 不為空 */
  data class BranchLink(val innerScale: Scale, val innerBranch: Branch, val outerScale: Scale, val outerBranch: Branch, val relations: Set<BranchRelation>)

  /** 單看任何一張都湊不齊、兩張合起來才成的三合局；兩個集合是各自提供的地支（可能重疊） */
  data class JointTrilogy(val element: FiveElement, val innerBranches: Set<Branch>, val outerBranches: Set<Branch>)

  /** 對方的日主是我的什麼十神 */
  val outerToInner: Reaction get() = ReactionUtil.getReaction(outer.day.stem, inner.day.stem)

  /** 我的日主是對方的什麼十神 */
  val innerToOuter: Reaction get() = ReactionUtil.getReaction(inner.day.stem, outer.day.stem)

  val stemLinks: List<StemLink>
    get() = pairs { i, o ->
      val a = inner.getScale(i).stem
      val b = outer.getScale(o).stem
      a.combined.takeIf { it.first == b }?.let { StemLink(i, a, o, b, it.second) }
    }

  val branchLinks: List<BranchLink>
    get() = pairs { i, o ->
      val a = inner.getScale(i).branch
      val b = outer.getScale(o).branch
      BranchRelation.between(a, b).takeIf { it.isNotEmpty() }?.let { BranchLink(i, a, o, b, it) }
    }

  val jointTrilogies: List<JointTrilogy>
    get() {
      val mine = inner.stemBranches.map { it.branch }.toSet()
      val theirs = outer.stemBranches.map { it.branch }.toSet()
      return Branch.entries.map { it.trinities }.distinct().mapNotNull { trio ->
        if ((mine + theirs).containsAll(trio) && !mine.containsAll(trio) && !theirs.containsAll(trio))
          JointTrilogy(trio.first().trilogy(), mine intersect trio, theirs intersect trio)
        else null
      }
    }

  val innerElements: Map<FiveElement, Int> get() = inner.elementCounts()
  val outerElements: Map<FiveElement, Int> get() = outer.elementCounts()

  /** 對方八個字裡，有幾個生扶我的日主（同我、生我） */
  val outerSupportsInner: Int get() = supportCount(inner.day.stem, outerElements)

  /** 我的八個字裡，有幾個生扶對方的日主 */
  val innerSupportsOuter: Int get() = supportCount(outer.day.stem, innerElements)

  private fun <T : Any> pairs(link: (Scale, Scale) -> T?): List<T> =
    Scale.entries.flatMap { i -> Scale.entries.mapNotNull { o -> link(i, o) } }

  companion object {
    /** 四天干＋四地支本氣，合計 8；沒有的五行為 0 */
    fun IEightWords.elementCounts(): Map<FiveElement, Int> {
      val elements = stemBranches.flatMap { listOf(it.stem.fiveElement, SimpleBranch.getFiveElement(it.branch)) }
      return FiveElement.entries.associateWith { e -> elements.count { it == e } }
    }

    private fun supportCount(dayStem: Stem, elements: Map<FiveElement, Int>): Int =
      elements.getValue(dayStem.fiveElement) + elements.getValue(dayStem.fiveElement.producer)
  }
}
