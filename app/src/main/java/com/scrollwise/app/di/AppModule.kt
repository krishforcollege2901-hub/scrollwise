package com.scrollwise.app.di

import android.content.Context
import android.os.SystemClock
import androidx.room.Room
import com.scrollwise.app.core.database.ScrollwiseDatabase
import com.scrollwise.app.core.database.StatsDao
import com.scrollwise.app.core.utils.MonotonicClock
import com.scrollwise.app.core.utils.WallClock
import com.scrollwise.app.counter.dedup.ReelDeduper
import com.scrollwise.app.counter.detector.ShortFormDetector
import com.scrollwise.app.counter.diagnostics.DiagnosticsRepository
import com.scrollwise.app.counter.repository.ReelRepository
import com.scrollwise.app.experience.CounterEventBus
import com.scrollwise.app.counter.tracker.ReelTracker
import com.scrollwise.app.detectors.instagram.InstagramDetector
import com.scrollwise.app.detectors.youtube.YouTubeDetector
import com.scrollwise.app.detectors.facebook.FacebookDetector
import com.scrollwise.app.detectors.snapchat.SnapchatDetector
import com.scrollwise.app.detectors.tiktok.TikTokDetector
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): ScrollwiseDatabase =
        Room.databaseBuilder(context, ScrollwiseDatabase::class.java, "scrollwise.db").build()

    @Provides
    fun statsDao(db: ScrollwiseDatabase): StatsDao = db.statsDao()

    @Provides
    @Singleton
    @ApplicationScope
    fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun monotonicClock(): MonotonicClock = MonotonicClock { SystemClock.elapsedRealtime() }

    @Provides
    @Singleton
    fun wallClock(): WallClock = WallClock { System.currentTimeMillis() }

    @Provides
    @Singleton
    fun tracker(
        @ApplicationScope scope: CoroutineScope,
        clock: MonotonicClock,
        repository: ReelRepository,
        diagnostics: DiagnosticsRepository,
        eventBus: CounterEventBus
    ): ReelTracker = ReelTracker(
        scope = scope,
        clock = clock,
        sink = repository,
        deduper = ReelDeduper(),
        onEvent = { event ->
            diagnostics.onTrackerEvent(event)
            eventBus.emit(event)
        }
    )

    @Provides
    @Singleton
    fun detectors(clock: MonotonicClock): List<ShortFormDetector> = listOf(
        InstagramDetector(clock),
        YouTubeDetector(),
        FacebookDetector(clock),
        SnapchatDetector(clock),
        TikTokDetector()
    )
}
