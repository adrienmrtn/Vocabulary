-- Bulgarian, Estonian, Latvian and Lithuanian join the languages Bovary teaches. Nothing to
-- change in duel_supported_lang: a language plays in its own pool as soon as it has 300 active
-- questions (scripts/duel_questions.py), and in English until then.
-- Their opponents come from their own countries.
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
    WHEN 'bg' THEN ARRAY['BG']
    WHEN 'et' THEN ARRAY['EE']
    WHEN 'lv' THEN ARRAY['LV']
    WHEN 'lt' THEN ARRAY['LT']
    WHEN 'ja' THEN ARRAY['JP']
    WHEN 'zh' THEN ARRAY['CN', 'TW', 'HK', 'SG']
    WHEN 'zh-Hans' THEN ARRAY['CN', 'SG']
    WHEN 'zh-Hant' THEN ARRAY['TW', 'HK']
    WHEN 'ko' THEN ARRAY['KR']
    ELSE '{}'::text[]
  END;
$$;
