---
name: agy-pocket
description: >-
  Open and inspect the AgyPocket (掌上反重力) LAN mobile companion panel, show the
  mobile web QR code and pairing PIN, inspect queued messages from mobile, or
  check LAN bridge and local app OTA update status. Use when the user asks to
  connect their phone, open AgyPocket, or check mobile bridge status.
---

# AgyPocket (掌上反重力)

AgyPocket bridges local Antigravity conversations with a mobile web viewer and
native/Flutter mobile apps over LAN, allowing real-time transcript viewing,
usage monitoring, LAN app OTA updates, and sending text/image messages straight
into local Antigravity conversations.

## Common Actions

1. **Open the side-pane bridge & QR pairing panel**:
   Call the `open_panel` tool on the `agy-pocket_bridge` MCP server. Opening the
   side pane enables direct `app.sendMessage()` injection from connected mobile
   devices into the current conversation.
2. **Check LAN addresses, pairing PIN, and bridge status**:
   Call `pocket_get_status` (or `open_panel`) and report the active LAN URL(s),
   6-digit pairing PIN, connected mobile clients, queued messages, and whether
   the desktop side pane is online for direct message injection.
