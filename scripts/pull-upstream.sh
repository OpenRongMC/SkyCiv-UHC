#!/usr/bin/env bash
# Pull / re-clone SkyCiv upstreams via local SOCKS proxy (FlClash default :7890)
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
export ALL_PROXY="${ALL_PROXY:-socks5://127.0.0.1:7890}"
export all_proxy="${all_proxy:-$ALL_PROXY}"
export https_proxy="${https_proxy:-$ALL_PROXY}"
export http_proxy="${http_proxy:-$ALL_PROXY}"

pull_or_clone() {
  local url="$1" dest="$2"
  if [ -d "$dest/.git" ]; then
    echo ">> pull $dest"
    git -C "$dest" pull --ff-only || git -C "$dest" fetch --depth 1 origin && git -C "$dest" reset --hard FETCH_HEAD
  else
    echo ">> clone $url -> $dest"
    mkdir -p "$(dirname "$dest")"
    git clone --depth 1 "$url" "$dest"
  fi
}

pull_or_clone https://github.com/BentoBoxWorld/AOneBlock.git "$ROOT/plugins/aoneblock"
pull_or_clone https://github.com/BentoBoxWorld/BentoBox.git "$ROOT/plugins/bentobox"
pull_or_clone https://github.com/BentoBoxWorld/Border.git "$ROOT/plugins/bentobox-border"
pull_or_clone https://github.com/HydrolienF/VoidWorldGenerator.git "$ROOT/plugins/void-world-generator"
pull_or_clone https://github.com/ScreamingSandals/BedWars.git "$ROOT/refs/screaming-bedwars"

echo "OK. See docs/UPSTREAM.md"
