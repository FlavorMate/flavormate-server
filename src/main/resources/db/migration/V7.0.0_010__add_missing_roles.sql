-- Until now, the server added missing roles on every start. Admins can take them away from now on, so this happens only
-- once more.
INSERT INTO public.v3__account__role (account_id, role_id)
SELECT a.id, r.id
FROM public.v3__account a
         CROSS JOIN public.v3__role r
WHERE r.value IN ('Import', 'Export')
  AND NOT EXISTS (SELECT 1 FROM public.v3__account__role ar WHERE ar.account_id = a.id AND ar.role_id = r.id);
