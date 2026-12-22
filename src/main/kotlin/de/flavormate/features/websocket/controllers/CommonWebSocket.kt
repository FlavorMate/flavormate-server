/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.websocket.controllers

import de.flavormate.features.role.enums.RoleTypes
import io.quarkus.websockets.next.OnClose
import io.quarkus.websockets.next.OnOpen
import io.quarkus.websockets.next.WebSocket
import jakarta.annotation.security.RolesAllowed

@WebSocket(path = "/v3/websocket/common")
@RolesAllowed(RoleTypes.USER_VALUE)
class CommonWebSocket {
  @OnOpen fun onOpen() {}

  @OnClose fun onClose() {}
}
