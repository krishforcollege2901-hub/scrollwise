package com.scrollwise.app.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.scrollwise.app.MainActivity
import com.scrollwise.app.R
import com.scrollwise.app.brain.BrainStateMapper
import com.scrollwise.app.counter.repository.ReelRepository
import com.scrollwise.app.di.ApplicationScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BuddyWidgetProvider : AppWidgetProvider() {
    @Inject lateinit var repository: ReelRepository
    @field:ApplicationScope @Inject lateinit var scope: CoroutineScope

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try {
                val count = repository.todayCountOnce(); val state = BrainStateMapper.fromCount(count)
                ids.forEach { id ->
                    val rv=RemoteViews(context.packageName,R.layout.widget_buddy)
                    rv.setTextViewText(R.id.widget_count,count.toString())
                    rv.setTextViewText(R.id.widget_state,state.name.lowercase().replaceFirstChar{it.titlecase()})
                    val pi=PendingIntent.getActivity(context,0,Intent(context,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                    rv.setOnClickPendingIntent(R.id.widget_root,pi)
                    manager.updateAppWidget(id,rv)
                }
            } finally { pending.finish() }
        }
    }
}
