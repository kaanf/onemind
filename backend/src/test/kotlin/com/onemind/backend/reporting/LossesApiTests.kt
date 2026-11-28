package com.onemind.backend.reporting

import com.onemind.backend.TestcontainersConfiguration
import com.onemind.backend.common.security.AccessTokenIssuer
import com.onemind.backend.pos.TestPosProvider
import com.onemind.backend.pos.application.RunPosSync
import com.onemind.backend.pos.infra.client.mock.MockPosProvider
import com.onemind.backend.testing.MutableClock
import com.onemind.backend.testing.TenancyFixture
import com.onemind.backend.testing.expectNoCrossVenueAccess
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.queryForObject
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * `GET /dashboard/losses` over synced demo bills (Friday 2026-11-20, 21:40 in Prague; data from 29 days
 * back). Expected values come from the `pos` tables with SQL, independent of the Kotlin calculation.
 */
@Import(TestcontainersConfiguration::class, LossesApiTests.Config::class)
@SpringBootTest(
    properties = [
        "db-scheduler.enabled=false",
        "onemind.pos.provider=mock",
        "onemind.pos.sync.initial-days=29",
        "onemind.pos.sync.initial-days-per-run=40",
    ],
)
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LossesApiTests {
    @TestConfiguration(proxyBeanMethods = false)
    class Config {
        @Bean
        @Primary
        fun testClock() = MutableClock(Instant.parse("2026-11-20T20:40:00Z"))

        @Bean
        @Primary
        fun testPosProvider(mock: MockPosProvider) = TestPosProvider(mock)
    }

    @Autowired
    lateinit var mockMvc: MockMvc

    @Autowired
    lateinit var jdbc: JdbcTemplate

    @Autowired
    lateinit var accessTokens: AccessTokenIssuer

    @Autowired
    lateinit var sync: RunPosSync

    @Autowired
    lateinit var json: JsonMapper

    /**
     * One synced demo organization for the tests that only read it: the sync and its rollups are the slow
     * part. Tests that change data (rollups, venue settings) sync their own with [syncedOwner].
     */
    private val shared by lazy { syncedOwner() }

    @Test
    fun `an unreadable-only day is unavailable and keeps its warning with or without coverage`() {
        val (owner, venue) = syncedOwner()
        jdbc.update("delete from reporting.hourly_sales where venue_id = ? and business_day = '2026-11-19'", venue)
        jdbc.update("delete from reporting.discount_daily where venue_id = ? and business_day = '2026-11-19'", venue)
        jdbc.update(
            "insert into pos.bill_quarantine (venue_id, external_id, reason, first_seen_at, last_attempt_at) " +
                "values (?, 'unreadable-only', 'SUB_MINOR_AMOUNT', timestamptz '2026-11-20T20:40:00Z', timestamptz '2026-11-20T20:40:00Z')",
            venue,
        )
        val response = get(owner, "period=DAY&date=2026-11-19", venue)
        assertEquals("NO_DATA_YET", response["status"].asString())
        assertEquals(1, response["dataGaps"]["quarantinedBillCount"].asInt())
        jdbc.update("delete from reporting.rollup_state where venue_id = ?", venue)
        val withoutCoverage = get(owner, "period=DAY&date=2026-11-19", venue)
        assertEquals("NO_DATA_YET", withoutCoverage["status"].asString())
        assertEquals(1, withoutCoverage["dataGaps"]["quarantinedBillCount"].asInt())
    }

    @Test
    fun `a covered empty day retains real zero figures`() {
        val (owner, venue) = syncedOwner()
        jdbc.update("delete from reporting.hourly_sales where venue_id = ? and business_day = '2026-11-19'", venue)
        jdbc.update("delete from reporting.discount_daily where venue_id = ? and business_day = '2026-11-19'", venue)
        val response = get(owner, "period=DAY&date=2026-11-19", venue)
        assertEquals("READY", response["status"].asString())
        assertEquals(0L, response["possibleLoss"]["total"]["amountMinor"].asLong())
        assertTrue(response["pendingVenueIds"].isEmpty)
    }

    @Test
    fun `an aggregate excludes a venue whose period starts before its coverage`() {
        val (owner, venue) = syncedOwner()
        val other =
            requireNotNull(
                jdbc.queryForObject<UUID>(
                    "select v.id from account.venue v join account.membership m on m.organization_id = v.organization_id " +
                        "where m.user_id = ? and v.id <> ? order by v.id limit 1",
                    owner,
                    venue,
                ),
            )
        jdbc.update("delete from reporting.rollup_state where venue_id = ? and business_day < '2026-11-18'", other)
        jdbc.update("update pos.bill set items_unreadable = true where venue_id = ? and business_day = '2026-11-18'", other)
        jdbc.update(
            "insert into pos.bill_quarantine (venue_id, external_id, reason, first_seen_at, last_attempt_at) " +
                "values (?, 'LT20261120999', 'SUB_MINOR_AMOUNT', timestamptz '2026-11-20T20:40:00Z', timestamptz '2026-11-20T20:40:00Z')",
            other,
        )
        val response = get(owner, "period=WEEK", venue, other)
        val alone = get(owner, "period=WEEK", venue)
        assertEquals("READY", response["status"].asString())
        assertEquals(alone["possibleLoss"], response["possibleLoss"])
        assertEquals(1, response["dataGaps"]["quarantinedBillCount"].asInt())
        assertEquals(alone["dataGaps"]["linelessBillCount"], response["dataGaps"]["linelessBillCount"])
        assertEquals(alone["dataGaps"]["outdatedBillCount"], response["dataGaps"]["outdatedBillCount"])
        assertEquals(listOf(other.toString()), response["pendingVenueIds"].toList().map { it.asString() })
        assertEquals("NO_DATA_YET", response["venues"].first { it["venueId"].asString() == other.toString() }["status"].asString())
    }

    @Test
    fun `uncovered and partially covered periods are unavailable rather than zero`() {
        val (owner, venue) = shared
        listOf("period=DAY&date=2026-09-01", "period=WEEK&date=2026-10-23", "period=MONTH&date=2026-10-25").forEach { query ->
            val response = get(owner, query, venue)
            assertEquals("NO_DATA_YET", response["status"].asString())
            assertTrue(response["possibleLoss"].isNull)
            assertTrue(response["comparison"].isNull)
            assertEquals(listOf(venue.toString()), response["pendingVenueIds"].toList().map { it.asString() })
            assertEquals("NO_DATA_YET", response["venues"].first()["status"].asString())
        }
    }

    @Test
    fun `this week's losses equal an independent SQL calculation`() {
        val (owner, venue) = shared

        val losses = get(owner, "period=WEEK", venue)

        assertEquals("READY", losses["status"].asString())
        val week = "b.venue_id = '$venue' and b.business_day between '2026-11-16' and '2026-11-20'"
        val discounts = long("select coalesce(sum(b.discount_minor), 0) from pos.bill b where $week and not b.deleted")
        val refunds = revenue("$week and b.refunded and not b.deleted")
        val deleted = long("select coalesce(sum(b.total_minor), 0) from pos.bill b where $week and b.deleted")
        val components = losses["possibleLoss"]["components"].associate { it["kind"].asString() to it["amount"]["amountMinor"].asLong() }
        assertEquals(mapOf("DISCOUNTS" to discounts, "REFUNDS" to refunds, "DELETED_BILLS" to deleted), components)
        assertEquals(discounts + refunds + deleted, losses["possibleLoss"]["total"]["amountMinor"].asLong())

        val refundedBills = long("select count(*) from pos.bill b where $week and b.refunded and not b.deleted")
        val deletedBills = long("select count(*) from pos.bill b where $week and b.deleted")
        val discountRecords =
            long(
                "select count(*) from pos.bill_item_discount d join pos.bill_item i on i.id = d.bill_item_id join pos.bill b on b.id = i.bill_id where $week and not b.deleted",
            )
        assertEquals(refundedBills, losses["refunds"]["records"].asLong())
        assertEquals(deletedBills, losses["deletedBills"]["records"].asLong())
        assertEquals(discountRecords + refundedBills + deletedBills, losses["records"].asLong())

        // The by-type list adds up to the discounts component (UNTYPED takes the bill-level rest).
        assertEquals(0, losses["dataGaps"]["discountMismatchDayCount"].asInt())
        assertEquals(discounts, losses["discountsByType"].toList().sumOf { it["amount"]["amountMinor"].asLong() })

        val paid = revenue("$week and not b.refunded and not b.deleted")
        assertEquals(
            share(discounts + refunds + deleted, paid).setScale(1, RoundingMode.HALF_UP).toPlainString(),
            losses["sharePercent"].asString(),
        )
        val unavailable = losses["unavailableComponents"].toList().map { it.asString() }
        assertEquals(listOf("UNPAID_CLOSED", "ITEM_VOIDS", "STOCK_CORRECTIONS"), unavailable)
    }

    @Test
    fun `the loss share is compared in percentage points with the same elapsed span`() {
        val (owner, venue) = shared

        val comparison = get(owner, "period=WEEK", venue)["comparison"]

        val week = "b.venue_id = '$venue' and b.business_day between '2026-11-16' and '2026-11-20'"
        val earlier =
            "b.venue_id = '$venue' and (b.business_day between '2026-11-09' and '2026-11-12' or " +
                "(b.business_day = '2026-11-13' and b.paid_at < timestamptz '2026-11-13T20:40:00Z'))"
        val current = share(loss(week), revenue("$week and not b.refunded and not b.deleted"))
        val previous = share(loss(earlier), revenue("$earlier and not b.refunded and not b.deleted"))
        assertEquals("2026-11-13", comparison["compared"]["to"].asString())
        assertEquals(previous.setScale(1, RoundingMode.HALF_UP).toPlainString(), comparison["previousSharePercent"].asString())
        assertEquals(current.subtract(previous).setScale(1, RoundingMode.HALF_UP).toPlainString(), comparison["changePoints"].asString())
    }

    @Test
    fun `record counts are hidden while a day is stored by an older calculation (rule 2)`() {
        val (owner, venue) = syncedOwner()
        jdbc.update("update reporting.rollup_state set rollup_version = 2 where venue_id = ? and business_day = '2026-11-18'", venue)

        val losses = get(owner, "period=WEEK", venue)

        assertTrue(losses["records"].isNull && losses["refunds"]["records"].isNull)
        assertTrue(losses["possibleLoss"]["total"]["amountMinor"].isNumber)
    }

    @Test
    fun `losses cover days, a venue without data is pending`() {
        val (owner, venue) = shared
        val pending = newVenue(owner)

        mockMvc.get("/api/v1/dashboard/losses?venueIds=$venue&period=HOUR") { bearer(owner) }.andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("LOSSES_HOUR_UNSUPPORTED") }
        }
        val alone = get(owner, "period=DAY", pending)
        assertEquals("NO_DATA_YET", alone["status"].asString())
        assertTrue(alone["possibleLoss"].isNull && alone["comparison"].isNull && alone["discountsByType"].isEmpty)
        assertTrue(alone["dataGaps"]["discountMismatchDayCount"].isNull)
    }

    @Test
    fun `another organization's venue is not found`() {
        TenancyFixture(jdbc, accessTokens).expectNoCrossVenueAccess { venueId, token ->
            mockMvc.get("/api/v1/dashboard/losses?venueIds=$venueId") { header("Authorization", "Bearer $token") }
        }
    }

    /** An owner whose demo organization is synced with its rollups refreshed; returns the owner and Letná. */
    private fun syncedOwner(): Pair<UUID, UUID> {
        val owner =
            requireNotNull(
                jdbc.queryForObject<UUID>(
                    "insert into account.app_user (email) values (?) returning id",
                    "losses-${UUID.randomUUID()}@example.com",
                ),
            )
        val organization = requireNotNull(jdbc.queryForObject<UUID>("insert into account.organization (name) values ('Demo') returning id"))
        jdbc.update("insert into account.membership (organization_id, user_id, role) values (?, ?, 'OWNER')", organization, owner)
        val connection =
            requireNotNull(
                jdbc.queryForObject<UUID>(
                    "insert into pos.pos_connection (organization_id, provider, external_merchant_id) values (?, 'STORYOUS', ?) returning id",
                    organization,
                    "${TestPosProvider.PREFIX}${UUID.randomUUID()}",
                ),
            )
        sync.run()
        val venue =
            requireNotNull(
                jdbc.queryForObject<UUID>(
                    "select venue_id from pos.venue_link where connection_id = ? and external_place_id = 'demo-letna'",
                    connection,
                ),
            )
        // Rollups come asynchronously (BillsSynced listener): wait for every venue of the connection.
        val deadline = System.nanoTime() + 120_000_000_000
        val pending =
            "select count(*) from pos.venue_link l where l.connection_id = '$connection' and " +
                "(select count(distinct business_day) from pos.bill b where b.venue_id = l.venue_id) <> " +
                "(select count(*) from reporting.rollup_state r where r.venue_id = l.venue_id)"
        while (long(pending) > 0) {
            check(System.nanoTime() < deadline) { "rollups not refreshed" }
            Thread.sleep(250)
        }
        return owner to venue
    }

    private fun newVenue(owner: UUID): UUID =
        requireNotNull(
            jdbc.queryForObject<UUID>(
                "insert into account.venue (organization_id, name, currency) select organization_id, 'Demo · New', 'CZK' from account.membership where user_id = ? returning id",
                owner,
            ),
        )

    private fun get(
        owner: UUID,
        query: String,
        vararg venues: UUID,
    ): JsonNode =
        json.readTree(
            mockMvc
                .get("/api/v1/dashboard/losses?venueIds=${venues.joinToString(",")}&$query") { bearer(owner) }
                .andExpect { status { isOk() } }
                .andReturn()
                .response.contentAsString,
        )

    private fun org.springframework.test.web.servlet.MockHttpServletRequestDsl.bearer(user: UUID) =
        header("Authorization", "Bearer ${accessTokens.issue(user).value}")

    private fun long(sql: String): Long = requireNotNull(jdbc.queryForObject<Long>(sql))

    /** Payments without tips of the bills matching [where] (alias `b`). */
    private fun revenue(where: String): Long =
        long(
            "select coalesce(sum((select sum(p.amount_minor) from pos.payment p where p.bill_id = b.id) - b.tips_minor), 0) from pos.bill b where $where",
        )

    /** Possible loss of the bills matching [where]: bill-level discounts + refunds + whole deleted bills. */
    private fun loss(where: String): Long =
        long("select coalesce(sum(b.discount_minor), 0) from pos.bill b where $where and not b.deleted") +
            revenue("$where and b.refunded and not b.deleted") +
            long("select coalesce(sum(b.total_minor), 0) from pos.bill b where $where and b.deleted")

    private fun share(
        loss: Long,
        revenue: Long,
    ): BigDecimal = BigDecimal.valueOf(loss).multiply(BigDecimal(100)).divide(BigDecimal.valueOf(revenue), 20, RoundingMode.HALF_UP)
}
