/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.openFoodFacts.repositories

import de.flavormate.extensions.openFoodFacts.dao.models.OFFProductEntity
import de.flavormate.extensions.openFoodFacts.enums.OFFProductState
import io.quarkus.hibernate.orm.panache.kotlin.PanacheRepositoryBase
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
class OFFProductRepository : PanacheRepositoryBase<OFFProductEntity, String> {
  fun existsById(id: String): Boolean {
    val params = mapOf("id" to id)
    return count("id = :id", params) > 0
  }

  fun findIdsByState(state: OFFProductState): List<String> {
    val params = mapOf("state" to state)
    return find("select id from OFFProductEntity where state = :state", params)
      .project(String::class.java)
      .list()
  }
}
