/**
 * Created by smallufo on 2026-12-07.
 */
package destiny.core.fengshui.sanyuan

import destiny.core.fengshui.EarthlyCompass
import destiny.core.fengshui.Mountain
import destiny.core.fengshui.NorthType
import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * 坐山偏離該山中線多少度起，改用替卦（兼向）。各派說法不一：
 * - [DEG_3]：偏 3° 以上用替卦（中線左右各 3° 內用下卦）
 * - [DEG_4_5]：偏 4.5° 以上用替卦
 * - [NEVER]：一律下卦
 */
enum class ReplacementThreshold(val degree: Double?) {
  DEG_3(3.0),
  DEG_4_5(4.5),
  NEVER(null),
}

/** 山與山交界處，多寬算空亡（交界線左右各幾度） */
enum class VoidWidth(val degree: Double) {
  DEG_0_5(0.5),
  DEG_1(1.0),
  DEG_1_5(1.5),
}

/** 空亡的種類：同一卦內兩山交界為小空亡；兩卦交界為大空亡（出卦） */
enum class VoidKind {
  SMALL,
  GREAT,
}

/**
 * 玄空飛星由坐向起盤時，各派分歧的判準
 * @param north 坐向以磁北或正北量
 * @param replacement 何時用替卦
 * @param voidWidth 空亡的寬度
 */
@Serializable
data class XuanKongConfig(
  val north: NorthType = NorthType.MAGNETIC,
  val replacement: ReplacementThreshold = ReplacementThreshold.DEG_3,
  val voidWidth: VoidWidth = VoidWidth.DEG_1_5,
)

/**
 * 一個坐山度數的判讀
 * @param sitDegree 坐山度數（0 ≤ x < 360，量法依 [XuanKongConfig.north]）
 * @param sit 坐山（地盤正針）
 * @param offset 偏離 [sit] 中線多少度（-7.5..7.5；正值＝順時針，往下一山偏）
 * @param leaning 兼哪一山（[offset] 為 0 ⇒ null）
 * @param replacement 是否用替卦
 * @param void 是否落在空亡（null ＝ 不在）
 */
data class FacingReading(
  val sitDegree: Double,
  val sit: Mountain,
  val offset: Double,
  val leaning: Mountain?,
  val replacement: Boolean,
  val void: VoidKind?,
) {
  /** 向（坐山的對宮） */
  val facing: Mountain get() = sit.opposite

  /** 向的度數 */
  val facingDegree: Double get() = (sitDegree + 180.0) % 360.0

  /** 空亡時，交界另一邊的那一山（同樣的度數，另一邊的山也要看） */
  val neighbor: Mountain? get() = if (void != null) leaning else null
}

object XuanKongFacing {

  private val compass = EarthlyCompass()

  /** 某山中線的度數（子 0°、癸 15°…） */
  fun centerOf(m: Mountain): Double = m.index * 15.0

  /** 由坐山度數判讀：哪一山、兼哪一山、下卦或替卦、是否空亡 */
  fun read(sitDegree: Double, config: XuanKongConfig = XuanKongConfig()): FacingReading {
    val deg = ((sitDegree % 360.0) + 360.0) % 360.0
    val sit = compass.get(deg)
    val offset = (deg - centerOf(sit) + 540.0) % 360.0 - 180.0
    val leaning = when {
      offset > 0 -> Mountain.entries[Mountain.normalize(sit.index + 1)]
      offset < 0 -> Mountain.entries[Mountain.normalize(sit.index - 1)]
      else       -> null
    }
    val replacement = config.replacement.degree?.let { abs(offset) >= it } ?: false
    val void = leaning?.takeIf { abs(offset) >= 7.5 - config.voidWidth.degree }?.let {
      if (it.symbol == sit.symbol) VoidKind.SMALL else VoidKind.GREAT
    }
    return FacingReading(deg, sit, offset, leaning, replacement, void)
  }
}
