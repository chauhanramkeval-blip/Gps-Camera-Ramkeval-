package com.example.ui.camera

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.StampFormatters
import com.example.data.StampSettings
import com.example.data.StampStyle
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StampSettingsSheet(
  settings: StampSettings,
  onSelectStyle: (StampStyle) -> Unit,
  onCustomTitleChange: (String) -> Unit,
  onCustomNoteChange: (String) -> Unit,
  onToggleMapBadge: (Boolean) -> Unit,
  onToggleAddress: (Boolean) -> Unit,
  onToggleCoordinates: (Boolean) -> Unit,
  onToggleAccuracy: (Boolean) -> Unit,
  onToggleAltitude: (Boolean) -> Unit,
  onToggleManualDateTime: (Boolean) -> Unit,
  onManualDateTimeChange: (Long) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var showDatePicker by remember { mutableStateOf(false) }
  var showTimePicker by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    modifier = Modifier.testTag("stamp_settings_sheet"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .navigationBarsPadding()
        .padding(bottom = 20.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.settings_sheet_title),
          style = MaterialTheme.typography.titleLarge,
        )
        if (settings.customTitle.isNotEmpty() || settings.customNote.isNotEmpty()) {
          TextButton(
            onClick = {
              onCustomTitleChange("")
              onCustomNoteChange("")
            },
            modifier = Modifier.testTag("clear_stamp_text_button"),
          ) {
            Text(stringResource(R.string.action_clear))
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = stringResource(R.string.settings_style_label),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        StyleOptionCard(
          style = StampStyle.CLASSIC_DARK,
          title = stringResource(R.string.style_classic_dark),
          selected = settings.style == StampStyle.CLASSIC_DARK,
          onClick = { onSelectStyle(StampStyle.CLASSIC_DARK) },
          modifier = Modifier.weight(1f).testTag("style_classic_dark_button"),
        )
        StyleOptionCard(
          style = StampStyle.MINIMAL_TRANSPARENT,
          title = stringResource(R.string.style_minimal),
          selected = settings.style == StampStyle.MINIMAL_TRANSPARENT,
          onClick = { onSelectStyle(StampStyle.MINIMAL_TRANSPARENT) },
          modifier = Modifier.weight(1f).testTag("style_minimal_button"),
        )
        StyleOptionCard(
          style = StampStyle.FIELD_REPORT,
          title = stringResource(R.string.style_field_report),
          selected = settings.style == StampStyle.FIELD_REPORT,
          onClick = { onSelectStyle(StampStyle.FIELD_REPORT) },
          modifier = Modifier.weight(1f).testTag("style_field_report_button"),
        )
      }

      Spacer(modifier = Modifier.height(20.dp))
      Text(
        text = stringResource(R.string.settings_datetime_label),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(6.dp))

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant)
      ) {
        FieldToggleRow(
          icon = Icons.Outlined.Schedule,
          label = stringResource(R.string.settings_use_manual_datetime),
          checked = settings.useManualDateTime,
          onCheckedChange = onToggleManualDateTime,
          testTag = "toggle_manual_datetime",
        )

        AnimatedVisibility(visible = settings.useManualDateTime) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = StampFormatters.formatTimestamp(settings.manualDateTimeMillis),
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
              ),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.testTag("manual_datetime_preview"),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("pick_date_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.CalendarToday,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_pick_date))
              }
              OutlinedButton(
                onClick = { showTimePicker = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("pick_time_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Schedule,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_pick_time))
              }
            }
          }
        }

        if (!settings.useManualDateTime) {
          Text(
            text = stringResource(R.string.settings_live_time_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 48.dp, end = 16.dp, bottom = 12.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(20.dp))

      val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        cursorColor = MaterialTheme.colorScheme.primary,
      )

      OutlinedTextField(
        value = settings.customTitle,
        onValueChange = onCustomTitleChange,
        label = { Text(stringResource(R.string.settings_custom_title_label)) },
        placeholder = { Text(stringResource(R.string.settings_custom_title_placeholder)) },
        leadingIcon = {
          Icon(imageVector = Icons.Outlined.Title, contentDescription = null)
        },
        trailingIcon = {
          if (settings.customTitle.isNotEmpty()) {
            IconButton(onClick = { onCustomTitleChange("") }) {
              Icon(imageVector = Icons.Outlined.Clear, contentDescription = stringResource(R.string.action_clear))
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = fieldColors,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("custom_title_input"),
      )

      Spacer(modifier = Modifier.height(12.dp))

      OutlinedTextField(
        value = settings.customNote,
        onValueChange = onCustomNoteChange,
        label = { Text(stringResource(R.string.settings_custom_note_label)) },
        placeholder = { Text(stringResource(R.string.settings_custom_note_placeholder)) },
        leadingIcon = {
          Icon(imageVector = Icons.Outlined.EditNote, contentDescription = null)
        },
        trailingIcon = {
          if (settings.customNote.isNotEmpty()) {
            IconButton(onClick = { onCustomNoteChange("") }) {
              Icon(imageVector = Icons.Outlined.Clear, contentDescription = stringResource(R.string.action_clear))
            }
          }
        },
        maxLines = 2,
        shape = RoundedCornerShape(14.dp),
        colors = fieldColors,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("custom_note_input"),
      )

      Spacer(modifier = Modifier.height(20.dp))
      Text(
        text = stringResource(R.string.settings_fields_label),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(6.dp))

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant)
      ) {
        FieldToggleRow(
          icon = Icons.Outlined.Map,
          label = stringResource(R.string.field_map_badge),
          checked = settings.showMapBadge,
          onCheckedChange = onToggleMapBadge,
          testTag = "toggle_map_badge",
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        FieldToggleRow(
          icon = Icons.Outlined.LocationOn,
          label = stringResource(R.string.field_address),
          checked = settings.showAddress,
          onCheckedChange = onToggleAddress,
          testTag = "toggle_address",
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        FieldToggleRow(
          icon = Icons.Outlined.GpsFixed,
          label = stringResource(R.string.field_coordinates),
          checked = settings.showCoordinates,
          onCheckedChange = onToggleCoordinates,
          testTag = "toggle_coordinates",
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        FieldToggleRow(
          icon = Icons.Outlined.MyLocation,
          label = stringResource(R.string.field_accuracy),
          checked = settings.showAccuracy,
          onCheckedChange = onToggleAccuracy,
          testTag = "toggle_accuracy",
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        FieldToggleRow(
          icon = Icons.Outlined.Terrain,
          label = stringResource(R.string.field_altitude),
          checked = settings.showAltitude,
          onCheckedChange = onToggleAltitude,
          testTag = "toggle_altitude",
        )
      }

      Spacer(modifier = Modifier.height(20.dp))

      Button(
        onClick = onDismiss,
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .testTag("settings_done_button"),
      ) {
        Text(
          text = stringResource(R.string.action_done),
          style = MaterialTheme.typography.labelLarge,
        )
      }
    }
  }

  if (showDatePicker) {
    val initialUtcMillis = remember(settings.manualDateTimeMillis) {
      localMillisToUtcDatePickerMillis(settings.manualDateTimeMillis)
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            datePickerState.selectedDateMillis?.let { utcDateMillis ->
              val updated = mergeDateIntoLocalMillis(settings.manualDateTimeMillis, utcDateMillis)
              onManualDateTimeChange(updated)
            }
            showDatePicker = false
          },
          modifier = Modifier.testTag("confirm_date_picker_button"),
        ) {
          Text(stringResource(R.string.action_set))
        }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    ) {
      DatePicker(state = datePickerState)
    }
  }

  if (showTimePicker) {
    val cal = remember(settings.manualDateTimeMillis) {
      Calendar.getInstance().apply { timeInMillis = settings.manualDateTimeMillis }
    }
    val timePickerState = rememberTimePickerState(
      initialHour = cal.get(Calendar.HOUR_OF_DAY),
      initialMinute = cal.get(Calendar.MINUTE),
      is24Hour = false,
    )
    AlertDialog(
      onDismissRequest = { showTimePicker = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text(stringResource(R.string.picker_time_title)) },
      text = {
        Box(
          modifier = Modifier.fillMaxWidth(),
          contentAlignment = Alignment.Center,
        ) {
          TimePicker(state = timePickerState)
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            val updated = Calendar.getInstance().apply {
              timeInMillis = settings.manualDateTimeMillis
              set(Calendar.HOUR_OF_DAY, timePickerState.hour)
              set(Calendar.MINUTE, timePickerState.minute)
              set(Calendar.SECOND, 0)
              set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            onManualDateTimeChange(updated)
            showTimePicker = false
          },
          modifier = Modifier.testTag("confirm_time_picker_button"),
        ) {
          Text(stringResource(R.string.action_set))
        }
      },
      dismissButton = {
        TextButton(onClick = { showTimePicker = false }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }
}

private fun localMillisToUtcDatePickerMillis(localMillis: Long): Long {
  val localCal = Calendar.getInstance().apply { timeInMillis = localMillis }
  return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
    clear()
    set(
      localCal.get(Calendar.YEAR),
      localCal.get(Calendar.MONTH),
      localCal.get(Calendar.DAY_OF_MONTH),
    )
  }.timeInMillis
}

private fun mergeDateIntoLocalMillis(baseLocalMillis: Long, selectedUtcMillis: Long): Long {
  val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
    timeInMillis = selectedUtcMillis
  }
  return Calendar.getInstance().apply {
    timeInMillis = baseLocalMillis
    set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
    set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
    set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
  }.timeInMillis
}

@Composable
private fun StyleOptionCard(
  style: StampStyle,
  title: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
  val bgColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant

  Column(
    modifier = modifier
      .clip(RoundedCornerShape(14.dp))
      .background(bgColor)
      .border(width = if (selected) 2.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .padding(10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(44.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(Color(0xFF26303C)),
      contentAlignment = Alignment.BottomCenter,
    ) {
      when (style) {
        StampStyle.CLASSIC_DARK -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(4.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(Color(0xCC0B0D10))
              .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .size(14.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f))
            )
            Spacer(modifier = Modifier.width(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Box(modifier = Modifier.fillMaxWidth(0.9f).height(3.dp).background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(2.dp)))
              Box(modifier = Modifier.fillMaxWidth(0.65f).height(2.5.dp).background(Color.White.copy(alpha = 0.5f), RoundedCornerShape(2.dp)))
            }
          }
        }
        StampStyle.MINIMAL_TRANSPARENT -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .width(2.5.dp)
                .height(14.dp)
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(1.dp))
            )
            Spacer(modifier = Modifier.width(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Box(modifier = Modifier.fillMaxWidth(0.85f).height(3.dp).background(Color.White, RoundedCornerShape(2.dp)))
              Box(modifier = Modifier.fillMaxWidth(0.55f).height(2.5.dp).background(Color.White.copy(alpha = 0.65f), RoundedCornerShape(2.dp)))
            }
          }
        }
        StampStyle.FIELD_REPORT -> {
          Column(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth().height(5.dp).background(MaterialTheme.colorScheme.primary))
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xE00B0D10))
                .padding(4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(modifier = Modifier.size(11.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f), RoundedCornerShape(2.dp)))
              Spacer(modifier = Modifier.width(4.dp))
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(modifier = Modifier.fillMaxWidth(0.85f).height(2.5.dp).background(Color.White, RoundedCornerShape(1.dp)))
                Box(modifier = Modifier.fillMaxWidth(0.6f).height(2.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(1.dp)))
              }
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = title,
      fontSize = 11.5.sp,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
    )
  }
}

@Composable
private fun FieldToggleRow(
  icon: ImageVector,
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onCheckedChange(!checked) }
      .padding(horizontal = 16.dp, vertical = 10.dp)
      .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(20.dp),
    )
    Spacer(modifier = Modifier.width(12.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.weight(1f),
    )
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
        checkedTrackColor = MaterialTheme.colorScheme.primary,
      ),
    )
  }
}
