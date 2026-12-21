-- Duels between friends, adapted from Sophia's for Bovary.
--
-- What lives on the server: each member's duel card (a handle, trophies,
-- wins), friendships, and the duels between two members. The questions do not:
-- both phones build the same ten questions from the content bundled with the
-- app, out of the seed and the language stored on the duel. Duels against
-- Bovary's bots are played on the device alone.
--
-- A friend duel is asynchronous: its creator plays first, then shares a link
-- (bovary-app.com/duel/<code>) or challenges a friend from the list; the other
-- player plays the same questions, and the result is settled when both are in.
--
-- The app never reads the tables directly: every access goes through the
-- SECURITY DEFINER functions below, which check auth.uid().

-- ---------- tables ----------

create table if not exists public.duel_players (
  user_id uuid primary key references auth.users (id) on delete cascade,
  handle text not null unique check (handle ~ '^[a-z0-9_.]{3,20}$'),
  display_name text not null default '',
  -- The code that adds this member as a friend (shown as a link and a QR code).
  friend_code text not null unique,
  avatar smallint not null default 0,
  trophies int not null default 0 check (trophies >= 0),
  best_trophies int not null default 0,
  games int not null default 0,
  wins int not null default 0,
  losses int not null default 0,
  draws int not null default 0,
  win_streak int not null default 0,
  best_win_streak int not null default 0,
  language text not null default 'en',
  last_seen timestamptz not null default now(),
  created_at timestamptz not null default now()
);

create table if not exists public.duel_friendships (
  requester uuid not null references auth.users (id) on delete cascade,
  addressee uuid not null references auth.users (id) on delete cascade,
  status text not null default 'pending' check (status in ('pending', 'accepted')),
  created_at timestamptz not null default now(),
  primary key (requester, addressee),
  check (requester <> addressee)
);

create index if not exists duel_friendships_addressee_idx on public.duel_friendships (addressee);

create table if not exists public.duel_challenges (
  id uuid primary key default gen_random_uuid(),
  code text not null unique,
  creator uuid not null references auth.users (id) on delete cascade,
  opponent uuid references auth.users (id) on delete cascade,
  language text not null,
  seed bigint not null,
  question_count int not null default 10 check (question_count between 5 and 20),
  creator_score int,
  creator_answers jsonb,
  opponent_score int,
  opponent_answers jsonb,
  status text not null default 'open'
    check (status in ('open', 'accepted', 'done', 'declined', 'expired')),
  winner uuid,
  creator_trophies_delta int,
  opponent_trophies_delta int,
  created_at timestamptz not null default now(),
  finished_at timestamptz
);

create index if not exists duel_challenges_creator_idx on public.duel_challenges (creator, created_at desc);
create index if not exists duel_challenges_opponent_idx on public.duel_challenges (opponent, created_at desc);

alter table public.duel_players enable row level security;
alter table public.duel_friendships enable row level security;
alter table public.duel_challenges enable row level security;

-- No policies: only the functions below (and the service role) touch the tables.
revoke all on table public.duel_players from anon, authenticated;
revoke all on table public.duel_friendships from anon, authenticated;
revoke all on table public.duel_challenges from anon, authenticated;

-- ---------- helpers ----------

create or replace function public.duel_random_code(p_length int)
returns text
language plpgsql
volatile
set search_path to 'public'
as $$
declare
  -- No 0/O or 1/I/L, so a code read aloud is not mistaken.
  alphabet constant text := 'ABCDEFGHJKMNPQRSTUVWXYZ23456789';
  result text := '';
begin
  for i in 1..p_length loop
    result := result || substr(alphabet, 1 + floor(random() * length(alphabet))::int, 1);
  end loop;
  return result;
end;
$$;

-- The public card of a member, as the app shows it.
create or replace function public.duel_card(p_user uuid)
returns jsonb
language sql
stable
security definer
set search_path to 'public'
as $$
  select jsonb_build_object(
    'user_id', p.user_id,
    'handle', p.handle,
    'display_name', p.display_name,
    'avatar', p.avatar,
    'trophies', p.trophies,
    'wins', p.wins,
    'losses', p.losses,
    'draws', p.draws,
    'games', p.games,
    'win_streak', p.win_streak,
    'last_seen', p.last_seen
  )
  from public.duel_players p
  where p.user_id = p_user;
