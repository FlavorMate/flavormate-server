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

!!! warning "A provider that cannot be reached prevents the start"

    The server contacts each provider while it starts and stops with an error if one does not answer. With the
    [Docker setup](../installation/docker.md), it is restarted until the provider is available again. A running server
    keeps running.

    The certificate of the provider must be trusted, too. See [Private certificates](certificates.md) if you use your own
    authority.

Providers removed from the configuration are disabled.

## Example: Keycloak

In your realm, create a client with these settings:

| Setting                 | Value                                                                     |
|-------------------------|---------------------------------------------------------------------------|
| Client type             | OpenID Connect                                                            |
| Client ID               | `flavormate`                                                              |
| Client authentication   | On, if you want to use a client secret                                    |
| Authentication flow     | Only *Standard flow*                                                      |
| PKCE method             | `S256`                                                                    |
| Valid redirect URIs     | `flavormate://oauth`                                                      |

```bash title=".env"
FLAVORMATE_AUTH_OIDC[0]_NAME=Keycloak
FLAVORMATE_AUTH_OIDC[0]_ID=keycloak
FLAVORMATE_AUTH_OIDC[0]_URL=https://auth.example.com/realms/<realm>
FLAVORMATE_AUTH_OIDC[0]_CLIENT_ID=flavormate
# From the tab "Credentials", only with client authentication
FLAVORMATE_AUTH_OIDC[0]_CLIENT_SECRET=<secret>
```

## Show an icon

`ICON` is the name of an image in the folder `FLAVORMATE_PATHS_PROVIDERS`, or its path in there, such as `icons/keycloak.png`. With the Docker setup, that folder has to be
mounted:

1. Put the image into `data/backend/providers`, for example as `keycloak.png`. It is then part of the
   [backup](../administration/backup.md).
2. Add the folder to the volumes of the backend:

    ```yaml title="docker-compose.yaml"
          - ./data/backend/providers:/opt/providers:ro
    ```

3. Add both settings and run `docker compose up -d`:

    ```bash title=".env"
    FLAVORMATE_PATHS_PROVIDERS=/opt/providers
    FLAVORMATE_AUTH_OIDC[0]_ICON=keycloak.png
    ```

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
