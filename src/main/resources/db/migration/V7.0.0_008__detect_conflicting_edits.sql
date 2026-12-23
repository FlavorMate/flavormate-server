-- Publishing a draft must not silently overwrite what somebody else published in the meantime
ALTER TABLE public.v3__recipe
    ADD COLUMN revision bigint DEFAULT 0 NOT NULL;

COMMENT ON COLUMN public.v3__recipe.revision IS 'How often a draft of the recipe was published. Unlike version, it ignores other changes.';

ALTER TABLE public.v3__story
    ADD COLUMN revision bigint DEFAULT 0 NOT NULL;

COMMENT ON COLUMN public.v3__story.revision IS 'How often a draft of the story was published. Unlike version, it ignores other changes.';

ALTER TABLE public.v3__recipe_draft
    ADD COLUMN origin_revision bigint;

COMMENT ON COLUMN public.v3__recipe_draft.origin_revision IS 'Revision of the recipe when the draft was created. Not checked if empty.';

ALTER TABLE public.v3__story_draft
    ADD COLUMN origin_revision bigint;

COMMENT ON COLUMN public.v3__story_draft.origin_revision IS 'Revision of the story when the draft was created. Not checked if empty.';
