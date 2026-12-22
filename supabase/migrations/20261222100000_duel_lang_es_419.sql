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

-- Its opponents come from Latin America.
CREATE OR REPLACE FUNCTION public.duel_lang_countries(p_lang text)
RETURNS text[]
LANGUAGE sql
IMMUTABLE
SET search_path TO 'public'
AS $$
  SELECT CASE p_lang
    WHEN 'en' THEN ARRAY['US', 'GB', 'CA', 'AU', 'IE', 'NZ', 'IN', 'ZA', 'NG', 'KE', 'PH', 'SG', 'GH']
    WHEN 'fr' THEN ARRAY['FR', 'BE', 'CH', 'CA', 'SN', 'MA']
    WHEN 'es' THEN ARRAY['ES', 'MX', 'AR', 'CO', 'CL', 'PE']
    WHEN 'es-419' THEN ARRAY['MX', 'AR', 'CO', 'CL', 'PE']
    WHEN 'de' THEN ARRAY['DE', 'AT', 'CH']
    WHEN 'pt-BR' THEN ARRAY['BR']
    WHEN 'pt-PT' THEN ARRAY['PT']
    WHEN 'it' THEN ARRAY['IT', 'CH']
    WHEN 'tr' THEN ARRAY['TR']
    WHEN 'pl' THEN ARRAY['PL']
    WHEN 'ro' THEN ARRAY['RO']
    WHEN 'nl' THEN ARRAY['NL', 'BE']
    WHEN 'el' THEN ARRAY['GR']
    WHEN 'sv' THEN ARRAY['SE', 'FI']
    WHEN 'hu' THEN ARRAY['HU']
    WHEN 'cs' THEN ARRAY['CZ']
    WHEN 'sk' THEN ARRAY['CZ']
    WHEN 'da' THEN ARRAY['DK']
    WHEN 'nb' THEN ARRAY['NO']
    WHEN 'ru' THEN ARRAY['UA']
    WHEN 'hr' THEN ARRAY['HR', 'RS']
    WHEN 'sl' THEN ARRAY['HR', 'AT']
    WHEN 'ar' THEN ARRAY['EG', 'SA', 'AE', 'MA', 'LB']
    WHEN 'he' THEN ARRAY['IL']
    WHEN 'fi' THEN ARRAY['FI']
    WHEN 'ja' THEN ARRAY['JP']
    WHEN 'zh' THEN ARRAY['CN', 'TW', 'HK', 'SG']
    WHEN 'zh-Hans' THEN ARRAY['CN', 'SG']
    WHEN 'zh-Hant' THEN ARRAY['TW', 'HK']
    WHEN 'ko' THEN ARRAY['KR']
    ELSE '{}'::text[]
  END;
$$;
