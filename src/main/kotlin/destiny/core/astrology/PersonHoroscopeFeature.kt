/**
 * Created by smallufo on 2021-11-01.
 */
package destiny.core.astrology

import destiny.core.Gender
import destiny.core.SynastryGrain
import destiny.core.SynastryRelationship
import destiny.core.innerGrain
import destiny.core.outerGrain
import destiny.core.astrology.Aspect.*
import destiny.core.astrology.Axis.RISING
import destiny.core.astrology.classical.IOvercoming
import destiny.core.astrology.classical.OvercomingSignImpl
import destiny.core.calendar.GmtJulDay
import destiny.core.calendar.ILocation
import destiny.tools.AbstractCachedPersonFeature
import destiny.tools.PersonFeature
import kotlinx.serialization.Serializable


@Serializable
data class PersonHoroscopeConfig(
  // 暫時只有此 horoscopeConfig , 未來再依情形添加其他可能的設定
  override val horoscopeConfig: HoroscopeConfig = HoroscopeConfig(),
) : IPersonHoroscopeConfig, IHoroscopeConfig by horoscopeConfig

interface IPersonHoroscopeFeature : PersonFeature<IPersonHoroscopeConfig, IPersonHoroscopeModel> {

  fun synastry(
    modelInner: IPersonHoroscopeModel,
    modelOuter: IPersonHoroscopeModel,
    relationship: SynastryRelationship?,
    aspectCalculator: IAspectCalculator,
    midpointAspectCalculator: IAspectCalculator,
    grain: SynastryGrain = SynastryGrain.BOTH_FULL,
    aspects: Set<Aspect> = Companion.getAspects(Importance.HIGH),
    overcomingImpl: IOvercoming = OvercomingSignImpl()
  ): SynastryRequestDto

}


