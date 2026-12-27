# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

FlavorMate backend: a self-hosted recipe management server in Kotlin on Quarkus 4 (JDK 25, PostgreSQL). The client app lives in a separate repo, [flavormate-app](https://github.com/FlavorMate/flavormate-app), and consumes the `/v3/...` REST API.

## Commands

```bash
./gradlew quarkusDev                 # dev mode with hot reload
./gradlew build -x test              # build only; CI runs this and the tests in separate jobs
./gradlew spotlessApply              # format (ktlint + ktfmt Google style, prettier, flexmark)
./gradlew spotlessCheck
./gradlew test                       # needs Docker, or an empty PostgreSQL: see docs/development/testing.md
./gradlew test --tests "*AuthControllerTest"      # one class
./gradlew test --tests "*AuthControllerTest.login*" # some of its tests

# Uber-jar, as attached to releases
./gradlew build -Dquarkus.package.jar.type=uber-jar -Dquarkus.package.jar.add-runner-suffix=false -x test
# Docker image (after a build)
docker build -f src/main/docker/Dockerfile.jvm -t flavormate .
```

- Plain unit tests need nothing. `@QuarkusTest` classes share one app and one database, so create accounts with `TestAccounts` (unique names) instead of cleaning up, and don't rely on the number of existing rows. `testing/TestRecipes.kt` and `TestImages.kt` create recipes, drafts, books and images through the API.
- Image tests run `magick`, so ImageMagick has to be installed.
- Stories and Open Food Facts are disabled in tests. `StoryTest` enables stories with a `@TestProfile`, which restarts the app.
- Test setup is in `src/test/resources/application.yaml` and `testing/IsolatedEnvironmentResource.kt`. It must keep tests away from a local `.env`: `FileCron` deletes folders unknown to the database on startup, which would wipe real images. The scheduler is off in tests, call jobs directly.
- `assemble`/`build` copies `.scripts/pre-commit` into `.git/hooks`. The hook runs `spotlessApply` and re-adds the staged files in full, so partially staged files end up fully staged.
- Spotless uses `ratchetFrom("HEAD")`, so it only touches files changed since HEAD. It also adds the `/* Licensed under AGPLv3 2024 - <year> */` header.

### Running locally

Dev services are disabled outside tests, so you need your own PostgreSQL. Configuration comes from `FLAVORMATE_*` environment variables, which Quarkus also reads from a git-ignored `.env`. `examples/.env.template` is the starting point: required variables are active, optional ones commented out, because the server does not start with empty ones. Its paths and database host are those of the Docker setup. `src/main/resources/application.yaml` is the authoritative list, and the README documents each variable. `FLAVORMATE_AUTH_PUBLIC_KEY` and `FLAVORMATE_AUTH_PRIVATE_KEY` are paths to `.pem` files.

`FLAVORMATE_SERVER_PATH` feeds `quarkus.http.root-path`, which Quarkus fixes at build time. Setting it only at runtime does not move the API; it has to be set when running the Gradle build.

### Documentation

The user documentation is a [Zensical](https://zensical.org) site: pages in `docs/`, configuration and navigation in `zensical.toml`. Every change to the server includes the matching update there. `docs/development/documentation.md` lists which change belongs on which page.

```bash
pip install zensical                # in a virtual environment
zensical serve                      # preview on localhost:8000
zensical build --clean --strict     # fails on broken links
```

Write for people running a server or using the API, and check statements against the code. Spotless skips `docs/`, because flexmark breaks admonitions and tabs.

### Branches and releases

Work happens on `dev` and is merged to `main` by PR. The version is set in `build.gradle.kts`. Pushing a `v*` tag builds and publishes the jar and the multi-arch GHCR image. Every push to `dev` that passes the tests publishes the image with the tag `dev`, so never change a migration that was pushed to `dev`, add a new one instead. New or changed environment variables get an entry in the README's migration guide and configuration tables.

## Architecture

Under `src/main/kotlin/de/flavormate/`:

- `features/`: core domain (recipe, recipeDraft, story, storyDraft, book, account, ...)
- `extensions/`: mostly optional functionality (import/export, OIDC, share, bring, ratings, recovery, registration, Open Food Facts)
- `core/`: auth, scheduled jobs (`cron/`), encryption
- `shared/`: base entities, mapper base classes, pagination, cross-cutting services

### Layering within a feature

`Controller` → `XService` (facade, holds `@Transactional`) → `XQueryService` for reads / `XMutationService` for writes → Panache repository. Sub-resources such as files have their own service trio in `services/file` or `services/id`.

- Entities extend `CoreEntity` (string UUID id) → `TracedEntity` (version, timestamps) → `OwnedEntity` (`ownedBy`). They are created through `create(...)` companion functions.
- Mapping is hand-written in `object`s extending `BasicMapper`, `OwnedMapper` or `L10nMapper` (`shared/interfaces/Mapper.kt`). Use `L10nMapper` when output depends on the request's `language`, as with categories.
- List endpoints take a `Pagination` bean and return `PageableDto.fromQuery(...)`. Sortable columns must be whitelisted in `shared/constants/AllowedSorts.kt`.
- Errors are thrown as `F*Exception` (`exceptions/FException.kt`) and converted to `ExceptionDto`. Pass a `code` from `ErrorCode` if a client could react to it, and list new ones in `docs/api/errors.md`. Any other exception reaches the client only as a generic message and is logged at debug level.
- Role checks use `@RolesAllowed(RoleTypes.X_VALUE)` on controllers. Ownership is checked by hand in mutation services with `AuthorizationDetails.isAdminOrOwner(entity)`.
- Times are `Instant`, so the API sends them in UTC. `LocalDateTime` has no time zone and must not be used in entities or DTOs.
- Requests at the same time must not fail or bypass a check: load the entity with `findByIdForUpdate`, or use `LockService` if there is no row to lock yet.
- `PUT` sets and `DELETE` removes, never toggle. A successful `DELETE` answers `204`, an unknown object `404`.
- `docs/api/openapi.yaml` is generated, never edit it. `ApiDescriptionTest` fails if the API changed and names the command to update it. `ApiDescriptionFilter` corrects what cannot be derived from the controllers. Operations are named after the controller methods, so these have to be unique.
- Jackson 3 is used: databind classes come from `tools.jackson.*`, annotations still from `com.fasterxml.jackson.annotation`. `CustomObjectMapper` replaces the Quarkus default mapper.

### Drafts

Recipes and stories are not edited directly. A client creates a draft (new, or from an existing entity via `originId`), sends partial `PUT` updates to it, then `POST`s `/v3/recipe-drafts/{id}` to publish. `RecipeDraftMutationService.createOrUpdateRecipe` copies the draft onto the recipe, syncs files, categories, tags and their covers, then deletes the draft. A new recipe field therefore has to be added to the recipe and draft entities, the DTOs, the mappers in both directions, `saveRecipe`, and usually the import/export models.

In draft update DTOs, a null field means "not sent, leave unchanged". Clearable fields are `Optional`, where empty means "clear the value".

### Files and images

Files live on disk, not in the database, under `FLAVORMATE_PATHS_FILES/<FilePath>/<id[0..2]>/<id[2..4]>/<id>/`, handled by `FileService`. File changes that must match the database go through `TransactionService`: call `initialize()` inside the transaction and add lambdas to `pendingOperations`, which run only after a commit.

Uploaded recipe images are first stored as the original only and flagged temporary. `ImageCron` generates the WebP `ImageResolution` variants every 15 seconds, and until then the original is served whatever resolution was requested.

### Authentication

- `CustomAwareJWTAuthMechanism` picks the mechanism by the token's issuer: the server's own JWTs go to SmallRye JWT, all others to OIDC. `OIDCTenantResolver` then looks up the provider in the database by issuer and client id.
- Share, bring, recovery and registration links carry a token in the URL path. `AuthHeaderFilter` moves it into the `Authorization` header using hard-coded path segment indices per controller, so changing those routes means updating the indices.
- These tokens are stored hashed. `ValidationFilter` rejects revoked ones and the `PublicFilter` subclasses check that a token matches the requested id. Both list the protected controller methods explicitly, so new public endpoints must be added there.

### Feature flags

Optional features are off by default. Adding one takes a `FeatureType` entry, a key under `flavormate.features` in `application.yaml`, and a path check in `FeatureRequestFilter`, which returns 404 for disabled features.

### Import/export plugins

`extensions/importExport` discovers every CDI bean implementing `IEPlugin` (currently FlavorMate, LD+JSON and Nextcloud Cookbook). Plugins work only with the neutral `IERecipe` / `IERecipeDraft` models. `IEPluginManager` handles temp directories and conversion to and from entities. Imports create drafts, not recipes. `IEPluginMetadata` throws at construction if any text lacks a translation for one of the `Language` entries.

### Database

Flyway migrations run at startup from `src/main/resources/db/migration`, named `V<app version>_<nnn>__<description>.sql`. Tables use the `v3__` prefix. Global search reads from the SQL view `v3__search_index`, so changes to searchable entities may need a migration that redefines the view.

### Localization and server-rendered pages

Emails and public pages (share, recovery, registration) are Qute templates in `src/main/resources/templates`. Their texts are declared in `AppMessages.kt` and translated in `messages/msg.properties` (English) and `msg_de.properties`.
