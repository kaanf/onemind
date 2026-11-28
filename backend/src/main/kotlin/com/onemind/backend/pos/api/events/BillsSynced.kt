package com.onemind.backend.pos.api.events

import java.time.LocalDate
import java.util.UUID

/**
 * Bills of [venueId] changed or their initial import windows finished on [businessDays] (ADR 0013, events; STORYOUS.md sync
 * strategy). A small signal: listeners (rollups, stock usage) read the bills through the pos read API.
 * Published when a sync page wrote something or an initial business-day window finished, including
 * an empty day (recorded coverage). Delivery is at least once, so listeners are idempotent.
 */
data class BillsSynced(
    val venueId: UUID,
    val businessDays: List<LocalDate>,
)
