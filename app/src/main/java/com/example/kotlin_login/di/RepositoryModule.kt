package com.example.kotlin_login.di

import com.example.kotlin_login.data.remote.RetrofitClient
import com.example.kotlin_login.data.repository.AuthRepository
import com.example.kotlin_login.data.repository.SyncPassRepositoryImpl
import com.example.kotlin_login.domain.repository.SyncPassRepository

/**
 * Módulo de Inversión de Dependencias de Repositorio (RepositoryModule).
 * Enlaza la interfaz de dominio SyncPassRepository y AuthRepository con sus implementaciones concretas,
 * permitiendo que los ViewModels dependan únicamente de inyección centralizada desde di/.
 */
object RepositoryModule {

    private val repositoryInstance: SyncPassRepository by lazy {
        SyncPassRepositoryImpl(
            localDataSource = DatabaseModule.provideLocalDataSource(),
            remoteDataSource = NetworkModule.provideRemoteDataSource()
        )
    }

    private val authRepositoryInstance: AuthRepository by lazy {
        AuthRepository(RetrofitClient.authApi)
    }

    fun provideSyncPassRepository(): SyncPassRepository = repositoryInstance

    fun provideAuthRepository(): AuthRepository = authRepositoryInstance
}
