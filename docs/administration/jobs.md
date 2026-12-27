# Background jobs

The server runs these jobs by itself. Times are in the time zone of the server, which is usually UTC in a container.

| Job              | When                       | What it does                                                                                  |
|------------------|----------------------------|-----------------------------------------------------------------------------------------------|
| Images           | Every 15 seconds           | Creates the smaller versions of newly uploaded recipe images, up to 10 recipe and 10 draft images per run |
| Open Food Facts  | Hourly, on startup         | Loads nutrition values, if the [feature](../configuration/features.md) is on                  |
| Highlights       | Midnight, on startup       | Picks the recipes of the day for each diet and deletes old ones                               |
| Recipes          | Midnight, on startup       | Tidies up recipe addresses and descriptions, deletes unused nutrition values and servings                  |
| Tags             | Midnight, on startup       | Deletes unused tags, normalizes tag names and merges tags with the same name                                                  |
| Tokens           | Midnight, on startup       | Deletes expired tokens and login sessions                                                     |
| Files            | 5 seconds past midnight, on startup | Deletes image folders without a database entry and database entries without a file, replaces covers that were deleted, gives failed images another try |

!!! danger "The files job deletes data"

    It compares the files folder with the database. Never start a server whose database does not belong to its files
    folder. See [Backup](backup.md#restore-a-backup) for the safe order when restoring.

After an update from version 6, the files job once removes the versions of small images that are larger than the image itself.
They only took up space.

The files job skips folders and database entries that are less than an hour old, because an upload or import could still be
running. What is left over from a failed upload is therefore deleted in one of the next runs.

Until the images job has processed an upload, the server delivers the original image in every size. An image that cannot be
processed is tried 5 times, always after the images that have not failed yet. The files job allows 5 more attempts, in case the cause
was temporary, such as a full disk.

The tokens job covers links such as those of shared recipes. An expired token or session cannot be used, even before the
job has deleted it.
