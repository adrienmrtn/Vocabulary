-- Latin American Spanish (es-419) joins the languages Bovary teaches. Until its own question
-- pool is uploaded (scripts/duel_questions.py, LANGS includes es-419), its members play in
-- Spain's Spanish pool rather than in English. Same rule as 20261222090000 otherwise: a
-- language plays in its own pool as soon as it has 300 active questions.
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
    ELSE 'en' END;
$$;