$$;

revoke all on function public.duel_card(uuid) from public, anon, authenticated;

create or replace function public.duel_are_friends(p_a uuid, p_b uuid)
returns boolean
language sql
stable
security definer
set search_path to 'public'
as $$
  select exists (
    select 1 from public.duel_friendships f
    where f.status = 'accepted'
      and ((f.requester = p_a and f.addressee = p_b) or (f.requester = p_b and f.addressee = p_a))
  );
$$;

revoke all on function public.duel_are_friends(uuid, uuid) from public, anon, authenticated;

-- ---------- my card ----------

-- Creates the member's card on first call, refreshes the name, language,
-- avatar and the trophies won against bots on the device (never lowered by the
-- device: the server keeps the higher figure), and returns the card with the
-- friend code.
create or replace function public.duel_me(
  p_display_name text default null,
  p_language text default null,
  p_avatar int default null,
  p_trophies int default null
)
returns jsonb
language plpgsql
volatile
security definer
set search_path to 'public'
as $$
declare
  me uuid := auth.uid();
  base text;
  candidate text;
  tries int := 0;
begin
  if me is null then
    raise exception 'not_authenticated';
  end if;

  if not exists (select 1 from public.duel_players where user_id = me) then
    base := lower(regexp_replace(coalesce(nullif(trim(p_display_name), ''), 'reader'), '[^a-zA-Z0-9]', '', 'g'));
    if length(base) < 3 then base := 'reader'; end if;
    base := left(base, 14);
    loop
      candidate := base || (100 + floor(random() * 900))::int;
      exit when not exists (select 1 from public.duel_players where handle = candidate);
      tries := tries + 1;
      if tries > 20 then
        candidate := 'reader' || floor(random() * 100000000)::bigint;
        exit;
      end if;
    end loop;
    insert into public.duel_players (user_id, handle, display_name, friend_code, language)
    values (me, candidate, coalesce(left(trim(p_display_name), 40), ''),
            public.duel_random_code(8), coalesce(p_language, 'en'))
    on conflict (user_id) do nothing;
  end if;

  update public.duel_players p set
    display_name = coalesce(left(trim(p_display_name), 40), p.display_name),
    language = coalesce(p_language, p.language),
    avatar = coalesce(p_avatar, p.avatar),
    trophies = greatest(p.trophies, least(coalesce(p_trophies, 0), 100000)),
    best_trophies = greatest(p.best_trophies, p.trophies, least(coalesce(p_trophies, 0), 100000)),
    last_seen = now()
  where p.user_id = me;

  return public.duel_card(me)
    || jsonb_build_object('friend_code', (select friend_code from public.duel_players where user_id = me));
end;
$$;

create or replace function public.duel_set_handle(p_handle text)
returns jsonb
language plpgsql
volatile
security definer
set search_path to 'public'
as $$
declare
  me uuid := auth.uid();
  wanted text := lower(trim(p_handle));
begin
  if me is null then raise exception 'not_authenticated'; end if;
  if wanted !~ '^[a-z0-9_.]{3,20}$' then raise exception 'invalid_handle'; end if;
  if exists (select 1 from public.duel_players where handle = wanted and user_id <> me) then
    raise exception 'handle_taken';
  end if;
  update public.duel_players set handle = wanted where user_id = me;
  return public.duel_card(me);
end;
$$;

-- ---------- friends ----------

-- Adding by friend code (a link or a QR code that was shared on purpose):
-- the friendship is accepted at once, both ways.
create or replace function public.duel_add_friend_by_code(p_code text)
returns jsonb
language plpgsql
volatile
security definer
set search_path to 'public'
as $$
declare
  me uuid := auth.uid();
  other uuid;
begin
  if me is null then raise exception 'not_authenticated'; end if;
  select user_id into other from public.duel_players where friend_code = upper(trim(p_code));
  if other is null then raise exception 'unknown_code'; end if;
  if other = me then raise exception 'self'; end if;
  delete from public.duel_friendships
    where (requester = other and addressee = me) or (requester = me and addressee = other);
  insert into public.duel_friendships (requester, addressee, status) values (me, other, 'accepted');
  return public.duel_card(other);
end;
$$;

