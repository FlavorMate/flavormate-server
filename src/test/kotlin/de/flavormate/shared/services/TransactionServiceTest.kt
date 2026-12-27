/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

@QuarkusTest
class TransactionServiceTest {
  @Inject lateinit var service: TransactionService

  private var executions = 0

  @Test
  fun `runs pending operations after the commit`() {
    QuarkusTransaction.requiringNew().run {
      service.initialize()
      service.pendingOperations.add { executions++ }

      assertThat(executions).isZero()
    }

    assertThat(executions).isEqualTo(1)
  }

  @Test
  fun `a failed operation does not stop the others`() {
    QuarkusTransaction.requiringNew().run {
      service.initialize()
      service.pendingOperations.add { error("failed") }
      service.pendingOperations.add { executions++ }
    }

    assertThat(executions).isEqualTo(1)
  }

  @Test
  fun `drops pending operations on a rollback`() {
    assertThatThrownBy {
        QuarkusTransaction.requiringNew().run {
          service.initialize()
          service.pendingOperations.add { executions++ }
          error("rollback")
        }
      }
      .hasMessageContaining("rollback")

    assertThat(executions).isZero()
  }
}
