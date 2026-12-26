# Live updates

The server tells connected clients through WebSockets that something is new. The messages are single words without data. A
client reacts by loading the content again.

## Connect

| Path                      | For                                                        |
|---------------------------|------------------------------------------------------------|
| `/v3/websocket/common`    | Every account                                              |
| `/v3/websocket/book/{id}` | Everyone who can [see the book](../usage/content.md#books) |

Send an access token in the `Authorization` header. Other tokens, such as those of share links, are answered with `403`.
A connection to a book is also answered with `403` if the account cannot see it, and with `404` if it does not exist.

This example uses Python and the package [`websockets`](https://pypi.org/project/websockets/):

```python title="live.py"
import asyncio, sys
from websockets import connect

SERVER = "wss://flavormate.example.com"
TOKEN = sys.argv[1]

async def main():
    headers = {"Authorization": f"Bearer {TOKEN}"}
    url = f"{SERVER}/v3/websocket/common"
    async with connect(url, additional_headers=headers) as ws:
        async for message in ws:
            print(message)

asyncio.run(main())
```

```bash
python live.py "$TOKEN"
```

[First steps](first-steps.md#1-log-in) shows how to get the token. Change a recipe while the script runs, and it prints
`NewRecipes`.

!!! warning "Not from JavaScript in a browser"

    Browsers cannot add an `Authorization` header to a WebSocket. The server does not accept the token in the address or as
    a subprotocol, so these connections answer `401`.

## Messages

`/v3/websocket/common` sends:

| Message         | Sent when                                                                                 |
|-----------------|-------------------------------------------------------------------------------------------|
| `NewRecipes`    | A recipe was published or deleted, also together with its account. Publishing includes changes |
| `NewStories`    | A story was published or deleted, also together with its account                          |
| `NewHighlights` | The [recipes of the day](../usage/content.md#recipes-of-the-day) were picked, at midnight |
| `NewRatings`    | A recipe was rated, or a rating was changed or deleted, also together with its account    |

New versions can add messages, so ignore those you do not know.

`/v3/websocket/book/{id}` sends only `Updated`, when:

- a recipe was added to or removed from the book
- somebody subscribed or unsubscribed
- the book was renamed, made visible or private, or deleted
- an account was deleted that owned the book, had subscribed to it or owned recipes in it

Whoever makes the change receives the message, too.

**A new connection is silent.** The server sends nothing until one of these things happens, so a client must not wait for a
first message. It ignores texts from the client. WebSocket pings are answered and show whether the connection still works.

Other changes send nothing.

## What a client has to handle

- **The change is already visible when the message arrives**, so load the content immediately.
- **A book can be gone.** If it was deleted or you cannot see it anymore, the server sends `Updated` and closes the connection
  with code `1008`. Loading the book then answers `404` or `403`. Do not connect again.
- **Connections break**, for example when the server restarts or a proxy closes idle ones. Connect again, and load the
  content once afterwards, because missed messages are not repeated.
- **Connections end with their access token**, after 5 minutes by default and with code `1008`. The server accepts a token for
  about a minute after it has expired, and the connection stays open just as long. Refresh the token and connect again. To
  miss nothing, open the new connection before the old one ends.

!!! note "Older servers"

    Up to version 6.3.3, connections stay open after the token has expired. Only the owner and subscribers of a book can
    connect to it. For everyone else, the connection is opened and closed at once with code `1011`.

A [reverse proxy](../installation/reverse-proxy.md) has to forward WebSockets. If only the WebSockets are answered with `400` while
all other requests work, its WebSocket settings are missing.