-- Adding by handle sends a request the other member accepts or declines.
create or replace function public.duel_request_friend(p_handle text)
returns jsonb
language plpgsql
volatile
security definer
set search_path to 'public'
as $$
declare
  me uuid := auth.uid();
  other uuid;
begin
  if me is null then raise exception 'not_authenticated'; end if;
  select user_id into other from public.duel_players where handle = lower(trim(p_handle));
  if other is null then raise exception 'unknown_handle'; end if;
  if other = me then raise exception 'self'; end if;
  -- They had already asked: this accepts.
  if exists (select 1 from public.duel_friendships where requester = other and addressee = me) then
    update public.duel_friendships set status = 'accepted' where requester = other and addressee = me;
  else
    insert into public.duel_friendships (requester, addressee) values (me, other)
    on conflict do nothing;
  end if;
  return public.duel_card(other);
end;
$$;

create or replace function public.duel_respond_friend(p_user uuid, p_accept boolean)
returns void
language plpgsql
volatile
security definer
set search_path to 'public'
as $$
declare
  me uuid := auth.uid();
begin
  if me is null then raise exception 'not_authenticated'; end if;
  if p_accept then
    update public.duel_friendships set status = 'accepted'
      where requester = p_user and addressee = me and status = 'pending';
  else
    delete from public.duel_friendships where requester = p_user and addressee = me and status = 'pending';
  end if;
end;
$$;

create or replace function public.duel_remove_friend(p_user uuid)
returns void
language plpgsql
volatile
security definer
set search_path to 'public'
as $$
declare
  me uuid := auth.uid();
begin
  if me is null then raise exception 'not_authenticated'; end if;
  delete from public.duel_friendships
    where (requester = me and addressee = p_user) or (requester = p_user and addressee = me);
end;
$$;

-- Friends (with the head-to-head record), requests received, requests sent.
create or replace function public.duel_friends()
returns jsonb
language sql
stable
security definer
set search_path to 'public'
as $$
  with me as (select auth.uid() as id),
  friends as (
    select case when f.requester = me.id then f.addressee else f.requester end as other
    from public.duel_friendships f, me
    where f.status = 'accepted' and (f.requester = me.id or f.addressee = me.id)
  )
  select jsonb_build_object(
    'friends', coalesce((
      select jsonb_agg(public.duel_card(fr.other) || jsonb_build_object(
        'my_wins', (select count(*) from public.duel_challenges c, me
                    where c.status = 'done' and c.winner = me.id
                      and ((c.creator = me.id and c.opponent = fr.other) or (c.creator = fr.other and c.opponent = me.id))),
        'their_wins', (select count(*) from public.duel_challenges c, me
                       where c.status = 'done' and c.winner = fr.other
                         and ((c.creator = me.id and c.opponent = fr.other) or (c.creator = fr.other and c.opponent = me.id)))
      ) order by (public.duel_card(fr.other) ->> 'trophies')::int desc)
      from friends fr
      where exists (select 1 from public.duel_players p where p.user_id = fr.other)
    ), '[]'::jsonb),
    'received', coalesce((
      select jsonb_agg(public.duel_card(f.requester))
      from public.duel_friendships f, me
      where f.addressee = me.id and f.status = 'pending'
    ), '[]'::jsonb),
    'sent', coalesce((
      select jsonb_agg(public.duel_card(f.addressee))
      from public.duel_friendships f, me
      where f.requester = me.id and f.status = 'pending'
    ), '[]'::jsonb)
  )
  from me
  where me.id is not null;
$$;

-- ---------- duels ----------

create or replace function public.duel_challenge_json(c public.duel_challenges, p_viewer uuid)
returns jsonb
language sql
stable
security definer
set search_path to 'public'
as $$
  select jsonb_build_object(
    'id', c.id,
    'code', c.code,
    'language', c.language,
    'seed', c.seed,
    'question_count', c.question_count,
    'status', c.status,
    'i_am_creator', c.creator = p_viewer,
    'creator', public.duel_card(c.creator),
    'opponent', case when c.opponent is null then null else public.duel_card(c.opponent) end,
    -- A score is only shown to the other player once they have played too.
    'creator_score', case when c.creator = p_viewer or c.opponent_score is not null then c.creator_score end,
    'opponent_score', case when c.opponent = p_viewer or c.creator_score is not null and c.status = 'done' then c.opponent_score end,
    'creator_played', c.creator_score is not null,
    'opponent_played', c.opponent_score is not null,
    'winner', c.winner,
    'my_trophies_delta', case when c.creator = p_viewer then c.creator_trophies_delta else c.opponent_trophies_delta end,
    'created_at', c.created_at,
    'finished_at', c.finished_at
  );
