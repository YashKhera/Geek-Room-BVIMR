package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.provider.CalendarContract
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.example.data.MemberProfile
import com.example.data.domainLabel
import com.example.data.localDateToUtcMidnight
import com.example.data.utcMidnightToLocal
import com.example.ui.room.FieldLabel
import com.example.ui.room.RoomChip
import com.example.ui.room.RoomChoices
import com.example.ui.room.RoomField
import com.example.ui.room.RoomQuietButton
import com.google.firebase.Timestamp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Always English, because the text is stored and shown to every member. */
fun formatWhen(at: Timestamp): String =
    SimpleDateFormat("EEE, d MMM yyyy · h:mm a", Locale.ENGLISH).format(at.toDate())

/** Domain choices as chips. An empty string stands for the whole chapter. */
@Composable
fun DomainChips(label: String, options: List<String>, selected: String, blankLabel: String? = null, onSelect: (String) -> Unit) {
    RoomChoices(
        options, selected,
        text = { if (it.isEmpty() && blankLabel != null) blankLabel else domainLabel(it) },
        label = label, onSelect = onSelect
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimeField(label: String, value: Timestamp?, emptyText: String = "Choose date & time", onChange: (Timestamp?) -> Unit) {
    var pickingDate by remember { mutableStateOf(false) }
    var pickedDate by remember { mutableStateOf<Long?>(null) }
    val current = remember(value) { Calendar.getInstance().apply { if (value != null) time = value.toDate() } }

    Column {
        FieldLabel(label, Modifier.padding(bottom = 6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoomQuietButton(value?.let(::formatWhen) ?: emptyText, Modifier.weight(1f)) { pickingDate = true }
            if (value != null) TextButton(onClick = { onChange(null) }) { Text("Clear") }
        }
    }

    if (pickingDate) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = localDateToUtcMidnight(current.timeInMillis))
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(
                    enabled = dateState.selectedDateMillis != null,
                    onClick = {
                        pickedDate = dateState.selectedDateMillis
                        pickingDate = false
                    }
                ) { Text("Next") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancel") } }
        ) { DatePicker(state = dateState) }
    }

    pickedDate?.let { date ->
        val timeState = rememberTimePickerState(
            initialHour = if (value != null) current.get(Calendar.HOUR_OF_DAY) else 16,
            initialMinute = if (value != null) current.get(Calendar.MINUTE) else 0,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { pickedDate = null },
            title = { Text("Choose a time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    onChange(Timestamp(Date(utcMidnightToLocal(date, timeState.hour, timeState.minute))))
                    pickedDate = null
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { pickedDate = null }) { Text("Cancel") } }
        )
    }
}

/** Search-and-tap member selection; selected people always stay visible. */
@Composable
fun MemberMultiPicker(label: String, members: List<MemberProfile>, selected: List<String>, max: Int, onChange: (List<String>) -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = members.filter { it.id in selected } + members.filter {
        it.id !in selected && query.isNotBlank() && it.displayName.contains(query.trim(), ignoreCase = true)
    }.take(8)
    RoomField(label, query, hint = "Type a name") { query = it }
    if (shown.isNotEmpty()) Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEach { member ->
            val isSelected = member.id in selected
            RoomChip(member.displayName, isSelected, enabled = isSelected || selected.size < max) {
                onChange(if (isSelected) selected - member.id else selected + member.id)
            }
        }
    }
}

/** Picks one person: type to narrow the list, or scroll through everyone. */
@Composable
fun MemberPicker(label: String, members: List<MemberProfile>, selectedId: String?, onSelect: (MemberProfile) -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = members.filter { it.id == selectedId } +
        members.filter { it.id != selectedId && it.displayName.contains(query.trim(), ignoreCase = true) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RoomField(label, query, hint = "Type a name") { query = it }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            shown.forEach { RoomChip(it.displayName, it.id == selectedId) { onSelect(it) } }
        }
    }
}

@Composable
fun QrImage(text: String, modifier: Modifier = Modifier) {
    val image = remember(text) {
        // One pixel per module, scaled up without smoothing. The quiet zone is part of the image.
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 3))
        val pixels = IntArray(matrix.width * matrix.height) { i ->
            if (matrix.get(i % matrix.width, i / matrix.width)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
        Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    Image(bitmap = image, contentDescription = "QR code", modifier = modifier, filterQuality = FilterQuality.None)
}

/** Opens Google's scanner, which needs no camera permission from this app. */
fun scanQr(context: Context, onError: (String) -> Unit, onResult: (String) -> Unit) {
    val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
    GmsBarcodeScanning.getClient(context, options).startScan()
        .addOnSuccessListener { barcode -> onResult(barcode.rawValue.orEmpty()) }
        .addOnFailureListener { onError("The scanner could not start. Check your connection and try again.") }
}

fun openIntent(context: Context, intent: Intent, missingApp: String) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, missingApp, Toast.LENGTH_LONG).show()
    }
}

fun addToPhoneCalendar(context: Context, title: String, place: String, startsAt: Timestamp) {
    val start = startsAt.toDate().time
    openIntent(
        context,
        Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + 60 * 60 * 1000L)
            .putExtra(CalendarContract.Events.TITLE, title)
            .putExtra(CalendarContract.Events.EVENT_LOCATION, place),
        "No calendar app found on this phone."
    )
}
