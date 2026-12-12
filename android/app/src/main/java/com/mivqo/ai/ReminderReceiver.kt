package com.mivqo.ai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class ReminderReceiver:BroadcastReceiver(){
 @Suppress("DEPRECATION")
 override fun onReceive(context:Context,intent:Intent){
  val id=intent.getStringExtra("id")?:return
  val title=intent.getStringExtra("title")?:"MIVQO Reminder"
  val hour=intent.getIntExtra("hour",8);val minute=intent.getIntExtra("minute",0)
  val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
  val channel="mivqo_reminders"
  if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(NotificationChannel(channel,"MIVQO Reminders",NotificationManager.IMPORTANCE_HIGH))
  val n=if(Build.VERSION.SDK_INT>=26)Notification.Builder(context,channel).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("MIVQO AI ഓർമ്മപ്പെടുത്തൽ").setContentText(title).setAutoCancel(true).build()
  else Notification.Builder(context).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("MIVQO AI ഓർമ്മപ്പെടുത്തൽ").setContentText(title).setAutoCancel(true).build()
  manager.notify(id.hashCode(),n)
  ReminderScheduler.schedule(context,LocalReminder(id,title,hour,minute))
 }
}
class ReminderBootReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent){if(intent.action==Intent.ACTION_BOOT_COMPLETED||intent.action=="android.intent.action.MY_PACKAGE_REPLACED")ReminderScheduler.rescheduleAll(context)}
}
