# Monitoring

## Is the server running?

```bash
curl https://flavormate.example.com/q/health
```

This request needs no login and also checks the database:

| Answer               | Meaning                                       |
|----------------------|-----------------------------------------------|
| `200`, `"status": "UP"` | The server and the database work           |
| `503`, `"status": "DOWN"` | The server runs, but cannot reach the database |
| No answer            | The server does not run                       |

`GET /q/health/live` checks only the server itself.

The Docker image runs the first check every 30 seconds, and `docker compose ps` shows the result as `healthy` or
`unhealthy`. Docker does not restart an unhealthy container by itself. The server recovers on its own as soon as the
database is back.

If your `docker-compose.yaml` still contains a `healthcheck` with `/v3/version`, remove it. It replaces the one of the image
and does not notice a missing database.

!!! note "Older servers"

    Up to version 6, there is no `/q/health`. Use `GET /v3/version`, which does not check the database.

If the database is missing while the server starts, the server stops again. With `restart: unless-stopped`, Docker tries
it until the database is available.

## Read the log

The server writes its log to the console:

```bash
docker compose logs -f backend
```

A successful start ends with a line like this:

```text
flavormate 7.0.0 on JVM (powered by Quarkus ...) started in 2.415s. Listening on: http://0.0.0.0:8080
```

The [background jobs](jobs.md) report what they did, at startup and at midnight. Look out for these errors:

| Message                                   | Meaning                                                                            |
|-------------------------------------------|------------------------------------------------------------------------------------|
| `Could not generate thumbnails for image` | An uploaded image cannot be converted. It is tried [5 times](jobs.md) until midnight or the next start |
| `Failed to convert image`                 | An image of an import is broken. The recipe was imported without it                |
| `Failed to download recipes`              | A web page, image or ZIP file could not be loaded during an import, or its address is [blocked](../configuration/features.md#import) |
| `Failed to export recipe`                 | This recipe is missing in an export, whose `errors.txt` names it                   |
| `Removed the unreadable client secret` or `Deleted the unreadable short link` | Only during the update to 7.0.0. The value was encrypted with another `FLAVORMATE_DB_ENCRYPTION_KEY` and did not work before either |
| `Failed to fetch product from OFF`        | Open Food Facts did not answer correctly. The product is tried again in a later run |
| `Could not process item`                  | A nightly job skipped an entry                                                     |
| `Identity provider ... did not answer correctly` or `... answered` | A login failed because of the provider or its [configuration](../configuration/oidc.md), e.g. a wrong client secret |
| `Could not send the mail for a password reset` | The mail server cannot be reached or refused the mail, see [Emails do not arrive](troubleshooting.md#emails-do-not-arrive) |
| `Operation after a commit failed`         | A change was saved, but its image files could not be copied or deleted. Check permissions and disk space |

Clients that lose their connection to the [live updates](../api/live-updates.md) are normal and only logged at the level
`DEBUG`.

Errors of single requests are not in the log by default. See
[Find the cause of an error](troubleshooting.md#find-the-cause-of-an-error).

## Disk space

The files folder grows with each image, because every recipe image is stored in many sizes,
up to its own one. Watch the free space of the
disk that contains `FLAVORMATE_PATHS_FILES` and the one with the database.

## Memory

The Docker image lets Java use up to 80 % of the memory the container may use. Without a limit, that is 80 % of the host.
Set a limit in the `docker-compose.yaml` if other services run there:

```yaml
services:
  backend:
    mem_limit: 1g
```

ImageMagick needs memory in addition to Java while it converts images. If the container is stopped for using too much
memory, raise the limit.

## Technical information

`GET /q/info` returns the exact version, the Git commit, the Java version and the operating system. It needs the
access token of an admin:

```bash
curl -H "Authorization: Bearer $TOKEN" https://flavormate.example.com/q/info
```

[First steps](../api/first-steps.md#1-log-in) shows how to get the token. The version alone is public, at `GET /v3/version`.
