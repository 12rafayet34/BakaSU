package com.acme.nimbus.di

import coil.ImageLoader
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import me.zhanghai.android.appiconloader.coil.AppIconFetcher
import me.zhanghai.android.appiconloader.coil.AppIconKeyer
import okhttp3.Cache
import okhttp3.OkHttpClient
import com.acme.nimbus.BuildConfig
import com.acme.nimbus.data.AppSettingsRepository
import com.acme.nimbus.data.application.ApplicationControlRepository
import com.acme.nimbus.data.application.DynamicManagerRepository
import com.acme.nimbus.data.count.CountRepository
import com.acme.nimbus.data.download.DownloadRepository
import com.acme.nimbus.data.file.ModuleFileRepository
import com.acme.nimbus.data.flash.FlashRepository
import com.acme.nimbus.data.kernel.KernelRepository
import com.acme.nimbus.data.license.AppSignature
import com.acme.nimbus.data.license.LicenseRepository
import com.acme.nimbus.data.license.LicenseStore
import com.acme.nimbus.data.kernel.UmountRepository
import com.acme.nimbus.data.logging.BugreportRepository
import com.acme.nimbus.data.logging.SulogRepository
import com.acme.nimbus.data.module.ModuleActionRepository
import com.acme.nimbus.data.module.ModuleCatalogRepository
import com.acme.nimbus.data.module.ModuleIconRepository
import com.acme.nimbus.data.module.ModulePreferencesRepository
import com.acme.nimbus.data.module.ModuleReleaseRepository
import com.acme.nimbus.data.module.ModuleRepository
import com.acme.nimbus.data.module.RepositorySourceStore
import com.acme.nimbus.data.module.registry.KernelSuRegistryRepository
import com.acme.nimbus.data.network.NetworkRequestRepository
import com.acme.nimbus.data.network.NetworkStatusRepository
import com.acme.nimbus.data.network.WebResourceRepository
import com.acme.nimbus.data.packageinfo.AppIconDataSource
import com.acme.nimbus.data.packageinfo.InstalledPackageCache
import com.acme.nimbus.data.packageinfo.InstalledPackageRepository
import com.acme.nimbus.data.packageinfo.RootServiceRepository
import com.acme.nimbus.data.packageinfo.SuperUserRepository
import com.acme.nimbus.data.profile.ProfileRepository
import com.acme.nimbus.data.profile.ProfileTemplateRepository
import com.acme.nimbus.data.script.ScriptRepository
import com.acme.nimbus.data.settings.LocaleHelper
import com.acme.nimbus.data.settings.LocaleRepository
import com.acme.nimbus.data.settings.SettingsPlatformRepository
import com.acme.nimbus.data.shell.KsuCliRepository
import com.acme.nimbus.data.shell.ShortcutRepository
import com.acme.nimbus.data.startup.ApplicationInitializationRepository
import com.acme.nimbus.data.startup.StartupRepository
import com.acme.nimbus.data.susfs.SuSFSConfigHelper
import com.acme.nimbus.data.susfs.SuSFSRepository
import com.acme.nimbus.data.system.HomeRuntimeRepository
import com.acme.nimbus.data.system.HomeStateRepository
import com.acme.nimbus.data.text.HanziToPinyin
import com.acme.nimbus.data.theme.MonetCompatColorSource
import com.acme.nimbus.data.theme.ThemeRepository
import com.acme.nimbus.data.update.ManagerUpdateRepository
import com.acme.nimbus.data.webui.WebUiRepository
import com.acme.nimbus.domain.text.TextTransliterator
import com.acme.nimbus.domain.usecase.AddModuleRepositoryUseCase
import com.acme.nimbus.domain.usecase.AddUmountPathUseCase
import com.acme.nimbus.domain.usecase.ApplyLanguageUseCase
import com.acme.nimbus.domain.usecase.BackupAllowlistUseCase
import com.acme.nimbus.domain.usecase.CalculateInstalledModuleSizeUseCase
import com.acme.nimbus.domain.usecase.CheckFlashModuleMountUseCase
import com.acme.nimbus.domain.usecase.CheckManagerUpdateUseCase
import com.acme.nimbus.domain.usecase.CleanSulogUseCase
import com.acme.nimbus.domain.usecase.ClearDynamicManagerUseCase
import com.acme.nimbus.domain.usecase.ConfigureSuLogUseCase
import com.acme.nimbus.domain.usecase.ControlAppUseCase
import com.acme.nimbus.domain.usecase.DeleteProfileTemplateUseCase
import com.acme.nimbus.domain.usecase.EnableSulogUseCase
import com.acme.nimbus.domain.usecase.EnqueueDownloadUseCase
import com.acme.nimbus.domain.usecase.EnqueueManagerUpdateUseCase
import com.acme.nimbus.domain.usecase.EnsureManagerInstalledUseCase
import com.acme.nimbus.domain.usecase.ExecuteFlashOperationUseCase
import com.acme.nimbus.domain.usecase.ExecuteModuleActionUseCase
import com.acme.nimbus.domain.usecase.ExportProfileTemplatesUseCase
import com.acme.nimbus.domain.usecase.ExtractModuleIdUseCase
import com.acme.nimbus.domain.usecase.ExtractModuleNameUseCase
import com.acme.nimbus.domain.usecase.FetchRemoteTextUseCase
import com.acme.nimbus.domain.usecase.GenerateBugreportUseCase
import com.acme.nimbus.domain.usecase.GetAppProfileUseCase
import com.acme.nimbus.domain.usecase.GetAppSepolicyUseCase
import com.acme.nimbus.domain.usecase.GetBooleanPreferenceUseCase
import com.acme.nimbus.domain.usecase.GetCatalogModuleUseCase
import com.acme.nimbus.domain.usecase.GetDefaultUmountModulesUseCase
import com.acme.nimbus.domain.usecase.GetHomeBasicInfoUseCase
import com.acme.nimbus.domain.usecase.GetInstallEnvironmentUseCase
import com.acme.nimbus.domain.usecase.GetKernelFeatureSettingsUseCase
import com.acme.nimbus.domain.usecase.GetKernelStatusUseCase
import com.acme.nimbus.domain.usecase.GetLastScriptRunUseCase
import com.acme.nimbus.domain.usecase.GetManagerRuntimeInfoUseCase
import com.acme.nimbus.domain.usecase.GetModuleReadmeUseCase
import com.acme.nimbus.domain.usecase.GetModuleReleaseDetailsUseCase
import com.acme.nimbus.domain.usecase.GetModuleUpdateChangelogUseCase
import com.acme.nimbus.domain.usecase.GetPlatformFeatureStatusUseCase
import com.acme.nimbus.domain.usecase.GetProfileTemplateUseCase
import com.acme.nimbus.domain.usecase.GetStringPreferenceUseCase
import com.acme.nimbus.domain.usecase.GetStringSetPreferenceUseCase
import com.acme.nimbus.domain.usecase.GetSuSFSStatusUseCase
import com.acme.nimbus.domain.usecase.GetSuperUserAppGroupUseCase
import com.acme.nimbus.domain.usecase.ImportAllowlistUseCase
import com.acme.nimbus.domain.usecase.ImportProfileTemplatesUseCase
import com.acme.nimbus.domain.usecase.InitializeApplicationUseCase
import com.acme.nimbus.domain.usecase.IsCatalogModuleCurrentUseCase
import com.acme.nimbus.domain.usecase.IsLateLoadModeUseCase
import com.acme.nimbus.domain.usecase.IsModuleUriAccessibleUseCase
import com.acme.nimbus.domain.usecase.IsNetworkAvailableUseCase
import com.acme.nimbus.domain.usecase.IsSoftRebootPreferredUseCase
import com.acme.nimbus.domain.usecase.IsSystemLanguageSettingsUseCase
import com.acme.nimbus.domain.usecase.LaunchSystemLanguageSettingsUseCase
import com.acme.nimbus.domain.usecase.LoadModuleIconUseCase
import com.acme.nimbus.domain.usecase.LoadSettingsPlatformUseCase
import com.acme.nimbus.domain.usecase.ObserveAssetDownloadUseCase
import com.acme.nimbus.domain.usecase.ObserveCatalogModulesUseCase
import com.acme.nimbus.domain.usecase.ObserveDownloadUseCase
import com.acme.nimbus.domain.usecase.ObserveDynamicManagerStateUseCase
import com.acme.nimbus.domain.usecase.ObserveInstalledModulesUseCase
import com.acme.nimbus.domain.usecase.ObserveKernelFlashUseCase
import com.acme.nimbus.domain.usecase.ObserveModuleCatalogRefreshingUseCase
import com.acme.nimbus.domain.usecase.ObserveProfileTemplateOfflineUseCase
import com.acme.nimbus.domain.usecase.ObserveProfileTemplateRefreshingUseCase
import com.acme.nimbus.domain.usecase.ObserveProfileTemplatesUseCase
import com.acme.nimbus.domain.usecase.ObserveRepositorySourcesUseCase
import com.acme.nimbus.domain.usecase.ObserveStartupStateUseCase
import com.acme.nimbus.domain.usecase.ObserveSulogStateUseCase
import com.acme.nimbus.domain.usecase.ObserveSuperUserStateUseCase
import com.acme.nimbus.domain.usecase.ObserveUmountStateUseCase
import com.acme.nimbus.domain.usecase.PeekOneshotScriptUseCase
import com.acme.nimbus.domain.usecase.PrepareScriptUseCase
import com.acme.nimbus.domain.usecase.RebootUseCase
import com.acme.nimbus.domain.usecase.RefreshDynamicManagerUseCase
import com.acme.nimbus.domain.usecase.RefreshInstalledModulesUseCase
import com.acme.nimbus.domain.usecase.RefreshModuleCatalogUseCase
import com.acme.nimbus.domain.usecase.RefreshProfileTemplatesUseCase
import com.acme.nimbus.domain.usecase.RefreshSulogUseCase
import com.acme.nimbus.domain.usecase.RefreshSuperUsersUseCase
import com.acme.nimbus.domain.usecase.RefreshUmountPathsUseCase
import com.acme.nimbus.domain.usecase.ReleaseScriptUseCase
import com.acme.nimbus.domain.usecase.RemoveModuleRepositoryUseCase
import com.acme.nimbus.domain.usecase.RemovePreferenceUseCase
import com.acme.nimbus.domain.usecase.RemoveUmountPathUseCase
import com.acme.nimbus.domain.usecase.RenameModuleRepositoryUseCase
import com.acme.nimbus.domain.usecase.ResolveModuleUpdateUseCase
import com.acme.nimbus.domain.usecase.RunScriptUseCase
import com.acme.nimbus.domain.usecase.SaveModuleActionLogUseCase
import com.acme.nimbus.domain.usecase.SaveProfileTemplateUseCase
import com.acme.nimbus.domain.usecase.SelectDynamicManagerUseCase
import com.acme.nimbus.domain.usecase.SetAppProfileUseCase
import com.acme.nimbus.domain.usecase.SetAppSepolicyUseCase
import com.acme.nimbus.domain.usecase.SetBooleanPreferenceUseCase
import com.acme.nimbus.domain.usecase.SetDefaultUmountModulesUseCase
import com.acme.nimbus.domain.usecase.SetKernelUmountEnabledUseCase
import com.acme.nimbus.domain.usecase.SetManualDynamicManagerUseCase
import com.acme.nimbus.domain.usecase.SetModuleEnabledUseCase
import com.acme.nimbus.domain.usecase.SetModuleRemovedUseCase
import com.acme.nimbus.domain.usecase.SetSelinuxHideEnabledUseCase
import com.acme.nimbus.domain.usecase.SetShellSuAdbOnlyEnabledUseCase
import com.acme.nimbus.domain.usecase.SetStringPreferenceUseCase
import com.acme.nimbus.domain.usecase.SetStringSetPreferenceUseCase
import com.acme.nimbus.domain.usecase.SetSuEnabledUseCase
import com.acme.nimbus.domain.usecase.StartKernelFlashUseCase
import com.acme.nimbus.domain.usecase.SuSFSConfigUseCase
import com.acme.nimbus.domain.usecase.TakeModuleUriPermissionUseCase
import com.acme.nimbus.domain.usecase.TransliterateTextUseCase
import com.acme.nimbus.domain.usecase.UpdateAppearanceUseCase
import com.acme.nimbus.domain.usecase.UpdateCachedModuleEnabledUseCase
import com.acme.nimbus.domain.usecase.UpdatePlatformSettingUseCase
import com.acme.nimbus.domain.usecase.ValidateSepolicyUseCase
import com.acme.nimbus.ui.activity.util.ThemeUtils
import com.acme.nimbus.ui.component.ZipFileDetector
import com.acme.nimbus.ui.theme.BackgroundManager
import com.acme.nimbus.ui.theme.CardConfig
import com.acme.nimbus.ui.theme.ThemeConfig
import com.acme.nimbus.ui.util.Shortcut
import com.acme.nimbus.ui.viewmodel.AppProfileViewModel
import com.acme.nimbus.ui.viewmodel.DynamicManagerViewModel
import com.acme.nimbus.ui.viewmodel.ExecuteModuleActionViewModel
import com.acme.nimbus.ui.viewmodel.FlashViewModel
import com.acme.nimbus.ui.viewmodel.HomeViewModel
import com.acme.nimbus.ui.viewmodel.LicenseViewModel
import com.acme.nimbus.ui.viewmodel.InstallViewModel
import com.acme.nimbus.ui.viewmodel.KernelFlashViewModel
import com.acme.nimbus.ui.viewmodel.MainIntentViewModel
import com.acme.nimbus.ui.viewmodel.ModuleDetailViewModel
import com.acme.nimbus.ui.viewmodel.ModuleRepoViewModel
import com.acme.nimbus.ui.viewmodel.ModuleViewModel
import com.acme.nimbus.ui.viewmodel.RepositorySourcesViewModel
import com.acme.nimbus.ui.viewmodel.ScriptRunViewModel
import com.acme.nimbus.ui.viewmodel.SettingsViewModel
import com.acme.nimbus.ui.viewmodel.SuSFSViewModel
import com.acme.nimbus.ui.viewmodel.SulogViewModel
import com.acme.nimbus.ui.viewmodel.SuperUserViewModel
import com.acme.nimbus.ui.viewmodel.TemplateEditorViewModel
import com.acme.nimbus.ui.viewmodel.TemplateViewModel
import com.acme.nimbus.ui.viewmodel.UmountManagerScreenViewModel
import com.acme.nimbus.ui.webui.MonetColorsProvider
import org.koin.android.ext.koin.androidApplication
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

