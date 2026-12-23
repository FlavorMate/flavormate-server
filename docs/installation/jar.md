# JAR

Use this if you want to run the server without Docker.

## Requirements

- Java 25
- PostgreSQL
- ImageMagick 7 or newer with WebP support and support for the image formats you upload. The `magick` command must be on
  the `PATH`. On current Ubuntu versions, iPhone photos (HEIC) also need the package `libheif-plugin-libde265`, which is missing if
  you install with `--no-install-recommends`.

## Installation

1. Download `flavormate-server.jar` from the [latest release](https://github.com/FlavorMate/flavormate-server/releases).

2. Create an empty PostgreSQL database and a user that owns it.

3. Create the key pair that signs login tokens:

    ```bash
    openssl genrsa -out rsaPrivateKey.pem 2048
    openssl rsa -pubout -in rsaPrivateKey.pem -out publicKey.pem
    openssl pkcs8 -topk8 -nocrypt -inform pem -in rsaPrivateKey.pem -outform pem -out privateKey.pem
    rm rsaPrivateKey.pem
    ```

4. Create a `.env` file next to the JAR. The server reads it from the directory it is started in.

    ```bash title=".env"
    FLAVORMATE_SERVER_URL=http://localhost:8080

    FLAVORMATE_GENERAL_ADMIN_DISPLAY_NAME=Admin
    FLAVORMATE_GENERAL_ADMIN_USERNAME=admin
    FLAVORMATE_GENERAL_ADMIN_PASSWORD=change-me
    FLAVORMATE_GENERAL_ADMIN_EMAIL=admin@example.com

    FLAVORMATE_DB_HOST=localhost
    FLAVORMATE_DB_DATABASE=flavormate
    FLAVORMATE_DB_USER=flavormate
    FLAVORMATE_DB_PASSWORD=change-me
    # openssl rand -base64 32
    FLAVORMATE_DB_ENCRYPTION_KEY=

    FLAVORMATE_AUTH_PUBLIC_KEY=/path/to/publicKey.pem
    FLAVORMATE_AUTH_PRIVATE_KEY=/path/to/privateKey.pem
    ```

5. Start the server:

    ```bash
    java -jar flavormate-server.jar
    ```

6. Check that it answers with its version:

    ```bash
    curl http://localhost:8080/v3/version
    ```

Images are stored in `~/.flavormate/files` unless you set `FLAVORMATE_PATHS_FILES`. All settings are listed in
[Environment variables](../configuration/environment.md).
