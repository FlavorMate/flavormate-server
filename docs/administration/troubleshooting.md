# Troubleshooting

## Find the cause of an error

The log shows only important messages by default. Unexpected errors, which the app receives as `An error occurred`, are
logged at debug level. Set this variable and restart the server to see them:

```properties
QUARKUS_LOG_CATEGORY__DE_FLAVORMATE__LEVEL=DEBUG
```

This covers FlavorMate's own code. `QUARKUS_LOG_LEVEL=DEBUG` includes all libraries, but writes so much that you should
remove it again afterwards.

[Monitoring](monitoring.md#read-the-log) explains the messages that are always logged.

## Login

| Answer                                          | Cause                                                                            |
|-------------------------------------------------|----------------------------------------------------------------------------------|
| `401`, `Account not enabled by an administrator yet` | An admin has to [enable the account](accounts.md#who-can-log-in)            |
| `401`, `Account not validated`                  | The user has not opened the link in the registration email                       |
| `401`, `Invalid username or password`           | One of them is wrong. Upper and lower case matter only in the password. The answer does not tell which one, so that nobody can find out usernames |

**`Invalid username or password`, although both are right.** Before version 6.3.4, usernames could differ only in upper and
lower case, for example `Anna` and `anna`. Such accounts keep working, but their users have to write the name exactly as in
the account list. The same applies to email addresses for a password reset.

**The verification link has expired.** It is valid for 5 minutes by default and cannot be sent again. The user can register
again with the same username and email address, which replaces the old account. An admin can also create the account, which
needs no verification. If this happens often, raise
[`FLAVORMATE_AUTH_VERIFY_TOKEN_DURATION`](../configuration/environment.md#token-lifetimes).

**The link for a new password does not work.** It is valid for `FLAVORMATE_AUTH_RESET_TOKEN_DURATION`, 5 minutes by
default, and works only once. The email states how long.

**Every login answers `500`.** The server may not be allowed to read the private key. It starts anyway and notices this only
when somebody logs in. In the [Docker setup](../installation/docker.md#2-create-the-key-pair), the key has to belong to user
`185`.

**Everybody was logged out.** This happens after changing `FLAVORMATE_SERVER_URL` or the key pair.

## Emails do not arrive

Check the [mail variables](../configuration/environment.md#mail). For port 465 set `FLAVORMATE_MAILER_TLS` to `true`.

- **Registration answers `500`, or the log contains `Could not send the mail for a password reset`:** the server could not hand over the mail. The mail server is not reachable,
  rejects the login or uses a [private certificate](../configuration/certificates.md). A failed registration creates no
  account, so the user can try again.
- **Recovery always answers `true`**, even if no account has this email address. Otherwise anybody could find out who has an
  account. Admins see the addresses in the account list.
- **There is no error:** the mail server accepted the mail. Look for it in the spam folder and in the log of the mail
  server.

## A request answers 404

- The [feature](../configuration/features.md) is off. `GET /v3/features` lists the enabled ones.
- The address contains a path prefix the server does not know. See
  [`FLAVORMATE_SERVER_PATH`](../configuration/environment.md#server).

## Images

**An upload fails.** The server converts images with ImageMagick, which writes the reason of a failure to the server log.

- **`400`:** the file is not an image, is damaged or has a format ImageMagick does not support. The Docker image includes
  support for JPEG, PNG, WebP, GIF, TIFF, HEIC, JPEG 2000 and RAW.
- **`500`, `Images cannot be converted!`:** ImageMagick could not be started. `magick -version` must work for the user
  running the server.

Files larger than
[`FLAVORMATE_SERVER_MAX_BODY_SIZE`](../configuration/environment.md#server) are rejected. A reverse proxy often has a
lower limit of its own.

**Images disappeared after a restart.** The server deletes images its database does not know. See
[Background jobs](jobs.md) and restore a [backup](backup.md).

**A photo is rotated.** Up to version 6.3.3, the server ignored the orientation that phones store in a photo. Images
uploaded back then cannot be repaired. Upload them again.

**A new image is loaded slowly.** The smaller versions are created in the background and are ready after a few seconds.

## An import fails

- The website does not contain a recipe in the [supported format](../usage/import-export.md#ldjson), or blocks the
  server.
- The address belongs to your own network. These are blocked unless you
  [allow the host](../configuration/features.md#import). The [log](monitoring.md) then says
  `belongs to an internal network`.
- Images missing from the draft were not available over `https://` or could not be converted. The
  [log](monitoring.md) names the reason.

## Nutrition values do not appear

New Open Food Facts products are loaded [once an hour](jobs.md).

- **Open Food Facts cannot be reached:** the server tries again in the next run and [logs an error](monitoring.md).
- **The product does not exist there, or lacks values:** the server does not ask for it again. Enter the values by hand.

## The server does not start

| Message about                          | Check                                                                     |
|----------------------------------------|---------------------------------------------------------------------------|
| A missing `flavormate...` value        | A [required variable](../configuration/environment.md) is not set         |
| The database connection                | The `FLAVORMATE_DB_*` variables, and whether PostgreSQL is running        |
| Flyway or a migration                  | Updating the database failed. [Restore the backup](backup.md) from before the update |
| An identity provider                   | The server must reach every [configured provider](../configuration/oidc.md) while it starts |
| `AccessDeniedException: /opt/files/...` | The container may not write to the files folder. See [Docker](../installation/docker.md#2-create-the-key-pair) |
| `unable to find valid certification path` | The provider uses a [private certificate](../configuration/certificates.md) |
| `Migrations have failed validation`    | The database was already used by a newer version. See [Upgrading](upgrading.md) |
