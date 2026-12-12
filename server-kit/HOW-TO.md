# Warseals private server: how to run it

This folder is a complete Minecraft **Paper 1.21.11** server with the **Warseals** plugin installed. It's private:
- only players you **whitelist** can join, and
- it's only reachable from your **home network**, as long as you don't port-forward it on your router.

## 1. One-time setup

1. Install **Java 21** (free): https://adoptium.net/temurin/releases/?version=21. Choose your OS and the JDK or JRE installer.
2. Put this folder on the computer that will run the server. This is usually a PC that stays on while you play. It can also be the same PC you play on.

## 2. Start the server

| Computer | How to start |
|---|---|
| Windows | Double-click **`start.bat`** |
| Mac | Double-click **`start.command`**. The first time, right-click it, choose **Open**, then **Open** again. |
| Linux | Run `./start.sh` in a terminal |

The first start asks you to accept Mojang's EULA (type `yes`). Then it downloads the game files, which takes a minute. It's ready when it says **`Done`**.

**Windows Firewall:** when it asks about Java, tick **Private networks** only, then **Allow**. Do the same if it asks a second time; that one is for the resource pack.

## 3. Let people in (type these in the server window)

```
whitelist add YourMinecraftName
op YourMinecraftName
whitelist add FriendName
```

`op` makes you an admin, which gives you access to `/sealadmin`. Only op yourself and people you trust.

## 4. Join

In Minecraft Java 1.21.11: **Multiplayer → Add Server**. For the address:
- on **the same computer** as the server: `localhost`
- on **another computer on the same Wi-Fi or router**: the address the server window printed, such as `192.168.1.23`

When asked to download the server resource pack, choose **Yes**. Without it, seals look like plain amethyst shards.

Then type `/seal` to see your seal. Hold it in your **offhand** and press **F** (or **Shift+F**) to use its abilities. Wearing a full armor set with one trim pattern also gives a trim power (**Shift+Q** while holding any item). Change any key in `/seal` → **Keybinds**.

## 5. Day to day

- **Stop the server:** type `stop` in its window. Don't just close the window, or recent progress may not save.
- **Back up the world:** stop the server, then copy the `world`, `world_nether` and `world_the_end` folders somewhere safe.
- **Tune Warseals:** edit `plugins/Warseals/config.yml`, then run `/sealadmin reload` in-game.
- **More memory:** edit `MEMORY=4G` at the top of `start.bat` / `start.sh`.

## Keeping it private

- **Don't** port-forward 25565 or 8163 on your router. That's what keeps strangers on the internet out.
- The whitelist is on and enforced, so even someone on your network can't join unless you add them.
- Players need real Minecraft Java accounts, and the server needs internet to check logins.

## Troubleshooting

| Problem | Fix |
|---|---|
| Friend can't connect | Make sure they're on the same Wi-Fi or router; "guest" Wi-Fi networks usually block this. Check the firewall allowed Java on private networks. Use the IPv4 address the server printed. |
| "You are not white-listed" | Run `whitelist add TheirName` in the server window, spelled exactly. |
| Seals look like amethyst shards | Edit the server in your server list → **Server Resource Packs: Enabled**, then rejoin. Make sure port 8163 isn't blocked by the firewall. |
| "Java 21 required" / UnsupportedClassVersionError | Install Java 21 from the link above, then start again. |
| Server window closes instantly | Open a terminal or Command Prompt in this folder, run the start script from there, and read the error. |
