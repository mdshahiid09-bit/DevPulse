package com.devpulse.data.di

import android.content.Context
import androidx.room.Room
import com.devpulse.core.network.NetworkMonitor
import com.devpulse.data.git.LocalGitRepositoryImpl
import com.devpulse.data.local.AccountStore
import com.devpulse.data.local.DevPulseDatabase
import com.devpulse.data.local.RepoDao
import com.devpulse.data.local.WorkflowRunDao
import com.devpulse.data.remote.AuthInterceptor
import com.devpulse.data.remote.GitHubApiService
import com.devpulse.data.repository.AuthRepositoryImpl
import com.devpulse.data.repository.DeveloperToolsRepositoryImpl
import com.devpulse.data.repository.DownloadRepositoryImpl
import com.devpulse.data.repository.InboxRepositoryImpl
import com.devpulse.data.repository.RepoRepositoryImpl
import com.devpulse.data.repository.SettingsRepositoryImpl
import com.devpulse.data.repository.UpdateRepositoryImpl
import com.devpulse.data.repository.WorkflowRepositoryImpl
import com.devpulse.domain.repository.AuthRepository
import com.devpulse.domain.repository.DeveloperToolsRepository
import com.devpulse.domain.repository.DownloadRepository
import com.devpulse.domain.repository.InboxRepository
import com.devpulse.domain.repository.LocalGitRepository
import com.devpulse.domain.repository.RepoRepository
import com.devpulse.domain.repository.SettingsRepository
import com.devpulse.domain.repository.UpdateRepository
import com.devpulse.domain.repository.WorkflowRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryBindingsModule {
    @Binds @Singleton abstract fun bindAuthRepo(impl: AuthRepositoryImpl): AuthRepository
    @Binds @Singleton abstract fun bindRepoRepo(impl: RepoRepositoryImpl): RepoRepository
    @Binds @Singleton abstract fun bindWorkflowRepo(impl: WorkflowRepositoryImpl): WorkflowRepository
    @Binds @Singleton abstract fun bindInboxRepo(impl: InboxRepositoryImpl): InboxRepository
    @Binds @Singleton abstract fun bindUpdateRepo(impl: UpdateRepositoryImpl): UpdateRepository
    @Binds @Singleton abstract fun bindSettingsRepo(impl: SettingsRepositoryImpl): SettingsRepository
    @Binds @Singleton abstract fun bindDevToolsRepo(impl: DeveloperToolsRepositoryImpl): DeveloperToolsRepository
    @Binds @Singleton abstract fun bindLocalGitRepo(impl: LocalGitRepositoryImpl): LocalGitRepository
    @Binds @Singleton abstract fun bindDownloadRepo(impl: DownloadRepositoryImpl): DownloadRepository
}

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideAccountStore(
        @ApplicationContext context: Context,
        json: Json
    ): AccountStore = AccountStore(context, json)

    @Provides
    @Singleton
    fun provideNetworkMonitor(@ApplicationContext context: Context): NetworkMonitor =
        NetworkMonitor(context)

    @Provides
    @Singleton
    fun provideOkHttpClient(authInterceptor: AuthInterceptor): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
            redactHeader("Authorization")
            redactHeader("Cookie")
            redactHeader("Set-Cookie")
        }
        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient, json: Json): Retrofit = Retrofit.Builder()
        .baseUrl("https://api.github.com/")
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    @Provides
    @Singleton
    fun provideGitHubApiService(retrofit: Retrofit): GitHubApiService =
        retrofit.create(GitHubApiService::class.java)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): DevPulseDatabase =
        Room.databaseBuilder(context, DevPulseDatabase::class.java, "devpulse.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideRepoDao(db: DevPulseDatabase): RepoDao = db.repoDao()

    @Provides
    fun provideWorkflowRunDao(db: DevPulseDatabase): WorkflowRunDao = db.workflowRunDao()

    @Provides
    @Singleton
    fun provideAppContext(@ApplicationContext context: Context): Context = context
}
