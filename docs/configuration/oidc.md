# OpenID Connect

Users can log in with an identity provider such as Authentik or Google. The provider must support the authorization code
flow with **PKCE**.

## Add a provider

1. Create an application at your provider with the redirect address `flavormate://oauth`.
2. Add the provider to your configuration. Providers are numbered, starting at `0`.

    ```bash title=".env"
    FLAVORMATE_AUTH_OIDC[0]_NAME=Authentik
    FLAVORMATE_AUTH_OIDC[0]_ID=authentik
    FLAVORMATE_AUTH_OIDC[0]_URL=https://auth.example.com/application/o/flavormate/
    FLAVORMATE_AUTH_OIDC[0]_CLIENT_ID=my-client-id
    ```

3. Restart the server.

| Variable                                        | Required | Description                                                        |
|-------------------------------------------------|----------|--------------------------------------------------------------------|
| `FLAVORMATE_AUTH_OIDC[n]_NAME`                  | Yes      | Name shown on the login page                                       |
| `FLAVORMATE_AUTH_OIDC[n]_ID`                    | Yes      | Short identifier                                                   |
| `FLAVORMATE_AUTH_OIDC[n]_URL`                   | Yes      | OpenID address of the provider                                     |
| `FLAVORMATE_AUTH_OIDC[n]_CLIENT_ID`             | Yes      | Client ID                                                          |
| `FLAVORMATE_AUTH_OIDC[n]_CLIENT_SECRET`         | -        | Client secret, if your provider needs one                          |
| `FLAVORMATE_AUTH_OIDC[n]_ICON`                  | -        | Icon file, relative to `FLAVORMATE_PATHS_PROVIDERS`                |
| `FLAVORMATE_AUTH_OIDC[n]_REDIRECT_URI_OVERRIDE` | -        | `true` to use an `https` redirect address, see below               |

The server contacts each provider while it starts, so a provider must be reachable at that moment. Providers removed from
the configuration are disabled.

## Providers that accept only `https` redirects

Some providers, Google among them, reject `flavormate://oauth`. Set `REDIRECT_URI_OVERRIDE` to `true` for them and
register this redirect address instead, using your own server address:

```text
https://flavormate.example.com/v3/oidc2/mobile-redirect
```

That address forwards the login to the app.

## Linking accounts

Logging in with a provider does not create an account. A user needs an existing FlavorMate account and links it once, by
entering its username and password after the first login with the provider. From then on, the provider login is enough.
