/**
 * Created by smallufo on 2026-12-05.
 */
package destiny.core.chinese.ziwei

import destiny.core.Gender
import destiny.core.calendar.GmtJulDay
import destiny.core.calendar.ILocation
import destiny.core.calendar.ITimeSpan
import destiny.core.calendar.JulDayResolver
import destiny.core.calendar.SolarTerms
import destiny.core.calendar.TimeTools.toGmtJulDay
import destiny.core.calendar.chinese.ChineseDate
import destiny.core.calendar.chinese.ChineseDateConfig
import destiny.core.calendar.chinese.IChineseDate
import destiny.core.calendar.chinese.IChineseDateFeature
import destiny.core.calendar.chinese.IFinalMonthNumber
import destiny.core.calendar.chinese.MonthAlgo
import destiny.core.calendar.eightwords.IHourBranchFeature
import destiny.core.chinese.Branch
import destiny.core.chinese.ITianyi
import destiny.core.chinese.StemBranch
import destiny.core.chinese.Tianyi
import destiny.core.chinese.YearType
import java.time.LocalDate
import java.time.chrono.ChronoLocalDateTime

/**
 * 紫微反查的一個條件。全部條件都要成立才算符合。
 */
sealed interface ZiweiClue {

  /** 某顆星落在某個地支 */
  data class StarAt(val star: ZStar, val branch: Branch) : ZiweiClue

  /** 命宮地支 */
  data class MainHouse(val branch: Branch) : ZiweiClue

  /** 身宮地支 */
  data class BodyHouse(val branch: Branch) : ZiweiClue

  /** 五行局數（2–6） */
  data class FiveElementState(val state: Int) : ZiweiClue

  /**
   * 命宮裡的主星**恰好**是這幾顆（空集合 ＝ 命宮無主星）。
   * 只看十四主星；命宮在哪一支由其他條件或列舉決定。
   */
  data class MainStarsInMainHouse(val stars: Set<StarMain>) : ZiweiClue

  /** 生年四化：某顆星化某（年干由所設定的四化表決定） */
  data class BirthTrans(val star: ZStar, val value: T4Value) : ZiweiClue
}

/** 一段符合的時段：某個農曆日的某個時辰（已與日界切齊） */
data class ZiweiReverseHit(
  override val fromTime: GmtJulDay,
  override val toTime: GmtJulDay,
  val chineseDate: ChineseDate,
  val hour: Branch,
) : ITimeSpan

sealed interface ZiweiReverseOutcome {

  /** 依時間排序；[truncated] 表示超過上限、只回前面幾筆 */
  data class Found(val hits: List<ZiweiReverseHit>, val truncated: Boolean) : ZiweiReverseOutcome

  /**
   * 符合的組合太多，不逐一驗證。
   * @param candidates 範圍內的候選數（年 × 農曆月日 × 時辰，尚未驗證）
   * @param suggestions 還沒給、且最能縮小範圍的星：星 → 在候選中出現的位置數（越多越能縮小），由多到少
   */
  data class TooMany(val candidates: Int, val suggestions: List<Pair<ZStar, Int>>) : ZiweiReverseOutcome

  /** 命宮以上升星座計算（[MainBodyHouse.Astro]）時，命宮與月、時無關，無法反查 */
  data object Unsupported : ZiweiReverseOutcome
}

/**
 * 紫微反查：給定盤上的部分資訊（星曜位置、命身宮、五行局、生年四化），找出符合的出生時段。
 *
 * 1. **列舉農曆元組**：年干支 × 月 × 日 × 時辰（另含閏月的變化），每組只計算有被限制的星，
 *    用的是與正向排盤同一套安星函式（[HouseFunctions]）。與實際日期有關、這一步還不知道的欄位
 *    （節氣年、節氣月）放寬成相鄰的幾種可能，寧可多留，不可錯殺。
 * 2. **換成實際日期**：在年份範圍內、年干支相符的農曆年，把（月、閏月、日）換成國曆，再與時辰、日界切齊。
 * 3. **正向驗證**：每個候選以同一份設定排整張盤（[IZiweiFeature]），再比一次全部條件 ——
 *    口訣的特例、節氣、晚子時、閏月都由正向程式說了算。
 *
 * 同一組條件約每 60 年重複一次（年干支），所以一定要給年份範圍。
 * 條件給得太少時，候選會多到不值得逐一驗證，回 [ZiweiReverseOutcome.TooMany]，並建議再給哪幾顆星。
 */
