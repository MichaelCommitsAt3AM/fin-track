package com.fintrack.app.core.di

import com.fintrack.app.core.update.AppUpdater
import com.fintrack.app.core.update.GitHubAppUpdater
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Both builds are distributed through GitHub Releases and update from there. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AppUpdateModule {
    @Binds
    abstract fun bindAppUpdater(impl: GitHubAppUpdater): AppUpdater
}
