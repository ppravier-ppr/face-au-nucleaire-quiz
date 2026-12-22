#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WEB_DIR="${REPO_ROOT}/web"
BRANCH="gh-pages"
TMP_DIR="$(mktemp -d)"

cleanup() {
  git -C "${REPO_ROOT}" worktree remove --force "${TMP_DIR}" >/dev/null 2>&1 || true
  rm -rf "${TMP_DIR}"
}
trap cleanup EXIT

if git -C "${REPO_ROOT}" show-ref --verify --quiet "refs/heads/${BRANCH}"; then
  git -C "${REPO_ROOT}" worktree add --force "${TMP_DIR}" "${BRANCH}"
  find "${TMP_DIR}" -mindepth 1 -maxdepth 1 ! -name '.git' -exec rm -rf {} +
else
  git -C "${REPO_ROOT}" worktree add --detach "${TMP_DIR}"
  git -C "${TMP_DIR}" checkout --orphan "${BRANCH}"
  git -C "${TMP_DIR}" rm -rf . >/dev/null 2>&1 || true
fi

cp -r "${WEB_DIR}/index.html" "${WEB_DIR}/manifest.webmanifest" "${WEB_DIR}/assets" "${WEB_DIR}/css" "${WEB_DIR}/data" "${WEB_DIR}/js" "${TMP_DIR}/"
touch "${TMP_DIR}/.nojekyll"

git -C "${TMP_DIR}" add -A
if git -C "${TMP_DIR}" diff --cached --quiet; then
  echo "No changes to commit on ${BRANCH}."
else
  git -C "${TMP_DIR}" commit -m "Prepare Quiz Face au Nucléaire web app for GitHub Pages"
fi

echo "Local branch '${BRANCH}' is ready."
