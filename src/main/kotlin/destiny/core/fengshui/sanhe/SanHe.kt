/**
 * Created by smallufo on 2026-12-31.
 */
package destiny.core.fengshui.sanhe

import destiny.core.Gender
import destiny.core.chinese.FiveElement
import destiny.core.chinese.YinYang
import destiny.core.chinese.ziwei.StarLongevity
import destiny.core.fengshui.Mountain
import destiny.core.fengshui.MountainPlate
import kotlinx.serialization.Serializable

/**
 * 砂（某一方的山峰）對坐山的關係：生我者生、同我者旺、我剋者奴（財）、剋我者煞、我生者洩。
 * @param auspicious 這一方宜有山；否則忌高大
 */
enum class Sand(val auspicious: Boolean) {
  生(true),
  旺(true),
  奴(true),
  煞(false),
  洩(false);

  companion object {
    /** @param self 坐山的五行、[other] 砂的五行 */
    fun of(self: FiveElement, other: FiveElement): Sand = when {
      other.isProducingTo(self) -> 生
      other.isSame(self)        -> 旺
      self.isDominatorOf(other) -> 奴
      other.isDominatorOf(self) -> 煞
      else                      -> 洩
    }
  }
}

/** 消砂時，坐山的五行看哪一盤 */
enum class SandSelf {
  /** 地盤（正針）的山名。人盤與地盤差半山，地盤的正中線就是人盤的交界，所以坐向越正，人盤的讀數越不穩定 */
  EARTH_NAME,

  /** 坐山度數在人盤（中針）上的那一山 */
  HUMAN_PLATE,
}

@Serializable
data class SanHeConfig(val sandSelf: SandSelf = SandSelf.EARTH_NAME)

/**
 * 一個度數在某一盤的讀數
 * @param neighbor 離這一盤的交界不到 [NEAR] 度時，交界另一邊的山；否則 null
 */
data class PlateReading(val plate: MountainPlate, val mountain: Mountain, val neighbor: Mountain?) {
  companion object {
    /** 離交界幾度內要兩邊都看 */
    const val NEAR = 1.5

    fun of(plate: MountainPlate, degree: Double): PlateReading {
      val d = degree.mod(360.0)
      val m = plate.compass.get(d)
      // 離這一山起點幾度：0（含）..15（不含）
      val into = (d - plate.compass.getStartDegree(m)).mod(360.0)
      val step = when {
        into < NEAR                              -> -1
        into > plate.compass.stepDegree - NEAR -> 1
        else                                     -> 0
      }
      return PlateReading(plate, m, if (step == 0) null else Mountain.entries[Mountain.normalize(m.index + step)])
    }
  }
}

/**
 * 三合派對一個坐向的判斷
 * @param sit 坐山（地盤）
 * @param sandSelf 消砂時當作「我」的那一山（依 [SanHeConfig.sandSelf]）
 * @param sands 人盤（中針）二十四山 → 砂
 * @param waters 天盤（縫針）二十四山 → 十二長生；雙山同組的兩山相同
 * @param yellowSprings 黃泉方（天盤）；向是地支山的沒有
 */
data class SanHeFormation(
  val sit: Mountain,
  val sitPlates: List<PlateReading>,
  val facingPlates: List<PlateReading>,
  val sandSelf: Mountain,
  val sands: Map<Mountain, Sand>,
  val waters: Map<Mountain, StarLongevity>,
  val yellowSprings: Set<Mountain>,
) {
  val facing: Mountain get() = sit.opposite

  /** 向的三合局 */
  val waterElement: FiveElement get() = facing.trineElement
}

/** 三合派：正針（地盤）立向、中針（人盤）消砂、縫針（天盤）納水 */
interface ISanHe {
  /**
   * @param sit 坐山（地盤）。壓在兩山交界時，另一邊的山由呼叫端再算一次
   * @param sitDegree 坐山度數：三盤的讀數與 [SandSelf.HUMAN_PLATE] 用
   */
  fun compute(sit: Mountain, sitDegree: Double, config: SanHeConfig = SanHeConfig()): SanHeFormation
}

/**
 * - 消砂：二十四山與坐山的 [stationElement] 相比（[Sand]）。
 * - 納水：由**向**的雙山五行（[trineElement]）定局，水申、木亥、金巳、火寅起長生，一律順排。
 *   另有左水倒右順排、右水倒左逆排，以及由水口定局的說法；那些要知道來去水。
 * - 黃泉：「庚丁坤上是黃泉，乙丙須防巽水先，甲癸向中憂見艮，辛壬水路怕當乾」，反過來四維向也忌那兩干。
 *   甲庚丙壬四向的黃泉方正好是臨官位；該收該放，各家說法相反，這裡只給方位。
 */
object SanHe : ISanHe {

  override fun compute(sit: Mountain, sitDegree: Double, config: SanHeConfig): SanHeFormation {
    val self = when (config.sandSelf) {
      SandSelf.EARTH_NAME  -> sit
      SandSelf.HUMAN_PLATE -> MountainPlate.HUMAN.compass.get(sitDegree.mod(360.0))
    }
    return SanHeFormation(
      sit = sit,
      sitPlates = MountainPlate.entries.map { PlateReading.of(it, sitDegree) },
      facingPlates = MountainPlate.entries.map { PlateReading.of(it, sitDegree + 180.0) },
      sandSelf = self,
      sands = Mountain.entries.associateWith { Sand.of(self.stationElement, it.stationElement) },
      waters = watersOf(sit.opposite.trineElement),
      yellowSprings = yellowSpringsOf(sit.opposite),
    )
  }

  private fun watersOf(element: FiveElement): Map<Mountain, StarLongevity> {
    // 陽男＝順行；借它的「長生起於哪一支」
    val head = StarLongevity.fun長生(element, Gender.M, YinYang.陽)
    return Mountain.entries.associateWith { StarLongevity.values[it.pairedBranch.getAheadOf(head)] }
  }

  private val SPRINGS: Map<Mountain, Set<Mountain>> = listOf(
    Mountain.坤 to setOf(Mountain.庚, Mountain.丁),
    Mountain.巽 to setOf(Mountain.乙, Mountain.丙),
    Mountain.艮 to setOf(Mountain.甲, Mountain.癸),
    Mountain.乾 to setOf(Mountain.辛, Mountain.壬),
  ).flatMap { (corner, stems) -> listOf(corner to stems) + stems.map { it to setOf(corner) } }.toMap()

  /** @param facing 向（地盤）；地支向 ⇒ 空的 */
  fun yellowSpringsOf(facing: Mountain): Set<Mountain> = SPRINGS[facing].orEmpty()
}
