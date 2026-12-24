#!/bin/bash
set -euo pipefail
if [ -e .env ]; then
  echo ".env already exists, refusing to overwrite"
  exit 1
fi
cp .env.example .env
for v in POSTGRES_PASSWORD USER_DB_PASSWORD MERCHANT_DB_PASSWORD \
         AUTH_DB_PASSWORD REDIS_PASSWORD; do
  SECRET=$(openssl rand -base64 32 | tr -d '=+/\n')
  sed "s|^${v}=.*|${v}=${SECRET}|" .env > .env.tmp && mv .env.tmp .env
done
JWT_SECRET=$(openssl rand -base64 64 | tr -d '=+/\n')
sed "s|^JWT_SECRET=.*|JWT_SECRET=${JWT_SECRET}|" .env > .env.tmp && mv .env.tmp .env
chmod 600 .env
echo "Generated .env (permissions 600)"
