package com.example.kotlin_login.di

import android.content.Context
import com.example.kotlin_login.data.datasource.SyncPassLocalDataSource
import com.example.kotlin_login.data.datasource.SyncPassLocalDataSourceImpl
import com.example.kotlin_login.data.local.AppDatabase
import com.example.kotlin_login.data.local.SyncPassDao
import java.io.File

/**
 * Módulo de Inversión e Inyección de Dependencias Locales (DatabaseModule).
 * Provee instancias únicas (by lazy) de AppDatabase, SyncPassDao y SyncPassLocalDataSource
 * con almacenamiento persistente en Context.filesDir para soporte Offline-First real.
 */
object DatabaseModule {

    @Volatile
    private var storageFile: File? = null

    fun init(context: Context) {
        if (storageFile == null) {
            storageFile = File(context.applicationContext.filesDir, "syncpass_offline_db.json")
        }
    }

    private val appDatabaseInstance: AppDatabase by lazy {
        AppDatabase(storageFile)
    }

    private val localDataSourceInstance: SyncPassLocalDataSource by lazy {
        SyncPassLocalDataSourceImpl(provideSyncPassDao())
    }

    fun provideAppDatabase(): AppDatabase = appDatabaseInstance

    fun provideSyncPassDao(): SyncPassDao = provideAppDatabase().syncPassDao()

    fun provideLocalDataSource(): SyncPassLocalDataSource = localDataSourceInstance
}
