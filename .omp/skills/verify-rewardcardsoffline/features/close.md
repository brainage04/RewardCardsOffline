# Close a widget card

Back dismisses the widget card without reopening the card list.

## Sub-features

- `background` leaves the list behind Home.
- `dismiss` closes the selected card.

## How to get to it (user POV)

Open the app, press Home, tap the Alpha widget and press Back.

## Driving it with AndroidJUnitRunner

Preconditions: Start with the two synthetic widgets the test binds.

- **Dismiss Alpha.** Run `drive WidgetTapShowsTappedCardTest#closingAWidgetCardWhileTheMainScreenWasBehindHomeLeavesTheApp`. Require the list control `add_card`, the Alpha name and then departure from the app as checked by the method.

## Gotchas

The final check observes the app leaving the foreground. It does not identify which launcher appears.
