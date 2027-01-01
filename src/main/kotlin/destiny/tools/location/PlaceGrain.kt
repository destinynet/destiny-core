/**
 * Created by smallufo on 2027-01-01.
 */
package destiny.tools.location

/** 反查地名要多細 */
enum class PlaceGrain {
  /** 到鄉鎮市區就好（出生地、占卜地點）。同一個地方的答案可以重複使用 */
  TOWN,

  /** 要街道、門牌（風水）。每次都重新查；查不到街道時退回 [TOWN] 的答案 */
  STREET
}
