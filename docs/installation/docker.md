# Docker

The image is published for `linux/amd64` and `linux/arm64` as `ghcr.io/flavormate/flavormate-server`. Tags follow the
release version: `6` is the latest 6.x release, `6.3` the latest 6.3.x release and `6.3.2` one exact release. Avoid
`latest`, because it also installs new major versions without asking.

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
    image: ghcr.io/flavormate/flavormate-server:6
    env_file: .env
    ports:
      - "8080:8080"
    volumes:
      - ./data/backend/publicKey.pem:/opt/app/publicKey.pem:ro
      - ./data/backend/privateKey.pem:/opt/app/privateKey.pem:ro
      - ./data/files:/opt/files
    restart: unless-stopped
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8080/v3/version"]
      interval: 30s
      timeout: 5s
      retries: 5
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

The second command prints the server version once the server is up. The first start creates the database tables and the
admin account from your `.env` file.

For access from outside your network, put a [reverse proxy](reverse-proxy.md) with HTTPS in front of port 8080 and set
`FLAVORMATE_SERVER_URL` to the public address. The server uses that address in links and as the issuer of its login
tokens, so changing it later logs everyone out.
