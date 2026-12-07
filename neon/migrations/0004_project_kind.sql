-- Gift lists (docs/adr/0010-gift-lists.md): one new column on `public.projects` saying what the
-- project is for — 'STANDARD' or 'GIFTS', the client's `ProjectKind.name`. A plain text column
-- rather than an enum type or a check: a newer client may introduce a kind an older one does not
-- know, and every client reads an unknown value as 'STANDARD' rather than refusing the row.
--
-- Rollout order matters, exactly as in 0003: `SyncJson.encodeDefaults` is on, so every *new*
-- client always sends `kind`, and a push against a database without the column would fail on an
-- unknown column. Apply this migration **before** shipping the client. An *old* client omits the
-- column, and a PostgREST upsert only updates the columns it mentions, so its push leaves the
-- server's value untouched.

alter table if exists public.projects
    add column if not exists kind text not null default 'STANDARD';

-- The table-level grant from 0001 already covers every column, and 0002's revoked default
-- privileges mean nothing new is exposed: this file grants nothing, by design.
