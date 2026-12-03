package com.onemind.backend

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.queryForObject
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

// Rules from docs/architecture/DB_SCHEMA.md that the schema itself enforces.
// Plain SQL on purpose: these tests check the migrations, not the jOOQ layer.
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class MigrationTests {
    @Autowired
    lateinit var jdbc: JdbcTemplate

    @Test
    fun `flyway history lives in platform and module schemas exist`() {
        val schemas =
            jdbc.queryForList(
                "select schema_name from information_schema.schemata where schema_name in ('platform', 'account', 'pos', 'reporting', 'stock')",
                String::class.java,
            )
        assertEquals(setOf("platform", "account", "pos", "reporting", "stock"), schemas.toSet())
        assertEquals(0, jdbc.queryForObject<Int>("select count(*) from platform.flyway_schema_history where not success"))
    }

    @Test
    fun `every foreign key has an index led by its columns`() {
        assertTrue(
            count("select count(*) from pg_constraint where contype = 'f' and $OUR_SCHEMAS") >=
                MIN_FOREIGN_KEYS,
        )
        assertEquals(emptyList(), unindexedForeignKeys())
    }

    @Test
    fun `the foreign-key index check catches a key without an index`() {
        jdbc.execute("create table pos.fk_check_parent (id uuid primary key)")
        jdbc.execute(
            "create table pos.fk_check_child (id uuid primary key, parent_id uuid references pos.fk_check_parent (id) on delete set null)",
        )
        assertTrue(FIXTURE_KEY in unindexedForeignKeys())

        jdbc.execute("create index fk_check_child_parent_id_idx on pos.fk_check_child (parent_id) where parent_id is not null")
        assertTrue(FIXTURE_KEY !in unindexedForeignKeys())
    }

    @Test
    fun `the foreign-key index check covers a schema added later`() {
        jdbc.execute("create schema fk_check_new")
        jdbc.execute("create table fk_check_new.parent (id uuid primary key)")
        jdbc.execute("create table fk_check_new.child (id uuid primary key, parent_id uuid not null references fk_check_new.parent (id))")

        assertTrue("fk_check_new.child.child_parent_id_fkey" in unindexedForeignKeys())
    }

    /**
     * Foreign keys of our schemas with no index whose leading columns are the key's columns: deleting or
     * changing a referenced row would scan the referencing table. A partial index counts.
     */
    private fun unindexedForeignKeys(): List<String> =
        jdbc
            .queryForList(
                """
                select c.conrelid::regclass::text || '.' || c.conname
                from pg_constraint c
                where c.contype = 'f' and c.$OUR_SCHEMAS
                  and not exists (
                    select 1 from pg_index i
                    where i.indrelid = c.conrelid and i.indisvalid
                      and (string_to_array(i.indkey::text, ' ')::int2[])[1:array_length(c.conkey, 1)] @> c.conkey
                      and (string_to_array(i.indkey::text, ' ')::int2[])[1:array_length(c.conkey, 1)] <@ c.conkey
                  )
                order by 1
                """.trimIndent(),
                String::class.java,
            ).filterNotNull()

    @Test
    fun `user email is unique ignoring case`() {
        insertUser("owner@example.com")

        assertFailsWith<DataIntegrityViolationException> { insertUser("Owner@Example.com") }
    }

    @Test
    fun `membership role is checked`() {
        val organizationId = insertOrganization()
        val userId = insertUser("staff@example.com")

        assertFailsWith<DataIntegrityViolationException> {
            jdbc.update(
                "insert into account.membership (organization_id, user_id, role) values (?, ?, 'MANAGER')",
                organizationId,
                userId,
            )
        }
    }

    @Test
    fun `bill external id is unique per venue`() {
        val venueId = insertVenue()
        insertBill(venueId, "bill-1")
        insertBill(insertVenue(), "bill-1")

        assertFailsWith<DataIntegrityViolationException> { insertBill(venueId, "bill-1") }
    }

    @Test
    fun `deleting a bill removes its items and payments`() {
        val venueId = insertVenue()
        val billId = insertBill(venueId, "bill-1")
        jdbc.update(
            "insert into pos.bill_item (bill_id, venue_id, line_no, name, quantity, total_minor) values (?, ?, 1, 'Pilsner', 2, 12000)",
            billId,
            venueId,
        )
        jdbc.update("insert into pos.payment (bill_id, method_raw, method_kind, amount_minor) values (?, 'card', 'CARD', 12000)", billId)

        jdbc.update("delete from pos.bill where id = ?", billId)

        assertEquals(0, jdbc.queryForObject<Int>("select count(*) from pos.bill_item where bill_id = ?", billId))
        assertEquals(0, jdbc.queryForObject<Int>("select count(*) from pos.payment where bill_id = ?", billId))
    }

    @Test
    fun `deleting a user removes identities, tokens, memberships and followed venues`() {
        val userId = insertUser("leaving@example.com")
        val venueId = insertVenue()
        jdbc.update("insert into account.user_identity (user_id, provider, subject) values (?, 'APPLE', 'apple-sub')", userId)
        jdbc.update(
            "insert into account.refresh_token (user_id, family_id, token_hash, expires_at) values (?, ?, 'hash', now() + interval '30 days')",
            userId,
            UUID.randomUUID(),
        )
        jdbc.update("insert into account.membership (organization_id, user_id, role) values (?, ?, 'OWNER')", insertOrganization(), userId)
        jdbc.update("insert into account.followed_venue (user_id, venue_id) values (?, ?)", userId, venueId)

        jdbc.update("delete from account.app_user where id = ?", userId)

        for (table in listOf("user_identity", "refresh_token", "membership", "followed_venue")) {
            assertEquals(0, jdbc.queryForObject<Int>("select count(*) from account.$table where user_id = ?", userId), table)
        }
    }

    private fun insertOrganization(): UUID = insertReturningId("insert into account.organization (name) values ('Bar group') returning id")

    private fun insertUser(email: String): UUID = insertReturningId("insert into account.app_user (email) values (?) returning id", email)

    private fun insertVenue(): UUID =
        insertReturningId(
            "insert into account.venue (organization_id, name, currency) values (?, 'Bar', 'CZK') returning id",
            insertOrganization(),
        )

    private fun insertBill(
        venueId: UUID,
        externalId: String,
    ): UUID =
        insertReturningId(
            """
            insert into pos.bill (venue_id, external_id, paid_at, business_day, total_minor, currency, external_modified_at)
            values (?, ?, now(), current_date, 12000, 'CZK', now())
            returning id
            """.trimIndent(),
            venueId,
            externalId,
        )

    private fun insertReturningId(
        sql: String,
        vararg args: Any,
    ): UUID = checkNotNull(jdbc.queryForObject(sql, UUID::class.java, *args))

    private fun count(sql: String): Int = requireNotNull(jdbc.queryForObject<Int>(sql))

    private companion object {
        // Every schema but PostgreSQL's own, so a new module schema (stock, …) is covered without a change here.
        const val OUR_SCHEMAS =
            "connamespace::regnamespace::text not in ('pg_catalog', 'information_schema', 'public') " +
                "and connamespace::regnamespace::text not like 'pg\\_%'"

        // 40 foreign keys when this check was added; a much smaller set means the query lost its scope.
        const val MIN_FOREIGN_KEYS = 35
        const val FIXTURE_KEY = "pos.fk_check_child.fk_check_child_parent_id_fkey"
    }
}
