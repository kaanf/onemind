package com.onemind.sales.presentation.di

import com.onemind.sales.domain.losses.LossesPeriod
import com.onemind.sales.presentation.losses.LossesViewModel
import com.onemind.sales.presentation.products.ProductsViewModel
import kotlinx.datetime.LocalDate
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** ViewModels of the Sales detail screens (02a Products by hour, 02c Discounts & losses). */
val salesDetailPresentationModule =
    module {
        viewModel { parameters ->
            LossesViewModel(
                get(),
                get(),
                get(),
                parameters.getOrNull<LocalDate>(),
                parameters.getOrNull<LossesPeriod>() ?: LossesPeriod.WEEK,
            )
        }
        viewModel { parameters -> ProductsViewModel(get(), get(), get(), parameters.getOrNull<LocalDate>()) }
    }
