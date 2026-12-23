# Requests and responses

The fields of the most important objects. Recipe drafts are described in
[Creating and editing recipes](recipes.md).

## Conventions

- **Empty fields are left out.** A recipe without a description has no `description` field.
- **IDs** are strings. Treat them as opaque.
- **Dates** such as `2026-12-22T16:22:17.356862Z` are in UTC. Convert them to local time before showing them.
- **Durations** use ISO 8601, for example `PT1H30M`. `PT0S` means that there is none.
- **Images** are objects with `id` and `path`. Append `?resolution=...` to the path, see [Images](index.md#images). Images
  of recipes and drafts also have an `index`, their position starting at `0`. Avatars do not.

What a request returns depends on its kind, unless this page says otherwise:

| Request                                     | Answer                                          |
|---------------------------------------------|-------------------------------------------------|
| Creates a recipe, book, story or draft      | `200` and its ID as plain text                  |
| Uploads an image                            | `200` and the new [image](#conventions)         |
| Changes something                           | `204` without content                           |
| Deletes something                           | `204` without content, `404` if it does not exist |
| Asks a question, e.g. "is it in this book?" | `200` and `true` or `false` as plain text       |

Creating accounts below `/v3/admin` answers `204` instead.

## Recipe

Lists contain a short form with these fields:

| Field                              | Description                                        |
|------------------------------------|----------------------------------------------------|
| `id`, `label`                      | ID and name                                        |
| `createdOn`                        | Date of creation                                   |
| `diet`                             | `Meat`, `Fish`, `Vegetarian` or `Vegan`            |
| `prepTime`, `cookTime`, `restTime` | Durations                                          |
| `cover`                            | Cover image, [chosen by the user](recipes.md#cover-and-order-of-the-images) or the newest one |

`GET /v3/recipes/{id}` adds:

| Field               | Description                                                                                  |
|---------------------|----------------------------------------------------------------------------------------------|
| `description`       | Description                                                                                  |
| `serving`           | `amount` and `label`, e.g. `2` and `portions`                                                |
| `course`            | `Appetizer`, `MainDish`, `Dessert`, `SideDish`, `Bakery` or `Drink`                          |
| `url`               | Address of the original recipe                                                               |
| `ingredientGroups`  | Groups with `label`, `index` and `ingredients`                                               |
| `instructionGroups` | Groups with `label`, `index` and `instructions`                                              |
| `categories`        | [Categories](#categories-tags-and-units)                                                     |
| `tags`              | [Tags](#categories-tags-and-units)                                                           |
| `files`             | All images, in the [order chosen by the user](recipes.md#cover-and-order-of-the-images)        |
| `ownedBy`           | [Account](#account), short form                                                              |
| `version`           | Increases with changes                                                                       |

An ingredient:

```json
{
  "id": "4321e579-0553-4832-ac37-ef19dd081e13",
  "index": 0,
  "label": "Flour",
  "amount": 500.0,
  "unit": {
    "id": "c4e31f89-ee0f-4e36-a4f4-a884b1da655f",
    "unitRef": { "id": "a736bf0e-e8a4-4605-a173-c710bfa0a4e4", "description": "gram" },
    "labelSg": "gram",
    "labelSgAbrv": "g",
    "labelPl": "grams"
  },
  "nutrition": { "id": "23eaf543-56da-4c6e-9a9b-d3496e57825e", "energyKcal": 340.0 }
}
```

`nutrition` can contain `openFoodFactsId`, `energyKcal`, `carbohydrates`, `sugars`, `fat`, `saturatedFat`, `proteins`,
`fiber`, `salt` and `sodium`. A value that is unknown is left out, so `0` means that the product contains none.
With an `openFoodFactsId` the values are per 100 gram, otherwise they belong to the whole amount of the ingredient.

## Book

| Field                         | Description                                       |
|-------------------------------|---------------------------------------------------|
| `id`, `label`                 | ID and name                                       |
| `visible`                     | Whether other accounts can see it                 |
| `cover`                       | Image, taken from one of its recipes              |
| `recipeCount`                 | Number of recipes                                 |
| `subscriberCount`             | Number of subscribers                             |
| `ownedBy`                     | [Account](#account), short form                   |
| `createdOn`, `lastModifiedOn` | Dates                                             |
| `version`                     | Increases with changes                            |

- `POST /v3/books` takes `{"label": "Baking"}`. The new book is private. `400` if the name is empty.
- `PUT /v3/books/{id}` takes `label`, `visible` or both.
- `PUT /v3/books/{bookId}/recipes/{recipeId}` adds a recipe and `DELETE` removes it. `PUT` and `DELETE` with
  `/v3/books/{id}/subscriber` subscribe and unsubscribe. All of them answer `204`, also if nothing had to be changed.

`GET /v3/books` returns your own and subscribed books, `GET /v3/books/own` only your own.
[Recipes, books and stories](../usage/content.md#books) explains who can see a book.

## Story

Lists contain `id`, `label` and `cover`, which is the cover of the recipe. `GET /v3/stories/{id}` adds `content`, `recipe`
in its short form and `ownedBy`.

A story draft has the same fields and `originId`, the ID of the story it changes. `PUT /v3/story-drafts/{id}` takes
`label`, `content` and `recipe`, which is the ID of a recipe here. As in recipe drafts, missing fields stay as they are
and `null` clears a field.

To publish a story:

1. `POST /v3/story-drafts` returns the ID of an empty draft. To change an existing story, use `POST /v3/stories/{id}`
   instead.
2. `PUT /v3/story-drafts/{id}` fills it, for example with
   `{"label": "Sunday lunch", "content": "...", "recipe": "<recipe id>"}`.
3. `POST /v3/story-drafts/{id}` publishes it and returns the ID of the story. It answers `400` with the names of the missing
   fields if one of the three is not set, and `409` if [somebody else changed the
   story](recipes.md#somebody-else-changed-it) in the meantime.

## Categories, tags and units

| Object         | Fields                                                                                             |
|----------------|----------------------------------------------------------------------------------------------------|
| Category       | `id`, `label`, `recipeCount`, `cover`                                                              |
| Category group | `id`, `label`, `categories`                                                                        |
| Tag            | `id`, `label`, `recipeCount`, `cover`                                                              |
| Unit           | `id`, `unitRef`, `labelSg` (singular), `labelPl` (plural) and their abbreviations `labelSgAbrv`, `labelPlAbrv` |

`GET /v3/categories` leaves out categories without recipes. To let a user choose from all of them, use
`GET /v3/category-groups`.

A unit exists once per language, each with its own ID. `unitRef` is the same for all languages.

## Recipe of the day

`GET /v3/highlights?diet=Vegan` returns entries with `id`, `date`, `diet` and `recipe` in its short form. Sort by
`CreatedOn` in `Descending` order to get the current day first.

## Rating

`GET /v3/ratings/{recipeId}` answers `204` without content if nobody has rated the recipe yet. Otherwise:

```json
{
  "recipeId": "e0e05b50-219b-403a-bafd-b207cfb4144e",
  "star1": 0,
  "star2": 0,
  "star3": 0,
  "star4": 1,
  "star5": 0,
  "total": 1,
  "average": 4.0,
  "ownRating": 4.0
}
```

`star1` to `star5` count the ratings with that many stars. `ownRating` is missing if you have not rated the recipe. To
rate it, send `{"rating": 4}` with `PUT`.

## Search result

`GET /v3/search?query=pan&language=en&filter=Recipe,Book` returns entries with `id`, `label`, `source` and `cover`:

```json
{
  "id": "e0e05b50-219b-403a-bafd-b207cfb4144e",
  "source": "Recipe",
  "label": "Pancakes",
  "cover": "/v3/recipes/e0e05b50-219b-403a-bafd-b207cfb4144e/files/f18a6d2b-2a0c-434e-a95d-a0116adb355e"
}
```

`source` is one of the values of `filter`. Unlike in other objects, `cover` is only the path. Without `filter`, the
answer is `400`.

## Account

Other accounts are returned in a short form with `id`, `displayName`, `username` and `avatar`.

`GET /v3/accounts/self` and the list for admins add `email`, `diet`, `roles`, `enabled`, `verified`, `createdOn`,
`lastActivity` and `firstLogin`. `firstLogin` is `true` after the first login of an account, until it renews its token or
logs in again.

`PUT /v3/accounts/{id}` takes any of these fields:

| Field                        | Description                                                                             |
|------------------------------|-----------------------------------------------------------------------------------------|
| `displayName`                | Name that others see. `400` if it is empty. The username cannot be changed              |
| `diet`                       | Preferred diet                                                                          |
| `email`                      | New address. `400` if it is not valid, `409` if another account uses it, regardless of upper and lower case. Needs `oldPassword`, except for admins who change another account |
| `newPassword`                | New password. Needs `oldPassword`. `400` if the new one does not meet the [requirements](../administration/accounts.md#passwords-and-sessions). Ends all other sessions |
| `oldPassword`                | The current password. `400` if it is missing but needed, `409` if it is wrong |

`POST /v3/accounts/self/delete` takes `{"password": "..."}` and deletes the own account with everything that belongs to it,
such as recipes, books and stories. This cannot be undone. It answers `204`, `409` if the password is wrong, and also `409`
for the last admin. Drop all tokens afterwards.

If the address changes, the old one gets a mail about it. This needs registration or password recovery to be
[turned on](../configuration/features.md).

`POST /v3/registration` takes `username`, `displayName`, `password` and `email` and returns `true`. It answers `409` if the
username or email address is taken, regardless of upper and lower case, also by a registration whose verification link is
still valid. It answers `400` if a name is empty, the email address is not valid or the password does not meet the
[requirements](../administration/accounts.md#passwords-and-sessions).

`PUT /v3/recovery/password/reset` takes `{"email": "anna@example.com"}`. It always answers `true`, also if there is no
such account.

## Sessions

`GET /v3/auth/sessions` returns one entry per login with `id`, `createdAt`, `lastModifiedAt` (the last renewal),
`expiresAt`, `revoked` and `userAgent`.

The claim `sid` of an access token is the `id` of its session. A client can use it to mark the current session in the list.

!!! note "Older servers"

    Up to version 6.3.3, access tokens have no `sid`. The sessions contain `tokenHash` instead, the hash of the refresh token.

## Share links and tokens

`POST /v3/share/{id}` returns a short link as plain text, for example `https://flavormate.example.com/s/4_Wf7LQ`. It
redirects to a page with the recipe. The page also opens the app with an address of this form:

```text
flavormate://open?server=<server>&type=recipe&id=<recipe>&token=<token>
```

With that token, a client can load the recipe without an account from
`GET /v3/share/{token}/{id}/in-app?language=en` and its images from
`GET /v3/share/{token}/{id}/file/{fileId}?resolution=...`. `ownedBy` of such a recipe contains only the `displayName`.

`POST /v3/bring/{recipeId}` returns a link for Bring!, also as plain text. It is valid for 5 minutes by default.

`GET /v3/tokens` lists the tokens behind these links:

| Field                    | Description                                         |
|--------------------------|-----------------------------------------------------|
| `id`                     | ID for `DELETE /v3/tokens/{id}`                     |
| `type`                   | `SHARE`, `BRING`, `RESET` or `VERIFY`               |
| `resource`               | ID of the recipe, or of the account for the last two |
| `createdAt`, `expiresAt` | Dates                                               |
| `revoked`                | Whether it was revoked                              |

After a token was deleted or has expired, its short link answers `404` and the address behind it `401`. While the account that
created a link is disabled, the address answers `401`, too.