val applicationScopeQualifier = named("applicationScope")

val coreModule = module {
    single<CoroutineScope>(applicationScopeQualifier) {
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
    single {
        OkHttpClient.Builder()
            .cache(Cache(File(androidApplication().cacheDir, "okhttp"), 10L * 1024L * 1024L))
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", "Flowers/${BuildConfig.VERSION_CODE}")
                        .header("Accept-Language", Locale.getDefault().toLanguageTag())
                        .build(),
                )
            }
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .build()
    }
    single {
        val application = androidApplication()
        val iconSize = application.resources.getDimensionPixelSize(android.R.dimen.app_icon_size)
        ImageLoader.Builder(application)
            .components {
                add(AppIconKeyer())
                add(AppIconFetcher.Factory(iconSize, false, application))
            }
            .build()
    }
}

val repositoryModule = module {
    single { KsuCliRepository(androidApplication()) }
    single { LicenseStore(androidApplication()) }
    single { AppSignature(androidApplication()) }
    singleOf(::LicenseRepository)
    singleOf(::CountRepository)
    singleOf(::InstalledPackageCache)
    singleOf(::AppIconDataSource)
    singleOf(::RootServiceRepository)
    singleOf(::InstalledPackageRepository)
    single {
        SuperUserRepository(
            application = get(),
            cache = get(),
            installedPackageRepository = get(),
            profileRepository = get(),
            applicationScope = get(applicationScopeQualifier),
        )
    }
    single {
        AppSettingsRepository(
            context = androidApplication(),
            applicationScope = get(applicationScopeQualifier),
        )
    }
    singleOf(::StartupRepository)
    single {
        ApplicationInitializationRepository(
            application = get(),
            imageLoader = get(),
            applicationScope = get(applicationScopeQualifier),
            flashRepository = get(),
            ksuCliRepository = get(),
        )
    }
    singleOf(::ManagerUpdateRepository)
    singleOf(::ApplicationControlRepository)
    singleOf(::DownloadRepository)
    single { FlashRepository(get(), get(applicationScopeQualifier), get(), get()) }
    singleOf(::KernelRepository)
    singleOf(::HomeRuntimeRepository)
    singleOf(::HomeStateRepository)
    singleOf(::NetworkStatusRepository)
    singleOf(::NetworkRequestRepository)
    singleOf(::DynamicManagerRepository)
    singleOf(::SulogRepository)
    singleOf(::BugreportRepository)
    singleOf(::UmountRepository)
    singleOf(::ModuleCatalogRepository)
    single { ModuleReleaseRepository(get(), get(applicationScopeQualifier)) }
    singleOf(::ModuleIconRepository)
    single { KernelSuRegistryRepository(get(), get(), get(), get()) }
    singleOf(::RepositorySourceStore)
    singleOf(::ModuleRepository)
    singleOf(::ModulePreferencesRepository)
    singleOf(::ModuleActionRepository)
    single { ScriptRepository(androidApplication(), get(), get(applicationScopeQualifier)) }
    singleOf(::WebResourceRepository)
    singleOf(::WebUiRepository)
    singleOf(::ModuleFileRepository)
    singleOf(::ProfileRepository)
    singleOf(::ProfileTemplateRepository)
    singleOf(::SuSFSConfigHelper)
    singleOf(::SuSFSRepository)
    singleOf(::MonetCompatColorSource)
    singleOf(::ThemeRepository)
    single {
        val themeRepository = get<ThemeRepository>()
        ThemeConfig(themeRepository::defaultSeedColor)
    }
    singleOf(::CardConfig)
    singleOf(::BackgroundManager)
    singleOf(::ThemeUtils)
    singleOf(::LocaleHelper)
    singleOf(::LocaleRepository)
    singleOf(::SettingsPlatformRepository)
    singleOf(::ShortcutRepository)
    singleOf(::Shortcut)
    singleOf(::MonetColorsProvider)
    singleOf(::ZipFileDetector)
    single { HanziToPinyin.create() } bind TextTransliterator::class
}

