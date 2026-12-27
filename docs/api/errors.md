# Errors

Every error has the same form:

```json
{
  "request": "https://flavormate.example.com/v3/accounts/self/delete",
  "statusCode": 409,
  "statusText": "CONFLICT",
  "code": "PASSWORD_WRONG",
  "message": "Old password does not match!",
  "id": ""
}
```

| Field     | Use it for                                                                                       |
|-----------|--------------------------------------------------------------------------------------------------|
| `code`    | Decisions and texts of the client. The codes are listed below and stay the same                  |
| `message` | Finding the cause during development. It is always in English and can change                     |

A change is saved completely or not at all. If one of several values is invalid, the others are not saved either.

!!! warning "Expect unknown codes"

    New versions can add codes. If a client does not know one, it should fall back to the `statusCode`.

## General codes

These are used if there is no more specific one.

| Status | Code              | Meaning                                                                             |
|--------|-------------------|-------------------------------------------------------------------------------------|
| `400`  | `INVALID_REQUEST` | A value is missing or invalid. `message` names it. Also used for `405` and `415`     |
| `401`  | `TOKEN_INVALID`   | The token is missing, expired or revoked. Renew it, or ask for a new login           |
| `403`  | `FORBIDDEN`       | The account may not do this, or the token is of the wrong kind, e.g. a refresh token |
| `404`  | `NOT_FOUND`       | The object or path does not exist                                                   |
| `409`  | `CONFLICT`        | The change contradicts something that exists                                        |
| `500`  | `INTERNAL_ERROR`  | An unexpected error. The cause is in the server log, at debug level                  |

If a field in a JSON body has the wrong type or an unknown value, `message` contains its path, for example
`'ingredientGroups[0].index' is missing or has an invalid value`.

## Login and accounts

| Status | Code                   | Meaning                                                                      |
|--------|------------------------|------------------------------------------------------------------------------|
| `401`  | `CREDENTIALS_INVALID`  | The username or password is wrong                                            |
| `401`  | `ACCOUNT_NOT_ENABLED`  | An admin has to enable the account first                                     |
| `401`  | `ACCOUNT_NOT_VERIFIED` | The email address has to be confirmed first                                  |
| `409`  | `ACCOUNT_EXISTS`       | The username or email address is taken. The server does not tell which one   |
| `400`  | `EMAIL_INVALID`        | Not an email address                                                         |
| `409`  | `EMAIL_TAKEN`          | Another account uses the new address                                         |
| `400`  | `PASSWORD_TOO_WEAK`    | Does not meet the [requirements](../administration/accounts.md#passwords-and-sessions) |
| `400`  | `PASSWORD_REQUIRED`    | The change needs `oldPassword`                                               |
| `409`  | `PASSWORD_WRONG`       | The current password is wrong                                                |
| `409`  | `LAST_ADMIN`           | The last admin has to stay enabled and keeps the role                        |

## Identity providers

| Status       | Code                   | Meaning                                                                |
|--------------|------------------------|------------------------------------------------------------------------|
| `404`        | `LOGIN_NOT_LINKED`     | The login is not linked to an account yet. Offer to [link](identity-providers.md) it |
| `409`        | `LOGIN_ALREADY_LINKED` | The login is linked to another account                                 |
| `400`, `500` | `PROVIDER_ERROR`       | The provider rejected the login or did not answer correctly            |

## Drafts and images

| Status | Code                | Meaning                                                                               |
|--------|---------------------|---------------------------------------------------------------------------------------|
| `409`  | `CHANGED_MEANWHILE` | Somebody else published a change. See [Publishing](recipes.md#somebody-else-changed-it) |
| `400`  | `DRAFT_INCOMPLETE`  | `message` lists what is missing                                                       |
| `400`  | `IMAGE_UNSUPPORTED` | The file is not an image or has an unknown format                                     |

## Import and export

| Status       | Code                       | Meaning                                                           |
|--------------|----------------------------|-------------------------------------------------------------------|
| `404`, `500` | `DOWNLOAD_FAILED`          | The server could not load the address                             |
| `400`        | `FILE_TOO_LARGE`           | The file is too large, or too large when unpacked                 |
| `400`        | `FILE_VERSION_UNSUPPORTED` | The file comes from a newer server                                |
| `400`, `404` | `NO_RECIPES_FOUND`         | The file or page contains no recipe                               |
| `400`        | `URL_INVALID`              | Not an address the server can load                                |

## Features

| Status | Code               | Meaning                                                                      |
|--------|--------------------|------------------------------------------------------------------------------|
| `404`  | `FEATURE_DISABLED` | The [feature](../configuration/features.md) is turned off on this server     |

## Exceptions

These answers have no body, because they do not come from the API itself:

- `413` for a request that is larger than the limit of the server or the reverse proxy,
- rejected [WebSocket](live-updates.md) connections, which only have a status,
- `GET /q/info` without the token of an admin.

A reverse proxy can also answer with a page of its own, for example `502` while the server restarts.
