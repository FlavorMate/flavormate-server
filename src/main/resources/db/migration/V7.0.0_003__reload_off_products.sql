-- Most products could not be loaded and were never tried again. The others lack values of 0 and were
-- loaded from the test server of Open Food Facts. They keep their old values until they are loaded.
UPDATE public.v3__ext__off__product
SET state = 'New'
WHERE state <> 'New';
