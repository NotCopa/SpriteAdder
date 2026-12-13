<p align="center"><img src="docs/banner.svg" alt="SpriteAdder banner" width="100%"></p>

<p align="center">
<img src="https://img.shields.io/badge/version-1.0.0-22d3ee" alt="version">
<img src="https://img.shields.io/badge/Paper-1.21.8%20--%2026.3-0e7490" alt="Paper">
<img src="https://img.shields.io/badge/Java-25%20build-orange" alt="Java">
</p>

Show Minecraft sprites inside any PlaceholderAPI text.

## ✨ Features

- 🧱 Browse 2,388 vanilla sprites in an in-game menu
- 🎨 Keep your own custom sprite list
- 🔤 Convert an image URL to Base64

## 📦 Requirements

- Paper 1.21.8 – 26.3
- [PlaceholderAPI](https://github.com/PlaceholderAPI/PlaceholderAPI) and [PacketEvents](https://github.com/retrooper/packetevents)

> Sprites render on 1.21.9+. On 1.21.8 only the fallback text is shown.

## ⌨️ Commands

| Command | Description | Permission |
| --- | --- | --- |
| `/spriteadder reload` | Reload files | `spriteadder.reload` |
| `/spriteadder menu [main\|custom] [search]` | Sprite browser | `spriteadder.menu` |
| `/spriteadder placeholder` | Placeholder help | `spriteadder.menu` |
| `/spriteadder converter get base64 <url>` | Image to Base64 | `spriteadder.converter` |

## 🔖 Placeholders

| Placeholder | Result |
| --- | --- |
| `%spriteadder_block/stone%` | Block sprite |
| `%spriteadder_items\|item/diamond%` | Item sprite |
| `%spriteadder_gui\|icon/ping_5%` | GUI sprite |
| `%spriteadder_custom_<name>%` | Custom sprite |

## 🔨 Build

Open in IntelliJ IDEA with JDK 25, then run Maven `package`.
The jar is created at `target/SpriteAdder-1.0.0.jar`.
