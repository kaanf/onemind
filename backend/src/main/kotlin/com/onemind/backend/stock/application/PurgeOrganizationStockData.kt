package com.onemind.backend.stock.application

import com.onemind.backend.account.api.events.OrganizationPurging
import com.onemind.backend.stock.infra.persistence.StockLocationRepository
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

/**
 * Deletes an organization's stock data inside the account purge transaction ([OrganizationPurging]).
 * Product rule 4 holds while the organization exists; account deletion removes it all (R31).
 */
@Component
class PurgeOrganizationStockData(
    private val locations: StockLocationRepository,
) {
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    fun on(event: OrganizationPurging) {
        locations.deleteAll(event.venueIds)
    }
}
