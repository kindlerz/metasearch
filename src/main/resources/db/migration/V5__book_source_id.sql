ALTER TABLE book
    ADD source_id VARCHAR(512) DEFAULT NULL AFTER id,
    ADD source_hash CHAR(64) DEFAULT NULL AFTER source_id,
    MODIFY title VARCHAR(512) NOT NULL;

UPDATE book SET source_id = SUBSTRING_INDEX(html_url, '/text/', 1)
WHERE provider = 'STANDARD_EBOOKS' AND html_url LIKE 'https://standardebooks.org/ebooks/%/text/%';

CREATE UNIQUE INDEX uk_book_provider_source_id ON book (provider, source_id);
