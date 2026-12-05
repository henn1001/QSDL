#!/bin/bash

init() {
  uv sync --all-extras

  # init vscode
  for file in launch.json settings.json; do
    if [ ! -f ".vscode/$file" ] && [ -f ".vscode/${file}.template" ]; then
      cp ".vscode/${file}.template" ".vscode/$file"
    fi
  done
}

lint() {
  ruff format
  ruff check "$@"
}

test() {
  uv run pytest "$@"
}

test-integration() {
  uv run pytest -m integration -n 4 "$@"
}

test-smoke() {
  uv run python examples/run-spring-smoke.py "$@"
}

generate-spring() {
 uv run qsdl generate spring \
   -i examples/00-pet-store/domain/pet-store.qsdl \
   -o examples/00-pet-store/web \
   -S artifact_id=pet-store-web -S database=NO --prune-orphans

 uv run qsdl generate spring \
   -i examples/00-pet-store/domain/pet-store.qsdl \
   -o examples/00-pet-store/hibernate \
   -S artifact_id=pet-store-hibernate -S database=HIBERNATE --prune-orphans
}

build() {
  uv build
}

build-docker() (
  wheel_dir=$(mktemp -d) || exit
  trap 'rm -rf "$wheel_dir"' EXIT
  uv build --wheel --out-dir "$wheel_dir" &&
    docker build --build-context "wheel=$wheel_dir" -t qsdl .
)

release() {
  npx --yes commit-and-tag-version@13.3.0 -a "$@"
}

clean() {
  echo "cleaning..."
  rm -rf .pytest_cache/ .ruff_cache/ dist/ .coverage srcgen/
  find src tests -type d \
    \( -name "*.egg-info" -o -name "__pycache__" \) \
    -exec rm -rf {} +
}

# Dynamically dispatch to functions
if false; then
  echo
elif declare -F "$1" >/dev/null && [[ "$1" != _* ]]; then
  "$@"
else
  echo "Usage: $(basename "$0") [OPTIONS]"
  echo
  echo -e "\033[1;4;32m""Options:""\033[0;34m"
  compgen -A function | grep -v '^_'
  echo -e "\033[0m"
fi
