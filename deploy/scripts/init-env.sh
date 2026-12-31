#!/bin/sh
# Creates .env and gives every empty password in it a random value.
# Safe to run again: a value that is already set is never changed.
set -eu
cd "$(dirname "$0")/../.."
umask 077

[ -f .env ] || grep -v '^#' .env.example | grep '=' > .env

for name in $(sed -n 's/^\([A-Z_]*_PASSWORD\)=$/\1/p' .env.example); do
    if grep -q "^$name=." .env; then
        echo "kept     $name"
        continue
    fi
    value=$(od -An -N24 -tx1 /dev/urandom | tr -d ' \n')
    grep -v "^$name=" .env > .env.new || true
    echo "$name=$value" >> .env.new
    mv .env.new .env
    echo "created  $name"
done
