/**
 * Created by smallufo on 2026-12-28.
 */
package destiny.core.oracles.ganzan

import destiny.core.Gender
import destiny.core.oracles.IOracleViewModel

data class GanzanViewModel(override val matcher: Int,
                           val bgUrl: String,
                           override val question: String? = null,
                           override val gender: Gender? = null) : IOracleViewModel<Ganzan, Int>
