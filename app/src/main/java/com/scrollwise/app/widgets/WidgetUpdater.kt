package com.scrollwise.app.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WidgetUpdater @Inject constructor(@ApplicationContext private val context:Context){
    fun refresh(){
        val manager=AppWidgetManager.getInstance(context); val component=ComponentName(context,BuddyWidgetProvider::class.java); val ids=manager.getAppWidgetIds(component)
        if(ids.isNotEmpty()) context.sendBroadcast(Intent(context,BuddyWidgetProvider::class.java).apply{action=AppWidgetManager.ACTION_APPWIDGET_UPDATE;putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS,ids)})
    }
}
