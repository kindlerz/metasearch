-- Standard Ebooks rows without a source_id are invisible to the sync and would stay as duplicates forever.
-- They exist if the old nightly indexer re-inserted the library after V5. The seed and the next sync re-create them.
DELETE FROM book WHERE provider = 'STANDARD_EBOOKS' AND source_id IS NULL;
