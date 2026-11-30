/**
 * Created by smallufo on 2022-03-11.
 */
package destiny.core.astrology

import destiny.tools.JSerializable
import destiny.tools.serializers.IZodiacDegreeSerializer
import kotlinx.serialization.Serializable


enum class HouseType {
  ANGULAR,
  SUCCEDENT,
  CADENT
}

/**
 * 一個宮：宮頭與宮內的星。
 *
 * @param index **宮號 1..12**（名稱沿用舊稱，不是 0 起算的位置）
 */
data class House(val index: Int,
                 val cusp: ZodiacDegree,
                 val pointPositions: List<Pair<AstroPoint, IPosWithAzimuth>>) : JSerializable

@Serializable
data class HouseDto(
  /** 宮號 1..12 */
  val id: Int,
  @Serializable(with = IZodiacDegreeSerializer::class)
  val cusp: IZodiacDegree,
  val ruler: AstroPoint,
  val stars: List<AstroPoint> = emptyList()
)
