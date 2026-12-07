/**
 * Created by smallufo on 2026-12-07.
 */
package destiny.core.fengshui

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
 * 給向量 renderer 的羅盤：由內而外的幾圈，全部算好（哪一格從幾度到幾度、寫什麼字）。renderer 只照著畫，不推導任何方位。
 *
 * 角度一律是**盤面上**的度數：0° 在上、順時針。正北盤直接畫；磁北盤由 renderer 把整個盤轉一個磁偏角。
 * 半徑是外圈半徑的比例（0..1）。
 */
@Serializable
data class CompassRingsDto(val rings: List<CompassRingDto>) {

  companion object {
    /** 山名圈的範圍：只有一盤時佔 [SINGLE]，多盤時均分 [MOUNTAINS] */
    private val SINGLE = 0.50 to 0.70
    private val MOUNTAINS = 0.50 to 0.85
    private const val DEGREES_INNER = 0.85
    private const val TICKS_INNER = 0.95

    /**
     * @param plates 要畫的山盤，由內而外（至少一個）。外面固定接「每 10° 的度數」與「每 1° 的刻度」兩圈
     */
    fun of(plates: List<MountainPlate> = listOf(MountainPlate.EARTH)): CompassRingsDto {
      require(plates.isNotEmpty()) { "at least one plate" }
      val (from, to) = if (plates.size == 1) SINGLE else MOUNTAINS
      val band = (to - from) / plates.size
      val mountains = plates.mapIndexed { i, plate ->
        CompassRingDto(
          id = plate.name.lowercase(),
          inner = from + band * i,
          outer = from + band * (i + 1),
          cells = Mountain.entries.map { m -> CompassCellDto.of(plate.compass.getStartDegree(m), plate.compass.getEndDegree(m), m.name) },
          dividers = true,
          outerLine = true,
        )
      }
      val degrees = CompassRingDto(
        id = "degrees",
        inner = DEGREES_INNER,
        outer = TICKS_INNER,
        cells = (0 until 360 step 10).map { d -> CompassCellDto.of((d - 5.0).mod(360.0), d + 5.0, d.toString()) },
      )
      val ticks = CompassRingDto(id = "ticks", inner = TICKS_INNER, outer = 1.0, innerLine = false, ticks = CompassTicksDto(step = 1, majorEvery = 5))
      return CompassRingsDto(mountains + degrees + ticks)
    }
  }
}

/**
 * 一圈。
 * @param id 這一圈是什麼（山盤是 [MountainPlate] 的小寫名；另有 `degrees`、`ticks`），renderer 只拿來當樣式的鉤子
 * @param inner 內緣、[outer] 外緣（外圈半徑的比例）
 * @param cells 一格一格的字，畫在格子正中、字頭朝外
 * @param dividers 每一格的起點畫一條分隔線
 * @param innerLine 內緣畫圓、[outerLine] 外緣畫圓
 * @param ticks 這一圈是刻度
 */
@Serializable
data class CompassRingDto(
  val id: String,
  val inner: Double,
  val outer: Double,
  val cells: List<CompassCellDto> = emptyList(),
  val dividers: Boolean = false,
  val innerLine: Boolean = true,
  val outerLine: Boolean = false,
  val ticks: CompassTicksDto? = null,
)

/**
 * 一格：從 [start] 順時針到 [end]（跨過 0° 時 start 大於 end）
 * @param center 格子正中（字畫在這個角度）
 */
@Serializable
data class CompassCellDto(val start: Double, val end: Double, val label: String, val center: Double) {
  companion object {
    fun of(start: Double, end: Double, label: String): CompassCellDto =
      CompassCellDto(start, end, label, (start + (end - start).mod(360.0) / 2).mod(360.0))
  }
}

/** 每 [step] 度一條刻度；每 [majorEvery] 條一條深的 */
@Serializable
data class CompassTicksDto(val step: Int, val majorEvery: Int)
