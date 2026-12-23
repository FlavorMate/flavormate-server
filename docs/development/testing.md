# Testing

```bash
./gradlew test                                # everything
./gradlew test --tests "*BookTest"            # one class
```

The tests need ImageMagick 7 with support for HEIC and a database. By default, they start PostgreSQL in Docker.

## Without Docker

Use any **empty** PostgreSQL database instead:

```bash
export QUARKUS_DATASOURCE_DEVSERVICES_ENABLED=false
export QUARKUS_DATASOURCE_JDBC_URL=jdbc:postgresql://localhost:5432/flavormate_test
export QUARKUS_DATASOURCE_USERNAME=quarkus
export QUARKUS_DATASOURCE_PASSWORD=quarkus
./gradlew test
```

!!! danger "Never use a database with real data"

    The tests write to the database and do not clean up.

## Two kinds of tests

| Kind          | Used for                                              | Example             |
|---------------|-------------------------------------------------------|---------------------|
| Plain JUnit   | Logic without a database or requests, runs in no time | `DurationUtilsTest` |
| `@QuarkusTest` | Everything that goes through the API or the database | `BookTest`          |

All `@QuarkusTest` classes share one running server and one database. That has consequences:

- **Create your own accounts.** `TestAccounts` gives each one a unique name.
- **Use unique names** for recipes and books you search for. `uniqueLabel("Cake")` creates one.
- **Do not count all rows.** Other tests have created some as well.
- **Do not clean up.** The database is thrown away afterwards.

## Helpers

They are in `src/test/kotlin/de/flavormate/testing/` and go through the API like a client does:

| Helper                                             | Purpose                                                             |
|----------------------------------------------------|---------------------------------------------------------------------|
| `accounts.create()`                                | Create an account. `enabled` and `verified` can be turned off       |
| `login(account)`                                   | Log in, returns `access` and `refresh`                              |
| `givenToken(token)`, `givenJson(token, body)`      | Start a request, without or with a JSON body                        |
| `getJson(token, path)`                             | Send a `GET` request, fails unless the answer is `200`              |
| `createRecipe(token, ...)`, `createBook(token, ...)` | Create a recipe or a book, return the ID                          |
| `createDraft`, `fillDraft`, `publishDraft`, `editRecipe` | The single steps, to test drafts                              |
| `createRecipeWithImage(token)`, `uploadDraftImage` | The same with a generated image                                     |
| `SeededIds`                                        | IDs of some categories and units that the migrations insert         |
| `mailbox.linkSentTo(email)`                        | The link in the only mail sent to an address                        |

A test usually looks like this:

```kotlin
@QuarkusTest
class BookTest {
  @Inject lateinit var accounts: TestAccounts

  @Test
  fun `private books are hidden from others`() {
    val owner = login(accounts.create()).access
    val other = login(accounts.create()).access

    val bookId = createBook(owner)

    givenToken(other).get("/v3/books/$bookId").then().statusCode(403)
  }
}
```

Use `NEW_PASSWORD` where a request sets a password, because the server rejects weak ones.

The first admin exists, too: `login(ADMIN_USERNAME, ADMIN_PASSWORD)`, with the constants from
`IsolatedEnvironmentResource`.

## API description

`docs/api/openapi.yaml` describes the API for clients. It is generated from the controllers and DTOs, so never edit it.
`ApiDescriptionTest` fails if it does not match the code anymore. If the change is intended, update the file and commit it:

```bash
./gradlew test --tests "*ApiDescriptionTest"
cp build/openapi.yaml docs/api/openapi.yaml
```

The difference in Git shows what changed for clients. Whatever they notice belongs in the
[changelog](../api/changelog.md). `ApiDescriptionFilter` corrects what cannot be derived from the code. In development mode,
<http://localhost:8080/q/swagger-ui> shows the description and can send requests.

## Isolation from your own configuration

Tests must never use your `.env` file: the server deletes image folders its database does not know, and the test database
knows none of yours. Three things prevent that:

- Gradle runs the tests in a folder without a `.env` file.
- `IsolatedEnvironmentResource` creates temporary folders and keys and overrides the settings for them.
- `TestIsolationTest` checks that the folders are temporary, that no `.env` file is loaded and that no identity provider
  is configured.

A new setting that points to a folder, a file or an external service has to be overridden there as well.

## Differences from a real server

`src/test/resources/application.yaml` overrides the normal configuration:

- **Scheduled jobs do not run.** Inject the job and call it, e.g. `highlightCron.run()`. The files job skips everything
  that is new, `fileCron.clean(Duration.ZERO)` does not.
- **Imports can only access the internet and `localhost`.** Use `127.0.0.1` to test a blocked address.
- **Mails are not sent.** `MockMailbox` collects them.
- **Stories and Open Food Facts are off**, all other features are on.

To test with other settings, use a profile. This restarts the server and makes the tests slower, so put all tests that need
it in one class:

```kotlin
class StoriesEnabled : QuarkusTestProfile {
  override fun getConfigOverrides() = mapOf("flavormate.features.story.enabled" to "true")
}

@QuarkusTest
@TestProfile(StoriesEnabled::class)
class StoryTest
```
