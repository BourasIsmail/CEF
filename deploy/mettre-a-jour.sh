#!/usr/bin/env bash
# Récupère le code, reconstruit les images et relance les conteneurs (migrations Flyway au démarrage de l'API).
# Sauvegarder la base AVANT toute mise à jour qui contient une migration.
set -euo pipefail
cd "$(dirname "$0")/.."

git pull --ff-only
docker compose --profile frontend --profile proxy up -d --build
docker image prune -f >/dev/null
docker compose --profile frontend --profile proxy ps
