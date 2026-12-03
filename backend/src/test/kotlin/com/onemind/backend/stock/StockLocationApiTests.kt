package com.onemind.backend.stock

import com.onemind.backend.TestcontainersConfiguration
import com.onemind.backend.common.security.AccessTokenIssuer
import com.onemind.backend.testing.TenancyFixture
import com.onemind.backend.testing.expectNoCrossVenueAccess
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.queryForObject
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** `/venues/{venueId}/locations` (S1, S4): the location list and form over the database. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest(properties = ["db-scheduler.enabled=false"])
@AutoConfigureMockMvc
class StockLocationApiTests {
    @Autowired
    lateinit var mockMvc: MockMvc

    @Autowired
    lateinit var jdbc: JdbcTemplate

    @Autowired
    lateinit var accessTokens: AccessTokenIssuer

    @Autowired
    lateinit var json: JsonMapper

    private val tenancy by lazy { TenancyFixture(jdbc, accessTokens) }

    @Test
    fun `a venue starts without locations, and the first one takes both roles`() {
        val owner = owner()
        list(owner).andExpect { jsonPath("$.locations.length()") { value(0) } }

        val body = create(owner, """{"name": " Main bar ", "type": "BAR"}""").andExpect { status { isCreated() } }.body()

        val main = body["locations"].single()
        assertEquals("Main bar", main["name"].asString())
        assertEquals(true, main["isReceiving"].asBoolean())
        assertEquals(true, main["isSalesLocation"].asBoolean())
        assertEquals(0, main["version"].asInt())
        assertEquals(body, list(owner).andExpect { status { isOk() } }.body())
    }

    @Test
    fun `a new receiving location takes the role over in the same response`() {
        val owner = owner()
        create(owner, """{"name": "Main bar", "type": "BAR"}""")

        val locations = create(owner, """{"name": "Back storage", "type": "STORAGE", "isReceiving": true}""").body()["locations"]

        assertEquals(listOf("Main bar", "Back storage"), locations.column("name") { asString() })
        assertEquals(listOf(false, true), locations.column("isReceiving") { asBoolean() })
        assertEquals(listOf(true, false), locations.column("isSalesLocation") { asBoolean() })
        assertEquals(listOf(1, 0), locations.column("version") { asInt() })
    }

    @Test
    fun `an edit saves the full location and raises its version, a stale version is 409`() {
        val owner = owner()
        val id = create(owner, """{"name": "Main bar", "type": "BAR"}""").firstId()

        val saved =
            update(owner, id, """{"name": "Bar", "type": "OTHER", "isReceiving": true, "isSalesLocation": true, "version": 0}""")
                .andExpect { status { isOk() } }
                .body()["locations"]
                .single()

        assertEquals("Bar", saved["name"].asString())
        assertEquals("OTHER", saved["type"].asString())
        assertEquals(1, saved["version"].asInt())
        update(owner, id, """{"name": "Bar 2", "type": "BAR", "isReceiving": true, "isSalesLocation": true, "version": 0}""")
            .andExpectProblem(409, "VERSION_CONFLICT")
    }

    @Test
    fun `rule violations answer with their codes`() {
        val owner = owner()
        val main = create(owner, """{"name": "Main bar", "type": "BAR"}""").firstId()
        create(owner, """{"name": "Van", "type": "VEHICLE"}""")

        create(owner, """{"name": "main BAR", "type": "STORAGE"}""").andExpectProblem(409, "LOCATION_NAME_TAKEN")
        update(owner, main, """{"name": "Main bar", "type": "BAR", "isReceiving": false, "isSalesLocation": true, "version": 0}""")
            .andExpectProblem(422, "RECEIVING_LOCATION_REQUIRED")
        archive(owner, main, 0).andExpectProblem(422, "LOCATION_ROLE_IN_USE").andExpect { jsonPath("$.params.role") { value("RECEIVING") } }
        update(owner, UUID.randomUUID(), """{"name": "X", "type": "BAR", "isReceiving": true, "isSalesLocation": true, "version": 0}""")
            .andExpectProblem(404, "LOCATION_NOT_FOUND")
        create(owner, """{"name": "   ", "type": "BAR"}""").andExpectProblem(400, "VALIDATION_FAILED")
        create(owner, """{"name": "\u00A0\u00A0", "type": "BAR"}""").andExpectProblem(400, "LOCATION_NAME_BLANK")
    }

    @Test
    fun `an archived location leaves the list but stays in the database, and its name is free again`() {
        val owner = owner()
        create(owner, """{"name": "Main bar", "type": "BAR"}""")
        val van = create(owner, """{"name": "Van", "type": "VEHICLE"}""").body()["locations"][1]["id"].asString().let(UUID::fromString)

        val remaining = archive(owner, van, 0).andExpect { status { isOk() } }.body()["locations"]

        assertEquals(listOf("Main bar"), remaining.column("name") { asString() })
        assertEquals(1, jdbc.queryForObject<Int>("select count(*) from stock.location where id = ? and archived_at is not null", van))
        archive(owner, van, 1).andExpectProblem(404, "LOCATION_NOT_FOUND")
        create(owner, """{"name": "Van", "type": "VEHICLE"}""").andExpect { status { isCreated() } }
    }

