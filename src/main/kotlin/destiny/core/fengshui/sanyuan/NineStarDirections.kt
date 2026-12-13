/**
 * Created by smallufo on 2026-12-13.
 */
package destiny.core.fengshui.sanyuan

import destiny.core.calendar.eightwords.Reacting
import destiny.core.chinese.Branch
import destiny.core.fengshui.Direction8
import destiny.core.fengshui.Mountain
import destiny.core.fengshui.SealedMnt
import destiny.core.fengshui.direction8
import kotlinx.serialization.Serializable

/**
 * 九星盤上要避開的方位。顯示名用 `getTitle(lang)`（日文依九星気学的稱呼）。
 *
 * @param personal 隨本命星而異；false ＝ 只看盤，人人相同
 */
enum class DirectionHazard(val personal: Boolean) {
  /** 五黃所在（五黄殺）；五黃在中宮時沒有 */
  FIVE_YELLOW(false),

  /** 五黃的對宮（暗剣殺）；五黃在中宮時沒有 */
  OPPOSITE_FIVE_YELLOW(false),

  /** 該盤地支的對沖方（年盤歲破、月盤月破、日盤日破、時盤時破） */
  BRANCH_OPPOSITION(false),

  /** 本命星所在（本命殺）；本命星在中宮時沒有 */
  OWN_STAR(true),

  /** 本命星的對宮（本命的殺）；本命星在中宮時沒有 */
  OPPOSITE_OWN_STAR(true),
}

/**
 * 吉方的判準。各派差在「哪些五行關係算吉」「哪些凶方要剔除」，都由這裡調，不另寫函式。
 *
 * 五黃與「和本命星同一顆」不當吉方，是由 [hazards] 的 [DirectionHazard.FIVE_YELLOW]、[DirectionHazard.OWN_STAR] 表達的
 */
@Serializable
data class NineStarDirectionOptions(
  /** **本命星對**方位上那顆星的關係：[Reacting.PRODUCED] 它生我（生気）、[Reacting.PRODUCING] 我生它（退気）、[Reacting.SAME] 比和 */
  val favourable: Set<Reacting> = setOf(Reacting.SAME, Reacting.PRODUCING, Reacting.PRODUCED),
  /** 算凶方的有哪幾種；落在其中的方位不列為吉方 */
  val hazards: Set<DirectionHazard> = DirectionHazard.entries.toSet(),
)

/** 某個本命星在一張盤上的吉凶方 */
data class NineStarDirections(
  val star: NineStar,
  /** 這張盤有的凶方（含 [DirectionHazard.personal] 的）；星在中宮的不列 */
  val hazards: Map<DirectionHazard, Direction8>,
  /** 吉方，自北起順時針 */
  val favourable: List<Direction8>,
) {
  companion object {

    /** 盤上人人相同的凶方 */
    fun hazardsOf(plate: NineStarModel, options: NineStarDirectionOptions = NineStarDirectionOptions()): Map<DirectionHazard, Direction8> =
      hazards(plate, null, options)

    fun of(star: NineStar, plate: NineStarModel, options: NineStarDirectionOptions = NineStarDirectionOptions()): NineStarDirections {
      val hazards = hazards(plate, star, options)
      val favourable = plate.starsByDirection()
        .filter { (direction, there) -> direction !in hazards.values && reactingOf(star, there) in options.favourable }
        .keys.sorted()
      return NineStarDirections(star, hazards, favourable)
    }

    private fun hazards(plate: NineStarModel, own: NineStar?, options: NineStarDirectionOptions): Map<DirectionHazard, Direction8> {
      val stars = plate.starsByDirection()
      fun directionOf(star: NineStar?): Direction8? = stars.entries.firstOrNull { it.value == star }?.key
      return options.hazards.sorted().mapNotNull { hazard ->
        when (hazard) {
          DirectionHazard.FIVE_YELLOW          -> directionOf(NineStar.廉貞)
          DirectionHazard.OPPOSITE_FIVE_YELLOW -> directionOf(NineStar.廉貞)?.opposite
          DirectionHazard.BRANCH_OPPOSITION    -> plate.stemBranch.branch.direction8.opposite
          DirectionHazard.OWN_STAR             -> directionOf(own)
          DirectionHazard.OPPOSITE_OWN_STAR    -> directionOf(own)?.opposite
        }?.let { hazard to it }
      }.toMap()
    }

    /** [self] 對 [there] 的五行關係 */
    private fun reactingOf(self: NineStar, there: NineStar): Reacting = when (there.fiveElement) {
      self.fiveElement           -> Reacting.SAME
      self.fiveElement.product   -> Reacting.PRODUCING
      self.fiveElement.producer  -> Reacting.PRODUCED
      self.fiveElement.dominator -> Reacting.BEATEN
      else                       -> Reacting.DOMINATING
    }
  }
}

/** 八方各是哪顆星（不含中宮），自北起順時針 */
fun NineStarModel.starsByDirection(): Map<Direction8, NineStar> =
  map.entries.associate { (symbol, star) -> symbol.direction8 to star }.toSortedMap()

/** 地支落在八方的哪一方（丑寅同在東北…），依二十四山 */
val Branch.direction8: Direction8
  get() = Mountain.entries.first { (it.mnt as? SealedMnt.MntBranch)?.branch == this }.symbol.direction8
