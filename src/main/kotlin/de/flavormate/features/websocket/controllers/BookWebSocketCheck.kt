/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.websocket.controllers

import de.flavormate.features.book.repositories.BookRepository
import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.features.websocket.models.BookViewer
import io.quarkus.security.identity.SecurityIdentity
import io.quarkus.vertx.VertxContextSupport
import io.quarkus.websockets.next.HttpUpgradeCheck
import io.quarkus.websockets.next.HttpUpgradeCheck.CheckResult
import io.quarkus.websockets.next.HttpUpgradeCheck.HttpUpgradeContext
import io.smallrye.mutiny.Uni
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.context.control.ActivateRequestContext
import org.eclipse.microprofile.jwt.JsonWebToken

/**
 * Rejects connections to books the account cannot see, before they are opened. The role was checked
 * already.
 */
@ApplicationScoped
class BookWebSocketCheck(
  private val bookRepository: BookRepository,
) : HttpUpgradeCheck {
  override fun appliesTo(endpointId: String): Boolean = endpointId == BookWebSocket::class.java.name

  override fun perform(context: HttpUpgradeContext): Uni<CheckResult> =
    context.securityIdentity().chain { identity ->
      VertxContextSupport.executeBlocking { check(context, identity) }
    }

  @ActivateRequestContext
  fun check(
    context: HttpUpgradeContext,
    identity: SecurityIdentity,
  ): CheckResult {
    val book =
      bookRepository.findById(context.pathParam("id")) ?: return CheckResult.rejectUpgradeSync(404)

    val viewer =
      BookViewer(
        accountId = (identity.principal as JsonWebToken).subject,
        isAdmin = identity.hasRole(RoleTypes.ADMIN_VALUE),
      )

    if (!viewer.canSee(book)) return CheckResult.rejectUpgradeSync(403)

    context.userData().put(BookViewer.KEY, viewer)

    return CheckResult.permitUpgradeSync()
  }
}
