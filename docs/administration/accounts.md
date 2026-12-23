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

Upper and lower case make no difference in usernames and email addresses. `Anna` can log in as `anna`, and nobody else can
register with that name.

## What admins can do

Admins can create and delete accounts, set passwords and enable or disable accounts. They can also edit other users'
content and transfer a recipe to another account. The matching requests are listed under
[API endpoints](../api/endpoints.md#administration).

The last admin who can log in cannot be disabled or deleted. The server would not create a new one, because it does this
only without any accounts.

A disabled account cannot log in or renew its session. An access token that was already issued stays valid until it
expires, 5 minutes by default. Links the account has shared do not work until it is enabled again.

## Passwords and sessions

A new password needs at least 8 characters, with a lowercase letter, an uppercase letter, a number and a special
character. An underscore does not count as special character. Existing passwords and the one of the
[first admin](../configuration/environment.md#general) are not checked.

A new password ends the sessions of the account, so other devices have to log in again. Only the device on which the user
changed the password stays logged in. An access token that was already issued stays valid until it expires.

Changing the own email address needs the password, too, because the password can be reset with a mail to this address. If
[registration or password recovery](../configuration/features.md) is turned on, the old address gets a mail about the change.
Admins can change the address of other accounts without a password.

To lock somebody out without a new password:

- **as the user**, end the other sessions with `DELETE /v3/auth/sessions` or all of them with
  `POST /v3/auth/logout/all`, see [Login and sessions](../api/endpoints.md#login-and-sessions),
- **as an admin**, disable the account. While it is disabled, no session can be renewed.

## Transfer recipes before deleting an account

Deleting an account deletes its recipes, books, stories and images. A recipe can be transferred to another account
first, together with its images.

## Roles

| Role     | Allows                                        | Assigned to      |
|----------|-----------------------------------------------|------------------|
| `User`   | Using the server                              | Every account    |
| `Import` | [Importing](../usage/import-export.md) recipes | Every account    |
| `Export` | [Exporting](../usage/import-export.md) recipes | Every account    |
| `Admin`  | Managing accounts and all content             | The first admin  |

The server adds missing `Import` and `Export` roles to all accounts on startup.
