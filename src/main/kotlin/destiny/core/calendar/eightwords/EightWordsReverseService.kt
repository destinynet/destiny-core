/**
 * Created by smallufo on 2026-12-04.
 */
package destiny.core.calendar.eightwords

import destiny.core.calendar.GmtJulDay
import destiny.core.calendar.ILocation
import destiny.core.calendar.ITimeSpan
import destiny.core.calendar.JulDayResolver
import destiny.core.chinese.Branch
import destiny.core.chinese.IStemBranch
import destiny.core.chinese.IStemBranchOptional
import destiny.core.chinese.StemBranch
import destiny.core.chinese.StemBranchUtils

/** 八字完全符合的一段時間（半開區間：起點算、終點不算） */
data class EightWordsSpan(override val fromTime: GmtJulDay, override val toTime: GmtJulDay) : ITimeSpan

/** 一組四柱在某套設定下**結構上**不可能出現的原因 */
enum class EwStructureConflict {
  /** 月干不符五虎遁（只在節氣月令、立春換年時檢查） */
  MONTH_STEM,

  /** 時干不符五鼠遁 */
  HOUR_STEM,

  /**
   * 時干是**隔天**日干的五鼠遁子時（例：甲日丙子時）。
   * 這只在子正換日（[ChangeDay.ZI_MIDDLE]）的夜子時出現：日柱仍是當天，時干已用隔天的。
   * 子初換日時無解。
   */
  NIGHT_ZI_ONLY
}

/**
 * 八字反查：給定四柱（可缺柱），找出符合的時段。
 *
 * 不重寫換年、月令、南半球、120 柱、真太陽時、子正換日等規則，
 * 而是把八字當成時間的分段常數函式：以已知的交接時刻（節氣、時辰起點、子正）切段，
 * 每段由正向的 [YearFeature]、[YearMonthFeature]、[EightWordsFeature] 判定；
 * 段的兩端判定不一致時（換年點、以赤緯判定南北半球時的月令翻轉、交接時刻的計算誤差），
 * 再以二分法找出真正的交接點。
 *
 * 同一組四柱相鄰兩次出現大約相隔 60、120 或 180 年，也可能長時間完全不出現，因此搜尋必須有年數上限。
 */
