package com.onemind.composeapp.di

import com.onemind.composeapp.shell.AppShellViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val appShellModule =
    module {
        viewModelOf(::AppShellViewModel)
    }
