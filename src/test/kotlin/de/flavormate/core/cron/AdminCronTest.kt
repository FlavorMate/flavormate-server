/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.cron

import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.testing.TestAccounts
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

@QuarkusTest
class AdminCronTest {
  @Inject lateinit var adminCron: AdminCron

  @Inject lateinit var accountRepository: AccountRepository

  @Inject lateinit var accounts: TestAccounts

  @Test
  fun `does not create another admin if there are accounts`() {
    accounts.create()
    val count = accountRepository.count()

    adminCron.createAdminAccount()

    assertThat(accountRepository.count()).isEqualTo(count)
  }
}
