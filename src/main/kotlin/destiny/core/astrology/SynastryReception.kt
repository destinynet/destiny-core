/**
 * Created by smallufo on 2026-12-15.
 */
package destiny.core.astrology

import destiny.core.astrology.classical.AspectEffectiveClassical
import destiny.core.astrology.classical.Dignity
import destiny.core.astrology.classical.ExaltationPtolemyImpl
import destiny.core.astrology.classical.IExaltation
import destiny.core.astrology.classical.IRuler
import destiny.core.astrology.classical.RulerPtolemyImpl
import kotlinx.serialization.Serializable

/**
 * 跨盤接納：[guest] 落在 [host] 主管（廟）或躍升（旺）的星座，兩顆星分屬兩張盤。
 * [host] 屬於 [hostSide] 那一盤，[guest] 屬於另一盤；「主人」招待「客人」。
 *
 * 任何一顆星所在的星座都有主星，所以單看廟旺必然成立；古典要求主人**看得見**客人才算接納，故只收：
 * - 兩星以星座計成相位（含同星座），[aspect] 不為 null；或
 * - 兩星互相接納（[mutual]），此時不要求成相位，[aspect] 可為 null
 *
 * 兩盤的同一顆星（你的金星與對方的金星）不算：那是客人自己入廟旺，不是被接納。
 */
@Serializable
data class SynastryReception(
  val hostSide: SynastryOvercoming.Side,
  val host: AstroPoint,
  val guest: AstroPoint,
  /** [Dignity.RULER] 或 [Dignity.EXALTATION]；兩者皆是時取較強的 [Dignity.RULER] */
  val dignity: Dignity,
  /** 兩星以星座計的相位；不相見為 null */
  val aspect: Aspect?,
  /** [aspect] 在度數上也落在容許度內 */
  val byDegree: Boolean,
  /** 反方向也成立：[guest] 同時接納 [host] */
  val mutual: Boolean,
) {
  val outerPoint: AstroPoint
    get() = if (hostSide == SynastryOvercoming.Side.OUTER) host else guest

  val innerPoint: AstroPoint
    get() = if (hostSide == SynastryOvercoming.Side.INNER) host else guest
}

/**
 * 兩盤之間的接納（古典七星）。[inner]、[outer] 只放位置可信的星
 */
internal fun synastryReceptions(
  inner: Map<Planet, ZodiacDegree>,
  outer: Map<Planet, ZodiacDegree>,
  rulerImpl: IRuler = RulerPtolemyImpl,
  exaltationImpl: IExaltation = ExaltationPtolemyImpl,
  aspectEffective: IAspectEffective = AspectEffectiveClassical(),
): List<SynastryReception> {

  fun dignityOf(host: Planet, guestSign: ZodiacSign): Dignity? = when (host) {
    with(rulerImpl) { guestSign.getRulerPoint() }      -> Dignity.RULER
    with(exaltationImpl) { guestSign.getExaltPoint() } -> Dignity.EXALTATION
    else                                               -> null
  }

  fun received(hostSide: SynastryOvercoming.Side, hosts: Map<Planet, ZodiacDegree>, guests: Map<Planet, ZodiacDegree>): List<SynastryReception> =
    hosts.flatMap { (host, hostDeg) ->
      guests.filterKeys { it != host }.mapNotNull { (guest, guestDeg) ->
        dignityOf(host, guestDeg.sign)?.let { dignity ->
          val aspect = hostDeg.sign.aspectTo(guestDeg.sign)
          SynastryReception(
            hostSide, host, guest, dignity, aspect,
            byDegree = aspect != null && aspectEffective.isEffective(host, hostDeg, guest, guestDeg, aspect),
            mutual = dignityOf(guest, hostDeg.sign) != null,
          )
        }
      }
    }.filter { it.aspect != null || it.mutual }

  return received(SynastryOvercoming.Side.OUTER, outer, inner) + received(SynastryOvercoming.Side.INNER, inner, outer)
}
