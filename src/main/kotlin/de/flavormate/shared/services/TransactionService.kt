/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import jakarta.enterprise.context.RequestScoped
import jakarta.transaction.Status
import jakarta.transaction.Synchronization
import jakarta.transaction.TransactionManager

/**
 * Runs file operations only after the database transaction was committed.
 *
 * A rolled back transaction would otherwise leave the disk and the database in different states.
 * Call [initialize] inside the transaction and add the operations to [pendingOperations]. They are
 * dropped if the transaction fails.
 */
@RequestScoped
class TransactionService(
  private val transactionManager: TransactionManager,
) {
  val pendingOperations = mutableListOf<() -> Unit>()

  fun initialize() {
    transactionManager.transaction.registerSynchronization(
      object : Synchronization {
        override fun beforeCompletion() {}

        override fun afterCompletion(status: Int) {
          if (status == Status.STATUS_COMMITTED) {
            // Only perform file operations if the transaction was successful
            for (pendingOperation in pendingOperations) {
              pendingOperation.invoke()
            }
          }
        }
      },
    )
  }
}
