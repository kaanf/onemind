package com.onemind.sales.presentation.navigation

import kotlinx.serialization.Serializable

sealed interface SalesGraphRoutes {
    @Serializable
    data object Graph : SalesGraphRoutes

    @Serializable
    data object Sales : SalesGraphRoutes

    /** 02a Products by hour. */
    @Serializable
    data class ProductsByHour(
        val date: String? = null,
    ) : SalesGraphRoutes

    /** 02c Discounts & losses. */
    @Serializable
    data class Losses(
        val date: String? = null,
        val period: String = "WEEK",
    ) : SalesGraphRoutes
}
