-- виконується після того, як Hibernate створив таблиці
-- PostGIS і просторова колонка для підрозділів
CREATE EXTENSION IF NOT EXISTS postgis;

ALTER TABLE military_unit
    ADD COLUMN IF NOT EXISTS geom geography(Point, 4326)
    GENERATED ALWAYS AS (ST_SetSRID(ST_MakePoint(lon, lat), 4326)::geography) STORED;

CREATE INDEX IF NOT EXISTS idx_military_unit_geom ON military_unit USING GIST (geom);
