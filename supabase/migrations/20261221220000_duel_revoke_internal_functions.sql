-- The internal duel and friend functions are still executable by anon and authenticated
-- on the project (checked 2026-12-21: POST /rest/v1/rpc/duel_time_limit_ms answers to the
-- publishable key alone). Re-applies the closing of 20261221130000_duels_friends.sql: every
-- function closed to clients, then only the RPCs the app calls opened to signed-in members.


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
    'friend_profile', 'friend_my_handle', 'friend_report_stats',
    'friends_leaderboard', 'send_friend_request', 'respond_friend_request', 'cancel_friend_request',
    'pending_friend_requests', 'outgoing_pending_handles', 'remove_friend',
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
