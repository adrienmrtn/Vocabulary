-- Chinese (Simplified) and Korean join the languages Bovary teaches. Replacing the
-- function keeps its privileges (closed to clients by 20261221220000).
-- The question pool for both is uploaded by scripts/duel_questions.py once their
-- catalogues exist; until then the pool falls back to English.
CREATE OR REPLACE FUNCTION public.duel_supported_lang(p_lang text)
RETURNS text
LANGUAGE sql
IMMUTABLE
SET search_path TO 'public'
AS $$
  SELECT CASE WHEN p_lang = ANY (ARRAY['en', 'fr', 'es', 'de', 'pt-BR', 'pt-PT', 'it', 'tr', 'pl', 'ro', 'nl', 'el', 'sv', 'hu', 'cs', 'da', 'nb', 'ru', 'hr', 'sl', 'sk', 'ar', 'he', 'fi', 'ja', 'zh-Hans', 'ko'])
    THEN p_lang ELSE 'en' END;
$$;
