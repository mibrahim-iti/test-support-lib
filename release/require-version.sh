#!/usr/bin/env bash
# Fails unless the argument is a version of three numbers. The version comes from the job that builds, where plugins and tests of others run, and it ends up
# in file names and addresses of the jobs with the secrets.
#   release/require-version.sh 1.2.3
set -euo pipefail

if ! [[ "$1" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then printf 'Not a version of three numbers: %q\n' "$1" >&2; exit 1; fi
