#!/usr/bin/env bash
# Run on the Mac: copies the project to the Minikube host, then builds and deploys there.
set -euo pipefail

REMOTE="${REMOTE:-keshav@192.168.1.12}"
SSH_KEY="${SSH_KEY:-$HOME/.ssh/ubuntu_home_key}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"

rsync -az --delete --exclude target --exclude .idea --exclude .claude \
  -e "ssh -i $SSH_KEY" "$ROOT/" "$REMOTE:fx-invoice/"
ssh -i "$SSH_KEY" "$REMOTE" 'bash ~/fx-invoice/scripts/remote-build-deploy.sh'
