package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.stampDataStore: DataStore<Preferences> by preferencesDataStore(name = "geostamp_settings")

class SettingsRepository(private val context: Context) {

  private object Keys {
    val STAMP_STYLE = stringPreferencesKey("stamp_style")
    val CUSTOM_TITLE = stringPreferencesKey("custom_title")
    val CUSTOM_NOTE = stringPreferencesKey("custom_note")
    val SHOW_MAP_BADGE = booleanPreferencesKey("show_map_badge")
    val SHOW_ADDRESS = booleanPreferencesKey("show_address")
    val SHOW_COORDINATES = booleanPreferencesKey("show_coordinates")
    val SHOW_ACCURACY = booleanPreferencesKey("show_accuracy")
    val SHOW_ALTITUDE = booleanPreferencesKey("show_altitude")
    val FLASH_OPTION = stringPreferencesKey("flash_option")
    val USE_MANUAL_DATE_TIME = booleanPreferencesKey("use_manual_date_time")
    val MANUAL_DATE_TIME_MILLIS = longPreferencesKey("manual_date_time_millis")
  }

  val settingsFlow: Flow<StampSettings> =
    context.stampDataStore.data
      .catch { exception ->
        if (exception is IOException) {
          emit(androidx.datastore.preferences.core.emptyPreferences())
        } else {
          throw exception
        }
      }
      .map { prefs ->
        StampSettings(
          style = StampStyle.fromKey(prefs[Keys.STAMP_STYLE]),
          customTitle = prefs[Keys.CUSTOM_TITLE] ?: "",
          customNote = prefs[Keys.CUSTOM_NOTE] ?: "",
          showMapBadge = prefs[Keys.SHOW_MAP_BADGE] ?: true,
          showAddress = prefs[Keys.SHOW_ADDRESS] ?: true,
          showCoordinates = prefs[Keys.SHOW_COORDINATES] ?: true,
          showAccuracy = prefs[Keys.SHOW_ACCURACY] ?: true,
          showAltitude = prefs[Keys.SHOW_ALTITUDE] ?: false,
          flashOption = FlashOption.fromKey(prefs[Keys.FLASH_OPTION]),
          useManualDateTime = prefs[Keys.USE_MANUAL_DATE_TIME] ?: false,
          manualDateTimeMillis = prefs[Keys.MANUAL_DATE_TIME_MILLIS] ?: System.currentTimeMillis(),
        )
      }

  suspend fun setStyle(style: StampStyle) {
    context.stampDataStore.edit { it[Keys.STAMP_STYLE] = style.storageKey }
  }

  suspend fun setCustomTitle(title: String) {
    context.stampDataStore.edit { it[Keys.CUSTOM_TITLE] = title.take(48) }
  }

  suspend fun setCustomNote(note: String) {
    context.stampDataStore.edit { it[Keys.CUSTOM_NOTE] = note.take(96) }
  }

  suspend fun setShowMapBadge(enabled: Boolean) {
    context.stampDataStore.edit { it[Keys.SHOW_MAP_BADGE] = enabled }
  }

  suspend fun setShowAddress(enabled: Boolean) {
    context.stampDataStore.edit { it[Keys.SHOW_ADDRESS] = enabled }
  }

  suspend fun setShowCoordinates(enabled: Boolean) {
    context.stampDataStore.edit { it[Keys.SHOW_COORDINATES] = enabled }
  }

  suspend fun setShowAccuracy(enabled: Boolean) {
    context.stampDataStore.edit { it[Keys.SHOW_ACCURACY] = enabled }
  }

  suspend fun setShowAltitude(enabled: Boolean) {
    context.stampDataStore.edit { it[Keys.SHOW_ALTITUDE] = enabled }
  }

  suspend fun setFlashOption(flashOption: FlashOption) {
    context.stampDataStore.edit { it[Keys.FLASH_OPTION] = flashOption.storageKey }
  }

  suspend fun setUseManualDateTime(enabled: Boolean) {
    context.stampDataStore.edit { prefs ->
      prefs[Keys.USE_MANUAL_DATE_TIME] = enabled
      if (enabled && prefs[Keys.MANUAL_DATE_TIME_MILLIS] == null) {
        prefs[Keys.MANUAL_DATE_TIME_MILLIS] = System.currentTimeMillis()
      }
    }
  }

  suspend fun setManualDateTimeMillis(millis: Long) {
    context.stampDataStore.edit { it[Keys.MANUAL_DATE_TIME_MILLIS] = millis }
  }
}
