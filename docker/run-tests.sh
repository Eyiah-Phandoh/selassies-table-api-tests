#!/usr/bin/env bash
# Runs the suite, always builds the report, and exits with the suite's own result.
set -uo pipefail

results=/results
mkdir -p "$results"
rm -rf "${results:?}"/*

mvn -B -o test
tests=$?

mkdir -p target/allure-results
printf 'API.address=%s\nAPI.commit=%s\n' "${API_BASE_URL:-see config}" "${API_COMMIT:-unknown}" \
    > target/allure-results/environment.properties
node /opt/allure/node_modules/allure/cli.js generate target/allure-results \
    --config allurerc.mjs --output target/allure-report
report=$?

cp -r target/allure-results target/allure-report target/surefire-reports "$results"/ || report=1
chmod -R a+rwX "$results"

if [ "$tests" -ne 0 ]; then
    echo "The test run failed."
    exit "$tests"
fi
if [ "$report" -ne 0 ]; then
    echo "The tests passed, but their report could not be saved."
    exit "$report"
fi
