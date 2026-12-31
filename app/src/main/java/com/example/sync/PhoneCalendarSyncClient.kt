package com.example.sync

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.example.data.local.HabitDao
import com.example.data.local.PlanBlockEntity
import com.example.data.local.PreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.TimeZone

@Serializable
data class PhoneCalendarMeta(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val accountType: String,
    val colorArgb: Long = 0xFF10B981L,
    val isPrimary: Boolean = false
) {
    val isGoogleAccount: Boolean
        get() = accountType.equals("com.google", ignoreCase = true)
}

data class PhoneCalendarSyncOutcome(
    val permissionGranted: Boolean,
    val calendarsFound: Int = 0,
    val eventsPulled: Int = 0,
    val errorMessage: String? = null
)

/**
 * Real Android CalendarContract integration for device-local calendars (Samsung Calendar,
 * Outlook, Proton, DAVx5, or local-only accounts) without requiring Google Sign-In.
 *
 * Uses [CalendarContract.Instances] so recurring events expand accurately across the visible window.
 * Synced rows are tagged with `externalCalendarId = "phone:<calendarId>"` and
 * `externalEventId = "phone_evt:<eventId>:<beginMs>"`.
 */
object PhoneCalendarSyncClient {

    const val PHONE_CALENDAR_PREFIX = "phone:"
    const val PHONE_EVENT_PREFIX = "phone_evt:"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun hasReadPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun hasWritePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun parseCalendarCache(raw: String): List<PhoneCalendarMeta> =
        runCatching { json.decodeFromString<List<PhoneCalendarMeta>>(raw) }.getOrDefault(emptyList())

    fun isPhoneCalendarBlock(block: PlanBlockEntity): Boolean =
        block.externalCalendarId?.startsWith(PHONE_CALENDAR_PREFIX) == true

