/**
 * Created by smallufo on 2021-08-18.
 */
package destiny.core.fengshui.sanyuan

import destiny.core.Scale
import destiny.core.astrology.*
import destiny.core.calendar.GmtJulDay
import destiny.core.calendar.ILocation
import destiny.core.calendar.ISolarTerms
import destiny.core.calendar.JulDayResolver
import destiny.core.calendar.SolarTerms
import destiny.core.calendar.TimeTools
import destiny.core.calendar.TimeTools.toGmtJulDay
import destiny.core.calendar.eightwords.EightWordsConfig
import destiny.core.calendar.eightwords.EightWordsFeature
import destiny.core.calendar.eightwords.IEightWords
import destiny.core.chinese.StemBranch
import destiny.core.chinese.YinYang
import destiny.core.fengshui.sanyuan.DayHourStarOptions.Cycle
import destiny.core.fengshui.sanyuan.NineStarFunctions.getDayCenterStar
import destiny.core.fengshui.sanyuan.NineStarFunctions.getHourCenterStar
import destiny.core.fengshui.sanyuan.NineStarFunctions.getMonthCenterStar
import destiny.core.fengshui.sanyuan.NineStarFunctions.getYearCenterStar
import destiny.tools.AbstractCachedFeature
import destiny.tools.JSerializable
import kotlinx.serialization.Serializable
import java.time.chrono.ChronoLocalDateTime

@Serializable
data class NineStarConfig(val scales: List<Scale> = listOf(Scale.YEAR, Scale.MONTH, Scale.DAY, Scale.HOUR),
                          val ewConfig: EightWordsConfig = EightWordsConfig(),
                          /** 日星、時星的判準；日本九星気学用 [DayHourStarOptions.JAPANESE] */
                          val dayHourStar: DayHourStarOptions = DayHourStarOptions.XUAN_KONG): JSerializable


class NineStarFeature(private val sanYuanImpl: ISanYuan,
                      private val ewFeature : EightWordsFeature,
                      private val starPositionImpl: IStarPosition<IStarPos>,
                      private val julDayResolver: JulDayResolver,
                      private val solarTermsImpl: ISolarTerms) : AbstractCachedFeature<NineStarConfig, List<NineStarModel>>() {
  override val key: String = "nineStar"

  override val defaultConfig: NineStarConfig = NineStarConfig()

  override fun calculate(gmtJulDay: GmtJulDay, loc: ILocation, config: NineStarConfig): List<NineStarModel> {
    val lmt = TimeTools.getLmtFromGmt(gmtJulDay, loc, julDayResolver)
    return getModel(lmt, loc, config)
  }

  override fun calculate(lmt: ChronoLocalDateTime<*>, loc: ILocation, config: NineStarConfig): List<NineStarModel> {
    val gmtJulDay = lmt.toGmtJulDay(loc)
    // 各盤只算自己用得到的：年盤才要三元，以節氣換局的日星才要太陽黃經
    val yuan by lazy(LazyThreadSafetyMode.NONE) { sanYuanImpl.getYuan(lmt, loc) }
    val eightWords: IEightWords = ewFeature.getModel(lmt, loc, config.ewConfig)
    val zodiacDegree by lazy(LazyThreadSafetyMode.NONE) { starPositionImpl.calculate(Planet.SUN, gmtJulDay, Centric.GEO, Coordinate.ECLIPTIC).lng }

    val options = config.dayHourStar
    val dayStar: DayStar by lazy(LazyThreadSafetyMode.NONE) {
      when (options.cycle) {
        Cycle.SOLAR_TERMS   -> DayStar(getDayCenterStar(zodiacDegree, eightWords.day), NineStarFunctions.dunOf(zodiacDegree))
        Cycle.NEAREST_JIAZI -> nearestJiaziDayStar(lmt, gmtJulDay, loc, eightWords.day, options)
      }
    }

    return config.scales.map { scale ->
      when (scale) {
        Scale.YEAR -> {
          val center = getYearCenterStar(yuan, eightWords.year)
          NineStarModel(eightWords.year, scale, center, NineStarFunctions.getYearStarMap(center))
        }
        Scale.MONTH -> {
          val center = getMonthCenterStar(eightWords.year.branch, eightWords.month.branch)
          NineStarModel(eightWords.month, scale, center, NineStarFunctions.getMonthStarMap(eightWords.year.branch, eightWords.month.branch))
        }
        Scale.DAY -> {
          NineStarModel(eightWords.day, scale, dayStar.center, NineStarFunctions.getPlateMap(dayStar.center, dayStar.dun, options.yinPlate), dayStar.dun)
        }
        Scale.HOUR -> {
          val center = getHourCenterStar(dayStar.dun, eightWords.day.branch, eightWords.hour.branch)
          NineStarModel(eightWords.hour, scale, center, NineStarFunctions.getPlateMap(center, dayStar.dun, options.yinPlate), dayStar.dun)
        }
      }
    }.toList()
  }

  /** [Cycle.NEAREST_JIAZI] 的日星。二至的日期以 [loc] 的當地日期為準 */
  private fun nearestJiaziDayStar(lmt: ChronoLocalDateTime<*>, gmtJulDay: GmtJulDay, loc: ILocation, day: StemBranch, options: DayHourStarOptions): DayStar {
    // 日柱可能已經換日（子初）或還沒換日（極西之地），日期跟著日柱走
    val civilDay = dayNumber(lmt)
    val today = civilDay + (day.index - NearestJiaziCycle.stemBranchIndex(civilDay) + 30).mod(60) - 30

    // 換局日離二至最多 30 天，所以前後各兩個二至必定涵蓋今天所在的那一局與下一局
    val switches = listOf(SolarTerms.冬至 to YinYang.陽, SolarTerms.夏至 to YinYang.陰).flatMap { (solstice, dun) ->
      listOf(false, true).map { forward ->
        val moment = solarTermsImpl.getSolarTermsTime(solstice, gmtJulDay, forward)
        val solsticeDay = dayNumber(TimeTools.getLmtFromGmt(moment, loc, julDayResolver))
        NearestJiaziCycle.switchOf(solsticeDay, dun, options.guisiSolstice)
      }
    }.distinct().sortedBy { it.day }
    val (current, next) = switches.zipWithNext().first { (a, b) -> today in a.day until b.day }
    return NearestJiaziCycle.getDayStar(today, current, next)
  }

  /** 當地日期的儒略日數（把當地時間當成 GMT 取儒略日，再取那一天正午的整數） */
  private fun dayNumber(lmt: ChronoLocalDateTime<*>): Int = TimeTools.getGmtJulDay(lmt).noonOfDay().value.toInt()
}
