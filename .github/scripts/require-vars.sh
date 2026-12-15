#!/usr/bin/env bash
# Fails with a readable error when a deploy workflow's GitHub variables aren't set.
# Usage: require-vars.sh NAME... (each passed to the step as an env var of the same name)
# Where they're set: docs/deployment.md, "One-time setup".
missing=()
for name in "$@"; do
  [ -n "${!name:-}" ] || missing+=("$name")
done
if [ ${#missing[@]} -gt 0 ]; then
  echo "::error::Missing GitHub variables: ${missing[*]} (see docs/deployment.md, \"One-time setup\")"
  exit 1
fi
