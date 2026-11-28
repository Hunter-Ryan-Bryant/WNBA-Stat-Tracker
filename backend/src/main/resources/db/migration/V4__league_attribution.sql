-- Credit for a league's data source, shown wherever its stats appear (e.g. the site footer).
-- Open data licences such as CC BY require it; it lives with the league because each league
-- can come from a different source.
ALTER TABLE league
    ADD COLUMN attribution     varchar(300),
    ADD COLUMN attribution_url varchar(300) CHECK (attribution_url ~ '^https?://');
