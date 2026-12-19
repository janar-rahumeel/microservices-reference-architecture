# Class Design

Applies to Java and TypeScript. Examples are illustrative, not taken from the code base.

## SOLID

Design classes by the SOLID principles:

- **Single responsibility:** one reason to change per class; keep layers apart (Java: web adapter, application service, port, persistence adapter; UI: repository calls HTTP, service holds feature logic, component holds view state)
- **Open/closed:** add behaviour by adding a class (new subclass within the one-level limit, new strategy or adapter) instead of editing a shared class with type switches
- **Liskov substitution:** a subclass must work anywhere its base is used and keep the base contract (e.g. every `PaymentMethod` subclass works wherever a `PaymentMethod` is expected)
- **Interface segregation:** small, role-specific interfaces instead of one wide one (e.g. separate `OrderReader` and `OrderWriter` instead of one `OrderStore` with every operation)
- **Dependency inversion:** depend on abstractions, not implementations (Java: an application service uses an `OrderRepository` port that a persistence adapter implements; Angular: inject through an interface or `InjectionToken` instead of a concrete class)

## Inheritance

- One level of inheritance is acceptable: a concrete class extends one project base class (e.g. `CardPayment extends AbstractPayment`, `OrderListComponent extends AbstractListDirective`)
- Count only the project's own classes: a project base class may extend a framework or JDK class (e.g. `AbstractDomainException extends RuntimeException`) and the hierarchy is still one level
- Deeper hierarchies (a project base class that itself extends another project class) must be confirmed manually by the user before they are introduced; propose the design and ask first
- Implementing interfaces doesn't count as inheritance

## Composition

- Prefer composition over inheritance, especially as the code base grows: inject a collaborator (Spring bean, Angular service), call a utility, or apply a directive instead of adding a base class
- Use a base class only for shared state and lifecycle that every subclass needs (e.g. entity identity and persistence state, loading and saving in edit forms)
- Stateless shared logic goes into a utility or a service (e.g. a mapper, a form submission utility used by two unrelated base classes)
- Keep the contract between collaborators small and explicit with an interface

## DRY

- Extract logic repeated in more than one place into a reusable parent (within the one-level limit), service or utility
- Before writing new code, look for an existing base class, service or utility that already covers it
- Don't extract one-off code just to make it reusable; extract when there is a second real use
