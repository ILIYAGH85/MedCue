package com.iliyaghazvini.medcue

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.runBlocking

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        runBlocking {
            MedCueDatabase.get(context).medicineDao().activeMedicines().forEach { medicine ->
                AlarmScheduler.schedule(context, medicine.copy(nextDoseAt = maxOf(medicine.nextDoseAt, System.currentTimeMillis())))
            }
        }
    }
}
