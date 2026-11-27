#!/usr/bin/env bash
set -euo pipefail

usage() {
  echo "Usage: $0 <patch|minor|major> [current_tag]" >&2
  exit 1
}

if [ "$#" -lt 1 ] || [ "$#" -gt 2 ]; then
  usage
fi

BUMP_TYPE="$1"
case "$BUMP_TYPE" in
  patch|minor|major) ;;
  *)
    echo "Error: Unsupported bump type '$BUMP_TYPE'. Expected patch, minor, or major." >&2
    exit 1
    ;;
esac

if [ "$#" -eq 2 ]; then
  PREVIOUS_TAG="$2"
else
  PREVIOUS_TAG="$(
    git tag --list 'v[0-9]*.[0-9]*.[0-9]*' --sort=-v:refname \
      | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' \
      | head -n 1 || true
  )"
fi

if [ -z "$PREVIOUS_TAG" ]; then
  MAJOR=0
  MINOR=0
  PATCH=0
else
  if [[ ! "$PREVIOUS_TAG" =~ ^v([0-9]+)\.([0-9]+)\.([0-9]+)$ ]]; then
    echo "Error: Invalid SemVer tag '$PREVIOUS_TAG'. Expected format vMAJOR.MINOR.PATCH." >&2
    exit 1
  fi
  MAJOR=$((10#${BASH_REMATCH[1]}))
  MINOR=$((10#${BASH_REMATCH[2]}))
  PATCH=$((10#${BASH_REMATCH[3]}))
fi

case "$BUMP_TYPE" in
  major)
    NEXT_MAJOR=$((MAJOR + 1))
    NEXT_MINOR=0
    NEXT_PATCH=0
    ;;
  minor)
    NEXT_MAJOR=$MAJOR
    NEXT_MINOR=$((MINOR + 1))
    NEXT_PATCH=0
    ;;
  patch)
    NEXT_MAJOR=$MAJOR
    NEXT_MINOR=$MINOR
    NEXT_PATCH=$((PATCH + 1))
    ;;
esac

if [ "$NEXT_MINOR" -ge 100 ] || [ "$NEXT_PATCH" -ge 100 ]; then
  echo "Error: Minor ($NEXT_MINOR) and patch ($NEXT_PATCH) must be < 100 for monotonic versionCode calculation." >&2
  exit 1
fi

VERSION_NAME="${NEXT_MAJOR}.${NEXT_MINOR}.${NEXT_PATCH}"
TAG_NAME="v${VERSION_NAME}"
VERSION_CODE=$((NEXT_MAJOR * 10000 + NEXT_MINOR * 100 + NEXT_PATCH))

echo "previous_tag=${PREVIOUS_TAG}"
echo "version_name=${VERSION_NAME}"
echo "tag_name=${TAG_NAME}"
echo "version_code=${VERSION_CODE}"
