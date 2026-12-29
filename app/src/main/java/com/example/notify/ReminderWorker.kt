package com.example.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.CommunityRepository
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

private const val WORK_NAME = "chapter_reminders"
private const val CHANNEL_ID = "chapter_updates"
private const val PREFS = "chapter_reminders"
private const val KEY_SEEN = "seen"
private const val KEY_SINCE = "since"
private const val KEY_DOMAIN = "domain"
private const val MAX_SEEN = 300

/**
 * Checks for news about once an hour. Instant push would need a server (Cloud Functions), which
 * Firebase only offers on its paid plan. The interval also keeps free-tier reads low.
 */
object Reminders {
    fun start(context: Context, domain: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString(KEY_DOMAIN, domain)
            // Do not announce everything posted before the app was installed.
            if (!prefs.contains(KEY_SINCE)) putLong(KEY_SINCE, Timestamp.now().seconds)
        }.apply()
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Called on sign-out, so the next person on this phone starts clean. */
    fun stop(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        NotificationManagerCompat.from(context).cancelAll()
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val uid = Firebase.auth.currentUser?.uid ?: return Result.success()
        // Without permission nothing can be shown, so do not mark anything as seen.
        if (!Reminders.canNotify(context)) return Result.success()

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = Timestamp.now()
        val since = Timestamp(prefs.getLong(KEY_SINCE, now.seconds), 0)
        val seen = prefs.getString(KEY_SEEN, "").orEmpty().lines().filter { it.isNotBlank() }
        val repository = CommunityRepository(
            FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        )
        return try {
            val notices = pendingNotices(
                now = now,
                uid = uid,
                domain = prefs.getString(KEY_DOMAIN, "").orEmpty(),
                announcements = repository.announcementsSince(since),
                tasks = repository.openTasks(uid),
                meetings = repository.meetingsBetween(now, Timestamp(now.seconds + 24 * 3600, 0)),
                seen = seen.toSet()
            )
            show(context, notices)
            prefs.edit()
                .putString(KEY_SEEN, (seen + notices.map { it.key }).takeLast(MAX_SEEN).joinToString("\n"))
                // Overlap by an hour in case phone and server clocks differ; seen keys stop repeats.
                .putLong(KEY_SINCE, maxOf(since.seconds, now.seconds - 3600))
                .apply()
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Offline or no longer approved. The next hourly run tries again.
            Log.w("Reminders", "Reminder check failed", e)
            Result.success()
        }
    }

    @SuppressLint("MissingPermission") // doWork() returns early without the permission.
    private fun show(context: Context, notices: List<Notice>) {
        if (notices.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Chapter updates", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val manager = NotificationManagerCompat.from(context)
        notices.forEach { notice ->
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_geek_room_mark)
                .setContentTitle(notice.title)
                .setContentText(notice.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(notice.text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            manager.notify(notice.key.hashCode(), notification)
        }
    }
}
