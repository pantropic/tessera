#!/usr/bin/env bash
# SPDX-License-Identifier: Apache-2.0
# Opens the merge request from dev to main for the week's release, if the app changed since the last
# version tag. Run by the job "weekly-release" in .gitlab-ci.yml; needs the full history with tags.
# With DRY_RUN=1 it only prints the merge request.
set -euo pipefail

last_tag=$(git tag --list 'v[0-9]*' --sort=-v:refname | head -n 1)

# Compares the contents, not the commits: only what ends up in the app is worth a release.
if git diff --quiet "$last_tag" HEAD -- app gradle ':(exclude)app/src/test'; then
  echo "Nothing in the app changed since $last_tag, so there is no release this week."
  exit 0
fi

# Between the merge and the tag, main already has everything and GitLab has nothing to merge.
git fetch --quiet origin main
if git merge-base --is-ancestor HEAD FETCH_HEAD; then
  echo "main already has everything from dev; only the version tag is missing."
  exit 0
fi

version_name=$(sed -nE 's/^ *versionName = "(.*)"$/\1/p' app/build.gradle.kts)
version_code=$(sed -nE 's/^ *versionCode = ([0-9]+)$/\1/p' app/build.gradle.kts)
changelog="fastlane/metadata/android/en-US/changelogs/$version_code.txt"

if [ "v$version_name" = "$last_tag" ]; then
  title="Weekly release"
  notes="**Still to do:** raise the version and write its changelog; \`dev\` still says $version_name."
elif [ ! -f "$changelog" ]; then
  title="Release $version_name"
  notes="**Still to do:** write \`$changelog\`."
else
  title="Release $version_name"
  notes=$(cat "$changelog")
fi

description="$notes

Commits since $last_tag:

$(git log --no-merges --format='- %h %s' "$last_tag..HEAD")

Merging this publishes nothing: the release starts with the version tag on \`main\`."

if [ "${DRY_RUN:-}" = 1 ]; then
  printf '%s\n\n%s\n' "$title" "$description"
  exit 0
fi

if [ -z "${RELEASE_MR_TOKEN:-}" ]; then
  echo "RELEASE_MR_TOKEN is not set. Open the merge request by hand:"
  echo "$CI_PROJECT_URL/-/merge_requests/new?merge_request%5Bsource_branch%5D=dev&merge_request%5Btarget_branch%5D=main"
  exit 0
fi

api="$CI_API_V4_URL/projects/$CI_PROJECT_ID/merge_requests"
# Passed through a file descriptor, so the token never shows up among the process arguments.
request() { curl --fail --silent --show-error --header @<(printf 'PRIVATE-TOKEN: %s' "$RELEASE_MR_TOKEN") "$@"; }

if [ "$(request "$api?state=opened&source_branch=dev&target_branch=main")" != "[]" ]; then
  echo "The merge request from dev to main is already open."
  exit 0
fi

request --output /dev/null \
  --data-urlencode "source_branch=dev" \
  --data-urlencode "target_branch=main" \
  --data-urlencode "title=$title" \
  --data-urlencode "description=$description" \
  --data-urlencode "remove_source_branch=false" \
  "$api"
echo "Opened the merge request \"$title\"."
