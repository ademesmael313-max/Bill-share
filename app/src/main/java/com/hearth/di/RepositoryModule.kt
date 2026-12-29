package com.hearth.di

import com.hearth.data.repository.FirebaseAuthRepository
import com.hearth.data.repository.FirebaseHouseholdAccountRepository
import com.hearth.data.repository.FirebaseInviteRepository
import com.hearth.data.repository.SyncingHouseholdRepository
import com.hearth.data.repository.SettingsRepositoryImpl
import com.hearth.domain.repository.HouseholdAccountRepository
import com.hearth.domain.repository.HouseholdRepository
import com.hearth.domain.repository.AuthRepository
import com.hearth.domain.repository.InviteRepository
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
        impl: SyncingHouseholdRepository,
    ): HouseholdRepository

    @Binds
    abstract fun bindSettingsRepository(
        impl: SettingsRepositoryImpl,
    ): SettingsRepository

    @Binds
    abstract fun bindAuthRepository(impl: FirebaseAuthRepository): AuthRepository

    @Binds
    abstract fun bindInviteRepository(impl: FirebaseInviteRepository): InviteRepository

    @Binds
    abstract fun bindHouseholdAccountRepository(
        impl: FirebaseHouseholdAccountRepository,
    ): HouseholdAccountRepository
}
