/**
 * Created by smallufo on 2017-07-10.
 */
package destiny.core.astrology

import destiny.core.Gender
import destiny.core.IBirthDataNamePlace
import destiny.core.astrology.classical.rules.Misc
import destiny.core.calendar.GmtJulDay
import destiny.core.calendar.ILocation
import destiny.core.calendar.JulDayResolver1582CutoverImpl
import destiny.core.calendar.TimeTools
import destiny.tools.JSerializable
import java.time.chrono.ChronoLocalDateTime

/**
 * 第 [cusp] 宮的宮頭（宮號 1..12）。大於 12 繞回（`house + 1` 取下一宮：第 12 宮的下一宮是第 1 宮）。
 *
 * 小於 1 **不繞回、直接失敗**：宮號一律從 1 起算，傳 0 幾乎一定是把 0-based 的位置當成宮號（例：`list` 的索引），
 * 繞回第 12 宮只會把這種錯誤藏起來。
 */
fun Map<Int, ZodiacDegree>.getCuspDegree(cusp: Int): ZodiacDegree {
  require(cusp >= 1) { "宮號從 1 起算（1..12），收到 $cusp" }
  return if (cusp > 12) this.getCuspDegree(cusp - 12) else this.getValue(cusp)
}


data class HoroscopeModel(

  /** GMT's Julian Day */
  override val gmtJulDay: GmtJulDay,

  override val location: ILocation,

  val config: IHoroscopeConfig,


  /** 星體位置表 */
  override val positionMap: Map<AstroPoint, IPosWithAzimuth>,

  /** 地盤 12宮 (1~12) , 每宮宮首在黃道幾度*/
  override val cuspDegreeMap: Map<Int, ZodiacDegree>,

  /** 行星空亡表 */
  override val vocMap: Map<Planet, Misc.VoidCourseSpan>,

  /** 行星時 , Planetary Hour */
  override val planetaryHour: PlanetaryHour?,

  /** 星體逆行狀態 */
  override val retrogradePhaseMap: Map<Star, RetrogradePhase>,

  /** ruler */
  override val rulingHouseMap: Map<Planet, Set<RulingHouse>>
) : IHoroscopeModel, JSerializable {

  override val time: ChronoLocalDateTime<*>
    get() = TimeTools.getLmtFromGmt(gmtJulDay, location, JulDayResolver1582CutoverImpl())

  /** 分宮法  */
  override val houseSystem: HouseSystem = config.houseSystem

  /** 座標系統  */
  override val coordinate: Coordinate = config.coordinate

  /** 中心系統  */
  override val centric: Centric = config.centric

  /** 溫度  */
  override val temperature: Double = config.temperature

  /** 壓力  */
  override val pressure: Double = config.pressure

}

/**
 * 與「人」綁定的星盤資料
 */
interface IPersonHoroscopeModel : IHoroscopeModel, IBirthDataNamePlace {
  override val gender: Gender
  override val name: String?
}

/**
 * 與「人」綁定的星盤資料
 */
data class PersonHoroscopeModel(
  private val horoscopeModel: IHoroscopeModel,
  override val gender: Gender,
  override val name: String?,
  override val place: String? = null
) : IPersonHoroscopeModel, IHoroscopeModel by horoscopeModel
