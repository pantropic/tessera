#!/usr/bin/env bash
# SPDX-License-Identifier: Apache-2.0
# Releases main if the app changed since the last version tag, by pushing the tag for the version in
# app/build.gradle.kts; the tag's own pipeline builds and publishes. Run by the job "weekly-release" in
# .gitlab-ci.yml; needs the full history with tags. With DRY_RUN=1 it only says what it would do.
set -euo pipefail

last_tag=$(git tag --list 'v[0-9]*' --sort=-v:refname | head -n 1)

# Compares the contents, not the commits: only what ends up in the app is worth a release.
if git diff --quiet "$last_tag" HEAD -- app gradle ':(exclude)app/src/test'; then
  echo "Nothing in the app changed since $last_tag, so there is no release this week."
  exit 0
fi

version_name=$(sed -nE 's/^ *versionName = "(.*)"$/\1/p' app/build.gradle.kts)
version_code=$(sed -nE 's/^ *versionCode = ([0-9]+)$/\1/p' app/build.gradle.kts)
changelog="fastlane/metadata/android/en-US/changelogs/$version_code.txt"
tag="v$version_name"

# A tag can't be taken back, so anything unfinished stops here and fails the pipeline, which sends a mail.
if [[ ! "$tag" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  echo "\"$version_name\" is not a version like 1.2.3."
  exit 1
fi
if git rev-parse --quiet --verify "refs/tags/$tag" > /dev/null; then
  echo "The app changed since $last_tag, but the version is still $version_name. Raise it and write its changelog."
  exit 1
fi
if [ ! -f "$changelog" ]; then
  echo "$changelog is missing."
  exit 1
fi

if [ "${DRY_RUN:-}" = 1 ]; then
  echo "Would release $tag from $(git rev-parse --short HEAD)."
  exit 0
fi
if [ -z "${RELEASE_TAG_TOKEN:-}" ]; then
  echo "RELEASE_TAG_TOKEN is not set (see .gitlab-ci.yml), so $tag can't be pushed."
  exit 1
fi

# The checks ran when this commit was pushed to main. Right after a merge they may still be running, so wait.
pipelines="$CI_API_V4_URL/projects/$CI_PROJECT_ID/pipelines?ref=main&source=push&sha=$(git rev-parse HEAD)"
for ((minute = 0; ; minute++)); do
  status=$(curl --fail --silent --show-error "$pipelines" | grep -o '"status":"[a-z_]*"' | head -n 1 | cut -d '"' -f 4 || true)
  case "$status" in
    success) break ;;
    failed | canceled | skipped)
      echo "The checks of this commit on main: $status. Nothing was released."
      exit 1
      ;;
  esac
  if [ "$minute" -ge "${WAIT_MINUTES:-30}" ]; then
    echo "The checks of this commit on main did not finish (${status:-no pipeline found}). Nothing was released."
    exit 1
  fi
  echo "Waiting for the checks on main (${status:-no pipeline found})."
  sleep 60
done

git -c user.name="Tessera CI" -c user.email="noreply@gitlab.com" tag -a "$tag" -m "Tessera $version_name"

# Git gets the token from this helper, so it never shows up in the URL or the process arguments. The empty one
# before it drops the runner's own: a tag pushed with the job token would start no pipeline. Not GIT_ASKPASS, as
# the runner sets credential.interactive=never, which makes git skip that.
export RELEASE_TAG_TOKEN
# shellcheck disable=SC2016 # Expanded by the helper's shell, not here.
helper='!f() { [ "$1" != get ] || printf "password=%s\n" "$RELEASE_TAG_TOKEN"; }; f'
git -c credential.helper= -c credential.helper="$helper" \
  push "https://oauth2@$CI_SERVER_HOST/$CI_PROJECT_PATH.git" "refs/tags/$tag"
echo "Pushed $tag. Its pipeline builds and publishes the release."
