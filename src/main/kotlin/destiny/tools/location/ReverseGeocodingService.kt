/**
 * @author smallufo
 * Created on 2011/4/12 at 上午11:26:31
 */
package destiny.tools.location

import destiny.core.calendar.ILatLng
import destiny.core.calendar.Lat
import destiny.core.calendar.Lng
import java.util.*
import destiny.tools.defaultLocale

interface ReverseGeocodingService {

  /** @param grain 只有真的要看街道的地方才用 [PlaceGrain.STREET]：它每次都查外部服務 */
  fun reverseGeocoding(lat: Lat, lng: Lng, locale: Locale = defaultLocale, grain: PlaceGrain = PlaceGrain.TOWN): String?

  fun reverseGeocoding(latLng : ILatLng, locale: Locale = defaultLocale, grain: PlaceGrain = PlaceGrain.TOWN) : String? {
    return reverseGeocoding(latLng.lat, latLng.lng, locale, grain)
  }

}
