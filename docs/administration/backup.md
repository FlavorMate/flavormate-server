# Backup

A complete backup has three parts:

| Part              | Why                                                                      |
|-------------------|--------------------------------------------------------------------------|
| The database      | Recipes, accounts, books and everything else except images               |
| The files folder  | Recipe images and avatars, in `FLAVORMATE_PATHS_FILES`                   |
| The configuration | `.env`, the key pair and provider icons. Includes the encryption key     |

## Create a backup

The commands match the [Docker setup](../installation/docker.md) of this documentation. Stop the backend first so that
the database and the files belong together.

```bash
docker compose stop backend
docker compose exec -T postgresql sh -c 'pg_dump -U "$POSTGRES_USER" -Fc "$POSTGRES_DB"' > flavormate.dump
sudo tar czf flavormate-files.tar.gz .env docker-compose.yaml data/backend data/files
docker compose start backend
```

`flavormate-files.tar.gz` contains your passwords and private key. Store it accordingly.

## Restore a backup

!!! danger "Restore the database before the backend starts"

    The server deletes images that the database does not know, already while it starts. Starting it with an empty
    database and restored files removes all images.

In an empty folder that contains both backup files:

```bash
sudo tar xzpf flavormate-files.tar.gz
docker compose up -d --wait postgresql
docker compose exec -T postgresql sh -c 'pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB"' < flavormate.dump
docker compose up -d
```

Recipes can also be [exported](../usage/import-export.md) from the app. That is handy for moving recipes, but does not
replace a backup.
