#!/bin/bash
# Resume check.sh after its push: wait for the runs of SHA and fetch the reports. Usage: resume.sh SHA [full|ui]
SHA=$1; MODE=${2:-full}
cd "$(git -C "$(dirname "$0")" rev-parse --show-toplevel)"
S=${ISG_OUT:-/tmp/isg-ci}   # where the reports and screenshots land (tests/, ui/)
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
