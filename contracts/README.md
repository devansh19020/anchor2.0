# Event contracts

repo-service and indexing-worker each have their own copy of the Kafka event classes; nothing is shared at build time. These JSON samples are the agreed wire format. Contract tests on both sides check against them:

| File | Topic | Producer → consumer |
|---|---|---|
| `repository-event.json` | `repository.events` | repo-service (outbox) → indexing-worker |
| `indexing-status-event.json` | `repository.indexing-status` | indexing-worker → repo-service |

Messages carry no type headers. Each consumer deserializes into its own class through `spring.json.value.default.type`.

To change a contract:
1. Edit the sample.
2. Update the class on both sides.
3. Run both services' tests.
