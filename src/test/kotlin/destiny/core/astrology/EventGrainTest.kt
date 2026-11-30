package destiny.core.astrology

import kotlin.test.Test
import kotlin.test.assertEquals

class EventGrainTest {

  @Test
  fun canDayLevelTransit() {
    assertEquals(
      mapOf(EventGrain.YEAR to false, EventGrain.MONTH to false, EventGrain.DAY to true, EventGrain.MINUTE to true),
      EventGrain.entries.associateWith { it.canDayLevelTransit }
    )
  }

  @Test
  fun chartGrain() {
    assertEquals(
      mapOf(EventGrain.YEAR to null, EventGrain.MONTH to null, EventGrain.DAY to BirthDataGrain.DAY, EventGrain.MINUTE to BirthDataGrain.MINUTE),
      EventGrain.entries.associateWith { it.chartGrain }
    )
  }

  @Test
  fun totalOrder() {
    assertEquals(listOf(EventGrain.YEAR, EventGrain.MONTH, EventGrain.DAY, EventGrain.MINUTE), EventGrain.entries.sorted())
  }
}
