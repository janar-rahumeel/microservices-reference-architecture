# Code Style

Examples are illustrative, not taken from the code base.

## TypeScript

- Annotate types explicitly on class fields, parameters and return types (lambda returns included)
  ```ts
  private readonly title: Signal<string> = computed((): string => (this.isNew() ? 'New order' : 'Edit order'));
  ```
- Local variables and lambda parameters may rely on inference when the type is obvious from the right-hand side or the callback signature; annotate them when it isn't
  ```ts
  const total = orderLines.reduce((sum, orderLine) => sum + orderLine.amount, 0);
  const orderStatus: OrderStatus | undefined = this.parseStatus(value);
  ```
- Use the path aliases from `tsconfig.json` (`@app`, `@core`, `@shared`, `@features`, `@layout`, `@env`) for cross-feature imports; relative imports inside a feature
- Component and directive selectors use the `mra` prefix (`mra-order-form`, `[mraHighlight]`)

## Comments

- No doc comments that restate what the code does; write self-explanatory code instead
- A short "why" comment is allowed for a non-obvious constraint the code can't express (e.g. a lazy lookup that breaks a circular dependency, a workaround for a framework bug)
- Keep short trailing markers that already exist (e.g. `// Default`, `// Do nothing`, `TODO`)
