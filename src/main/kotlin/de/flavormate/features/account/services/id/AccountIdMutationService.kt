/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.account.services.id

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.core.auth.services.AuthSessionService
import de.flavormate.core.features.enums.FeatureType
import de.flavormate.exceptions.ErrorCode
import de.flavormate.exceptions.FBadRequestException
import de.flavormate.exceptions.FConflictException
import de.flavormate.exceptions.FForbiddenException
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.features.account.dao.models.AccountEntity
import de.flavormate.features.account.dtos.models.AccountDeleteDto
import de.flavormate.features.account.dtos.models.AccountUpdateDto
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.shared.services.AccountDeleteService
import de.flavormate.shared.services.AuthorizationDetails
import de.flavormate.shared.services.LockService
import de.flavormate.shared.services.TemplateService
import de.flavormate.shared.services.TransactionService
import de.flavormate.utils.ValidatorUtils
import io.quarkus.elytron.security.common.BcryptUtil
import io.quarkus.logging.Log
import io.quarkus.mailer.reactive.ReactiveMailer
import io.quarkus.qute.Location
import io.quarkus.qute.Template
import jakarta.enterprise.context.RequestScoped

@RequestScoped
class AccountIdMutationService(
  private val accountDeleteService: AccountDeleteService,
  private val accountRepository: AccountRepository,
  private val authorizationDetails: AuthorizationDetails,
  private val flavorMateProperties: FlavorMateProperties,
  private val lockService: LockService,
  private val mailer: ReactiveMailer,
  private val sessionService: AuthSessionService,
  private val templateService: TemplateService,
  private val transactionService: TransactionService,
) {
  @Location("account/emailChanged.html") private lateinit var emailChangedHtml: Template

  @Location("account/emailChanged.txt") private lateinit var emailChangedText: Template

  fun putAccountsId(
    id: String,
    form: AccountUpdateDto,
  ) {
    val account =
      accountRepository.findById(id) ?: throw FNotFoundException(message = "Account not found!")

    if (!authorizationDetails.isAdminOrOwner(account)) {
      throw FForbiddenException(message = "You are not allowed to update this account!")
    }

    if (form.displayName != null) {
      account.displayName = ValidatorUtils.requireNotBlank(form.displayName, "displayName")
    }

    if (form.diet != null) {
      account.diet = form.diet
    }

    val email = form.email?.trim()?.takeIf { it != account.email }

    // Whoever controls the address can reset the password
    val changesOwnEmail = email != null && account.id == authorizationDetails.subject
    if (changesOwnEmail || form.newPassword != null) {
      requirePassword(account, form.oldPassword)
    }

    if (email != null) {
      updateEmail(account, email)
    }

    if (form.newPassword != null) {
      ValidatorUtils.requireSecurePassword(form.newPassword)

      account.password = BcryptUtil.bcryptHash(form.newPassword.toCharArray())
      sessionService.endSessionsAfterPasswordChange(account.id)
    }

    accountRepository.persist(account)
  }

  fun deleteAccountsSelf(form: AccountDeleteDto) {
    val account = authorizationDetails.accountRequired

    requirePassword(account, form.password)

    accountDeleteService.deleteAccount(account.id)
  }

  private fun requirePassword(
    account: AccountEntity,
    password: String?,
  ) {
    if (password == null) {
      throw FBadRequestException(
        message = "The old password is required!",
        code = ErrorCode.PASSWORD_REQUIRED,
      )
    }

    if (!BcryptUtil.matches(password.toCharArray(), account.password)) {
      throw FConflictException(
        message = "Old password does not match!",
        code = ErrorCode.PASSWORD_WRONG,
      )
    }
  }

  /** Existing addresses were not always checked, so this is only called for new ones. */
  private fun updateEmail(
    account: AccountEntity,
    email: String,
  ) {
    ValidatorUtils.requireEmail(email)

    lockService.lock(email)
    if (accountRepository.existsByEmailExcept(email = email, id = account.id)) {
      throw FConflictException(
        message = "Email address is already in use!",
        code = ErrorCode.EMAIL_TAKEN,
      )
    }

    val oldEmail = account.email
    account.email = email

    // Without these features, no mail server has to be configured
    val usesMails =
      listOf(FeatureType.Recovery, FeatureType.Registration).any {
        flavorMateProperties.features()[it]?.enabled() == true
      }
    if (usesMails) notifyOldAddress(account, oldEmail)
  }

  private fun notifyOldAddress(
    account: AccountEntity,
    oldEmail: String,
  ) {
    val mail =
      templateService.createMail(
        recipient = oldEmail,
        subject = { it.emailChangedMail_subject() },
        html = emailChangedHtml,
        text = emailChangedText,
        data = mapOf("displayName" to account.displayName, "username" to account.username),
      )

    transactionService.initialize()
    transactionService.pendingOperations.add {
      mailer.send(mail).subscribe().with({}) {
        Log.error("Could not send the mail about a changed address", it)
      }
    }
  }
}
