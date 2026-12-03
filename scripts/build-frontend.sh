#!/usr/bin/env bash
# Build the team frontend (HYcho13/idea-assist-demo) and bundle it into this server's static resources.
# Spring Boot then serves it at the app root, i.e. https://daelim.minq.live/team3/ behind the classroom proxy.
# Usage: scripts/build-frontend.sh [frontend-dir]   (default: ../idea-assist-demo)
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
frontend="$(cd "${1:-$root/../idea-assist-demo}" && pwd)"
static="$root/src/main/resources/static"
pnpm=(npx --yes "--package=pnpm@11.25.0" -- pnpm)

cd "$frontend"
"${pnpm[@]}" install --frozen-lockfile
"${pnpm[@]}" test
VITE_DEFAULT_MODE=server "${pnpm[@]}" build

rm -rf "$static/assets" "$static/index.html"
cp -R "$frontend/dist-demo/." "$static/"
echo "Frontend $(git -C "$frontend" rev-parse --short HEAD 2>/dev/null || echo local) copied to $static"
