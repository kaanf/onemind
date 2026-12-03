# Roadmap

Where the project is and what comes next. Agents: read this after `AGENTS.md` at the start of a
session, pick the first unchecked item of the current phase (unless the owner says otherwise), and
tick items here in the same PR that completes them. When several sessions run in parallel, an
orchestrator assigns the items and is the only one who ticks them here: see
[PARALLEL_WORK.md](PARALLEL_WORK.md).

Last updated: 2026-11-22.

## Status

- **Phase 0 is done.** Product/design docs, ADRs 0001–0012, DB schema (`platform`, `account`,
  `pos`, `reporting`), backend scaffold, local Docker (Colima) are in `dev`.
- **Phase 1 is done.** Error handling, JSON logging + tracing, idempotency, event registry +
  db-scheduler and CI (backend build/test, spec lint, `oasdiff breaking`) are in `dev`.
- **Phases 2–4 are done except the items left open below** (phase-end audits, Apple/Google sign-in
  on mobile, the real Storyous client, retention and alerting follow-ups). Auth works end to end
  (backend #22–#50, mobile #58, #60, #62). Phase 4 runs on mock POS data (owner, 2026-11-21):
  `PosProvider` + demo mock (#57), sync (#59, #61), rollups (#63) with the SQL date-function gate
  (#64), interim demo onboarding (#66).
- **Current phase: 5 — Dashboards.** Backend endpoints for Today (#71), Sales (#76), Discounts &
  losses (#77), Products by hour (#84), plus `GET /venues` and `GET /me` (#78). On mobile, the Today
  screen (#80) has the venue list and scope (#83) and the offline read cache (#86).
- **Owner hold (2026-11-22 evening):** no new item is assigned until the owner lifts it.
- **iOS framework compile CI job is off** (owner, 2026-11-22, `CI_IOS_COMPILE=off`, #85); see the
  process item.
- **Blockers outside the code:** Storyous partnership / API credentials (P15, owner; not needed
  until the real client is connected); design
  additions for the first-release Stock tab landing and location form (owner, only needed in
  phase 6); update the design canvas to the two darkened colour tokens (`textSecondary`,
  `tablesRamp` step 5) from `docs/design/DESIGN_SYSTEM.md` (owner/designer).

## Process and guardrails (from the 2026-11-21 setup review; runs alongside the phases)

Every gate counts as done only when its PR proves it bites: either a linked red CI run from a
deliberate violation and the green run after it, or fixture tests in a job that feeds `CI result`
that assert the violation is caught and the allowed shape passes, and the same rule runs over the
real code in that job with a scope proven non-empty (owner, 2026-11-21).

- [x] Merge safety and coordination: orchestrator verifies checks itself, PLAN message, `critical
      areas` line, guard files, autonomy tier, batched owner questions, public-repo rule (#35)
- [x] Fork PR workflows need approval for all outside contributors (applied 2026-11-21)
- [x] `CI result` aggregator job (fails on failure, cancel or unexpected skip); iOS framework link job
      on mobile PRs feeds it (#33)
- [x] Rulesets: `dev` PR + `CI result` + squash only; `main` PR + `CI result` + merge commit only; no
      force push or deletion (applied 2026-11-21)
- [ ] Turn "iOS framework compile" back on (off since 2026-11-22 by the owner, repo variable
      `CI_IOS_COMPILE=off`, because it takes 20–30 min per PR): first make it faster (cache
      `~/.konan`, simulator tests only when iOS code changes), then `gh variable delete CI_IOS_COMPILE`.
      Until then mobile PRs run `:composeApp:linkDebugFrameworkIosSimulatorArm64` and the iOS tests
      locally and say so in the PR; ios.yml still builds the app after each merge to dev but doesn't
      run the iOS test suites: add the simulator test step and its gate to ios.yml first (ci)
- [ ] `docs/api/README.md` still calls a new response enum value breaking "until the mobile UNKNOWN
      fallback lands"; #81 landed it: rewrite the rule and decide whether `oasdiff` keeps failing on it
      (orchestrator + backend; from the #81 review)
- [ ] Label PRs touching guard files `guard-files` and comment the list (ci)
- [ ] `permissions.deny` snippets for each lane's `.claude/settings.local.json` (orchestrator)
- [ ] detekt 2.0 as a non-blocking report job with baseline, backend and mobile; one PR, half a day;
      dropped if it needs a Kotlin pin (ci)
- [ ] CI builds and tests the prod/release variant too: `-Ponemind.environment=prod`
      `:core:data:testAndroidHostTest :androidApp:assembleRelease` + an APK host check (ci; from the
      #52 review)
- [ ] "Version notes" in `backend/AGENTS.md` and `mobile/AGENTS.md`, each line linked to an official
      release note or migration guide (backend, mobile)
- [ ] Note for the owner: app-level venue scoping + test helper vs PostgreSQL row-level security
      (orchestrator; RLS would need an ADR)

## Phase 0 — Foundations ✅

- [x] Agent docs: `AGENTS.md`, `docs/` (product, domain, API, design, integrations, architecture)
- [x] Architecture decisions: ADR 0001–0012
- [x] DB schema for `platform`, `account`, `pos`, `reporting` (`docs/architecture/DB_SCHEMA.md`)
- [x] Storyous API verified; partnership research parked (`docs/product/STORYOUS_PARTNERSHIP.md`)
- [x] Backend scaffold (Spring Boot 4.2, Java 25), `infra/docker-compose.yml` (PostgreSQL 18 on 5433)
- [x] GitHub repo, `dev`/`main` branches, Docker via Colima

## Phase 1 — Backend infrastructure ✅

- [x] Version catalog (`gradle/libs.versions.toml`), ktlint (detekt deferred until 2.0 is stable)
- [x] OpenAPI spec skeleton (`docs/api/openapi.yaml`, split files, 3.0.3) + `kotlin-spring` codegen
      (`interfaceOnly`, Boot 4 / Jackson 3) + spec lint
- [x] Flyway migrations from `DB_SCHEMA.md`: `account`, `pos`, `reporting` (`platform` tables come with
      their own items below)
- [x] jOOQ codegen from the migrated schema (Testcontainers → Flyway → jOOQ), converters for
      `Money`/`Instant` in `common`
- [x] Module packages `account`, `pos`, `reporting`, `stock`, `common` + Spring Modulith boundary
      test (incl. jOOQ package rules)
- [x] Spring Modulith event publication registry (JDBC, `platform` schema, purge job) + db-scheduler
- [x] Error handling: `DomainException` hierarchy + RFC 9457 `@ControllerAdvice` (`code`, `detail`,
      `params`, `traceId`)
- [x] Structured JSON logging + Micrometer Tracing (`traceId`, `X-Request-Id`)
- [x] Idempotency-Key filter + `platform.idempotency_record`
- [x] GitHub Actions: backend build/test, spec lint + `oasdiff breaking`

## Phase 2 — Mobile scaffold ⏭️

- [x] Start from crew-kmp `build-logic` + version catalog (bump to current stable)
- [x] Modules per ADR 0011: `core:{api,data,domain,presentation,designsystem}`,
      `feature:{auth,today,sales,staff}`, `composeApp`, `androidApp`, `iosApp`
- [x] `core:api` generation from `openapi.yaml` (models only)
- [x] Design system: tokens, Inter / Inter Tight, components from `docs/design/DESIGN_SYSTEM.md`
      (light palette only; dark palette waits for P7)
- [x] App shell: navigation root, 4-tab bar (Today, Sales, Staff, Stock later), Koin + graph test (#32)
- [x] Variants `dev`/`prod` with BuildKonfig (Sentry moved to phase 7, owner 2026-11-22) (#52)
- [x] GitHub Actions: common tests + Android build on PR; iOS build on `dev`/`main` + nightly
      (nightly/manual iOS runs start once `main` has the workflow, i.e. after the first release)
- [x] `:core:konsist` guard module: ADR 0011 module rules, no `Float`/`Double` money, one clock seam
      (Konsist 0.18.1). No mobile feature screen starts before this merges. (#39)
- [x] Phase-end `REVIEW pr: audit` (2026-11-22: 0 blockers, follow-ups below)
- [x] Audit follow-up: 44×44 touch targets: `OneMindFilterChip` hit area via
      `minimumInteractiveComponentSize()`; heatmap cells either larger hit areas or a documented
      exception in `DESIGN_SYSTEM.md` with another way to reach each value (mobile) (#67)
- [x] Audit follow-up: `core:domain` `Money` (minor units + currency) / `Quantity` and the
      `core:presentation` money formatter (expect/actual, venue currency, tests incl. negative and
      large values); before the first dashboard screen. `Result`/`DataError`, `UiText`,
      `ObserveAsEvents` come with mobile auth (mobile) (#68)
- [x] Audit follow-up: Konsist rule for feature presentation sources: no `Color(0x…)`, no literal
      `.sp`, no literal `Text("…")` outside `@Preview`, with fixtures (guard file; mobile) (#69)
- [x] Audit nits: chart-label type token instead of `10.sp` in `BarChart`, KDoc on `Bar.value`
      (drawing only), ADR 0011 bundle-ID line cross-references ADR 0012 §2 (mobile) (#67, #80)

## Phase 3 — Auth (first vertical slice)

- [x] Backend: email code (start/verify), Apple, Google, JWT access + rotating refresh, logout,
      `DELETE /me` (ADR 0004)
- [x] Mobile: A1 sign in, A2 email code, secure token storage, refresh on 401, update screen on 426
      (core: API client, Keystore/Keychain session store, single-flight refresh, 426 state, iOS
      Keychain tests in CI (#58); screens and gate (#60); back-navigation test (#62))
- [ ] Android instrumented test for the Keystore session store (real device/emulator), before the
      first release (from the #58 review; the iOS Keychain store was tested in CI until the iOS job
      was switched off, #85)
- [ ] Mobile: Sign in with Apple / Google (A1): native SDKs + client IDs; buttons hidden behind the
      `SignInProviders` seam until then (deferred from mobile auth, 2026-11-22)
- [x] Backend: minimum app version (`X-App-Version` / `X-Platform`) → `426 Upgrade Required` (#36)
- [x] ADR 0013 "Backend module internal structure" (replaces ADR 0009) (#34)
- [x] Audit existing backend code against ADR 0013 and fix deviations (before the gates, no baseline)
      (#40, #41)
- [x] ArchUnit gates for ADR 0013 rules + Modulith `allowedDependencies`; `backend/AGENTS.md` names
      the reference module (#42)
- [x] Product-rule gates: no `Float`/`Double` money (backend + spec lint), single `BusinessDay` entry
      point with midnight and Europe/Prague DST tests, POS client read-only (fixtures fail on non-GET)
      (#43)
- [x] Gate follow-ups from the #39/#43 reviews: mobile Konsist reads `docs/api/lint/money-words.json`
      instead of a copy, one plural rule for not-money suffixes in all three gates; spec lint survives
      self-referencing schemas; `billNumber`-style ids not flagged; unreflectable classes fail the rule;
      `mobile/AGENTS.md` documents the typealias-to-`Double` limit;
      `backend/AGENTS.md` names the hour helper in `BusinessDayCalendar`; `METRICS.md` says rollup
      business dates come from `BusinessDayCalendar`, not SQL date functions (#47, #48)
- [x] End-to-end auth smoke test: real backend (Testcontainers) driven by a client generated from
      `openapi.yaml`: email code, refresh rotation, 401 refresh, 426 (#49)
- [x] JWT clock skew: 0 s for own access tokens, 60 s for Apple/Google ID tokens (owner, 2026-11-22)
      (#50)
- [ ] Phase-end `REVIEW pr: audit`
- [x] Tests for every auth rule; cross-venue access test helper
- [x] Security `AuthenticationEntryPoint` / `AccessDeniedHandler` answer `401`/`403` as RFC 9457
      problems through the `handlerExceptionResolver` (until then Spring Security's own responses)
- [x] The authenticated principal's name is the user's UUID (JWT `sub`): `IdempotencyFilter` scopes
      keys by it and skips requests without one

## Phase 4 — POS data (mock first)

Owner decision 2026-11-21: the real Storyous API is not connected for now; everything runs on mock
data behind `PosProvider`. Mock data is dev/demo only: never shown as a real venue's figures (rule 2).

- [x] `PosProvider` + mock provider: deterministic, realistic venues, menu, desks, staff and bills
      (bills across midnight, Europe/Prague DST days, discounts, refunds, whole deleted bills), shaped
      like the Storyous API in `docs/integrations/STORYOUS.md` and emitting only its verified fields: no
      open bills, item-level voids or shifts (`product/MVP_SCOPE.md#data-sources-in-the-first-release`). Acceptance (rule 2): enabled only in the
      local/dev profile; prod startup fails if it is configured (test); mock venues are visibly
      named as demo; no fixture data is packaged into the prod artifact; the `pos` scope anchor in
      `ModuleBoundaryTests` becomes a real class (same for `reporting`/`stock` in their first code PR)
      (#57)
- [x] Interim onboarding: after verify, a new account picks mock places on A5 (dev/demo only), which
      creates the organization, venues and membership; update `docs/product/SCREENS.md` (#66)
- [ ] `account.venue.demo` flag: additive migration, set by `VenueRegistry.register` from a `MOCK`
      connection, optional field on `GET /venues`, so the app can label demo venues (backend)
- [x] Sync jobs (db-scheduler) fed by `PosProvider`: places → venues, menu, desks, bills
      (`modifiedSince`), initial 90-day import, `BillsSynced` event (#59, #61)
- [ ] Owner confirmation: a place the POS hides, disables or stops reporting keeps its venue and
      history readable and only stops syncing (`pos.venue_link.active`, #59; STORYOUS.md "pending
      owner confirmation")
- [ ] Retention for `pos.sync_job` (one row per connection every 2 min, about 720 a day): keep N
      days, purge job (from the #59 review)
- [x] Reporting rollups refreshed from `BillsSynced`; rebuild job. Acceptance: a gate that fails when
      date functions decide a business day or hour (`METRICS.md`), scanning both Flyway/raw SQL
      (`date_trunc`, `AT TIME ZONE`, `::date`) and the jOOQ DSL equivalents (`DSL.trunc`, casts to
      `SQLDataType.DATE`, `atTimeZone`) (#63, #64)
- [ ] Later (P15): read-only Storyous client behind `PosProvider` (client credentials, token cache,
      paging), built and tested against recorded fixtures that fail on any non-GET call (the
      `posIsReadOnly` gate already has a non-empty scope since #57); verify the STORYOUS.md
      "assumptions to verify" list against the real API; onboarding A3–A5 (no OAuth redirect; see `docs/integrations/STORYOUS.md`)
- [x] Purge job: delete organizations whose `deletion_due_at` has passed (set by `DELETE /me`, #28) (#53)
- [x] Indexes on the `ON DELETE SET NULL` FKs (`bill.desk_id`, `bill.created_by_staff_id`,
      `bill.paid_by_staff_id`, `bill_item.product_id`, `product.category_id`, `category.parent_id`,
      `desk.section_id`), additive migration before real data (from the #53 review) (#70)
- [ ] Alertable signal for an organization the purge job keeps failing on (today: ERROR log), with
      phase 7 Sentry (from the #53 review)
- [ ] Phase-end `REVIEW pr: audit`

## Phase 5 — Dashboards

- [x] Today (01): endpoint (#71), screen with polling, ETag and data gaps (#80), venue list and
      scope, venue name and initials (#83)
- [ ] Tables "This week" (01a)
- [ ] Data gaps on Today and Sales (Today done in #80; Sales with its screen): an "N bills couldn't be read" note whenever
      `RollupReads.dataGaps` is above 0 (quarantined bills, bills without lines, outdated bills,
      payment mismatches);
      net revenue hidden while `bills_missing_net` > 0 (rule 2)
- [x] Backend endpoints: Sales (02) (#76), Products by hour (02a) (#84), Discounts & losses (02c) (#77)
- [x] Sales/Losses period coverage by `firstDay`: include only venues covered from the period
      start; exclude partially covered spans as unavailable instead of summing them as a whole.
      Comparison spans use the same start rule. Mobile names unavailable period data; regression
      tests preserve genuine zero totals for covered empty days and isolate mixed-coverage venues
      (#111; prerequisite for historical date selection).
- [ ] Backend endpoint: Hourly patterns (02b)
- [ ] Mobile screens: Sales (02), Products by hour (02a), Hourly patterns (02b), Discounts & losses
      (02c)
- [ ] Staff (03), Waiter detail (03a): 03 endpoint `GET /dashboard/staff` (this PR); 03 screen, 03a next
- [ ] Rule-based hint cards (codes + params), venue switcher / all-venues view
- [ ] Polling + ETag, offline read cache (DataStore): done for Today (#80, #86); each new screen
      adopts `ScreenCache` with its PR
- [ ] iOS run of the offline read cache (`:core:data:iosSimulatorArm64Test` or a simulator relaunch
      that shows cached figures) before any iOS build reaches the owner or testers (#86 review
      condition; the iOS path is compiled but not run). Same PR: a failed `clear()` leaves the other
      entries on disk; retry it or fix the comment in `DataStoreScreenCache` (mobile)
- [ ] Phase-end `REVIEW pr: audit`

## Phase 6 — Stock

- [x] Decide P13 / P14: stock is in the first release, our own system with Storyous read-only
      (owner, 2026-12-03, R31). First backend slice: locations + opening count. Stock work waits
      for the owner's go
- [x] Stock retention decision (rule 4 + GDPR): account deletion deletes the organization's stock
      data; rule 4 holds while it exists (owner, 2026-12-03, R31)
- [ ] `stock` schema + migrations; acceptance: the app DB role cannot DELETE/UPDATE stock history
      tables (REVOKE or trigger), proven by a test. Schema and `stock.location` (V015) done; the
      history tables come with movements and counts
- [ ] Purchase receipts: upload, ISDOC parsing, Claude Haiku 5.5 extraction, review, approve (ADR 0007)
- [ ] Locations + transfers, on-demand counts (opening count), recipes (column-mapping import).
      Backend slices: locations (`/venues/{venueId}/locations`, this PR), stock items, counts with
      the opening count; mobile `feature:stock` replaces the dev demo after them
- [ ] Design system components for stock screens: Stepper, FractionPicker, ChecklistRow
- [ ] Phase-end `REVIEW pr: audit`

## Phase 7 — Release preparation

- [ ] Precondition: the real Storyous client (phase 4 "Later", P15) is connected; no release on mock data
- [ ] Czech translation
- [ ] Hetzner VM: Caddy, backend, PostgreSQL, nightly off-site backups + restore test (ADR 0008)
- [ ] Production Sentry (incl. Sentry in the mobile hosts, moved from phase 2), uptime monitor,
      transactional email provider
- [ ] Confirm the prod API host (placeholder `https://api.onemind.app`: mobile BuildKonfig prod, JWT
      `iss`, problem type base) and update all three
- [ ] Prod config: set `APPLE_CLIENT_IDS` / `GOOGLE_CLIENT_IDS` (empty = provider off)
- [ ] Apple token revocation on account deletion (`/auth/revoke`): app sends `authorizationCode`,
      store the Apple refresh token per identity, `.p8` client-secret key; required before App Store
      review (deferred by the owner; `docs/architecture/README.md` item 12)
- [ ] Privacy policy, terms, GDPR review (account deletion, data retention)
- [ ] App Store / Play listings, first release `dev` → `main` + tag

## Later

- In-app account switching: `StoredSession` has no user id, so the read cache relies on every switch
  passing through sign-out (#83, #86); add a user id first if a switch flow is planned.

- detekt as a blocking check once 2.0 is stable (a non-blocking job is tried above); drop the ktlint Kotlin-compiler pin in
  `backend/build.gradle.kts` once ktlint supports the project's Kotlin version.


Assistant (chat, briefing, suggestions, knowledge; `ChatBubble`/`Composer` components), order plan, idle stock, corrections, staff
shifts via a staff app, multi-POS (Dotykačka first), product analytics (PostHog EU).
