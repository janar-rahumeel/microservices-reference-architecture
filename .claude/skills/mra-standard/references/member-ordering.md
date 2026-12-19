# Member Ordering and Visibility

Applies to Java and TypeScript. Examples are illustrative, not taken from the code base.

## Visibility

- Use the least visibility the member needs; `private` by default, widen only when something requires it

### Java

- Java access levels, from most to least restrictive: `private`, package-private (no modifier), `protected`, `public`; pick the most restrictive one that works
- Package-private when only classes in the same package use it (e.g. an adapter and its mapper in one package)
- `protected` when a subclass in another package uses it, or a framework needs it (e.g. JPA no-arg constructors)
- `public` only for API used outside the package: contracts, controllers, beans injected across packages
- JUnit 5 test classes and methods stay package-private

### TypeScript

- Every class member has an explicit access modifier: `public`, `protected` or `private`
- `private` also for members only the component's own template or host bindings read (Angular 22.2+ templates can access `private` members)
- `protected` when a subclass, or a subclass's template, uses it, and for overrides of inherited `protected` members
- `public` only for inputs, outputs, interface members, lifecycle hooks and members called from outside the class

## Order

1. Static members before instance members (static fields above instance fields, static methods above instance methods)
2. Within each group, by visibility: `public`, then `protected`, then package-private (Java), then `private`
3. Fields, then constructors, then methods

Exceptions:

- **Helper methods** go directly below the last method that calls them, not in a block at the end. This applies to private helpers and to abstract hooks a base class calls (the hook goes below the base method that calls it)
- **Initialization dependencies:** a field whose initializer eagerly reads another field must come after it. Prefer a lazy form (TypeScript: `computed(() => this.other())`) so the visibility order can hold; keep the dependency order only when no lazy form exists (e.g. `subject.asObservable()`)

```java
public class OrderService {
    private static final int MAX_ORDER_LINES = 100;

    private final OrderRepository orderRepository;

    public OrderService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    public Order place(NewOrder newOrder) {
        validate(newOrder);
        return orderRepository.save(Order.from(newOrder));
    }

    private void validate(NewOrder newOrder) { ... } // helper right below its caller

    public Page<Order> search(OrderFilter orderFilter) { ... }
}
```

```ts
@Component({ ... })
export class OrderFormComponent extends AbstractOrderForm {
    private static readonly EMPTY_ORDER: OrderFormModel = { ... };

    public readonly orderId: InputSignal<string | undefined> = input<string | undefined>();

    protected readonly orderForm: FieldTree<OrderFormModel> = form(...); // overrides a protected base member

    private readonly total: Signal<number> = computed(...); // read only by this component's template

    public constructor() {
        super(OrderFormComponent.EMPTY_ORDER);
    }

    public isChanged(): boolean {
        return this.isNew() ? this.hasAnyValue() : this.orderForm().dirty();
    }

    private hasAnyValue(): boolean { ... } // helper right below its caller

    private onSubmitClicked(): void { ... } // template event handler
}
```