class PersonHoroscopeFeature(
  private val horoscopeFeature: IHoroscopeFeature
) :
  AbstractCachedPersonFeature<IPersonHoroscopeConfig, IPersonHoroscopeModel>(), IPersonHoroscopeFeature {

  override val key: String = "personHoroscope"

  override val defaultConfig: IPersonHoroscopeConfig = PersonHoroscopeConfig()

  override fun calculate(gmtJulDay: GmtJulDay, loc: ILocation, gender: Gender, name: String?, place: String?, config: IPersonHoroscopeConfig): IPersonHoroscopeModel {

    val horoscopeModel: IHoroscopeModel = horoscopeFeature.getModel(gmtJulDay, loc, config.horoscopeConfig)
    return PersonHoroscopeModel(horoscopeModel, gender, name, place)
  }

  override fun synastry(
    modelInner: IPersonHoroscopeModel,
    modelOuter: IPersonHoroscopeModel,
    relationship: SynastryRelationship?,
    aspectCalculator: IAspectCalculator,
    midpointAspectCalculator: IAspectCalculator,
    grain: SynastryGrain,
    aspects: Set<Aspect>,
    overcomingImpl: IOvercoming
  ): SynastryRequestDto {
    // 各盤依自己的精度，只留位置可信的點（月亮要到時辰，軸點要到分鐘）。以下每一段都從這兩份取點，不要直接用 model.points
    val innerPoints: Set<AstroPoint> = modelInner.points.filter { grain.innerGrain.allowsNatalTarget(it) }.toSet()
    val outerPoints: Set<AstroPoint> = modelOuter.points.filter { grain.outerGrain.allowsNatalTarget(it) }.toSet()

    val posMapOuter = modelOuter.positionMap
    val posMapInner = modelInner.positionMap

    val threshold = 0.9
    val synastry = horoscopeFeature.synastry(modelOuter, modelInner, aspectCalculator, threshold, grain.innerGrain, grain.outerGrain, aspects)

    val synastryAspects: List<SynastryAspect> = synastry.aspects
      .filter { aspect ->
        outerPoints.contains(aspect.outerPoint) && innerPoints.contains(aspect.innerPoint)
      }

    // 中點
    val midPointFocals = buildSet {
      addAll(Planet.values)
      add(RISING)
      add(Axis.MERIDIAN)
      add(LunarNode.NORTH)
    }
      .filter { modelInner.points.contains(it) }
      .filter { modelOuter.points.contains(it) }
      .toSet()
    val midPointOrb = 2.0

    val synastryMidpointAspects = setOf(CONJUNCTION, SEMISQUARE, SQUARE, SESQUIQUADRATE, OPPOSITION)
    val innerMidPoints = modelInner.getMidPointsWithFocal(midPointFocals.intersect(innerPoints), midPointOrb)
    val midpointTrees: List<SynastryMidpointTree> = modelOuter.getMidPointsWithFocal(midPointFocals.intersect(outerPoints), midPointOrb).flatMap { outerFocal: IMidPointWithFocal ->
      innerMidPoints.map { innerFocal: IMidPointWithFocal ->
        Triple(
          outerFocal,
          innerFocal,
          midpointAspectCalculator.getAspectPattern(outerFocal.focal, innerFocal.focal, posMapOuter, posMapInner, { null }, { null }, synastryMidpointAspects)
        )
      }.filter { (_, _, p) -> p != null }
        .map { (outerFocal: IMidPointWithFocal, innerFocal, pattern) ->
          MidPointFocalAspect(outerFocal as MidPointWithFocal , innerFocal as MidPointWithFocal, pattern!!.aspect, pattern.orb)
        }
    }.groupBy { Triple(it.inner.focal, it.outer.focal, it.aspect) }
      .asSequence()
      .map { (triple: Triple<AstroPoint, AstroPoint, Aspect>, aspects: List<MidPointFocalAspect>) ->
        SynastryMidpointTree(triple.first, triple.second, triple.third, aspects.first().orb, aspects)
      }
      .sortedBy { it.orb }
      .toList()

    // 居上 : 只看古典七星 , 月亮同樣受 grain 限制
    val overcomings: List<SynastryOvercoming> = Planet.classicalList.filter { outerPoints.contains(it) }.flatMap { pOuter ->
      Planet.classicalList.filter { innerPoints.contains(it) }.mapNotNull { pInner ->
        val degOuter = posMapOuter[pOuter]?.lngDeg ?: return@mapNotNull null
        val degInner = posMapInner[pInner]?.lngDeg ?: return@mapNotNull null
        overcomingImpl.getOvercoming(pOuter, degOuter, pInner, degInner)?.let { o ->
          // pOuter 與 pInner 可能是同一顆星 , 故不比對 point , 而以「誰在黃道前方 (180 度內)」判斷 superior 屬哪一盤
          val outerIsSuperior = degInner.aheadOf(degOuter) < 180
          SynastryOvercoming(if (outerIsSuperior) SynastryOvercoming.Side.OUTER else SynastryOvercoming.Side.INNER, o)
        }
      }
    }

    val receptions = synastryReceptions(
      inner = Planet.classicalList.filter { it in innerPoints }.mapNotNull { p -> posMapInner[p]?.let { p to it.lngDeg } }.toMap(),
      outer = Planet.classicalList.filter { it in outerPoints }.mapNotNull { p -> posMapOuter[p]?.let { p to it.lngDeg } }.toMap(),
    )

    val houseOverlayMap = synastry.houseOverlayMap
      .mapValues { (_, overlays) -> overlays.filter { it.outerPoint in outerPoints } }
      .filterValues { it.isNotEmpty() }

    // 反向的宮位是 outer 的，要 outer 有分鐘精度
    val reverseHouseOverlayMap: Map<Int, List<ReverseHouseOverlay>> = if (!grain.outerGrain.includeAxis) emptyMap() else {
      innerPoints.filter { it is Planet || it is FixedStar || it is LunarPoint }.mapNotNull { p ->
        posMapInner[p]?.lngDeg?.let { deg ->
          val house = modelOuter.getHouse(deg)
          ReverseHouseOverlay(p, house, modelOuter.getCuspDegree(house).getAngle(deg))
        }
      }.groupBy { it.outerHouse }.mapValues { (_, overlays) -> overlays.sortedBy { it.degreeToCusp } }
    }

    return SynastryRequestDto(
      modelInner, modelOuter, grain, relationship, synastryAspects, midpointTrees, houseOverlayMap, overcomings, receptions, reverseHouseOverlayMap
    )
  }


}
