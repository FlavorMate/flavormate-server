/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.cron

import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.testing.TestAccounts
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

@QuarkusTest
class AccountCronTest {
  @Inject lateinit var accountCron: AccountCron

  @Inject lateinit var adminCron: AdminCron

  @Inject lateinit var accountRepository: AccountRepository

  @Inject lateinit var accounts: TestAccounts

  @Test
  fun `adds missing import and export roles to all accounts`() {
    val importAndExport = setOf(RoleTypes.Import, RoleTypes.Export)
    // More than the 10 accounts of a former batch
    val ids = List(12) { accounts.create().id }
    QuarkusTransaction.requiringNew().run {
      ids.forEach { id ->
        accountRepository.findById(id)!!.roles.removeIf { it.role in importAndExport }
      }
    }
    assertThat(countAccountsWithout(RoleTypes.Import)).isGreaterThanOrEqualTo(12)

    accountCron.addIERoles()

    assertThat(countAccountsWithout(RoleTypes.Import)).isZero()
    assertThat(countAccountsWithout(RoleTypes.Export)).isZero()
  }

  @Test
  fun `does not create another admin if there are accounts`() {
    accounts.create()
    val count = accountRepository.count()

    adminCron.createAdminAccount()

    assertThat(accountRepository.count()).isEqualTo(count)
  }

  private fun countAccountsWithout(role: RoleTypes): Int =
    QuarkusTransaction.requiringNew().call { accountRepository.findByNoRole(role).list().size }
}