val useCaseModule = module {
    factoryOf(::InitializeApplicationUseCase)
    factoryOf(::GetHomeBasicInfoUseCase)
    factoryOf(::IsNetworkAvailableUseCase)
    factoryOf(::LoadSettingsPlatformUseCase)
    factoryOf(::UpdateAppearanceUseCase)
    factoryOf(::UpdatePlatformSettingUseCase)
    factoryOf(::GetPlatformFeatureStatusUseCase)
    factoryOf(::IsSoftRebootPreferredUseCase)
    factoryOf(::CheckManagerUpdateUseCase)
    factoryOf(::EnsureManagerInstalledUseCase)
    factoryOf(::RebootUseCase)
    factoryOf(::EnqueueDownloadUseCase)
    factoryOf(::EnqueueManagerUpdateUseCase)
    factoryOf(::ObserveDownloadUseCase)
    factoryOf(::ObserveAssetDownloadUseCase)
    factoryOf(::GetKernelStatusUseCase)
    factoryOf(::GetInstallEnvironmentUseCase)
    factoryOf(::ExecuteFlashOperationUseCase)
    factoryOf(::CheckFlashModuleMountUseCase)
    factoryOf(::GetManagerRuntimeInfoUseCase)
    factoryOf(::GetKernelFeatureSettingsUseCase)
    factoryOf(::SetSuEnabledUseCase)
    factoryOf(::SetKernelUmountEnabledUseCase)
    factoryOf(::SetShellSuAdbOnlyEnabledUseCase)
    factoryOf(::ConfigureSuLogUseCase)
    factoryOf(::SetSelinuxHideEnabledUseCase)
    factoryOf(::SetDefaultUmountModulesUseCase)
    factoryOf(::IsLateLoadModeUseCase)
    factoryOf(::GetAppProfileUseCase)
    factoryOf(::SetAppProfileUseCase)
    factoryOf(::GetAppSepolicyUseCase)
    factoryOf(::SetAppSepolicyUseCase)
    factoryOf(::ControlAppUseCase)
    factoryOf(::ValidateSepolicyUseCase)
    factoryOf(::GetDefaultUmountModulesUseCase)
    factoryOf(::GetSuSFSStatusUseCase)
    factoryOf(::SuSFSConfigUseCase)
    factoryOf(::ApplyLanguageUseCase)
    factoryOf(::IsSystemLanguageSettingsUseCase)
    factoryOf(::LaunchSystemLanguageSettingsUseCase)
    factoryOf(::GenerateBugreportUseCase)
    factoryOf(::ObserveStartupStateUseCase)
    factoryOf(::GetSuperUserAppGroupUseCase)
    factoryOf(::ObserveCatalogModulesUseCase)
    factoryOf(::ObserveModuleCatalogRefreshingUseCase)
    factoryOf(::RefreshModuleCatalogUseCase)
    factoryOf(::GetCatalogModuleUseCase)
    factoryOf(::IsCatalogModuleCurrentUseCase)
    factoryOf(::GetModuleReadmeUseCase)
    factoryOf(::GetModuleReleaseDetailsUseCase)
    factoryOf(::LoadModuleIconUseCase)
    factoryOf(::ResolveModuleUpdateUseCase)
    factoryOf(::GetModuleUpdateChangelogUseCase)
    factoryOf(::ObserveRepositorySourcesUseCase)
    factoryOf(::AddModuleRepositoryUseCase)
    factoryOf(::RenameModuleRepositoryUseCase)
    factoryOf(::RemoveModuleRepositoryUseCase)
    factoryOf(::ObserveProfileTemplatesUseCase)
    factoryOf(::ObserveProfileTemplateRefreshingUseCase)
    factoryOf(::ObserveProfileTemplateOfflineUseCase)
    factoryOf(::RefreshProfileTemplatesUseCase)
    factoryOf(::GetProfileTemplateUseCase)
    factoryOf(::SaveProfileTemplateUseCase)
    factoryOf(::DeleteProfileTemplateUseCase)
    factoryOf(::ImportProfileTemplatesUseCase)
    factoryOf(::ExportProfileTemplatesUseCase)
    factoryOf(::GetBooleanPreferenceUseCase)
    factoryOf(::SetBooleanPreferenceUseCase)
    factoryOf(::GetStringPreferenceUseCase)
    factoryOf(::SetStringPreferenceUseCase)
    factoryOf(::GetStringSetPreferenceUseCase)
    factoryOf(::SetStringSetPreferenceUseCase)
    factoryOf(::ObserveDynamicManagerStateUseCase)
    factoryOf(::RefreshDynamicManagerUseCase)
    factoryOf(::SelectDynamicManagerUseCase)
    factoryOf(::SetManualDynamicManagerUseCase)
    factoryOf(::ClearDynamicManagerUseCase)
    factoryOf(::ObserveSulogStateUseCase)
    factoryOf(::RefreshSulogUseCase)
    factoryOf(::EnableSulogUseCase)
    factoryOf(::CleanSulogUseCase)
    factoryOf(::ObserveUmountStateUseCase)
    factoryOf(::RefreshUmountPathsUseCase)
    factoryOf(::AddUmountPathUseCase)
    factoryOf(::RemoveUmountPathUseCase)
    factoryOf(::ObserveKernelFlashUseCase)
    factoryOf(::StartKernelFlashUseCase)
    factoryOf(::RemovePreferenceUseCase)
    factoryOf(::ObserveSuperUserStateUseCase)
    factoryOf(::RefreshSuperUsersUseCase)
    factoryOf(::BackupAllowlistUseCase)
    factoryOf(::ImportAllowlistUseCase)
    factoryOf(::FetchRemoteTextUseCase)
    factoryOf(::IsModuleUriAccessibleUseCase)
    factoryOf(::TakeModuleUriPermissionUseCase)
    factoryOf(::ExtractModuleNameUseCase)
    factoryOf(::ExtractModuleIdUseCase)
    factoryOf(::ObserveInstalledModulesUseCase)
    factoryOf(::RefreshInstalledModulesUseCase)
    factoryOf(::CalculateInstalledModuleSizeUseCase)
    factoryOf(::UpdateCachedModuleEnabledUseCase)
    factoryOf(::ExecuteModuleActionUseCase)
    factoryOf(::PeekOneshotScriptUseCase)
    factoryOf(::PrepareScriptUseCase)
    factoryOf(::ReleaseScriptUseCase)
    factoryOf(::RunScriptUseCase)
    factoryOf(::GetLastScriptRunUseCase)
    factoryOf(::SaveModuleActionLogUseCase)
    factoryOf(::SetModuleEnabledUseCase)
    factoryOf(::SetModuleRemovedUseCase)
    factoryOf(::TransliterateTextUseCase)
}

