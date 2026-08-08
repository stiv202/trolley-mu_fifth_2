# Price Data Format — Specification for Data Partners

This document describes the file format we can receive prices in, for
either a one-off export or a recurring feed (e.g. emailed weekly).

## File type

A CSV (comma-separated values) file, UTF-8 encoded, one row per
product-at-outlet price point.

## Required columns

| Column | Description | Example |
|---|---|---|
| `outletName` | Name of the specific store/branch | `Winner's Curepipe` |
| `productName` | Product name | `Fresh Milk` |
| `unit` | Package size/unit | `1L` |
| `price` | Current price, numeric, no currency symbol | `78.50` |

These four are the only columns that must be filled in on every row.

## Optional columns

Used only to fill in details the first time we see a given outlet or
product — safe to leave blank on rows for outlets/products already known
to us:

| Column | Description | Example |
|---|---|---|
| `chain` | Retail chain/banner the outlet belongs to | `Winner's` |
| `location` | Town/area | `Curepipe` |
| `region` | Broad region (North/South/East/West/Central/Port Louis) | `Central` |
| `brand` | Product brand, if any | `Nestlé` |
| `category` | Product category | `Dairy & Eggs` |
| `priceControlled` | `true` if this is a government price-controlled item | `false` |
| `onPromotion` | `true` if `price` is a promotional/discounted price | `true` |
| `regularPrice` | The non-promotional price, only relevant if `onPromotion` is `true` | `82.00` |

## Example file

```csv
outletName,chain,location,region,productName,brand,category,unit,priceControlled,price,onPromotion,regularPrice
Winner's Curepipe,Winner's,Curepipe,Central,Fresh Milk,Nestlé,Dairy & Eggs,1L,false,78.50,false,
Intermart Bagatelle,Intermart,Bagatelle,Central,Fresh Milk,Nestlé,Dairy & Eggs,1L,false,74.00,true,82.00
GSR Port Louis,GSR,Port Louis,North,Basmati Rice,,Grocery,5kg,false,285.00,false,
```

## How delivery works

Whatever's easiest on your side works for us:

- **Email attachment** (simplest to set up) — send the CSV as an attachment
  to a fixed address on whatever schedule suits you (weekly, on every price
  update, etc.). We check for it automatically; no one needs to
  acknowledge or reply.
- **API / webhook** — if you already have or would consider building an
  endpoint we could poll or that could push to us, we're happy to work
  with whatever shape is easiest for you (JSON, XML, CSV over HTTP, etc.)
  — this document describes the CSV shape as a baseline, not a hard
  requirement.
- **Shared file location** (Google Sheet, S3/SFTP drop, etc.) — also fine,
  just let us know where and how often it updates.

## Notes

- `outletName` should be a name we can match consistently across files
  (a store that changes its name mid-stream should keep the same
  `outletName`, or we'll treat it as a new outlet).
- New outlets and new products are both fine to include with no prior
  notice — they'll be added automatically the first time they appear, as
  long as the optional columns above are filled in for that first
  appearance.
- We're happy to adjust this format if a different shape is significantly
  easier to produce on your end — the goal is the lowest-effort option for
  whoever's generating the file.

Questions or to discuss delivery: [your contact email]
