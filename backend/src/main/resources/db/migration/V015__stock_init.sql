-- stock module: our own stock data per venue (docs/architecture/DB_SCHEMA.md#stock, docs/domain/STOCK.md).
-- First slice: locations. Locations are archived, never deleted (product rule 4); only the organization
-- purge deletes them (owner decision 2026-12-03, R31).

create schema stock;

create table stock.location (
    id                uuid        primary key default uuidv7(),
    venue_id          uuid        not null references account.venue (id),
    name              text        not null check (length(btrim(name)) between 1 and 60),
    type              text        not null check (type in ('BAR', 'STORAGE', 'VEHICLE', 'OTHER')),
    is_receiving      boolean     not null default false,
    is_sales_location boolean     not null default false,
    archived_at       timestamptz,
    version           int         not null default 0,
    created_at        timestamptz not null default now(),
    updated_at        timestamptz not null default now()
);

-- Among a venue's active locations: names are unique ignoring case, and at most one has each role
-- (the stock module keeps exactly one while any are active).
create unique index location_active_name_uq on stock.location (venue_id, lower(name)) where archived_at is null;
create unique index location_receiving_uq on stock.location (venue_id) where archived_at is null and is_receiving;
create unique index location_sales_uq on stock.location (venue_id) where archived_at is null and is_sales_location;
create index location_venue_idx on stock.location (venue_id);
