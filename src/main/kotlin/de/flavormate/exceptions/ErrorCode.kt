/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.exceptions

/**
 * Tells clients what went wrong, so that they can react to it and show a text of their own.
 *
 * Clients depend on these names, so they must not be renamed. Add one if a client could react
 * differently than to the general code of the status. All of them are listed in
 * `docs/api/errors.md`.
 */
enum class ErrorCode {
  // General ones, one for each status
  INVALID_REQUEST,
  TOKEN_INVALID,
  FORBIDDEN,
  NOT_FOUND,
  CONFLICT,
  INTERNAL_ERROR,

  // Login
  CREDENTIALS_INVALID,
  ACCOUNT_NOT_ENABLED,
  ACCOUNT_NOT_VERIFIED,

  // Accounts
  ACCOUNT_EXISTS,
  EMAIL_INVALID,
  EMAIL_TAKEN,
  LAST_ADMIN,
  PASSWORD_REQUIRED,
  PASSWORD_TOO_WEAK,
  PASSWORD_WRONG,

  // Identity providers
  LOGIN_ALREADY_LINKED,
  LOGIN_NOT_LINKED,
  PROVIDER_ERROR,

  // Drafts and images
  CHANGED_MEANWHILE,
  DRAFT_INCOMPLETE,
  IMAGE_UNSUPPORTED,

  // Import and export
  DOWNLOAD_FAILED,
  FILE_TOO_LARGE,
  FILE_VERSION_UNSUPPORTED,
  NO_RECIPES_FOUND,
  URL_INVALID,

  // Features
  FEATURE_DISABLED;

  companion object {
    /** The general code of a status */
    fun of(status: Int): ErrorCode =
      when (status) {
        401 -> TOKEN_INVALID
        403 -> FORBIDDEN
        404 -> NOT_FOUND
        409 -> CONFLICT
        in 400..499 -> INVALID_REQUEST
        else -> INTERNAL_ERROR
      }
  }
}
