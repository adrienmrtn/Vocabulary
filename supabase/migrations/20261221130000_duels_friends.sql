-- Duels and friends, ported from the Sophia app (same rules, same functions, same
-- names) and adapted to Bovary:
--   * Bovary's `profiles` table is keyed by user_id and holds no handle: handles live
--     in `friend_handles` (one row per member, created on first use, anonymous
--     accounts included). Everything else references auth.users.
--   * The question pool is per language: each row is written in the language the
--     member learns (`lang`), and a match only draws from that language. Friend duels
--     need both players on the same language (duel_can_challenge).
--   * The question text is split in `prompt` (a template key the app words in the
--     member's language, e.g. 'word_meaning') and `question` (the word, the speech, the
--     quote…), with `detail` for true/false statements.
--   * The friends leaderboard ranks Bovary's weekly points, which the app reports with
--     friend_report_stats (Bovary counts them on the device).
-- Only new objects: nothing existing is altered.

-- The functions call one another; they are created in any order.
SET check_function_bodies = off;

-- MARK: - Handles and friends

CREATE TABLE IF NOT EXISTS public.friend_handles (
  user_id uuid PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
  handle text NOT NULL UNIQUE CHECK (handle ~ '^[a-z][a-z0-9]{2,19}$'),
  avatar_id text,
  -- Reported by the app (friend_report_stats): this week's points and the week they
  -- belong to, the words read and the streak.
  week_key text,
  week_points int NOT NULL DEFAULT 0,
  words_read int NOT NULL DEFAULT 0,
  streak int NOT NULL DEFAULT 0,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.friendships (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  friend_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  created_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT friendships_not_self CHECK (user_id <> friend_id),
  CONSTRAINT friendships_ordered_pair CHECK (user_id < friend_id),
  CONSTRAINT friendships_unique_pair UNIQUE (user_id, friend_id)
);
CREATE INDEX IF NOT EXISTS friendships_user_id_idx ON public.friendships (user_id);
CREATE INDEX IF NOT EXISTS friendships_friend_id_idx ON public.friendships (friend_id);

CREATE TABLE IF NOT EXISTS public.friend_requests (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  sender_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  receiver_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  status text NOT NULL DEFAULT 'pending',
  created_at timestamptz NOT NULL DEFAULT now(),
  responded_at timestamptz,
  CONSTRAINT friend_requests_not_self CHECK (sender_id <> receiver_id),
  CONSTRAINT friend_requests_status_check CHECK (status IN ('pending','accepted','declined')),
  CONSTRAINT friend_requests_unique_direction UNIQUE (sender_id, receiver_id)
);
CREATE INDEX IF NOT EXISTS friend_requests_receiver_idx ON public.friend_requests (receiver_id, status);
CREATE INDEX IF NOT EXISTS friend_requests_sender_idx ON public.friend_requests (sender_id, status);

CREATE TABLE IF NOT EXISTS public.banned_handle_terms (
  term text PRIMARY KEY CHECK (term ~ '^[a-z]+$'),
  kind text NOT NULL CHECK (kind IN ('contains', 'exact'))
);

-- MARK: - Duels

CREATE TABLE IF NOT EXISTS public.duel_leagues (
  position int PRIMARY KEY CHECK (position >= 1),
  slug text NOT NULL UNIQUE,
  name text NOT NULL,
  min_trophies int NOT NULL UNIQUE CHECK (min_trophies >= 0),
  -- Bovary draws its leagues (a kit object on the league colour): no pictures needed.
  background_url text,
  thumb_url text,
  accent_hex text NOT NULL DEFAULT '#3259AE',
  names jsonb NOT NULL DEFAULT '{}'::jsonb
);

CREATE TABLE IF NOT EXISTS public.duel_questions (
  id text PRIMARY KEY,
  lang text NOT NULL,
  level int NOT NULL CHECK (level BETWEEN 1 AND 8),
  kind text NOT NULL CHECK (kind IN ('mcq', 'true_false', 'portrait', 'slider')),
  subject text NOT NULL,
  prompt text NOT NULL,
  question text NOT NULL,
  detail text,
  options jsonb,
  correct_index int,
  image_url text,
  image_credit text,
  slider_min numeric,
  slider_max numeric,
  slider_step numeric,
  correct_value numeric,
  unit text,
  explanation text,
  active boolean NOT NULL DEFAULT true,
  created_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT duel_questions_choice_shape CHECK (
    kind = 'slider'
    OR (
      jsonb_typeof(options) = 'array'
      AND jsonb_array_length(options) BETWEEN 2 AND 4
      AND correct_index >= 0
      AND correct_index < jsonb_array_length(options)
    )
  ),
  CONSTRAINT duel_questions_slider_shape CHECK (
    kind <> 'slider'
    OR (
      slider_min < slider_max
      AND slider_step > 0
      AND correct_value BETWEEN slider_min AND slider_max
    )
  ),
  CONSTRAINT duel_questions_portrait_image CHECK (kind <> 'portrait' OR image_url IS NOT NULL)
);
CREATE INDEX IF NOT EXISTS duel_questions_pick_idx
  ON public.duel_questions (lang, kind, level) WHERE active;
CREATE INDEX IF NOT EXISTS duel_questions_subject_idx
  ON public.duel_questions (lang, subject) WHERE active;

CREATE TABLE IF NOT EXISTS public.duel_bots (
  id int GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  handle text NOT NULL UNIQUE,
  country_code text NOT NULL CHECK (country_code ~ '^[A-Z]{2}$'),
  avatar_id text,
  active boolean NOT NULL DEFAULT true
);

CREATE TABLE IF NOT EXISTS public.duel_profiles (
  user_id uuid PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
  trophies int NOT NULL DEFAULT 0 CHECK (trophies >= 0),
  best_trophies int NOT NULL DEFAULT 0,
  games int NOT NULL DEFAULT 0,
  wins int NOT NULL DEFAULT 0,
  losses int NOT NULL DEFAULT 0,
  win_streak int NOT NULL DEFAULT 0,
  best_win_streak int NOT NULL DEFAULT 0,
  loss_streak int NOT NULL DEFAULT 0,
  -- Hidden level (1 to 8) that picks the questions' difficulty, and the player's smoothed
  -- accuracy on choice questions, which sets the opponent's strength.
  level numeric(4, 2) NOT NULL DEFAULT 2.5,
  accuracy numeric(4, 3) NOT NULL DEFAULT 0.62,
  recent_question_ids text[] NOT NULL DEFAULT '{}',
  recent_bot_ids int[] NOT NULL DEFAULT '{}',
  lang text NOT NULL DEFAULT 'en',
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.duel_matches (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  bot_id int REFERENCES public.duel_bots(id) ON DELETE SET NULL,
  opponent jsonb NOT NULL,
  question_ids text[] NOT NULL,
  tiebreak_id text NOT NULL,
  bot_script jsonb NOT NULL,
  status text NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'won', 'lost', 'abandoned')),
  player_score int,
  opponent_score int,
  tiebreak boolean NOT NULL DEFAULT false,
  answers jsonb,
  trophies_before int,
  trophies_delta int,
  trophies_after int,
  rounds jsonb,
  forfeit_at int CHECK (forfeit_at IS NULL OR forfeit_at BETWEEN 1 AND 19),
  started_at timestamptz NOT NULL DEFAULT now(),
  finished_at timestamptz
);
CREATE INDEX IF NOT EXISTS duel_matches_user_started_idx ON public.duel_matches (user_id, started_at DESC);
CREATE INDEX IF NOT EXISTS duel_matches_active_idx ON public.duel_matches (user_id) WHERE status = 'active';

CREATE TABLE IF NOT EXISTS public.duel_presence (
  user_id uuid PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
  last_seen_at timestamptz NOT NULL DEFAULT now(),
  lang text NOT NULL DEFAULT 'en',
  -- In a match: an invitation received is turned down at once ("busy").
  busy boolean NOT NULL DEFAULT false,
  last_active_at timestamptz
);

CREATE TABLE IF NOT EXISTS public.duel_invites (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  inviter_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  invitee_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  status text NOT NULL DEFAULT 'pending'
    CHECK (status IN ('pending', 'accepted', 'declined', 'busy', 'cancelled', 'expired')),
  match_id uuid,
  created_at timestamptz NOT NULL DEFAULT now(),
  expires_at timestamptz NOT NULL,
  CONSTRAINT duel_invites_not_self CHECK (inviter_id <> invitee_id)
);
CREATE INDEX IF NOT EXISTS duel_invites_invitee_pending_idx ON public.duel_invites (invitee_id) WHERE status = 'pending';
CREATE INDEX IF NOT EXISTS duel_invites_inviter_idx ON public.duel_invites (inviter_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.duel_friend_matches (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  -- player_a sent the invitation, player_b accepted it.
  player_a uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  player_b uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  question_ids text[] NOT NULL,
  tiebreak_id text NOT NULL,
  status text NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'finished')),
  -- The question being played (0 to 19, 20 for the tiebreak) and when it starts: in the
  -- future while the previous reveal (or the countdown) lasts.
  current_index int NOT NULL DEFAULT 0,
  question_started_at timestamptz NOT NULL,
  -- One slot per question: null until the player answers, then
  -- {"c": chosen index or null, "v": slider value or null, "t": time in ms}.
  answers_a jsonb NOT NULL,
  answers_b jsonb NOT NULL,
  score_a int NOT NULL DEFAULT 0,
  score_b int NOT NULL DEFAULT 0,
  points_a jsonb NOT NULL DEFAULT '[]'::jsonb,
  points_b jsonb NOT NULL DEFAULT '[]'::jsonb,
  tiebreak boolean NOT NULL DEFAULT false,
  left_a boolean NOT NULL DEFAULT false,
  left_b boolean NOT NULL DEFAULT false,
  winner uuid,
  round_options jsonb,
  picks jsonb NOT NULL DEFAULT '{}'::jsonb,
  created_at timestamptz NOT NULL DEFAULT now(),
  finished_at timestamptz
);
CREATE INDEX IF NOT EXISTS duel_friend_matches_a_idx ON public.duel_friend_matches (player_a, created_at DESC);
CREATE INDEX IF NOT EXISTS duel_friend_matches_b_idx ON public.duel_friend_matches (player_b, created_at DESC);

-- Every table is reached through the functions below only.
ALTER TABLE public.friend_handles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.friendships ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.friend_requests ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.banned_handle_terms ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.duel_leagues ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.duel_questions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.duel_bots ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.duel_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.duel_matches ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.duel_presence ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.duel_invites ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.duel_friend_matches ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS duel_leagues_read ON public.duel_leagues;
CREATE POLICY duel_leagues_read ON public.duel_leagues FOR SELECT TO anon, authenticated USING (true);
DROP POLICY IF EXISTS friendships_select_own ON public.friendships;
CREATE POLICY friendships_select_own ON public.friendships FOR SELECT TO authenticated
  USING (auth.uid() = user_id OR auth.uid() = friend_id);
DROP POLICY IF EXISTS friend_requests_select_own ON public.friend_requests;
CREATE POLICY friend_requests_select_own ON public.friend_requests FOR SELECT TO authenticated
  USING (auth.uid() = sender_id OR auth.uid() = receiver_id);

REVOKE ALL ON TABLE public.friend_handles, public.banned_handle_terms, public.duel_questions,
  public.duel_bots, public.duel_profiles, public.duel_matches, public.duel_presence,
  public.duel_invites, public.duel_friend_matches FROM anon, authenticated;
REVOKE INSERT, UPDATE, DELETE ON TABLE public.friendships, public.friend_requests, public.duel_leagues FROM anon, authenticated;
REVOKE ALL ON TABLE public.friendships, public.friend_requests FROM anon;
GRANT SELECT ON TABLE public.duel_leagues TO anon, authenticated;

-- MARK: - Functions written for Bovary

-- The languages Bovary teaches; anything else falls back to English.
CREATE OR REPLACE FUNCTION public.duel_supported_lang(p_lang text)
RETURNS text
LANGUAGE sql
IMMUTABLE
SET search_path TO 'public'
AS $$
  SELECT CASE WHEN p_lang = ANY (ARRAY['en', 'fr', 'es', 'de', 'pt-BR', 'pt-PT', 'it', 'tr', 'pl', 'ro', 'nl', 'el', 'sv', 'hu', 'cs', 'da', 'nb', 'ru', 'hr', 'sl', 'sk', 'ar', 'he', 'fi', 'ja'])
    THEN p_lang ELSE 'en' END;
