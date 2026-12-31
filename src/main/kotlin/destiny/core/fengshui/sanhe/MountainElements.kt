/**
 * Created by smallufo on 2026-12-31.
 */
package destiny.core.fengshui.sanhe

import destiny.core.chinese.Branch
import destiny.core.chinese.FiveElement
import destiny.core.chinese.Stem
import destiny.core.chinese.trilogy
import destiny.core.fengshui.Mountain
import destiny.core.fengshui.SealedMnt

/**
 * 二十四山的宿度五行（消砂用）：山所對二十八宿的七政五行，日、月併入火。
 * 四維卦屬木；甲庚丙壬與子午卯酉屬火；乙辛丁癸屬土；辰戌丑未屬金；寅申巳亥屬水。
 *
 * 與干支本身的五行、[Mountain.symbol] 的方位歸卦、納甲歸卦都是兩回事。
 */
val Mountain.stationElement: FiveElement
  get() = when (val m = mnt) {
    is SealedMnt.MntSymbol -> FiveElement.木
    is SealedMnt.MntStem   -> when (m.stem) {
      Stem.甲, Stem.庚, Stem.丙, Stem.壬 -> FiveElement.火
      Stem.乙, Stem.辛, Stem.丁, Stem.癸 -> FiveElement.土
      Stem.戊, Stem.己                 -> error("二十四山沒有 ${m.stem}")
    }
    is SealedMnt.MntBranch -> when (m.branch) {
      Branch.子, Branch.午, Branch.卯, Branch.酉 -> FiveElement.火
      Branch.辰, Branch.戌, Branch.丑, Branch.未 -> FiveElement.金
      Branch.寅, Branch.申, Branch.巳, Branch.亥 -> FiveElement.水
    }
  }

/** 雙山：天干、四維卦與順時針的下一個地支同組（壬子、癸丑、艮寅、甲卯…乾亥）；地支山是它自己 */
val Mountain.pairedBranch: Branch
  get() = ((mnt as? SealedMnt.MntBranch) ?: Mountain.entries[Mountain.normalize(index + 1)].mnt as SealedMnt.MntBranch).branch

/** 雙山三合五行（納水用）：[pairedBranch] 所屬的三合局 */
val Mountain.trineElement: FiveElement get() = pairedBranch.trilogy()
