#!/usr/bin/env bash
set -euo pipefail
project_dir="$(cd "$(dirname "$0")/.." && pwd)"
sketch_dir="$(mktemp -d)"
trap 'rm -rf "$sketch_dir"' EXIT
mkdir -p "$sketch_dir/DriveSafe"
cp "$project_dir"/DriveSafe-firmware/*.{ino,h,cpp} "$sketch_dir/DriveSafe/"
"${ARDUINO_CLI:-arduino-cli}" compile \
  --fqbn esp32:esp32:esp32:PartitionScheme=huge_app \
  --jobs 1 \
  --output-dir "$project_dir/DriveSafe-firmware/build" \
  "$sketch_dir/DriveSafe"