class EightWordsReverseService(
  private val yearFeature: YearFeature,
  private val yearMonthFeature: YearMonthFeature,
  private val ewFeature: EightWordsFeature,
  private val dayHourFeature: IDayHourFeature,
  private val midnightFeature: MidnightFeature,
  private val hourBranchFeature: IHourBranchFeature,
  private val julDayResolver: JulDayResolver
) {

  /**
   * 結構檢查：回傳空集合表示這組四柱在此設定下可能出現（仍要搜尋才知道在哪裡）。
   * 缺柱時，只檢查兩柱都齊全的那一對。
   */
  fun check(target: IEightWordsNullable, config: IEightWordsConfig): Set<EwStructureConflict> {
    val conflicts = mutableSetOf<EwStructureConflict>()

    val yearStem = target.year.stem
    val monthStem = target.month.stem
    val monthBranch = target.month.branch
    if (yearStem != null && monthStem != null && monthBranch != null
      && config.monthImpl == MonthImpl.SolarTerms && config.changeYearDegree == 315.0
      && StemBranchUtils.getMonthStem(yearStem, monthBranch) != monthStem
    ) {
      conflicts.add(EwStructureConflict.MONTH_STEM)
    }

    val dayStem = target.day.stem
    val hourStem = target.hour.stem
    val hourBranch = target.hour.branch
    if (dayStem != null && hourStem != null && hourBranch != null
      && StemBranchUtils.getHourStem(dayStem, hourBranch) != hourStem
    ) {
      val nightZi = hourBranch == Branch.子 && StemBranchUtils.getHourStem(dayStem.next, Branch.子) == hourStem
      when {
        !nightZi                                -> conflicts.add(EwStructureConflict.HOUR_STEM)
        config.changeDay == ChangeDay.ZI_BEGIN -> conflicts.add(EwStructureConflict.NIGHT_ZI_ONLY)
        else                                    -> Unit // 子正換日的夜子時，合法
      }
    }
    return conflicts
  }

  /**
   * 從 [from] 起往後（[forward]）或往前搜尋符合 [target] 的時段。
   *
   * - 往後：依時間先後產生 `toTime > from` 的時段；往前：由近而遠產生 `fromTime < from` 的時段。時段不裁切。
   * - 最多查到 [from] 前後 [maxYears] 年；[check] 不過時回空序列。
   */
  fun search(
    target: IEightWordsNullable,
    from: GmtJulDay,
    loc: ILocation,
    config: IEightWordsConfig,
    forward: Boolean = true,
    maxYears: Int = 600
  ): Sequence<EightWordsSpan> {
    if (check(target, config).isNotEmpty())
      return emptySequence()

    val p0 = yearFeature.getModel(from, loc, config.yearConfig)
    val ns = if (forward) (0..maxYears).asSequence() else (0 downTo -maxYears).asSequence()

    return ns
      .filter { n -> target.year.accepts(p0.next(n)) }
      .flatMap { n ->
        val spans = spansOfYear(target, p0.next(n), from + (n - 1.05) * YEAR, from + (n + 1.05) * YEAR, loc, config)
        if (forward)
          spans.filter { it.toTime > from }
        else
          spans.filter { it.fromTime < from }.reversed()
      }
  }

  /** [from, to) 之間符合 [target] 的時段，依時間先後排列（與兩端相交的時段整段列出，不裁切） */
  fun searchBetween(
    target: IEightWordsNullable,
    from: GmtJulDay,
    to: GmtJulDay,
    loc: ILocation,
    config: IEightWordsConfig
  ): List<EightWordsSpan> {
    require(from < to) { "from $from must be prior to to $to" }
    val years = ((to - from) / YEAR).toInt() + 1
    return search(target, from, loc, config, forward = true, maxYears = years)
      .takeWhile { it.fromTime < to }
      .toList()
  }

  /** 年柱為 [yearPillar] 的那一年裡（落在 [winFrom, winTo] 這個必然包住它的窗口內），所有符合的時段 */
  private fun spansOfYear(
    target: IEightWordsNullable,
    yearPillar: StemBranch,
    winFrom: GmtJulDay,
    winTo: GmtJulDay,
    loc: ILocation,
    config: IEightWordsConfig
  ): List<EightWordsSpan> {
    // 月：以節氣切段，判定年柱、月柱
    val termBreaks = yearMonthFeature.solarTermsImpl.getSolarTermsEvents(winFrom, winTo).map { it.begin }
    val monthSegments = partition(winFrom, winTo, termBreaks) { t ->
      yearFeature.getModel(t, loc, config.yearConfig) to yearMonthFeature.getModel(t, loc, config.yearMonthConfig)
    }.filter { (_, _, v) -> v.first == yearPillar && target.month.accepts(v.second) }

    val spans = monthSegments.flatMap { (a, b, _) ->
      dayWindows(target.day, a, b, loc, config).flatMap { (c, d) ->
        hourSpans(target, c, d, loc, config)
      }
    }
    return merge(spans)
  }

  /** 在月段 [a, b) 裡，可能含有目標日柱的細查範圍 */
  private fun dayWindows(
    targetDay: IStemBranchOptional,
    a: GmtJulDay,
    b: GmtJulDay,
    loc: ILocation,
    config: IEightWordsConfig
  ): List<Pair<GmtJulDay, GmtJulDay>> {
    if (targetDay.stem == null && targetDay.branch == null)
      return listOf(a to b)

    val d0 = dayHourFeature.getModel(a + EPSILON, loc, config.dayHourConfig).first
    val offsets = (0 until 60).filter { k -> targetDay.accepts(d0.next(k)) }

    // 日柱逐日加一：段首那天的第 k 天，落在 [a+k-1, a+k+1] 之間；兩邊再留真太陽時與日光節約的餘裕
    return generateSequence(0) { it + 60 }
      .takeWhile { base -> a + (base - 1.1) < b }
      .flatMap { base -> offsets.asSequence().map { k -> base + k } }
      .map { k -> maxOf(a, a + (k - 1.1)) to minOf(b, a + (k + 1.6)) }
      .filter { (c, d) -> c < d }
      .toList()
  }

  /**
   * 在 [a, b) 裡判定整組八字。
   * 指定了時支：只細查那個時辰（起點到下一個時辰的起點），其餘時辰不算 —— 真太陽時的時辰起點要算太陽過子午線，是最貴的一步；
   * 沒指定：每個時辰都切。兩者都再加上子正（子正換日時，日柱與時干在子時中間變）。
   */
  private fun hourSpans(
    target: IEightWordsNullable,
    a: GmtJulDay,
    b: GmtJulDay,
    loc: ILocation,
    config: IEightWordsConfig
  ): List<EightWordsSpan> {
    // (細查範圍, 範圍內已知的時辰交接點)
    val windows: List<Pair<Pair<GmtJulDay, GmtJulDay>, List<GmtJulDay>>> = target.hour.branch?.let { branch ->
      val hbConfig = config.hourBranchConfig
      // 從 a 之前兩個多小時找起，才接得到 a 之前就開始、跨進 a 的那個時辰
      generateSequence(hourBranchFeature.getGmtNextStartOf(a - 0.1, loc, branch, julDayResolver, hbConfig)) { s ->
        hourBranchFeature.getGmtNextStartOf(s + 0.1, loc, branch, julDayResolver, hbConfig)
      }.takeWhile { it < b }
        .map { s -> s to hourBranchFeature.getGmtNextStartOf(s + EPSILON * 10, loc, branch.next, julDayResolver, hbConfig) }
        // 時辰起點與正向計算的交接可能差零點幾秒：範圍兩頭各放寬 [HOUR_PAD]，起訖當斷點，真正的交接由二分找
        .map { (s, e) -> (maxOf(s - HOUR_PAD, a) to minOf(e + HOUR_PAD, b)) to listOf(s, e) }
        .filter { (w, _) -> w.first < w.second }
        .toList()
    } ?: listOf((a to b) to emptyList())

    val hourUnknown = target.hour.stem == null && target.hour.branch == null

    return windows.flatMap { (w, known) ->
      val (c, d) = w
      // 時柱完全不詳：年月日三柱只在換日（子初或子正）與交節時變，不必逐個時辰切；子初當斷點，子正由下面的 midnightBreaks 給，交節由 partition 二分找。
      // 只知時干、不知時支：仍要逐個時辰切
      val hourBreaks = when {
        target.hour.branch != null -> known.asSequence()
        hourUnknown                -> generateSequence(hourBranchFeature.getGmtNextStartOf(c, loc, Branch.子, julDayResolver, config.hourBranchConfig)) { t ->
          hourBranchFeature.getGmtNextStartOf(t + 0.1, loc, Branch.子, julDayResolver, config.hourBranchConfig)
        }.takeWhile { it < d }
        else                       -> generateSequence(ewFeature.next(c, loc, config).second) { t -> ewFeature.next(t + EPSILON * 10, loc, config).second }.takeWhile { it < d }
      }

      val midnightBreaks = generateSequence(midnightFeature.getModel(c, loc, config.dayConfig)) { t ->
        midnightFeature.getModel(t + EPSILON * 10, loc, config.dayConfig)
      }.takeWhile { it < d }

      // 時柱完全不詳時只比三柱：否則段內每一次換時辰都會被二分到底
      partition(c, d, (hourBreaks + midnightBreaks).toList()) { t ->
        ewFeature.getModel(t, loc, config).let { ew -> if (hourUnknown) listOf(ew.year, ew.month, ew.day) else listOf(ew.year, ew.month, ew.day, ew.hour) }
      }
        .filter { (_, _, v) -> target.year.accepts(v[0]) && target.month.accepts(v[1]) && target.day.accepts(v[2]) && (hourUnknown || target.hour.accepts(v[3])) }
        .map { (s, e, _) -> EightWordsSpan(s, e) }
    }
  }

  /**
   * 把 [from, to) 依 [breaks] 切段，以 [f] 判定每一段的值；段的兩端值不同時再二分出真正的交接點。
   * 相鄰同值的段合併。回傳 (起, 訖, 值)。
   */
  private fun <T> partition(from: GmtJulDay, to: GmtJulDay, breaks: List<GmtJulDay>, f: (GmtJulDay) -> T): List<Triple<GmtJulDay, GmtJulDay, T>> {
    val points = (listOf(from, to) + breaks.filter { it > from && it < to }).sorted()

    val raw = points.zipWithNext().filter { (l, r) -> r - l > EPSILON * 2 }.flatMap { (l, r) ->
      refine(l, r, f(l + EPSILON), f(r - EPSILON), f)
    }

    return raw.fold(mutableListOf()) { acc, seg ->
      val last = acc.lastOrNull()
      if (last != null && last.third == seg.third && seg.first - last.second <= EPSILON * 2)
        acc[acc.lastIndex] = Triple(last.first, seg.second, last.third)
      else
        acc.add(seg)
      acc
    }
  }

  /**
   * 兩端值不同就對半遞迴，直到寬度小於 [TOLERANCE]。
   * 不用 [destiny.tools.BisectionTools.bisect]：那支假設區間裡恰有一個分界、判定是布林；
   * 這裡段內的交接點個數未知（例：子正換日時，一個子時裡日柱與時干先後在子正一起變），值也不是布林。
   */
  private fun <T> refine(l: GmtJulDay, r: GmtJulDay, fl: T, fr: T, f: (GmtJulDay) -> T): List<Triple<GmtJulDay, GmtJulDay, T>> {
    if (fl == fr)
      return listOf(Triple(l, r, fl))
    val m = l + (r - l) / 2
    if (r - l <= TOLERANCE)
      return listOf(Triple(l, m, fl), Triple(m, r, fr))
    val fm = f(m)
    return refine(l, m, fl, fm, f) + refine(m, r, fm, fr, f)
  }

  private fun merge(spans: List<EightWordsSpan>): List<EightWordsSpan> {
    return spans.sortedBy { it.fromTime }.fold(mutableListOf()) { acc, span ->
      val last = acc.lastOrNull()
      if (last != null && span.fromTime - last.toTime <= EPSILON * 2)
        acc[acc.lastIndex] = EightWordsSpan(last.fromTime, maxOf(last.toTime, span.toTime))
      else
        acc.add(span)
      acc
    }
  }

  companion object {
    /** 回歸年（日） */
    private const val YEAR = 365.2422

    /** 判定段內值時，離斷點的距離：約 0.09 秒 */
    private const val EPSILON = 1e-6

    /** 二分找交接點的精度：約 0.09 秒 */
    private const val TOLERANCE = 1e-6

    /** 只細查目標時辰時，範圍兩頭各放寬的量：約 1.4 分鐘 */
    private const val HOUR_PAD = 0.001

    private fun IStemBranchOptional.accepts(sb: IStemBranch): Boolean =
      (stem == null || stem == sb.stem) && (branch == null || branch == sb.branch)
  }
}
