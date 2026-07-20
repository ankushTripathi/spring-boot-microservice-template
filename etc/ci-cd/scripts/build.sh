#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../../code"

./gradlew build -x test -x check
