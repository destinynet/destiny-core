/**
 * Created by smallufo on 2026-12-29.
 */
package destiny.core.fengshui

import destiny.core.chinese.FiveElement
import destiny.core.chinese.Stem
import destiny.core.chinese.trilogy
import destiny.core.iching.Symbol

/**
 * 二十四山的納甲歸卦：四維卦歸本卦；天干依納甲（乾甲、坤乙、艮丙、兌丁、震庚、巽辛、離壬、坎癸）；
 * 地支依三合歸四正卦（申子辰歸坎、亥卯未歸震、寅午戌歸離、巳酉丑歸兌）。
 *
 * 與 [Mountain.symbol]（一卦管三山，依方位）是兩回事。
 */
val Mountain.stemAssignedSymbol: Symbol
  get() = when (val m = mnt) {
    is SealedMnt.MntSymbol -> m.symbol
    is SealedMnt.MntStem   -> when (m.stem) {
      Stem.甲 -> Symbol.乾
      Stem.乙 -> Symbol.坤
      Stem.丙 -> Symbol.艮
      Stem.丁 -> Symbol.兌
      Stem.庚 -> Symbol.震
      Stem.辛 -> Symbol.巽
      Stem.壬 -> Symbol.離
      Stem.癸 -> Symbol.坎
      Stem.戊, Stem.己 -> error("二十四山沒有 ${m.stem}")
    }
    is SealedMnt.MntBranch -> when (m.branch.trilogy()) {
      FiveElement.水 -> Symbol.坎
      FiveElement.木 -> Symbol.震
      FiveElement.火 -> Symbol.離
      FiveElement.金 -> Symbol.兌
      FiveElement.土 -> error("三合沒有土局：${m.branch}")
    }
  }

/**
 * 輔星水法的八個星（左輔右弼合為一個），照翻卦的順序。
 * @param line 由前一星的卦變第幾爻（1 下、2 中、3 上）得到這一星的卦；輔是本卦，不變
 * @param auspicious 吉星（輔、武、貪、巨）；其餘（破、廉、祿、文）是凶星
 */
enum class FuXing(val line: Int?, val auspicious: Boolean) {
  輔(null, true),
  武(2, true),
  破(1, false),
  廉(2, false),
  貪(3, true),
  巨(2, true),
  祿(1, false),
  文(2, false),
}

/**
 * 輔星水法：以向首的納甲卦（[Mountain.stemAssignedSymbol]）為本卦起輔，依序變中、下、中、上、中、下、中爻，
 * 得武、破、廉、貪、巨、祿、文；每一山的星，看它的納甲歸哪一卦。
 *
 * 向以地盤正針量，來去水以天盤縫針量。
 */
object FuXingWater {

  /** 向首的納甲卦 → 各卦的星 */
  fun starsOf(facing: Symbol): Map<Symbol, FuXing> {
    val lines = BooleanArray(3) { facing.getBooleanValue(it + 1) }
    return FuXing.entries.associateBy { star ->
      star.line?.let { lines[it - 1] = !lines[it - 1] }
      Symbol.getSymbol(*lines)
    }
  }

  /** 向首（地盤）、水的方位（天盤）→ 星 */
  fun star(facing: Mountain, water: Mountain): FuXing =
    starsOf(facing.stemAssignedSymbol).getValue(water.stemAssignedSymbol)
}
