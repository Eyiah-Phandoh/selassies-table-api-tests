# Test plan: Selassie's Table reservation API

The suite proves, on every push, that the reservation API keeps the promises in its OpenAPI contract.
Two of those promises matter most to the restaurant:

| Guarantee | The test that proves it |
| --- | --- |
| **A repeated reservation request creates nothing new** | `RetrySafetyTest.repeatedRequestCreatesNoSecondReservation` |
| **A table already taken for a slot is refused** | `TableConflictTest.takenTableIsRefused` |

## What is being tested

- **API:** [spring-web-a-selassies-table](https://github.com/Eyiah-Phandoh/spring-web-a-selassies-table),
  run as it is. Its code is never changed.
- **Contract:** the API's `docs/openapi.yaml`. The suite keeps its own copy, so a change to the API
  cannot quietly change what it is tested against.

| Path | GET | POST | PUT | DELETE |
| --- | --- | --- | --- | --- |
| `/api/tables` | 200 | 201, 400 | | |
| `/api/tables/{id}` | 200, 400, 404 | | 200, 400, 404 | 204, 400, 404 |
| `/api/tables/{tableId}/reservations` | | 201, 400, 404, 409, 422 | | |
| `/api/reservations` | 200, 400 | 201, 400, 404, 409 | | |
| `/api/reservations/{id}` | 200, 400, 404 | | 200, 400, 404, 409 | 204, 400, 404 |
| `/api/reservations/{id}/history` | 200, 400, 404 | | | |
| `/api/availability` | 200, 400 | | | |

There are two ways to create a reservation. `POST /api/tables/{tableId}/reservations` needs an
`Idempotency-Key` header and recognises retries. `POST /api/reservations` is older, takes no key, and
answers a retry with `409`.

## Tools

| Tool | Used for |
| --- | --- |
| Postman | Exploring the API by hand and sanity-checking the same endpoints |
| REST Assured and JUnit 5 | The automated suite |
| OpenAPI contract and a JSON Schema validator | Checking the shape of every response body |
| Allure | The report the owner reads |
| Docker and GitHub Actions | Running the suite the same way everywhere, on every push |

## Rules every test follows

1. **It is independent.** It creates its own table and removes what it made, so order never matters. It
   never relies on the API's starter data.
2. **It is written as given, when, then**, with a plain-English name.
3. **It checks the status, the headers that matter and the body.** Values are compared with what was sent,
   and the shape with the contract.
4. **It allows new fields.** The coming waitlist may add some. A missing, renamed or mistyped field fails.
5. **It uses dates relative to today**, because the API refuses times in the past.

Every error body is checked for `timestamp`, `status` and `error`. The contract then has two shapes:

| Shape | Also has | Returned when |
| --- | --- | --- |
| `ApiError` | `message`, `fields`, and `code` on `409` and `422` | A value is invalid, missing or refused |
| `UnreadableRequestError` | `path` | An older route cannot read the JSON, the id or the date |

## Scenarios

"A valid booking" means a table for 4 seats, 30 days from now at 19:30, for a party of 3, with a name and
the phone number `0209988776`.

### Retry safety: `RetrySafetyTest`

| ID | Scenario | Expected |
| --- | --- | --- |
| **R1** | **Send a valid booking, then send it again with the same key** | **Both `201`, same id and `Location`; only the second has `Idempotency-Replayed: true`; the table has exactly one reservation** |
| R2 | Send the same booking and key several times at once | All `201` with one id; exactly one is not a replay; one reservation exists |
| R3 | Retry after the booking was changed | `201` with the changed details; still one reservation |
| R4 | Retry after the booking was cancelled | `409` `BOOKING_CANCELLED`; nothing is booked |
| R5 | Reuse a key with only one thing changed: the date, time, party size, name, phone number or table | `422` `KEY_REUSED`; the first booking is untouched and nothing else is booked |
| R6 | Retry with the same key after a refusal, once the table is free | `201`, not marked as a replay |

### Table conflicts: `TableConflictTest`

A seating lasts 2 hours. The simultaneous tests here and in R2 make 20 attempts, because one can miss a race.

| ID | Scenario | Expected |
| --- | --- | --- |
| **C1** | **Another diner, with a new key, asks for a table and time already taken** | **`409` `TABLE_TAKEN`; only the first reservation exists** |
| C2 | Several diners ask for one table at the same moment | One `201`, the rest `409`; one reservation exists |
| C3 | Start 1 minute, 1 hour, and 1 hour 59 minutes before or after a booking | `409` `TABLE_TAKEN` |
| C4 | Start exactly 2 hours before or after a booking | `201` |
| C5 | A booking at 23:00, then 00:30 the next day, then 01:00 | `201`, `409`, `201` |
| C6 | The older `POST` onto a taken table | `409` `TABLE_TAKEN` |
| C7 | The older `PUT` moves a booking onto a taken table | `409` `TABLE_TAKEN`; the booking stays where it was |
| C8 | Cancel the booking, then ask for its slot | `201` |
| C9 | The same time on a different table | `201` |
| C10 | Send the same older `POST` twice | `201`, then `409` `TABLE_TAKEN`; one reservation exists |
| C11 | Several older `POST`s ask for one table at the same moment | One `201`, the rest `409`; one reservation exists |
| C12 | Two older `PUT`s move two bookings onto one free table at the same moment | One `200`, one `409`; the refused booking stays where it was |

### Reserve a table: `ReserveTableTest`

| ID | Scenario | Expected |
| --- | --- | --- |
| V1 | A valid booking | `201`; the body matches the request; `Location` leads to the reservation; no replay header |
| V2 | A party that exactly fills the table; a name of 100 characters; a key of 255 | `201` |
| V3 | Each field missing, wrongly typed or out of range (see `invalid-reservations.json`) | `400` naming that field; nothing is booked |
| V4 | No key, a key of 256 characters, a key with a forbidden character | `400` naming `Idempotency-Key` |
| V5 | A `tableId` in the body that differs from the path | `400` naming `tableId` |
| V6 | JSON that cannot be read; an id that is not a number | `400` |
| V7 | A date in the past | `400` naming `date` |
| V8 | A party one larger than the table | `422` `PARTY_TOO_LARGE` naming `partySize` |
| V9 | A table that does not exist | `404` |

### Older reservation routes

| ID | Class | Scenario | Expected |
| --- | --- | --- | --- |
| O1 | `CreateReservationTest` | A valid booking | `201`, matching body, working `Location` |
| O2 | `CreateReservationTest` | An invalid field; unreadable JSON; an unknown table | `400`, `400`, `404` |
| O3 | `GetReservationTest` | Fetch a reservation by its id | `200` with that reservation |
| O4 | `GetReservationTest` | An unknown id; an id that is not a number; an unreadable date | `404`, `400`, `400` |
| O5 | `UpdateReservationTest` | Change the time, party, name and phone; save without changes | `200`, and the change is kept |
| O6 | `UpdateReservationTest` | An unknown id or table; an invalid field; unreadable JSON or id | `404`, `400`, `400` |
| O7 | `CancelReservationTest` | Cancel a booking | `204`, no body; it can no longer be fetched or listed |
| O8 | `CancelReservationTest` | Cancel twice; an unknown id; an id that is not a number | `404`, `404`, `400` |
| O9 | `GetReservationTest` | List all reservations | `200`; the new ones are listed, and nothing is listed twice |
| O10 | `GetReservationTest` | List the reservations for one date | `200` with that date's reservations only, each listed once |

### History: `ReservationHistoryTest`

| ID | Scenario | Expected |
| --- | --- | --- |
| H1 | Create, change and cancel a booking | `200`: `CREATED`, `CHANGED`, `CANCELLED`, in order, with the old and new values |
| H2 | A retried booking | One `CREATED` entry |
| H3 | An unknown id; an id that is not a number | `404`, `400` naming `id` |

### Tables: `CreateTableTest`, `GetTableTest`, `UpdateTableTest`, `DeleteTableTest`

| ID | Scenario | Expected |
| --- | --- | --- |
| T1 | Add a table | `201`, matching body, working `Location` |
| T2 | Fetch a table by its id | `200` with that table |
| T3 | Change a table | `200`, and the change is kept |
| T4 | Remove a table | `204`, no body; it can no longer be fetched |
| T5 | Invalid or missing fields; unreadable JSON, on `POST` and `PUT` | `400` |
| T6 | An unknown id, on `GET`, `PUT` and `DELETE` | `404` |
| T7 | An id that is not a number, on `GET`, `PUT` and `DELETE` | `400` |
| T8 | List all tables | `200`; the new ones are listed, and nothing is listed twice |

### Availability: `AvailabilityTest`

| ID | Scenario | Expected |
| --- | --- | --- |
| A1 | A free table that fits | `200`, listed once, smallest first |
| A2 | A table that is taken, then freed by cancelling | Not listed, then listed |
| A3 | A party larger than the table | Not listed |
| A4 | Each input missing, unreadable or below its minimum; a date in the past | `400` naming the input |

## Running it

**By hand:** start the API with `mvn spring-boot:run` in its own repository, then import the collection and
environment from `postman/` and run it from top to bottom.

**Automatically:** with the API running, `mvn clean test` here. Set `API_BASE_URL` if it is not at
`http://localhost:8080`.

## When the suite passes

Every scenario above passes. A single failure turns the pipeline red. A run that finds no tests also fails.

A guarantee test is only worth having if it can fail. The pipeline therefore also breaks temporary copies of
the API, once so that it forgets retries and once so that it allows double bookings, and requires R1 and C1
to catch it.

## Out of scope

- **Logging in:** the API has none.
- **Load and speed.** A few requests are sent at once to check safety, not capacity.
- **Data surviving a restart:** the API keeps everything in memory.
- **A key expiring after 24 hours:** it cannot be observed without waiting or changing the API's settings.
- **Behaviour the contract does not describe,** such as unsupported methods or content types.
