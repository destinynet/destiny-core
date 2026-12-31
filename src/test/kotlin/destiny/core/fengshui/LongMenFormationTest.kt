/**
 * Created by smallufo on 2026-12-29.
 */
package destiny.core.fengshui

import destiny.core.chinese.Branch
import destiny.core.iching.Symbol
import kotlin.test.Test
import kotlin.test.assertEquals

class LongMenFormationTest {

  /** 龍門八局收山出水定局表：坐｜先天 後天 天劫 地刑 案劫 賓 客 輔 庫池｜正曜 反曜 地曜｜內局｜外局｜財丁貴 */
  private val table = """
    乾 離艮震離巽坤兌坎艮 午亥寅 甲乙巽 巽 巽甲乙
    坎 兌坤巽坤離震乾艮坤 辰巳卯 巽丙丁 巽 巽丙乙
    艮 乾震離兌坤坎巽兌乾 寅午申 坤丙丁 坤 丁坤庚
    震 艮離乾坤兌巽坎坤壬 申寅亥 乾庚辛 乾 乾庚辛
    巽 坤兌坎兌乾離艮震坤 酉卯巳 壬癸乾 艮 乾壬癸
    離 震乾艮乾坎兌坤巽辛 亥申午 艮壬癸 辛 癸壬艮
    坤 坎巽震坎艮乾震兌巽 卯辰酉 甲乙艮 甲 乙甲艮
    兌 巽坎艮巽震艮離坤癸 巳酉辰 艮甲乙 甲 乙甲艮
  """.trimIndent().lines().map { it.split(' ') }

  private val columns = listOf(
    LongMenRole.先天, LongMenRole.後天, LongMenRole.天劫, LongMenRole.地刑, LongMenRole.案劫,
    LongMenRole.賓位, LongMenRole.客位, LongMenRole.輔卦,
  )

  @Test
  fun `八局逐格與定局表相同`() {
    assertEquals(Symbol.entries.map { it.name }.toSet(), table.map { it[0] }.toSet())
    table.forEach { (sit, palaces, spites, inner, outer, prosperous) ->
      val f = LongMenFormation.of(Symbol.valueOf(sit))
      assertEquals(palaces, columns.joinToString("") { f.roles.getValue(it).name } + f.pool.name, "坐$sit 宮位")
      assertEquals(spites, listOf(SpiteType.正, SpiteType.天, SpiteType.地).joinToString("") { f.spites.getValue(it).first().name }, "坐$sit 三曜")
      assertEquals(inner.toSet(), f.innerOutlets.joinToString("") { it.name }.toSet(), "坐$sit 內局")
      assertEquals(outer, f.outerOutlet.name, "坐$sit 外局")
      assertEquals(prosperous, f.prosperousOutlets.joinToString("") { it.name }, "坐$sit 財丁貴")
    }
  }

  @Test
  fun `坎卦兩個官鬼都列：坐坎的正曜、坐坤的反曜、坐兌的地曜是辰、戌，其餘各一個`() {
    val double = mapOf(Symbol.坎 to SpiteType.正, Symbol.坤 to SpiteType.天, Symbol.兌 to SpiteType.地)
    Symbol.entries.forEach { sit ->
      LongMenFormation.of(sit).spites.forEach { (type, branches) ->
        if (double[sit] == type) assertEquals(listOf(Branch.辰, Branch.戌), branches, "坐$sit $type")
        else assertEquals(1, branches.size, "坐$sit $type")
      }
    }
  }

  @Test
  fun `一宮可兼兩個名目；坐山那一宮沒有名目`() {
    val f = LongMenFormation.of(Symbol.乾)
    assertEquals(listOf(LongMenRole.先天, LongMenRole.地刑), f.rolesAt(Symbol.離))
    Symbol.entries.forEach { assertEquals(emptyList(), LongMenFormation.of(it).rolesAt(it)) }
  }

  private operator fun <T> List<T>.component6(): T = this[5]
}
