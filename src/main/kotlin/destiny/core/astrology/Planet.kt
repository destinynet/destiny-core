/**
 * Created by smallufo on 2017-12-27.
 */
package destiny.core.astrology

import destiny.tools.Lang
import destiny.core.DayNight
import destiny.core.IPoints
import destiny.core.Point
import destiny.tools.serializers.astrology.PlanetSerializer
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

@Serializable(with = PlanetSerializer::class)
sealed class Planet(nameKey: String,
                    abbrKey: String,
                    unicode: Char) : Star(nameKey, abbrKey, Star::class.qualifiedName!! , unicode) , Comparable<Planet> {

  object SUN     : Planet("Planet.SUN"    , "Planet.SUN_ABBR" , '☉')
  object MOON    : Planet("Planet.MOON", "Planet.MOON_ABBR", '☽')
  object MERCURY : Planet("Planet.MERCURY", "Planet.MERCURY_ABBR", '☿')
  object VENUS   : Planet("Planet.VENUS", "Planet.VENUS_ABBR", '♀')
  object MARS    : Planet("Planet.MARS", "Planet.MARS_ABBR", '♂')
  object JUPITER : Planet("Planet.JUPITER", "Planet.JUPITER_ABBR", '♃')
  object SATURN  : Planet("Planet.SATURN", "Planet.SATURN_ABBR", '♄')
  object URANUS  : Planet("Planet.URANUS", "Planet.URANUS_ABBR", '♅')
  object NEPTUNE : Planet("Planet.NEPTUNE", "Planet.NEPTUNE_ABBR", '♆')
  object PLUTO   : Planet("Planet.PLUTO", "Planet.PLUTO_ABBR", '♇')

  override fun compareTo(other: Planet): Int {
    if (this === other)
      return 0
    return values.indexOf(this) - values.indexOf(other)
  }

  /** 會不會停滯、逆行：日月不會。不依日夜盤而變，所以放在型別上（吉凶星則不然，見 Relocation） */
  val isStationaryPossible: Boolean
    get() = this !== SUN && this !== MOON

  /** 古典的晝夜歸屬：日木土為晝星、月金火為夜星，水星兩可（null）。固定不變，所以放在型別上；得時／不得時拿它對照盤的日夜 */
  val sect: DayNight?
    get() = when (this) {
      SUN, JUPITER, SATURN -> DayNight.DAY
      MOON, VENUS, MARS    -> DayNight.NIGHT
      else                 -> null
    }

  companion object : IPoints<Planet> {

    override val type: KClass<out Point> = Planet::class

    val classicalArray by lazy { arrayOf(SUN, MOON, MERCURY, VENUS, MARS, JUPITER, SATURN) }
    val classicalList by lazy { listOf(*classicalArray) }
    val classicalSet by lazy { setOf(*classicalArray) }

    /** 迦勒底星序：從地球看去由慢到快。行星時的輪替、面（十度區）都依它 */
    val chaldeanList by lazy { listOf(SATURN, JUPITER, MARS, SUN, VENUS, MERCURY, MOON) }

    /** 古典七曜去掉日月的五顆（水金火木土），也就是古典行星裡會停滯、逆行的那幾顆（[isStationaryPossible]） */
    val classicalNonLuminaryList by lazy { classicalList.filter { it.isStationaryPossible } }

    override val values by lazy { arrayOf(*classicalArray, URANUS, NEPTUNE, PLUTO) }
    val list by lazy { listOf(*values) }
    val planetSet by lazy { setOf(*values) }

    /** 外行星（木土天海冥）：慢星，推運與行運的容許度常以此分組 */
    val outerSet by lazy { setOf(JUPITER, SATURN, URANUS, NEPTUNE, PLUTO) }

    private val weekPlanets by lazy {
      arrayOf(SUN, MOON, MARS, MERCURY, JUPITER, VENUS, SATURN)
    }

    /** 星期的主星（週日太陽、週一月亮…）。@param isoDayOfWeek 1＝週一 … 7＝週日 */
    fun dayRuler(isoDayOfWeek: Int): Planet {
      require(isoDayOfWeek in 1..7) { "isoDayOfWeek($isoDayOfWeek) should be between 1 (Monday) and 7 (Sunday)" }
      return weekPlanets[isoDayOfWeek % 7]
    }

    fun Planet.aheadOf(planet: Planet): Int {
      require(weekPlanets.contains(this))
      require(weekPlanets.contains(planet))
      return (this.weekIndex() - planet.weekIndex()).let {
        if (it < 0)
          it + 7
        else
          it
      }
    }

    private fun Planet.weekIndex() = weekPlanets.indexOf(this)

    override fun fromString(value: String, lang: Lang): Planet? {
      return values.firstOrNull {
        it.getTitle(lang).equals(value, ignoreCase = true)
      }
    }
  }
}
