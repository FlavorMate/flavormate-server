# Environment variables

The server is configured with environment variables. It also reads them from a `.env` file in the directory it is started
in. Changes take effect after a restart.

Remove variables you do not need, or put a `#` in front of them. If one is there without a value, for example
`FLAVORMATE_FEATURE_SHARE=`, the server may not start and reports `is defined as the empty String`.

## Server

| Variable                                 | Required | Default | Description                                                             |
|------------------------------------------|----------|---------|-------------------------------------------------------------------------|
| `FLAVORMATE_SERVER_URL`                  | Yes      | -       | Public address of the server, e.g. `https://flavormate.example.com`     |
| `FLAVORMATE_SERVER_PORT`                 | -        | `8080`  | Port the server listens on                                              |
| `FLAVORMATE_SERVER_PATH`                 | -        | `/`     | Path prefix of the API, e.g. `/api`. See the note below                 |
| `FLAVORMATE_SERVER_CORS_ALLOWED_ORIGINS` | -        | -       | Comma-separated list of origins allowed to call the API, `*` for all    |
| `FLAVORMATE_SERVER_MAX_BODY_SIZE`        | -        | `1G`    | Largest accepted request, which limits image uploads and import files   |

!!! warning "`FLAVORMATE_SERVER_PATH` is a build-time setting"

    The path is fixed when the server is built. Setting it only at runtime does not move the API, so the published
    Docker image and JAR always serve it from `/`. To use a prefix, set the variable while
    [building the server yourself](../development/setup.md#build-an-artifact), or let your reverse proxy strip the
    prefix.

## General

| Variable                                         | Required | Default | Description                                            |
|--------------------------------------------------|----------|---------|--------------------------------------------------------|
| `FLAVORMATE_GENERAL_ADMIN_DISPLAY_NAME`          | Yes      | -       | Display name of the first admin account                |
| `FLAVORMATE_GENERAL_ADMIN_USERNAME`              | Yes      | -       | Its username                                           |
| `FLAVORMATE_GENERAL_ADMIN_PASSWORD`              | Yes      | -       | Its password. It is not checked, so choose a strong one |
| `FLAVORMATE_GENERAL_ADMIN_EMAIL`                 | Yes      | -       | Its email address                                      |
| `FLAVORMATE_GENERAL_HIGHLIGHTS_DAYS_TO_GENERATE` | -        | `14`    | Number of days for which recipes of the day are kept   |

The admin account is created only if the database has no accounts yet. Changing these values later does not change the
existing account.

## Database

| Variable                       | Required | Default | Description                                                  |
|--------------------------------|----------|---------|--------------------------------------------------------------|
| `FLAVORMATE_DB_HOST`           | Yes      | -       | Host name                                                    |
| `FLAVORMATE_DB_PORT`           | -        | `5432`  | Port                                                         |
| `FLAVORMATE_DB_DATABASE`       | Yes      | -       | Database name                                                |
| `FLAVORMATE_DB_USER`           | Yes      | -       | User                                                         |
| `FLAVORMATE_DB_PASSWORD`       | Yes      | -       | Password                                                     |
| `FLAVORMATE_DB_ENCRYPTION_KEY` | Yes      | -       | Base64-encoded 256-bit AES key that encrypts sensitive values |

Create the encryption key once with `openssl rand -base64 32` and keep it. Values encrypted with it, currently the client
secrets of OIDC providers and all short links, cannot be read with a different key. Links that were shared before stop
working then.

## Paths

| Variable                     | Required | Default                         | Description                                      |
|------------------------------|----------|---------------------------------|--------------------------------------------------|
| `FLAVORMATE_PATHS_FILES`     | -        | `${HOME}/.flavormate/files`     | Folder for recipe images and avatars             |
| `FLAVORMATE_PATHS_PROVIDERS` | -        | `${HOME}/.flavormate/providers` | Folder with the icons of [OIDC](oidc.md) providers |

!!! danger "Never point two servers at the same files folder"

    On startup and every night the server deletes image folders that its database does not know. A second server, or a
    test server with an empty database, would delete the images of the first one.

## Authentication

| Variable                      | Required | Default | Description                              |
|-------------------------------|----------|---------|------------------------------------------|
| `FLAVORMATE_AUTH_PUBLIC_KEY`  | Yes      | -       | Path to the public key (`.pem`)          |
| `FLAVORMATE_AUTH_PRIVATE_KEY` | Yes      | -       | Path to the private key (`.pem`, PKCS #8) |

### Token lifetimes

Values are ISO 8601 durations with days, hours, minutes and seconds, for example `P30D` or `PT1H30M`.

| Variable                                 | Default  | Description                                                    |
|------------------------------------------|----------|----------------------------------------------------------------|
| `FLAVORMATE_AUTH_ACCESS_TOKEN_DURATION`  | `PT5M`   | Access tokens. The app renews them in the background           |
| `FLAVORMATE_AUTH_REFRESH_TOKEN_DURATION` | `P30D`   | Refresh tokens, i.e. how long a login lasts without being used |
| `FLAVORMATE_AUTH_RESET_TOKEN_DURATION`   | `PT5M`   | Password reset links                                           |
| `FLAVORMATE_AUTH_VERIFY_TOKEN_DURATION`  | `PT5M`   | Email verification links                                       |
| `FLAVORMATE_AUTH_BRING_TOKEN_DURATION`   | `PT5M`   | Links handed to Bring!                                         |
| `FLAVORMATE_AUTH_SHARE_TOKEN_DURATION`   | `P1800D` | Links to shared recipes                                        |

Variables for identity providers are described in [OpenID Connect](oidc.md).

## Features

All of these are `false` by default. [Optional features](features.md) explains what they do.

`FLAVORMATE_FEATURE_BRING`, `FLAVORMATE_FEATURE_EXPORT`, `FLAVORMATE_FEATURE_IMPORT`,
`FLAVORMATE_FEATURE_OPEN_FOOD_FACTS`, `FLAVORMATE_FEATURE_RATINGS`, `FLAVORMATE_FEATURE_RECOVERY`,
`FLAVORMATE_FEATURE_REGISTRATION`, `FLAVORMATE_FEATURE_SHARE`, `FLAVORMATE_FEATURE_STORY`

## Import

| Variable                          | Required | Default | Description                                                                |
|-----------------------------------|----------|---------|----------------------------------------------------------------------------|
| `FLAVORMATE_IMPORT_ALLOWED_HOSTS` | -        | -       | Comma-separated hosts of your own network that [imports](features.md#import) may access, e.g. `cloud.example.org,192.168.1.20` |

## Mail

Needed for [registration and password recovery](features.md). If one of them is on, the server also tells users about a
[changed email address](../administration/accounts.md#passwords-and-sessions). For a mail server with its own certificate
authority, see
[Private certificates](certificates.md).

| Variable                      | Default     | Description                                                |
|-------------------------------|-------------|------------------------------------------------------------|
| `FLAVORMATE_MAILER_FROM`      | -           | Sender, e.g. `FlavorMate<noreply@example.com>`             |
| `FLAVORMATE_MAILER_HOST`      | `localhost` | SMTP host                                                  |
| `FLAVORMATE_MAILER_PORT`      | -           | SMTP port                                                  |
| `FLAVORMATE_MAILER_START_TLS` | `OPTIONAL`  | `DISABLED`, `OPTIONAL` or `REQUIRED`                       |
| `FLAVORMATE_MAILER_TLS`       | -           | `true` to connect with TLS from the start (usually port 465) |
| `FLAVORMATE_MAILER_USERNAME`  | -           | SMTP user                                                  |
| `FLAVORMATE_MAILER_PASSWORD`  | -           | SMTP password                                              |
