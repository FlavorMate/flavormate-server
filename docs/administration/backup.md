# Backup

A complete backup has three parts:

| Part              | Why                                                                      |
|-------------------|--------------------------------------------------------------------------|
| The database      | Recipes, accounts, books and everything else except images               |
| The files folder  | Recipe images and avatars, in `FLAVORMATE_PATHS_FILES`                   |
| The configuration | `.env`, the key pair and provider icons. Includes the encryption key     |

## Create a backup

Stop the server first so that the database and the files belong together.

=== "Docker"

    The commands match the [Docker setup](../installation/docker.md) of this documentation.

    ```bash
    docker compose stop backend
    docker compose exec -T postgresql sh -c 'pg_dump -U "$POSTGRES_USER" -Fc "$POSTGRES_DB"' > flavormate.dump
    sudo tar czf flavormate-files.tar.gz .env docker-compose.yaml data/backend data/files
    docker compose start backend
    ```

=== "JAR"

    Stop the server, then run this in the folder with the JAR. Replace the key paths with yours. If you set
    `FLAVORMATE_PATHS_FILES` or `FLAVORMATE_PATHS_PROVIDERS`, save those folders instead of `~/.flavormate`.

    ```bash
    pg_dump -h localhost -U flavormate -Fc flavormate > flavormate.dump
    tar czf flavormate-config.tar.gz .env publicKey.pem privateKey.pem
    tar czf flavormate-files.tar.gz -C ~ .flavormate
    ```

    Start the server again afterwards.

The archives contain your passwords and private key. Store them accordingly.

## Restore a backup

!!! danger "Restore the database before the server starts"

    The server deletes images that the database does not know, already while it starts. Starting it with an empty
    database and restored files removes all images.

=== "Docker"

    In an empty folder that contains both backup files:

    ```bash
    sudo tar xzpf flavormate-files.tar.gz
    docker compose up -d --wait postgresql
    docker compose exec -T postgresql sh -c 'pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB"' < flavormate.dump
    docker compose up -d
    ```

=== "JAR"

    Create an empty database and its user as in the [installation](../installation/jar.md). In the folder with the JAR and
    the backup files:

    ```bash
    pg_restore -h localhost -U flavormate -d flavormate flavormate.dump
    tar xzpf flavormate-config.tar.gz
    tar xzpf flavormate-files.tar.gz -C ~
    ```

    Then start the server. Use the same version of the server as before, or a newer one.

## Check the result

Log in, open a recipe with an image and compare the number of recipes. Do this once with a copy on another computer, before
you need the backup. Without the original `FLAVORMATE_DB_ENCRYPTION_KEY`, the stored client secrets of
[identity providers](../configuration/oidc.md) cannot be read, and shared links stop working.

Recipes can also be [exported](../usage/import-export.md) from the app. That is handy for moving recipes, but does not
replace a backup.
