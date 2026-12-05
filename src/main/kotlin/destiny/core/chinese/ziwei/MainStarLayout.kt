/**
 * Created by smallufo on 2026-12-05.
 */
package destiny.core.chinese.ziwei

import destiny.core.chinese.Branch

/**
 * 某宮的主星組合（十四主星裡落在同一宮的那幾顆；空集合 ＝ 無主星）。
 * @param branches 這個組合會出現在哪些地支
 */
data class MainStarCombo(val stars: Set<StarMain>, val branches: List<Branch>) {

  /** 依 [StarMain.values] 的順序（紫微系在前、天府系在後）：「紫微天府」「太陽巨門」；空宮回空字串 */
  val key: String get() = ordered.joinToString("") { it.nameKey }

  val ordered: List<StarMain> get() = StarMain.values.filter { it in stars }

  val isEmpty: Boolean get() = stars.isEmpty()
}

/**
 * 十四主星的排列只由紫微所在的地支決定：紫微系六顆從紫微逆數，天府與紫微以寅申為軸對稱，天府系八顆從天府順數。
 * 紫微落在哪一支則由五行局與生日決定（[StarMain] 的安星函式），這裡不處理。
 */
object MainStarLayout {

  /** 紫微系：與紫微相差幾宮（逆行） */
  private val PURPLE_OFFSETS: Map<StarMain, Int> = mapOf(
    StarMain.紫微 to 0, StarMain.天機 to -1, StarMain.太陽 to -3, StarMain.武曲 to -4, StarMain.天同 to -5, StarMain.廉貞 to -8,
  )

  /** 天府系：與天府相差幾宮（順行） */
  private val FU_OFFSETS: Map<StarMain, Int> = mapOf(
    StarMain.天府 to 0, StarMain.太陰 to 1, StarMain.貪狼 to 2, StarMain.巨門 to 3, StarMain.天相 to 4, StarMain.天梁 to 5,
    StarMain.七殺 to 6, StarMain.破軍 to 10,
  )

  /** 天府的地支：與紫微以寅申為軸對稱 */
  fun fuOf(purple: Branch): Branch = Branch[(4 - purple.index).mod(12)]

  /** 紫微在 [purple] 時，十四主星各在哪一支 */
  fun of(purple: Branch): Map<StarMain, Branch> {
    val fu = fuOf(purple)
    return PURPLE_OFFSETS.mapValues { (_, d) -> purple.next(d) } + FU_OFFSETS.mapValues { (_, d) -> fu.next(d) }
  }

  /** 紫微在 [purple] 時，[branch] 這一宮的主星 */
  fun starsAt(purple: Branch, branch: Branch): Set<StarMain> = of(purple).filterValues { it == branch }.keys

  /** [stars] 這個組合落在 [branch] 時，紫微可能在哪些地支（不可能 ⇒ 空） */
  fun purplesFor(stars: Set<StarMain>, branch: Branch): List<Branch> = Branch.entries.filter { starsAt(it, branch) == stars }

  /**
   * 一宮裡會出現的全部主星組合：十四顆單星、二十四種雙星，加上空宮（十二支都會出現），共 39 種。
   * 依 [StarMain.values] 排序：單星在前、雙星在後，空宮最後。
   */
  val combos: List<MainStarCombo> by lazy {
    Branch.entries.flatMap { purple -> Branch.entries.map { b -> starsAt(purple, b) to b } }
      .groupBy({ it.first }, { it.second })
      .map { (stars, branches) -> MainStarCombo(stars, branches.distinct().sortedBy { it.index }) }
      .sortedWith(compareBy<MainStarCombo>({ if (it.isEmpty) 3 else it.stars.size }, { c -> c.ordered.joinToString(",") { StarMain.values.indexOf(it).toString().padStart(2, '0') } }))
  }

  /** [key]（「紫微天府」「天機」；空宮傳空字串）→ 組合；不是合法組合 ⇒ null */
  fun comboOf(key: String): MainStarCombo? = combos.firstOrNull { it.key == key }
}
