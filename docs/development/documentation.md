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
| Endpoint, parameter or response    | [API](../api/index.md) and [Endpoints](../api/endpoints.md)                           |
| Import or export plugin            | [Import and export](../usage/import-export.md)                                        |
| Scheduled job                      | [Background jobs](../administration/jobs.md)                                          |
| Required Java, PostgreSQL or tools | [Docker](../installation/docker.md), [JAR](../installation/jar.md) and [Setup](setup.md) |
| Structure or conventions           | [Architecture](architecture.md)                                                       |

New pages also have to be added to `nav` in `zensical.toml`.
