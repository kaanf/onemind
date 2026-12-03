package com.onemind.backend.stock.web

import com.onemind.api.v1.model.StockLocationCreateRequest
import com.onemind.api.v1.model.StockLocationUpdateRequest
import com.onemind.api.v1.model.StockLocations
import com.onemind.api.v1.model.VersionRequest
import com.onemind.api.v1.web.StockApi
import com.onemind.backend.common.security.CurrentUser
import com.onemind.backend.stock.application.EditStockLocations
import com.onemind.backend.stock.application.GetStockLocations
import com.onemind.backend.stock.domain.LocationDraft
import com.onemind.backend.stock.domain.LocationType
import com.onemind.backend.stock.domain.StockLocation
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import java.util.UUID
import com.onemind.api.v1.model.LocationType as LocationTypeDto
import com.onemind.api.v1.model.StockLocation as StockLocationDto

@RestController
class StockLocationController(
    private val getStockLocations: GetStockLocations,
    private val editStockLocations: EditStockLocations,
) : StockApi {
    override fun getStockLocations(venueId: UUID): ResponseEntity<StockLocations> =
        ResponseEntity.ok(getStockLocations.get(CurrentUser.id(), venueId).toDto())

    override fun createStockLocation(
        venueId: UUID,
        idempotencyKey: UUID,
        stockLocationCreateRequest: StockLocationCreateRequest,
    ): ResponseEntity<StockLocations> {
        val draft =
            with(stockLocationCreateRequest) {
                LocationDraft(name, type.toDomain(), isReceiving ?: false, isSalesLocation ?: false)
            }
        return ResponseEntity.status(HttpStatus.CREATED).body(editStockLocations.add(CurrentUser.id(), venueId, draft).toDto())
    }

    override fun updateStockLocation(
        venueId: UUID,
        locationId: UUID,
        stockLocationUpdateRequest: StockLocationUpdateRequest,
    ): ResponseEntity<StockLocations> {
        val request = stockLocationUpdateRequest
        val draft = LocationDraft(request.name, request.type.toDomain(), request.isReceiving, request.isSalesLocation)
        return ResponseEntity.ok(editStockLocations.update(CurrentUser.id(), venueId, locationId, request.version, draft).toDto())
    }

    override fun archiveStockLocation(
        venueId: UUID,
        locationId: UUID,
        versionRequest: VersionRequest,
    ): ResponseEntity<StockLocations> =
        ResponseEntity.ok(editStockLocations.archive(CurrentUser.id(), venueId, locationId, versionRequest.version).toDto())

    private fun List<StockLocation>.toDto() = StockLocations(locations = map { it.toDto() })

    private fun StockLocation.toDto() =
        StockLocationDto(
            id = id,
            name = name,
            type = LocationTypeDto.valueOf(type.name),
            isReceiving = isReceiving,
            isSalesLocation = isSalesLocation,
            version = version,
        )

    private fun LocationTypeDto.toDomain() = LocationType.valueOf(name)
}
