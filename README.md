# Wealth Evaluator RuneLite Plugin
Accurately measures the wealth of your accounts across inventory, worn equipment, bank, grand exchange offers, collection box, and bond pouch.

Writes relevant data to `~/.runelite/wealth-evaluator/<accountHash>.json` on every game tick where data changes. One file per logged-in account. 

## What it tracks

- **Inventory**
- **Worn Equipment**
- **Bank**
- **GE offers** — Measures unsold offers and unspent gold
- **GE collection box**
- **Bond pouch** — Untradeable bonds assessed at 90% their tradeable value

## Data format

```json
{
  "accountHash": "1234567890",
  "displayName": "PlayerName",
  "isMember": true,
  "updatedAt": 1747123456789,
  "inventory": { "995": 10000, "4151": 1 },
  "equipment": { "6585": 1 },
  "bank": { "995": 5000000 },
  "geCollectionBox": { "995": 250000, "4151": 1 },
  "bondPouch": { "13190": 2 },
  "offers": [
    {
      "slot": 0,
      "itemId": 4151,
      "itemName": "Abyssal whip",
      "quantity": 1,
      "quantityTraded": 0,
      "price": 2500000,
      "spent": 0,
      "isBuy": true,
      "state": "BUYING"
    },
    { "slot": 1, "state": "EMPTY" }
  ]
}
```
