-- Kharcha: tables for online backup and sync.
--
-- Run this ONCE in your own Supabase project:
--   Supabase dashboard -> SQL Editor -> New query -> paste all of this -> Run.
-- It is safe to run again; it won't delete anything.
--
-- Every table is locked down with Row Level Security: a signed-in person can only read, add, change
-- or delete rows whose user_id is their own. The "anon" key that the app carries cannot see anyone's
-- data without a signed-in session.

-- ---------------------------------------------------------------- Entries
create table if not exists public.txns (
  uid         text primary key,                                   -- same id on every device
  user_id     uuid not null default auth.uid() references auth.users (id) on delete cascade,
  paise       bigint not null,                                    -- money in whole paise; negative = out
  category    text not null,
  note        text not null default '',
  ts          bigint not null,                                    -- when it happened (epoch milliseconds)
  updated_at  bigint not null,                                    -- last edit, set by the app; newest wins
  deleted     boolean not null default false,                     -- kept so a deletion reaches other devices
  cash        boolean not null default false,                     -- true = cash in hand, false = bank / UPI
  synced_at   timestamptz not null default now()                  -- set by the server, used to find changes
);

-- ---------------------------------------------------------------- Money lent to people
create table if not exists public.loans (
  uid         text primary key,
  user_id     uuid not null default auth.uid() references auth.users (id) on delete cascade,
  name        text not null,
  paise       bigint not null,
  note        text not null default '',
  created_ts  bigint not null,
  due_ts      bigint,                                             -- reminder time, if any
  settled_ts  bigint,                                             -- when it was paid back, if it was
  phone       text not null default '',                           -- who to send the reminder message to
  updated_at  bigint not null,
  deleted     boolean not null default false,
  synced_at   timestamptz not null default now()
);

-- ---------------------------------------------------------------- Budget and your own categories
create table if not exists public.settings (
  user_id     uuid primary key default auth.uid() references auth.users (id) on delete cascade,
  data        jsonb not null default '{}'::jsonb,
  updated_at  bigint not null,
  synced_at   timestamptz not null default now()
);

-- ---------------------------------------------------------------- Server-side change stamp
create or replace function public.kharcha_touch_synced_at()
returns trigger language plpgsql as $$
begin
  new.synced_at := now();
  return new;
end;
$$;

-- Added in v0.4.0 (cash wallet). Safe to run again; it only adds the column if it is missing.
alter table public.txns add column if not exists cash boolean not null default false;
-- Added in v0.5.0 (split a bill with friends).
alter table public.loans add column if not exists phone text not null default '';

drop trigger if exists kharcha_txns_touch on public.txns;
create trigger kharcha_txns_touch before insert or update on public.txns
  for each row execute function public.kharcha_touch_synced_at();

drop trigger if exists kharcha_loans_touch on public.loans;
create trigger kharcha_loans_touch before insert or update on public.loans
  for each row execute function public.kharcha_touch_synced_at();

drop trigger if exists kharcha_settings_touch on public.settings;
create trigger kharcha_settings_touch before insert or update on public.settings
  for each row execute function public.kharcha_touch_synced_at();

create index if not exists txns_user_synced  on public.txns  (user_id, synced_at);
create index if not exists loans_user_synced on public.loans (user_id, synced_at);

-- ---------------------------------------------------------------- Privacy: only your own rows
alter table public.txns     enable row level security;
alter table public.loans    enable row level security;
alter table public.settings enable row level security;

drop policy if exists "own rows" on public.txns;
create policy "own rows" on public.txns
  for all to authenticated using (auth.uid() = user_id) with check (auth.uid() = user_id);

drop policy if exists "own rows" on public.loans;
create policy "own rows" on public.loans
  for all to authenticated using (auth.uid() = user_id) with check (auth.uid() = user_id);

drop policy if exists "own rows" on public.settings;
create policy "own rows" on public.settings
  for all to authenticated using (auth.uid() = user_id) with check (auth.uid() = user_id);
