# Accounts

## The first admin

On its first start the server creates an admin account from the
[`FLAVORMATE_GENERAL_ADMIN_*`](../configuration/environment.md#general) variables. It does this only while the database
has no accounts.

## Who can log in

An account can log in when it is both

- **verified**: the user confirmed the email address, and
- **enabled**: an admin activated it.

Accounts created by an admin are both from the start. Accounts created through
[registration](../configuration/features.md#registration) start with neither.

## What admins can do

Admins can create and delete accounts, set passwords and enable or disable accounts. They can also edit other users'
content and transfer a recipe to another account. The matching requests are listed under
[API endpoints](../api/endpoints.md#administration).

A disabled account cannot log in or renew its session. An access token that was already issued stays valid until it
expires, 5 minutes by default.

## Roles

| Role     | Allows                                        | Assigned to      |
|----------|-----------------------------------------------|------------------|
| `User`   | Using the server                              | Every account    |
| `Import` | [Importing](../usage/import-export.md) recipes | Every account    |
| `Export` | [Exporting](../usage/import-export.md) recipes | Every account    |
| `Admin`  | Managing accounts and all content             | The first admin  |

The server adds missing `Import` and `Export` roles to all accounts on startup.
