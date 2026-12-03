package com.onemind.backend.stock.application

import com.onemind.backend.account.api.VenueAccess
import com.onemind.backend.account.api.VenueRole
import com.onemind.backend.stock.domain.StockLocation
import com.onemind.backend.stock.infra.persistence.StockLocationRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** The Stock tab's location list: a venue's active locations. Owner only until P2 decides STAFF permissions. */
@Service
class GetStockLocations(
    private val venueAccess: VenueAccess,
    private val locations: StockLocationRepository,
) {
    @Transactional(readOnly = true)
    fun get(
        userId: UUID,
        venueId: UUID,
    ): List<StockLocation> {
        venueAccess.requireAccess(userId, venueId, VenueRole.OWNER)
        return locations.active(venueId)
    }
}
