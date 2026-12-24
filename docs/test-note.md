# Test note

The suite has 156 tests. All of them pass against the API's commit `65ba6b1`.

## What is covered

- **All 13 operations in the contract**, each with every status it documents.
- **Retry safety and table conflicts,** on every route that can write a reservation, including requests that arrive
  at the same moment.
- **Every response body,** checked against the contract, and every success compared with what was sent.
- **The checks themselves.** The contract check is shown to reject broken bodies, and the two guarantee tests are
  shown to fail against broken copies of the API.

## What is not covered

- **A lost reply on the network.** The retry tests send the request again. They do not cut the connection.
- **Keys expiring after 24 hours.** This would need a day's wait or different API settings.
- **Restarts and several copies of the API.** It keeps everything in memory, so a restart loses every booking and
  retry key. The guarantees tested here hold for one running copy only.
- **Load.** At most five requests are sent at once for one table, which checks safety, not capacity.
- **Rare timing faults.** The simultaneous tests make 20 attempts each and caught the API every time its lock was
  removed. They could still miss a race that is much harder to hit.
- **A mix of routes at the same moment,** such as an older `PUT` against a new reservation. Each route is raced only
  against itself.
- **Security.** The API has no login. Anyone who can reach the history route can read guests' names and phone
  numbers, so that needs attention before it is public.
- **Removing a table that has reservations.** The contract does not say what should happen.

## Where the API is looser than its contract

These were found by trying the API or reading its code. They are not tested, because a test would have to call
one side wrong, and that is the owner's decision.

| Route | The contract says | The API does |
| --- | --- | --- |
| Older `POST` and `PUT` | `partySize` is a whole number | Accepts `2.7` and books for 2 |
| Every route with a name or label | At least 1 character | Also refuses a name made only of spaces |
| Any route sent the wrong content type or method | Nothing | Answers `415` or `405` |
| Older `POST` and `PUT` | Nothing about past dates or table size | Accepts a past date, and a party larger than the table |

The last one deserves a decision: a party of 50 can be booked onto a table for 4 through the older routes.
