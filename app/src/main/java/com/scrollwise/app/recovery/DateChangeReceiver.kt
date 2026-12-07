package com.scrollwise.app.recovery

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.scrollwise.app.widgets.BuddyWidgetProvider

class DateChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val manager=AppWidgetManager.getInstance(context)
        val component=ComponentName(context,BuddyWidgetProvider::class.java)
        val ids=manager.getAppWidgetIds(component)
        if(ids.isNotEmpty()) context.sendBroadcast(Intent(context,BuddyWidgetProvider::class.java).apply{action=AppWidgetManager.ACTION_APPWIDGET_UPDATE;putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS,ids)})
        RecoveryScheduler.schedule(context)
    }
}
