# Local services

Registration, password recovery and [OpenID Connect](../configuration/oidc.md) need a mail server and an identity provider.
This page starts both on your computer with Docker, together with a database. Use it only for development: the passwords are
public.

## Start them

Create this file in an empty folder outside the project:

```yaml title="docker-compose.yaml"
name: flavormate-dev

services:
  postgresql:
    image: postgres:18
    environment:
      - POSTGRES_USER=flavormate
      - POSTGRES_PASSWORD=change-me
      - POSTGRES_DB=flavormate
    ports:
      - "127.0.0.1:5432:5432"
    volumes:
      - postgresql:/var/lib/postgresql

  # Catches all mails
  mailpit:
    image: axllent/mailpit
    ports:
      - "127.0.0.1:1025:1025"
      - "127.0.0.1:8025:8025"

  # Identity provider
  keycloak:
    image: quay.io/keycloak/keycloak:26.8.2
    command: start-dev --http-port=8081
    environment:
      - KC_BOOTSTRAP_ADMIN_USERNAME=admin
      - KC_BOOTSTRAP_ADMIN_PASSWORD=admin
    ports:
      - "127.0.0.1:8081:8081"

volumes:
  postgresql:
```

```bash
docker compose up -d
```

Keycloak needs a few seconds to start. Then create a realm, a client and a user:

```bash
kc() { docker compose exec -T keycloak /opt/keycloak/bin/kcadm.sh "$@"; }

kc config credentials --server http://localhost:8081 --realm master --user admin --password admin
kc create realms -s realm=flavormate -s enabled=true
kc create clients -r flavormate -s clientId=flavormate -s publicClient=true \
  -s 'redirectUris=["flavormate://oauth"]' \
  -s 'attributes={"pkce.code.challenge.method":"S256"}'
kc create users -r flavormate -s username=anna -s enabled=true \
  -s firstName=Anna -s lastName=Example -s email=anna@example.com
kc set-password -r flavormate --username anna --new-password anna
```

## Configure the server

Add this to the `.env` file from the [setup](setup.md#run-the-server) and start the server:

```bash title=".env"
FLAVORMATE_DB_HOST=localhost
FLAVORMATE_DB_DATABASE=flavormate
FLAVORMATE_DB_USER=flavormate
FLAVORMATE_DB_PASSWORD=change-me

FLAVORMATE_FEATURE_REGISTRATION=true
FLAVORMATE_FEATURE_RECOVERY=true
FLAVORMATE_MAILER_FROM=FlavorMate<noreply@example.com>
FLAVORMATE_MAILER_HOST=localhost
FLAVORMATE_MAILER_PORT=1025

FLAVORMATE_AUTH_OIDC[0]_NAME=Keycloak
FLAVORMATE_AUTH_OIDC[0]_ID=keycloak
FLAVORMATE_AUTH_OIDC[0]_URL=http://localhost:8081/realms/flavormate
FLAVORMATE_AUTH_OIDC[0]_CLIENT_ID=flavormate
```

## Try it

Request a new password for the admin account, using the address from `FLAVORMATE_GENERAL_ADMIN_EMAIL`:

```bash
curl -X PUT http://localhost:8080/v3/recovery/password/reset \
  -H 'Content-Type: application/json' -d '{"email": "admin@example.com"}'
```

The mail appears on <http://localhost:8025>. Nothing is sent to the real address.

`curl http://localhost:8080/v3/oidc2` lists Keycloak as a provider. [Login with an identity
provider](../api/identity-providers.md) describes the steps from there. The user is `anna` with the password `anna`.

## Stop them

```bash
docker compose down
```

This keeps the database, but removes the mails and everything in Keycloak. Create the realm again next time. Until then the
server does not start, unless you remove the provider from `.env`. `docker compose down --volumes` deletes the database,
too.
