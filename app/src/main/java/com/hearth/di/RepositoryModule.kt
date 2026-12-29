package com.hearth.di

import com.hearth.data.repository.HouseholdRepositoryImpl
import com.hearth.data.repository.SettingsRepositoryImpl
import com.hearth.domain.repository.HouseholdRepository
import com.hearth.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun bindHouseholdRepository(
        impl: HouseholdRepositoryImpl,
    ): HouseholdRepository

    @Binds
    abstract fun bindSettingsRepository(
        impl: SettingsRepositoryImpl,
    ): SettingsRepository
}
