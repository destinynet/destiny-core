/**
 * Created by smallufo on 2026-12-13.
 */
package destiny.core.fengshui.sanyuan

import kotlinx.serialization.Serializable

/**
 * 日星、時星的判準。年星（立春換年）與月星（以節換月）各家相同，分歧都在日、時：
 *
 * | | [XUAN_KONG] 玄空紫白（預設） | [JAPANESE] 日本九星気学 |
 * |---|---|---|
 * | 換局 [cycle] | 到節氣當日就換 | 離二至最近的甲子日才換，約十一年半置閏一次 |
 * | 陰遁的盤面 [yinPlate] | 逆飛 | 順飛（盤面只看中宮星，共九種） |
 *
 * 換日的時刻不在這裡：由 [NineStarConfig.ewConfig] 決定
 */
@Serializable
data class DayHourStarOptions(
  val cycle: Cycle = Cycle.SOLAR_TERMS,
  /** 只在 [Cycle.NEAREST_JIAZI] 用到 */
  val guisiSolstice: GuisiSolstice = GuisiSolstice.PREVIOUS_JIAZI,
  val yinPlate: YinPlate = YinPlate.REVERSED,
) {

  /** 日星的陰陽遁與三元何時換局；時星的陰陽遁跟著日星 */
  enum class Cycle {
    /** 冬至、雨水、穀雨、夏至、處暑、霜降當日換局：日星在那幾天會跳號 */
    SOLAR_TERMS,

    /**
     * 離冬至最近的甲子日起一白、陽遁；離夏至最近的甲子日起九紫、陰遁。一局 180 天，換局時同一顆星連續兩天。
     * 兩次換局相隔 240 天時，最後 60 天是閏：前 30 天照原來的方向，後 30 天提前轉向（七赤或三碧連續兩天），接上下一局
     */
    NEAREST_JIAZI,
  }

  /**
   * 二至那天是癸巳時，離前後兩個甲子幾乎等距（29 天、31 天），各家取法不同 —— 影響閏放在哪一個二至。
   * 甲子到壬辰一律取前一個甲子，甲午到癸亥一律取後一個。
   *
   * 甲午離前後兩個甲子各 30 天，才是真正等距的一天；它不設選項、一律取後一個 ——
   * 對照過的閏表（1873–2100）裡，兩種取法遇到甲午都是取後者，分歧只出現在癸巳
   */
  enum class GuisiSolstice { PREVIOUS_JIAZI, NEXT_JIAZI }

  /** 陰遁時，中宮星以外的八顆星怎麼飛佈（陽遁一律順飛） */
  enum class YinPlate { REVERSED, FORWARD }

  companion object {
    val XUAN_KONG = DayHourStarOptions()
    val JAPANESE = DayHourStarOptions(Cycle.NEAREST_JIAZI, GuisiSolstice.PREVIOUS_JIAZI, YinPlate.FORWARD)
  }
}
