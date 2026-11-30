#!/bin/bash
# One push, everything at once: the build, the game tests and the UI screenshots start together on GitHub and run in
# parallel (the build's compile errors show first). Usage: tools/ci/check.sh [full|ui|nocache]
#   Reports land in $ISG_OUT (default /tmp/isg-ci): tests/isg_gametests_report.txt, ui/isg_uishots_report.txt, ui/isg_*_x2.png
#   full - build + game tests + screenshots (default)
#   ui   - build + screenshots only: for changes that are only visuals (skips the ~10 min of game tests)
MODE=${1:-full}
cd "$(git -C "$(dirname "$0")" rev-parse --show-toplevel)"
S=${ISG_OUT:-/tmp/isg-ci}   # where the reports and screenshots land (tests/, ui/)
git add -A && git -c user.name=Claude -c user.email=noreply@anthropic.com commit -qm wip
TAG="[ui]"; [ "$MODE" = full ] && TAG="[test] [ui]"; [ "$MODE" = nocache ] && TAG="[test] [ui] [full]"
git checkout -q smoketest && git rm -r -q -f src tools 2>/dev/null; git checkout main -- src tools build.gradle gradle.properties .github && git add -A && git -c user.name=Claude -c user.email=noreply@anthropic.com commit -q --allow-empty -m "smoke $TAG"
SHA=$(git rev-parse HEAD); git push -q -f origin smoketest; git checkout -q main
echo "pushed $SHA ($MODE)"
find_run() {   # workflow name -> run id for this push (dispatching it if the push didn't start one)
  for k in $(seq 1 40); do
    u=$(gh run list --branch smoketest --workflow "$1" -L8 --json databaseId,headSha,conclusion --jq "[.[] | select(.headSha==\"$SHA\" and .conclusion!=\"skipped\")][0].databaseId")
    [ -n "$u" ] && [ "$u" != "null" ] && { echo $u; return; }
    [ $k = 6 ] && gh workflow run "$2" --ref smoketest >/dev/null 2>&1
    sleep 10
  done
}
B=$(find_run "Build jar" build.yml)
U=$(find_run "UI screenshots" ui.yml)
[ "$MODE" = full -o "$MODE" = nocache ] && T=$(find_run "Game tests" tests.yml)
echo "build $B  ui $U  tests ${T:-skipped}"
gh run watch $B --exit-status >/dev/null 2>&1 || { echo BUILD FAILED; gh run view $B --log-failed | grep -E "\.java:[0-9]+: error" -A2 | head -40; exit 1; }
echo BUILD OK
for r in $U $T; do until [ "$(gh run view $r --json status --jq .status)" = "completed" ]; do sleep 20; done; done
if [ -n "$T" ]; then
  rm -rf $S/tests && mkdir -p $S/tests
  for k in $(seq 1 20); do git fetch -q --depth 1 origin +game-tests:refs/remotes/origin/game-tests; git log -1 --format=%s origin/game-tests | grep -q "$SHA" && break; sleep 6; done
  git archive origin/game-tests | tar -x -C $S/tests
  head -1 $S/tests/isg_gametests_report.txt; grep -E "^(FAIL|CRASH)" $S/tests/isg_gametests_report.txt | cut -c1-400
fi
for k in $(seq 1 20); do git fetch -q --depth 1 origin +ui-shots:refs/remotes/origin/ui-shots; git log -1 --format=%s origin/ui-shots | grep -q "$SHA" && break; sleep 6; done
rm -rf $S/ui && mkdir -p $S/ui && git --work-tree=$S/ui checkout origin/ui-shots -- . && git reset -q
head -1 $S/ui/isg_uishots_report.txt; grep -n "PROBLEM\|problem:" $S/ui/isg_uishots_report.txt | head -10
