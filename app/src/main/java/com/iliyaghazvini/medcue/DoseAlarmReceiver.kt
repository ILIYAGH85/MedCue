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
        val id = intent.getLongExtra("medicine_id", -1L)
        val name = intent.getStringExtra("medicine_name") ?: "Medicine"
        val dosage = intent.getStringExtra("dosage") ?: ""
        val interval = intent.getIntExtra("interval", 8)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel("dose_reminders", "Dose reminders", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, "dose_reminders")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Time to take $name")
            .setContentText(dosage)
            .setStyle(NotificationCompat.BigTextStyle().bigText("Scheduled dose: $dosage. Open MedCue to record this dose."))
            .setContentIntent(open).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_MAX).build()
        manager.notify(id.toInt(), notification)
        if (id > 0 && interval > 0) {
            runBlocking {
                val dao = MedCueDatabase.get(context).medicineDao()
                val next = System.currentTimeMillis() + interval * 60L * 60L * 1000L
                dao.updateNextDose(id, next)
                val updated = Medicine(id = id, name = name, dosage = dosage, intervalHours = interval, nextDoseAt = next)
                AlarmScheduler.schedule(context, updated)
            }
        }
    }
}
