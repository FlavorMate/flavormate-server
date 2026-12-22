# Live updates

The server tells connected clients through WebSockets that something is new. The messages are single words without data. A
client reacts by loading the content again.

## Connect

| Path                      | For                                   |
|---------------------------|---------------------------------------|
| `/v3/websocket/common`    | Every account                         |
| `/v3/websocket/book/{id}` | The owner and subscribers of the book |

Send an access token in the `Authorization` header. Other tokens, such as those of share links, are answered with `403`. This example uses Python and the package
[`websockets`](https://pypi.org/project/websockets/):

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
| `NewRecipes`    | A recipe was published or deleted. Publishing includes changes                            |
| `NewStories`    | A story was published or deleted                                                          |
| `NewHighlights` | The [recipes of the day](../usage/content.md#recipes-of-the-day) were picked, at midnight |

`/v3/websocket/book/{id}` sends only `Updated`, when:

- a recipe was added to or removed from the book
- somebody subscribed or unsubscribed
- the book was renamed, made visible or private, or deleted

Whoever makes the change receives the message, too.

Other changes send nothing.

## What a client has to handle

- **The change is already visible when the message arrives**, so load the content immediately.
- **A book can be gone.** After `Updated`, loading it answers `404` if it was deleted, or `403` if it is private now. Close the
  connection in both cases.
- **Connections break**, for example when the server restarts or a proxy closes idle ones. Connect again, and load the
  content once afterwards, because missed messages are not repeated.
- **Use a fresh access token to connect.** An open connection stays open after its token has expired.
- **A rejected connection to a book** is opened first and then closed with code `1011`. This happens to everyone who is
  neither owner nor subscriber, even admins and even if the book is visible. Do not try again in a loop.

A [reverse proxy](../installation/reverse-proxy.md) has to forward WebSockets.
