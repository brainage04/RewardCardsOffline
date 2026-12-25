# Switch cards with widgets

A widget opens its assigned card even when another card is behind Home.

## Sub-features

- `first` opens Widget Tap Alpha.
- `switch` replaces Alpha with Widget Tap Bravo.
- `return` restores Alpha.

## How to get to it (user POV)

Tap the Alpha widget on Home. Press Home after each tap and alternate widgets.

## Driving it with AndroidJUnitRunner

Preconditions: The runner binds two widgets to synthetic cards.

- **Switch cards.** Run `drive WidgetTapShowsTappedCardTest#tappingAWidgetWhileAnotherCardIsStillOpenShowsTheTappedCard`. Require the method success record. Each tap must show only the selected name.

## Gotchas

The test host clicks the real widget views. It does not place widgets through the launcher picker.
