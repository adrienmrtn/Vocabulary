-- Traditional Chinese (zh-Hant) joins the languages Bovary teaches. It plays in its own pool as
-- soon as it has 300 active questions (supabase/duel_data/zh_hant_*.sql), and until then in the
-- simplified one rather than in English. Its opponents already come from Taiwan and Hong Kong.
-- Replacing the function keeps its privileges (closed to clients).
CREATE OR REPLACE FUNCTION public.duel_supported_lang(p_lang text)
RETURNS text
LANGUAGE sql
STABLE
SET search_path TO 'public'
AS $$
  SELECT CASE
    WHEN p_lang IS NOT NULL AND (
      p_lang = ANY (ARRAY['en', 'fr', 'es', 'de', 'pt-BR', 'pt-PT', 'it', 'tr', 'pl', 'ro', 'nl', 'el', 'sv',
                          'hu', 'cs', 'da', 'nb', 'ru', 'hr', 'sl', 'sk', 'ar', 'he', 'fi', 'ja'])
      OR (SELECT count(*) FROM (SELECT 1 FROM public.duel_questions q
                                WHERE q.active AND q.lang = p_lang LIMIT 300) c) >= 300)
    THEN p_lang
    WHEN p_lang = 'es-419' THEN 'es'
    WHEN p_lang = 'zh-Hant' THEN 'zh-Hans'
    ELSE 'en' END;
$$;

-- The gap questions in Chinese hid the whole line ("＿＿＿" for a question). They are switched off
-- here; supabase/duel_data/zh_hans_*.sql, sent after this file, brings the corrected ones.
UPDATE public.duel_questions SET active = false
WHERE lang = 'zh-Hans' AND subject IN ('q_gap', 's_gap');
