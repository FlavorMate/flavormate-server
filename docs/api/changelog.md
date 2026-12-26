# Changelog

What changed in the API, for everyone who develops a client. The newest version is at the top.

To catch up, find the last version your client was made for and read everything above it. For each version, **Required
changes** come first: without them, a client can fail. `GET /v3/version` returns the version of a server.

Changes for people who run a server, such as new environment variables, are in the
[migration guides](https://github.com/FlavorMate/flavormate-server#migration-guides). Versions before 7.0.0 are only
listed under [Releases](https://github.com/FlavorMate/flavormate-server/releases).

## 7.0.0

Compared with 6.3.3. All paths still start with `/v3`. Two were removed: `GET /v3/recipes/{recipeId}/book/{bookId}` and
`GET /v3/search/{searchTerm}`.

The app compares its major version with the one of the server and refuses to connect if they differ. A client that does the
same has to accept 7 once it has made the required changes.

### Required changes

| Area | Before | Now | What to do |
|------|--------|-----|------------|
| [Sessions](models.md#sessions) | `GET /v3/auth/sessions` contained `tokenHash` | The field is gone | Do not require it. To find the current session, compare the claim `sid` of the access token with the `id` of the session |
| [Login](index.md#authentication) | `404` for an unknown username, `401` for a wrong password | `401` with the same message for both | Show one message for both. The same applies to linking an identity provider with `POST /v3/oidc2/link` |
| [Password reset](models.md#account) | `PUT /v3/recovery/password/reset` returned `false` for an unknown address | Always `true` | Say that a mail was sent *if* there is an account |
| [Passwords](../administration/accounts.md#passwords-and-sessions) | Any password was accepted | `400` if it does not meet the requirements. Applies to registrations, password changes and accounts created or changed by admins | Check the requirements in the form, or show `message` |
| [Password change](models.md#account) | Other devices stayed logged in | All other sessions of the account end | Expect `401` when renewing the token, and ask for a new login |
| [Live updates](live-updates.md#what-a-client-has-to-handle) | Connections stayed open after the token had expired | The server closes them with code `1008` | Renew the token and connect again. If the book is gone or private, do not connect again |
| [Dates](models.md#conventions) | `2026-12-22T16:22:17.356862`, in the time zone of the server | `2026-12-22T16:22:17.356862Z`, always UTC | Convert them to local time before showing them |
| [Email address](models.md#account) | `PUT /v3/accounts/{id}` changed it without a password | `400` without `oldPassword`, `409` if it is wrong. The old address gets a mail if registration or password recovery is turned on. Admins need no password for other accounts | Ask for the password when the address changes, and send it as `oldPassword` |
| [Books](models.md#book) | `PUT /v3/books/{bookId}/recipes/{recipeId}` and `PUT /v3/books/{id}/subscriber` toggled | `PUT` only adds, `DELETE` with the same path removes. Repeating a request changes nothing | Send `DELETE` to remove a recipe or subscription |
| [Accounts, as an admin](endpoints.md#administration) | `PUT /v3/admin/account/{id}/activeState` toggled and had no body | Takes `{"enabled": true}` or `{"enabled": false}` | Send the state you want |
| [Accounts, as an admin](endpoints.md#administration) | `PUT /v3/admin/account/{id}` took the new password as plain text | Takes `{"password": "..."}`. `415` for plain text | Send JSON |
| [Password reset](models.md#account) | `PUT /v3/recovery/password/reset` took the address as plain text | Takes `{"email": "..."}`. `415` for plain text | Send JSON |
| [Deleting](models.md#conventions) | `200` with `true`, or `false` if there was nothing to delete | `204` without content, or `404` | Do not read the body. Applies to recipes, books, stories, drafts, their images, avatars, sessions, tokens and links to identity providers. `POST /v3/auth/logout` and `/logout/all` still answer `true` or `false` |
| [Shared recipes](models.md#share-links-and-tokens) | `GET /v3/share/{token}/{id}/in-app` contained the owner like any other recipe | `ownedBy` contains only `displayName` | Do not require `id` and `username` there |
| [Publishing](recipes.md#somebody-else-changed-it) | `POST /v3/recipe-drafts/{id}` and `POST /v3/story-drafts/{id}` replaced changes that somebody else had published since the draft was created | `409`, and the draft is kept. `?force=true` publishes anyway | Ask whether to publish anyway or to delete the draft |
| [Publishing](recipes.md#required-fields) | A recipe could be published without any duration | `400` if `prepTime`, `cookTime` and `restTime` are all `PT0S`. Also applies to changes of older recipes | Ask for at least one of them |
| Recipes in books | `GET /v3/recipes/{recipeId}/book/{bookId}` | Removed, because it also answered for private books | Use `GET /v3/books/{bookId}/recipes/{recipeId}` |
| [Global search](endpoints.md#search) | `GET /v3/search/{searchTerm}` | `GET /v3/search?query=...`. The old path answers `404` | Send the text as `query`. It can now contain any character, also `.` and `\` |
| [Uploads](recipes.md#cover-and-order-of-the-images) | `POST /v3/recipe-drafts/{id}/files` and `POST /v3/accounts/{id}/avatar` answered `204` | `200` and the new image as JSON | Accept `200`. Loading the draft or account again to get the ID is not needed anymore |
| Ratings | Any number was accepted, and reading needed no login | A whole number from 1 to 5, otherwise `400`. Everything needs an access token | Do not send half stars |

### Stricter answers

These requests had an unexpected result before, often a `500`. Clients that send correct requests are not affected.

- **`400` for missing or invalid parameters:** an unsupported `language`, a negative `page`, an empty `query` or `filter`,
  a missing `resolution`, and a missing `diet` for random recipes.
- **`400` instead of `404` for unknown values** of parameters, for example in `orderBy`, `diet` or `resolution`. `message`
  contains the name of the parameter.
- **`400` for wrong JSON:** the body has the [usual form](errors.md), and `message` contains the path of the field.
- **`400` for empty names** of accounts and books, and for a story without a title or text. Spaces around names are removed.
- **`400` for negative** amounts, servings and times in recipe drafts.
- **`400` for unknown IDs** of categories and units in recipe drafts and of the recipe in story drafts. They were ignored
  before, or removed the recipe.
- **`400` for `newPassword` without `oldPassword`.** It was ignored before.
- **`404` for ratings** of a recipe that does not exist, and for deleting an account that does not exist.
- **`409` for disabling or deleting** the last admin.
- **`400` for uploads** that are not an image, and for publishing an incomplete draft. `message` lists what is missing.
- **`400` for invalid email addresses, `409` for used ones**, also when changing the address of an account.
- **`403` for publishing** changes to a recipe that was transferred to somebody else in the meantime.
- **`404` for unknown plugins** of the import and export, and for `/v3/story-drafts` while stories are
  [turned off](../configuration/features.md).
- **`404` for images** that are requested through a recipe they do not belong to.
- **Identity providers:** `400` if the provider rejects the code, `403` if a token of the server itself is sent instead of
  the ID token, and `409` if the login is already linked to another account.
- **Live updates** accept only access tokens. If an account cannot see a book, the connection is rejected with `403` or `404`
  instead of being opened and closed.
- **`GET /q/info`** needs the access token of an admin.

### New possibilities

- **Cover and order of images:** the fields `cover` and `files` of `PUT /v3/recipe-drafts/{id}` choose the cover and the order
  of the images. Every image of a recipe or draft has its position in `index`. See
  [Cover and order of the images](recipes.md#cover-and-order-of-the-images). A client that does not send them gets the
  newest image as cover, as before.
- **Drafts:** new groups and rows are saved with all their fields. A second request for the amount, unit or rows of a new
  group is not needed anymore. See [Partial updates](recipes.md#partial-updates).
- **Recipes** contain all images instead of 8, in the order chosen by the user. Groups, ingredients and instructions are sorted
  by `index`, also in drafts.
- **OpenAPI:** the whole API is described in [openapi.yaml](openapi.yaml) and at `GET /q/openapi`. See
  [OpenAPI](index.md#openapi).
- **Error codes:** every error has a fixed `code`, so clients can show a text of their own. Errors that had no body before, such
  as a missing token or a disabled feature, have the usual one now. See [Errors](errors.md).
- **Own account:** `displayName` can be changed with `PUT /v3/accounts/{id}`, and `POST /v3/accounts/self/delete` deletes the own
  account. See [Account](models.md#account).
- **Roles:** admins can give and take away `Admin`, `Import` and `Export` with `PUT` and
  `DELETE /v3/admin/account/{id}/roles/{role}`. Accounts without `Import` or `Export` exist from now on, so hide these functions if
  `roles` of `GET /v3/accounts/self` does not contain them. The access token has to be renewed after a change.
- **Health check:** `GET /q/health` answers `200` if the server and its database work, otherwise `503`.
- **Books:** `Updated` is also sent when a book is renamed, shown, hidden or deleted, and everyone who can see a book can
  connect to it. The owner can list the subscribers of a private book, too.
- **Ratings:** `/v3/websocket/common` sends `NewRatings` when a rating changes. See [Live updates](live-updates.md#messages).
- **Sorting** works for the results of the recipe search and for category groups.
- **Exports** have their name in the usual header `Content-Disposition`. The header `filename` stays.

### Changed behavior

Nothing to do, but good to know:

- **Images can be smaller than the requested `resolution`,** because small images are not enlarged anymore. The proportions stay
  the same. See [Images](index.md#images).
- **Live updates arrive after the change was saved.** A client can load the content at once and does not have to wait.
- **Deleting an account** sends live updates for its recipes, stories, ratings and books. Before, other clients kept showing them.
- **Every account has its own draft** of a recipe or story. Before, an admin and the owner shared one. A new recipe belongs to
  the owner of the draft, even if an admin publishes it.
- **Links of a disabled account** to recipes and for Bring! answer `401` until the account is enabled again.
- **Short links** redirect with `307` instead of `308`, so that browsers do not remember links that were deleted.
- **Changing a draft several times at once** works. Before, some of the requests failed with `500` and were lost.
- **Deleting an account with an avatar** works. Before, the request could fail with `500`.
- **Upper and lower case do not matter** in usernames and email addresses.
- **`firstLogin`** becomes `false` when the token is renewed or the account logs in again. Before, it was always `true`.
- **Searches** take `%` and `_` literally.
- **Tags** with the same name are merged at night, so the ID of a tag can disappear.
- **Photos** are turned the right way up.
- **Registering again** with the same username or email address is possible once the verification link has expired.
- **FlavorMate exports** have a new [format version](../usage/recipe-format.md#versions). Servers with version 6 lose the
  amounts of the ingredients when they import such a file.
- **Imports** leave out images that are broken or too large, and import the rest of the recipe. **Exports** list recipes that
  failed in a file `errors.txt` in the ZIP file. See [Import and export](../usage/import-export.md).
- **Imports from websites** include images that the recipe only refers to, for example on chefkoch.de.
