#!/usr/bin/env sh
# Active les hooks Git du dépôt (à lancer une fois après le clone).
set -e
git config core.hooksPath .githooks
chmod +x .githooks/* scripts/*.sh 2>/dev/null || true
echo "Hooks Git activés : chaque message de commit sera vérifié."