$$;

revoke all on function public.duel_challenge_json(public.duel_challenges, uuid) from public, anon, authenticated;

-- A new duel. With p_opponent (a friend), it shows in their list; without, it
-- waits for whoever opens its link.
create or replace function public.duel_create(p_language text, p_seed bigint, p_opponent uuid default null, p_count int default 10)
returns jsonb
language plpgsql
volatile
security definer
set search_path to 'public'
as $$
declare
  me uuid := auth.uid();
  new_code text;
  d public.duel_challenges;
begin
  if me is null then raise exception 'not_authenticated'; end if;
  if p_opponent is not null and not public.duel_are_friends(me, p_opponent) then
    raise exception 'not_friends';
  end if;
  -- No more than 30 duels a day each, against spam.
  if (select count(*) from public.duel_challenges where creator = me and created_at > now() - interval '1 day') >= 30 then
    raise exception 'too_many';
  end if;
  loop
    new_code := public.duel_random_code(6);
    exit when not exists (select 1 from public.duel_challenges where code = new_code);
  end loop;
  insert into public.duel_challenges (code, creator, opponent, language, seed, question_count, status)
  values (new_code, me, p_opponent, p_language, p_seed, greatest(5, least(coalesce(p_count, 10), 20)),
          case when p_opponent is null then 'open' else 'accepted' end)
  returning * into d;
  return public.duel_challenge_json(d, me);
end;
$$;

-- Opens a duel by its code (from a link or a QR code). The first member other
-- than its creator to open it becomes the opponent.
create or replace function public.duel_join(p_code text)
returns jsonb
language plpgsql
volatile
security definer
set search_path to 'public'
as $$
declare
  me uuid := auth.uid();
  d public.duel_challenges;
begin
  if me is null then raise exception 'not_authenticated'; end if;
  select * into d from public.duel_challenges where code = upper(trim(p_code)) for update;
  if d.id is null then raise exception 'unknown_code'; end if;
  if d.creator <> me and d.opponent is null and d.status = 'open' then
    update public.duel_challenges set opponent = me, status = 'accepted' where id = d.id
    returning * into d;
    -- Playing together makes friends.
    if not public.duel_are_friends(me, d.creator) then
      delete from public.duel_friendships
        where (requester = me and addressee = d.creator) or (requester = d.creator and addressee = me);
      insert into public.duel_friendships (requester, addressee, status) values (d.creator, me, 'accepted');
    end if;
  elsif d.creator <> me and d.opponent is distinct from me then
    raise exception 'taken';
  end if;
  return public.duel_challenge_json(d, me);
end;
$$;

create or replace function public.duel_decline(p_id uuid)
returns void
language plpgsql
volatile
security definer
set search_path to 'public'
as $$
declare
  me uuid := auth.uid();
begin
  if me is null then raise exception 'not_authenticated'; end if;
  update public.duel_challenges set status = 'declined', finished_at = now()
    where id = p_id and opponent = me and opponent_score is null and status in ('open', 'accepted');
end;
$$;

-- Sends a player's score. When both are in, the duel is settled: +30 trophies
-- to the winner, -15 to the loser (never below zero), +10 each for a draw.
create or replace function public.duel_submit(p_id uuid, p_score int, p_answers jsonb default null)
returns jsonb
language plpgsql
volatile
security definer
set search_path to 'public'
as $$
declare
  me uuid := auth.uid();
  d public.duel_challenges;
  score int := greatest(0, least(coalesce(p_score, 0), 400));
  win_delta constant int := 30;
  loss_delta constant int := 15;
  draw_delta constant int := 10;
