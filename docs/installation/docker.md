# Docker

The image is published for `linux/amd64` and `linux/arm64` as `ghcr.io/flavormate/flavormate-server`. Tags follow the
release version: `7` is the latest 7.x release, `7.0` the latest 7.0.x release and `7.0.0` one exact release. Avoid
`latest`, because it also installs new major versions without asking. The tag `dev` is only for
[testing the next version](#test-the-next-version).

## 1. Create the folders

```bash
mkdir -p flavormate/data/{backend,files,postgresql}
cd flavormate
```

## 2. Create the key pair

The server signs its login tokens with an RSA key pair.

```bash
openssl genrsa -out rsaPrivateKey.pem 2048
openssl rsa -pubout -in rsaPrivateKey.pem -out data/backend/publicKey.pem
openssl pkcs8 -topk8 -nocrypt -inform pem -in rsaPrivateKey.pem \
  -outform pem -out data/backend/privateKey.pem
rm rsaPrivateKey.pem
```

The container runs as user and group `185`. On a Linux host, that user must be able to read the keys and write to the
files folder:

```bash
sudo chown -R 185:185 data/backend data/files
sudo chmod 600 data/backend/privateKey.pem
```

## 3. Create the `.env` file

```bash title=".env"
FLAVORMATE_SERVER_URL=https://flavormate.example.com

FLAVORMATE_GENERAL_ADMIN_DISPLAY_NAME=Admin
FLAVORMATE_GENERAL_ADMIN_USERNAME=admin
FLAVORMATE_GENERAL_ADMIN_PASSWORD=change-me
FLAVORMATE_GENERAL_ADMIN_EMAIL=admin@example.com

FLAVORMATE_DB_HOST=postgresql
FLAVORMATE_DB_DATABASE=flavormate
FLAVORMATE_DB_USER=flavormate
FLAVORMATE_DB_PASSWORD=change-me
# openssl rand -base64 32
FLAVORMATE_DB_ENCRYPTION_KEY=

FLAVORMATE_AUTH_PUBLIC_KEY=/opt/app/publicKey.pem
FLAVORMATE_AUTH_PRIVATE_KEY=/opt/app/privateKey.pem

FLAVORMATE_PATHS_FILES=/opt/files
```

Fill in `FLAVORMATE_DB_ENCRYPTION_KEY` with the output of `openssl rand -base64 32`. All other settings are listed in
[Environment variables](../configuration/environment.md).

!!! warning "Set `FLAVORMATE_PATHS_FILES`"

    Without it, images are written inside the container and are lost when the container is recreated.

## 4. Create the `docker-compose.yaml`

```yaml title="docker-compose.yaml"
services:
  backend:
    image: ghcr.io/flavormate/flavormate-server:7
    env_file: .env
    ports:
      - "8080:8080"
    volumes:
      - ./data/backend/publicKey.pem:/opt/app/publicKey.pem:ro
      - ./data/backend/privateKey.pem:/opt/app/privateKey.pem:ro
      - ./data/files:/opt/files
    restart: unless-stopped
    depends_on:
      postgresql:
        condition: service_healthy

  postgresql:
    image: postgres:18
    environment:
      - POSTGRES_USER=${FLAVORMATE_DB_USER}
      - POSTGRES_PASSWORD=${FLAVORMATE_DB_PASSWORD}
      - POSTGRES_DB=${FLAVORMATE_DB_DATABASE}
    volumes:
      - ./data/postgresql:/var/lib/postgresql
    restart: unless-stopped
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${FLAVORMATE_DB_USER}"]
      interval: 30s
      timeout: 5s
      retries: 5
```

!!! note "PostgreSQL 18 and newer"

    Since version 18, the official image expects the volume at `/var/lib/postgresql`. Up to version 17 it was
    `/var/lib/postgresql/data`.

## 5. Start it

```bash
docker compose up -d
curl http://localhost:8080/v3/version
```

The second command prints the server version once the server is up. `docker compose ps` shows the backend as `healthy` when
it can also reach the database, see [Monitoring](../administration/monitoring.md). The first start creates the database tables and the
admin account from your `.env` file.

For access from outside your network, put a [reverse proxy](reverse-proxy.md) with HTTPS in front of port 8080 and set
`FLAVORMATE_SERVER_URL` to the public address. The server uses that address in links and as the issuer of its login
tokens, so changing it later logs everyone out.

## Test the next version

The tag `dev` contains the current development state. It is replaced with every change that passes the tests, so it can
contain unfinished functions and errors.

!!! danger "Only with a copy of your data"

    The first start changes the database, and there is no way back to an older version. Use a separate folder with its own
    database, and a copy of your images.

1. Create a second installation with the steps above, for example in `flavormate-dev`. Use another port, such as
   `"8081:8080"`, and the image `ghcr.io/flavormate/flavormate-server:dev`.
2. To test with your own data, restore a [backup](../administration/backup.md) there. The
   `FLAVORMATE_DB_ENCRYPTION_KEY` has to be the same.
3. Get the newest state:

    ```bash
    docker compose pull && docker compose up -d
    ```

`/v3/version` already shows the number of the next release. The Git commit in
[`/q/info`](../administration/monitoring.md#technical-information) tells which state is running.
