# FlavorMate Server

FlavorMate is a self-hosted, open-source recipe management app for iOS, macOS, Android and the web. This site documents
its **server**: the backend that stores recipes, accounts and images and provides the REST API the app talks to.

The app itself lives in [flavormate-app](https://github.com/FlavorMate/flavormate-app).

## Where to start

| I want to...                         | Go to                                                    |
|--------------------------------------|----------------------------------------------------------|
| run a server                         | [Docker](installation/docker.md) or [JAR](installation/jar.md) |
| change a setting                     | [Environment variables](configuration/environment.md)    |
| turn on sharing, stories, imports... | [Optional features](configuration/features.md)           |
| log in with an identity provider     | [OpenID Connect](configuration/oidc.md)                  |
| update to a newer version            | [Upgrading](administration/upgrading.md)                 |
| move recipes in or out               | [Import and export](usage/import-export.md)              |
| build a client                       | [API overview](api/index.md)                             |
| work on the server                   | [Development setup](development/setup.md)                |

## What a server consists of

- **The FlavorMate server**, a Quarkus application, as a Docker image or a JAR
- **PostgreSQL** for all structured data
- **A folder on disk** for images, which are not stored in the database
- **ImageMagick** to convert images, already part of the Docker image

An SMTP server is needed only for registration and password recovery.
