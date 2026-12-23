# Releasing

GitHub Actions builds and publishes a release when a tag that starts with `v` is pushed.

## Before the release

1. Set `version` in `build.gradle.kts`. The server reports this number at `/v3/version`. It is also part of
   `openapi.yaml`, which has to be [updated](testing.md#api-description). If existing clients can fail with
   the new version, raise the **major** version: the app refuses servers with another one, so it needs a release, too.
2. Name [migrations](data-model.md#change-the-database) after the version, for example `V7.1.0_001__add_source.sql`.
3. Add new or changed environment variables to the migration guide and the tables in the `README.md` and to
   [Environment variables](../configuration/environment.md). [Upgrading](../administration/upgrading.md) sends admins to the
   migration guide.
4. Check that the [changelog](../api/changelog.md) has a section for the version, with everything clients have to change.
5. Check that the tests of the last push to `dev` have passed, and try the image with the tag `dev`.
6. Merge `dev` into `main` with a pull request. This also publishes the documentation if it changed.

!!! note "The merge does not run the tests"

    Tests run for pushes to every branch **except** `main`, and again for the tag of a release.

## Publish it

Tag the merge commit on `main`. The tag has to match the version in `build.gradle.kts`, nothing checks that:

```bash
git switch main && git pull
git tag v7.1.0
git push origin v7.1.0
```

The workflow runs the tests first. If one fails, nothing is published. For a temporary problem, use **Re-run failed jobs** in
the Actions tab, the tag can stay. After the tests, the workflow

- builds `flavormate-server.jar` and attaches it to a new GitHub release with generated notes,
- builds the Docker image for `linux/amd64` and `linux/arm64`,
- tags the image with `7.1.0`, `7.1`, `7` and `latest`.

Servers that use the tag `7` receive the version with their next `docker compose pull`. If it adds a **required** variable,
they do not start anymore until their admin sets it. Avoid that within a major version.

## Workflows

| File                    | Runs on                                       | Does                                              |
|-------------------------|-----------------------------------------------|---------------------------------------------------|
| `test-workflow.yaml`    | Push to any branch except `main`              | Runs the tests, then builds the JAR. For `dev`, it then publishes the Docker image with the tag `dev` |
| `docs-workflow.yaml`    | Push to `main` that changes the documentation, or by hand | Publishes this documentation          |
| `release-workflow.yaml` | Tag that starts with `v`                      | Runs the tests, then publishes the JAR and the Docker image |
| `clean-workflow.yaml`   | By hand                                       | Deletes Docker images without a tag               |

A new push to a branch cancels a test run of the same branch that has not finished yet.

Dependabot suggests updates of libraries and GitHub Actions every week as pull requests to `dev`.
