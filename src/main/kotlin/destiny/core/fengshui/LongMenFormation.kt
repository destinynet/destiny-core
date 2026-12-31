/**
 * Created by smallufo on 2026-12-29.
 */
package destiny.core.fengshui

import destiny.core.chinese.Branch
import destiny.core.iching.Symbol
import destiny.core.iching.SymbolAcquired
import destiny.core.iching.SymbolPositions
import destiny.core.iching.divine.SettingsGingFang

/** 先後天水法裡，八個宮位各自的名目 */
enum class LongMenRole {
  先天, 後天, 賓位, 客位, 輔卦, 天劫, 地刑, 案劫
}

/**
 * 先後天水法（龍門八局、乾坤國寶）：以坐山所屬的卦 [sit] 立局，定出各宮的名目、三曜煞與出水口。
 * 宮位一律是後天八卦的方位。
 *
 * 可以推演的：
 * - **先天、後天**：坐卦在先天圖上的方位，即先天位；坐卦的後天方位上，先天圖所排的卦，即後天位。
 * - **案劫**：向首（坐的對宮）。**賓位、客位**：向首那一卦的先天位、後天位。
 * - **天劫、地刑**：向首左右兩宮。坐兌、乾、坎、艮，天劫在向首的逆時針側；坐震、巽、離、坤，在順時針側；另一側是地刑。
 * - **輔卦**：扣掉坐、向、先天、後天、賓、客之後剩兩宮，取離天劫較遠的那一宮。
 * - **三曜煞**：納甲官鬼爻，見 [TriSpites]（坎卦有辰、戌兩個官鬼，都列；口訣「坎龍」與通行的定局表只取辰）。
 * - **內局出水口**：向首與天劫兩宮裡，不屬地支的山（天干與四維卦）。
 *
 * 天劫的左右與輔卦的取捨，是由通行的定局表歸納出來的規律（八局全部吻合），不是典籍的原文。
 *
 * [pool]、[outerOutlet]、[prosperousOutlets] 找不到一致的規律，照定局表列出；各家傳本可能不同。
 */
class LongMenFormation private constructor(val sit: Symbol) {

  /** 向首的卦 */
  val facing: Symbol = SymbolAcquired.getOppositeSymbol(sit)

  /** 每個名目落在哪一宮；一宮可以兼兩個名目 */
  val roles: Map<LongMenRole, Symbol> = run {
    val clockwise = SymbolAcquired.getClockwiseSymbol(facing)
    val counterClockwise = SymbolAcquired.getCounterClockwiseSymbol(facing)
    val (heavenRob, earthPunish) = when (sit) {
      Symbol.兌, Symbol.乾, Symbol.坎, Symbol.艮 -> counterClockwise to clockwise
      Symbol.震, Symbol.巽, Symbol.離, Symbol.坤 -> clockwise to counterClockwise
    }
    val main = mapOf(
      LongMenRole.先天 to SymbolPositions.congenitalToAcquired(sit),
      LongMenRole.後天 to SymbolPositions.acquiredToCongenital(sit),
      LongMenRole.賓位 to SymbolPositions.congenitalToAcquired(facing),
      LongMenRole.客位 to SymbolPositions.acquiredToCongenital(facing),
    )
    val assistant = (Symbol.entries - main.values.toSet() - sit - facing).maxBy { distance(it, heavenRob) }
    main + mapOf(
      LongMenRole.輔卦 to assistant,
      LongMenRole.天劫 to heavenRob,
      LongMenRole.地刑 to earthPunish,
      LongMenRole.案劫 to facing,
    )
  }

  /** 三曜煞：正曜、反曜（先天位的曜，[SpiteType.天]）、地曜。由坎卦來的有兩個，口訣取的那一個（辰）在前 */
  val spites: Map<SpiteType, List<Branch>> = SpiteType.entries.associateWith { TriSpites.getSpites(sit, it, SettingsGingFang()) }

  /** 內局出水口，自北順時針 */
  val innerOutlets: List<Mountain> =
    Mountain.entries.filter { (it.symbol == facing || it.symbol == roles.getValue(LongMenRole.天劫)) && it.mnt !is SealedMnt.MntBranch }

  /** 庫池（照表）：四維卦指整宮，天干指那一山 */
  val pool: Mountain get() = TABLE.getValue(sit).pool

  /** 正竅外局出水（照表） */
  val outerOutlet: Mountain get() = TABLE.getValue(sit).outer

  /** 財丁貴水口（照表） */
  val prosperousOutlets: List<Mountain> get() = TABLE.getValue(sit).prosperous

  /** 某一宮的名目（可能沒有，也可能兩個），依 [LongMenRole] 的順序 */
  fun rolesAt(palace: Symbol): List<LongMenRole> = LongMenRole.entries.filter { roles[it] == palace }

  private class Row(val pool: Mountain, val outer: Mountain, val prosperous: List<Mountain>)

  companion object {
    private val TABLE: Map<Symbol, Row> = mapOf(
      Symbol.乾 to Row(Mountain.艮, Mountain.巽, listOf(Mountain.巽, Mountain.甲, Mountain.乙)),
      Symbol.坎 to Row(Mountain.坤, Mountain.巽, listOf(Mountain.巽, Mountain.丙, Mountain.乙)),
      Symbol.艮 to Row(Mountain.乾, Mountain.坤, listOf(Mountain.丁, Mountain.坤, Mountain.庚)),
      Symbol.震 to Row(Mountain.壬, Mountain.乾, listOf(Mountain.乾, Mountain.庚, Mountain.辛)),
      Symbol.巽 to Row(Mountain.坤, Mountain.艮, listOf(Mountain.乾, Mountain.壬, Mountain.癸)),
      Symbol.離 to Row(Mountain.辛, Mountain.辛, listOf(Mountain.癸, Mountain.壬, Mountain.艮)),
      Symbol.坤 to Row(Mountain.巽, Mountain.甲, listOf(Mountain.乙, Mountain.甲, Mountain.艮)),
      Symbol.兌 to Row(Mountain.癸, Mountain.甲, listOf(Mountain.乙, Mountain.甲, Mountain.艮)),
    )

    private val ALL: Map<Symbol, LongMenFormation> by lazy { Symbol.entries.associateWith { LongMenFormation(it) } }

    /** @param sit 坐山所屬的後天卦（[Mountain.symbol]） */
    fun of(sit: Symbol): LongMenFormation = ALL.getValue(sit)

    /** 兩宮在圓周上隔幾宮（0–4） */
    private fun distance(a: Symbol, b: Symbol): Int {
      val d = (a.direction8.ordinal - b.direction8.ordinal).mod(8)
      return minOf(d, 8 - d)
    }
  }
}
