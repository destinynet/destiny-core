/**
 * Created by smallufo on 2026-12-13.
 */
package destiny.core.fengshui.sanyuan

import destiny.core.chinese.YinYang
import destiny.core.fengshui.sanyuan.DayHourStarOptions.GuisiSolstice
import destiny.core.fengshui.sanyuan.NineStar.*

/** 某一天的日星，以及那天屬於陽遁還是陰遁 */
data class DayStar(val center: NineStar, val dun: YinYang)

/**
 * 以「離二至最近的甲子日」換局的日星（[DayHourStarOptions.Cycle.NEAREST_JIAZI]）。純算術，不碰星曆與時區：
 * 日期一律是**當地日期的儒略日數**（連續的整數），由呼叫端換算
 */
object NearestJiaziCycle {

  /** 換局日：[day] 是甲子日，從這一天起走 [dun]（冬至 → 陽，夏至 → 陰） */
  data class Switch(val day: Int, val dun: YinYang)

  /** 儒略日數 → 六十甲子（甲子 = 0） */
  fun stemBranchIndex(day: Int): Int = (day - 11).mod(60)

  /** 二至落在 [solsticeDay] 那天時，對應的換局日 */
  fun switchOf(solsticeDay: Int, dun: YinYang, rule: GuisiSolstice): Switch {
    val index = stemBranchIndex(solsticeDay)
    val previous = when (rule) {
      GuisiSolstice.PREVIOUS_JIAZI -> index <= GUI_SI
      GuisiSolstice.NEXT_JIAZI     -> index < GUI_SI
    }
    return Switch(if (previous) solsticeDay - index else solsticeDay - index + 60, dun)
  }

  /** [day] 的日星。[current] 是這天所在的那一局，[next] 是緊接著的下一局 */
  fun getDayStar(day: Int, current: Switch, next: Switch): DayStar {
    require(day in current.day until next.day) { "day $day not in [${current.day}, ${next.day})" }
    val length = next.day - current.day
    require(length == NORMAL_DAYS || length == LEAP_DAYS) { "unexpected cycle length : $length" }

    val steps = day - current.day
    return if (steps < TURN_DAYS) {
      when (current.dun) {
        YinYang.陽 -> DayStar(貪狼.next(steps), YinYang.陽)
        YinYang.陰 -> DayStar(右弼.prev(steps), YinYang.陰)
      }
    } else {
      // 閏的後半 30 天（甲午起）：提前轉向，第一天與前一天同一顆星
      val turned = steps - TURN_DAYS
      when (current.dun) {
        YinYang.陽 -> DayStar(祿存.prev(turned), YinYang.陰)
        YinYang.陰 -> DayStar(破軍.next(turned), YinYang.陽)
      }
    }
  }

  /** 癸巳在六十甲子的位置 */
  private const val GUI_SI = 29
  private const val NORMAL_DAYS = 180
  private const val LEAP_DAYS = 240
  /** 閏局裡，從換局日起第幾天轉向 */
  private const val TURN_DAYS = 210
}
