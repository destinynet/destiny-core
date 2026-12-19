/**
 * Created by smallufo on 2017-10-31.
 */
package destiny.core.astrology

import destiny.core.DayNight
import destiny.core.astrology.IPlanetaryHour.HourIndexOfDay
import destiny.core.astrology.Planet.SUN
import destiny.core.astrology.TransPoint.*
import destiny.core.calendar.GmtJulDay
import destiny.core.calendar.ILocation
import destiny.core.calendar.JulDayResolver
import destiny.core.calendar.TimeTools
import destiny.tools.JSerializable
import java.time.temporal.ChronoField

/**
 * http://www.astrology.com.tr/planetary-hours.asp
 *
 * http://pansci.asia/archives/126644
 *
 * 晝夜、分別劃分 12等分
 */
class PlanetaryHourAstroImpl(private val riseTransImpl: IRiseTrans) : IPlanetaryHour, JSerializable {


  override fun getHourIndexOfDay(gmtJulDay: GmtJulDay, loc: ILocation, julDayResolver: JulDayResolver, transConfig: TransConfig): HourIndexOfDay? {

    fun dayOfWeek(gmt: GmtJulDay): Int = TimeTools.getLmtFromGmt(gmt, loc, julDayResolver).get(ChronoField.DAY_OF_WEEK)
    fun next(from: GmtJulDay, point: TransPoint): GmtJulDay? = riseTransImpl.getGmtTransJulDay(from, SUN, point, loc, transConfig)

    // 極區內可能不適用；永晝、永夜前後幾天，往前或往後也可能找不到
    val nextRising = next(gmtJulDay, RISING) ?: return null
    val nextSetting = next(gmtJulDay, SETTING) ?: return null

    return if (nextRising < nextSetting) {
      // 目前是黑夜：先取「接近上一個中午」的時刻（不用很精準，記得減一），再找其後的日落
      val prevSetting = next(gmtJulDay, MERIDIAN)?.let { next(it - 1, SETTING) } ?: return null
      if (gmtJulDay !in prevSetting..nextRising) return null
      getHourIndexOfHalfDay(prevSetting, nextRising, gmtJulDay).let {
        // 主星看「日落前那個白天」是星期幾：高緯度的日落可能晚於午夜，往前退幾個小時才是那一天
        HourIndexOfDay(it.hourStart, it.hourEnd, it.halfIndex + 12, DayNight.NIGHT, dayOfWeek(prevSetting - HOURS_BEFORE_SUNSET / 24.0))
      }
    } else {
      // 目前是白天：先取「接近上一個子正」的時刻（不用很精準，記得減一），再找其後的日出
      val prevRising = next(gmtJulDay, NADIR)?.let { next(it - 1, RISING) } ?: return null
      if (gmtJulDay !in prevRising..nextSetting) return null
      getHourIndexOfHalfDay(prevRising, nextSetting, gmtJulDay).let {
        // 主星看日出是星期幾，不是此刻：日落晚於午夜時，此刻已經是隔天
        HourIndexOfDay(it.hourStart, it.hourEnd, it.halfIndex, DayNight.DAY, dayOfWeek(prevRising))
      }
    }
  }


  /**
   * @param halfIndex 「半天」的 hourIndex , 1 to 12
   */
  private data class HourIndexOfHalfDay(val hourStart: GmtJulDay, val hourEnd: GmtJulDay, val halfIndex: Int)

  private fun getHourIndexOfHalfDay(from: GmtJulDay, to: GmtJulDay, gmtJulDay: GmtJulDay): HourIndexOfHalfDay {

    require(gmtJulDay in from..to) {
      "gmtJulDay $gmtJulDay not between $from and $to"
    }

    val avgHour = (to - from) / 12.0

    return (1..11).map { i ->
      val stepFrom = from + avgHour * (i - 1)
      val stepTo = from + avgHour * i
      Triple(stepFrom, stepTo, i)
    }.firstOrNull { (stepFrom, stepTo) -> gmtJulDay >= stepFrom && gmtJulDay < stepTo }
      ?.let { (stepFrom, stepTo, index) -> HourIndexOfHalfDay(stepFrom, stepTo, index) }
      ?: HourIndexOfHalfDay(from + avgHour * 11, to, 12)
  }


  private companion object {
    /** 日落往前退幾個小時，保證落在那個白天的日期上（最晚的日落略過午夜，最早的約中午） */
    const val HOURS_BEFORE_SUNSET = 6
  }
}
