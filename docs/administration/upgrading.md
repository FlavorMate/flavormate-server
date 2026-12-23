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

!!! warning "The app needs the same major version"

    An app with version 6 reports that a server with version 7 is incompatible, and the other way round. Tell the people who
    use your server before you install a new major version.

The server updates the database by itself on startup. You can skip versions, for example go from 3.0 directly to the newest
one. Add the variables of all skipped versions first.

If a new required variable is missing, the server does not start and names it in the log. The database is not changed in that
case, so add the variable and start again:

```text
SRCFG00011: Could not expand value FLAVORMATE_DB_ENCRYPTION_KEY in property ...
```

!!! danger "There is no way back without a backup"

    An older version does not start with a newer database and reports `Migrations have failed validation`. To go back, restore
    the backup you made before the update.

## From version 2

Version 3 changed the database completely. Move your data with the
[FlavorMate migrator](https://github.com/FlavorMate/flavormate-migrator), which leaves the old data untouched, and update
your configuration as described in the migration guide for version 3.
