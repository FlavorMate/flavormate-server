# Authentication and access

## Kinds of tokens

All tokens the server creates are JWTs, signed with its private key. The role inside decides what a token is good for.

| Token        | Role                                    | Default lifetime | Stored as a hash in   | Can be revoked |
|--------------|-----------------------------------------|------------------|-----------------------|----------------|
| Access       | Roles of the account, such as `User`    | 5 minutes        | -                     | No             |
| Refresh      | `Refresh`                               | 30 days          | `v3__account__session` | Yes           |
| Share        | `Share`                                 | 1800 days        | `v3__token`           | Yes            |
| Bring!       | `Bring`                                 | 5 minutes        | `v3__token`           | Yes            |
| Reset        | `Reset`                                 | 5 minutes        | `v3__token`           | Yes            |
| Verification | `Verify`                                | 5 minutes        | `v3__token`           | No, see below  |

- Access tokens are not stored. Removing a role or disabling an account therefore takes effect when the token expires.
- An access token names its session in the claim `sid`. Changing a password ends all sessions of the account except that
  one. Every new way to change a password has to call `AuthSessionService.endSessionsAfterPasswordChange`.
- Expired tokens are accepted for about one more minute, which allows for differing clocks.
- WebSockets check the token when they are opened and are closed when it expires. `TokenExpirationAugmentor` tells Quarkus
  the time. A logout does not close them, just as access tokens stay valid until they expire.
- `BookWebSocketCheck` decides who can connect to a book. `BookWebSocketService` closes the connections of those who cannot
  see it anymore.
- `TokenCron` deletes expired tokens and sessions every night.
- A refresh replaces the refresh token in the session. The old one stops working.
- `ValidationFilter` does not check verification tokens, so a link can be opened several times until it expires. That has
  no further effect, because the account is verified already.

## Path of a request

```mermaid
flowchart TB
  request[Request] --> header["AuthHeaderFilter<br>token from path to header"]
  header --> mechanism["CustomAwareJWTAuthMechanism<br>who issued the token?"]
  mechanism -- this server --> jwt[SmallRye JWT]
  mechanism -- somebody else --> oidc["OIDC, provider from<br>OIDCTenantResolver"]
  mechanism -- no token --> anonymous[Anonymous]
  jwt --> roles["@RolesAllowed"]
  oidc --> roles
  anonymous --> roles
  roles --> filters["PublicFilter and ValidationFilter<br>only for links"]
  filters --> controller[Controller]
```

Signature, issuer and lifetime of a token are checked by SmallRye JWT or the OIDC extension. The filters add what they
cannot know: whether a token was revoked and which recipe it belongs to.

## Check access

!!! danger "Without a role, an endpoint is public"

    A controller method without `@RolesAllowed` or `@Authenticated`, on itself or its class, can be called by anybody. The
    server does not warn about it. `/v3/version` and `/v3/features` are public on purpose.

`@Authenticated` accepts every valid token: also those of share links, even revoked ones, and of identity providers. Use
`@RolesAllowed(RoleTypes.USER_VALUE)` for everything that belongs to a user.

Roles say nothing about ownership. Check that in the service, before changing anything:

```kotlin
val book = bookRepository.findById(id) ?: throw FNotFoundException(message = "Book not found!")

if (!authorizationDetails.isAdminOrOwner(book)) {
  throw FForbiddenException(message = "You are not allowed to update this book!")
}
```

`AuthorizationDetails` also provides the account (`accountRequired`), its ID (`subject`) and `isAdmin()`. These use the token
and not the database, except for `accountRequired`.

## Add a public link

A new kind of link, like the one for sharing, needs all of these:

1. A role in `RoleTypes` and a type in `TokenType`.
2. A lifetime below `flavormate.auth.jwt` in `application.yaml`, and a function in `AuthTokenService` that creates and saves
   the token.
3. A controller whose methods require the new role and have `{token}` in the path, and `{id}` if the token belongs to an
   object.
4. The position of the token in the path in `AuthHeaderFilter`. Positions count from the start of the path: in
   `/v3/share/{token}/{id}/web` it is `3`.
5. Every method in the list of `ValidationFilter`. **A method missing there accepts revoked tokens.**
6. A subclass of `PublicFilter` with every method. **Without it, a token for one object opens all others**, unless the
   service checks it as well.
7. Tests like the ones in `ShareAccessTest`: a token for another object, a revoked token, a token that is not stored and a
   token of another kind.

The token is part of the address, so it ends up in browser histories and in the logs of proxies. Keep its lifetime and
rights as small as possible.

## Passwords and secrets

- Passwords are hashed with bcrypt.
- Every new way to set a password or an email address has to call `ValidatorUtils.requireSecurePassword` or
  `ValidatorUtils.requireEmail`. The page for resetting a password repeats the requirements in `recovery.html`, once for
  `password.js` and once as `pattern`.
- Client secrets of identity providers are encrypted with `FLAVORMATE_DB_ENCRYPTION_KEY`, because the server has to send
  them to the provider. `EncryptionService` uses AES-GCM, which rejects values that were changed in the database.
- Tokens are stored as SHA-256 hashes.
- Short links need the full address with the token to redirect to it. It is encrypted like the client secrets, and the short
  path is hashed with the same key. The database deletes a short link together with its token.
- A login fails in the same way and after the same time for unknown usernames and wrong passwords. That an account is
  disabled is only revealed to those who know its password. A new endpoint must not reveal who has an account either.
