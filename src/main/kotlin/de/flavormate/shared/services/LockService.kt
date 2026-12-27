/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import jakarta.enterprise.context.ApplicationScoped
import jakarta.persistence.EntityManager

/** Prevents that two requests check the same thing at the same time and both pass. */
@ApplicationScoped
class LockService(
  private val entityManager: EntityManager,
) {
  /**
   * Waits until no other transaction holds a lock with one of these names. The locks are released
   * at the end of the transaction. Ignores the case.
   */
  fun lock(vararg names: String) {
    // Always in the same order, otherwise two transactions could wait for each other
    for (name in names.map { it.lowercase() }.distinct().sorted()) {
      entityManager
        .createNativeQuery(
          "SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(:name, 0))",
          Int::class.javaObjectType,
        )
        .setParameter("name", name)
        .singleResult
    }
  }
}
