/**
 * Created by smallufo on 2026-12-19.
 */
package destiny.core.astrology

import destiny.core.DayNight
import destiny.core.calendar.GmtJulDay
import destiny.core.calendar.ILocation
import destiny.core.calendar.TimeTools.toGmtJulDay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.toJavaLocalDateTime

/**
 * 一個行星日：某地某天的日出起，到隔天日出。
 * @param hours 24 段，首尾相接：晝 12 段（日出到日落等分）、夜 12 段（日落到隔天日出等分）
 */
data class PlanetaryDay(
  val sunrise: GmtJulDay,
  val sunset: GmtJulDay,
  val nextSunrise: GmtJulDay,
  val hours: List<PlanetaryHour>,
) {
  /** 當日主星：日出後第一個小時的行星（星期日太陽、星期一月亮…） */
  val ruler: Planet get() = hours.first().planet
}

/**
 * 以「行星日」為單位算行星時。與 [IPlanetaryHour.getDailyPlanetaryHours]（當地午夜到午夜）不同：
 * 行星時的一天本來就從日出算起，而且整天只要找三次日出日落。
 */
class PlanetaryDayCalculator(private val riseTransImpl: IRiseTrans, private val planetaryHourAstroImpl: IPlanetaryHour) {

  /**
   * @param date 日出那一刻的當地日期
   * @return 那一天太陽不升或不落（極圈） ⇒ null
   */
  fun getPlanetaryDay(date: LocalDate, loc: ILocation, transConfig: TransConfig = TransConfig()): PlanetaryDay? {
    fun next(from: GmtJulDay, point: TransPoint): GmtJulDay? = riseTransImpl.getGmtTransJulDay(from, Planet.SUN, point, loc, transConfig)

    val midnight = date.atTime(0, 0).toJavaLocalDateTime().toGmtJulDay(loc)
    val sunrise = next(midnight, TransPoint.RISING)?.takeIf { it - midnight < MAX_DAY } ?: return null
    val sunset = next(sunrise, TransPoint.SETTING)?.takeIf { it - sunrise < MAX_DAY } ?: return null
    val nextSunrise = next(sunset, TransPoint.RISING)?.takeIf { it - sunrise < MAX_DAY } ?: return null

    fun half(from: GmtJulDay, to: GmtJulDay, dayNight: DayNight, offset: Int): List<PlanetaryHour> {
      val bounds = (0..12).map { if (it == 12) to else from + (to - from) / 12.0 * it }
      return bounds.zipWithNext().mapIndexed { i, (start, end) ->
        PlanetaryHour(start, end, dayNight, planetaryHourAstroImpl.getPlanet(offset + i + 1, date.dayOfWeek.isoDayNumber), loc)
      }
    }
    return PlanetaryDay(sunrise, sunset, nextSunrise, half(sunrise, sunset, DayNight.DAY, 0) + half(sunset, nextSunrise, DayNight.NIGHT, 12))
  }

  private companion object {
    /** 相鄰兩次日出的間隔上限（天）：平常約 1 天；超過就是中間隔了太陽不升或不落的日子 */
    const val MAX_DAY = 1.1
  }
}
