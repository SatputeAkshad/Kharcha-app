package com.kharcha.app.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.kharcha.app.MainActivity
import com.kharcha.app.R
import com.kharcha.app.data.KharchaDb
import com.kharcha.app.data.Loan
import com.kharcha.app.data.Repo
import com.kharcha.app.rupees
import java.util.Calendar
import java.util.concurrent.TimeUnit

object Reminders {
    private const val CHANNEL = "owed"

    /** 9:00 AM, [days] days from today. */
    fun dueAt(days: Int): Long = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, days)
        set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun schedule(c: Context, loanId: Long, atMillis: Long) {
        val delay = (atMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        val req = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("id" to loanId))
            .build()
        WorkManager.getInstance(c).enqueueUniqueWork("loan-$loanId", ExistingWorkPolicy.REPLACE, req)
    }

    fun cancel(c: Context, loanId: Long) {
        WorkManager.getInstance(c).cancelUniqueWork("loan-$loanId")
    }

    /** The text sent to the friend. */
    fun message(c: Context, loan: Loan): String {
        val me = Repo.myName(c).ifBlank { "me" }
        return "This is a reminder from Kharcha app: you have to return " + rupees(loan.paise) + " to " + me + "."
    }

    /** Opens the messaging app with the reminder already typed for this person. Nothing is sent until the user taps send. */
    fun smsIntent(c: Context, loan: Loan): Intent =
        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(loan.phone)))
            .putExtra("sms_body", message(c, loan))

    fun notifyOwed(c: Context, loan: Loan) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Money to collect", NotificationManager.IMPORTANCE_DEFAULT))

        val open = Intent(c, MainActivity::class.java)
            .setAction("kharcha.OWED")
            .putExtra("type", "owed")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(c, loan.id.toInt(), open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        val b = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setAutoCancel(true)
        if (loan.phone.isNotBlank()) {
            // One tap opens the message to this friend, ready to send.
            val sms = PendingIntent.getActivity(
                c, loan.id.toInt() + 1_000_000, smsIntent(c, loan).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            b.setContentTitle("Remind ${loan.name}")
                .setContentText("${loan.name} owes you ${rupees(loan.paise)}. Tap to send the reminder.")
                .setContentIntent(sms)
                .addAction(0, "Open Kharcha", pi)
        } else {
            b.setContentTitle("Collect your money")
                .setContentText("${loan.name} owes you ${rupees(loan.paise)}")
                .setContentIntent(pi)
        }
        val n = b.build()
        nm.notify(loan.id.toInt(), n)
    }
}

/** Fires at the reminder time. If the money is still owed, it alerts and asks again tomorrow at 9 AM. */
class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getLong("id", -1L)
        val loan = KharchaDb.get(applicationContext).loans().get(id) ?: return Result.success()
        if (loan.settledTs != null) return Result.success()
        Reminders.notifyOwed(applicationContext, loan)
        Reminders.schedule(applicationContext, id, Reminders.dueAt(1))
        return Result.success()
    }
}
