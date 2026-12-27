/**
 * Created by smallufo on 2026-12-27.
 */
package destiny.core.fengshui.sanyuan

import destiny.core.Gender
import destiny.core.iching.Symbol
import destiny.core.iching.SymbolCongenital
import kotlinx.serialization.Serializable

/**
 * 傾斜宮（九星気学）的判準。一般情形各家相同，分歧只在本命星與月命星相同、本命星因此落在中宮的時候：
 *
 * | | 預設 | 另一種 |
 * |---|---|---|
 * | 同星 [sameStar] | 換到本命星定位卦的裏卦 | 留在中宮 |
 * | 五黄同星 [fiveYellow]（五黄沒有卦） | 男兌、女乾 | 留在中宮 |
 *
 * [sameStar] 取 [SameStar.CENTER] 時，五黄也留在中宮，[fiveYellow] 用不到。
 */
@Serializable
data class InclinationOptions(
  val sameStar: SameStar = SameStar.INVERTED_TRIGRAM,
  val fiveYellow: FiveYellow = FiveYellow.BY_GENDER,
) {

  /** 本命星與月命星相同（五黄以外）時 */
  enum class SameStar {
    /** 本命星定位卦三爻全變的那一卦：一白離、二黒乾、三碧巽、四緑震、六白坤、七赤艮、八白兌、九紫坎 */
    INVERTED_TRIGRAM,

    /** 不換宮，就是中宮傾斜 */
    CENTER,
  }

  /** 本命星、月命星都是五黄時 */
  enum class FiveYellow {
    /** 男兌宮、女乾宮 */
    BY_GENDER,

    /** 不換宮，就是中宮傾斜 */
    CENTER,
  }
}

/**
 * 傾斜宮。
 *
 * @property palace 傾斜的宮；null ＝ 中宮傾斜（同星而判準不換宮）
 * @property sameStar 本命星與月命星相同。[palace] 是換宮得來的，解讀時通常兼看中宮
 */
@Serializable
data class Inclination(val palace: Symbol?, val sameStar: Boolean)

object NineStarInclination {

  /**
   * 月命星 [month] 入中宮順飛，本命星 [year] 落在哪一宮，就是傾斜宮。
   * 兩星相同時本命星在中宮，依 [options] 換宮；[gender] 只在五黄同星時用到。
   *
   * 月命星以節換月（與月柱相同），所以同一年、同一個陽曆月份出生的兩個人，月命星可以不同。
   */
  fun of(year: NineStar, month: NineStar, gender: Gender, options: InclinationOptions = InclinationOptions()): Inclination {
    if (year != month) {
      return Inclination(NineStarFunctions.getYearStarMap(month).entries.first { it.value == year }.key, sameStar = false)
    }
    val palace: Symbol? = when (options.sameStar) {
      InclinationOptions.SameStar.CENTER           -> null
      InclinationOptions.SameStar.INVERTED_TRIGRAM -> year.symbol?.let { SymbolCongenital.getOppositeSymbol(it) }
        ?: when (options.fiveYellow) {
          InclinationOptions.FiveYellow.CENTER    -> null
          InclinationOptions.FiveYellow.BY_GENDER -> if (gender == Gender.M) Symbol.兌 else Symbol.乾
        }
    }
    return Inclination(palace, sameStar = true)
  }
}
