-- Fictional records for local development and future retrieval examples.
INSERT INTO announcements (slug, title, body, published_at, expires_at) VALUES
    ('sample-aurora-exports', 'Aurora now supports scheduled exports',
     'Starting November 16, 2026, admins can schedule weekly CSV exports from Reports > Exports.',
     '2026-11-16 09:00:00+00', NULL),
    ('sample-aurora-maintenance', 'December maintenance window',
     'Aurora report exports will pause from 02:00 to 03:00 UTC on December 20, 2026. Pending exports will resume automatically.',
     '2026-12-01 09:00:00+00', '2026-12-20 03:00:00+00');

INSERT INTO release_notes (product, version, title, body, released_on) VALUES
    ('Aurora Demo', '1.4.0', 'Scheduled CSV exports',
     'Added weekly export scheduling and email delivery for completed CSV reports.', '2026-11-16'),
    ('Aurora Demo', '1.4.1', 'Export retry fix',
     'Fixed a bug that caused some exports to fail when temporary storage was unavailable. Exports now retry up to three times.', '2026-12-04');

INSERT INTO faqs (slug, category, question, answer, updated_at) VALUES
    ('sample-aurora-schedule-export', 'Exports', 'How do I schedule a weekly CSV export?',
     'Open Reports > Exports, choose Schedule export, select Weekly, and save the schedule. This requires the admin role.',
     '2026-11-16 09:00:00+00'),
    ('sample-aurora-find-export', 'Exports', 'Where can I download completed reports?',
     'Go to Reports > Exports > History and choose Download beside a completed report. Completed files are retained for 30 days.',
     '2026-12-04 09:00:00+00');
