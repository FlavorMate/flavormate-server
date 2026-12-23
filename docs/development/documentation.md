# Documentation

This site is built with [Zensical](https://zensical.org). The pages are Markdown files in `docs/`, the configuration is
`zensical.toml` in the project root.

## Preview

Zensical needs Python 3.

```bash
python3 -m venv .venv
source .venv/bin/activate
pip install zensical
zensical serve
```

The preview runs at <http://localhost:8000> and reloads when a page changes. Before committing, check for broken links:

```bash
zensical build --clean --strict
```

The result is written to `site/`, which Git ignores.

## Publishing

A merge to `main` that changes the documentation publishes it to
[GitHub Pages](https://flavormate.github.io/flavormate-server/). The workflow is
`.github/workflows/docs-workflow.yaml` and can also be started by hand in the Actions tab. It uses a fixed Zensical
version, which has to be raised there.

If only the deployment fails, repeat it with **Re-run failed jobs** in the Actions tab.

## Keep it up to date

A change to the server includes the matching change to these pages:

| Change                             | Page                                                                                  |
|------------------------------------|---------------------------------------------------------------------------------------|
| Environment variable               | [Environment variables](../configuration/environment.md), plus the README's tables and migration guide |
| Optional feature                   | [Optional features](../configuration/features.md)                                     |
| Endpoint, parameter or response    | [API](../api/index.md), [Endpoints](../api/endpoints.md) and [Requests and responses](../api/models.md) |
| Anything the API accepts or returns | [openapi.yaml](../api/openapi.yaml), see [Testing](testing.md#api-description)       |
| Error code                         | [Errors](../api/errors.md)                                                            |
| Anything a client notices          | [Changelog](../api/changelog.md), in addition to the other pages                      |
| WebSocket message                  | [Live updates](../api/live-updates.md)                                                |
| Import or export plugin            | [Import and export](../usage/import-export.md), [Plugins](plugins.md)                 |
| Field of `recipe.json`             | [The FlavorMate file format](../usage/recipe-format.md)                               |
| Mail or identity provider          | [OpenID Connect](../configuration/oidc.md), [Login with an identity provider](../api/identity-providers.md), [Local services](local-services.md) |
| Text or language                   | [Translations](translations.md)                                                       |
| Log message, health check          | [Monitoring](../administration/monitoring.md)                                         |
| Scheduled job                      | [Background jobs](../administration/jobs.md)                                          |
| Required Java, PostgreSQL or tools | [Docker](../installation/docker.md), [JAR](../installation/jar.md) and [Setup](setup.md) |
| Access rules, books, search, recipes of the day | [Recipes, books and stories](../usage/content.md)                        |
| Token, role or access check        | [Authentication and access](authentication.md)                                        |
| Table or relation                  | [Data model](data-model.md)                                                           |
| Test helper or test configuration  | [Testing](testing.md)                                                                 |
| Workflow or release step           | [Releasing](releasing.md)                                                             |
| Structure or conventions           | [Architecture](architecture.md)                                                       |
| Fixed bug                          | Any page that describes the behavior                                                  |

New pages also have to be added to `nav` in `zensical.toml`.
