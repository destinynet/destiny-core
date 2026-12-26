/**
 * Created by smallufo on 2026-12-26.
 */
package destiny.core.chinese.eightwords

/**
 * 八分法總分（0..8）對應的日主強弱。
 *
 * 八分法只計天干與地支本氣（辰戌丑未另計），所以 0 分代表干支完全沒有印比，
 * 與 2 分的「稍弱」差別很大，也是從格的候選。這裡只描述強弱，**不判定從格**。
 */
enum class DayMasterStrength(val title: String) {
  /** 0 或 0.5 分 */
  VERY_WEAK("日主極弱"),
  WEAK("日主稍弱"),
  STRONG("日主強旺");

  companion object {
    /** @return 介於 2 與 6 分之間（不含）為 null，不加形容 */
    fun ofOrNull(score: Double): DayMasterStrength? = when {
      score <= 0.5 -> VERY_WEAK
      score <= 2.0 -> WEAK
      score >= 6.0 -> STRONG
      else         -> null
    }
  }
}
