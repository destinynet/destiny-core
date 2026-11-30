/**
 * Created by smallufo on 2025-01-27.
 */
package destiny.core.astrology

import destiny.tools.JSerializable
import kotlinx.serialization.Serializable

@Serializable
/** @param house 宮號 1..12 */
data class RulingHouse(val house: Int, val sign: ZodiacSign) : JSerializable
