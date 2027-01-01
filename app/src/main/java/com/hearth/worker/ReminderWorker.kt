package com.hearth.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.room.Room
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hearth.MainActivity
import com.hearth.R
import com.hearth.core.common.nowMillis
import com.hearth.core.database.HearthDatabase
import com.hearth.core.database.migrations.MIGRATION_1_2
import com.hearth.core.database.migrations.MIGRATION_2_3
import com.hearth.core.database.migrations.MIGRATION_3_4
import com.hearth.core.database.migrations.MIGRATION_4_5
import com.hearth.core.database.migrations.MIGRATION_5_6
import com.hearth.core.database.migrations.MIGRATION_6_7
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

/** Posts due-chore reminders. Scheduling is controlled by the user setting. */
class ReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!canPostNotifications()) return Result.success()
        val database = Room.databaseBuilder(
            applicationContext,
            HearthDatabase::class.java,
            HearthDatabase.DATABASE_NAME,
        ).addMigrations(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
        ).build()
        return try {
            val dueChores = database.choreDao().getDue(nowMillis())
            val preferences = applicationContext.getSharedPreferences(
                "hearth_reminders",
                Context.MODE_PRIVATE,
            )
            dueChores.forEach { chore ->
                val member = database.memberDao().getById(chore.assignedMemberId)
                if (member == null || member.archivedAt != null) return@forEach
                val dueKey = "notified_${chore.id}_${chore.nextDueAt}"
                if (!preferences.getBoolean(dueKey, false)) {
                    showReminder(chore.title, member?.name ?: chore.assignedMemberId, chore.id)
                    preferences.edit().putBoolean(dueKey, true).apply()
                }
            }
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Result.retry()
        } finally {
            database.close()
        }
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()
    }

    private fun showReminder(title: String, assigneeName: String, choreId: String) {
        val channelId = "chore_reminders"
        val notificationManager = applicationContext.getSystemService(NotificationManager::class.java)
        notificationManager?.createNotificationChannel(
            NotificationChannel(
                channelId,
                applicationContext.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val doneIntent = Intent(applicationContext, MainActivity::class.java).apply {
            action = MainActivity.ACTION_CHORE_DONE
            putExtra(MainActivity.EXTRA_CHORE_ID, choreId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val donePendingIntent = PendingIntent.getActivity(
            applicationContext,
            choreId.hashCode(),
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(applicationContext.getString(R.string.reminder_chore_due, title))
            .setContentText(applicationContext.getString(R.string.reminder_assigned_to, assigneeName))
            .setStyle(NotificationCompat.BigTextStyle())
            .setAutoCancel(true)
            .addAction(
                android.R.drawable.ic_menu_send,
                applicationContext.getString(R.string.reminder_done),
                donePendingIntent,
            )
            .build()
        NotificationManagerCompat.from(applicationContext).notify(choreId.hashCode(), notification)
    }

    companion object {
        const val UNIQUE_WORK_NAME = "hearth-reminders"

        /** Called only after reminders have been explicitly enabled. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
