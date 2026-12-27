# API overview

The app and the server talk over a REST API. All paths start with `/v3`, for example
`https://flavormate.example.com/v3/recipes`. Requests and responses are JSON unless stated otherwise.

New to the API? [First steps](first-steps.md) creates a recipe with a few commands. Already have a client? The
[changelog](changelog.md) lists what changed in each version.

These endpoints need no login and are useful for checking a server:

| Request              | Returns                                                       |
|----------------------|---------------------------------------------------------------|
| `GET /v3/version`    | The server version                                            |
| `GET /q/health`      | Whether the server and its database [work](../administration/monitoring.md) |
| `GET /v3/features`   | The enabled [optional features](../configuration/features.md) |
| `GET /v3/oidc2`      | The configured [identity providers](../configuration/oidc.md) |

## OpenAPI

The API is also described as [OpenAPI](https://www.openapis.org) 3.1, for generating a client or for tools like Postman and
Bruno:

- [openapi.yaml](openapi.yaml) belongs to the version this documentation describes.
- `GET /q/openapi` returns the description of a running server, with `?format=json` as JSON. It needs no login.

These pages stay the place for everything the description cannot express, such as the order of requests.

!!! tip "Generated clients"

    Let the generator accept unknown values of enums, especially of `ErrorCode`. New versions can add some.

## Authentication

Log in with a username and password:

```bash
curl -X POST https://flavormate.example.com/v3/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username": "admin", "password": "change-me"}'
```

```json
{
  "access_token": "eyJ...",
  "token_type": "Bearer",
  "expires_in": 300,
  "refresh_token": "eyJ..."
}
```

Send the access token with every request:

```bash
curl https://flavormate.example.com/v3/accounts/self \
  -H 'Authorization: Bearer <access_token>'
```

When it expires, call `POST /v3/auth/refresh` with the **refresh token** in the `Authorization` header. The response
contains a new pair, and the old refresh token stops working. `POST /v3/auth/logout` also takes the refresh token.

Renew the token after `expires_in` seconds. The server still accepts it for about a minute longer, to make up for clocks
that differ.

## Lists

Endpoints that return lists accept these query parameters:

| Parameter        | Default | Description                                                    |
|------------------|---------|----------------------------------------------------------------|
| `page`           | `0`     | Page to return, starting at `0`. A negative page is answered with `400` |
| `pageSize`       | `6`     | Entries per page. `0` or less returns everything               |
| `orderBy`        | -       | Column to sort by, e.g. `Label` or `CreatedOn`                 |
| `orderDirection` | -       | `Ascending` or `Descending`, ascending if only `orderBy` is set |

Each list supports only some columns. The other ones are ignored, and an unknown name is answered with `400`.

| List                                       | Columns                                              |
|--------------------------------------------|------------------------------------------------------|
| Recipes, stories, recipe and story drafts  | `Label`, `CreatedOn`                                 |
| Books                                      | `Label`, `CreatedOn`, `Visible`                      |
| Categories, category groups, tags, units   | `Label`                                              |
| Highlights, images                         | `CreatedOn`                                          |
| Accounts                                   | `DisplayName`, `Username`, `CreatedOn`, for admins also `LastActivity` |
| Sessions, tokens                           | `CreatedOn`, `ExpiresAt`, `Revoked`                  |
| Links to identity providers                | `Label`, `CreatedOn`                                 |

Accounts that have never logged in count as those with the oldest activity.

The global search always sorts by relevance, and random recipes have no order.

```json
{
  "metadata": {
    "totalElements": 42,
    "pageSize": 6,
    "currentPage": 1,
    "totalPages": 7
  },
  "data": []
}
```

`currentPage` starts at **1**, although the `page` parameter starts at 0.

## Language

Endpoints returning translated content, such as categories and units, need a `language` parameter. Available languages
are `de` and `en`. Any other value is answered with `400`.

## Images

Image endpoints return WebP and take a `resolution` parameter:

| Values                                                                                      | Shape                     |
|---------------------------------------------------------------------------------------------|---------------------------|
| `Original`                                                                                  | Unchanged proportions, at most 4096 × 4096 |
| `P16`, `P32`, `P64`, `P128`, `P256`, `P512`, `P1024`, `P2048`, `P3072`                        | Square                    |
| `W160`, `W256`, `W320`, `W480`, `W640`, `W960`, `W1280`, `W1920`, `W2560`, `W3840`            | 16:9                      |
| `S32`, `S64`, `S128`, `S256`, `S512`, `S1024`, `S2048`, `S3072`                               | Unchanged proportions     |

Right after an upload, the original is returned whatever resolution you ask for. The other sizes follow within
seconds.

Small images are not enlarged. If a resolution does not exist for an image, the largest one of the same shape is returned, so
the result can be smaller than requested. Scale it to the space it should fill instead of relying on its size.

## Errors

Errors contain a fixed `code` for the client and a `message` in English for developers:

```json
{
  "request": "https://flavormate.example.com/v3/recipes/unknown?language=en",
  "statusCode": 404,
  "statusText": "NOT_FOUND",
  "code": "NOT_FOUND",
  "message": "Recipe not found!",
  "id": ""
}
```

[Errors](errors.md) lists all codes.
