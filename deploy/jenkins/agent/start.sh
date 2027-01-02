#!/bin/sh
# Lets the user "jenkins" use Docker, then waits for the controller to connect over SSH.
set -eu

# The group that owns Docker's socket has another number on each system.
gid=$(stat -c %g /var/run/docker.sock)
group=$(getent group "$gid" | cut -d: -f1)
if [ -z "$group" ]; then
    group=docker-host
    groupadd -g "$gid" "$group"
fi
usermod -aG "$group" jenkins

# /run is empty at every start, and the SSH server needs this folder.
mkdir -p /run/sshd
exec setup-sshd "$(cat /run/secrets/jenkins-agent-key.pub)"
