# Auto Elytra Swap

A lightweight **client-side** Fabric mod for **Minecraft 26.4.1** that automatically swaps a broken elytra for a usable one from your inventory and resumes your flight.

>[!IMPORTANT]
>**This mod was almost entirely written with AI assistance. All code has been reviewed, tested, and verified by a human.**

## Video Showcase

>[!Note]
>**The showcase video was recorded before the mod was renamed to Auto Elytra Swap.**

https://github.com/user-attachments/assets/ffcaa746-b490-4e90-83f0-c5f6b972798e





## Features

- **Automatic swap & flight recovery:** Replaces your elytra when it breaks and immediately keeps you gliding.
- **Smart selection:**
  - Never equips an elytra with **Curse of Binding** (skips the swap if no other usable elytra exists).
  - Prioritizes **Unbreaking** over **Mending** and penalizes **Curse of Vanishing**.
  - Breaks ties by highest remaining durability.
- **Customizable feedback:** Plays a totem-style pop animation with the elytra icon and sends colored chat notifications showing durability and remaining spares.
- **Standalone:** MidnightLib and the required Fabric API modules are bundled inside the JAR — no extra mod downloads needed.

## Controls & Configuration

- Press **`G`** (rebindable in *Options → Controls*) to toggle the mod on or off.
- **Chat Messages** and **Totem Animation** are enabled by default and can be toggled via MidnightLib's config screen (in *Options*) or `config/autoelytraswap.json`.

## ⚠️ Multiplayer & Anti-Cheat Warning

Automatic inventory swaps and flight re-engagement may be **illegal** on certain multiplayer servers. Using this mod on servers with anti-cheat can trigger **flags or bans**. Check your server's rules and ask your admin before using this mod — **use at your own risk**.

## Requirements

- Minecraft `26.4` / `26.4.1`
- Fabric Loader `0.20.1+`
- Java `25+`


