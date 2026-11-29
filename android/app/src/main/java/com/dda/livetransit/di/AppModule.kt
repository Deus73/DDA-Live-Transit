package com.dda.livetransit.di

import com.dda.livetransit.BuildConfig
import com.dda.livetransit.core.transit.api.GtfsRtApi
import com.dda.livetransit.core.transit.gtfs.GtfsRealtimeParser
import com.dda.livetransit.core.transit.repository.GtfsStaticRepository
import com.dda.livetransit.core.transit.repository.TransitRepository
import com.dda.livetransit.core.transit.staticdb.StaticDao
import com.dda.livetransit.core.transit.staticdb.StaticDatabase
import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun provideOkHttp(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", "DDA-Live-Transit/${BuildConfig.VERSION_NAME}")
                .header("Accept", "application/x-protobuf,*/*")
                .build()
            chain.proceed(req)
        }
        .apply {
            if (BuildConfig.DEBUG) addInterceptor(HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC))
        }
        .build()

    @Provides @Singleton
    fun provideRetrofit(client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl("https://gtfs.ovapi.nl/")
        .client(client)
        .build()

    @Provides @Singleton
    fun provideGtfsRtApi(retrofit: Retrofit): GtfsRtApi = retrofit.create(GtfsRtApi::class.java)

    @Provides @Singleton
    fun provideParser(): GtfsRealtimeParser = GtfsRealtimeParser()

    @Provides @Singleton
    fun provideTransitRepository(api: GtfsRtApi, parser: GtfsRealtimeParser, @ApplicationContext context: Context): TransitRepository =
        TransitRepository(api, parser, File(context.cacheDir, "feeds"))

    @Provides @Singleton
    fun provideStaticDatabase(@ApplicationContext context: Context): StaticDatabase =
        Room.databaseBuilder(context, StaticDatabase::class.java, "dda-static.db").fallbackToDestructiveMigration().build()

    @Provides @Singleton
    fun provideStaticDao(db: StaticDatabase): StaticDao = db.dao()

    @Provides @Singleton
    fun provideGtfsStaticRepository(client: OkHttpClient, dao: StaticDao): GtfsStaticRepository =
        GtfsStaticRepository(client, dao)
}
