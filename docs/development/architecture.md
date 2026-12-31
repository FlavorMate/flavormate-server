# Architecture

The server is written in Kotlin on Quarkus. The code is in `src/main/kotlin/de/flavormate/`:

| Package       | Content                                                                            |
|---------------|------------------------------------------------------------------------------------|
| `features/`   | The core: recipes, drafts, stories, books, accounts, categories, search            |
| `extensions/` | Mostly optional parts: import and export, OIDC, share, Bring!, ratings, registration |
| `core/`       | Login, background jobs, encryption, version                                        |
| `shared/`     | Base classes and services used everywhere                                          |

## Path of a request

```mermaid
flowchart LR
  C[Controller] --> S[Service]
  S -- reads --> Q[QueryService]
  S -- writes --> M[MutationService]
  Q --> R[Repository]
  M --> R
  R --> DB[(PostgreSQL)]
  M --> F[(Files)]
```

- The **controller** defines paths, parameters and the required role.
- The **service** is a thin facade and opens the transaction.
- The **query service** reads. The **mutation service** writes and checks ownership with
  `AuthorizationDetails.isAdminOrOwner(entity)`.
- **Mappers** turn entities into DTOs. They are written by hand.

## Drafts

Changes to recipes and stories go through [drafts](../api/recipes.md). A new recipe field therefore has to be added in
several places: the recipe and draft entities, their DTOs, the mappers in both directions, `saveRecipe` and usually the
import and export models. [Adding fields and endpoints](extending.md) lists them all.

## Errors and transactions

Errors for the client are thrown as one of the exceptions in `exceptions/FException.kt`, for example
`FNotFoundException`. `ExceptionHandler` turns them into the [error response](../api/errors.md). Every other
exception becomes a `500` with a generic message.

!!! warning "Only throw unchecked exceptions"

    `@Transactional` rolls back for unchecked exceptions such as `FException`, but not for checked ones such as
    `IOException`. Kotlin does not point them out. Catch them and throw an `FException` instead, otherwise everything
    changed before is saved although the request failed.

## Files

Images are stored below `FLAVORMATE_PATHS_FILES`, in nested folders derived from the ID of the image. File changes that
must match the database go through `TransactionService`, which runs them only after the transaction was committed.
[Live updates](../api/live-updates.md) are sent the same way, after the files, so that clients can load the change
immediately.

An upload stores only the original. `ImageCron` creates the smaller versions shortly afterwards.

## Authentication

`CustomAwareJWTAuthMechanism` looks at the issuer of a token. Tokens of the server itself are checked by SmallRye JWT, all
others by the matching OIDC provider from the database.

Share, Bring!, recovery and registration links carry their token in the path. `AuthHeaderFilter` moves it to the
`Authorization` header, using a fixed position per controller. Changing one of these paths means changing the position as
well. New public endpoints also have to be added to `ValidationFilter` and the matching `PublicFilter`.
[Authentication and access](authentication.md) explains tokens, roles and the filters.

## Add an optional feature

1. Add an entry to `FeatureType`.
2. Add its key and environment variable under `flavormate.features` in `application.yaml`.
3. Add a path check to `FeatureRequestFilter`, which answers with `404` while the feature is off.
4. Document the variable in [Optional features](../configuration/features.md), in
   [Environment variables](../configuration/environment.md) and in the README.

## Add an import or export plugin

Implement `IEPlugin` as an `@ApplicationScoped` class. It is found automatically. Plugins work with the neutral models
`IERecipe` and `IERecipeDraft` and never with entities. Every text in the plugin's metadata needs a translation for each
`Language`, otherwise creating the plugin fails. [Import and export plugins](plugins.md) has a complete example.

## Database

Flyway applies the migrations in `src/main/resources/db/migration` on startup. They are named
`V<app version>_<number>__<description>.sql`, for example `V6.2.0_001__update_categories.sql`, and their tables start
with `v3__`.

The global search reads from the view `v3__search_index`. Changes to searchable entities may need a migration that
redefines it.

The tables are described in [Data model](data-model.md).

## Texts and pages

Emails and public pages are Qute templates in `src/main/resources/templates`. Their texts are declared in
`AppMessages.kt` and translated in `messages/msg.properties` (English) and `messages/msg_de.properties` (German). See
[Translations](translations.md).

All pages follow the design of the app. They are built with [Beer CSS](https://www.beercss.com), a CSS
framework for Material 3 Expressive. All files are part of the server, nothing is loaded from other hosts:

| File                               | Content                                                                    |
|------------------------------------|----------------------------------------------------------------------------|
| `templates/layouts/material.html`  | The frame around every page                                                |
| `templates/layouts/card.html`      | The frame of pages with a single card, such as setting a password. Contains their icons |
| `templates/links/invalid.html`     | The page for links that no longer work, see below                          |
| `templates/share/recipe.html`      | The page of a shared recipe                                                |
| `templates/share/icons.html`       | Its icons, as SVG symbols                                                  |
| `META-INF/resources/beercss-*/`    | Beer CSS, unchanged                                                        |
| `META-INF/resources/css/theme.css` | The colors, taken from the default color scheme of the app                 |
| `META-INF/resources/css/page.css`  | The layout of all pages                                                    |
| `META-INF/resources/css/card.css`, `recipe.css` | What only these pages need                                    |
| `META-INF/resources/js/recipe.js`  | Scales the amounts and checks off steps. The page is readable without it   |
| `META-INF/resources/js/password.js` | Shows which requirements a password meets. Without it, the browser checks them |

If somebody opens a link of a mail that was used or has expired, `InvalidLinkPageService` replaces the JSON error with
a page. It does this only for requests that ask for `text/html`, like browsers do.

Mails consist of an HTML and a text template with the same name, for example `registration/welcome.html` and
`welcome.txt`, inside `layouts/email.html` and `layouts/email.txt`. Send them with `TemplateService.createMail`. Mail
programs ignore most of CSS, so the HTML uses tables and inline styles.
