package com.onemind.backend.stock.infra.persistence

import com.onemind.backend.common.lock.infra.persistence.advisoryXactLock
import com.onemind.backend.stock.domain.LocationType
import com.onemind.backend.stock.domain.StockLocation
import com.onemind.db.stock.tables.records.LocationRecord
import com.onemind.db.stock.tables.references.LOCATION
import org.jooq.DSLContext
import org.jooq.impl.DSL.function
import org.jooq.impl.SQLDataType
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

/** A venue's stock locations. Archived rows stay (product rule 4); only the organization purge deletes. */
@Repository
class StockLocationRepository(
    private val dsl: DSLContext,
) {
    /** Serialises location changes of one venue until the transaction ends (the role and name invariants span rows). */
    fun lockVenue(venueId: UUID) = dsl.advisoryXactLock("stock-locations:$venueId")

    /** A new UUIDv7 from PostgreSQL, the same generator as the column default (docs/api/README.md, identifiers). */
    fun newId(): UUID = requireNotNull(dsl.select(uuidv7()).fetchOne()?.value1())

    /** The venue's active locations, oldest first. */
    fun active(venueId: UUID): List<StockLocation> =
        dsl
            .selectFrom(LOCATION)
            .where(LOCATION.VENUE_ID.eq(venueId), LOCATION.ARCHIVED_AT.isNull)
            .orderBy(LOCATION.ID)
            .fetch()
            // Kotlin's inline map, not jOOQ's RecordMapper: records stay inside this method (R4).
            .toList()
            .map { it.toDomain() }

    /** Inserts [location], or updates it when its stored version is the one before [StockLocation.version]. */
    fun save(
        venueId: UUID,
        location: StockLocation,
        at: Instant,
    ) {
        val written =
            dsl
                .insertInto(LOCATION)
                .set(LOCATION.ID, location.id)
                .set(LOCATION.VENUE_ID, venueId)
                .set(LOCATION.NAME, location.name)
                .set(LOCATION.TYPE, location.type.name)
                .set(LOCATION.IS_RECEIVING, location.isReceiving)
                .set(LOCATION.IS_SALES_LOCATION, location.isSalesLocation)
                .set(LOCATION.VERSION, location.version)
                .set(LOCATION.CREATED_AT, at)
                .set(LOCATION.UPDATED_AT, at)
                .onConflict(LOCATION.ID)
                .doUpdate()
                .set(LOCATION.NAME, location.name)
                .set(LOCATION.TYPE, location.type.name)
                .set(LOCATION.IS_RECEIVING, location.isReceiving)
                .set(LOCATION.IS_SALES_LOCATION, location.isSalesLocation)
                .set(LOCATION.VERSION, location.version)
                .set(LOCATION.UPDATED_AT, at)
                .where(
                    LOCATION.VENUE_ID.eq(venueId),
                    LOCATION.ARCHIVED_AT.isNull,
                    LOCATION.VERSION.eq(location.version - 1),
                ).execute()
        check(written == 1) { "location ${location.id} changed outside the venue lock" }
    }

    fun archive(
        venueId: UUID,
        location: StockLocation,
        at: Instant,
    ) {
        val written =
            dsl
                .update(LOCATION)
                .set(LOCATION.ARCHIVED_AT, at)
                .set(LOCATION.UPDATED_AT, at)
                .set(LOCATION.VERSION, location.version + 1)
                .where(
                    LOCATION.ID.eq(location.id),
                    LOCATION.VENUE_ID.eq(venueId),
                    LOCATION.ARCHIVED_AT.isNull,
                    LOCATION.VERSION.eq(location.version),
                ).execute()
        check(written == 1) { "location ${location.id} changed outside the venue lock" }
    }

    /** Organization purge only (R31): every location of the venues, archived ones too. */
    fun deleteAll(venueIds: Collection<UUID>) {
        dsl.deleteFrom(LOCATION).where(LOCATION.VENUE_ID.`in`(venueIds)).execute()
    }

    private fun LocationRecord.toDomain() =
        StockLocation(
            id = requireNotNull(id),
            name = requireNotNull(name),
            type = LocationType.valueOf(requireNotNull(type)),
            isReceiving = requireNotNull(isReceiving),
            isSalesLocation = requireNotNull(isSalesLocation),
            version = requireNotNull(version),
        )

    private fun uuidv7() = function("uuidv7", SQLDataType.UUID)
}
