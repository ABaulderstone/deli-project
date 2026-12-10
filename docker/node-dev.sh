#!/bin/sh
# Entry point for the crm and storefront services in compose.yaml. node_modules is a Docker volume
# (the host's copy has macOS binaries for esbuild, rollup and Tailwind, which don't run on Linux),
# so install into it whenever package-lock.json differs from the last install, then run the command.
set -eu

stamp=node_modules/.compose-installed-lock.json

if ! cmp -s package-lock.json "$stamp" 2>/dev/null; then
  echo "package-lock.json changed since the last install: running npm ci..."
  npm ci --no-audit --no-fund
  cp package-lock.json "$stamp"
fi

exec "$@"
