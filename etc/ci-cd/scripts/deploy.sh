#!/usr/bin/env bash
set -euo pipefail

env="${1:?usage: deploy.sh <dev|uat|prod>}"
service="${2:-microservice}"

cd "$(dirname "$0")/../.."
kubectl apply -k "cloud/${env}/${service}"
