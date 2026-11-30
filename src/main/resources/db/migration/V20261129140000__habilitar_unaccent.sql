-- Busca de locais por nome sem diferenciar acentos (spec gestao-de-locais: GLOC-22).
-- Fica no schema extensions, como o PostGIS (AD-017); o search_path da aplicacao ja o inclui.
CREATE EXTENSION IF NOT EXISTS unaccent WITH SCHEMA extensions;

INSERT INTO public.migracao (nome) VALUES ('V20261129140000__habilitar_unaccent');
