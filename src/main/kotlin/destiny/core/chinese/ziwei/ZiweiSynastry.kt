/**
 * Created by smallufo on 2026-12-25.
 */
package destiny.core.chinese.ziwei

import destiny.core.chinese.Branch

/**
 * 兩張紫微本命盤互看的事實（只有計算，不含解讀）。[inner] 是「我」，[outer] 是「對方」。
 *
 * 採生年四化互入與宮位對照；不含宮干飛化（飛星）。
 */
data class ZiweiSynastry(val inner: IPlate, val outer: IPlate) {

  /**
   * 一方的生年四化星，落在另一方的哪一宮。
   *
   * @param hostTransFours 宮主自己的生年四化原本就在這一宮的（星 → 化什麼）；空的表示沒有
   */
  data class Landing(val value: T4Value, val star: ZStar, val house: House, val hostTransFours: Map<ZStar, T4Value>) {
    /** 同一顆星在宮主自己盤上化什麼：兩人的四化疊在同一顆星上時才有 */
    val sameStar: T4Value? get() = hostTransFours[star]
  }

  /** @param borrowed 本宮沒有主星，[mainStars] 借自對宮 */
  data class HouseStars(val house: House, val branch: Branch, val mainStars: List<ZStar>, val borrowed: Boolean)

  /** 我的生年四化 → 對方的宮位 */
  val innerIntoOuter: List<Landing> get() = landings(inner, outer)

  /** 對方的生年四化 → 我的宮位 */
  val outerIntoInner: List<Landing> get() = landings(outer, inner)

  /** 我的命宮地支，在對方盤上是哪一宮 */
  val innerMainInOuter: House get() = outer.branchHouseMap.getValue(inner.mainHouse.branch)

  /** 對方的命宮地支，在我盤上是哪一宮 */
  val outerMainInInner: House get() = inner.branchHouseMap.getValue(outer.mainHouse.branch)

  /** 雙方同名的宮並排：first 是我、second 是對方 */
  fun compare(house: House): Pair<HouseStars, HouseStars> = inner.starsOf(house) to outer.starsOf(house)

  companion object {
    private fun landings(from: IPlate, host: IPlate): List<Landing> = T4Value.entries.mapNotNull { value ->
      from.getTransFourStarOf(value)?.let { star ->
        host.getHouseDataOf(star)?.let { hd ->
          Landing(value, star, hd.house, hd.stars.mapNotNull { s -> host.getTransFourValue(s)?.let { s to it } }.toMap())
        }
      }
    }

    private fun IPlate.starsOf(house: House): HouseStars {
      val branch = houseMap.getValue(house).stemBranch.branch
      val own = getMainStarsIn(branch)
      return HouseStars(house, branch, own.ifEmpty { getMainStarsIn(branch.opposite) }, own.isEmpty())
    }
  }
}
