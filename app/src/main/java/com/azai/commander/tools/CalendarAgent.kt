package com.azai.commander.tools

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CalendarAgent(private val context: Context) {

    fun getUpcomingMeetings(): String {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return "Calendar permission nahi hai. Powers tab se permissions allow kar bhai."
        }
        val now = System.currentTimeMillis()
        val end = now + 7L * 24 * 60 * 60 * 1000 // next 7 days
        val projection = arrayOf(
            CalendarContract.Events.TITLE,
            CalendarContract.Events.DTSTART,
            CalendarContract.Events.EVENT_LOCATION
        )
        val selection = "${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} <= ?"
        val args = arrayOf(now.toString(), end.toString())
        val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        val lines = mutableListOf<String>()

        context.contentResolver.query(
            CalendarContract.Events.CONTENT_URI,
            projection,
            selection,
            args,
            "${CalendarContract.Events.DTSTART} ASC"
        )?.use { cursor ->
            while (cursor.moveToNext() && lines.size < 10) {
                val title = cursor.getString(0) ?: "Untitled Meeting"
                val startMs = cursor.getLong(1)
                val loc = cursor.getString(2).orEmpty()
                val locPart = if (loc.isNotBlank()) " @ $loc" else ""
                lines.add("- ${fmt.format(Date(startMs))}: $title$locPart")
            }
        }
        return if (lines.isEmpty()) "Agle 7 din mein koi scheduled meeting nahi hai." else lines.joinToString("\n")
    }

    fun createMeeting(title: String, minutesFromNow: Int, durationMinutes: Int): String {
        val startMs = System.currentTimeMillis() + minutesFromNow.coerceAtLeast(1) * 60_000L
        val endMs = startMs + durationMinutes.coerceAtLeast(15) * 60_000L
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return "Calendar meeting khol di: '$title' ($durationMinutes min)."
    }
}