@OptIn(ExperimentalStdlibApi::class)
class ZiweiReverseService(
  private val ziweiFeature: IZiweiFeature,
  private val chineseDateFeature: IChineseDateFeature,
  private val hourBranchFeature: IHourBranchFeature,
  /** 參數名即 bean 名 */
  private val purpleStarBranchImplMap: Map<PurpleStarBranch, IPurpleStarBranch>,
  private val tianyiImplMap: Map<Tianyi, ITianyi>,
  private val julDayResolver: JulDayResolver,
) {

  /** 列舉階段的一組：農曆年干支、月、是否閏月、日、時辰 */
  data class Tuple(val year: StemBranch, val month: Int, val leap: Boolean, val day: Int, val hour: Branch)

  fun search(
    clues: Collection<ZiweiClue>,
    gender: Gender,
    loc: ILocation,
    years: IntRange,
    config: IZiweiConfig,
    maxCandidates: Int = MAX_CANDIDATES,
    maxHits: Int = MAX_HITS,
  ): ZiweiReverseOutcome {
    if (config.mainBodyHouse == MainBodyHouse.Astro) return ZiweiReverseOutcome.Unsupported
    require(years.first >= MIN_YEAR) { "年份需在 $MIN_YEAR 年之後" }

    // 列舉在這幾種情況是「可能符合」的超集（放寬了節氣年、節氣月），要逐筆排整張盤才知道；其餘只核對農曆日期（閏月例外，見下）
    val needsPlate = config.yearType != YearType.YEAR_LUNAR ||
      config.mainStarsAlgo == MonthAlgo.MONTH_SOLAR_TERMS || config.monthStarsAlgo == MonthAlgo.MONTH_SOLAR_TERMS

    val tuples = enumerate(clues, gender, config)
    val perYear = years.groupingBy { cycleYearOf(it) }.eachCount()
    val candidates = tuples.sumOf { perYear[it.year] ?: 0 }
    // 排整張盤約是只核對日期的幾十倍：要排盤的派別，上限跟著縮
    if (candidates > (if (needsPlate) maxCandidates / PLATE_COST else maxCandidates)) {
      return ZiweiReverseOutcome.TooMany(candidates, suggest(tuples, clues, gender, config))
    }

    val cdConfig = ChineseDateConfig(config.lunisolar, config.ewConfig.dayHourConfig)
    val byYear = tuples.groupBy { it.year }

    // 依年份由早到晚算，湊滿 maxHits＋1 筆（＋1 用來判斷有沒有截斷）就停：只列前 maxHits 筆，後面的不必算
    val hits = mutableListOf<ZiweiReverseHit>()
    for (y in years) {
      val ts = byYear[cycleYearOf(y)] ?: continue
      hits += ts.flatMap { t -> spansOf(t, y, loc, cdConfig, config) }.mapNotNull { (t, from, to) ->
        val mid = GmtJulDay((from.value + to.value) / 2)
        fun ChineseDate.isOf(t: Tuple) = year == t.year && month == t.month && leapMonth == t.leap && day == t.day
        // 閏月：列舉同時放了「前月 29 天」與「30 天」兩種，也要排盤才知道是哪一種
        val cd = if (needsPlate || t.leap) {
          val plate = ziweiFeature.getPersonModel(mid, loc, gender, null, null, config)
          plate.chineseDate.takeIf { it.isOf(t) && plate.hour == t.hour && clues.all { c -> plate.satisfies(c) } }
        } else {
          chineseDateFeature.getModel(mid, loc, cdConfig).takeIf { it.isOf(t) }
        }
        cd?.let { ZiweiReverseHit(from, to, it, t.hour) }
      }
      if (hits.size > maxHits) break
    }
    val sorted = hits.distinctBy { it.fromTime }.sortedBy { it.fromTime }

    return ZiweiReverseOutcome.Found(sorted.take(maxHits), sorted.size > maxHits)
  }

  /** 列舉：滿足全部條件的農曆元組（尚未對到實際日期） */
  fun enumerate(clues: Collection<ZiweiClue>, gender: Gender, config: IZiweiConfig): List<Tuple> {
    val mainHouse = clues.filterIsInstance<ZiweiClue.MainHouse>().map { it.branch }.toSet()
    val bodyHouse = clues.filterIsInstance<ZiweiClue.BodyHouse>().map { it.branch }.toSet()
    val states = clues.filterIsInstance<ZiweiClue.FiveElementState>().map { it.state }.toSet()
    val starClues = clues.filterIsInstance<ZiweiClue.StarAt>()
    val mainStarClues = clues.filterIsInstance<ZiweiClue.MainStarsInMainHouse>()
    val transClues = clues.filterIsInstance<ZiweiClue.BirthTrans>()
    if (mainHouse.size > 1 || bodyHouse.size > 1 || states.size > 1) return emptyList()

    // 生年四化看的年干：初一為界看農曆年，立春為界看節氣年（與農曆年可能差一年）
    val transStems = StemBranch.entries.map { it.stem }.distinct().filter { stem ->
      val map = ziweiFeature.getTrans4Map(FlowType.MAIN, stem, config)
      transClues.all { c -> map[c.star to FlowType.MAIN] == c.value }
    }.toSet()

    val solarYearDelta = if (config.yearType == YearType.YEAR_LUNAR) listOf(0) else listOf(-1, 0, 1)
    val mainMonthDelta = if (config.mainStarsAlgo == MonthAlgo.MONTH_SOLAR_TERMS) listOf(-1, 0, 1) else listOf(0)
    val starMonthDelta = if (config.monthStarsAlgo == MonthAlgo.MONTH_SOLAR_TERMS) listOf(-1, 0, 1) else listOf(0)

    // 閏月：不是閏月、閏月且上個月 29 天、閏月且上個月 30 天
    val leapVariants = listOf(false to 0, true to 29, true to 30)

    val result = mutableSetOf<Tuple>()
    for (y in StemBranch.entries) {
      val stemOf寅 = Ziwei.getStemOf寅(y.stem)
      for (dy in solarYearDelta) {
        val solarYear = y.next(dy) // 前後一年
        val yearOfStars = if (config.yearType == YearType.YEAR_LUNAR) y else solarYear
        if (transClues.isNotEmpty() && yearOfStars.stem !in transStems) continue
        for (month in 1..12) for ((leap, prevDays) in leapVariants) for (hour in Branch.entries) for (dmMain in mainMonthDelta) {
          val mainMonthByLunar = { day: Int -> IFinalMonthNumber.getFinalMonthNumber(month, leap, day, config.mainStarsAlgo.takeUnless { it == MonthAlgo.MONTH_SOLAR_TERMS } ?: MonthAlgo.MONTH_FIXED_THIS) }
          for (day in 1..30) {
            val mainMonth = wrapMonth(mainMonthByLunar(day) + dmMain)
            val mainBranch = Ziwei.getMainHouseBranch(mainMonth, hour)
            if (mainHouse.isNotEmpty() && mainBranch !in mainHouse) continue
            if (bodyHouse.isNotEmpty() && Ziwei.getBodyHouseBranch(mainMonth, hour) !in bodyHouse) continue
            val (_, state) = Ziwei.getMainDesc(Ziwei.getStemBranchOf(mainBranch, stemOf寅))
            if (states.isNotEmpty() && state !in states) continue

            val ok = starMonthDelta.any { dmStar ->
              val starMonth = wrapMonth(
                IFinalMonthNumber.getFinalMonthNumber(month, leap, day, config.monthStarsAlgo.takeUnless { it == MonthAlgo.MONTH_SOLAR_TERMS } ?: MonthAlgo.MONTH_FIXED_THIS) + dmStar
              )
              val monthBranch = Branch.寅.next(starMonth - 1)
              val ctx = HouseCalContext(
                y, solarYear, monthBranch, starMonth, SolarTerms.立春, day, hour, state, gender, leap, prevDays, config, mainBranch,
                purpleStarBranchImplMap, tianyiImplMap
              )
              starClues.all { c -> HouseFunctions.map[c.star]?.getBranch(ctx) == c.branch } &&
                mainStarClues.all { c -> StarMain.values.filter { s -> HouseFunctions.map.getValue(s).getBranch(ctx) == mainBranch }.toSet() == c.stars }
            }
            if (ok) result += Tuple(y, month, leap, day, hour)
          }
        }
      }
    }
    return result.toList()
  }

  /**
   * 一個農曆元組在西元某年（農曆年從那一年開始）對到的時段：時辰與農曆日的交集。
   * 日不存在（小月的三十、那年沒有那個閏月）就沒有。
   */
  private fun spansOf(t: Tuple, westYear: Int, loc: ILocation, cdConfig: ChineseDateConfig, config: IZiweiConfig): List<Triple<Tuple, GmtJulDay, GmtJulDay>> {
    val cycle = IChineseDate.getCycleOfYear(westYear)
    val months = runCatching { chineseDateFeature.monthsOf(westYear, loc, cdConfig) }.getOrNull()
    val exists = months?.any { it.number == t.month && it.leap == t.leap } ?: !t.leap
    if (!exists) return emptyList()
    if (t.day > chineseDateFeature.getDaysOf(cycle, t.year, t.month, t.leap)) return emptyList()
    val date = LocalDate.from(chineseDateFeature.getYangDate(cycle, t.year, t.leap, t.month, t.day))

    val dayFrom = chineseDateFeature.dayStart(date, loc, cdConfig)
    val dayTo = chineseDateFeature.dayStart(date.plusDays(1), loc, cdConfig)
    val hourConfig = config.ewConfig.dayHourConfig.hourBranchConfig

    // 只找 [Tuple.hour] 這個時辰：涵蓋日界起點的那一次、日界之後的下一次（子正換日時，子時會被日界切成兩段）
    val starts = listOf(
      hourBranchFeature.getGmtPrevStartOf(dayFrom + EDGE, loc, t.hour, julDayResolver, hourConfig),
      hourBranchFeature.getGmtNextStartOf(dayFrom, loc, t.hour, julDayResolver, hourConfig),
    ).distinct()
    return starts.mapNotNull { from ->
      val to = hourBranchFeature.getGmtNextStartOf(from, loc, t.hour.next(1), julDayResolver, hourConfig)
      val f = maxOf(from, dayFrom)
      val e = minOf(to, dayTo)
      if (e > f) Triple(t, f, e) else null
    }.distinct()
  }

  /** 還沒給的星裡，在候選中位置最分散的幾顆（最能縮小範圍） */
  private fun suggest(tuples: List<Tuple>, clues: Collection<ZiweiClue>, gender: Gender, config: IZiweiConfig): List<Pair<ZStar, Int>> {
    val given = clues.filterIsInstance<ZiweiClue.StarAt>().map { it.star }.toSet() +
      clues.filterIsInstance<ZiweiClue.MainStarsInMainHouse>().flatMap { it.stars }
    val sample = if (tuples.size > SUGGEST_SAMPLE) tuples.shuffled(kotlin.random.Random(0)).take(SUGGEST_SAMPLE) else tuples
    return SUGGESTABLE.filter { it !in given }.map { star ->
      val house = HouseFunctions.map.getValue(star)
      val positions = sample.map { t ->
        val (_, state) = Ziwei.getMainDesc(Ziwei.getStemBranchOf(Ziwei.getMainHouseBranch(t.month, t.hour), Ziwei.getStemOf寅(t.year.stem)))
        house.getBranch(
          HouseCalContext(
            t.year, t.year, Branch.寅.next(t.month - 1), t.month, SolarTerms.立春, t.day, t.hour, state, gender, t.leap, 0, config,
            Ziwei.getMainHouseBranch(t.month, t.hour), purpleStarBranchImplMap, tianyiImplMap
          )
        )
      }.toSet().size
      star to positions
    }.filter { it.second > 1 }.sortedByDescending { it.second }.take(3)
  }

  private fun gmt(lmt: ChronoLocalDateTime<*>, loc: ILocation): GmtJulDay = lmt.toGmtJulDay(loc)

  companion object {
    const val MIN_YEAR = 1600

    /** 一分鐘（以日為單位）：找「涵蓋日界起點的那個時辰」時往後挪一點，日界剛好落在時辰起點也找得到 */
    private const val EDGE = 1.0 / 1440
    /** 超過就不逐一排盤驗證 */
    /**
     * 候選（農曆組合 × 年份）的上限，超過就回 [ZiweiReverseOutcome.TooMany]。
     * 只核對日期時，冷快取（換了地點）一個候選約 3 毫秒、熱的約 1 毫秒；要排盤的派別再除以 [PLATE_COST]
     */
    const val MAX_CANDIDATES = 300

    /** 要排盤的派別，上限縮成幾分之一 */
    const val PLATE_COST = 3
    const val MAX_HITS = 200
    private const val SUGGEST_SAMPLE = 2_000

    /** 建議補給的星：各自由不同的輸入決定（時、月、年干、年支、日） */
    val SUGGESTABLE: List<ZStar> = listOf(
      StarLucky.文昌, StarLucky.左輔, StarLucky.祿存, StarMain.紫微, StarMinor.紅鸞, StarMinor.三台, StarLucky.天魁,
    )

    private fun wrapMonth(m: Int): Int = ((m - 1).mod(12)) + 1

    /** 西元年 → 該年農曆新年後的年干支（1984 ＝ 甲子） */
    fun cycleYearOf(westYear: Int): StemBranch = StemBranch.甲子.next(westYear - 1984)
  }
}

/** 這張盤符不符合 [c] */
fun IPlate.satisfies(c: ZiweiClue): Boolean = when (c) {
  is ZiweiClue.StarAt               -> starMap[c.star]?.stemBranch?.branch == c.branch
  is ZiweiClue.MainHouse            -> mainHouse.branch == c.branch
  is ZiweiClue.BodyHouse            -> bodyHouse.branch == c.branch
  is ZiweiClue.FiveElementState     -> state == c.state
  is ZiweiClue.MainStarsInMainHouse -> (branchStarMap[mainHouse.branch] ?: emptySet()).filterIsInstance<StarMain>().toSet() == c.stars
  is ZiweiClue.BirthTrans           -> transFours[c.star]?.get(FlowType.MAIN) == c.value
}
