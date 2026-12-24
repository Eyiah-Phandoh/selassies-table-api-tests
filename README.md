# Selassie's Table: API tests

Automated tests for the [Selassie's Table reservation API](https://github.com/Eyiah-Phandoh/spring-web-a-selassies-table).
They run on every push and turn the pipeline red if a reservation can be duplicated, a table can be booked
twice, or an endpoint stops keeping the promises in its contract. The API's own code is never changed.

| Document | What it covers |
| --- | --- |
| [Test plan](TESTPLAN.md) | Every endpoint and scenario, and which test proves each guarantee |
| [Rationale](docs/rationale.md) | Why these scenarios and checks, how the waitlist fits in, and the improvement |
| [Test note](docs/test-note.md) | What is and is not covered |

## Running the tests

Needs JDK 21 and Maven 3.9. Start the API in its own repository with `mvn spring-boot:run`, then run this here:

```bash
mvn clean test
```

To run one group, name its tag: `retry-safety`, `conflict`, `reservations`, `tables`, `availability`,
`history`, `contract` or `negative`.

```bash
mvn test -Dgroups=retry-safety
```

### In Docker

This needs only Docker. It builds the API from its `main` branch, waits until it is ready, runs the suite and
exits with the suite's result.

```bash
docker compose -f docker/docker-compose.yml up --build --exit-code-from tests
```

The report is then at `target/docker-results/allure-report/index.html`.

### Settings

| Environment variable | Default | What it does |
| --- | --- | --- |
| `API_BASE_URL` | `http://localhost:8080` | Where the API is |
| `TEST_ENV` | `dev` | Which file in `src/test/resources/config` to use |
| `API_SOURCE` | The API's `main` branch | Docker only: a folder or Git address to build the API from |

No secrets are needed, because the API has no login.

## Reading the report

Open `index.html` in a browser. Tests are grouped by what they protect, starting from plain names such as
"Guarantee: a retry never books twice". Red means failed. Open a failed test to see what was expected, what the
API answered, and the requests that led there.

After a local run, `mvn allure:report` builds a report in `target/site/allure-maven-plugin`. It downloads
its own tools the first time and takes a couple of minutes.

## The pipeline

[`api-tests.yml`](.github/workflows/api-tests.yml) runs on every push and pull request, every night, and on
demand from the Actions tab.

| Job | What it does |
| --- | --- |
| Run the suite | Runs everything in Docker and saves the report as the `allure-report` artifact, even after a failure |
| Prove the suite catches... | Breaks a temporary copy of the API and requires the matching guarantee test to fail |

### Running it when the API changes

Every push to the API's repository runs this pipeline against the pushed commit. A small workflow there,
[`api-tests.yml`](https://github.com/Eyiah-Phandoh/spring-web-a-selassies-table/blob/main/.github/workflows/api-tests.yml),
calls the one here. It always uses this repository's `main` branch, and its results and report appear under
the Actions tab of the API's repository.

## Postman

Import both files from `postman/` and run the collection from top to bottom, or use the command line:

```bash
npx newman run postman/selassies-table.postman_collection.json -e postman/local.postman_environment.json
```

## Project layout

```text
.github/workflows/    The pipeline
docker/               Runs the API and the tests in containers
guard-proof/          Breaks copies of the API to prove the guarantee tests can fail
postman/              The collection and its environment
src/test/java/api/
  base/               What every test shares: its own tables, and clean-up
  specs/              Reusable requests, and the responses the contract allows
  models/             Request and response bodies
  tests/              One folder per feature
  utils/              Settings, test data and the contract check
src/test/resources/
  config/             Settings per environment
  contract/           The API's OpenAPI contract
  testdata/           Valid and invalid inputs
```

## When the contract changes

The suite tests against its own copy of the contract. After an agreed change to the API, copy the API's
`docs/openapi.yaml` over `src/test/resources/contract/openapi.yaml` and add tests for what is new.
