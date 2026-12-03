package com.onemind.backend.stock

import com.onemind.backend.common.error.VersionConflictException
import com.onemind.backend.stock.domain.LocationDraft
import com.onemind.backend.stock.domain.LocationNameBlankException
import com.onemind.backend.stock.domain.LocationNameTakenException
import com.onemind.backend.stock.domain.LocationNotFoundException
import com.onemind.backend.stock.domain.LocationRoleInUseException
import com.onemind.backend.stock.domain.LocationRoleRequiredException
import com.onemind.backend.stock.domain.LocationType
import com.onemind.backend.stock.domain.StockLocation
import com.onemind.backend.stock.domain.VenueLocations
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The location rules of `docs/domain/STOCK.md` (locations) and R31: names, receiving and sales roles, archiving. */
class VenueLocationsTest {
    private val bar = location("Main bar", LocationType.BAR, receiving = false, sales = true)
    private val storage = location("Back storage", LocationType.STORAGE, receiving = true, sales = false)
    private val venue = VenueLocations(listOf(bar, storage))

    @Test
    fun `the first location takes both roles whatever the draft says`() {
        val id = UUID.randomUUID()

        val changes = VenueLocations(emptyList()).add(id, draft(" Main bar ", receiving = false, sales = false))

        assertEquals(listOf(StockLocation(id, "Main bar", LocationType.BAR, true, true, 0)), changes.saved)
    }

    @Test
    fun `a later location without roles changes no other location`() {
        val changes = venue.add(UUID.randomUUID(), draft("Van", receiving = false, sales = false))

        assertEquals(listOf("Van"), changes.saved.map { it.name })
        assertEquals(false, changes.saved.single().isReceiving)
    }

    @Test
    fun `taking a role moves it from its holder, which is written first with a new version`() {
        val id = UUID.randomUUID()

        val changes = venue.add(id, draft("Cellar", receiving = true, sales = false))

        assertEquals(listOf(storage.copy(isReceiving = false, version = 1), changes.saved.last()), changes.saved)
        assertEquals(id, changes.saved.last().id)
        assertEquals(true, changes.saved.last().isReceiving)
    }

    @Test
    fun `names are unique ignoring case and surrounding spaces`() {
        assertThrows<LocationNameTakenException> { venue.add(UUID.randomUUID(), draft("  main BAR")) }
        assertThrows<LocationNameTakenException> { venue.update(storage.id, 0, draft("Main Bar", receiving = true)) }
    }

    @Test
    fun `a name of only Unicode spaces is blank after trimming`() {
        assertThrows<LocationNameBlankException> { venue.add(UUID.randomUUID(), draft("\u00A0\u2003")) }
        assertThrows<LocationNameBlankException> { venue.update(bar.id, 0, draft("\u00A0", sales = true)) }
    }

    @Test
    fun `a location may keep its own name in another case`() {
        val changes = venue.update(bar.id, 0, draft("MAIN BAR", sales = true))

        assertEquals(bar.copy(name = "MAIN BAR", version = 1), changes.saved.single())
    }

    @Test
    fun `a role is never dropped without a new holder`() {
        val receiving = assertThrows<LocationRoleRequiredException> { venue.update(storage.id, 0, draft("Back storage")) }
        val sales = assertThrows<LocationRoleRequiredException> { venue.update(bar.id, 0, draft("Main bar")) }

        assertEquals("RECEIVING_LOCATION_REQUIRED", receiving.code)
        assertEquals("SALES_LOCATION_REQUIRED", sales.code)
    }

    @Test
    fun `an update that takes the other role moves it`() {
        val changes = venue.update(bar.id, 0, draft("Main bar", receiving = true, sales = true))

        assertEquals(
            listOf(storage.copy(isReceiving = false, version = 1), bar.copy(isReceiving = true, version = 1)),
            changes.saved,
        )
    }

    @Test
    fun `a stale version or an unknown location is refused`() {
        assertThrows<VersionConflictException> { venue.update(bar.id, 3, draft("Main bar", sales = true)) }
        assertThrows<VersionConflictException> { venue.archive(bar.id, 3) }
        assertThrows<LocationNotFoundException> { venue.archive(UUID.randomUUID(), 0) }
    }

    @Test
    fun `a role holder is archived only as the last location`() {
        val van = location("Van", LocationType.VEHICLE, receiving = false, sales = false)

        val inUse = assertThrows<LocationRoleInUseException> { VenueLocations(listOf(bar, storage, van)).archive(storage.id, 0) }
        val archived = VenueLocations(listOf(bar, storage, van)).archive(van.id, 0)
        val last = VenueLocations(listOf(bar.copy(isReceiving = true))).archive(bar.id, 0)

        assertEquals(mapOf("role" to "RECEIVING"), inUse.params)
        assertEquals(van, archived.archived)
        assertEquals(emptyList(), archived.saved)
        assertEquals(bar.id, last.archived?.id)
    }

    @Test
    fun `adding needs no archive`() {
        assertNull(venue.add(UUID.randomUUID(), draft("Van")).archived)
    }

    private fun draft(
        name: String,
        receiving: Boolean = false,
        sales: Boolean = false,
    ) = LocationDraft(name, LocationType.BAR, receiving, sales)

    private fun location(
        name: String,
        type: LocationType,
        receiving: Boolean,
        sales: Boolean,
    ) = StockLocation(UUID.randomUUID(), name, type, receiving, sales, 0)
}
