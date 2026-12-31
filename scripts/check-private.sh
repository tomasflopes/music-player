#!/usr/bin/env bash
# Stops a push that would publish private data, in tracked files or in the messages of the commits being pushed.
# Extra words, one per line, go in scripts/private-words.txt (ignored by git, may be missing).
# usage: scripts/check-private.sh, or from .githooks/pre-push with git's ref lines on stdin.
set -uo pipefail
cd "$(git rev-parse --show-toplevel)" || exit 1

end='([^0-9.]|$)'
start='(^|[^0-9.])'
pattern="[A-Za-z0-9-]+\.ts\.net"
pattern="$pattern|/Users/[A-Za-z0-9._-]+"
pattern="$pattern|${start}100\.(6[4-9]|[7-9][0-9]|1[01][0-9]|12[0-7])(\.[0-9]{1,3}){2}$end"
pattern="$pattern|${start}192\.168(\.[0-9]{1,3}){2}$end"
pattern="$pattern|BEGIN [A-Z ]*PRIVATE KEY"
pattern="$pattern|[Bb]earer [A-Za-z0-9._~+/=-]{32,}"

words=$(mktemp)
trap 'rm -f "$words"' EXIT
grep -sv '^[[:space:]]*$' scripts/private-words.txt > "$words"

# stdin: path:line:text. Prints path:line of what still matches once the allowed example is gone.
matching() {
    sed -E 's/name\.tailnet\.ts\.net//g' | P="$pattern" awk -F: '
        { text = $0; sub(/^[^:]*:[^:]*:/, "", text); if (text ~ ENVIRON["P"]) print $1 ":" $2 ": private pattern" }'
}

# stdin: path:line:text, already matched against the words. Never prints the word.
named() {
    awk -F: '{ print $1 ":" $2 ": private word" }'
}

commits() {
    local sha remote_sha found=
    if [ ! -t 0 ]; then
        while read -r _ sha _ remote_sha; do
            found=1
            case $sha in *[!0]*) ;; *) continue ;; esac
            if git cat-file -e "$remote_sha^{commit}" 2>/dev/null; then
                git rev-list "$remote_sha..$sha"
            else
                git rev-list "$sha" --not --remotes
            fi
        done
    fi
    [ -n "$found" ] || git rev-list HEAD --not --remotes
}

messages() {
    for sha in $shas; do
        git log -1 --format=%B "$sha" | awk -v at="message of commit ${sha:0:9}" '{ print at ":" NR ":" $0 }'
    done
}

shas=$(commits)
log=$(messages)
hits=$(
    git grep -nIE -e "$pattern" | matching
    printf '%s\n' "$log" | matching
    if [ -s "$words" ]; then
        git grep -nIiF -f "$words" | named
        printf '%s\n' "$log" | grep -iF -f "$words" | named
    fi
)
[ -z "$hits" ] && exit 0
printf '%s\n' "$hits" >&2
echo "check-private: push stopped" >&2
exit 1
