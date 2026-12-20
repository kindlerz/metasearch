-- The old nightly indexer may have re-inserted the Standard Ebooks library without source_id after V5.
-- Repeat V5's backfill so those rows keep their ids, then drop the rows that still have none: the sync can't see
-- them, so they would stay as duplicates forever. The seed and the next sync re-create them.
UPDATE IGNORE book SET source_id = SUBSTRING_INDEX(html_url, '/text/', 1)
WHERE provider = 'STANDARD_EBOOKS' AND source_id IS NULL AND html_url LIKE 'https://standardebooks.org/ebooks/%/text/%';

DELETE FROM book WHERE provider = 'STANDARD_EBOOKS' AND source_id IS NULL;
