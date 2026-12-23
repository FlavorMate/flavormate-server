# Data model

The most important tables and how they belong together. All names start with `v3__`, which is left out in the diagrams.

## Recipes

```mermaid
erDiagram
  account ||--o{ recipe : owns
  recipe ||--|| recipe__serving : has
  recipe ||--o{ recipe__file : "has images"
  recipe ||--o{ recipe__ingredient_group : has
  recipe__ingredient_group ||--o{ recipe__ingredient_group__item : contains
  recipe__ingredient_group__item }o--o| unit_l10n : "measured in"
  recipe__ingredient_group__item |o--o| recipe__ingredient_group__item__nutrition : has
  recipe ||--o{ recipe__instruction_group : has
  recipe__instruction_group ||--o{ recipe__instruction_group__item : contains
  recipe }o--o{ category : "belongs to"
  recipe }o--o{ tag : "tagged with"
  recipe |o--o{ recipe_draft : "edited in"
```

`recipe_draft` has the same structure below it, in tables that start with `recipe_draft__`. Two differences matter:

- Tags of a draft are plain strings. They become rows in `tag` when the draft is published.
- `origin_id` points to the edited recipe. It is empty for a new recipe. Every account has its own draft of a recipe.

## Everything else

```mermaid
erDiagram
  account ||--o{ account__session : "logged in with"
  account ||--o{ token : creates
  account ||--o{ ext__auth__oidc_mapping : "linked by"
  ext__auth__oidc_provider ||--o{ ext__auth__oidc_mapping : "used by"
  account ||--o{ book : owns
  account }o--o{ book : "subscribes to"
  book }o--o{ recipe : contains
  account ||--o{ story : writes
  recipe ||--o{ story : "is about"
  account ||--o{ recipe__rating : gives
  recipe ||--o{ recipe__rating : receives
  recipe ||--o{ highlight : "recipe of the day"
```

| Table                                | Content                                                                       |
|--------------------------------------|-------------------------------------------------------------------------------|
| `account__session`                   | One row per login, with the hash of the current refresh token                 |
| `token`                              | Hashes of the tokens in share, Bring!, reset and verification links           |
| `ext__url_shortener`                 | Short links (hashed), the encrypted path they redirect to and their token     |
| `ext__off__product`                  | Nutrition values from Open Food Facts                                         |
| `category__l10n`, `category_group__l10n`, `unit_l10n` | Translations, one row per language                           |
| `unit_conversion`                    | Factors between units. Exports use them to convert ingredients to grams       |
| `search_index`                       | A view over everything the global search finds                                |

Flyway keeps its own history in `v3_flyway_schema_history`.

## Base classes

| Class          | Adds to the class above                               | Used by                          |
|----------------|-------------------------------------------------------|----------------------------------|
| `CoreEntity`   | `id`, a UUID as text                                  | Most other tables                |
| `TracedEntity` | `version`, `createdOn`, `lastModifiedOn`              | Sessions, tags, short links      |
| `OwnedEntity`  | `ownedBy`                                             | Accounts, recipes, books, stories, drafts, images |

`version` is used for optimistic locking. Recipes and stories also have a `revision`, which only rises when a draft is
published. A draft remembers it as `origin_revision` to notice changes of somebody else.

An image has to belong to the owner of its recipe or draft, not to the account that uploads it. Otherwise, it is deleted
with the wrong account.

## Change the database

Add a file to `src/main/resources/db/migration` with the next app version and a number, for example
`V7.1.0_001__add_author.sql`. The server applies it on the next start.

- **Use SQL whenever possible.** If a migration needs the encryption key, write it in Kotlin like
  `V7_0_0_005__protect_short_links` in `src/main/kotlin/db/migration`. `MigrationTest` runs migrations on old data.
- **Never change a migration that was pushed to `dev`.** The Docker image with the tag `dev` has already applied it on test
  servers. Flyway compares checksums and refuses to start. Correct it with a new migration.
- Update the entity in the same commit. Hibernate does not create or change tables.
- Test it with a copy of real data, not only with an empty database.

## What a deletion takes with it

The database removes dependent rows itself (`ON DELETE CASCADE`):

| Deleted  | Also deleted                                                                                            |
|----------|---------------------------------------------------------------------------------------------------------|
| Account  | Its recipes, books, stories, drafts, images, ratings, tokens and links to identity providers            |
| Recipe   | Its groups, images, ratings, stories, drafts and recipes of the day. Books, categories and tags lose it  |
| Story    | Its drafts                                                                                              |
| Token    | Its short link                                                                                          |

Four things are not covered by that:

- **Sessions** block the deletion of their account. `AdminMutationService.deleteAccount` removes them first. Every other
  way to delete an account has to do the same.
- **Servings** stay behind, because the recipe refers to them and not the other way round.
- **Files on disk** have to be deleted by the code. `FileCron` removes what is left over.
- **Covers** of books, categories and tags are only emptied. Call `CoverService.updateCovers` after every change to
  recipes or their images to select new ones.

A new table that refers to an account or a recipe needs `ON DELETE CASCADE` as well. Otherwise, deleting them fails.
