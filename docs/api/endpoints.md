# Endpoints

Unless noted otherwise, endpoints need an access token. `{...}` marks a part you replace. Lists accept the
[list parameters](index.md#lists). The fields of the bodies are described in [Requests and responses](models.md).

## Login and sessions

| Request                          | Description                                                 |
|----------------------------------|-------------------------------------------------------------|
| `POST /v3/auth/login`            | Log in. No token needed                                     |
| `POST /v3/auth/refresh`          | Get a new token pair. Needs the refresh token               |
| `POST /v3/auth/logout`           | End the current session. Needs the refresh token            |
| `POST /v3/auth/logout/all`       | End all sessions. Needs the refresh token                   |
| `GET /v3/auth/sessions`          | List your sessions                                          |
| `DELETE /v3/auth/sessions/{id}`  | End one session                                             |
| `DELETE /v3/auth/sessions`       | End all sessions except the current one. Needs the refresh token |
| `GET /v3/tokens`                 | List your tokens, such as those of share links              |
| `DELETE /v3/tokens/{id}`         | Delete a token                                              |

## Identity providers

See [Login with an identity provider](identity-providers.md) for the order of these requests.

| Request                                       | Description                                              |
|-----------------------------------------------|----------------------------------------------------------|
| `GET /v3/oidc2`                               | List the providers. No token needed                      |
| `POST /v3/oidc2/exchange-code`                | Exchange an authorization code. No token needed          |
| `GET /v3/oidc2/mobile-redirect`               | Forward a provider login to the app. No token needed     |
| `GET /v3/oidc2/login`                         | Log in. Needs a token of the provider                    |
| `POST /v3/oidc2/link`                         | Link a FlavorMate account. Needs a token of the provider |
| `GET /v3/oidc2/link`                          | List your links                                          |
| `DELETE /v3/oidc2/link/{providerId}/{subject}` | Remove a link                                           |

## Recipes

| Request                                | Description                                                          |
|----------------------------------------|----------------------------------------------------------------------|
| `GET /v3/recipes`                      | List recipes                                                         |
| `GET /v3/recipes/random`               | Random recipes. Takes `diet` and optionally `course`                 |
| `GET /v3/recipes/search`               | Search recipes. Takes `query`                                        |
| `GET /v3/recipes/{id}`                 | One recipe. Takes `language`                                         |
| `POST /v3/recipes/{id}`                | Create a draft for [editing](recipes.md)                             |
| `DELETE /v3/recipes/{id}`              | Delete a recipe                                                      |
| `GET /v3/recipes/{id}/cover`           | Cover image. Takes `resolution`                                      |
| `GET /v3/recipes/{id}/files`           | List images                                                          |
| `GET /v3/recipes/{id}/files/{file}`    | One image. Takes `resolution`                                        |
| `PUT /v3/recipes/{id}/transfer`        | Give the recipe and its images to the account in `newOwner`. Admins only |
| `GET /v3/highlights`                   | Recipes of the day. Takes `diet`                                     |

## Recipe drafts

See [Creating and editing recipes](recipes.md).

| Request                                      | Description                       |
|----------------------------------------------|-----------------------------------|
| `GET /v3/recipe-drafts`                      | List your drafts                  |
| `POST /v3/recipe-drafts`                     | Create an empty draft             |
| `GET /v3/recipe-drafts/{id}`                 | One draft. Takes `language`       |
| `PUT /v3/recipe-drafts/{id}`                 | Change a draft                    |
| `POST /v3/recipe-drafts/{id}`                | Publish a draft. Takes `force`, see [Somebody else changed it](recipes.md#somebody-else-changed-it) |
| `DELETE /v3/recipe-drafts/{id}`              | Delete a draft                    |
| `GET /v3/recipe-drafts/{id}/files`           | List images                       |
| `POST /v3/recipe-drafts/{id}/files`          | Upload an image, form field `file`. Returns the image |
| `GET /v3/recipe-drafts/{id}/files/{file}`    | One image. Takes `resolution`     |
| `DELETE /v3/recipe-drafts/{id}/files/{file}` | Delete an image                   |

## Books

| Request                                 | Description                                |
|-----------------------------------------|--------------------------------------------|
| `GET /v3/books`                         | List books                                 |
| `POST /v3/books`                        | Create a book                              |
| `GET /v3/books/own`                     | List your books                            |
| `GET /v3/books/search`                  | Search books. Takes `query`                |
| `GET /v3/books/{id}`                    | One book                                   |
| `PUT /v3/books/{id}`                    | Change a book                              |
| `DELETE /v3/books/{id}`                 | Delete a book                              |
| `GET /v3/books/{id}/recipes`            | List its recipes                           |
| `GET /v3/books/{bookId}/recipes/{recipeId}` | Whether the book contains a recipe     |
| `PUT /v3/books/{bookId}/recipes/{recipeId}` | Add a recipe                           |
| `DELETE /v3/books/{bookId}/recipes/{recipeId}` | Remove a recipe                     |
| `GET /v3/books/{id}/subscribers`        | List subscribers. Only for its owner and admins |
| `GET /v3/books/{id}/subscriber`         | Whether you subscribed                     |
| `PUT /v3/books/{id}/subscriber`         | Subscribe                                  |
| `DELETE /v3/books/{id}/subscriber`      | Unsubscribe                                |

## Categories, tags and units

| Request                          | Description                                      |
|----------------------------------|--------------------------------------------------|
| `GET /v3/category-groups`        | List category groups with all their categories. Takes `language` |
| `GET /v3/categories`             | List the categories that have recipes. Takes `language` |
| `GET /v3/categories/search`      | Search categories. Takes `query` and `language`  |
| `GET /v3/categories/{id}`        | One category. Takes `language`                   |
| `GET /v3/categories/{id}/recipes` | List its recipes                                |
| `GET /v3/tags`                   | List tags                                        |
| `GET /v3/tags/search`            | Search tags. Takes `query`                       |
| `GET /v3/tags/{id}`              | One tag                                          |
| `GET /v3/tags/{id}/recipes`      | List its recipes                                 |
| `GET /v3/units`                  | List units. Takes `language`                     |

## Search

`GET /v3/search` searches everything at once. It takes `query`, `language` and `filter`, a comma-separated list of `Account`,
`Book`, `Category`, `Recipe`, `Story` and `Tag`. All three are required.

!!! note "Older servers"

    Up to version 6.3.3, the text is part of the path: `GET /v3/search/{searchTerm}`.

## Accounts

| Request                                 | Description                          |
|-----------------------------------------|--------------------------------------|
| `GET /v3/accounts`                      | List accounts                        |
| `GET /v3/accounts/self`                 | Your own account                     |
| `POST /v3/accounts/self/delete`         | Delete your own account. Needs the [password](models.md#account) |
| `GET /v3/accounts/search`               | Search accounts. Takes `query`       |
| `GET /v3/accounts/{id}`                 | One account                          |
| `PUT /v3/accounts/{id}`                 | Change an account                    |
| `GET /v3/accounts/{id}/books`           | List its books                       |
| `GET /v3/accounts/{id}/recipes`         | List its recipes                     |
| `GET /v3/accounts/{id}/stories`         | List its stories                     |
| `GET /v3/accounts/{id}/avatar/{file}`   | Avatar. Takes `resolution`           |
| `POST /v3/accounts/{id}/avatar`         | Upload an avatar, form field `file`. Returns the image |
| `DELETE /v3/accounts/{id}/avatar`       | Delete the avatar                    |

## Administration

Admins only.

| Request                                | Description                                                       |
|----------------------------------------|-------------------------------------------------------------------|
| `GET /v3/admin/accounts`               | List all accounts                                                 |
| `POST /v3/admin/account`               | Create an account from `displayName`, `username`, `password`, `email`. The same [rules](models.md#account) as for a registration apply |
| `PUT /v3/admin/account/{id}`           | Set a new password with `{"password": "..."}`. Ends the sessions of the account. `400` if it does not meet the [requirements](../administration/accounts.md#passwords-and-sessions) |
| `PUT /v3/admin/account/{id}/activeState` | Enable or disable an account with `{"enabled": true}` or `false`. `409` for the last admin |
| `PUT /v3/admin/account/{id}/roles/{role}` | Give the account the role `Admin`, `Import` or `Export`       |
| `DELETE /v3/admin/account/{id}/roles/{role}` | Take the role away. `409` for the last admin                 |
| `DELETE /v3/admin/account/{id}`        | Delete an account. `409` for the last admin                       |

## Optional features

These answer with `404` while their [feature](../configuration/features.md) is off.

| Request                                       | Feature      | Description                                               |
|-----------------------------------------------|--------------|-----------------------------------------------------------|
| `GET /v3/ratings/{recipeId}`                  | Ratings      | Rating of a recipe                                        |
| `PUT /v3/ratings/{recipeId}`                  | Ratings      | Rate a recipe with `rating`, a whole number from 1 to 5   |
| `DELETE /v3/ratings/{recipeId}`               | Ratings      | Remove your rating                                        |
| `GET /v3/stories`                             | Stories      | List stories                                              |
| `GET /v3/stories/search`                      | Stories      | Search stories. Takes `query`                             |
| `GET /v3/stories/{id}`                        | Stories      | One story                                                 |
| `POST /v3/stories/{id}`                       | Stories      | Create a draft for editing                                |
| `DELETE /v3/stories/{id}`                     | Stories      | Delete a story                                            |
| `GET /v3/import-export/import`                | Import       | List import plugins. Takes `language`                     |
| `POST /v3/import-export/import/{pluginId}`    | Import       | Import from the form fields `file` or `url`               |
| `GET /v3/import-export/export`                | Export       | List export plugins. Takes `language`                     |
| `POST /v3/import-export/export/{pluginId}`    | Export       | Export the recipes in the form field `recipe` as a ZIP file |
| `POST /v3/share/{id}`                         | Share        | Create a public link to a recipe                          |
| `POST /v3/registration`                       | Registration | Create an account. No token needed                        |
| `PUT /v3/recovery/password/reset`             | Recovery     | Request a reset email. No token needed                    |

`/v3/story-drafts` also belongs to the Stories feature. It works like the recipe drafts, without files.

### Import and export

`GET /v3/import-export/import` and `.../export` return a list of plugins without `metadata`. `import` contains
`FileImport`, `UrlImport` or both, `importExtensions` the accepted file extensions.

Send imports and exports as `multipart/form-data`. Repeat a field to send several values:

```bash
curl -X POST https://flavormate.example.com/v3/import-export/import/ldJson \
  -H 'Authorization: Bearer <access_token>' \
  -F 'url=https://example.org/pancakes'
```

```bash
curl -X POST https://flavormate.example.com/v3/import-export/export/flavormate \
  -H 'Authorization: Bearer <access_token>' \
  -F 'recipe=<id>' -F 'recipe=<another id>' \
  -o recipes.zip
```

An import returns a list with the IDs of the new drafts. An export returns the ZIP file. Its name is in the header
`Content-Disposition` and, without anything around it, in the header `filename`. Both need the matching
[role](../administration/accounts.md#roles).

## Links

These addresses are opened from emails, shared links and by Bring!. They contain a token instead of needing a login and
belong to the feature of the same name.

| Request                                        | Description                                                  |
|------------------------------------------------|--------------------------------------------------------------|
| `GET /s/{shortPath}`                           | Short link. Redirects to one of the addresses below          |
| `GET /v3/share/{token}/{id}/web`               | Web page of a shared recipe                                  |
| `GET /v3/share/{token}/{id}/in-app`            | The same recipe as JSON. Takes `language`                    |
| `GET /v3/share/{token}/{id}/file/{fileId}`     | One of its images. Takes `resolution`                        |
| `POST /v3/bring/{recipeId}`                    | Create a link for Bring!. Needs an access token              |
| `GET /v3/bring/{token}/{id}`                   | Page that Bring! reads                                       |
| `GET /v3/bring/{token}/{id}/file/{fileId}`     | One of its images. Takes `resolution`                        |
| `GET /v3/registration/verify/{token}`          | Confirms an email address                                    |
| `GET /v3/recovery/password/reset/{token}`      | Page to set a new password                                   |
| `POST /v3/recovery/password/reset/{token}`     | Sets it. Takes the form field `password`                     |

If a short link or a link of a mail no longer works, requests with `Accept: text/html` get a page instead of the
[JSON error](errors.md). The status is the same.

## WebSockets

| Path                       | Purpose                                                                |
|----------------------------|------------------------------------------------------------------------|
| `/v3/websocket/common`     | New recipes, stories, ratings and recipes of the day                   |
| `/v3/websocket/book/{id}`  | Changes of a book. For everyone who can see it                         |

[Live updates](live-updates.md) describes the messages and how to connect.