$$;

-- A friend can be challenged once the app has signalled them, and only on the language
-- the challenger plays in (the questions are written in that language).
CREATE OR REPLACE FUNCTION public.duel_can_challenge(p_uid uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SET search_path TO 'public'
AS $$
  SELECT EXISTS (
    SELECT 1 FROM public.duel_presence pr
    WHERE pr.user_id = p_uid
      AND pr.lang = coalesce((SELECT dp.lang FROM public.duel_profiles dp WHERE dp.user_id = auth.uid()), pr.lang)
  );
$$;

-- The caller's handle, created the first time (anonymous accounts included): a random
-- one, or one made from the name given.
CREATE OR REPLACE FUNCTION public.friend_ensure_handle(p_uid uuid, p_preferred text DEFAULT NULL)
RETURNS text
LANGUAGE plpgsql
VOLATILE
SET search_path TO 'public'
AS $$
DECLARE
  found_handle text;
BEGIN
  SELECT h.handle INTO found_handle FROM public.friend_handles h WHERE h.user_id = p_uid;
  IF found_handle IS NOT NULL THEN
    RETURN found_handle;
  END IF;
  -- Two calls at once: the unique index settles it, and the loser reads the winner's row.
  BEGIN
    INSERT INTO public.friend_handles (user_id, handle)
    VALUES (p_uid, public.allocate_unique_handle(p_preferred))
    ON CONFLICT (user_id) DO NOTHING;
  EXCEPTION WHEN unique_violation THEN
    INSERT INTO public.friend_handles (user_id, handle)
    VALUES (p_uid, public.allocate_unique_handle(NULL))
    ON CONFLICT (user_id) DO NOTHING;
  END;
  SELECT h.handle INTO found_handle FROM public.friend_handles h WHERE h.user_id = p_uid;
  RETURN found_handle;
END;
$$;

CREATE OR REPLACE FUNCTION public.friend_my_handle(p_preferred text DEFAULT NULL)
RETURNS text
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
BEGIN
  IF auth.uid() IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;
  RETURN public.friend_ensure_handle(auth.uid(), p_preferred);
END;
$$;

CREATE OR REPLACE FUNCTION public.update_my_handle(new_handle text)
RETURNS text
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  cleaned text;
  uid uuid := auth.uid();
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;

  cleaned := lower(btrim(coalesce(new_handle, '')));
  cleaned := regexp_replace(cleaned, '^@+', '');
  cleaned := regexp_replace(cleaned, '[^a-z0-9]', '', 'g');

  IF cleaned !~ '^[a-z][a-z0-9]{2,19}$' THEN
    RAISE EXCEPTION 'invalid_handle';
  END IF;
  IF NOT public.handle_is_allowed(cleaned) THEN
    RAISE EXCEPTION 'handle_not_allowed';
  END IF;
  IF EXISTS (SELECT 1 FROM public.friend_handles p WHERE p.handle = cleaned AND p.user_id <> uid)
     OR EXISTS (SELECT 1 FROM public.duel_bots b WHERE b.handle = cleaned) THEN
    RAISE EXCEPTION 'handle_taken';
  END IF;

  INSERT INTO public.friend_handles (user_id, handle) VALUES (uid, cleaned)
  ON CONFLICT (user_id) DO UPDATE SET handle = EXCLUDED.handle, updated_at = now();
  RETURN cleaned;
END;
$$;

-- What the app knows on the device and friends see: avatar, this week's points, words
-- read, streak. Sent with the duel home, at most once a minute.
CREATE OR REPLACE FUNCTION public.friend_report_stats(
  p_week_key text, p_week_points int, p_words_read int, p_streak int, p_avatar_id text DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;
  PERFORM public.friend_ensure_handle(uid, NULL);
  UPDATE public.friend_handles SET
    week_key = left(p_week_key, 16),
    week_points = greatest(0, least(coalesce(p_week_points, 0), 1000000)),
    words_read = greatest(0, least(coalesce(p_words_read, 0), 1000000)),
    streak = greatest(0, least(coalesce(p_streak, 0), 100000)),
    avatar_id = left(p_avatar_id, 64),
    updated_at = now()
  WHERE user_id = uid;
END;
$$;

-- The friends leaderboard: this week's points (or every word read), the caller included.
CREATE OR REPLACE FUNCTION public.friends_leaderboard(period text DEFAULT 'week', p_week_key text DEFAULT NULL)
RETURNS TABLE (user_id uuid, handle text, xp bigint, is_me boolean)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  use_week boolean := lower(coalesce(period, 'week')) IN ('week', 'weekly');
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;

  RETURN QUERY
  WITH cohort AS (
    SELECT uid AS id
    UNION
    SELECT CASE WHEN f.user_id = uid THEN f.friend_id ELSE f.user_id END
    FROM public.friendships f
    WHERE f.user_id = uid OR f.friend_id = uid
  )
  SELECT
    c.id,
    p.handle,
    (CASE
      WHEN use_week THEN CASE WHEN p_week_key IS NULL OR p.week_key = p_week_key THEN p.week_points ELSE 0 END
      ELSE p.words_read
    END)::bigint AS xp,
    c.id = uid
  FROM cohort c
  JOIN public.friend_handles p ON p.user_id = c.id
  ORDER BY 3 DESC, p.handle ASC;
END;
$$;

CREATE OR REPLACE FUNCTION public.friend_profile(target uuid)
RETURNS jsonb
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  h public.friend_handles;
  dp public.duel_profiles;
  played int;
  won int;
  lost int;
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;
  IF target <> uid AND NOT public.are_friends(uid, target) THEN
    RAISE EXCEPTION 'not_friends';
  END IF;

  SELECT * INTO h FROM public.friend_handles x WHERE x.user_id = target;
  IF h.handle IS NULL THEN
    RAISE EXCEPTION 'user_not_found';
  END IF;
  SELECT * INTO dp FROM public.duel_profiles x WHERE x.user_id = target;

  SELECT count(*), count(*) FILTER (WHERE fm.winner = uid), count(*) FILTER (WHERE fm.winner = target)
    INTO played, won, lost
    FROM public.duel_friend_matches fm
    WHERE fm.status = 'finished'
      AND ((fm.player_a = uid AND fm.player_b = target) OR (fm.player_a = target AND fm.player_b = uid));

  RETURN jsonb_build_object(
    'user_id', target,
    'handle', h.handle,
    'avatar_id', h.avatar_id,
    'week_points', h.week_points,
    'week_key', h.week_key,
    'words_read', h.words_read,
    'streak', h.streak,
    'trophies', coalesce(dp.trophies, 0),
    'best_trophies', coalesce(dp.best_trophies, 0),
    'league_position', public.duel_league_position(coalesce(dp.trophies, 0)),
    'duel_games', coalesce(dp.games, 0),
    'duel_wins', coalesce(dp.wins, 0),
    'lang', dp.lang,
    'online', target <> uid AND public.duel_is_online(target),
    -- Seconds since they were last in the app; null if never seen.
    'last_seen_seconds', (
      SELECT greatest(0, extract(epoch FROM (now() - greatest(pr.last_seen_at, coalesce(pr.last_active_at, pr.last_seen_at)))))::int
      FROM public.duel_presence pr WHERE pr.user_id = target
    ),
    'can_challenge', target <> uid AND public.duel_can_challenge(target),
    'friendly_played', played,
    'friendly_won', won,
    'friendly_lost', lost
  );
END;
$$;

-- The friends with their presence, for the list in the Duels tab.
CREATE OR REPLACE FUNCTION public.duel_friends_presence()
RETURNS jsonb
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;
  RETURN coalesce((
    SELECT jsonb_agg(jsonb_build_object(
      'user_id', f.fid,
      'online', public.duel_is_online(f.fid),
      'can_challenge', public.duel_can_challenge(f.fid)
    ))
    FROM (
      SELECT CASE WHEN x.user_id = uid THEN x.friend_id ELSE x.user_id END AS fid
      FROM public.friendships x WHERE x.user_id = uid OR x.friend_id = uid
    ) f
  ), '[]'::jsonb);
END;
$$;

-- One question for the app: the prompt key and the text in the pool's language.
CREATE OR REPLACE FUNCTION public.duel_question_json(q public.duel_questions)
RETURNS jsonb
LANGUAGE sql
STABLE
SET search_path TO 'public'
AS $$
  SELECT jsonb_build_object(
    'id', q.id,
    'kind', q.kind,
    'subject', q.subject,
    'prompt', q.prompt,
    'question', q.question,
    'detail', q.detail,
    'options', q.options,
    'correct_index', q.correct_index,
    'image_url', q.image_url,
    'image_credit', q.image_credit,
    'slider_min', q.slider_min,
    'slider_max', q.slider_max,
    'slider_step', q.slider_step,
    'correct_value', q.correct_value,
    'unit', q.unit,
    'explanation', q.explanation,
    'time_limit_ms', public.duel_time_limit_ms(q.kind)
  );
$$;

CREATE OR REPLACE FUNCTION public.duel_home()
RETURNS jsonb
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  prof public.duel_profiles;
  leagues jsonb;
  recent jsonb;
  my_handle text;
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;

  PERFORM public.duel_ensure_profile(uid);
  PERFORM public.duel_resolve_stale(uid, interval '12 minutes');
  SELECT * INTO prof FROM public.duel_profiles WHERE user_id = uid;
  my_handle := public.friend_ensure_handle(uid, NULL);

  SELECT coalesce(jsonb_agg(jsonb_build_object(
      'position', l.position,
      'slug', l.slug,
      'name', coalesce(l.names ->> prof.lang, l.name),
      'min_trophies', l.min_trophies,
      'background_url', l.background_url,
      'thumb_url', l.thumb_url,
      'accent_hex', l.accent_hex
    ) ORDER BY l.position), '[]'::jsonb)
    INTO leagues
    FROM public.duel_leagues l;

  SELECT coalesce(jsonb_agg(r.item ORDER BY r.finished_at DESC), '[]'::jsonb)
    INTO recent
    FROM (
      SELECT m.finished_at, jsonb_build_object(
        'match_id', m.id,
        'opponent', m.opponent,
        'won', m.status = 'won',
        'abandoned', m.status = 'abandoned',
        'player_score', coalesce(m.player_score, 0),
        'opponent_score', coalesce(m.opponent_score, 0),
        'trophies_delta', coalesce(m.trophies_delta, 0),
        'finished_at', m.finished_at
      ) AS item
      FROM public.duel_matches m
      WHERE m.user_id = uid AND m.status <> 'active'
      ORDER BY m.finished_at DESC
      LIMIT 10
    ) r;

  RETURN jsonb_build_object(
    'handle', my_handle,
    'profile', public.duel_profile_json(prof),
    'leagues', leagues,
    'recent', recent
  );
END;
$$;

CREATE OR REPLACE FUNCTION public.duel_ping(p_lang text DEFAULT 'en', p_busy boolean DEFAULT false)
RETURNS jsonb
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  inv public.duel_invites;
  wanted text := public.duel_supported_lang(coalesce(p_lang, 'en'));
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;

  -- One write every 8 seconds keeps the green dot.
  INSERT INTO public.duel_presence (user_id, last_seen_at, lang, busy)
  VALUES (uid, now(), wanted, coalesce(p_busy, false))
  ON CONFLICT (user_id) DO UPDATE SET
    last_seen_at = EXCLUDED.last_seen_at,
    lang = EXCLUDED.lang,
    busy = EXCLUDED.busy
  WHERE duel_presence.last_seen_at < now() - interval '8 seconds'
     OR duel_presence.lang IS DISTINCT FROM EXCLUDED.lang
     OR duel_presence.busy IS DISTINCT FROM EXCLUDED.busy;

  PERFORM public.duel_ensure_profile(uid);
  UPDATE public.duel_profiles SET lang = wanted WHERE user_id = uid AND lang IS DISTINCT FROM wanted;

  SELECT * INTO inv
    FROM public.duel_invites i
    WHERE i.invitee_id = uid AND i.status = 'pending' AND i.expires_at > now()
    ORDER BY i.created_at
    LIMIT 1
    FOR UPDATE SKIP LOCKED;
  IF NOT FOUND THEN
    RETURN jsonb_build_object('invite', NULL);
  END IF;

  IF coalesce(p_busy, false) THEN
    UPDATE public.duel_invites SET status = 'busy' WHERE id = inv.id;
    RETURN jsonb_build_object('invite', NULL);
  END IF;

  RETURN jsonb_build_object('invite', jsonb_build_object(
    'invite_id', inv.id,
    'from', public.duel_player_card(inv.inviter_id),
    'expires_in_ms', round(extract(epoch FROM (inv.expires_at - clock_timestamp())) * 1000)::bigint
  ));
END;
$$;

-- MARK: - Functions ported as they are from Sophia
-- (profiles → friend_handles, user_progress avatar → friend_handles.avatar_id,
--  'en' pool → the player's language)

-- random_handle_base
CREATE OR REPLACE FUNCTION public.random_handle_base()
RETURNS text
LANGUAGE plpgsql
VOLATILE
SET search_path TO 'public'
AS $$
DECLARE
  alphabet constant text := 'abcdefghijklmnopqrstuvwxyz0123456789';
  result text := '';
  i int;
BEGIN
  result := substr(alphabet, 1 + floor(random() * 26)::int, 1);
  FOR i IN 1..7 LOOP
    result := result || substr(alphabet, 1 + floor(random() * 36)::int, 1);
  END LOOP;
  RETURN result;
END;
$$;

-- add_friend_by_handle
CREATE OR REPLACE FUNCTION public.add_friend_by_handle(target_handle text)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  cleaned text;
  friend uuid;
  a uuid;
  b uuid;
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;

  cleaned := lower(btrim(coalesce(target_handle, '')));
  cleaned := regexp_replace(cleaned, '^@+', '');
  cleaned := regexp_replace(cleaned, '[^a-z0-9]', '', 'g');

  IF cleaned = '' THEN
    RAISE EXCEPTION 'invalid_handle';
  END IF;

  SELECT p.user_id INTO friend
  FROM public.friend_handles p
  WHERE p.handle = cleaned;

  IF friend IS NULL THEN
    RAISE EXCEPTION 'user_not_found';
  END IF;

  IF friend = uid THEN
    RAISE EXCEPTION 'cannot_add_self';
  END IF;

  a := LEAST(uid, friend);
  b := GREATEST(uid, friend);

  INSERT INTO public.friendships (user_id, friend_id)
  VALUES (a, b)
  ON CONFLICT (user_id, friend_id) DO NOTHING;

  RETURN friend;
END;
$$;

-- remove_friend
CREATE OR REPLACE FUNCTION public.remove_friend(friend uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;

  DELETE FROM public.friendships f
  WHERE (f.user_id = LEAST(uid, friend) AND f.friend_id = GREATEST(uid, friend));
END;
$$;

-- are_friends
CREATE OR REPLACE FUNCTION public.are_friends(a uuid, b uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
  SELECT EXISTS (
    SELECT 1
    FROM public.friendships f
    WHERE f.user_id = LEAST(a, b)
      AND f.friend_id = GREATEST(a, b)
  );
$$;

-- respond_friend_request
CREATE OR REPLACE FUNCTION public.respond_friend_request(request_id uuid, accept boolean)
RETURNS text
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  req record;
  a uuid;
  b uuid;
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;

  SELECT * INTO req
  FROM public.friend_requests r
  WHERE r.id = request_id AND r.receiver_id = uid AND r.status = 'pending';

  IF req IS NULL THEN
    RAISE EXCEPTION 'request_not_found';
  END IF;

  IF accept THEN
    a := LEAST(req.sender_id, req.receiver_id);
    b := GREATEST(req.sender_id, req.receiver_id);
    INSERT INTO public.friendships (user_id, friend_id)
    VALUES (a, b)
    ON CONFLICT (user_id, friend_id) DO NOTHING;

    UPDATE public.friend_requests
    SET status = 'accepted', responded_at = now()
    WHERE id = request_id;

    RETURN 'accepted';
  ELSE
    UPDATE public.friend_requests
    SET status = 'declined', responded_at = now()
    WHERE id = request_id;

    RETURN 'declined';
  END IF;
END;
$$;

-- cancel_friend_request
CREATE OR REPLACE FUNCTION public.cancel_friend_request(target uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;

  DELETE FROM public.friend_requests
  WHERE sender_id = uid AND receiver_id = target AND status = 'pending';
END;
$$;

-- pending_friend_requests
CREATE OR REPLACE FUNCTION public.pending_friend_requests()
RETURNS TABLE (
  request_id uuid,
  user_id uuid,
  handle text,
  created_at timestamptz
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;

  RETURN QUERY
  SELECT r.id, p.user_id, p.handle, r.created_at
  FROM public.friend_requests r
  JOIN public.friend_handles p ON p.user_id = r.sender_id
  WHERE r.receiver_id = uid AND r.status = 'pending'
  ORDER BY r.created_at DESC;
END;
$$;

-- outgoing_pending_handles
CREATE OR REPLACE FUNCTION public.outgoing_pending_handles()
RETURNS TABLE (
  user_id uuid,
  handle text
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;

  RETURN QUERY
  SELECT p.user_id, p.handle
  FROM public.friend_requests r
  JOIN public.friend_handles p ON p.user_id = r.receiver_id
  WHERE r.sender_id = uid AND r.status = 'pending'
  ORDER BY r.created_at DESC;
END;
$$;

-- duel_league_position
CREATE OR REPLACE FUNCTION public.duel_league_position(p_trophies int)
RETURNS int
LANGUAGE sql
STABLE
SET search_path TO 'public'
AS $$
  SELECT coalesce(max(l.position), 1)
  FROM public.duel_leagues l
  WHERE l.min_trophies <= greatest(coalesce(p_trophies, 0), 0);
$$;

-- duel_time_limit_ms
CREATE OR REPLACE FUNCTION public.duel_time_limit_ms(p_kind text)
RETURNS int
LANGUAGE sql
IMMUTABLE
SET search_path TO 'public'
AS $$
  SELECT CASE p_kind
    WHEN 'true_false' THEN 8000
    WHEN 'portrait' THEN 10000
    WHEN 'slider' THEN 15000
    ELSE 12000
  END;
$$;

-- duel_trophy_delta
CREATE OR REPLACE FUNCTION public.duel_trophy_delta(p_won boolean, p_mine int, p_theirs int, p_best int)
RETURNS int
LANGUAGE plpgsql
STABLE
SET search_path TO 'public'
AS $$
DECLARE
  diff int := greatest(-5, least(5, round((coalesce(p_theirs, p_mine) - p_mine) / 20.0)::int));
  safe_below int;
  floor_trophies int;
BEGIN
  IF p_won THEN
    RETURN 30 + diff;
  END IF;
  SELECT coalesce((SELECT l.min_trophies FROM public.duel_leagues l WHERE l.position = 5), 400)
    INTO safe_below;
  IF p_mine < safe_below THEN
    RETURN 0;
  END IF;
  SELECT coalesce(max(l.min_trophies), 0)
    INTO floor_trophies
    FROM public.duel_leagues l
    WHERE l.min_trophies <= greatest(p_best, p_mine);
  RETURN greatest(p_mine - (20 - diff), floor_trophies) - p_mine;
END;
$$;

-- duel_bot_answer
CREATE OR REPLACE FUNCTION public.duel_bot_answer(q public.duel_questions, p_accuracy numeric, p_level numeric)
RETURNS jsonb
LANGUAGE plpgsql
VOLATILE
SET search_path TO 'public'
AS $$
DECLARE
  time_limit int := public.duel_time_limit_ms(q.kind);
  p numeric;
  is_correct boolean;
  n int;
  choice int;
  spread numeric;
  noise numeric;
  val numeric;
BEGIN
  IF q.kind = 'slider' THEN
    spread := (q.slider_max - q.slider_min) * (0.08 + 0.60 * (1 - p_accuracy));
    noise := (random() + random() + random() - 1.5) / 1.5;
    val := q.correct_value + spread * noise;
    val := q.slider_min + round((val - q.slider_min) / q.slider_step) * q.slider_step;
    val := greatest(q.slider_min, least(q.slider_max, val));
    RETURN jsonb_build_object(
      'correct', val = q.correct_value,
      'choice', NULL,
      'value', val,
      'time_ms', round(time_limit * (0.35 + 0.50 * random()))::int
    );
  END IF;

  p := p_accuracy + (p_level - q.level) * 0.04;
  IF q.kind = 'true_false' THEN
    p := p + 0.08;
  END IF;
  p := greatest(0.10, least(0.97, p));
  is_correct := random() < p;
  n := jsonb_array_length(q.options);
  IF is_correct THEN
    choice := q.correct_index;
  ELSE
    choice := (q.correct_index + 1 + floor(random() * (n - 1))::int) % n;
  END IF;
  RETURN jsonb_build_object(
    'correct', is_correct,
    'choice', choice,
    'value', NULL,
    'time_ms', round(time_limit * (0.20 + 0.60 * random()))::int
  );
END;
$$;

-- duel_profile_json
CREATE OR REPLACE FUNCTION public.duel_profile_json(p public.duel_profiles)
RETURNS jsonb
LANGUAGE sql
STABLE
SET search_path TO 'public'
AS $$
  SELECT jsonb_build_object(
    'trophies', p.trophies,
    'best_trophies', p.best_trophies,
    'games', p.games,
    'wins', p.wins,
    'losses', p.losses,
    'win_streak', p.win_streak,
    'best_win_streak', p.best_win_streak,
    'league_position', public.duel_league_position(p.trophies)
  );
$$;

-- duel_ensure_profile
CREATE OR REPLACE FUNCTION public.duel_ensure_profile(p_uid uuid)
RETURNS public.duel_profiles
LANGUAGE plpgsql
VOLATILE
SET search_path TO 'public'
AS $$
DECLARE
  prof public.duel_profiles;
BEGIN
  INSERT INTO public.duel_profiles (user_id) VALUES (p_uid)
  ON CONFLICT (user_id) DO NOTHING;
  SELECT * INTO prof FROM public.duel_profiles WHERE user_id = p_uid FOR UPDATE;
  RETURN prof;
END;
$$;

-- duel_match_result_json
CREATE OR REPLACE FUNCTION public.duel_match_result_json(m public.duel_matches)
RETURNS jsonb
LANGUAGE plpgsql
STABLE
SET search_path TO 'public'
AS $$
DECLARE
  prof public.duel_profiles;
BEGIN
  SELECT * INTO prof FROM public.duel_profiles WHERE user_id = m.user_id;
  RETURN jsonb_build_object(
    'match_id', m.id,
    'won', m.status = 'won',
    'abandoned', m.status = 'abandoned',
    'player_score', coalesce(m.player_score, 0),
    'opponent_score', coalesce(m.opponent_score, 0),
    'tiebreak', m.tiebreak,
    'trophies_before', coalesce(m.trophies_before, 0),
    'trophies_delta', coalesce(m.trophies_delta, 0),
    'trophies_after', coalesce(m.trophies_after, 0),
    'league_before', public.duel_league_position(m.trophies_before),
    'league_after', public.duel_league_position(m.trophies_after),
    'profile', public.duel_profile_json(prof)
  );
END;
$$;

-- duel_resolve_stale
CREATE OR REPLACE FUNCTION public.duel_resolve_stale(p_uid uuid, p_min_age interval)
RETURNS void
LANGUAGE plpgsql
VOLATILE
SET search_path TO 'public'
AS $$
DECLARE
  stale uuid;
BEGIN
  FOR stale IN
    SELECT id FROM public.duel_matches
    WHERE user_id = p_uid AND status = 'active' AND started_at <= now() - p_min_age
    ORDER BY started_at
  LOOP
    PERFORM public.duel_apply_result(stale, false, 0, 0, false, NULL, true, NULL);
  END LOOP;
END;
$$;

-- duel_friends_leaderboard
CREATE OR REPLACE FUNCTION public.duel_friends_leaderboard()
RETURNS TABLE (
  user_id uuid,
  handle text,
  avatar_id text,
  trophies int,
  league_position int,
  is_me boolean
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;

  RETURN QUERY
  WITH cohort AS (
    SELECT uid AS id
    UNION
    SELECT CASE WHEN f.user_id = uid THEN f.friend_id ELSE f.user_id END
    FROM public.friendships f
    WHERE f.user_id = uid OR f.friend_id = uid
  )
  SELECT
    c.id,
    p.handle,
    p.avatar_id,
    coalesce(dp.trophies, 0),
    public.duel_league_position(coalesce(dp.trophies, 0)),
    c.id = uid
  FROM cohort c
  JOIN public.friend_handles p ON p.user_id = c.id
    LEFT JOIN public.duel_profiles dp ON dp.user_id = c.id
  ORDER BY coalesce(dp.trophies, 0) DESC, p.handle;
END;
$$;

-- normalize_handle_base
create or replace function public.normalize_handle_base(raw text)
returns text
language plpgsql
immutable
set search_path to 'public'
as $$
declare
  cleaned text;
begin
  cleaned := lower(coalesce(raw, ''));
  cleaned := regexp_replace(cleaned, '[^a-z0-9]', '', 'g');
  -- Un pseudo commence par une lettre : on en ajoute une devant un début en chiffre.
  if cleaned ~ '^[0-9]' then
    cleaned := 'u' || cleaned;
  end if;
  if length(cleaned) < 3 then
    return null;
  end if;
  -- 15 au plus, pour que le suffixe d'unicité (jusqu'à 5 chiffres) tienne dans les 20.
  return left(cleaned, 15);
end;
$$;

-- duel_apply_result
CREATE OR REPLACE FUNCTION public.duel_apply_result(
  p_match_id uuid,
  p_won boolean,
  p_player_score int,
  p_opponent_score int,
  p_tiebreak boolean,
  p_answers jsonb,
  p_abandoned boolean,
  p_accuracy numeric
)
RETURNS jsonb
LANGUAGE plpgsql
VOLATILE
SET search_path TO 'public'
AS $$
DECLARE
  m public.duel_matches;
  prof public.duel_profiles;
  delta int;
  league_floor int;
BEGIN
  SELECT * INTO m FROM public.duel_matches WHERE id = p_match_id FOR UPDATE;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'match_not_found';
  END IF;
  IF m.status <> 'active' THEN
    RETURN public.duel_match_result_json(m);
  END IF;

  prof := public.duel_ensure_profile(m.user_id);
  IF p_abandoned THEN
    -- Quitter coûte 20 trophées, même dans les premières ligues, sans descendre sous le
    -- seuil de la ligue où l'on se trouve.
    SELECT coalesce(max(l.min_trophies), 0) INTO league_floor
      FROM public.duel_leagues l WHERE l.min_trophies <= prof.trophies;
    delta := greatest(prof.trophies - 20, league_floor) - prof.trophies;
  ELSE
    delta := public.duel_trophy_delta(p_won, prof.trophies, (m.opponent ->> 'trophies')::int, prof.best_trophies);
  END IF;

  UPDATE public.duel_profiles SET
    trophies = prof.trophies + delta,
    best_trophies = greatest(prof.best_trophies, prof.trophies + delta),
    games = prof.games + 1,
    wins = prof.wins + CASE WHEN p_won THEN 1 ELSE 0 END,
    losses = prof.losses + CASE WHEN p_won THEN 0 ELSE 1 END,
    win_streak = CASE WHEN p_won THEN prof.win_streak + 1 ELSE 0 END,
    best_win_streak = greatest(prof.best_win_streak, CASE WHEN p_won THEN prof.win_streak + 1 ELSE 0 END),
    loss_streak = CASE WHEN p_won THEN 0 ELSE prof.loss_streak + 1 END,
    accuracy = CASE WHEN p_accuracy IS NULL THEN prof.accuracy
      ELSE round(greatest(0.20, least(0.98, 0.7 * prof.accuracy + 0.3 * p_accuracy)), 3) END,
    level = CASE WHEN p_accuracy IS NULL THEN prof.level
      ELSE round(greatest(1, least(8, prof.level + greatest(-0.75, least(0.75, (p_accuracy - 0.62) * 2.5)))), 2) END,
    updated_at = now()
  WHERE user_id = m.user_id;

  UPDATE public.duel_matches SET
    status = CASE WHEN p_abandoned THEN 'abandoned' WHEN p_won THEN 'won' ELSE 'lost' END,
    player_score = p_player_score,
    opponent_score = p_opponent_score,
    tiebreak = coalesce(p_tiebreak, false),
    answers = p_answers,
    trophies_before = prof.trophies,
    trophies_delta = delta,
    trophies_after = prof.trophies + delta,
    finished_at = now()
  WHERE id = p_match_id
  RETURNING * INTO m;

  RETURN public.duel_match_result_json(m);
END;
$$;

-- duel_is_online
CREATE OR REPLACE FUNCTION public.duel_is_online(p_uid uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SET search_path TO 'public'
AS $$
  SELECT EXISTS (
    SELECT 1 FROM public.duel_presence pr
    WHERE pr.user_id = p_uid AND pr.last_seen_at > now() - interval '20 seconds'
  );
$$;

-- duel_friend_reveal_ms
CREATE OR REPLACE FUNCTION public.duel_friend_reveal_ms(p_kind text)
RETURNS int
LANGUAGE sql
IMMUTABLE
SET search_path TO 'public'
AS $$
  SELECT CASE WHEN p_kind = 'slider' THEN 3600 ELSE 2800 END;
$$;

-- duel_player_card
CREATE OR REPLACE FUNCTION public.duel_player_card(p_uid uuid)
RETURNS jsonb
LANGUAGE sql
STABLE
SET search_path TO 'public'
AS $$
  SELECT jsonb_build_object(
    'user_id', p.user_id,
    'handle', p.handle,
    'country_code', '',
    'avatar_id', p.avatar_id,
    'trophies', coalesce(dp.trophies, 0),
    'league_position', public.duel_league_position(coalesce(dp.trophies, 0))
  )
  FROM public.friend_handles p
  LEFT JOIN public.duel_profiles dp ON dp.user_id = p.user_id
  WHERE p.user_id = p_uid;
$$;

-- duel_invite_friend
CREATE OR REPLACE FUNCTION public.duel_invite_friend(p_friend uuid)
RETURNS jsonb
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  new_id uuid;
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;
  IF p_friend IS NULL OR p_friend = uid OR NOT public.are_friends(uid, p_friend) THEN
    RAISE EXCEPTION 'not_friends';
  END IF;
  IF NOT public.duel_can_challenge(p_friend) THEN
    RAISE EXCEPTION 'friend_unavailable';
  END IF;

  -- Une seule invitation à la fois par joueur : la précédente tombe.
  UPDATE public.duel_invites SET status = 'cancelled'
    WHERE inviter_id = uid AND status = 'pending';
  UPDATE public.duel_invites SET status = 'expired'
    WHERE invitee_id = p_friend AND status = 'pending' AND expires_at <= now();

  -- L'ami est déjà pris : en pleine partie, ou déjà devant une autre invitation.
  IF EXISTS (
       SELECT 1 FROM public.duel_presence pr
       WHERE pr.user_id = p_friend AND pr.busy AND pr.last_seen_at > now() - interval '20 seconds')
     OR EXISTS (
       SELECT 1 FROM public.duel_invites i
       WHERE i.invitee_id = p_friend AND i.status = 'pending')
  THEN
    RAISE EXCEPTION 'friend_busy';
  END IF;

  INSERT INTO public.duel_invites (inviter_id, invitee_id, expires_at)
  VALUES (uid, p_friend, now() + interval '15 seconds')
  RETURNING id INTO new_id;

  RETURN jsonb_build_object(
    'invite_id', new_id,
    'expires_in_ms', 15000,
    'me', public.duel_player_card(uid),
    'friend', public.duel_player_card(p_friend),
    'online', public.duel_is_online(p_friend)
  );
END;
$$;

-- duel_invite_status
CREATE OR REPLACE FUNCTION public.duel_invite_status(p_invite uuid)
RETURNS jsonb
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  inv public.duel_invites;
  m public.duel_friend_matches;
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;
  SELECT * INTO inv FROM public.duel_invites WHERE id = p_invite AND inviter_id = uid FOR UPDATE;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'invite_not_found';
  END IF;

  -- 2 s de marge : une acceptation de dernière seconde est peut-être en route.
  IF inv.status = 'pending' AND now() > inv.expires_at + interval '2 seconds' THEN
    UPDATE public.duel_invites SET status = 'expired' WHERE id = inv.id RETURNING * INTO inv;
  END IF;

  IF inv.status = 'accepted' AND inv.match_id IS NOT NULL THEN
    SELECT * INTO m FROM public.duel_friend_matches WHERE id = inv.match_id;
    RETURN jsonb_build_object('status', inv.status, 'match', public.duel_friend_start_json(m, uid));
  END IF;
  RETURN jsonb_build_object('status', inv.status, 'match', NULL);
END;
$$;

-- duel_invite_cancel
CREATE OR REPLACE FUNCTION public.duel_invite_cancel(p_invite uuid)
RETURNS void
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
BEGIN
  UPDATE public.duel_invites SET status = 'cancelled'
    WHERE id = p_invite AND inviter_id = auth.uid() AND status = 'pending';
END;
$$;

-- duel_friend_state
CREATE OR REPLACE FUNCTION public.duel_friend_state(p_match uuid)
RETURNS jsonb
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  m public.duel_friend_matches;
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;
  IF NOT EXISTS (
    SELECT 1 FROM public.duel_friend_matches x
    WHERE x.id = p_match AND uid IN (x.player_a, x.player_b)
  ) THEN
    RAISE EXCEPTION 'match_not_found';
  END IF;
  m := public.duel_friend_advance(p_match);
  RETURN public.duel_friend_state_json(m, uid);
END;
$$;

-- duel_friend_answer
CREATE OR REPLACE FUNCTION public.duel_friend_answer(p_match uuid, p_index int, p_answer jsonb)
RETURNS jsonb
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  m public.duel_friend_matches;
  is_a boolean;
  answer jsonb;
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;
  IF NOT EXISTS (
    SELECT 1 FROM public.duel_friend_matches x
    WHERE x.id = p_match AND uid IN (x.player_a, x.player_b)
  ) THEN
    RAISE EXCEPTION 'match_not_found';
  END IF;

  m := public.duel_friend_advance(p_match);
  is_a := m.player_a = uid;

  IF m.status = 'active'
     AND p_index = m.current_index
     AND now() >= m.question_started_at - interval '500 milliseconds'
     AND jsonb_typeof(CASE WHEN is_a THEN m.answers_a ELSE m.answers_b END -> p_index) IS DISTINCT FROM 'object'
  THEN
    answer := jsonb_build_object(
      'c', (p_answer ->> 'c')::int,
      'v', (p_answer ->> 'v')::numeric,
      't', greatest(coalesce((p_answer ->> 't')::int, 0), 0)
    );
    IF is_a THEN
      UPDATE public.duel_friend_matches
        SET answers_a = jsonb_set(answers_a, ARRAY[p_index::text], answer) WHERE id = p_match;
    ELSE
      UPDATE public.duel_friend_matches
        SET answers_b = jsonb_set(answers_b, ARRAY[p_index::text], answer) WHERE id = p_match;
    END IF;
    m := public.duel_friend_advance(p_match);
  END IF;

  RETURN public.duel_friend_state_json(m, uid);
END;
$$;

-- duel_friend_leave
CREATE OR REPLACE FUNCTION public.duel_friend_leave(p_match uuid)
RETURNS jsonb
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  m public.duel_friend_matches;
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;
  SELECT * INTO m FROM public.duel_friend_matches
    WHERE id = p_match AND uid IN (player_a, player_b) FOR UPDATE;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'match_not_found';
  END IF;

  IF m.status = 'active' THEN
    UPDATE public.duel_friend_matches SET
      left_a = left_a OR player_a = uid,
      left_b = left_b OR player_b = uid
    WHERE id = p_match
    RETURNING * INTO m;
    IF m.left_a AND m.left_b THEN
      -- Plus personne : la partie s'arrête là, sans vainqueur.
      UPDATE public.duel_friend_matches SET status = 'finished', finished_at = now()
        WHERE id = p_match RETURNING * INTO m;
    ELSE
      m := public.duel_friend_advance(p_match);
    END IF;
  END IF;

  RETURN public.duel_friend_state_json(m, uid);
END;
$$;

-- duel_friend_advance
CREATE OR REPLACE FUNCTION public.duel_friend_advance(p_match uuid)
RETURNS public.duel_friend_matches
LANGUAGE plpgsql
VOLATILE
SET search_path TO 'public'
AS $$
DECLARE
  m public.duel_friend_matches;
  q public.duel_questions;
  total int;
  i int;
  time_limit int;
  deadline timestamptz;
  a jsonb;
  b jsonb;
  a_done boolean;
  b_done boolean;
  resolved_at timestamptz;
  gap_a numeric;
  gap_b numeric;
  point_a boolean;
  point_b boolean;
  finish boolean;
  tiebreak_winner uuid;
BEGIN
  SELECT * INTO m FROM public.duel_friend_matches WHERE id = p_match FOR UPDATE;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'match_not_found';
  END IF;
  total := array_length(m.question_ids, 1);

  LOOP
    EXIT WHEN m.status <> 'active';
    EXIT WHEN now() < m.question_started_at;

    i := m.current_index;
    SELECT * INTO q FROM public.duel_questions
      WHERE id = CASE WHEN i < total THEN m.question_ids[i + 1] ELSE m.tiebreak_id END;
    -- La matière d'une manche au choix que personne n'a choisie à temps : celle par défaut.
    IF m.round_options IS NOT NULL AND i IN (5, 10) AND NOT (m.picks ? ((i / 5) + 1)::text) THEN
      m.picks := m.picks || jsonb_build_object(((i / 5) + 1)::text, m.round_options -> ((i / 5) + 1)::text ->> 'default');
      UPDATE public.duel_friend_matches SET picks = m.picks WHERE id = m.id;
    END IF;
    time_limit := public.duel_round_time_limit_ms(q.kind, CASE WHEN m.round_options IS NOT NULL THEN i ELSE 0 END);
    -- 1,5 s de marge après la fin du chrono : le temps qu'une réponse de dernière seconde arrive.
    deadline := m.question_started_at + (time_limit + 1500) * interval '1 millisecond';

    a := m.answers_a -> i;
    b := m.answers_b -> i;
    a_done := jsonb_typeof(a) = 'object' OR m.left_a;
    b_done := jsonb_typeof(b) = 'object' OR m.left_b;
    EXIT WHEN NOT (a_done AND b_done) AND now() < deadline;

    resolved_at := CASE WHEN a_done AND b_done THEN least(now(), deadline) ELSE deadline END;
    IF jsonb_typeof(a) IS DISTINCT FROM 'object' THEN
      a := jsonb_build_object('c', NULL, 'v', NULL, 't', time_limit);
    END IF;
    IF jsonb_typeof(b) IS DISTINCT FROM 'object' THEN
      b := jsonb_build_object('c', NULL, 'v', NULL, 't', time_limit);
    END IF;

    IF q.kind = 'slider' THEN
      gap_a := abs((a ->> 'v')::numeric - q.correct_value);
      gap_b := abs((b ->> 'v')::numeric - q.correct_value);
      point_a := gap_a IS NOT NULL AND (gap_b IS NULL OR gap_a <= gap_b);
      point_b := gap_b IS NOT NULL AND (gap_a IS NULL OR gap_b <= gap_a);
    ELSE
      point_a := coalesce((a ->> 'c')::int = q.correct_index, false);
      point_b := coalesce((b ->> 'c')::int = q.correct_index, false);
    END IF;

    m.answers_a := jsonb_set(m.answers_a, ARRAY[i::text], a);
    m.answers_b := jsonb_set(m.answers_b, ARRAY[i::text], b);

    finish := false;
    IF i < total THEN
      m.score_a := m.score_a + CASE WHEN point_a THEN 1 ELSE 0 END;
      m.score_b := m.score_b + CASE WHEN point_b THEN 1 ELSE 0 END;
      IF i < total - 1 THEN
        m.current_index := i + 1;
        -- Entre deux manches, le temps de l'annonce : 9 s pour choisir une matière (manches 2
        -- et 3), 3,5 s avant le sprint.
        m.question_started_at := resolved_at + (public.duel_friend_reveal_ms(q.kind)
          + CASE WHEN m.round_options IS NULL THEN 0 WHEN i + 1 IN (5, 10) THEN 9000 WHEN i + 1 = 15 THEN 3500 ELSE 0 END
          ) * interval '1 millisecond';
      ELSIF m.score_a = m.score_b AND NOT (m.left_a OR m.left_b) THEN
        -- Égalité après la dernière question : la question décisive, après son annonce.
        m.tiebreak := true;
        m.current_index := total;
        m.question_started_at := resolved_at + (public.duel_friend_reveal_ms(q.kind) + 2600) * interval '1 millisecond';
      ELSE
        finish := true;
      END IF;
    ELSE
      -- Question décisive : au plus proche ; à distance égale, au plus rapide.
      tiebreak_winner := CASE
        WHEN gap_a IS NULL AND gap_b IS NULL THEN NULL
        WHEN gap_b IS NULL THEN m.player_a
        WHEN gap_a IS NULL THEN m.player_b
        WHEN gap_a < gap_b THEN m.player_a
        WHEN gap_b < gap_a THEN m.player_b
        WHEN coalesce((a ->> 't')::numeric, 1e9) <= coalesce((b ->> 't')::numeric, 1e9) THEN m.player_a
        ELSE m.player_b
      END;
      point_a := coalesce(tiebreak_winner = m.player_a, false);
      point_b := coalesce(tiebreak_winner = m.player_b, false);
      finish := true;
    END IF;
    m.points_a := m.points_a || to_jsonb(coalesce(point_a, false));
    m.points_b := m.points_b || to_jsonb(coalesce(point_b, false));

    IF finish THEN
      m.status := 'finished';
      m.finished_at := resolved_at;
      m.winner := CASE
        WHEN m.left_a AND NOT m.left_b THEN m.player_b
        WHEN m.left_b AND NOT m.left_a THEN m.player_a
        WHEN m.score_a > m.score_b THEN m.player_a
        WHEN m.score_b > m.score_a THEN m.player_b
        ELSE tiebreak_winner
      END;
    END IF;

    UPDATE public.duel_friend_matches SET
      status = m.status,
      current_index = m.current_index,
      question_started_at = m.question_started_at,
      answers_a = m.answers_a,
      answers_b = m.answers_b,
      score_a = m.score_a,
      score_b = m.score_b,
      points_a = m.points_a,
      points_b = m.points_b,
      tiebreak = m.tiebreak,
      winner = m.winner,
      finished_at = m.finished_at
    WHERE id = m.id;
  END LOOP;

  RETURN m;
END;
$$;

-- duel_friend_state_json
CREATE OR REPLACE FUNCTION public.duel_friend_state_json(m public.duel_friend_matches, p_uid uuid)
RETURNS jsonb
LANGUAGE plpgsql
STABLE
SET search_path TO 'public'
AS $$
DECLARE
  is_a boolean := m.player_a = p_uid;
  mine jsonb := CASE WHEN is_a THEN m.answers_a ELSE m.answers_b END;
  theirs jsonb := CASE WHEN is_a THEN m.answers_b ELSE m.answers_a END;
  -- Les questions closes : toutes celles d'avant la question en cours, et elle aussi une
  -- fois la partie finie.
  resolved int := CASE WHEN m.status = 'finished' THEN m.current_index + 1 ELSE m.current_index END;
  opponent_answers jsonb;
BEGIN
  -- Une case restée vide (partie arrêtée parce que les deux joueurs sont partis) est rendue
  -- comme une question sans réponse.
  SELECT coalesce(jsonb_agg(
      CASE WHEN jsonb_typeof(t.x) = 'object' THEN t.x ELSE jsonb_build_object('c', NULL, 'v', NULL, 't', 0) END
      ORDER BY t.ord), '[]'::jsonb)
    INTO opponent_answers
    FROM jsonb_array_elements(theirs) WITH ORDINALITY AS t(x, ord)
    WHERE t.ord <= resolved;

  RETURN jsonb_build_object(
    'match_id', m.id,
    'finished', m.status = 'finished',
    'index', m.current_index,
    'resolved', resolved,
    -- Positif : la question démarre dans tant de ms ; négatif : elle tourne depuis tant de ms.
    'question_starts_in_ms', round(extract(epoch FROM (m.question_started_at - clock_timestamp())) * 1000)::bigint,
    'my_score', CASE WHEN is_a THEN m.score_a ELSE m.score_b END,
    'opponent_score', CASE WHEN is_a THEN m.score_b ELSE m.score_a END,
    'my_answered', m.status = 'active' AND jsonb_typeof(mine -> m.current_index) = 'object',
    'opponent_answered', m.status = 'active' AND jsonb_typeof(theirs -> m.current_index) = 'object',
    'opponent_answers', opponent_answers,
    'my_points', CASE WHEN is_a THEN m.points_a ELSE m.points_b END,
    'opponent_points', CASE WHEN is_a THEN m.points_b ELSE m.points_a END,
    'tiebreak', m.tiebreak,
    -- Les matières choisies pour les manches 2 et 3 : {"2": "art", "3": "science"}.
    'picks', m.picks,
    'opponent_left', CASE WHEN is_a THEN m.left_b ELSE m.left_a END,
    'won', m.status = 'finished' AND coalesce(m.winner = p_uid, false),
    'draw', m.status = 'finished' AND m.winner IS NULL
  );
END;
$$;

-- duel_friend_start_json
CREATE OR REPLACE FUNCTION public.duel_friend_start_json(m public.duel_friend_matches, p_uid uuid)
RETURNS jsonb
LANGUAGE plpgsql
STABLE
SET search_path TO 'public'
AS $$
DECLARE
  is_a boolean := m.player_a = p_uid;
  questions jsonb;
  tiebreak jsonb;
  rounds jsonb;
BEGIN
  -- Les 20 questions à plat, avec les matières par défaut (apps d'avant les manches).
  SELECT jsonb_agg(
      jsonb_set(public.duel_question_json(q), '{time_limit_ms}',
        to_jsonb(public.duel_round_time_limit_ms(q.kind, CASE WHEN m.round_options IS NOT NULL THEN (t.ord - 1)::int ELSE 0 END)))
      ORDER BY t.ord)
    INTO questions
    FROM unnest(m.question_ids) WITH ORDINALITY AS t(id, ord)
    JOIN public.duel_questions q ON q.id = t.id;
  SELECT public.duel_question_json(q) INTO tiebreak
    FROM public.duel_questions q WHERE q.id = m.tiebreak_id;

  IF m.round_options IS NOT NULL THEN
    -- Manche 2 : la matière est choisie par celui qui a lancé le défi ; manche 3 : par l'autre.
    rounds := jsonb_build_array(
      jsonb_build_object('number', 1, 'kind', 'mixed',
        'questions', public.duel_questions_json(m.question_ids[1:5], 1)),
      jsonb_build_object('number', 2, 'kind', 'pick', 'picker', CASE WHEN is_a THEN 'me' ELSE 'opponent' END,
        'options', public.duel_round_options_json(m.round_options -> '2')),
      jsonb_build_object('number', 3, 'kind', 'pick', 'picker', CASE WHEN is_a THEN 'opponent' ELSE 'me' END,
        'options', public.duel_round_options_json(m.round_options -> '3')),
      jsonb_build_object('number', 4, 'kind', 'sprint',
        'questions', public.duel_questions_json(m.question_ids[16:20], 0.6))
    );
  END IF;

  RETURN jsonb_build_object(
    'match_id', m.id,
    'me', public.duel_player_card(p_uid),
    'opponent', public.duel_player_card(CASE WHEN is_a THEN m.player_b ELSE m.player_a END),
    'rounds', rounds,
    'questions', questions,
    'tiebreak', tiebreak,
    'starts_in_ms', round(extract(epoch FROM (m.question_started_at - clock_timestamp())) * 1000)::bigint
  );
END;
$$;

-- duel_round_time_limit_ms
CREATE OR REPLACE FUNCTION public.duel_round_time_limit_ms(p_kind text, p_index int)
RETURNS int
LANGUAGE sql
IMMUTABLE
SET search_path TO 'public'
AS $$
  SELECT CASE WHEN p_index BETWEEN 15 AND 19
    THEN round(public.duel_time_limit_ms(p_kind) * 0.6)::int
    ELSE public.duel_time_limit_ms(p_kind) END;
$$;

-- duel_shuffle
CREATE OR REPLACE FUNCTION public.duel_shuffle(p_ids text[])
RETURNS text[]
LANGUAGE sql
VOLATILE
SET search_path TO 'public'
AS $$
  SELECT coalesce(array_agg(x ORDER BY random()), '{}') FROM unnest(p_ids) AS x;
$$;

-- duel_questions_json
CREATE OR REPLACE FUNCTION public.duel_questions_json(p_ids text[], p_time_scale numeric)
RETURNS jsonb
LANGUAGE sql
STABLE
SET search_path TO 'public'
AS $$
  SELECT coalesce(jsonb_agg(
    jsonb_set(public.duel_question_json(q), '{time_limit_ms}',
      to_jsonb(round(public.duel_time_limit_ms(q.kind) * p_time_scale)::int))
    ORDER BY t.ord), '[]'::jsonb)
  FROM unnest(p_ids) WITH ORDINALITY AS t(id, ord)
  JOIN public.duel_questions q ON q.id = t.id;
$$;

-- duel_bot_answers
CREATE OR REPLACE FUNCTION public.duel_bot_answers(p_ids text[], p_accuracy numeric, p_level numeric, p_time_scale numeric)
RETURNS jsonb
LANGUAGE sql
VOLATILE
SET search_path TO 'public'
AS $$
  SELECT coalesce(jsonb_agg(
    jsonb_set(a.answer, '{time_ms}', to_jsonb(round((a.answer ->> 'time_ms')::numeric * p_time_scale)::int))
    ORDER BY a.ord), '[]'::jsonb)
  FROM (
    SELECT t.ord, public.duel_bot_answer(q, p_accuracy, p_level) AS answer
    FROM unnest(p_ids) WITH ORDINALITY AS t(id, ord)
    JOIN public.duel_questions q ON q.id = t.id
  ) a;
$$;

-- duel_round_options_json
CREATE OR REPLACE FUNCTION public.duel_round_options_json(p_round jsonb)
RETURNS jsonb
LANGUAGE sql
STABLE
SET search_path TO 'public'
AS $$
  SELECT coalesce(jsonb_agg(
    jsonb_build_object(
      'subject', s.subject,
      'questions', public.duel_questions_json(
        ARRAY(SELECT jsonb_array_elements_text(p_round -> 'options' -> s.subject)), 1))
    ORDER BY s.ord), '[]'::jsonb)
  FROM jsonb_array_elements_text(p_round -> 'order') WITH ORDINALITY AS s(subject, ord);
$$;

-- allocate_unique_handle
create or replace function public.allocate_unique_handle(preferred_base text)
returns text
language plpgsql
volatile
set search_path to 'public'
as $$
declare
  base text;
  candidate text;
  suffix int := 1;
begin
  base := public.normalize_handle_base(preferred_base);
  if base is null or not public.handle_is_allowed(base) then
    base := public.random_handle_base();
  end if;

  candidate := base;
  while exists (select 1 from public.friend_handles p where p.handle = candidate) loop
    candidate := base || suffix::text;
    suffix := suffix + 1;
    if suffix > 10000 then
      base := public.random_handle_base();
      candidate := base;
      suffix := 1;
    end if;
  end loop;

  return candidate;
end;
$$;

-- handle_is_allowed
create or replace function public.handle_is_allowed(candidate text)
returns boolean
language plpgsql
stable
security definer
set search_path to 'public'
as $$
declare
  cleaned text := lower(coalesce(candidate, ''));
  unleeted text;
  letters text;
begin
  unleeted := regexp_replace(translate(cleaned, '013457', 'oieast'), '[0-9]', '', 'g');
  letters := regexp_replace(cleaned, '[0-9]', '', 'g');
  return not exists (
    select 1 from public.banned_handle_terms b
    where (b.kind = 'contains' and (position(b.term in unleeted) > 0 or position(b.term in letters) > 0))
       or (b.kind = 'exact' and (b.term = unleeted or b.term = letters))
  );
end;
$$;

-- duel_go_offline
CREATE OR REPLACE FUNCTION public.duel_go_offline()
RETURNS void
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
BEGIN
  UPDATE public.duel_presence
    SET last_active_at = now(), last_seen_at = now() - interval '1 hour', busy = false
    WHERE user_id = auth.uid();
END;
$$;

-- duel_finish_match
CREATE OR REPLACE FUNCTION public.duel_finish_match(
  p_match_id uuid,
  p_answers jsonb DEFAULT '[]'::jsonb,
  p_abandoned boolean DEFAULT false
)
RETURNS jsonb
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  m public.duel_matches;
  answers jsonb := CASE WHEN jsonb_typeof(p_answers) = 'array' THEN p_answers ELSE '[]'::jsonb END;
  r record;
  a jsonb;
  b jsonb;
  player_score int := 0;
  opponent_score int := 0;
  choice_total int := 0;
  choice_right int := 0;
  player_gap numeric;
  bot_gap numeric;
  used_tiebreak boolean := false;
  won boolean;
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;

  SELECT * INTO m FROM public.duel_matches WHERE id = p_match_id AND user_id = uid FOR UPDATE;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'match_not_found';
  END IF;
  IF m.status <> 'active' THEN
    RETURN public.duel_match_result_json(m);
  END IF;

  IF p_abandoned THEN
    RETURN public.duel_apply_result(m.id, false, 0, 0, false, answers, true, NULL);
  END IF;

  FOR r IN
    SELECT t.ord::int AS ord, q.kind, q.correct_index, q.correct_value
    FROM unnest(m.question_ids) WITH ORDINALITY AS t(id, ord)
    JOIN public.duel_questions q ON q.id = t.id
    ORDER BY t.ord
  LOOP
    -- L'adversaire s'est déconnecté après la question forfeit_at : la partie s'arrête là.
    EXIT WHEN m.forfeit_at IS NOT NULL AND r.ord > m.forfeit_at;
    a := coalesce(answers -> (r.ord - 1), '{}'::jsonb);
    b := coalesce(m.bot_script -> (r.ord - 1), '{}'::jsonb);
    IF r.kind = 'slider' THEN
      player_gap := abs((a ->> 'v')::numeric - r.correct_value);
      bot_gap := abs((b ->> 'value')::numeric - r.correct_value);
      -- Le plus proche marque ; à distance égale, les deux marquent.
      IF player_gap IS NOT NULL AND (bot_gap IS NULL OR player_gap <= bot_gap) THEN
        player_score := player_score + 1;
      END IF;
      IF bot_gap IS NOT NULL AND (player_gap IS NULL OR bot_gap <= player_gap) THEN
        opponent_score := opponent_score + 1;
      END IF;
    ELSE
      choice_total := choice_total + 1;
      IF (a ->> 'c')::int = r.correct_index THEN
        player_score := player_score + 1;
        choice_right := choice_right + 1;
      END IF;
      IF coalesce((b ->> 'correct')::boolean, false) THEN
        opponent_score := opponent_score + 1;
      END IF;
    END IF;
  END LOOP;

  IF m.forfeit_at IS NOT NULL THEN
    -- Victoire par déconnexion, quel que soit le score au moment du départ.
    won := true;
  ELSIF player_score <> opponent_score THEN
    won := player_score > opponent_score;
  ELSE
    -- Égalité : la question décisive, au plus proche ; à distance égale, au plus rapide.
    used_tiebreak := true;
    a := coalesce(answers -> array_length(m.question_ids, 1), '{}'::jsonb);
    b := coalesce(m.bot_script -> array_length(m.question_ids, 1), '{}'::jsonb);
    SELECT abs((a ->> 'v')::numeric - q.correct_value), abs((b ->> 'value')::numeric - q.correct_value)
      INTO player_gap, bot_gap
      FROM public.duel_questions q WHERE q.id = m.tiebreak_id;
    won := player_gap IS NOT NULL AND (
      bot_gap IS NULL
      OR player_gap < bot_gap
      OR (player_gap = bot_gap AND coalesce((a ->> 't')::numeric, 1e9) <= coalesce((b ->> 'time_ms')::numeric, 0))
    );
  END IF;

  RETURN public.duel_apply_result(
    m.id, won, player_score, opponent_score, used_tiebreak, answers, false,
    CASE WHEN choice_total > 0 THEN choice_right::numeric / choice_total ELSE NULL END
  );
END;
$$;

-- duel_pick_questions
CREATE OR REPLACE FUNCTION public.duel_pick_questions(
  p_lang text, p_level numeric, p_recent text[], p_exclude text[], p_subject text, p_kinds text[], p_count int
)
RETURNS text[]
LANGUAGE sql
VOLATILE
SET search_path TO 'public'
AS $$
  SELECT coalesce(array_agg(x.id), '{}')
  FROM (
    SELECT q.id
    FROM public.duel_questions q
    WHERE q.active AND q.lang = p_lang
      AND (p_subject IS NULL OR q.subject = p_subject)
      AND (p_kinds IS NULL OR q.kind = ANY (p_kinds))
      AND NOT (q.id = ANY (coalesce(p_exclude, '{}')))
    ORDER BY
      -- D'abord les questions jamais vues, au plus près du niveau, avec une part de hasard.
      (array_position(p_recent, q.id) IS NOT NULL),
      CASE
        WHEN array_position(p_recent, q.id) IS NULL THEN abs(q.level - p_level) + random() * 1.2
        -- Faute de mieux, la question vue il y a le plus longtemps.
        ELSE -array_position(p_recent, q.id)::numeric
      END
    LIMIT p_count
  ) x;
$$;

-- duel_invite_respond
CREATE OR REPLACE FUNCTION public.duel_invite_respond(p_invite uuid, p_accept boolean)
RETURNS jsonb
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  v_lang text;
  inv public.duel_invites;
  m public.duel_friend_matches;
  avg_level numeric;
  q_ids text[];
  tb_id text;
  empty_answers jsonb;
  kind_plan text[];
  part text[];
  used text[] := '{}';
  recent text[] := '{}';
  r1 text[] := '{}';
  r2 text[];
  r3 text[];
  r4 text[] := '{}';
  subjects text[];
  options_2 jsonb := '{}'::jsonb;
  options_3 jsonb := '{}'::jsonb;
  k int;
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;
  SELECT * INTO inv FROM public.duel_invites WHERE id = p_invite AND invitee_id = uid FOR UPDATE;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'invite_not_found';
  END IF;
  IF inv.status <> 'pending' OR now() > inv.expires_at + interval '2 seconds' THEN
    IF inv.status = 'pending' THEN
      UPDATE public.duel_invites SET status = 'expired' WHERE id = inv.id;
    END IF;
    RETURN jsonb_build_object('status', 'expired', 'match', NULL);
  END IF;

  IF NOT coalesce(p_accept, false) THEN
    UPDATE public.duel_invites SET status = 'declined' WHERE id = inv.id;
    RETURN jsonb_build_object('status', 'declined', 'match', NULL);
  END IF;

  PERFORM public.duel_ensure_profile(inv.inviter_id);
  PERFORM public.duel_ensure_profile(uid);
  -- Bovary : la langue de celui qui a lancé le défi (duel_can_challenge exige la même).
  SELECT dp.lang INTO v_lang FROM public.duel_profiles dp WHERE dp.user_id = inv.inviter_id;
  SELECT avg(dp.level) INTO avg_level
    FROM public.duel_profiles dp WHERE dp.user_id IN (inv.inviter_id, uid);
  -- Tout ce que l'un ou l'autre a en mémoire (duel classé ou entre amis) est évité, les
  -- questions vues le plus récemment en tête de liste.
  SELECT coalesce(array_agg(x.id ORDER BY x.pos), '{}') INTO recent
    FROM public.duel_profiles dp
    CROSS JOIN LATERAL unnest(dp.recent_question_ids) WITH ORDINALITY AS x(id, pos)
    WHERE dp.user_id IN (inv.inviter_id, uid);

  -- Quatre manches de cinq questions : mixte, matière au choix de celui qui a lancé le défi,
  -- matière au choix de l'autre, sprint (QCM et vrai/faux, chronos courts). Les cinq questions
  -- de chacune des six matières sont tirées d'avance : choisir une matière ne coûte rien.
  FOREACH kind_plan SLICE 1 IN ARRAY ARRAY[['mcq', '2'], ['true_false', '1'], ['portrait', '1'], ['slider', '1']] LOOP
    part := public.duel_pick_questions(v_lang, avg_level, recent, used, NULL, ARRAY[kind_plan[1]], kind_plan[2]::int);
    r1 := r1 || part;
    used := used || part;
  END LOOP;
  FOREACH kind_plan SLICE 1 IN ARRAY ARRAY[['mcq', '3'], ['true_false', '2']] LOOP
    part := public.duel_pick_questions(v_lang, avg_level, recent, used, NULL, ARRAY[kind_plan[1]], kind_plan[2]::int);
    r4 := r4 || part;
    used := used || part;
  END LOOP;
  part := public.duel_pick_questions(v_lang, avg_level, recent, used, NULL, ARRAY['slider'], 1);
  tb_id := part[1];
  used := used || part;

  SELECT array_agg(s.subject ORDER BY random()) INTO subjects
    FROM (SELECT DISTINCT q.subject FROM public.duel_questions q WHERE q.active AND q.lang = v_lang) s;
  IF coalesce(array_length(subjects, 1), 0) < 6 THEN
    RAISE EXCEPTION 'not_enough_questions';
  END IF;
  FOR k IN 1..6 LOOP
    part := public.duel_pick_questions(v_lang, avg_level, recent, used, subjects[k], NULL, 5);
    IF coalesce(array_length(part, 1), 0) < 5 THEN
      RAISE EXCEPTION 'not_enough_questions';
    END IF;
    used := used || part;
    IF k <= 3 THEN
      options_2 := options_2 || jsonb_build_object(subjects[k], to_jsonb(part));
    ELSE
      options_3 := options_3 || jsonb_build_object(subjects[k], to_jsonb(part));
    END IF;
    IF k = 1 THEN r2 := part; END IF;
    IF k = 4 THEN r3 := part; END IF;
  END LOOP;

  r1 := public.duel_shuffle(r1);
  r4 := public.duel_shuffle(r4);
  q_ids := r1 || r2 || r3 || r4;
  IF coalesce(array_length(q_ids, 1), 0) < 20 OR tb_id IS NULL THEN
    RAISE EXCEPTION 'not_enough_questions';
  END IF;

  SELECT jsonb_agg('null'::jsonb) INTO empty_answers FROM generate_series(1, array_length(q_ids, 1) + 1);

  INSERT INTO public.duel_friend_matches (player_a, player_b, question_ids, tiebreak_id, question_started_at, answers_a, answers_b, round_options)
  VALUES (inv.inviter_id, uid, q_ids, tb_id, now() + interval '5 seconds', empty_answers, empty_answers,
    jsonb_build_object(
      '2', jsonb_build_object('default', subjects[1], 'order', to_jsonb(subjects[1:3]), 'options', options_2),
      '3', jsonb_build_object('default', subjects[4], 'order', to_jsonb(subjects[4:6]), 'options', options_3)))
  RETURNING * INTO m;

  UPDATE public.duel_invites SET status = 'accepted', match_id = m.id WHERE id = inv.id;

  -- Les questions de la partie rejoignent les questions vues récemment des deux joueurs
  -- (avec la matière proposée par défaut aux manches au choix).
  UPDATE public.duel_profiles SET
    recent_question_ids = ((q_ids || tb_id) || recent_question_ids)[1:1500]
  WHERE user_id IN (inv.inviter_id, uid);

  RETURN jsonb_build_object('status', 'accepted', 'match', public.duel_friend_start_json(m, uid));
END;
$$;

-- duel_bot_stem
CREATE OR REPLACE FUNCTION public.duel_bot_stem(p_handle text)
RETURNS text
LANGUAGE sql
IMMUTABLE
SET search_path TO 'public'
AS $$
  SELECT left(regexp_replace(lower(coalesce(p_handle, '')), '[0-9]', '', 'g'), 4);
$$;

-- duel_pick_bot
CREATE OR REPLACE FUNCTION public.duel_pick_bot(p_recent int[])
RETURNS public.duel_bots
LANGUAGE plpgsql
VOLATILE
SET search_path TO 'public'
AS $$
DECLARE
  recent int[] := coalesce(p_recent, '{}');
  recent_stems text[];
  recent_countries text[];
  bot public.duel_bots;
BEGIN
  SELECT coalesce(array_agg(DISTINCT public.duel_bot_stem(b.handle)), '{}') INTO recent_stems
    FROM public.duel_bots b WHERE b.id = ANY (recent[1:20]);
  SELECT coalesce(array_agg(DISTINCT b.country_code), '{}') INTO recent_countries
    FROM public.duel_bots b WHERE b.id = ANY (recent[1:2]);

  -- 1. Jamais rencontré récemment, pseudo et pays différents des derniers, pseudo libre.
  SELECT b.* INTO bot
    FROM public.duel_bots b
    WHERE b.active
      AND NOT (b.id = ANY (recent))
      AND NOT (public.duel_bot_stem(b.handle) = ANY (recent_stems))
      AND NOT (b.country_code = ANY (recent_countries))
      AND NOT EXISTS (SELECT 1 FROM public.friend_handles p WHERE p.handle = b.handle)
    ORDER BY random()
    LIMIT 1;
  IF FOUND THEN
    RETURN bot;
  END IF;

  -- 2. Jamais rencontré récemment.
  SELECT b.* INTO bot
    FROM public.duel_bots b
    WHERE b.active AND NOT (b.id = ANY (recent))
    ORDER BY random()
    LIMIT 1;
  IF FOUND THEN
    RETURN bot;
  END IF;

  -- 3. N'importe lequel, sauf les tout derniers ; puis n'importe lequel.
  SELECT b.* INTO bot
    FROM public.duel_bots b
    WHERE b.active AND NOT (b.id = ANY (recent[1:10]))
    ORDER BY random()
    LIMIT 1;
  IF FOUND THEN
    RETURN bot;
  END IF;

  SELECT b.* INTO bot FROM public.duel_bots b WHERE b.active ORDER BY random() LIMIT 1;
  RETURN bot;
END;
$$;

-- duel_start_match_v2
CREATE OR REPLACE FUNCTION public.duel_start_match_v2(p_can_forfeit boolean DEFAULT false, p_lang text DEFAULT NULL)
RETURNS jsonb
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  v_lang text;
  prof public.duel_profiles;
  bot public.duel_bots;
  bot_accuracy numeric;
  opponent_trophies int;
  opponent jsonb;
  kind_plan text[];
  part text[];
  used text[] := '{}';
  r1 text[] := '{}';
  r2 text[];
  r3 text[];
  r4 text[] := '{}';
  tb_id text;
  subjects text[];
  k int;
  b1 jsonb;
  b2 jsonb;
  b3 jsonb;
  b4 jsonb;
  btb jsonb;
  option_bot jsonb;
  pick_options jsonb := '{}'::jsonb;
  payload_options jsonb := '[]'::jsonb;
  new_id uuid;
  forfeit int;
  -- Qui choisit sa matière en premier : une partie sur deux, c'est l'adversaire.
  me_first boolean := random() < 0.5;
  my_round int;
  mine_ids text[];
  mine_bot jsonb;
  theirs_ids text[];
  theirs_bot jsonb;
  mine_json jsonb;
  theirs_json jsonb;
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;

  prof := public.duel_ensure_profile(uid);
  PERFORM public.duel_resolve_stale(uid, interval '0 seconds');
  SELECT * INTO prof FROM public.duel_profiles WHERE user_id = uid FOR UPDATE;
  -- Bovary : les questions sont celles de la langue apprise (une réserve par langue).
  IF p_lang IS NOT NULL AND prof.lang IS DISTINCT FROM public.duel_supported_lang(p_lang) THEN
    UPDATE public.duel_profiles SET lang = public.duel_supported_lang(p_lang) WHERE user_id = uid
      RETURNING * INTO prof;
  END IF;
  v_lang := prof.lang;

  -- L'adversaire : jamais un des 150 derniers, ni un @ qui ressemble à ceux qu'on vient de croiser.
  bot := public.duel_pick_bot(prof.recent_bot_ids);
  IF bot.id IS NULL THEN
    RAISE EXCEPTION 'no_opponent';
  END IF;
  opponent_trophies := greatest(0, prof.trophies + round((random() * 2 - 1) * 60)::int);
  opponent := jsonb_build_object(
    'handle', bot.handle,
    'country_code', bot.country_code,
    -- Un adversaire sur dix n'a pas choisi d'avatar : ses initiales, comme un vrai compte neuf.
    -- Toujours les mêmes (selon le pseudo), pour qu'un adversaire recroisé ne change pas de tête.
    'avatar_id', CASE WHEN abs(hashtext(bot.handle)) % 10 = 0 THEN NULL ELSE bot.avatar_id END,
    'trophies', opponent_trophies,
    'league_position', public.duel_league_position(opponent_trophies)
  );

  IF prof.games < 3 THEN
    bot_accuracy := greatest(0.25, prof.accuracy - 0.28);
  ELSE
    -- L'avance laissée au joueur : large au début (environ 60 % de victoires), resserrée à
    -- mesure que les trophées montent (environ 52 % à partir de 1 500). Une série de victoires
    -- durcit un peu l'adversaire, une série de défaites l'adoucit davantage.
    bot_accuracy := prof.accuracy
      - (0.068 - 0.044 * least(1, prof.trophies / 1500.0))
      + 0.02 * least(prof.win_streak, 3)
      - 0.04 * least(prof.loss_streak, 3);
  END IF;
  bot_accuracy := greatest(0.20, least(0.95, bot_accuracy));

  -- Manche 1 (mixte), manche 4 (sprint) et question décisive d'abord : elles imposent leurs types.
  FOREACH kind_plan SLICE 1 IN ARRAY ARRAY[['mcq', '2'], ['true_false', '1'], ['portrait', '1'], ['slider', '1']] LOOP
    part := public.duel_pick_questions(v_lang, prof.level, prof.recent_question_ids, used, NULL, ARRAY[kind_plan[1]], kind_plan[2]::int);
    r1 := r1 || part;
    used := used || part;
  END LOOP;
  FOREACH kind_plan SLICE 1 IN ARRAY ARRAY[['mcq', '3'], ['true_false', '2']] LOOP
    part := public.duel_pick_questions(v_lang, prof.level, prof.recent_question_ids, used, NULL, ARRAY[kind_plan[1]], kind_plan[2]::int);
    r4 := r4 || part;
    used := used || part;
  END LOOP;
  part := public.duel_pick_questions(v_lang, prof.level, prof.recent_question_ids, used, NULL, ARRAY['slider'], 1);
  tb_id := part[1];
  used := used || part;
  r1 := public.duel_shuffle(r1);
  r4 := public.duel_shuffle(r4);

  -- Les matières : trois proposées au joueur, une choisie par l'adversaire. L'ordre des deux
  -- manches (2 et 3) est tiré au sort.
  SELECT array_agg(s.subject ORDER BY random()) INTO subjects
    FROM (SELECT DISTINCT q.subject FROM public.duel_questions q WHERE q.active AND q.lang = v_lang) s;
  IF coalesce(array_length(subjects, 1), 0) < 4 THEN
    RAISE EXCEPTION 'not_enough_questions';
  END IF;
  FOR k IN 1..4 LOOP
    part := public.duel_pick_questions(v_lang, prof.level, prof.recent_question_ids, used, subjects[k], NULL, 5);
    IF coalesce(array_length(part, 1), 0) < 5 THEN
      RAISE EXCEPTION 'not_enough_questions';
    END IF;
    used := used || part;
    option_bot := public.duel_bot_answers(part, bot_accuracy, prof.level, 1);
    IF k <= 3 THEN
      pick_options := pick_options || jsonb_build_object(subjects[k], jsonb_build_object('ids', to_jsonb(part), 'bot', option_bot));
      payload_options := payload_options || jsonb_build_array(jsonb_build_object(
        'subject', subjects[k],
        'questions', public.duel_questions_json(part, 1),
        'bot', option_bot));
      IF k = 1 THEN
        mine_ids := part;
        mine_bot := option_bot;
      END IF;
    ELSE
      theirs_ids := part;
      theirs_bot := option_bot;
    END IF;
  END LOOP;

  IF me_first THEN
    my_round := 2;
    r2 := mine_ids;
    b2 := mine_bot;
    r3 := theirs_ids;
    b3 := theirs_bot;
  ELSE
    my_round := 3;
    r2 := theirs_ids;
    b2 := theirs_bot;
    r3 := mine_ids;
    b3 := mine_bot;
  END IF;

  IF coalesce(array_length(r1, 1), 0) < 5 OR coalesce(array_length(r4, 1), 0) < 5 OR tb_id IS NULL THEN
    RAISE EXCEPTION 'not_enough_questions';
  END IF;

  b1 := public.duel_bot_answers(r1, bot_accuracy, prof.level, 1);
  b4 := public.duel_bot_answers(r4, bot_accuracy, prof.level, 0.6);
  btb := public.duel_bot_answers(ARRAY[tb_id], bot_accuracy, prof.level, 1) -> 0;

  -- Très rarement (une partie sur quarante, jamais dans les cinq premières), l'adversaire
  -- « se déconnecte » en cours de partie : après la question forfeit (entre la 6e et la 17e),
  -- le joueur gagne par déconnexion. Seulement pour une app qui sait le montrer.
  IF coalesce(p_can_forfeit, false) AND prof.games >= 5 AND random() < 0.025 THEN
    forfeit := 6 + floor(random() * 12)::int;
  END IF;

  -- La partie est enregistrée avec la première matière proposée ; duel_finish_match_v2 la
  -- remplace par celle que le joueur a réellement choisie (dans la manche my_round).
  INSERT INTO public.duel_matches (user_id, bot_id, opponent, question_ids, tiebreak_id, bot_script, trophies_before, rounds, forfeit_at)
  VALUES (uid, bot.id, opponent, r1 || r2 || r3 || r4, tb_id, b1 || b2 || b3 || b4 || jsonb_build_array(btb), prof.trophies,
    jsonb_build_object('pick', jsonb_build_object('round', my_round, 'options', pick_options)), forfeit)
  RETURNING id INTO new_id;

  UPDATE public.duel_profiles SET
    recent_bot_ids = (bot.id || recent_bot_ids)[1:150],
    updated_at = now()
  WHERE user_id = uid;

  mine_json := jsonb_build_object('number', my_round, 'kind', 'pick', 'picker', 'me', 'options', payload_options);
  theirs_json := jsonb_build_object('number', 5 - my_round, 'kind', 'pick', 'picker', 'opponent', 'subject', subjects[4],
    'questions', public.duel_questions_json(theirs_ids, 1), 'bot', theirs_bot);

  RETURN jsonb_build_object(
    'match_id', new_id,
    'opponent', opponent,
    'rounds', jsonb_build_array(
      jsonb_build_object('number', 1, 'kind', 'mixed', 'questions', public.duel_questions_json(r1, 1), 'bot', b1),
      CASE WHEN me_first THEN mine_json ELSE theirs_json END,
      CASE WHEN me_first THEN theirs_json ELSE mine_json END,
      jsonb_build_object('number', 4, 'kind', 'sprint', 'questions', public.duel_questions_json(r4, 0.6), 'bot', b4)
    ),
    'tiebreak', (SELECT public.duel_question_json(q) FROM public.duel_questions q WHERE q.id = tb_id),
    'tiebreak_bot', btb,
    'opponent_leaves_after', forfeit,
    'search_ms', 2600 + floor(random() * 3200)::int
  );
END;
$$;

-- duel_finish_match_v2
CREATE OR REPLACE FUNCTION public.duel_finish_match_v2(
  p_match_id uuid,
  p_answers jsonb DEFAULT '[]'::jsonb,
  p_abandoned boolean DEFAULT false,
  p_pick text DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  m public.duel_matches;
  option jsonb;
  ids text[];
  first_q int;
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;
  SELECT * INTO m FROM public.duel_matches WHERE id = p_match_id AND user_id = uid FOR UPDATE;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'match_not_found';
  END IF;

  IF m.status = 'active' AND m.rounds IS NOT NULL THEN
    option := m.rounds -> 'pick' -> 'options' -> p_pick;
    IF option IS NOT NULL THEN
      ids := ARRAY(SELECT jsonb_array_elements_text(option -> 'ids'));
      -- La première question de la manche où le joueur a choisi : 6 (manche 2) ou 11 (manche 3).
      first_q := CASE WHEN (m.rounds -> 'pick' ->> 'round') = '3' THEN 11 ELSE 6 END;
      UPDATE public.duel_matches SET
        question_ids = m.question_ids[1:first_q - 1] || ids || m.question_ids[first_q + 5:20],
        bot_script = (
          SELECT jsonb_agg(CASE WHEN t.ord BETWEEN first_q AND first_q + 4 THEN option -> 'bot' -> (t.ord - first_q)::int ELSE t.e END ORDER BY t.ord)
          FROM jsonb_array_elements(m.bot_script) WITH ORDINALITY AS t(e, ord)
        )
      WHERE id = m.id
      RETURNING * INTO m;
    END IF;
    -- Les questions réellement posées rejoignent les questions vues récemment.
    UPDATE public.duel_profiles SET
      recent_question_ids = ((m.question_ids || m.tiebreak_id) || recent_question_ids)[1:1500]
    WHERE user_id = uid;
  END IF;

  RETURN public.duel_finish_match(p_match_id, p_answers, p_abandoned);
END;
$$;

-- duel_viewer_lang
CREATE OR REPLACE FUNCTION public.duel_viewer_lang()
RETURNS text
LANGUAGE sql
STABLE
SET search_path TO 'public'
AS $$
  SELECT coalesce((SELECT dp.lang FROM public.duel_profiles dp WHERE dp.user_id = auth.uid()), 'en');
$$;

-- duel_set_language
CREATE OR REPLACE FUNCTION public.duel_set_language(p_lang text)
RETURNS text
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  wanted text := public.duel_supported_lang(p_lang);
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;
  PERFORM public.duel_ensure_profile(uid);
  UPDATE public.duel_profiles SET lang = wanted WHERE user_id = uid AND lang IS DISTINCT FROM wanted;
  RETURN wanted;
END;
$$;

-- send_friend_request
CREATE OR REPLACE FUNCTION public.send_friend_request(target_handle text)
RETURNS text
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO 'public'
AS $$
DECLARE
  uid uuid := auth.uid();
  cleaned text;
  receiver uuid;
  a uuid;
  b uuid;
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;

  cleaned := lower(btrim(coalesce(target_handle, '')));
  cleaned := regexp_replace(cleaned, '^@+', '');
  cleaned := regexp_replace(cleaned, '[^a-z0-9]', '', 'g');

  IF cleaned = '' THEN
    RAISE EXCEPTION 'invalid_handle';
  END IF;

  SELECT p.user_id INTO receiver FROM public.friend_handles p WHERE p.handle = cleaned;

  IF receiver IS NULL THEN
    -- Un adversaire de duel : la demande « part », personne ne la reçoit.
    IF EXISTS (SELECT 1 FROM public.duel_bots d WHERE d.handle = cleaned) THEN
      RETURN 'sent';
    END IF;
    RAISE EXCEPTION 'user_not_found';
  END IF;

  IF receiver = uid THEN
    RAISE EXCEPTION 'cannot_add_self';
  END IF;

  IF public.are_friends(uid, receiver) THEN
    RAISE EXCEPTION 'already_friends';
  END IF;

  -- Reverse pending request already exists -> accept it immediately (mutual add).
  IF EXISTS (
    SELECT 1 FROM public.friend_requests r
    WHERE r.sender_id = receiver AND r.receiver_id = uid AND r.status = 'pending'
  ) THEN
    a := LEAST(uid, receiver);
    b := GREATEST(uid, receiver);
    INSERT INTO public.friendships (user_id, friend_id)
    VALUES (a, b)
    ON CONFLICT (user_id, friend_id) DO NOTHING;

    UPDATE public.friend_requests
    SET status = 'accepted', responded_at = now()
    WHERE sender_id = receiver AND receiver_id = uid AND status = 'pending';

    RETURN 'accepted';
  END IF;

  -- Existing outgoing pending request -> nothing to do.
  IF EXISTS (
    SELECT 1 FROM public.friend_requests r
    WHERE r.sender_id = uid AND r.receiver_id = receiver AND r.status = 'pending'
  ) THEN
    RAISE EXCEPTION 'request_already_sent';
  END IF;

  INSERT INTO public.friend_requests (sender_id, receiver_id, status, created_at, responded_at)
  VALUES (uid, receiver, 'pending', now(), NULL)
  ON CONFLICT (sender_id, receiver_id)
  DO UPDATE SET status = 'pending', created_at = now(), responded_at = NULL;

  RETURN 'sent';
END;
$$;

-- duel_friend_pick
create or replace function public.duel_friend_pick(p_match uuid, p_round integer, p_subject text)
returns jsonb
language plpgsql
security definer
set search_path to 'public'
as $function$
declare
  uid uuid := auth.uid();
  m public.duel_friend_matches;
  ids text[];
  slot int;
begin
  if uid is null then
    raise exception 'not_authenticated';
  end if;
  if not exists (
    select 1 from public.duel_friend_matches x
    where x.id = p_match and uid in (x.player_a, x.player_b)
  ) then
    raise exception 'match_not_found';
  end if;

  m := public.duel_friend_advance(p_match);
  slot := (p_round - 1) * 5;

  if m.status = 'active'
     and m.round_options is not null
     and p_round in (2, 3)
     and uid = (case when p_round = 2 then m.player_a else m.player_b end)
     and not (m.picks ? p_round::text)
     and m.current_index = slot
     and now() < m.question_started_at
     and m.round_options -> p_round::text -> 'options' ? p_subject
  then
    ids := array(select jsonb_array_elements_text(m.round_options -> p_round::text -> 'options' -> p_subject));
    update public.duel_friend_matches set
      question_ids = question_ids[1:slot] || ids || question_ids[slot + 6:20],
      picks = picks || jsonb_build_object(p_round::text, p_subject),
      -- La matière est choisie : la manche démarre sans attendre la fin du délai de choix.
      question_started_at = least(question_started_at, clock_timestamp() + interval '2600 milliseconds')
    where id = p_match
    returning * into m;
    -- La matière choisie remplace celle par défaut : ses cinq questions entrent aussi dans
    -- la mémoire des deux joueurs, sinon la partie suivante pouvait les reposer.
    update public.duel_profiles set
      recent_question_ids = (ids || recent_question_ids)[1:1500]
    where user_id in (m.player_a, m.player_b);
  end if;

  return public.duel_friend_state_json(m, uid);
end;
$function$;


-- MARK: - Who may call what

-- Every function above is closed to clients, then the ones the app calls are opened to
-- signed-in members (Bovary's anonymous accounts are signed in).
DO $$
DECLARE
  f record;
  rpc_names text[] := ARRAY[
    'duel_home', 'duel_start_match_v2', 'duel_finish_match_v2', 'duel_finish_match',
    'duel_friends_leaderboard', 'duel_ping', 'duel_go_offline', 'duel_invite_friend',
    'duel_invite_status', 'duel_invite_cancel', 'duel_invite_respond', 'duel_friend_state',
    'duel_friend_answer', 'duel_friend_leave', 'duel_friend_pick', 'duel_set_language',
    'duel_friends_presence', 'friend_profile', 'friend_my_handle', 'friend_report_stats',
    'friends_leaderboard', 'send_friend_request', 'respond_friend_request', 'cancel_friend_request',
    'pending_friend_requests', 'outgoing_pending_handles', 'remove_friend', 'add_friend_by_handle',
    'update_my_handle'];
  all_names text[] := ARRAY[
    'random_handle_base', 'normalize_handle_base', 'allocate_unique_handle', 'handle_is_allowed',
    'are_friends', 'friend_ensure_handle', 'duel_league_position', 'duel_time_limit_ms',
    'duel_trophy_delta', 'duel_bot_answer', 'duel_bot_answers', 'duel_profile_json',
    'duel_ensure_profile', 'duel_match_result_json', 'duel_resolve_stale', 'duel_apply_result',
    'duel_is_online', 'duel_can_challenge', 'duel_friend_reveal_ms', 'duel_player_card',
    'duel_friend_advance', 'duel_friend_state_json', 'duel_friend_start_json',
    'duel_round_time_limit_ms', 'duel_shuffle', 'duel_questions_json', 'duel_question_json',
    'duel_round_options_json', 'duel_pick_questions', 'duel_bot_stem', 'duel_pick_bot',
    'duel_supported_lang', 'duel_viewer_lang'];
BEGIN
  FOR f IN
    SELECT p.oid::regprocedure AS sig, p.proname
    FROM pg_proc p JOIN pg_namespace n ON n.oid = p.pronamespace
    WHERE n.nspname = 'public' AND p.proname = ANY (rpc_names || all_names)
  LOOP
    EXECUTE format('REVOKE ALL ON FUNCTION %s FROM PUBLIC, anon, authenticated', f.sig);
    IF f.proname = ANY (rpc_names) THEN
      EXECUTE format('GRANT EXECUTE ON FUNCTION %s TO authenticated', f.sig);
    END IF;
  END LOOP;
END;
$$;
