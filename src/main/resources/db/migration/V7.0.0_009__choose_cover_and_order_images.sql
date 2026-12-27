-- Images get a position. Existing ones keep the order they were shown in, from the oldest to the newest
ALTER TABLE public.v3__recipe__file
    ADD COLUMN index integer DEFAULT 0 NOT NULL;

UPDATE public.v3__recipe__file f
SET index = sorted.index
FROM (SELECT id, row_number() OVER (PARTITION BY recipe_id ORDER BY created_on, id) - 1 AS index
      FROM public.v3__recipe__file) sorted
WHERE sorted.id = f.id;

ALTER TABLE public.v3__recipe_draft__file
    ADD COLUMN index integer DEFAULT 0 NOT NULL;

UPDATE public.v3__recipe_draft__file f
SET index = sorted.index
FROM (SELECT id, row_number() OVER (PARTITION BY recipe_draft_id ORDER BY created_on, id) - 1 AS index
      FROM public.v3__recipe_draft__file) sorted
WHERE sorted.id = f.id;

-- Covers are chosen by the user or, as before, automatically
ALTER TABLE public.v3__recipe
    ADD COLUMN cover_chosen boolean DEFAULT false NOT NULL;

COMMENT ON COLUMN public.v3__recipe.cover_chosen IS 'Whether the user chose cover_file. Otherwise it is the newest image.';

ALTER TABLE public.v3__recipe_draft
    ADD COLUMN cover_file text,
    ADD CONSTRAINT cover_file__fk
        FOREIGN KEY (cover_file)
            REFERENCES public.v3__recipe_draft__file (id)
            ON DELETE SET NULL;

COMMENT ON COLUMN public.v3__recipe_draft.cover_file IS 'The cover chosen by the user. Empty if it is selected automatically.';
