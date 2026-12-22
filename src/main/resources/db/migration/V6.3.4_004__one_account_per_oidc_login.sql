-- A login of a provider could be linked to several accounts, and it was undefined which one was used.
-- The first link stays.
DELETE
FROM public.v3__ext__auth__oidc_mapping m
    USING public.v3__ext__auth__oidc_mapping first
WHERE m.provider_id = first.provider_id
  AND m.subject = first.subject
  AND (m.created_on, m.id) > (first.created_on, first.id);

ALTER TABLE public.v3__ext__auth__oidc_mapping
    DROP CONSTRAINT v3__ext__auth__oidc_mapping__unique,
    ADD CONSTRAINT v3__ext__auth__oidc_mapping__unique
        UNIQUE (provider_id, subject);
