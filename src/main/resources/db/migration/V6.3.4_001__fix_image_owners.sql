-- Images are deleted together with their owner. Those of transferred recipes and those added by an
-- admin belonged to another account than their recipe or draft.
UPDATE public.v3__recipe__file f
SET owned_by = r.owned_by
FROM public.v3__recipe r
WHERE f.recipe_id = r.id
  AND f.owned_by <> r.owned_by;

UPDATE public.v3__recipe_draft__file f
SET owned_by = d.owned_by
FROM public.v3__recipe_draft d
WHERE f.recipe_draft_id = d.id
  AND f.owned_by <> d.owned_by;
