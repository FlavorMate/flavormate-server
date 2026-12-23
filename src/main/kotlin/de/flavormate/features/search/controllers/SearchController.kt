/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.search.controllers

import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.features.search.mappers.SearchDtoSearchEntityMapper
import de.flavormate.features.search.models.SearchDto
import de.flavormate.features.search.models.SearchFilter
import de.flavormate.features.search.repositories.SearchRepository
import de.flavormate.shared.models.api.PageableDto
import de.flavormate.shared.models.api.Pagination
import de.flavormate.shared.services.AuthorizationDetails
import jakarta.annotation.security.RolesAllowed
import jakarta.enterprise.context.RequestScoped
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import jakarta.ws.rs.BeanParam
import jakarta.ws.rs.GET
import jakarta.ws.rs.Path
import org.jboss.resteasy.reactive.RestPath
import org.jboss.resteasy.reactive.RestQuery
import org.jboss.resteasy.reactive.Separator

@RequestScoped
@RolesAllowed(RoleTypes.USER_VALUE)
@Path("/v3/search")
class SearchController(
  private val searchRepository: SearchRepository,
  private val authorizationDetails: AuthorizationDetails,
) {
  /**
   * The old address of [search], kept for existing clients. It can't find `.`, `..` and `\`,
   * because they have a meaning in a path.
   */
  @GET
  @Path("/{searchTerm}")
  fun searchByPath(
    @RestPath searchTerm: String,
    @RestQuery @NotNull language: String,
    @RestQuery @NotEmpty @Separator(",") filter: List<SearchFilter>,
    @BeanParam pagination: Pagination,
  ) = search(searchTerm, language, filter, pagination)

  @GET
  fun search(
    @RestQuery @NotBlank query: String,
    @RestQuery @NotNull language: String,
    @RestQuery @NotEmpty @Separator(",") filter: List<SearchFilter>,
    @BeanParam pagination: Pagination,
  ): PageableDto<SearchDto> {
    val dataQuery =
      searchRepository.findByQuery(
        q = query,
        ownerId = authorizationDetails.accountRequired.id,
        language = language,
        filter = filter,
      )

    return PageableDto.fromQuery(
      dataQuery = dataQuery,
      page = pagination.pageRequest,
      countQuery = null,
      mapper = { SearchDtoSearchEntityMapper.mapNotNullBasic(it) },
    )
  }
}
