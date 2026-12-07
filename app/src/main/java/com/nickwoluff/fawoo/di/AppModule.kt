package com.nickwoluff.fawoo.di

import android.content.Context
import androidx.room.Room
import com.nickwoluff.fawoo.data.local.FawDatabase
import com.nickwoluff.fawoo.data.local.PageCacheDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FawDatabase =
        Room.databaseBuilder(context, FawDatabase::class.java, "fawoo.db").build()

    @Provides
    fun providePageCacheDao(database: FawDatabase): PageCacheDao = database.pageCacheDao()

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
}
