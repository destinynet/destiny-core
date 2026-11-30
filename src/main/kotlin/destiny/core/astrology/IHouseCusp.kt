/**
 * @author smallufo
 * Created on 2007/5/29 at 上午 7:00:17
 */
package destiny.core.astrology

import destiny.core.calendar.GmtJulDay
import destiny.core.calendar.ILocation
import destiny.core.calendar.eightwords.IRisingSign

/**
 * 取得宮首在「黃道」上幾度的介面<BR></BR>
 * SwissEph 的實作是 HouseCuspImpl
 */
interface IHouseCusp : IRisingSign {

  /**
   * 取得所有宮的宮首在黃道幾度：key 是**宮號 1..12**，value 為 [Coordinate] 度數（預設黃道）。
   *
   * 宮首只以這種「宮號 → 度數」的形狀對外。以前另有一支回傳長度 13、第 0 格不用的 list —— 同一個概念與
   * 「第 0 格就是第 1 宮」的 list 並存，換手時很容易差一宮，已移除。
   */
  fun getHouseCuspMap(gmtJulDay: GmtJulDay, loc: ILocation, houseSystem: HouseSystem, coordinate: Coordinate = Coordinate.ECLIPTIC): Map<Int , ZodiacDegree>

  /**
   * 取得所有宮（1~12）的宮首，是什麼星座 , 以及宮首在該星座的度數
   */
  fun getHouseSignsAndDegrees(gmtJulDay: GmtJulDay, loc: ILocation, houseSystem: HouseSystem, coordinate: Coordinate = Coordinate.ECLIPTIC): Map<Int , Pair<ZodiacSign , Double>> {
    return getHouseCuspMap(gmtJulDay, loc, houseSystem, coordinate).map { (houseIndex , zodiacDegree) ->
      houseIndex to zodiacDegree.signDegree
    }.toMap()
  }

  /**
   * 承上，只取星座
   * 取得所有宮（1~12）的宮首，是什麼星座
   */
  fun getHouseSigns(gmtJulDay: GmtJulDay, loc: ILocation, houseSystem: HouseSystem, coordinate: Coordinate = Coordinate.ECLIPTIC): Map<Int , ZodiacSign> {
    return getHouseSignsAndDegrees(gmtJulDay, loc, houseSystem, coordinate).map { (houseIndex , pair) ->
      houseIndex to pair.first
    }.toMap()
  }


  /** 取得「上升星座」 (分宮法/HouseSystem  或許不需要)  */
  override fun getRisingSign(gmtJulDay: GmtJulDay, loc: ILocation, houseSystem: HouseSystem, coordinate: Coordinate): ZodiacSign {
    return getHouseSigns(gmtJulDay, loc, houseSystem, coordinate).getValue(1)
  }

}
