#!/usr/bin/env bash
# Proves that a guarantee test can fail. It breaks a temporary copy of the API, runs both guarantee tests
# against the copy, and succeeds only if the test for the broken guarantee fails and the other one passes.
#
#   guard-proof/prove.sh forgets-retries
#   guard-proof/prove.sh allows-double-booking
#
# API_REPO and API_REF choose the API to copy. PORT is where the copy listens.
set -euo pipefail

fault=${1:?Name a fault from guard-proof/faults, such as forgets-retries}
api_repo=${API_REPO:-https://github.com/Eyiah-Phandoh/spring-web-a-selassies-table.git}
api_ref=${API_REF:-main}
port=${PORT:-18080}

retry_test=RetrySafetyTest#repeatedRequestCreatesNoSecondReservation
conflict_test=TableConflictTest#takenTableIsRefused
case "$fault" in
    forgets-retries)       must_fail=$retry_test;    must_pass=$conflict_test ;;
    allows-double-booking) must_fail=$conflict_test; must_pass=$retry_test ;;
    *) echo "Unknown fault: $fault" >&2; exit 2 ;;
esac

suite=$(cd "$(dirname "$0")/.." && pwd)
url=http://localhost:$port
work=$(mktemp -d)
api_pid=

stop() {
    if [ -n "$api_pid" ]; then
        kill "$api_pid" 2>/dev/null || true
        wait "$api_pid" 2>/dev/null || true
    fi
    rm -rf "${work:?}"
}
trap stop EXIT

if curl --silent --output /dev/null --max-time 2 "$url"; then
    echo "Something is already listening on $url. Set PORT to a free port." >&2
    exit 2
fi

echo "== Breaking a temporary copy of the API: $fault"
git clone --quiet --config core.autocrlf=false "$api_repo" "$work/api"
git -C "$work/api" checkout --quiet "$api_ref"
git -C "$work/api" apply "$suite/guard-proof/faults/$fault.patch"
(cd "$work/api" && mvn -B -q -DskipTests package)

java -jar "$work"/api/target/tables-api-*.jar --server.port="$port" > "$work/api.log" 2>&1 &
api_pid=$!
for _ in $(seq 1 120); do
    curl --fail --silent --output /dev/null --max-time 2 "$url/api/tables" && break
    kill -0 "$api_pid" 2>/dev/null || { echo "The broken copy did not start:" >&2; cat "$work/api.log" >&2; exit 2; }
    sleep 0.5
done

# Runs one test from its own copy of the suite, and prints "passed" or "failed". A test that could not run at all
# proves nothing, so it stops the script.
run_test() {
    local copy=$work/${1%%#*} summary
    mkdir "$copy"
    cp -r "$suite/pom.xml" "$suite/src" "$copy"
    (cd "$copy" && API_BASE_URL=$url mvn -B test -Dtest="$1") > "$copy/run.log" 2>&1 || true
    summary=$(grep -hoE '<testsuite [^>]*>' "$copy"/target/surefire-reports/TEST-*.xml 2>/dev/null || true)
    case "$summary" in
        *' tests="1" errors="0" skipped="0" failures="0"'*) echo passed ;;
        *' tests="1" errors="0" skipped="0" failures="1"'*) echo failed ;;
        *) echo "This test did not run properly: $1" >&2; tail -40 "$copy/run.log" >&2; return 2 ;;
    esac
}

broken=$(run_test "$must_fail")
other=$(run_test "$must_pass")
echo "   $must_fail: $broken (must fail)"
echo "   $must_pass: $other (must pass)"

if [ "$broken" != failed ] || [ "$other" != passed ]; then
    echo "== NOT PROVED: the suite did not respond to this fault as it should."
    exit 1
fi
echo "== PROVED: the suite catches an API that $fault."
