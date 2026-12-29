/**
 * Created by smallufo on 2024-10-30.
 */
package destiny.core

import destiny.core.calendar.locationOf
import destiny.tools.KotlinLogging
import destiny.tools.ai.model.Domain
import destiny.tools.serializers.IBirthDataNamePlaceSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.contextual
import java.time.LocalDateTime
import java.util.*
import kotlin.test.Test
import kotlin.test.assertEquals

class SynastryModelTest {

  private val logger = KotlinLogging.logger { }

  private val json = Json {
    encodeDefaults = false
    prettyPrint = true
    serializersModule = SerializersModule {
      contextual(IBirthDataNamePlaceSerializer)
    }
  }

  @Test
  fun testSerializeDeserialize() {
    val loc = locationOf(Locale.TAIWAN)
    val inner = BirthDataNamePlace(Gender.M, LocalDateTime.of(1990, 1, 1, 12, 0), loc, "小明", "台北市")
    val outer = BirthDataNamePlace(Gender.F, LocalDateTime.of(1994, 7, 1, 12, 0), loc, "小花", "台北市")

    val request = SynastryModel(inner, outer, SynastryGrain.INNER_FULL_OUTER_DATE, Domain.Bdnp.HOROSCOPE)

    json.encodeToString(request).also { rawJson ->
      logger.info { "raw json = $rawJson" }
      json.decodeFromString<SynastryModel>(rawJson).also { deserialized ->
        assertEquals(request , deserialized)
      }
    }
  }

  /** 2026-12-29 以前產生的合盤圖網址（留在 LINE 的舊訊息裡）帶著已移除的 relationship，要照樣讀得回來 */
  @Test
  fun `old json with relationship is still readable`() {
    val loc = locationOf(Locale.TAIWAN)
    val inner = BirthDataNamePlace(Gender.M, LocalDateTime.of(1990, 1, 1, 12, 0), loc, "小明", "台北市")
    val model = SynastryModel(inner, inner, SynastryGrain.BOTH_FULL, Domain.Bdnp.HOROSCOPE)
    val old = json.encodeToString(model).trimEnd().removeSuffix("}") + ""","relationship":"LOVE"}"""
    assertEquals(model, Json(json) { ignoreUnknownKeys = true }.decodeFromString<SynastryModel>(old))
  }
}