val viewModelModule = module {
    viewModel { parameters -> ScriptRunViewModel(parameters[0], get(), get(), get(), get(), get()) }
    viewModel { parameters ->
        AppProfileViewModel(
            uid = parameters[0],
            packageName = parameters[1],
            getAppGroup = get(),
            getProfile = get(),
            getDefaultUmountModules = get(),
            setProfile = get(),
            getSepolicy = get(),
            setSepolicy = get(),
            controlApp = get(),
            validateSepolicy = get(),
        )
    }
    viewModelOf(::HomeViewModel)
    viewModelOf(::LicenseViewModel)
    viewModelOf(::InstallViewModel)
    viewModelOf(::MainIntentViewModel)
    viewModelOf(::KernelFlashViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::ModuleViewModel)
    viewModelOf(::SuperUserViewModel)
    viewModelOf(::SuSFSViewModel)
    viewModel { parameters -> ModuleRepoViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), parameters.getOrNull<String>()) }
    viewModel { parameters -> ModuleDetailViewModel(parameters[0], parameters[1], get(), get(), get(), get(), get(), get(), get()) }
    viewModelOf(::RepositorySourcesViewModel)
    viewModelOf(::TemplateViewModel)
    viewModel { parameters ->
        TemplateEditorViewModel(
            templateId = parameters[0],
            readOnly = parameters[1],
            isCreation = parameters[2],
            getTemplate = get(),
            saveTemplate = get(),
            deleteTemplate = get(),
        )
    }
    viewModelOf(::SulogViewModel)
    viewModelOf(::DynamicManagerViewModel)
    viewModelOf(::FlashViewModel)
    viewModelOf(::UmountManagerScreenViewModel)
    viewModel { parameters ->
        ExecuteModuleActionViewModel(
            moduleId = parameters[0],
            executeModuleAction = get(),
            saveModuleActionLog = get(),
        )
    }
}

val appModules = listOf(coreModule, repositoryModule, useCaseModule, viewModelModule)
