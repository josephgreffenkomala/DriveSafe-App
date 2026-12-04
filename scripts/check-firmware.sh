#!/usr/bin/env bash
set -euo pipefail
project_dir="$(cd "$(dirname "$0")/.." && pwd)"
check_dir="$(mktemp -d)"
trap 'rm -rf "$check_dir"' EXIT
for source in "$project_dir"/tests/firmware/*_test.cpp; do
  binary="$check_dir/$(basename "$source" .cpp)"
  "${CXX:-g++}" -std=c++17 -Wall -Wextra -Werror "$source" -o "$binary"
  "$binary"
done
echo "Firmware host checks passed"
