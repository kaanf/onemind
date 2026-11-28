package com.onemind.sales.presentation.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import androidx.navigation.toRoute
import com.onemind.sales.domain.SalesPeriod
import com.onemind.sales.domain.losses.LossesPeriod
import com.onemind.sales.presentation.losses.LossesRoot
import com.onemind.sales.presentation.products.ProductsRoot
import com.onemind.sales.presentation.sales.SalesRoot
import kotlinx.datetime.LocalDate

/** The Sales tab: 02 Sales, with entry points to 02a Products by hour and 02c Discounts & losses. */
fun NavGraphBuilder.salesGraph(navController: NavController) {
    navigation<SalesGraphRoutes.Graph>(
        startDestination = SalesGraphRoutes.Sales,
    ) {
        composable<SalesGraphRoutes.Sales> {
            SalesRoot(
                onOpenProductsByHour = { date -> navController.navigate(SalesGraphRoutes.ProductsByHour(date?.toString())) },
                onOpenLosses = { period, date ->
                    val lossesPeriod = if (period == SalesPeriod.HOUR) LossesPeriod.DAY else LossesPeriod.valueOf(period.name)
                    navController.navigate(SalesGraphRoutes.Losses(date?.toString(), lossesPeriod.name))
                },
            )
        }
        composable<SalesGraphRoutes.ProductsByHour> { entry ->
            val route = entry.toRoute<SalesGraphRoutes.ProductsByHour>()
            ProductsRoot(onBack = { navController.navigateUp() }, initialDate = route.date?.let(LocalDate::parse))
        }
        composable<SalesGraphRoutes.Losses> { entry ->
            val route = entry.toRoute<SalesGraphRoutes.Losses>()
            LossesRoot(
                onBack = { navController.navigateUp() },
                initialDate = route.date?.let(LocalDate::parse),
                initialPeriod = LossesPeriod.valueOf(route.period),
            )
        }
    }
}
