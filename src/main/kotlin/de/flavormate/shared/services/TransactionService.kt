/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import io.quarkus.logging.Log
import jakarta.enterprise.context.RequestScoped
import jakarta.transaction.Status
import jakarta.transaction.Synchronization
import jakarta.transaction.TransactionManager

/**
 * Runs operations, e.g. on files, only after the database transaction was committed.
 *
 * A rolled back transaction would otherwise leave the disk and the database in different states.
 * Call [initialize] inside the transaction and add the operations to [pendingOperations]. They are
 * dropped if the transaction fails. They run in the order in which they were added, so messages to
 * clients come last.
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
            // Only perform operations if the transaction was successful
            for (pendingOperation in pendingOperations) {
              // The change is saved already, so the others still have to run
              try {
                pendingOperation.invoke()
              } catch (e: Exception) {
                Log.error("Operation after a commit failed", e)
              }
            }
          }
        }
      },
    )
  }
}
