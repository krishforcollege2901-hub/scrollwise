package com.scrollwise.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.scrollwise.app.settings.ScrollwisePreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScrollwiseNotifier @Inject constructor(@ApplicationContext private val context:Context, private val prefs:ScrollwisePreferences){
    init { (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(NotificationChannel(CHANNEL,"Limits & health",NotificationManager.IMPORTANCE_DEFAULT)) }
    fun onCount(count:Int){
        if(!prefs.dailyLimitEnabled) return
        val limit=prefs.dailyLimit
        when {
            count == (limit-5).coerceAtLeast(1) -> notify(3001,"5 reels left","You're close to today's limit.")
            count == limit -> notify(3002,"Daily limit reached","The next new Reel/Short will be blocked.")
        }
    }
    private fun notify(id:Int,title:String,body:String){
        if(android.os.Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) return
        NotificationManagerCompat.from(context).notify(id,NotificationCompat.Builder(context,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(body).setAutoCancel(true).build())
    }
    companion object{private const val CHANNEL="scrollwise_limits"}
}
