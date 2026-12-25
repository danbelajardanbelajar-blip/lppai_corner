package id.my.lppai.corner.prayer

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

data class DetectedLocation(
    val latitude: Double,
    val longitude: Double,
    val cityName: String,
    val isGpsDetected: Boolean,
)

object LocationHelper {

    private const val UNKNOWN_CITY = "Lokasi GPS saat ini"
    private const val GEOCODER_TIMEOUT_MS = 5000L

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun fetchCurrentLocation(
        context: Context,
        onResult: (DetectedLocation) -> Unit,
    ) {
        if (!hasLocationPermission(context)) {
            onResult(
                DetectedLocation(
                    latitude = PrayerTimeCalculator.DEFAULT_LAT,
                    longitude = PrayerTimeCalculator.DEFAULT_LNG,
                    cityName = "${PrayerTimeCalculator.DEFAULT_CITY} (Default)",
                    isGpsDetected = false
                )
            )
            return
        }

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()

        fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
            .addOnSuccessListener { location ->
                if (location != null) {
                    resolveCityName(context, location.latitude, location.longitude) { city ->
                        onResult(
                            DetectedLocation(
                                latitude = location.latitude,
                                longitude = location.longitude,
                                cityName = city,
                                isGpsDetected = true
                            )
                        )
                    }
                } else {
                    fusedClient.lastLocation
                        .addOnSuccessListener { lastLoc ->
                            if (lastLoc != null) {
                                resolveCityName(context, lastLoc.latitude, lastLoc.longitude) { city ->
                                    onResult(
                                        DetectedLocation(
                                            latitude = lastLoc.latitude,
                                            longitude = lastLoc.longitude,
                                            cityName = city,
                                            isGpsDetected = true
                                        )
                                    )
                                }
                            } else {
                                onResult(
                                    DetectedLocation(
                                        latitude = PrayerTimeCalculator.DEFAULT_LAT,
                                        longitude = PrayerTimeCalculator.DEFAULT_LNG,
                                        cityName = "${PrayerTimeCalculator.DEFAULT_CITY} (Default)",
                                        isGpsDetected = false
                                    )
                                )
                            }
                        }
                        .addOnFailureListener {
                            onResult(
                                DetectedLocation(
                                    latitude = PrayerTimeCalculator.DEFAULT_LAT,
                                    longitude = PrayerTimeCalculator.DEFAULT_LNG,
                                    cityName = "${PrayerTimeCalculator.DEFAULT_CITY} (Default)",
                                    isGpsDetected = false
                                )
                            )
                        }
                }
            }
            .addOnFailureListener {
                onResult(
                    DetectedLocation(
                        latitude = PrayerTimeCalculator.DEFAULT_LAT,
                        longitude = PrayerTimeCalculator.DEFAULT_LNG,
                        cityName = "${PrayerTimeCalculator.DEFAULT_CITY} (Default)",
                        isGpsDetected = false
                    )
                )
            }
    }

    /** [onCityResolved] selalu dipanggil tepat sekali di main thread, termasuk saat geocoder gagal. */
    @Suppress("DEPRECATION")
    private fun resolveCityName(
        context: Context,
        latitude: Double,
        longitude: Double,
        onCityResolved: (String) -> Unit,
    ) {
        val mainHandler = Handler(Looper.getMainLooper())
        val delivered = AtomicBoolean(false)
        fun deliver(addresses: List<Address>?) {
            if (!delivered.compareAndSet(false, true)) return
            val addr = addresses?.firstOrNull()
            // Geocoder Indonesia: subLocality = desa/kelurahan, locality = kecamatan,
            // subAdminArea = kabupaten/kota. Bila desa tidak tersedia, tampilkan provinsi.
            val desa = addr?.subLocality?.takeIf { it.isNotBlank() }
            val kecamatan = addr?.locality?.takeIf { it.isNotBlank() }
            val kabupaten = (addr?.subAdminArea ?: addr?.adminArea)?.takeIf { it.isNotBlank() }
            val city = if (desa != null) {
                listOfNotNull("Desa $desa".takeUnless { desa.startsWith("Desa ") || desa.startsWith("Kel") } ?: desa,
                    kecamatan?.let { if (it.startsWith("Kec")) it else "Kec. $it" },
                    kabupaten)
            } else {
                listOfNotNull(kecamatan?.let { if (it.startsWith("Kec")) it else "Kec. $it" }, kabupaten, addr?.adminArea)
            }.distinct().joinToString(", ")
            mainHandler.post { onCityResolved(city.ifBlank { UNKNOWN_CITY }) }
        }

        // Nama kota hanya pelengkap; jangan menahan koordinat GPS terlalu lama.
        mainHandler.postDelayed({ deliver(null) }, GEOCODER_TIMEOUT_MS)

        val geocoder = Geocoder(context.applicationContext, Locale("id", "ID"))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) = deliver(addresses)
                    override fun onError(errorMessage: String?) = deliver(null)
                })
            } catch (_: Exception) {
                deliver(null)
            }
        } else {
            // Versi lama memakai jaringan secara sinkron, jadi harus di luar main thread
            thread(name = "lppai-geocoder") {
                deliver(
                    try {
                        geocoder.getFromLocation(latitude, longitude, 1)
                    } catch (_: Exception) {
                        null
                    }
                )
            }
        }
    }
}
