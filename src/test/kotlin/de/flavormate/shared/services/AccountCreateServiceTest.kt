/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import de.flavormate.exceptions.FConflictException
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.testing.TestAccounts
import io.quarkus.elytron.security.common.BcryptUtil
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

@QuarkusTest
class AccountCreateServiceTest {
  @Inject lateinit var service: AccountCreateService

  @Inject lateinit var accountRepository: AccountRepository

  @Inject lateinit var accounts: TestAccounts

  @Test
  fun `new accounts can use, import and export recipes but are no admins`() {
    val id = accounts.create().id

    val roles =
      QuarkusTransaction.requiringNew().call {
        accountRepository.findById(id)!!.roles.map { it.role }
      }

    assertThat(roles).containsExactlyInAnyOrder(RoleTypes.User, RoleTypes.Import, RoleTypes.Export)
  }

  @Test
  fun `accounts are inactive by default and own themselves`() {
    val username = "new-${UUID.randomUUID()}"

    QuarkusTransaction.requiringNew().run { create(username, "$username@example.org") }

    val account = accountRepository.findByUsername(username)!!
    assertThat(account.enabled).isFalse()
    assertThat(account.verified).isFalse()
    assertThat(account.ownedById).isEqualTo(account.id)
  }

  @Test
  fun `passwords are stored as hash`() {
    val account = accounts.create()

    val stored = accountRepository.findById(account.id)!!.password

    assertThat(stored).doesNotContain(account.password)
    assertThat(BcryptUtil.matches(account.password.toCharArray(), stored)).isTrue()
  }

  @Test
  fun `rejects existing usernames and mail addresses`() {
    val existing = accounts.create()

    assertThatThrownBy { create(existing.username, "unused@example.org") }
      .isInstanceOf(FConflictException::class.java)
    assertThatThrownBy { create("unused", existing.email) }
      .isInstanceOf(FConflictException::class.java)
  }

  private fun create(
    username: String,
    email: String,
  ) =
    service.createAccount(
      username = username,
      displayName = username,
      password = "password",
      email = email,
    )
}