begin
  if me is null then raise exception 'not_authenticated'; end if;
  select * into d from public.duel_challenges where id = p_id for update;
  if d.id is null then raise exception 'unknown_duel'; end if;

  if d.creator = me and d.creator_score is null then
    update public.duel_challenges set creator_score = score, creator_answers = p_answers where id = d.id
    returning * into d;
  elsif d.opponent = me and d.opponent_score is null then
    update public.duel_challenges set opponent_score = score, opponent_answers = p_answers where id = d.id
    returning * into d;
  elsif d.creator <> me and d.opponent is distinct from me then
    raise exception 'not_a_player';
  end if;

  if d.status <> 'done' and d.creator_score is not null and d.opponent_score is not null then
    if d.creator_score > d.opponent_score then
      d.winner := d.creator;
      d.creator_trophies_delta := win_delta;
      d.opponent_trophies_delta := -loss_delta;
    elsif d.opponent_score > d.creator_score then
      d.winner := d.opponent;
      d.creator_trophies_delta := -loss_delta;
      d.opponent_trophies_delta := win_delta;
    else
      d.winner := null;
      d.creator_trophies_delta := draw_delta;
      d.opponent_trophies_delta := draw_delta;
    end if;

    update public.duel_challenges set
      status = 'done', finished_at = now(), winner = d.winner,
      creator_trophies_delta = d.creator_trophies_delta,
      opponent_trophies_delta = d.opponent_trophies_delta
    where id = d.id
    returning * into d;

    update public.duel_players p set
      trophies = greatest(0, p.trophies + case when p.user_id = d.creator then d.creator_trophies_delta else d.opponent_trophies_delta end),
      best_trophies = greatest(p.best_trophies, p.trophies + case when p.user_id = d.creator then d.creator_trophies_delta else d.opponent_trophies_delta end),
      games = p.games + 1,
      wins = p.wins + case when d.winner = p.user_id then 1 else 0 end,
      losses = p.losses + case when d.winner is not null and d.winner <> p.user_id then 1 else 0 end,
      draws = p.draws + case when d.winner is null then 1 else 0 end,
      win_streak = case when d.winner = p.user_id then p.win_streak + 1 else 0 end,
      best_win_streak = greatest(p.best_win_streak, case when d.winner = p.user_id then p.win_streak + 1 else 0 end),
      last_seen = now()
    where p.user_id in (d.creator, d.opponent);
  end if;

  return public.duel_challenge_json(d, me);
end;
$$;

create or replace function public.duel_get(p_id uuid)
returns jsonb
language sql
stable
security definer
set search_path to 'public'
as $$
  select public.duel_challenge_json(c, auth.uid())
  from public.duel_challenges c
  where c.id = p_id and auth.uid() in (c.creator, c.opponent);
$$;

-- The member's duels: to play, waiting for the other, and the last finished.
-- Duels left unanswered for 7 days expire.
create or replace function public.duel_list()
returns jsonb
language plpgsql
volatile
security definer
set search_path to 'public'
as $$
declare
  me uuid := auth.uid();
begin
  if me is null then raise exception 'not_authenticated'; end if;
  update public.duel_challenges set status = 'expired', finished_at = now()
    where status in ('open', 'accepted') and created_at < now() - interval '7 days'
      and (creator = me or opponent = me);
  update public.duel_players set last_seen = now() where user_id = me;
  return coalesce((
    select jsonb_agg(public.duel_challenge_json(c, me) order by c.created_at desc)
    from (
      select * from public.duel_challenges
      where creator = me or opponent = me
      order by created_at desc
      limit 40
    ) c
  ), '[]'::jsonb);
end;
$$;

-- ---------- access ----------

revoke all on function public.duel_random_code(int) from public, anon, authenticated;

do $$
declare
  fn text;
begin
  foreach fn in array array[
    'duel_me(text, text, int, int)', 'duel_set_handle(text)',
    'duel_add_friend_by_code(text)', 'duel_request_friend(text)', 'duel_respond_friend(uuid, boolean)',
    'duel_remove_friend(uuid)', 'duel_friends()',
    'duel_create(text, bigint, uuid, int)', 'duel_join(text)', 'duel_decline(uuid)',
    'duel_submit(uuid, int, jsonb)', 'duel_get(uuid)', 'duel_list()'
  ] loop
    execute format('revoke all on function public.%s from public, anon', fn);
    execute format('grant execute on function public.%s to authenticated', fn);
  end loop;
end;
$$;
