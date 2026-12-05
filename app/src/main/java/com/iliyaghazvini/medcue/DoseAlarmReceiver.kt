package com.iliyaghazvini.medcue

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.runBlocking

class DoseAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel("dose_reminders", "Dose reminders", NotificationManager.IMPORTANCE_HIGH)
            )
        }

        runBlocking {
            val dao = MedCueDatabase.get(context).medicineDao()
            val now = System.currentTimeMillis()
            val windowEnd = now + 30L * 60L * 1000L

            // One alarm handles every active medicine due in the next 30 minutes.
            val dueTogether = dao.activeMedicines().filter { it.nextDoseAt <= windowEnd }
            if (dueTogether.isEmpty()) return@runBlocking

            dueTogether.forEach { medicine ->
                AlarmScheduler.cancel(context, medicine.id)
            }

            val lines = dueTogether.sortedBy { it.nextDoseAt }.map { medicine ->
                val updated = medicine.copy(
                    nextDoseAt = maxOf(now, medicine.nextDoseAt) + medicine.intervalHours * 60L * 60L * 1000L
                )
                dao.updateNextDose(medicine.id, updated.nextDoseAt)
                AlarmScheduler.schedule(context, updated)
                "• ${medicine.name}: ${medicine.dosage}"
            }

            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val body = lines.joinToString("\\n")
            val title = if (lines.size == 1) "Time to take your medicine" else "Time to take ${lines.size} medicines"
            val notification = NotificationCompat.Builder(context, "dose_reminders")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(lines.joinToString(" • "))
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setGroup("medcue_dose_group")
                .build()

            manager.notify(900001, notification)
        }
    }
}
