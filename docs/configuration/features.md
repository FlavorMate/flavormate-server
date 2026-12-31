# Optional features

These features are off by default. Turn one on by setting its variable to `true` and restarting the server.

| Feature          | Variable                             | What it does                                                            |
|------------------|--------------------------------------|-------------------------------------------------------------------------|
| Bring!           | `FLAVORMATE_FEATURE_BRING`           | Sends ingredients to the [Bring!](https://www.getbring.com) shopping list |
| Export           | `FLAVORMATE_FEATURE_EXPORT`          | [Exports recipes](../usage/import-export.md) as ZIP files               |
| Import           | `FLAVORMATE_FEATURE_IMPORT`          | [Imports recipes](../usage/import-export.md) from files and web pages   |
| Open Food Facts  | `FLAVORMATE_FEATURE_OPEN_FOOD_FACTS` | Loads nutrition values from [Open Food Facts](https://world.openfoodfacts.org) |
| Ratings          | `FLAVORMATE_FEATURE_RATINGS`         | Lets users rate recipes                                                 |
| Recovery         | `FLAVORMATE_FEATURE_RECOVERY`        | Lets users reset a forgotten password by email                          |
| Registration     | `FLAVORMATE_FEATURE_REGISTRATION`    | Lets visitors create an account                                         |
| Share            | `FLAVORMATE_FEATURE_SHARE`           | Creates public links to recipes                                         |
| Stories          | `FLAVORMATE_FEATURE_STORY`           | Lets users write stories about recipes                                  |

`GET /v3/features` lists the enabled features. Endpoints of a disabled feature answer with `404`.

## Registration

A new account can log in only after both of these steps:

1. The user confirms the email address with the link in the email the server sends. This needs a working
   [mail configuration](environment.md#mail).
2. An admin [activates the account](../administration/accounts.md). The email and the page behind the link tell the user
   about this step. The server does not tell the admins about new accounts.

The link is valid for 5 minutes by default, see `FLAVORMATE_AUTH_VERIFY_TOKEN_DURATION`. If it has expired, the user can
register again with the same username and email address.

## Recovery

The server emails a link to a page where the user sets a new password. This also needs a working
[mail configuration](environment.md#mail).

The link works once and is valid for 5 minutes by default, see `FLAVORMATE_AUTH_RESET_TOKEN_DURATION`. After that, it
leads to a page that asks the user to request a new one.

## Share

Anyone with the link can see the recipe and its images without an account. Links are valid for 1800 days by default,
see `FLAVORMATE_AUTH_SHARE_TOKEN_DURATION`. Users can revoke their links earlier, see
[Share links](../usage/content.md#share-links).

## Import

Users can import recipes from any address on the internet. Addresses of the server itself and its network are blocked,
because every user could otherwise reach services that are not meant for them.

To import from a server in your own network, for example a Nextcloud, add its host to
[`FLAVORMATE_IMPORT_ALLOWED_HOSTS`](environment.md#import). Enter it as in the address, without `https://` and port. This
is also necessary if the host has a public name that leads to an internal address in your network. The entry allows
every service on that host, not only the one you import from.

## Bring!

Bring! loads the recipe from your server, so `FLAVORMATE_SERVER_URL` must be reachable from the internet.

## Open Food Facts

The server looks up new products once an hour and handles at most 80 per run, to respect the limits of Open Food
Facts. Nutrition values can therefore take a while to appear.

The server must be able to reach `https://world.openfoodfacts.org`. It sends only the barcodes of the products.
