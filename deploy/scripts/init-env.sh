#!/bin/sh
# Creates .env with random passwords, the keys that sign the sign-in tokens, and the key that
# Jenkins uses to reach its agent.
# Safe to run again: a password or key that exists is never changed.
set -eu
cd "$(dirname "$0")/../.."
umask 077

[ -f .env ] || grep -v '^#' .env.example | grep '=' > .env

for name in $(sed -n 's/^\([A-Z_]*_PASSWORD\)=$/\1/p' .env.example); do
    if grep -q "^$name=." .env; then
        echo "kept     $name"
        continue
    fi
    # SonarQube insists on a capital letter and a special character.
    value=$(od -An -N24 -tx1 /dev/urandom | tr -d ' \n')-A
    grep -v "^$name=" .env > .env.new || true
    echo "$name=$value" >> .env.new
    mv .env.new .env
    echo "created  $name"
done

# The key pair for sign-in tokens. Only identity-service gets the private key. The other services
# get the public key, which can check a token but can't make one.
mkdir -p secrets
if [ -s secrets/token-private.pem ]; then
    echo "kept     secrets/token-private.pem"
else
    openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out secrets/token-private.pem
    echo "created  secrets/token-private.pem"
fi
openssl pkey -in secrets/token-private.pem -pubout -out secrets/token-public.pem

if [ -s secrets/jenkins-agent-key ]; then
    echo "kept     secrets/jenkins-agent-key"
else
    ssh-keygen -q -t ed25519 -N '' -C jenkins -f secrets/jenkins-agent-key
    echo "created  secrets/jenkins-agent-key"
fi
