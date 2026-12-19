# Architecture (Java)

Java services follow hexagonal architecture (ports and adapters) with DDD building blocks. Class names in examples are illustrative, not taken from the code base.

## Package layout

Per context: `ee.geckosolutions.mra.<module>.context.<context>`; a module with a single context puts the layers directly under the module package

- `domain`: the model, free of frameworks
  - `domain.model`: aggregates, entities, value objects, enums (e.g. `Order`, `OrderLine`, `OrderStatus`)
  - `domain.event`: domain events (e.g. `OrderPlacedEvent`)
  - `domain.exception`: invariant violations, extending `AbstractDomainException`
- `application`: use cases
  - application services (e.g. `OrderService`)
  - `application.port`: outbound port interfaces (e.g. `OrderRepository`, `OrderEventPublisher`, `PaymentProvider`)
  - `application.command` (parameter objects for use cases, see below), `application.event` (event handlers), `application.exception` (extending `AbstractApplicationException`)
- `adapter.in`: driving adapters that call the application (e.g. web controllers and their mappers, messaging listeners)
- `adapter.out`: driven adapters that implement ports (e.g. persistence, messaging, API clients)
- `config`: Spring wiring per module

## Dependency rule

- Dependencies point inward: `adapter` → `application` → `domain`
- `domain` imports no Spring, JPA or other framework types, and nothing from `application` or `adapter`
- `application` depends on `domain` and its own `port` interfaces, never on adapter classes; adapters implement the ports (dependency inversion)
- There are no inbound port interfaces: driving adapters call application services directly (a deliberate simplification; add an inbound port only when one use case has several implementations)
- Commands are optional with a single inbound channel: by default the controller or listener calls the application service directly with domain types or plain parameters (e.g. `orderService.cancel(orderId, reason)`)
- Use a command anyway when it keeps the call clean (Clean Code: avoid long parameter lists, about three arguments at most): group related input into a command instead of passing many arguments (e.g. `ChangeShippingAddressCommand` instead of seven address fields)
- Introduce a command when a second channel calls the same use case (e.g. a REST controller and a message listener both place orders): each adapter maps its own DTO to the command, so the application service has one input shape
- Adapters translate at the edge: web DTOs and persistence entities stay in their adapter and are mapped to and from the domain model
- Constants shared by an adapter and the application (e.g. protocol codes) live in `application`, never in `adapter.in` or `adapter.out`
- Shared building blocks live in `common`: the shared kernel in `common.domain` (`AggregateRoot`, identifiers, validation), service contracts and DTOs in `common.contract`, cross-cutting infrastructure in `common.platform`

## Exception: proxy services and contexts

- When a service or context only passes calls through (forwards requests, maps DTOs, adds cross-cutting concerns such as security or logging) and has no business rules of its own, strict hexagonal layering isn't reasonable: skip `domain`, `application` and ports
- A driving adapter may call the driven adapter directly (e.g. a gateway controller calling an internal API client, or a message listener with no application layer)
- Keep the `adapter.in` / `adapter.out` split and the DTOs per adapter, so layers can be added later without moving code
- Add `application` (and ports) once the service owns logic or state beyond forwarding (e.g. it stores session state); add `domain` only when there are business rules or invariants to protect
- A proxy-like service with an application layer may still call its outbound client and use the client's DTOs directly from `application` instead of going through a port (accepted for the `token` module)

## DDD

- Aggregates extend `AggregateRoot`, guard their invariants and are changed only through their own methods
- Aggregates raise domain events with `registerEvent`; the application drains them (`drainDomainEvents`) and publishes through an outbound port
- Persistence goes through repository ports in `application.port`, implemented in `adapter.out.persistence`
- Use the domain's language in names across all layers of a context

## Tradeoff: feature contexts, not strict bounded contexts

- The `context` packages are feature contexts: slices cut by feature, not bounded contexts in the strict DDD sense
- A context may span several services and share one model through `common.contract` instead of each service owning its own model and language
- Accepted to keep a reference architecture small and consistent; the cost is tighter coupling between services that share a context
- When a context needs its own language or model in one service, propose splitting it into a real bounded context (own model, translation at the boundary) and confirm with the user first