    suspend fun fetchDeviceCalendars(
        context: Context,
        preferencesRepository: PreferencesRepository
    ): Result<List<PhoneCalendarMeta>> = withContext(Dispatchers.IO) {
        if (!hasReadPermission(context)) {
            return@withContext Result.failure(SecurityException("Calendar read permission not granted"))
        }
        runCatching {
            val result = mutableListOf<PhoneCalendarMeta>()
            val projection = arrayOf(
                CalendarContract.Calendars._ID,
                CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                CalendarContract.Calendars.ACCOUNT_NAME,
                CalendarContract.Calendars.ACCOUNT_TYPE,
                CalendarContract.Calendars.CALENDAR_COLOR,
                CalendarContract.Calendars.IS_PRIMARY
            )
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                "${CalendarContract.Calendars.IS_PRIMARY} DESC, ${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                val acctNameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
                val acctTypeIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_TYPE)
                val colorIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_COLOR)
                val primaryIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.IS_PRIMARY)

                while (cursor.moveToNext()) {
                    val rawColor = cursor.getInt(colorIdx)
                    val colorArgb = if (rawColor != 0) (0xFF000000L or (rawColor.toLong() and 0x00FFFFFFL)) else 0xFF10B981L
                    result.add(
                        PhoneCalendarMeta(
                            id = cursor.getLong(idIdx),
                            displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: "Calendar",
                            accountName = cursor.getString(acctNameIdx).orEmpty(),
                            accountType = cursor.getString(acctTypeIdx).orEmpty(),
                            colorArgb = colorArgb,
                            isPrimary = cursor.getInt(primaryIdx) == 1
                        )
                    )
                }
            }
            preferencesRepository.updatePhoneCalendarDiscoveryCache(
                json.encodeToString(ListSerializer(PhoneCalendarMeta.serializer()), result)
            )
            result
        }
    }

    suspend fun syncPhoneCalendar(
        context: Context,
        dao: HabitDao,
        preferencesRepository: PreferencesRepository,
        today: LocalDate = LocalDate.now()
    ): PhoneCalendarSyncOutcome = withContext(Dispatchers.IO) {
        if (!hasReadPermission(context)) {
            preferencesRepository.updatePhoneCalendarStatus("Calendar permission needed", lastSyncMillis = null)
            return@withContext PhoneCalendarSyncOutcome(
                permissionGranted = false,
                errorMessage = "Grant Calendar access to display device events"
            )
        }

        val prefs = preferencesRepository.getPreferences()
        val calendarsResult = fetchDeviceCalendars(context, preferencesRepository)
        val calendars = calendarsResult.getOrElse { err ->
            val msg = err.localizedMessage ?: "Could not read device calendars"
            preferencesRepository.updatePhoneCalendarStatus(msg, lastSyncMillis = null)
            return@withContext PhoneCalendarSyncOutcome(
                permissionGranted = true,
                errorMessage = msg
            )
        }

        val selectedIds = prefs.phoneSelectedCalendarIds.ifEmpty {
            // Default to all visible calendars synced to the device (Google, Samsung, Outlook, Proton, local).
            calendars.map { it.id.toString() }.toSet()
        }
        if (prefs.phoneSelectedCalendarIds.isEmpty() && selectedIds.isNotEmpty()) {
            preferencesRepository.setPhoneSelectedCalendarIds(selectedIds)
        }

        val calendarsById = calendars.associateBy { it.id }
        val zone = ZoneId.systemDefault()
        val beginMillis = today.minusDays(7).atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = today.plusDays(30).atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()

        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, beginMillis)
        ContentUris.appendId(builder, endMillis)

        var eventsPulled = 0
        val seenKeysByCalendar = mutableMapOf<String, MutableSet<String>>()

        runCatching {
            val projection = arrayOf(
                CalendarContract.Instances.CALENDAR_ID,
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.DESCRIPTION,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.DISPLAY_COLOR
            )
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                val calIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_ID)
                val evtIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val descIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.DESCRIPTION)
                val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                val colorIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.DISPLAY_COLOR)

                while (cursor.moveToNext()) {
                    val calId = cursor.getLong(calIdIdx)
                    if (calId.toString() !in selectedIds) continue
                    val eventId = cursor.getLong(evtIdIdx)
                    val title = cursor.getString(titleIdx)?.takeIf { it.isNotBlank() } ?: "Calendar event"
                    val notes = cursor.getString(descIdx).orEmpty()
                    val begin = cursor.getLong(beginIdx)
                    val end = cursor.getLong(endIdx)
                    val isAllDay = cursor.getInt(allDayIdx) == 1
                    val rawColor = cursor.getInt(colorIdx)

                    val startZdt = Instant.ofEpochMilli(begin).atZone(zone)
                    val epochDay = startZdt.toLocalDate().toEpochDay()
                    val startMinutes = if (isAllDay) 9 * 60 else startZdt.hour * 60 + startZdt.minute
                    val durationMinutes = if (isAllDay) {
                        30
                    } else {
                        (((end - begin) / 60_000L).toInt()).coerceIn(15, 720)
                    }

                    val extCalId = "$PHONE_CALENDAR_PREFIX$calId"
                    val extEventId = "$PHONE_EVENT_PREFIX$eventId:$begin"
                    seenKeysByCalendar.getOrPut(extCalId) { mutableSetOf() }.add(extEventId)

                    val fallbackColor = calendarsById[calId]?.colorArgb ?: 0xFF10B981L
                    val colorArgb = if (rawColor != 0) (0xFF000000L or (rawColor.toLong() and 0x00FFFFFFL)) else fallbackColor

                    val existing = dao.getPlanBlockByExternalId(extCalId, extEventId)
                    val entity = PlanBlockEntity(
                        id = existing?.id ?: 0L,
                        title = title,
                        notes = notes,
                        epochDay = epochDay,
                        startMinutes = startMinutes,
                        durationMinutes = durationMinutes,
                        colorArgb = colorArgb,
                        iconKey = "phone_event",
                        isCompleted = existing?.isCompleted ?: false,
                        externalCalendarId = extCalId,
                        externalEventId = extEventId,
                        isReadOnly = !prefs.phoneCalendarTwoWayWriteEnabled,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                    if (existing == null) dao.insertPlanBlock(entity) else dao.updatePlanBlock(entity)
                    eventsPulled++
                }
            }

            // Prune deselected or removed phone calendar instances inside the window
            val allExistingPhone = dao.getAllPlanBlocks().filter { isPhoneCalendarBlock(it) }
            val activeSelectedExtIds = selectedIds.map { "$PHONE_CALENDAR_PREFIX$it" }.toSet()
            for (block in allExistingPhone) {
                val calKey = block.externalCalendarId ?: continue
                if (calKey !in activeSelectedExtIds) {
                    dao.deletePlanBlockById(block.id)
                    continue
                }
                val inWindow = block.epochDay in today.minusDays(7).toEpochDay()..today.plusDays(30).toEpochDay()
                if (inWindow && block.externalEventId !in seenKeysByCalendar[calKey].orEmpty()) {
                    dao.deletePlanBlockById(block.id)
                }
            }

            val status = "Phone · $eventsPulled event${if (eventsPulled == 1) "" else "s"}"
            preferencesRepository.updatePhoneCalendarStatus(status, lastSyncMillis = System.currentTimeMillis())

            PhoneCalendarSyncOutcome(
                permissionGranted = true,
                calendarsFound = calendars.size,
                eventsPulled = eventsPulled
            )
        }.getOrElse { err ->
            val msg = err.localizedMessage ?: "Phone calendar read failed"
            preferencesRepository.updatePhoneCalendarStatus(msg, lastSyncMillis = null)
            PhoneCalendarSyncOutcome(
                permissionGranted = true,
                calendarsFound = calendars.size,
                errorMessage = msg
            )
        }
    }

    /**
     * Writes a local Plan block into the user's primary selected device calendar when
     * `WRITE_CALENDAR` is granted and two-way Phone Calendar write is enabled.
     */
    suspend fun writeLocalBlockToPhoneCalendar(
        context: Context,
        preferencesRepository: PreferencesRepository,
        block: PlanBlockEntity
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!hasWritePermission(context)) {
            return@withContext Result.failure(SecurityException("Calendar write permission not granted"))
        }
        val prefs = preferencesRepository.getPreferences()
        val cached = parseCalendarCache(prefs.phoneAvailableCalendarsJson)
        val targetCalId = prefs.phoneSelectedCalendarIds.firstOrNull()?.toLongOrNull()
            ?: cached.firstOrNull { it.isPrimary }?.id
            ?: cached.firstOrNull()?.id
            ?: return@withContext Result.failure(IllegalStateException("No device calendar selected"))

        runCatching {
            val zone = ZoneId.systemDefault()
            val startMs = LocalDate.ofEpochDay(block.epochDay)
                .atTime(block.startMinutes / 60, block.startMinutes % 60)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
            val endMs = startMs + block.durationMinutes * 60_000L

            val values = ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, targetCalId)
                put(CalendarContract.Events.TITLE, block.title)
                put(CalendarContract.Events.DESCRIPTION, block.notes)
                put(CalendarContract.Events.DTSTART, startMs)
                put(CalendarContract.Events.DTEND, endMs)
                put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            }
            val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                ?: throw IllegalStateException("Device calendar rejected event insert")
            val newEventId = uri.lastPathSegment ?: throw IllegalStateException("Missing inserted event ID")
            "$PHONE_CALENDAR_PREFIX$targetCalId|$PHONE_EVENT_PREFIX$newEventId:$startMs"
        }
    }
}
