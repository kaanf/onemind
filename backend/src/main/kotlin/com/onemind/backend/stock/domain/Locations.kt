package com.onemind.backend.stock.domain

import com.onemind.backend.common.error.ConflictException
import com.onemind.backend.common.error.InvalidRequestException
import com.onemind.backend.common.error.NotFoundException
import com.onemind.backend.common.error.RuleViolationException
import com.onemind.backend.common.error.VersionConflictException
import java.util.UUID

/** A label the owner gives a location; sales come from the sales location whatever its type (R31). */
enum class LocationType { BAR, STORAGE, VEHICLE, OTHER }

/** A role exactly one active location of a venue holds (`docs/domain/STOCK.md`, locations). */
enum class LocationRole { RECEIVING, SALES }

data class StockLocation(
    val id: UUID,
    val name: String,
    val type: LocationType,
    val isReceiving: Boolean,
    val isSalesLocation: Boolean,
    val version: Int,
) {
    fun has(role: LocationRole): Boolean =
        when (role) {
            LocationRole.RECEIVING -> isReceiving
            LocationRole.SALES -> isSalesLocation
        }
}

/** What the owner enters in the location form. */
data class LocationDraft(
    val name: String,
    val type: LocationType,
    val isReceiving: Boolean,
    val isSalesLocation: Boolean,
)

/**
 * The rows a location command changes: [saved] are inserted or updated (version already raised) in this
 * order, so a location giving up a role is written before the one taking it; [archived] leaves.
 */
data class LocationChanges(
    val saved: List<StockLocation>,
    val archived: StockLocation? = null,
)

/**
 * A venue's active locations, the aggregate that keeps its invariants: names unique ignoring case, and
 * while any location is active exactly one is the receiving and exactly one the sales location. Taking a
 * role moves it from the location that had it; a role is never dropped without a new holder.
 */
class VenueLocations(
    private val active: List<StockLocation>,
) {
    fun add(
        id: UUID,
        draft: LocationDraft,
    ): LocationChanges {
        val name = locationName(draft.name)
        requireFreeName(name, except = null)
        val first = active.isEmpty()
        val created =
            StockLocation(
                id = id,
                name = name,
                type = draft.type,
                isReceiving = first || draft.isReceiving,
                isSalesLocation = first || draft.isSalesLocation,
                version = 0,
            )
        return LocationChanges(saved = handOver(created) + created)
    }

    fun update(
        id: UUID,
        version: Int,
        draft: LocationDraft,
    ): LocationChanges {
        val current = find(id, version)
        val name = locationName(draft.name)
        requireFreeName(name, except = id)
        LocationRole.entries.forEach { role ->
            val keeps = if (role == LocationRole.RECEIVING) draft.isReceiving else draft.isSalesLocation
            if (current.has(role) && !keeps) throw LocationRoleRequiredException(role)
        }
        val updated =
            current.copy(
                name = name,
                type = draft.type,
                isReceiving = draft.isReceiving,
                isSalesLocation = draft.isSalesLocation,
                version = current.version + 1,
            )
        return LocationChanges(saved = handOver(updated) + updated)
    }

    /** Archives the location; a role holder only when it is the last active location. */
    fun archive(
        id: UUID,
        version: Int,
    ): LocationChanges {
        val current = find(id, version)
        if (active.size > 1) {
            LocationRole.entries.firstOrNull { current.has(it) }?.let { throw LocationRoleInUseException(it) }
        }
        return LocationChanges(saved = emptyList(), archived = current)
    }

    /** The other locations that lose a role [holder] takes, with their version raised. */
    private fun handOver(holder: StockLocation): List<StockLocation> =
        active
            .filter { it.id != holder.id }
            .mapNotNull { other ->
                val losesReceiving = holder.isReceiving && other.isReceiving
                val losesSales = holder.isSalesLocation && other.isSalesLocation
                if (!losesReceiving && !losesSales) {
                    null
                } else {
                    other.copy(
                        isReceiving = other.isReceiving && !losesReceiving,
                        isSalesLocation = other.isSalesLocation && !losesSales,
                        version = other.version + 1,
                    )
                }
            }

    private fun find(
        id: UUID,
        version: Int,
    ): StockLocation {
        val current = active.firstOrNull { it.id == id } ?: throw LocationNotFoundException()
        if (current.version != version) throw VersionConflictException(version, current.version)
        return current
    }

    /** The trimmed name; blank after trimming (Unicode spaces too, which the request pattern lets through) is refused. */
    private fun locationName(raw: String): String = raw.trim().ifEmpty { throw LocationNameBlankException() }

    private fun requireFreeName(
        name: String,
        except: UUID?,
    ) {
        if (active.any { it.id != except && it.name.equals(name, ignoreCase = true) }) throw LocationNameTakenException()
    }
}

class LocationNotFoundException :
    NotFoundException(
        code = "LOCATION_NOT_FOUND",
        detail = "This location doesn't exist or was archived.",
    )

class LocationNameBlankException :
    InvalidRequestException(
        code = "LOCATION_NAME_BLANK",
        detail = "Give the location a name.",
    )

class LocationNameTakenException :
    ConflictException(
        code = "LOCATION_NAME_TAKEN",
        detail = "Another location already has this name.",
    )

/** The request takes [role] from its holder; another location must take it instead. */
class LocationRoleRequiredException(
    role: LocationRole,
) : RuleViolationException(
        code = "${role.name}_LOCATION_REQUIRED",
        detail = "Make another location the ${role.label()} location first.",
    )

class LocationRoleInUseException(
    role: LocationRole,
) : RuleViolationException(
        code = "LOCATION_ROLE_IN_USE",
        detail = "This is the ${role.label()} location. Make another location the ${role.label()} location first.",
        params = mapOf("role" to role.name),
    )

private fun LocationRole.label() =
    when (this) {
        LocationRole.RECEIVING -> "receiving"
        LocationRole.SALES -> "sales"
    }
