/**
 * Created by smallufo on 2026-12-07.
 */
package destiny.core.fengshui

import destiny.core.fengshui.sanyuan.NineStar
import destiny.core.iching.Symbol
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CompassRingsDtoTest {

  @Test
  fun `預設：地盤、度數、刻度三圈`() {
    val rings = CompassRingsDto.of().rings
    assertEquals(listOf("earth", "degrees", "ticks"), rings.map { it.id })
    assertEquals(listOf(CompassLayer.PLATE, CompassLayer.SCALE, CompassLayer.SCALE), rings.map { it.layer })
  }

  @Test
  fun `地盤：子山正中在 0 度，跨過 0 度的格子中心算得對；午在 180`() {
    val earth = CompassRingsDto.of().rings.first()
    assertEquals(24, earth.cells.size)
    val zi = earth.cells.first { it.label == "子" }
    assertEquals(352.5 to 7.5, zi.start to zi.end)
    assertEquals(0.0, zi.center)
    assertEquals(180.0, earth.cells.first { it.label == "午" }.center)
    assertEquals(90.0, earth.cells.first { it.label == "卯" }.center)
  }

  @Test
  fun `三盤：一樣寬，人盤逆時針半山、天盤順時針半山`() {
    val rings = CompassRingsDto.of(MountainPlate.entries).rings
    assertEquals(listOf("earth", "human", "heaven", "degrees", "ticks"), rings.map { it.id })
    assertEquals(1, rings.take(3).map { it.width }.toSet().size)
    fun zi(i: Int) = rings[i].cells.first { it.label == "子" }.center
    assertEquals(352.5, zi(1))
    assertEquals(7.5, zi(2))
  }

  @Test
  fun `流年紫白：丙午年一白入中，五黃在南、二黑在西北，八格對齊三山`() {
    val ring = CompassRingsDto.yearStars(NineStar.貪狼).rings.single()
    val earth = CompassRingsDto.of().rings
    fun at(degree: Double) = ring.cells.single { it.center == degree }.let { it.label to it.tone }
    assertEquals(
      listOf("六白" to null, "四綠" to null, "八白" to CompassTone.GOOD, "九紫" to CompassTone.GOOD,
        "五黃" to CompassTone.BAD, "七赤" to null, "三碧" to null, "二黑" to CompassTone.BAD),
      (0 until 360 step 45).map { at(it.toDouble()) },
    )
    val south = ring.cells.single { it.center == 180.0 }
    assertEquals(earth[0].cells.single { it.label == "丙" }.start, south.start)
    assertEquals(earth[0].cells.single { it.label == "丁" }.end, south.end)
  }

  @Test
  fun `年支神煞：底色對齊地盤的山；午年三殺五山相連 75 度，歲破蓋在三殺上面`() {
    val ring = CompassRingsDto.yearSpirits(destiny.core.chinese.Branch.午).rings.single()
    val earth = CompassRingsDto.of().rings.first()
    assertEquals(earth.id, ring.on)
    assertEquals(List(5) { YearSpirit.三殺 } + YearSpirit.太歲 + YearSpirit.歲破, ring.cells.map { it.spirit })
    val sha = ring.cells.take(5)
    assertEquals(322.5 to 37.5, sha.first().start to sha.last().end)
    sha.zipWithNext().forEach { (a, b) -> assertEquals(a.end, b.start) }
    assertEquals(listOf(180.0, 0.0), ring.cells.drop(5).map { it.center })
    assertTrue(ring.cells.all { it.label.isEmpty() })
  }

  @Test
  fun `度數圈：每 10 度一個數字，0 在正上方`() {
    val degrees = CompassRingsDto.of().rings.first { it.id == "degrees" }
    assertEquals(36, degrees.cells.size)
    assertEquals(0.0, degrees.cells.first { it.label == "0" }.center)
    assertEquals(350.0, degrees.cells.first { it.label == "350" }.center)
  }

  @Test
  fun `每一種羅盤都有地盤可以墊神煞；不疊別的圈時都放得進 0_35（中央留半徑的一半、外面是度數與刻度）`() {
    val variants = Symbol.entries.flatMap { listOf(CompassRingsDto.longMenOuter().rings + CompassRingsDto.longMenInner(it).rings, CompassRingsDto.fuXingPlates().rings + CompassRingsDto.fuXingStars(it).rings) }
    (variants + listOf(CompassRingsDto.of().rings, CompassRingsDto.of(MountainPlate.entries).rings)).forEach { rings ->
      assertEquals(1, rings.count { it.id == "earth" })
      val (scale, others) = rings.partition { it.layer == CompassLayer.SCALE }
      assertEquals(0.15, scale.sumOf { it.width }, 1e-9)
      assertTrue(others.sumOf { it.width } <= 0.35 + 1e-9)
      assertTrue(others.all { it.width > 0 })
    }
  }

  @Test
  fun `先後天水法：坐乾的名目、曜與水口在對的方位`() {
    val inner = CompassRingsDto.longMenInner(Symbol.乾).rings
    assertEquals(listOf("palaces", "marks"), inner.map { it.id })
    assertTrue(inner.all { it.layer == CompassLayer.PALACE })
    assertTrue(inner[1].cells.all { it.mark?.name == it.label })
    fun at(ring: Int, degree: Double) = inner[ring].cells.firstOrNull { it.center == degree }?.label
    assertEquals("坐", at(0, 315.0))
    assertEquals("案劫", at(0, 135.0))
    assertEquals("先天·地刑", at(0, 180.0))
    assertEquals("後天", at(0, 45.0))
    assertEquals("正曜", at(1, 180.0))
    assertEquals("反曜", at(1, 330.0))
    assertEquals("地曜", at(1, 60.0))
    assertEquals("水口", at(1, 135.0))
    // 坐坎：辰、戌都標正曜
    val kan = CompassRingsDto.longMenInner(Symbol.坎).rings[1].cells
    assertEquals(listOf(120.0, 300.0), kan.filter { it.label == "正曜" }.map { it.center })
    // 每一局：三曜、內局水口都畫得出來，不互相蓋掉
    Symbol.entries.forEach { s ->
      assertEquals(LongMenFormation.of(s).run { spites.values.sumOf { it.size } + innerOutlets.size }, CompassRingsDto.longMenInner(s).rings[1].cells.size)
    }
  }

  @Test
  fun `先後天水法：沒有坐向時是先天、後天八卦`() {
    val (congenital, acquired) = CompassRingsDto.longMenInner(null).rings
    assertEquals("先天乾", congenital.cells.first { it.center == 180.0 }.label)
    assertEquals("後天離", acquired.cells.first { it.center == 180.0 }.label)
  }

  @Test
  fun `輔星水法：星在兩盤外面；星對齊天盤並分吉凶`() {
    val stars = CompassRingsDto.fuXingStars(Symbol.坤).rings.single()
    val all = (CompassRingsDto.fuXingPlates().rings + stars).sortedBy { it.layer }
    assertEquals(listOf("earth", "heaven", "stars", "degrees", "ticks"), all.map { it.id })
    // 天盤的卯：正中在 97.5
    val mao = stars.cells.first { it.center == 97.5 }
    assertEquals("廉" to CompassTone.BAD, mao.label to mao.tone)
    val zi = stars.cells.first { it.center == 7.5 }
    assertEquals("武" to CompassTone.GOOD, zi.label to zi.tone)
  }

  @Test
  fun `至少要一個盤`() {
    assertFailsWith<IllegalArgumentException> { CompassRingsDto.of(emptyList()) }
  }
}
