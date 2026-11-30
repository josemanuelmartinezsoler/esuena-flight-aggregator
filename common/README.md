# common: why it is (almost) empty

This module exists so there is **a single place** for neutral technical utilities, in case they
ever really are needed in several services (for example a logging helper or a request-correlation
helper). Today there is nothing genuine to share, so it is empty on purpose.

## What does NOT go here

**No domain.** No `Itinerary`, no `FlightSegment`, no `ProviderName`, no `Money`.

Imagine two teams sharing the same box of LEGO pieces: if one changes a piece, the other's build
breaks without them knowing. If each service has its own box, each changes its own whenever it wants.

- `ingestion-service` and `search-service` look at the same concept ("itinerary") from different
  angles: one deduplicates and stores it, the other filters and paginates it. Each models only what
  it needs (DDD bounded contexts).
- A shared domain couples deployments: changing a field forces recompiling and deploying every
  service at once, which is exactly what microservices try to avoid.
- The real contract between services is the **format of the data** (JSON over REST and the
  `IngestionCompleted` report stored in the `ingestion_run` table), not a Java class. That contract
  is documented and tested on each side.

## Rule for adding something

Only code that meets all three conditions goes in:
1. It is purely technical (it says nothing about flights, prices or providers).
2. At least two services need it.
3. Changing it would not force deploying the services at the same time.
