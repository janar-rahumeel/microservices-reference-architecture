# Naming

Applies to Java and TypeScript. Examples are illustrative, not taken from the code base.

## Variables, fields and parameters

- Name a variable after its type, in camel case: `OrderService orderService`, `paymentResult: PaymentResult`
- Add a prefix when it says more about the role, keeping the type name at the end: `cancelledOrder: Order`, `billingAddress: Address`, `upperCaseCountryCode: string`
- A shortened name is fine when its meaning is clear in context: `details: OrderLineDetails`, `dialogConfig: MatDialogConfig`
- Write abbreviated type suffixes out in full: `MatDialogRef` → `matDialogReference`, `ElementRef` → `elementReference`
- Don't use a name that points to another type or concept: `orderListItem: OrderListItem` (not `orderSearchItem`), `newOrder: NewOrder` (not `order`, which is a different type), `apiError: ApiError` (not `error` next to an `HttpErrorResponse`)

## Acronyms

- Treat an acronym as a word in camel case: `HttpClient httpClient`, `UrlBuilder urlBuilder`, `apiError: ApiError`
- Keep established spellings of product and protocol names when the type already uses them: `OAuth2Client oAuth2Client`, `OpenIdConnectToken openIdConnectToken`

## Exceptions

- **Wrappers and containers** (`Signal`, `WritableSignal`, `Observable`, `Promise`, `Optional`, `ResourceRef`, `FieldTree`, `ComponentRef`) are named after what they hold: `order: Signal<Order>`, `orderLines: ResourceRef<OrderLine[]>`, `orderForm: FieldTree<OrderFormModel>`
- **Collections** use the plural of the element type: `orderLines: OrderLine[]`, `List<Invoice> invoices`
- **Primitives, enums and generic type parameters** are named after their meaning: `pageIndex: number`, `status: OrderStatus`, `entity: E`, `id: I`
- **Function types** (`HttpInterceptorFn`, `CanActivateFn`, `ValidatorFn`) are named after what they do: `authInterceptor`, `adminGuard`
- **Java catch parameters** stay `e`
