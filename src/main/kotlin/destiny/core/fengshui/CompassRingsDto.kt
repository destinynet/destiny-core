/**
 * Created by smallufo on 2026-12-07.
 */
package destiny.core.fengshui

import destiny.core.chinese.Branch
import destiny.core.fengshui.sanyuan.NineStar
import destiny.core.fengshui.sanyuan.NineStarFunctions
import destiny.core.iching.Symbol
import destiny.core.iching.SymbolPositions
import kotlinx.serialization.Serializable

/** 二十四山的三個盤：同一組山名，起點各差半山（7.5°） */
enum class MountainPlate(val compass: AbstractMountainCompass) {
  /** 地盤正針：子山正中在 0° */
  EARTH(EarthlyCompass()),

  /** 人盤中針：比地盤逆時針半山 */
  HUMAN(HumanCompass()),

  /** 天盤縫針：比地盤順時針半山 */
  HEAVEN(HeavenlyCompass()),
}

/**
 * 給向量 renderer 的羅盤：由內而外的幾圈，方位全部算好（哪一格從幾度到幾度、寫什麼字）。renderer 只照著畫，不推導任何方位。
 *
 * 角度一律是**盤面上**的度數：0° 在上、順時針。正北盤直接畫；磁北盤由 renderer 把整個盤轉一個磁偏角。
 *
 * 圈與圈互不認得：每一圈只說自己屬於哪一層（[CompassRingDto.layer]）、想要多寬（[CompassRingDto.width]），
 * 半徑由 renderer 排。所以任何一種羅盤都可以再疊別的圈（[yearStars]）：放得下就照想要的寬度，放不下一起縮。
 */
@Serializable
data class CompassRingsDto(val rings: List<CompassRingDto>) {

