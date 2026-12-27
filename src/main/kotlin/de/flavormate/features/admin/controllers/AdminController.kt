/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.admin.controllers

import de.flavormate.features.admin.dto.AccountForm
import de.flavormate.features.admin.dto.AccountPasswordForm
import de.flavormate.features.admin.dto.AccountStateForm
import de.flavormate.features.admin.services.AdminService
import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.shared.models.api.Pagination
import jakarta.annotation.security.RolesAllowed
import jakarta.enterprise.context.RequestScoped
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.ws.rs.*
import jakarta.ws.rs.core.MediaType
import org.jboss.resteasy.reactive.RestPath

@RequestScoped
@RolesAllowed(RoleTypes.ADMIN_VALUE)
@Path("/v3/admin")
class AdminController(
  private val service: AdminService,
) {
  @GET
  @Path("/accounts")
  fun getAdminAccounts(
    @BeanParam pagination: Pagination,
  ) = service.getAdminAccounts(pagination = pagination)

  @POST
  @Path("/account")
  fun createAccount(
    @NotNull form: AccountForm,
  ) = service.createAccount(form = form)

  @DELETE
  @Path("/account/{id}")
  fun deleteAccount(
    @RestPath id: String,
  ) = service.deleteAccount(id = id)

  // Plain text would otherwise be used as password, including the quotes of a JSON text
  @PUT
  @Consumes(MediaType.APPLICATION_JSON)
  @Path("/account/{id}")
  fun setAccountPassword(
    @RestPath id: String,
    @NotNull form: AccountPasswordForm,
  ) = service.setPassword(id = id, form = form)

  @PUT
  @Path("/account/{id}/activeState")
  fun putActiveState(
    @RestPath @NotBlank id: String,
    @NotNull form: AccountStateForm,
  ) = service.setActiveState(id = id, form = form)

  @PUT
  @Path("/account/{id}/roles/{role}")
  fun putRole(
    @RestPath @NotBlank id: String,
    @RestPath @NotBlank role: String,
  ) = service.addRole(id = id, role = role)

  @DELETE
  @Path("/account/{id}/roles/{role}")
  fun deleteRole(
    @RestPath @NotBlank id: String,
    @RestPath @NotBlank role: String,
  ) = service.removeRole(id = id, role = role)
}
