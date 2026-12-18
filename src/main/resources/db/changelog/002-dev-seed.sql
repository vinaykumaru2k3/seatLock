--liquibase formatted sql

-- Demo data for local development only. "context:dev" keeps it out of tests and production.

--changeset vinaykumar:002-seed-venues context:dev
INSERT INTO venues (name, city) VALUES
    ('City Hall', 'Pune'),
    ('Riverside Arena', 'Mumbai'),
    ('Garden Theatre', 'Bengaluru');
--rollback DELETE FROM venues WHERE name IN ('City Hall', 'Riverside Arena', 'Garden Theatre');

--changeset vinaykumar:002-seed-events context:dev
INSERT INTO events (venue_id, name, starts_at, status, currency)
SELECT v.id, e.name, e.starts_at::timestamptz, e.status, 'INR'
FROM (VALUES
    ('City Hall',       'Jazz Night',        '2027-01-15T13:30:00Z', 'ON_SALE'),
    ('City Hall',       'Classical Evening', '2027-02-05T14:00:00Z', 'ON_SALE'),
    ('Riverside Arena', 'Rock Festival',     '2027-01-22T12:00:00Z', 'ON_SALE'),
    ('Riverside Arena', 'Cancelled Gig',     '2027-01-29T15:00:00Z', 'CANCELLED'),
    ('Garden Theatre',  'Comedy Hour',       '2027-03-10T14:30:00Z', 'ON_SALE'),
    ('Garden Theatre',  'Unannounced Show',  '2027-04-01T14:30:00Z', 'DRAFT')
) AS e(venue, name, starts_at, status)
JOIN venues v ON v.name = e.venue
ORDER BY e.starts_at;
--rollback DELETE FROM events WHERE name IN ('Jazz Night', 'Classical Evening', 'Rock Festival', 'Cancelled Gig', 'Comedy Hour', 'Unannounced Show');

--changeset vinaykumar:002-seed-seats context:dev
-- Every event gets 2 sections x 5 rows (A-E) x 10 seats = 100 seats. Stalls cost more than Balcony.
-- ids are handed out in ORDER BY order, and the seat API returns seats by id, so this order matters.
-- Every ORDER BY name is qualified (row_no.n, seat_no.n): a bare "n" would mean the OUTPUT column
-- n::text, and sort seats as text: 1, 10, 2, 3 ...
INSERT INTO seats (event_id, section, row_label, seat_number, price_cents)
SELECT ev.id, s.section, chr(64 + row_no.n), seat_no.n::text, s.price_cents
FROM events ev
CROSS JOIN (VALUES (1, 'Stalls', 150000), (2, 'Balcony', 80000)) AS s(position, section, price_cents)
CROSS JOIN generate_series(1, 5) AS row_no(n)
CROSS JOIN generate_series(1, 10) AS seat_no(n)
ORDER BY ev.id, s.position, row_no.n, seat_no.n;
--rollback DELETE FROM seats WHERE event_id IN (SELECT id FROM events WHERE name IN ('Jazz Night', 'Classical Evening', 'Rock Festival', 'Cancelled Gig', 'Comedy Hour', 'Unannounced Show'));
