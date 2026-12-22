# Login with an identity provider

This page is for developers of clients. To set up a provider, see [OpenID Connect](../configuration/oidc.md).

The client talks to the provider itself, using the authorization code flow with PKCE. The FlavorMate server exchanges the
code, because only the server knows the client secret, and trades the provider's ID token for its own tokens.

```mermaid
sequenceDiagram
  participant C as Client
  participant P as Provider
  participant S as FlavorMate server
  C->>S: GET /v3/oidc2
  S-->>C: Providers
  C->>P: Login in the browser
  P-->>C: Code
  C->>S: POST /v3/oidc2/exchange-code
  S->>P: Code and client secret
  P-->>S: ID token
  S-->>C: ID token
  C->>S: GET /v3/oidc2/login with the ID token
  alt Login is linked
    S-->>C: Access and refresh token
  else Not linked yet
    S-->>C: 404
    C->>S: POST /v3/oidc2/link with the ID token
    S-->>C: Access and refresh token
  end
```

## 1. List the providers

`GET /v3/oidc2` needs no token and returns a list without `metadata`:

| Field         | Description                                                             |
|---------------|-------------------------------------------------------------------------|
| `id`          | ID of the provider                                                      |
| `label`       | Name to show on the login button                                        |
| `icon`        | Icon, encoded as Base64. Missing if there is none                       |
| `url`         | Address of the provider's discovery document                            |
| `issuer`      | Issuer                                                                  |
| `clientId`    | Client ID to use for the login                                          |
| `redirectUri` | Redirect address to use for the login                                   |

## 2. Log in at the provider

Open the provider's authorization endpoint with `clientId`, `redirectUri` and a PKCE challenge. Request the `openid`
scope, otherwise there is no ID token. `name` and `email` from the ID token are saved with the link if they are present.

Use `redirectUri` exactly as returned. It is either `flavormate://oauth` or
`https://<server>/v3/oidc2/mobile-redirect`, which redirects to `flavormate://oauth` with all query parameters.

## 3. Exchange the code

`POST /v3/oidc2/exchange-code` needs no token:

```json
{
  "issuer": "https://auth.example.com/application/o/flavormate/",
  "clientId": "my-client-id",
  "code": "<code>",
  "codeVerifier": "<PKCE verifier>",
  "redirectUri": "flavormate://oauth"
}
```

The answer is the provider's ID token as plain text. `404` means that no provider has this `issuer` and `clientId`. If the
provider rejects the code, for example because it has expired or was used before, the answer is `400`. Start the login again
in that case. `500` means that the provider cannot be reached or refuses the server, for example because of a wrong client
secret. The reason is in the server log.

## 4. Log in at the server

Send the ID token to `GET /v3/oidc2/login`:

```http
Authorization: Bearer <ID token>
```

If the login is linked to an account, the answer is the same token pair as for a
[login with a password](index.md#authentication). From here on, the provider is no longer needed: renew the session with
`POST /v3/auth/refresh`.

## 5. Link an account

`404` in step 4 means that the login is not linked yet. Ask for the username and password of the FlavorMate account and
send them to `POST /v3/oidc2/link`, again with the **ID token** in the `Authorization` header:

```json
{ "username": "anna", "password": "..." }
```

The answer is a token pair, so no second login is needed. Accounts are never created here. A wrong username or
password is answered with `401`.

A login belongs to only one account. If it is already linked to another one, the answer is `409`. That account has to remove
the link first. An account can have several logins.

!!! warning "Not with an access token of the server"

    `/v3/oidc2/login` and `POST /v3/oidc2/link` accept only ID tokens of a provider. With an access token of the
    FlavorMate server they answer `403`.

## Manage links

These requests need a normal access token:

- `GET /v3/oidc2/link` lists the links of the account with `providerId`, `providerName`, `subject`, `issuer`, `name`,
  `createdOn` and `icon`. `name` is the email address from the provider if there is one.
- `DELETE /v3/oidc2/link/{providerId}/{subject}` removes one and returns `true`, or `false` if it does not exist.
