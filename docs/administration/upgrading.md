# Upgrading

1. Make a [backup](backup.md).
2. Read the [migration guides](https://github.com/FlavorMate/flavormate-server#migration-guides) of all versions between
   yours and the new one. They list new and changed environment variables.
3. Install the new version.

    === "Docker"

        For a new major version, change the image tag in `docker-compose.yaml` first.

        ```bash
        docker compose pull
        docker compose up -d
        ```

    === "JAR"

        Replace `flavormate-server.jar` with the one from the
        [new release](https://github.com/FlavorMate/flavormate-server/releases) and restart the server.

The server updates the database by itself on startup. There is no way to undo this, so going back to an older version
means restoring the backup.

## From version 2

Version 3 changed the database completely. Move your data with the
[FlavorMate migrator](https://github.com/FlavorMate/flavormate-migrator), which leaves the old data untouched, and update
your configuration as described in the migration guide for version 3.
