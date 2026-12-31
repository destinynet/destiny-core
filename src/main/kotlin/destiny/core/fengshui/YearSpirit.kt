/**
 * Created by smallufo on 2026-12-31.
 */
package destiny.core.fengshui

import destiny.core.chinese.Branch
import destiny.core.chinese.ziwei.StarGeneralFront
import kotlinx.serialization.Serializable

/**
 * 以年支定方位的神煞，落在二十四山的哪幾山。傳統上這幾方忌動土、修造。
 * （九星盤上以八方計的凶方是另一套：[destiny.core.fengshui.sanyuan.DirectionHazard]）
 */
@Serializable
enum class YearSpirit {
  /**
   * 三殺：年支三合局對面那一方的劫煞、災煞、歲煞。
   * 連同夾在三支之間的兩個天干（夾煞），共五山 75°：午年 ⇒ 亥壬子癸丑
   */
  三殺,

  /** 太歲：年支所在 */
  太歲,

  /** 歲破：太歲的對面。子午卯酉年落在三殺的正中 */
  歲破;

  /** 順時針 */
  fun mountainsOf(yearBranch: Branch): List<Mountain> = when (this) {
    太歲 -> listOf(yearBranch.mountain)
    歲破 -> listOf(yearBranch.mountain.opposite)
    三殺 -> {
      val middle = StarGeneralFront.starFuncMap.getValue(StarGeneralFront.災煞)(yearBranch).mountain
      (-2..2).map { Mountain.entries[Mountain.normalize(middle.index + it)] }
    }
  }
}

/** 地支在二十四山裡的那一山 */
private val Branch.mountain: Mountain
  get() = Mountain.entries.first { (it.mnt as? SealedMnt.MntBranch)?.branch == this }
