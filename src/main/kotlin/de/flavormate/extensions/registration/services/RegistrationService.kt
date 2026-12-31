/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.registration.services

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.core.auth.services.AuthTokenService
import de.flavormate.extensions.registration.controllers.RegistrationController
import de.flavormate.extensions.registration.models.RegistrationForm
import de.flavormate.extensions.urlShortener.services.ShortenerService
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.shared.services.AccountCreateService
import de.flavormate.shared.services.AuthorizationDetails
import de.flavormate.shared.services.TemplateService
import de.flavormate.utils.ValidatorUtils
import io.quarkus.mailer.Mailer
import io.quarkus.qute.Location
import io.quarkus.qute.Template
import io.quarkus.qute.TemplateInstance
import jakarta.enterprise.context.RequestScoped
import jakarta.transaction.Transactional
import jakarta.ws.rs.core.UriBuilder

@RequestScoped
class RegistrationService(
  val accountRepository: AccountRepository,
  val authorizationDetails: AuthorizationDetails,
  var mailer: Mailer,
  val tokenService: AuthTokenService,
  val shortenerService: ShortenerService,
  val templateService: TemplateService,
  val accountCreateService: AccountCreateService,
  val flavorMateProperties: FlavorMateProperties,
) {
  @Location("registration/welcome.html") private lateinit var emailHtml: Template

  @Location("registration/welcome.txt") private lateinit var emailText: Template

  @Location("registration/ok.html") private lateinit var successTemplate: Template

  private val verifyTokenExpiration
    get() = flavorMateProperties.auth().jwt().verifyToken().duration()

  @Transactional
  fun register(form: RegistrationForm): Boolean {
    ValidatorUtils.requireSecurePassword(form.password)

    val account =
      accountCreateService.createAccount(
        displayName = form.displayName,
        username = form.username,
        password = form.password,
        email = ValidatorUtils.requireEmail(form.email),
      )

    val token = tokenService.createAndSaveVerifyToken(account)

    val path =
      UriBuilder.fromResource(RegistrationController::class.java)
        .path(RegistrationController::class.java, RegistrationController::verifyAccount.name)
        .build(token)
        .toString()

    val shortUrl = shortenerService.generateUrl(path, token)

    val mail =
      templateService.createMail(
        recipient = account.email,
        subject = { it.verifyMail_subject() },
        html = emailHtml,
        text = emailText,
        data =
          mapOf(
            "displayName" to account.displayName,
            "shortUrl" to shortUrl,
            "expiresInMinutes" to verifyTokenExpiration.toMinutes(),
          ),
      )

    mailer.send(mail)

    return true
  }

  @Transactional
  fun verifyAccount(): TemplateInstance {
    val account = authorizationDetails.accountRequired
    account.verified = true

    tokenService.revokeJWT(authorizationDetails.token)

    return templateService.handleTemplate(
      successTemplate,
      mutableMapOf("enabled" to account.enabled),
    )
  }
}
