#!/usr/bin/env bash
# Prépare une VM Ubuntu : Docker, Compose, git, pare-feu. À lancer une fois, depuis la racine du dépôt cloné.
set -euo pipefail

if [ "$(id -u)" -ne 0 ]; then exec sudo bash "$0" "$@"; fi

apt-get update
apt-get install -y ca-certificates curl git ufw
if ! command -v docker >/dev/null 2>&1; then
  curl -fsSL https://get.docker.com | sh
fi
apt-get install -y docker-compose-plugin || true

# Ports exposés : SSH, interface (80) et API (8080) pour l'équipement d'entreprise.
ufw allow OpenSSH
ufw allow 80/tcp
ufw allow 8080/tcp
ufw --force enable

if [ -n "${SUDO_USER:-}" ]; then usermod -aG docker "$SUDO_USER"; fi

cd "$(dirname "$0")/.."
if [ ! -f .env ]; then
  cp .env.example .env
  echo ">> .env créé : renseigner la base, JWT_SECRET, le compte admin, BACKEND_PORT=8081, COOKIE_SECURE=true et CORS_ALLOWED_ORIGINS."
fi
echo "OK. Se reconnecter (groupe docker), éditer .env, puis : bash deploy/mettre-a-jour.sh"
