-- Images that cannot be converted must not block the processing of all others
ALTER TABLE public.v3__recipe__file
    ADD COLUMN failed_attempts integer DEFAULT 0 NOT NULL;

COMMENT ON COLUMN public.v3__recipe__file.failed_attempts IS 'How often generating the thumbnails failed. Reset by the files job.';

ALTER TABLE public.v3__recipe_draft__file
    ADD COLUMN failed_attempts integer DEFAULT 0 NOT NULL;

COMMENT ON COLUMN public.v3__recipe_draft__file.failed_attempts IS 'How often generating the thumbnails failed. Reset by the files job.';
