/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import de.flavormate.exceptions.FNotFoundException
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.shared.models.entities.OwnedEntity
import io.quarkus.security.identity.SecurityIdentity
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.eclipse.microprofile.jwt.JsonWebToken
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class AuthorizationDetailsTest {
  private val ownEntity = OwnedEntity().apply { ownedById = "self" }
  private val foreignEntity = OwnedEntity().apply { ownedById = "other" }

  @Test
  fun `users only have access to their own entities`() {
    val details = createDetails(RoleTypes.User)

    assertThat(details.isAdmin()).isFalse()
    assertThat(details.isAdminOrOwner(ownEntity)).isTrue()
    assertThat(details.isAdminOrOwner(foreignEntity)).isFalse()
  }

  @Test
  fun `admins have access to all entities without owning them`() {
    val details = createDetails(RoleTypes.User, RoleTypes.Admin)

    assertThat(details.isAdminOrOwner(foreignEntity)).isTrue()
    assertThat(details.isOwner(foreignEntity)).isFalse()
  }

  @Test
  fun `fails if the account of the token was deleted`() {
    val details = createDetails(RoleTypes.User)

    assertThat(details.account).isNull()
    assertThatThrownBy { details.accountRequired }.isInstanceOf(FNotFoundException::class.java)
  }

  private fun createDetails(vararg roles: RoleTypes): AuthorizationDetails {
    val jwt = mock(JsonWebToken::class.java)
    `when`(jwt.getClaim<String>("sub")).thenReturn("self")
    `when`(jwt.groups).thenReturn(roles.map { it.name }.toSet())

    val identity = mock(SecurityIdentity::class.java)
    `when`(identity.principal).thenReturn(jwt)

    return AuthorizationDetails(mock(AccountRepository::class.java), identity)
  }
}
