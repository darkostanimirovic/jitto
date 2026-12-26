#!/usr/bin/env bash
# Report large source files. The limit is a review prompt, so warnings do not fail CI.
set -euo pipefail
cd "$(dirname "$0")/.."
limit=300

git ls-files -z --cached --others --exclude-standard -- \
    '*.java' '*.c' '*.h' '*.swift' '*.metal' '*.py' '*.sh' |
{
    checked=0
    large=0
    while IFS= read -r -d '' file; do
        [[ -f "$file" && ! -L "$file" ]] || continue
        lines=$(awk 'END { print NR }' < "$file")
        checked=$((checked + 1))
        if (( lines > limit )); then
            printf 'warning: %q has %d lines (+%d). Review its responsibilities.\n' \
                "$file" "$lines" "$((lines - limit))"
            large=$((large + 1))
        fi
    done
    printf 'Checked %d source files. %d over the %d-line guideline.\n' "$checked" "$large" "$limit"
}
