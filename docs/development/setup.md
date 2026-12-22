# Development setup

## Requirements

- JDK 25
- PostgreSQL
- ImageMagick 7 or newer, with the `magick` command on the `PATH`
- Docker, only for the tests, the Docker image and [local services](local-services.md)

## Run the server

1. Create a `.env` file in the project root with the
   [required variables](../configuration/environment.md). The [JAR installation](../installation/jar.md) has a complete
   example and shows how to create the key pair. Git ignores `.env` and `.pem` files.
2. Start the server with hot reload:

    ```bash
    ./gradlew quarkusDev
    ```

[Local services](local-services.md) shows how to start a database, a mail server and an identity provider with Docker.

!!! warning "Keep your keys out of `src/main/resources`"

    Everything in that folder is packed into the JAR and the Docker image, even if Git ignores it. Store the `.pem` files
    somewhere else, for example in the project root.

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
branch other than `main`. If a test fails, the run has a `test-report` to download. [Testing](testing.md) explains how to
write tests and how to run them without Docker.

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

!!! note "Image formats in the Docker image"

    The libraries in `Dockerfile.jvm`, such as `libheif`, look unused but are not. Alpine installs ImageMagick's support
    for a format only if the matching library is installed. Removing one removes the format, adding one adds it.

## Branches and releases

Work happens on `dev` and reaches `main` by pull request. Pushing a tag that starts with `v` publishes a release. See
[Releasing](releasing.md).
