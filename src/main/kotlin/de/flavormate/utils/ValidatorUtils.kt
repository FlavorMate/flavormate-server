/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import de.flavormate.exceptions.FBadRequestException

object ValidatorUtils {
  fun validateUUID4(uuid: String): Boolean =
    uuid.matches(
      Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"),
    )

  /**
   * AppName/AppVersion (Device; OS-Version) OtherProps e.g. "FlavorMate/3.0.0 (iPhone 14; iOS
   * 15.4.1)"
   */
  fun validateUserAgent(input: String?): Boolean {
    if (input.isNullOrBlank() || input.length > 255) return false

    // Regex pattern for validating the User-Agent format
    val regex =
      Regex("""^(FlavorMate)/([0-9]+\.[0-9]+\.[0-9]+) \((.+); (.+)\)$""", RegexOption.IGNORE_CASE)
    // Validate the User-Agent against the regex pattern
    return regex.matches(input)
  }

  /** The page for resetting a password shows and checks the same requirements */
  fun requireSecurePassword(password: String) {
    val isSecure =
      password.length >= 8 &&
        password.any { it in 'a'..'z' } &&
        password.any { it in 'A'..'Z' } &&
        password.any { it in '0'..'9' } &&
        password.any { it !in 'a'..'z' && it !in 'A'..'Z' && it !in '0'..'9' && it != '_' }

    if (!isSecure) {
      throw FBadRequestException(
        message =
          "The password needs at least 8 characters, with a lowercase letter, an uppercase letter, a number and a special character!",
      )
    }
  }

  /** Returns the address without surrounding spaces */
  fun requireEmail(email: String): String {
    val address = email.trim()

    if (address.length > 254 || !EMAIL.matches(address)) {
      throw FBadRequestException(message = "The email address is not valid!")
    }

    return address
  }

  /**
   * The pattern of [HTML](https://html.spec.whatwg.org/#valid-e-mail-address). Also accepts names
   * without a dot, which exist in internal networks.
   */
  private val EMAIL =
    Regex(
      "^[a-zA-Z0-9.!#$%&'*+/=?^_`{|}~-]+@" +
        "[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?" +
        "(?:\\.[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)*$",
    )
}
