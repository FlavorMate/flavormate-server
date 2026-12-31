/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.recovery.services

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.core.auth.services.AuthSessionService
import de.flavormate.core.auth.services.AuthTokenService
import de.flavormate.exceptions.FBadRequestException
import de.flavormate.extensions.recovery.controllers.RecoveryController
import de.flavormate.extensions.urlShortener.services.ShortenerService
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.shared.services.AuthorizationDetails
import de.flavormate.shared.services.InvalidLinkPageService
import de.flavormate.shared.services.TemplateService
import de.flavormate.shared.services.TransactionService
import de.flavormate.utils.ValidatorUtils
import io.quarkus.elytron.security.common.BcryptUtil
import io.quarkus.logging.Log
import io.quarkus.mailer.reactive.ReactiveMailer
import io.quarkus.qute.Location
import io.quarkus.qute.Template
import io.quarkus.qute.TemplateInstance
import jakarta.enterprise.context.RequestScoped
import jakarta.transaction.Transactional
import jakarta.ws.rs.Path
import jakarta.ws.rs.core.UriBuilder
import org.jboss.resteasy.reactive.RestForm

/**
 * RecoveryService handles user account recovery-related functionalities. Provides endpoints to
 * initiate and complete password reset procedures.
 *
 * @param accountRepository Repository for accessing account-related data.
 * @param authorizationDetails Provides details about the currently authenticated user.
 * @param flavorMateProperties Configuration of the server.
 * @param invalidLinkPageService Service to render the page for links that no longer work.
 * @param mailer Service used to send emails.
 * @param sessionService Service to manage logins.
 * @param shortenerService Service to generate shortened URLs.
 * @param templateService Service to render HTML templates.
 * @param tokenService Service to manage authentication tokens.
 * @param transactionService Service to run operations after the commit.
 * @constructor Creates a RecoveryService object with required dependencies.
 */
@RequestScoped
@Path("/v3/recovery")
class RecoveryService(
  val accountRepository: AccountRepository,
  val authorizationDetails: AuthorizationDetails,
  val flavorMateProperties: FlavorMateProperties,
  val invalidLinkPageService: InvalidLinkPageService,
  val mailer: ReactiveMailer,
  val sessionService: AuthSessionService,
  val shortenerService: ShortenerService,
  val templateService: TemplateService,
  val tokenService: AuthTokenService,
  val transactionService: TransactionService,
) {
  // Templates
  @Location("recovery/password/request/recovery.html")
  private lateinit var recoveryTemplate: Template

  @Location("recovery/password/request/email.html") private lateinit var emailHtml: Template

  @Location("recovery/password/request/email.txt") private lateinit var emailText: Template

  @Location("recovery/password/request/ok.html") private lateinit var successTemplate: Template

  private val resetTokenExpiration
    get() = flavorMateProperties.auth().jwt().resetToken().duration()

  /**
   * Initiates the password reset process for the specified email address. This method verifies the
   * account associated with the email, generates a reset token, creates a shortened URL for the
   * reset link, and sends a password recovery email to the user.
   *
   * @param email The email address of the user requesting the password reset.
   * @return Always `true`, so that nobody can find out which addresses have an account. For the
   *   same reason the request does not wait for the mail server.
   */
  @Transactional
  fun requestPasswordReset(email: String): Boolean {
    transactionService.initialize()

    val account = accountRepository.findByEmail(email) ?: return true

    val token = tokenService.createAndSaveResetToken(account)

    val path =
      UriBuilder.fromResource(RecoveryController::class.java)
        .path(RecoveryController::class.java, RecoveryController::showPasswordResetPage.name)
        .build(token)
        .toString()

    val shortUrl = shortenerService.generateUrl(path, token)

    // Not to the address of the request, which may differ in its case and belong to somebody else
    val mail =
      templateService.createMail(
        recipient = account.email,
        subject = { it.passwordRecoveryMail_subject() },
        html = emailHtml,
        text = emailText,
        data =
          mapOf(
            "displayName" to account.displayName,
            "username" to account.username,
            "shortUrl" to shortUrl,
            "expiresInMinutes" to resetTokenExpiration.toMinutes(),
          ),
      )

    transactionService.pendingOperations.add {
      mailer.send(mail).subscribe().with({}) {
        Log.error("Could not send the mail for a password reset", it)
      }
    }

    return true
  }

  /**
   * Displays the password reset page to the user.
   *
   * This method renders the password reset page using a predefined template, providing a user
   * interface to request and handle the password reset process.
   *
   * @return A TemplateInstance representing the rendered password reset page.
   */
  fun showPasswordResetPage() = templateService.handleTemplate(recoveryTemplate)

  /**
   * Handles the password reset process by verifying the validity of the reset token, updating the
   * user's password securely, and rendering the appropriate response template.
   *
   * @param password The new password provided by the user for the reset process.
   * @return A TemplateInstance representing the result page, indicating success or failure. Returns
   *   the success template if the operation completes successfully, or the failure template in case
   *   of an error.
   */
  @Transactional
  fun handlePasswordReset(
    @RestForm password: String,
  ): TemplateInstance {
    // Before the link is used up. Browsers check this as well, so nobody should see this error
    ValidatorUtils.requireSecurePassword(password)

    try {
      if (!tokenService.revokeJWT(authorizationDetails.token)) {
        throw FBadRequestException("Invalid token")
      }

      val account = authorizationDetails.accountRequired
      account.password = BcryptUtil.bcryptHash(password.toCharArray())
      sessionService.endSessionsAfterPasswordChange(account.id)

      return templateService.handleTemplate(successTemplate)
    } catch (_: Exception) {
      return invalidLinkPageService.render { it.linkInvalid_recoveryHint() }
    }
  }
}
