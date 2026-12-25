# Save a fifth card

Add card keeps all four existing cards and their widget assignment.

## Sub-features

- `add` saves a name and number.
- `retain` preserves the original entries.

## How to get to it (user POV)

Choose **Add card** on the main screen. Fill the name and number, then choose **Save**.

## Driving it with AndroidJUnitRunner

Preconditions: The method fills the four legacy slots with fixed values.

- **Save a card.** Run `drive AddCardRegressionTest#aFifthCardCanBeAddedWhenEveryPresetSlotIsFilled`. The driver enters `Regression Bowling` and `5550001234`. Require the method to confirm five stored IDs, `CODE_128` and the original widget mapping.

## Gotchas

The test restores preferences afterwards. Its readback covers storage, not scanning at a checkout.
