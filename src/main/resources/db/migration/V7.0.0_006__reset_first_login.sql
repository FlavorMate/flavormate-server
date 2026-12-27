-- The value was never changed. It is unknown who has logged in before, so all existing accounts
-- count as if they had.
UPDATE public.v3__account
SET first_login = false;
