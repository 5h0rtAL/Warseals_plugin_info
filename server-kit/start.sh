#!/usr/bin/env bash
# Warseals private server launcher (Linux / macOS)
cd "$(dirname "$0")" || exit 1
MEMORY="${MEMORY:-4G}"   # max RAM for the server; e.g. run  MEMORY=6G ./start.sh
PAPER_URL="https://fill-data.papermc.io/v1/objects/5ffef465eeeb5f2a3c23a24419d97c51afd7dbb4923ff42df9a3f58bba1ccfba/paper-1.21.11-132.jar"

if ! command -v java >/dev/null 2>&1; then
  echo "Java 21 is required. Install it from https://adoptium.net/temurin/releases/?version=21"
  exit 1
fi
JV=$(java -version 2>&1 | awk -F'"' '/version/ {print $2}' | cut -d. -f1)
if [ "${JV:-0}" -lt 21 ] 2>/dev/null; then
  echo "Found Java $JV, but Minecraft 1.21.11 needs Java 21 or newer: https://adoptium.net/temurin/releases/?version=21"
  exit 1
fi

if [ ! -f paper.jar ]; then
  echo "Downloading Paper 1.21.11..."
  curl -fL -o paper.jar "$PAPER_URL" || { rm -f paper.jar; echo "Download failed. Get Paper 1.21.11 from https://papermc.io/downloads/paper and save it here as paper.jar"; exit 1; }
fi
mkdir -p plugins
if ! ls plugins/warseals-*.jar >/dev/null 2>&1 && [ -f ../dist/warseals-1.0.0.jar ]; then
  cp ../dist/warseals-1.0.0.jar plugins/
fi

if ! grep -q "^eula=true" eula.txt 2>/dev/null; then
  echo "Running a Minecraft server requires accepting Mojang's EULA: https://aka.ms/MinecraftEULA"
  read -r -p "Do you accept it? Type yes to continue: " ANSWER
  if [ "$ANSWER" != "yes" ]; then echo "Not accepted - exiting."; exit 1; fi
  echo "eula=true" > eula.txt
fi

echo
echo "Players on your network connect to (Multiplayer > Add Server):"
if [ "$(uname)" = "Darwin" ]; then
  for i in en0 en1; do ip=$(ipconfig getifaddr "$i" 2>/dev/null); [ -n "$ip" ] && echo "   $ip"; done
else
  hostname -I 2>/dev/null | tr ' ' '\n' | grep -E '^(10|172|192)\.' | sed 's/^/   /'
fi
echo "On this computer itself, use:  localhost"
echo "Type  stop  here to shut the server down safely."
echo
exec java -Xms1G -Xmx"$MEMORY" -jar paper.jar --nogui