  companion object {
    /** 山名圈想要的寬度（外圈半徑的比例）：只有一盤時、三盤時每一盤、先後天水法（裡面還有兩圈）、輔星水法（外面還有一圈） */
    private const val SINGLE_PLATE = 0.20
    private const val PLATE_OF_THREE = 0.35 / 3
    private const val LONG_MEN_PLATE = 0.13
    private const val FU_XING_PLATE = 0.115

    /**
     * @param plates 要畫的山盤，由內而外（至少一個）。外面固定接「每 10° 的度數」與「每 1° 的刻度」兩圈
     * @param plateWidth 每一盤想要的寬度
     */
    fun of(
      plates: List<MountainPlate> = listOf(MountainPlate.EARTH),
      plateWidth: Double = if (plates.size == 1) SINGLE_PLATE else PLATE_OF_THREE,
    ): CompassRingsDto {
      require(plates.isNotEmpty()) { "at least one plate" }
      val mountains = plates.map { plate ->
        CompassRingDto(
          id = plate.ringId,
          layer = CompassLayer.PLATE,
          width = plateWidth,
          cells = Mountain.entries.map { m -> CompassCellDto.of(plate.compass.getStartDegree(m), plate.compass.getEndDegree(m), m.name) },
          dividers = true,
        )
      }
      val degrees = CompassRingDto(
        id = "degrees",
        layer = CompassLayer.SCALE,
        width = 0.10,
        cells = (0 until 360 step 10).map { d -> CompassCellDto.of((d - 5.0).mod(360.0), d + 5.0, d.toString()) },
      )
      val ticks = CompassRingDto(id = "ticks", layer = CompassLayer.SCALE, width = 0.05, innerLine = false, ticks = CompassTicksDto(step = 1, majorEvery = 5))
      return CompassRingsDto(mountains + degrees + ticks)
    }

    private val MountainPlate.ringId: String get() = name.lowercase()

    /** 先後天水法不隨坐向變的幾圈：地盤、度數、刻度；裡面接 [longMenInner] */
    fun longMenOuter(): CompassRingsDto = of(plateWidth = LONG_MEN_PLATE)

    /**
     * 先後天水法（[LongMenFormation]）裡面的兩圈。
     * @param sit 坐山所屬的卦 ⇒ 內圈是八宮的名目（一宮兩個名目以「·」相連），外圈標三曜煞（地支）與內局出水口（天干、四維）；
     *            null（還沒有坐向）⇒ 內圈先天八卦、外圈後天八卦
     */
    fun longMenInner(sit: Symbol?): CompassRingsDto {
      val f = sit?.let { LongMenFormation.of(it) }
      val palaces = palaceCells { palace ->
        when {
          f == null     -> "先天" + SymbolPositions.acquiredToCongenital(palace).name
          palace == sit -> "坐"
          else          -> f.rolesAt(palace).joinToString("·") { it.name }
        }
      }
      val marks = if (f == null) palaceCells { "後天" + it.name } else markCells(f)
      return CompassRingsDto(
        listOf(
          CompassRingDto(id = "palaces", layer = CompassLayer.PALACE, width = 0.12, cells = palaces, dividers = true),
          CompassRingDto(id = "marks", layer = CompassLayer.PALACE, width = 0.10, cells = marks),
        )
      )
    }

    /** 輔星水法不隨坐向變的幾圈：地盤（量向）、天盤（量水）、度數、刻度；天盤外面留給 [fuXingStars] */
    fun fuXingPlates(): CompassRingsDto = of(listOf(MountainPlate.EARTH, MountainPlate.HEAVEN), plateWidth = FU_XING_PLATE)

    /**
     * 輔星水法（[FuXingWater]）的星：對齊天盤，一山一星
     * @param facing 向首（地盤）的納甲卦（[Mountain.stemAssignedSymbol]）
     */
    fun fuXingStars(facing: Symbol): CompassRingsDto {
      val stars = FuXingWater.starsOf(facing)
      val compass = MountainPlate.HEAVEN.compass
      val cells = Mountain.entries.map { m ->
        val star = stars.getValue(m.stemAssignedSymbol)
        CompassCellDto.of(compass.getStartDegree(m), compass.getEndDegree(m), star.name)
          .copy(tone = if (star.auspicious) CompassTone.GOOD else CompassTone.BAD)
      }
      return CompassRingsDto(
        listOf(CompassRingDto(id = "stars", layer = CompassLayer.STAR, width = 0.12, cells = cells, dividers = true))
      )
    }

    /**
     * 流年紫白：八方各一顆星（一方 45°＝地盤的三山），可以疊在任何一種羅盤上，排在度數圈裡面。
     * 入中的星不在圈上，由 caller 另外寫出來。
     * @param center 當年入中的星（[NineStarFunctions.getYearCenterStar]）
     */
    fun yearStars(center: NineStar): CompassRingsDto {
      val stars = NineStarFunctions.getYearStarMap(center)
      val cells = palaceCells({ toneOf(stars.getValue(it)) }) { stars.getValue(it).numberedColor }
      return CompassRingsDto(listOf(CompassRingDto(id = "yearStars", layer = CompassLayer.YEAR, width = 0.15, cells = cells, dividers = true)))
    }

    /**
     * 年支的神煞（[YearSpirit]）：只有底色、沒有字，墊在地盤那一圈的山名底下（每一種羅盤都有地盤）。
     * 同一山有兩個時（歲破落在三殺正中）兩格都給，照 [YearSpirit] 的順序，後面的蓋在上面
     */
    fun yearSpirits(yearBranch: Branch): CompassRingsDto {
      val compass = MountainPlate.EARTH.compass
      val cells = YearSpirit.entries.flatMap { spirit ->
        spirit.mountainsOf(yearBranch).map { CompassCellDto.of(compass.getStartDegree(it), compass.getEndDegree(it), "").copy(spirit = spirit) }
      }
      return CompassRingsDto(listOf(CompassRingDto(id = "yearSpirits", layer = CompassLayer.PLATE, on = MountainPlate.EARTH.ringId, cells = cells, innerLine = false)))
    }

    /** 流年星的吉凶：一白、八白、九紫吉，二黑、五黃凶；其餘看用途，不標 */
    private fun toneOf(star: NineStar): CompassTone? = when (star) {
      NineStar.貪狼, NineStar.左輔, NineStar.右弼 -> CompassTone.GOOD
      NineStar.巨門, NineStar.廉貞              -> CompassTone.BAD
      else                                  -> null
    }

    /** 八宮各 45°，照後天方位 */
    private fun palaceCells(tone: (Symbol) -> CompassTone? = { null }, label: (Symbol) -> String): List<CompassCellDto> =
      Symbol.entries.sortedBy { it.direction8 }.map { s ->
        CompassCellDto.of((s.direction8.degree - 22.5).mod(360.0), s.direction8.degree + 22.5, label(s)).copy(tone = tone(s))
      }

    private fun markCells(f: LongMenFormation): List<CompassCellDto> = Mountain.entries.mapNotNull { m ->
      val branch = (m.mnt as? SealedMnt.MntBranch)?.branch
      val mark = when {
        m in f.innerOutlets -> CompassMark.水口
        else                -> f.spites.entries.firstOrNull { branch in it.value }?.key?.longMenMark
      }
      mark?.let { CompassCellDto.of(MountainPlate.EARTH.compass.getStartDegree(m), MountainPlate.EARTH.compass.getEndDegree(m), it.name).copy(mark = it) }
    }

    /** 先後天水法把先天位的曜稱為反曜 */
    private val SpiteType.longMenMark: CompassMark
      get() = when (this) {
        SpiteType.正 -> CompassMark.正曜
        SpiteType.天 -> CompassMark.反曜
        SpiteType.地 -> CompassMark.地曜
      }
  }
}

