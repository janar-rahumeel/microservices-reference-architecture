# Accessibility

Every template change includes accessibility attributes; don't wait to be asked. Examples are illustrative, not taken from the code base.

## Required

- **Native elements first:** use the HTML element that carries the meaning (`<header>`, `<nav>`, `<main>`, `<button>`, `<section>` with a heading) and add ARIA roles only when no native element fits
- **Landmarks:** the app toolbar sits in a `<header>`, navigation is a `<nav>` with `aria-label`, routed content sits in `<main>`
- **Icon-only buttons** have an `aria-label` (a `matTooltip` is not an accessible name). Name the target where there is one: `[attr.aria-label]="'Delete ' + order.number"`
- **Inputs without a visible `<mat-label>`** have an `aria-label`; a placeholder is not a label. Search inputs use `type="search"`
- **Buttons** declare `type="button"` unless they really submit a form
- **Dynamic messages** are announced: errors use `role="alert"`, status texts (empty list, loading) use `role="status"`
- **Names for regions and widgets:** tables (`aria-label`), paginators (`aria-label`), sections (`aria-labelledby` to their heading, or `[attr.aria-label]` when the component appears more than once)
- **Autofill:** personal and address fields have `autocomplete` (e.g. `given-name`, `family-name`, `organization`, `country`, `address-level1`, `address-level2`, `address-line1`, `address-line2`, `postal-code`)

## Provided by Angular Material (don't duplicate)

- Dialog title labels the dialog (`mat-dialog-title`)
- `mat-error` inside `mat-form-field` is linked to the input via `aria-describedby`
- `mat-icon` is `aria-hidden` by default
- `mat-label` labels the form control
