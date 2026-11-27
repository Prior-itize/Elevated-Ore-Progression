#!/usr/bin/env bash
# Downloads the Minecraft 1.21.1 client jar and the Create 6.0.10 jar and extracts their block/item textures into
# build/ref (gitignored). tools/gen_textures.py reads them to fit our overlays around the real ore pixels.
# Nothing from here is ever packaged into the mod.
set -euo pipefail
OUT="${1:-build/ref}"
mkdir -p "$OUT/dl"
VURL=$(curl -s https://piston-meta.mojang.com/mc/game/version_manifest_v2.json | python3 -c "import json,sys;print([v['url'] for v in json.load(sys.stdin)['versions'] if v['id']=='1.21.1'][0])")
CURL=$(curl -s "$VURL" | python3 -c "import json,sys;print(json.load(sys.stdin)['downloads']['client']['url'])")
curl -s -o "$OUT/dl/client.jar" "$CURL"
curl -s -o "$OUT/dl/create.jar" https://cdn.modrinth.com/data/LNytGWDc/versions/UjX6dr61/create-1.21.1-6.0.10.jar
(cd "$OUT" && unzip -q -o dl/client.jar 'assets/minecraft/textures/block/*' && unzip -q -o dl/create.jar 'assets/create/textures/block/*')
echo "reference textures in $OUT/assets"
