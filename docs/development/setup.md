# Development setup

## Requirements

- JDK 25
- PostgreSQL
- ImageMagick 7 or newer, with the `magick` command on the `PATH`
- Docker, only for running the tests

## Run the server

1. Create a `.env` file in the project root with the
   [required variables](../configuration/environment.md). The [JAR installation](../installation/jar.md) has a complete
   example and shows how to create the key pair. Git ignores `.env` and `.pem` files.
2. Start the server with hot reload:

    ```bash
    ./gradlew quarkusDev
    ```

!!! danger "Use a separate files folder"

    The server deletes image folders its database does not know. Do not point `FLAVORMATE_PATHS_FILES` at the images of
    a real server.

## Test

```bash
./gradlew test                                       # everything
./gradlew test --tests "*AuthControllerTest"         # one class
./gradlew test --tests "*AuthControllerTest.login*"  # some of its tests
```

The tests start their own PostgreSQL container and ignore your `.env` file. GitHub Actions runs them for every push to a
branch other than `main`. If a test fails, the run has a `test-report` to download.

## Format

```bash
./gradlew spotlessApply
```

Building the project installs a Git hook that does this before every commit. The hook stages the files of the commit
again **in full**, so a partially staged file ends up completely in the commit.

The pages in `docs/` are left out, because the Markdown formatter breaks notes and tabs.

## Build an artifact

=== "Docker image"

    ```bash
    ./gradlew build -x test
    docker build -f src/main/docker/Dockerfile.jvm -t flavormate .
    ```

=== "JAR"

    ```bash
    ./gradlew build -x test \
      -Dquarkus.package.jar.type=uber-jar \
      -Dquarkus.package.jar.add-runner-suffix=false
    ```

To serve the API under a path prefix, set `FLAVORMATE_SERVER_PATH` for the Gradle command.

## Branches and releases

Work happens on `dev` and reaches `main` by pull request. To release, set the version in `build.gradle.kts` and push a tag
that starts with `v`. GitHub Actions then publishes the JAR and the Docker image.
