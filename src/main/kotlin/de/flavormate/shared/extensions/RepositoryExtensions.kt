/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.extensions

import de.flavormate.shared.models.entities.CoreEntity
import io.quarkus.hibernate.orm.panache.kotlin.PanacheRepositoryBase
import jakarta.persistence.LockModeType

/**
 * Loads an entity that is about to be changed. Other transactions have to wait until this one has
 * ended, and then see its changes.
 *
 * `findById` with a lock must not be used for this: it joins related tables, and if the other
 * transaction has changed such a relation, PostgreSQL finds nothing after the wait.
 */
fun <T : CoreEntity> PanacheRepositoryBase<T, String>.findByIdForUpdate(id: String): T? =
  find("id = ?1", id).withLock(LockModeType.PESSIMISTIC_WRITE).firstResult()