    @Test
    fun `the last location can be archived, and the next one takes both roles again`() {
        val owner = owner()
        val main = create(owner, """{"name": "Main bar", "type": "BAR"}""").firstId()

        archive(owner, main, 0).andExpect { jsonPath("$.locations.length()") { value(0) } }
        val next = create(owner, """{"name": "Bar", "type": "BAR"}""").body()["locations"].single()

        assertEquals(true, next["isReceiving"].asBoolean())
        assertEquals(true, next["isSalesLocation"].asBoolean())
    }

    @Test
    fun `a repeated create with the same key is replayed, not created twice`() {
        val owner = owner()
        val key = UUID.randomUUID()

        val first = create(owner, """{"name": "Main bar", "type": "BAR"}""", key).body()
        val replay = create(owner, """{"name": "Main bar", "type": "BAR"}""", key).andExpect { status { isCreated() } }.body()

        assertEquals(first, replay)
        assertEquals(1, jdbc.queryForObject<Int>("select count(*) from stock.location where venue_id = ?", owner.venue))
    }

    @Test
    fun `staff are refused until P2 decides their permissions`() {
        val token = tenancy.token(tenancy.staffA)

        mockMvc
            .get("/api/v1/venues/${tenancy.venueA}/locations") { header("Authorization", "Bearer $token") }
            .andExpectProblem(403, "VENUE_ROLE_REQUIRED")
    }

    @Test
    fun `other organizations' venues are not reachable`() {
        tenancy.expectNoCrossVenueAccess { venueId, token ->
            mockMvc.get("/api/v1/venues/$venueId/locations") { header("Authorization", "Bearer $token") }
        }
        tenancy.expectNoCrossVenueAccess { venueId, token ->
            mockMvc.post("/api/v1/venues/$venueId/locations") {
                header("Authorization", "Bearer $token")
                header("Idempotency-Key", UUID.randomUUID().toString())
                contentType = MediaType.APPLICATION_JSON
                content = """{"name": "Bar ${UUID.randomUUID()}", "type": "BAR"}"""
            }
        }
    }

    @Test
    fun `a location of another venue is not found, even by its own owner's id`() {
        val ownerA = Owner(tenancy.token(tenancy.ownerA), tenancy.venueA)
        val ownerB = Owner(tenancy.token(tenancy.ownerB), tenancy.venueB)
        val locationOfB = create(ownerB, """{"name": "Main bar", "type": "BAR"}""").firstId()

        update(ownerA, locationOfB, """{"name": "Mine", "type": "BAR", "isReceiving": true, "isSalesLocation": true, "version": 0}""")
            .andExpectProblem(404, "LOCATION_NOT_FOUND")
        archive(ownerA, locationOfB, 0).andExpectProblem(404, "LOCATION_NOT_FOUND")
    }

    private data class Owner(
        val token: String,
        val venue: UUID,
    )

    /** A fresh organization's owner and venue (a new fixture per call keeps tests apart). */
    private fun owner(): Owner {
        val fixture = TenancyFixture(jdbc, accessTokens)
        return Owner(fixture.token(fixture.ownerA), fixture.venueA)
    }

    private fun list(owner: Owner) =
        mockMvc.get("/api/v1/venues/${owner.venue}/locations") { header("Authorization", "Bearer ${owner.token}") }

    private fun create(
        owner: Owner,
        body: String,
        key: UUID = UUID.randomUUID(),
    ) = mockMvc.post("/api/v1/venues/${owner.venue}/locations") {
        header("Authorization", "Bearer ${owner.token}")
        header("Idempotency-Key", key.toString())
        contentType = MediaType.APPLICATION_JSON
        content = body
    }

    private fun update(
        owner: Owner,
        id: UUID,
        body: String,
    ) = mockMvc.put("/api/v1/venues/${owner.venue}/locations/$id") {
        header("Authorization", "Bearer ${owner.token}")
        contentType = MediaType.APPLICATION_JSON
        content = body
    }

    private fun archive(
        owner: Owner,
        id: UUID,
        version: Int,
    ) = mockMvc.post("/api/v1/venues/${owner.venue}/locations/$id/archive") {
        header("Authorization", "Bearer ${owner.token}")
        contentType = MediaType.APPLICATION_JSON
        content = """{"version": $version}"""
    }

    private fun <T> JsonNode.column(
        field: String,
        value: JsonNode.() -> T,
    ): List<T> = (0 until size()).map { get(it)[field].value() }

    private fun ResultActionsDsl.body(): JsonNode = json.readTree(andReturn().response.contentAsString)

    private fun ResultActionsDsl.firstId(): UUID = UUID.fromString(assertNotNull(body()["locations"][0]["id"]).asString())

    private fun ResultActionsDsl.andExpectProblem(
        status: Int,
        code: String,
    ) = andExpect {
        status { isEqualTo(status) }
        jsonPath("$.code") { value(code) }
    }
}
