UPDATE simubank.users
SET deletion_scheduled_at = deletion_requested_at + INTERVAL '720 hours',
    version = version + 1
WHERE status = 'DELETION_SCHEDULED'
  AND deletion_scheduled_at = deletion_requested_at + INTERVAL '2160 hours';
