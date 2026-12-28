/**
 * Created by smallufo on 2026-12-28.
 */
package destiny.core.oracles.ganzan

import destiny.core.oracles.IClause
import destiny.tools.Lang
import kotlinx.serialization.Serializable

/**
 * 元三大師百籤（觀音百籤）的一支：日本寺院最通行的一套おみくじ，一百支，每支是吉凶加一首五言四句的漢詩。
 * 漢詩與訓讀出自江戶、明治的刊本；大意與各項斷語是現代日文。
 */
@Serializable
data class Ganzan(
  /** 第幾番，1–100 */
  val index: Int,
  val rank: GanzanRank,
  /** 五言四句，日本新字體 */
  val poem: List<String>,
  /** 四句的書き下し文 */
  val reading: List<String>,
  /** 大意 */
  val meaning: String,
  /** 各項斷語，每一項都有 */
  val verdicts: Map<GanzanTopic, String>,
) : IClause {

  init {
    require(index in 1..100) { "index = $index" }
    require(poem.size == 4 && poem.all { it.length == 5 }) { "$index : poem = $poem" }
    require(reading.size == 4) { "$index : reading = $reading" }
    require(verdicts.keys == GanzanTopic.entries.toSet()) { "$index : verdicts = ${verdicts.keys}" }
  }

  override fun getTitle(lang: Lang): String = "元三大師百籤"
}

/** 吉凶，由好到壞 */
enum class GanzanRank(val title: String) {
  DAIKICHI("大吉"),
  KICHI("吉"),
  HANKICHI("半吉"),
  SHOKICHI("小吉"),
  SUE_SHOKICHI("末小吉"),
  SUEKICHI("末吉"),
  KYO("凶"),
}

/** 斷語的項目，依籤紙上的順序 */
enum class GanzanTopic(val title: String) {
  WISH("願い事"),
  WAITED("待ち人"),
  LOST("失せ物"),
  WORK("仕事・商売"),
  STUDY("学業"),
  LOVE("恋愛・縁談"),
  TRAVEL("旅行・引っ越し"),
  HEALTH("健康"),
}
