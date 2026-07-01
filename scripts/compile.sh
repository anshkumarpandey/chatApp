#!/usr/bin/env bash
# Delegates to the main launcher
exec "$(cd "$(dirname "$0")/.." && pwd)/chat.sh" "$@"
