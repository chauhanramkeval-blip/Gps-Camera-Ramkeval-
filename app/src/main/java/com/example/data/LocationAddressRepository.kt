package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume

data class ResolvedAddress(
  val fullAddress: String,
  val streetTitle: String?,
  val cityRegion: String?,
)

class LocationAddressRepository(private val context: Context) {

  private val fusedClient: FusedLocationProviderClient =
    LocationServices.getFusedLocationProviderClient(context)

  fun hasLocationPermission(): Boolean {
    val fine =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val coarse =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  fun isLocationEnabled(): Boolean {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
      ?: return false
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      manager.isLocationEnabled
    } else {
      @Suppress("DEPRECATION")
      manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
        manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }
  }

  @SuppressLint("MissingPermission")
  fun observeLocationUpdates(): Flow<Location> = callbackFlow {
    if (!hasLocationPermission()) {
      close()
      return@callbackFlow
    }

    val request =
      LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2_000L)
        .setMinUpdateIntervalMillis(1_000L)
        .setMinUpdateDistanceMeters(0.5f)
        .build()

    val callback =
      object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
          result.lastLocation?.let { location -> trySend(location) }
        }
      }

    try {
      fusedClient.lastLocation
        .addOnSuccessListener { last ->
          if (last != null) {
            trySend(last)
          }
        }
      fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
    } catch (_: Exception) {
      close()
      return@callbackFlow
    }

    awaitClose {
      try {
        fusedClient.removeLocationUpdates(callback)
      } catch (_: Exception) {
        // Ignore cleanup failures if Play Services disconnected
      }
    }
  }

  suspend fun reverseGeocode(latitude: Double, longitude: Double): ResolvedAddress? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(context, Locale.getDefault())
    val addresses =
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          suspendCancellableCoroutine<List<Address>> { continuation ->
            geocoder.getFromLocation(
              latitude,
              longitude,
              1,
              object : Geocoder.GeocodeListener {
                override fun onGeocode(result: MutableList<Address>) {
                  if (continuation.isActive) {
                    continuation.resume(result)
                  }
                }

                override fun onError(errorMessage: String?) {
                  if (continuation.isActive) {
                    continuation.resume(emptyList())
                  }
                }
              },
            )
          }
        } else {
          withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            geocoder.getFromLocation(latitude, longitude, 1).orEmpty()
          }
        }
      } catch (_: IOException) {
        emptyList()
      } catch (_: IllegalArgumentException) {
        emptyList()
      }

    val best = addresses.firstOrNull() ?: return null
    val fullLine = best.getAddressLine(0)?.takeIf { it.isNotBlank() }
    val streetParts = listOfNotNull(best.subThoroughfare, best.thoroughfare, best.subLocality)
      .filter { it.isNotBlank() }
      .joinToString(" ")
      .ifBlank { null }
    val cityParts = listOfNotNull(best.locality, best.adminArea, best.countryName)
      .filter { it.isNotBlank() }
      .distinct()
      .joinToString(", ")
      .ifBlank { null }

    val assembled =
      fullLine ?: listOfNotNull(streetParts, cityParts).joinToString(", ").ifBlank { return null }

    return ResolvedAddress(
      fullAddress = assembled,
      streetTitle = streetParts ?: best.featureName?.takeIf { it.isNotBlank() },
      cityRegion = cityParts,
    )
  }
}
