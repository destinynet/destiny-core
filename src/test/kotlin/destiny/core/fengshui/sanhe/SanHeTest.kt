/**
 * Created by smallufo on 2026-12-31.
 */
package destiny.core.fengshui.sanhe

import destiny.core.astrology.LunarStation
import destiny.core.astrology.Planet
import destiny.core.chinese.FiveElement
import destiny.core.fengshui.Mountain
import destiny.core.fengshui.MountainPlate
import destiny.core.fengshui.SealedMnt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SanHeTest {

  private fun mountains(s: String): Set<Mountain> = s.map { Mountain.valueOf(it.toString()) }.toSet()
  private fun degreeOf(m: Mountain) = m.index * 15.0
  private fun of(sit: Mountain, config: SanHeConfig = SanHeConfig()) = SanHe.compute(sit, degreeOf(sit), config)
  private fun SanHeFormation.sand(s: Sand) = sands.filterValues { it == s }.keys
  private fun SanHeFormation.water(name: String) = waters.filterValues { it.nameKey == name }.keys

  @Test
  fun `宿度五行：與二十八宿的七政一致（子午卯酉各對日、月兩宿）`() {
    val stations = "子虛危 癸女 丑牛 艮斗 寅箕 甲尾 卯心房 乙氐 辰亢 巽角 巳軫 丙翼 午張星 丁柳 未鬼 坤井 申參 庚觜 酉畢昴 辛胃 戌婁 乾奎 亥壁 壬室"
      .split(" ").associate { Mountain.valueOf(it.take(1)) to it.drop(1) }
    assertEquals(28, stations.values.sumOf { it.length })
    val elements = mapOf(
      Planet.SUN to FiveElement.火, Planet.MOON to FiveElement.火, Planet.MARS to FiveElement.火, Planet.JUPITER to FiveElement.木,
      Planet.VENUS to FiveElement.金, Planet.SATURN to FiveElement.土, Planet.MERCURY to FiveElement.水,
    )
    Mountain.entries.forEach { m ->
      stations.getValue(m).forEach { c ->
        val station = LunarStation.values.single { it.nameKey == "LunarStation.$c" }
        assertEquals(elements[station.planet], m.stationElement, "$m $c")
      }
    }
  }

  @Test
  fun `雙山：四局各六山`() {
    val byElement = Mountain.entries.groupBy { it.trineElement }.mapValues { it.value.toSet() }
    assertEquals(mapOf(
      FiveElement.水 to mountains("坤申壬子乙辰"),
      FiveElement.木 to mountains("乾亥甲卯丁未"),
      FiveElement.火 to mountains("艮寅丙午辛戌"),
      FiveElement.金 to mountains("巽巳庚酉癸丑"),
    ), byElement)
  }

  @Test
  fun `消砂：坐子、坐巽`() {
    of(Mountain.子).let {
      assertEquals(mountains("乾坤艮巽"), it.sand(Sand.生))
      assertEquals(mountains("甲庚丙壬子午卯酉"), it.sand(Sand.旺))
      assertEquals(mountains("辰戌丑未"), it.sand(Sand.奴))
      assertEquals(mountains("寅申巳亥"), it.sand(Sand.煞))
      assertEquals(mountains("乙辛丁癸"), it.sand(Sand.洩))
    }
    of(Mountain.巽).let {
      assertEquals(mountains("寅申巳亥"), it.sand(Sand.生))
      assertEquals(mountains("乾坤艮巽"), it.sand(Sand.旺))
      assertEquals(mountains("乙辛丁癸"), it.sand(Sand.奴))
      assertEquals(mountains("辰戌丑未"), it.sand(Sand.煞))
      assertEquals(mountains("甲庚丙壬子午卯酉"), it.sand(Sand.洩))
    }
  }

  @Test
  fun `消砂以人盤的坐山為我：坐巽 137度3 在人盤是巳，屬水`() {
    val f = SanHe.compute(Mountain.巽, 137.3, SanHeConfig(SandSelf.HUMAN_PLATE))
    assertEquals(Mountain.巳, f.sandSelf)
    assertEquals(mountains("辰戌丑未"), f.sand(Sand.生))
  }

  @Test
  fun `納水：向乾是木局，長生在乾亥，順排`() {
    val f = of(Mountain.巽)
    assertEquals(FiveElement.木, f.waterElement)
    listOf("長生" to "乾亥", "沐浴" to "壬子", "冠帶" to "癸丑", "臨官" to "艮寅", "帝旺" to "甲卯", "衰" to "乙辰",
           "病" to "巽巳", "死" to "丙午", "墓" to "丁未", "絕" to "坤申", "胎" to "庚酉", "養" to "辛戌")
      .forEach { (star, m) -> assertEquals(mountains(m), f.water(star), star) }
  }

  @Test
  fun `納水：四局的長生與墓庫`() {
    mapOf("水" to ("坤申" to "乙辰"), "木" to ("乾亥" to "丁未"), "火" to ("艮寅" to "辛戌"), "金" to ("巽巳" to "癸丑")).forEach { (e, v) ->
      Mountain.entries.map(::of).filter { it.waterElement.name == e }.also { assertEquals(6, it.size) }.forEach {
        assertEquals(mountains(v.first), it.water("長生"))
        assertEquals(mountains(v.second), it.water("墓"))
      }
    }
  }

  @Test
  fun `黃泉：八干四維向互忌，地支向沒有；甲庚丙壬向的黃泉在臨官，乙辛丁癸向在絕`() {
    assertEquals(mountains("坤"), SanHe.yellowSpringsOf(Mountain.庚))
    assertEquals(mountains("坤"), SanHe.yellowSpringsOf(Mountain.丁))
    assertEquals(mountains("巽"), SanHe.yellowSpringsOf(Mountain.乙))
    assertEquals(mountains("艮"), SanHe.yellowSpringsOf(Mountain.癸))
    assertEquals(mountains("辛壬"), SanHe.yellowSpringsOf(Mountain.乾))
    Mountain.entries.forEach { a ->
      val springs = SanHe.yellowSpringsOf(a)
      assertEquals(a.mnt is SealedMnt.MntBranch, springs.isEmpty(), a.name)
      springs.forEach { assertTrue(a in SanHe.yellowSpringsOf(it)) }
    }
    fun starsAtSpring(facings: String) = mountains(facings).map { of(it.opposite) }.flatMap { f -> f.yellowSprings.map { f.waters.getValue(it).nameKey } }.toSet()
    assertEquals(setOf("臨官"), starsAtSpring("甲庚丙壬"))
    assertEquals(setOf("絕"), starsAtSpring("乙辛丁癸"))
  }

  @Test
  fun `三盤讀數：地盤的正中是人盤、天盤的交界`() {
    val f = SanHe.compute(Mountain.巽, 137.3)
    assertEquals(listOf(Mountain.乾, Mountain.亥, Mountain.乾), f.facingPlates.map { it.mountain })
    assertEquals(listOf(Mountain.巽, Mountain.巳, Mountain.巽), f.sitPlates.map { it.mountain })
    assertTrue(f.facingPlates.all { it.neighbor == null })

    // 正子：0° 與它兩側
    listOf(0.0, 360.0, 0.4, 359.6).forEach { d ->
      assertNull(PlateReading.of(MountainPlate.EARTH, d).neighbor)
      fun both(p: MountainPlate) = PlateReading.of(p, d).let { setOf(it.mountain, it.neighbor) }
      assertEquals(setOf(Mountain.子, Mountain.癸), both(MountainPlate.HUMAN).filterNotNull().toSet(), "$d")
      assertEquals(setOf(Mountain.壬, Mountain.子), both(MountainPlate.HEAVEN).filterNotNull().toSet(), "$d")
    }
  }
}
