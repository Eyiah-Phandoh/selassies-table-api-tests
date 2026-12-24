# Rationale

## Why these scenarios

The last untested release put two parties at one table. The scenarios were chosen by asking what would hurt
the restaurant or its diners most, in this order:

1. **A retry books twice, or a table is double-booked.** These have the most tests: one after the other, at the
   same moment, after a change, after a cancellation and across midnight. All three routes that can write a
   reservation are tested with a table that is already taken, and with requests that arrive at the same moment.
   A guarantee that holds on one route and not another is not a guarantee.
2. **A refusal misleads the app.** Two different problems share `409` and two share `422`, so those tests check
   the `code` that tells the app how to react, not only the status.
3. **Bad input is accepted.** Each invalid input is sent alone, so a failure points to one cause. After a refusal
   the tests confirm that nothing was booked or changed.
4. **An endpoint stops keeping its contract.** Every operation is exercised, with each status it documents.

## Why these checks

| Check | Why |
| --- | --- |
| The number of reservations afterwards | A `201` or `409` shows what the API said. Only counting shows what it did. |
| The whole reservation, compared with the request | A `200` with the wrong time is still a wrong booking |
| `Location`, and following it | A link that leads nowhere is not a link |
| A reused key with one field changed at a time | Changing everything at once would hide an API that compares only some of the fields, and hands one guest another guest's reservation |
| `Idempotency-Replayed` | It separates "you already have this table" from "you now have it" |
| The shape of every body, against the contract | A renamed or missing field breaks the app even if the status is right |

The contract lists the fields of a successful response without marking them as required, so by itself it would
accept an empty object. The suite therefore requires every field that the contract lists there.

## Why the tests stay reliable

- **Each test adds its own table.** Nothing else can hold it, so tests cannot affect one another. They run side
  by side and pass in any order.
- **Dates are counted from today,** because the API refuses the past. A fixed date would one day fail for no
  real reason.
- **There are no waits.** The simultaneous tests release their requests together instead of sleeping.
- **Simultaneous tests try 20 times.** With the API's lock removed, one attempt noticed only about one time in
  four, because the unsafe moment is so short.

## How the waitlist fits in

The waitlist will add fields to responses. The suite absorbs that without a rewrite:

| What changes | What happens here |
| --- | --- |
| A new field in a response | Nothing. Unknown fields are allowed, and `ContractValidatorTest` proves it. |
| New waitlist endpoints | A new folder beside `tests/reservations`, using the same specifications and helpers |
| A freed table goes to the waitlist first | C8 and R6 fail, and should: cancelling would no longer free the table for anyone. That is a change to a promise, so someone should decide it on purpose. |

## The improvement: proving that the tests can fail

A test that can never fail looks exactly like one that passes, and gives the owner false confidence. So on every
push the pipeline makes two temporary copies of the API and breaks each one:

| The copy | Must be caught by | Must still pass |
| --- | --- | --- |
| Forgets retries | R1, the retry-safety test | C1 |
| Allows double bookings | C1, the conflict test | R1 |

If a later edit weakens either test, the pipeline goes red even though the API is healthy. Requiring the other test
to pass shows that the right test failed for the right reason. The API's repository is never touched.

The cost is upkeep: if the API's code moves, a fault may no longer apply. The job then fails with that reason,
and the small patch in `guard-proof/faults` needs refreshing.
