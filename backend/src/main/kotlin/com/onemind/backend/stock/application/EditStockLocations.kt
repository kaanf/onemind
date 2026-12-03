package com.onemind.backend.stock.application

import com.onemind.backend.account.api.VenueAccess
import com.onemind.backend.account.api.VenueRole
import com.onemind.backend.stock.domain.LocationChanges
import com.onemind.backend.stock.domain.LocationDraft
import com.onemind.backend.stock.domain.StockLocation
import com.onemind.backend.stock.domain.VenueLocations
import com.onemind.backend.stock.infra.persistence.StockLocationRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

/**
 * The location form (S1, ES1): add, edit and archive a venue's stock locations. Each command locks the
 * venue's locations, applies [VenueLocations] (names, receiving and sales roles) and returns the active
 * locations after the change. Owner only until P2 decides STAFF permissions.
 */
@Service
class EditStockLocations(
    private val venueAccess: VenueAccess,
    private val locations: StockLocationRepository,
    private val clock: Clock,
) {
    @Transactional
    fun add(
        userId: UUID,
        venueId: UUID,
        draft: LocationDraft,
    ): List<StockLocation> = change(userId, venueId) { it.add(locations.newId(), draft) }

    @Transactional
    fun update(
        userId: UUID,
        venueId: UUID,
        locationId: UUID,
        version: Int,
        draft: LocationDraft,
    ): List<StockLocation> = change(userId, venueId) { it.update(locationId, version, draft) }

    // Once stock is tracked, archiving also requires the location to hold no stock (docs/domain/STOCK.md).
    @Transactional
    fun archive(
        userId: UUID,
        venueId: UUID,
        locationId: UUID,
        version: Int,
    ): List<StockLocation> = change(userId, venueId) { it.archive(locationId, version) }

    private fun change(
        userId: UUID,
        venueId: UUID,
        command: (VenueLocations) -> LocationChanges,
    ): List<StockLocation> {
        venueAccess.requireAccess(userId, venueId, VenueRole.OWNER)
        locations.lockVenue(venueId)
        val changes = command(VenueLocations(locations.active(venueId)))
        val at = clock.instant()
        changes.saved.forEach { locations.save(venueId, it, at) }
        changes.archived?.let { locations.archive(venueId, it, at) }
        return locations.active(venueId)
    }
}