/** 一圈在羅盤的哪一層，由內而外；同一層照給的順序 */
@Serializable
enum class CompassLayer {
  /** 八宮與二十四山上的標記 */
  PALACE,
  /** 山盤 */
  PLATE,
  /** 對齊山盤的星 */
  STAR,
  /** 隨年份換的 */
  YEAR,
  /** 度數與刻度，貼著外緣 */
  SCALE,
}

/** 山上的標記；怎麼標（顏色、加框）由 renderer 決定 */
@Serializable
enum class CompassMark { 正曜, 反曜, 地曜, 水口 }

/**
 * 一圈。
 * @param id 這一圈是什麼（山盤是 [MountainPlate] 的小寫名；另有 `degrees`、`ticks`），renderer 只拿來當樣式的鉤子
 * @param layer 在哪一層
 * @param width 想要的寬度（外圈半徑的比例）；全部放不下時由 renderer 一起縮
 * @param on 不自己佔一圈，墊在這個 [id] 的圈底下（[width] 不用）
 * @param cells 一格一格的字，畫在格子正中、字頭朝外
 * @param dividers 每一格的起點畫一條分隔線
 * @param innerLine 內緣畫圓（外緣那一條一律由 renderer 補上）
 * @param ticks 這一圈是刻度
 */
@Serializable
data class CompassRingDto(
  val id: String,
  val layer: CompassLayer,
  val width: Double = 0.0,
  val on: String? = null,
  val cells: List<CompassCellDto> = emptyList(),
  val dividers: Boolean = false,
  val innerLine: Boolean = true,
  val ticks: CompassTicksDto? = null,
)

/**
 * 一格：從 [start] 順時針到 [end]（跨過 0° 時 start 大於 end）
 * @param center 格子正中（字畫在這個角度）
 * @param label 空字串 ⇒ 不寫字
 * @param tone 吉凶（字的顏色）；null ⇒ 一般的墨色
 * @param mark 這一格是哪一種標記；null ⇒ 一般的字
 * @param spirit 這一格要墊底色的神煞；null ⇒ 沒有底色
 */
@Serializable
data class CompassCellDto(
  val start: Double,
  val end: Double,
  val label: String,
  val center: Double,
  val tone: CompassTone? = null,
  val spirit: YearSpirit? = null,
  val mark: CompassMark? = null,
) {
  companion object {
    fun of(start: Double, end: Double, label: String): CompassCellDto =
      CompassCellDto(start, end, label, (start + (end - start).mod(360.0) / 2).mod(360.0))
  }
}

/** 一格的吉凶；顏色由 renderer 決定 */
@Serializable
enum class CompassTone { GOOD, BAD }

/** 每 [step] 度一條刻度；每 [majorEvery] 條一條深的 */
@Serializable
data class CompassTicksDto(val step: Int, val majorEvery: Int)
