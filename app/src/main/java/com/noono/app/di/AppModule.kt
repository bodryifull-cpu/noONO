package com.noono.app.di

import android.content.Context
import com.noono.app.data.app.AppDatabase
import com.noono.app.data.app.dao.DailyDeedDao
import com.noono.app.data.app.dao.DayDao
import com.noono.app.data.app.dao.DiaryDao
import com.noono.app.data.app.dao.KnightRankDao
import com.noono.app.data.app.dao.OrderDao
import com.noono.app.data.app.dao.RelapseDao
import com.noono.app.data.app.dao.SettingsDao
import com.noono.app.data.app.dao.UrgeDao
import com.noono.app.data.app.dao.ValourDao
import com.noono.app.data.blocker.BlockerDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt-модуль приложения.
 *
 * Большинство зависимостей (@Inject constructor) Hilt подхватывает сам.
 * Здесь — только то, что требует явного [Provides]:
 *  - AppDatabase (нужен Context для открытия);
 *  - все DAO из AppDatabase (Room требует явного провайдинга).
 *
 * После миграции BlockerDatabase → AppDatabase все 11 таблиц живут в одной БД.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        AppDatabase.build(context)

    // --- Трекер и дневник ----------------------------------------------------

    @Provides fun provideDayDao(db: AppDatabase): DayDao = db.dayDao()
    @Provides fun provideRelapseDao(db: AppDatabase): RelapseDao = db.relapseDao()
    @Provides fun provideUrgeDao(db: AppDatabase): UrgeDao = db.urgeDao()
    @Provides fun provideDiaryDao(db: AppDatabase): DiaryDao = db.diaryDao()

    // --- Геймификация --------------------------------------------------------

    @Provides fun provideDailyDeedDao(db: AppDatabase): DailyDeedDao = db.dailyDeedDao()
    @Provides fun provideValourDao(db: AppDatabase): ValourDao = db.valourDao()
    @Provides fun provideOrderDao(db: AppDatabase): OrderDao = db.orderDao()
    @Provides fun provideKnightRankDao(db: AppDatabase): KnightRankDao = db.knightRankDao()

    // --- Системные -----------------------------------------------------------

    @Provides fun provideSettingsDao(db: AppDatabase): SettingsDao = db.settingsDao()

    // --- VPN-блокировщик -----------------------------------------------------

    @Provides fun provideBlockerDao(db: AppDatabase): BlockerDao = db.blockerDao()
}
