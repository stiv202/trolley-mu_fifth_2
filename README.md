# Trolley MU

A grocery price-comparison app for Mauritius, built with Spring Boot 3 / Java 17.

It's built independently and is **not** a copy of trolley.co.uk (that's someone
else's commercial product/branding) — it's the same *concept* — compare grocery
prices across supermarkets and see which store is cheapest for your basket —
applied to Mauritius, in the same spirit as the government's Mopri app but with
an all-outlets-at-once comparison instead of two-at-a-time.

## What it does today

Everything shipped in the database on day one is **real, verifiable data —
no estimates, no placeholders**:

- **46 real supermarket outlets**, transcribed directly from Mopri's own
  "Basket of Goods" page (`mopri.govmu.org/basket-of-goods`), across chains
  including Winner's, Intermart, Dream Price, King Savers, London Way,
  Carrefour, Sik Yuen, Simla, Tangs Way and more.
- **~24 government-controlled products** (bread, rice, flour, onions,
  potatoes, in their various package sizes) with the **real legal maximum
  prices**, transcribed from `mopri.govmu.org/controlled-products`. These
  are fixed by law under the Consumer Protection (Price and Supplies
  Control) Act, so they're genuinely uniform at every outlet nationwide —
  no simplification involved.
- **Compare one product** across every outlet that stocks it, cheapest first.
- **Build a basket** and compare the *total* cost across every outlet,
  ranked cheapest-and-fully-available first.
- **CSV import** (`POST /api/admin/prices/import`) that can both update
  existing prices and **create new products/outlets on the fly** — this is
  the on-ramp for real data from a Mopri or PikSou partnership (see below),
  without another line of code.

**What's deliberately NOT here**: dairy, meat, beverages, household items —
anything outside the ~24 controlled products — until there's a real source
for it. An earlier version of this app filled that gap with estimated
prices; that's gone. A price-comparison app with made-up numbers is worse
than useless, so the catalog is small and 100% real rather than large and
partly invented.

### Where the rest of the data comes from

Mopri's fuller ~450-product, per-outlet dataset lives inside their app only
(no public API). `brochure.mu` disallows automated access in its
`robots.txt`. `piksou.com`'s own Terms of Service explicitly prohibit
scraping their data or using it to build a competing platform without
written consent — so neither is a legitimate source to scrape, regardless
of technical feasibility.

The real path forward is a data-sharing conversation:
- **Mopri / Consumer Affairs Unit**: `consumerpu@govmu.org` or
  `mcom@govmu.org`, hotline 185, or the contact form at
  `mopri.govmu.org/contact-us` — ask whether the Ministry offers (or would
  consider offering) an API or data export beyond the public
  controlled-products page.
- **PikSou**: `contact@piksou.com` — their own terms explicitly invite
  partnership discussions, so this is a live door, not a cold scrape.

Whatever comes out of either conversation lands via the CSV importer below
— no code changes needed.

## Project structure

```
src/main/java/mu/trolley/
├── TrolleyMuApplication.java     entry point
├── model/                        JPA entities: Supermarket, Product, Price, Basket, BasketItem
├── repository/                   Spring Data JPA repositories
├── service/                      BasketService, ComparisonService, Mapper
├── controller/                   REST controllers
├── dto/                          API request/response DTOs
├── config/                       CORS, OpenAPI, DataSeeder (startup seed data)
└── exception/                    Global error handling

src/main/resources/
├── application.yml               dev (H2) + prod (Postgres) profiles
└── static/index.html             single-page frontend (vanilla JS, no build step)
```

## Product images

Every product gets a picture — but not by scraping brochure.mu/piksou.com,
since those are copyrighted retailer photography, not factual data like
prices. Two legitimate sources instead:

- **Branded products** (Nestlé, Danone, Coca-Cola, Kellogg's, Maggi, etc.) —
  `ProductImageEnrichmentService` looks each one up on
  [Open Food Facts](https://world.openfoodfacts.org), a crowdsourced open
  database whose product photos are published under **Creative Commons
  Attribution-ShareAlike specifically for reuse in apps like this** (commercial
  use included, with attribution — see their [terms](https://world.openfoodfacts.org/terms-of-use)).
  Runs once at startup, caches the URL on the `Product` row, so it's one
  lookup per product ever, not per request.
- **Generic/local items** (loose onions, potatoes, baguette, whole chicken —
  anything with no single canonical branded photo anyway) — one of 7
  original, hand-authored SVG icons in `static/icons/`, matched by category.

Because the Open Food Facts images are CC-BY-SA, the UI credits them in the
footer — **don't remove that attribution** if you deploy this; it's a
condition of the license, not decoration. If you outgrow the live search API
(hundreds+ of branded products), switch to their bulk data export — see
their docs linked in `ProductImageEnrichmentService`'s class comment.

## Keeping prices current in production (no code changes needed)

Two automatic pipelines replace the "regenerate DataSeeder.java by hand" pattern:

### 1. Controlled staples — updates itself automatically

`ControlledPriceSyncService` scrapes the public, unauthenticated
`mopri.govmu.org/controlled-products` page (bread, rice, flour, onions,
potatoes) and upserts the results — no login or API key needed because it's
a public government disclosure page, not the app's internal API. Since
these are legally-fixed prices, one scrape updates every outlet at once.

- Runs automatically via `@Scheduled` on the **21st of each month at 03:00**
  (Mopri collects prices "10th to 20th of each month", so this refreshes
  the day after).
- Can also be triggered on demand:
  ```bash
  curl -X POST https://your-domain/api/admin/sync/controlled-prices \
       -H "X-Admin-Key: $ADMIN_API_KEY"
  ```
- If Mopri redesigns their page, parsing will find 0 matches — check your
  logs for `Controlled price sync finished: SyncResult[...]` and alert on
  `unmatchedScrapedItems` spiking or `created=0, updated=0`.

### 2. Everything else — CSV upload that can grow the catalog itself

There's no public structured feed for dairy/meat/beverages/household prices
(Mopri's is app-only; brochure.mu blocks scraping via `robots.txt`;
piksou.com's Terms of Service explicitly prohibit it), so this data has to
come from a real conversation — a Mopri data-sharing agreement, a PikSou
partnership, a retailer feed, or manual price checks. Whatever the source,
it lands here, and it shouldn't need a developer or another code change.

```bash
curl -X POST https://your-domain/api/admin/prices/import \
     -H "X-Admin-Key: $ADMIN_API_KEY" \
     -F "file=@prices.csv"
```

CSV format (see `price-import-template.csv` in the repo root):

```
outletName,chain,location,region,productName,brand,category,unit,priceControlled,price,onPromotion,regularPrice
Winner's Curepipe,,,,Fresh Milk,Nestle,Dairy & Eggs,1L,false,78.50,false,
Intermart Bagatelle,,,,Fresh Milk,Nestle,Dairy & Eggs,1L,false,74.00,true,82.00
My Family Grocer,My Family Grocer,Rose Hill,Central,Chicken Breast,Local Poultry,Meat & Fish,1kg,false,205.00,false,
```

Only `outletName`, `productName`, `unit` and `price` are required on every
row. The rest matter only the *first* time a given outlet or product shows
up:

- If `outletName` matches an existing `Supermarket` (see `GET
  /api/supermarkets`), `chain`/`location`/`region` are ignored — the
  existing row is used. If it doesn't match, a **new outlet is created**
  from those columns (falling back to the outlet name / `"Unknown"` if left
  blank) — e.g. PikSou tracks chains like "Way" or "My Family Grocer" that
  aren't on Mopri's 46-outlet list, and this is how they'd get added.
- Same idea for `productName` + `unit` against `Product` — if it's new,
  `brand`/`category`/`priceControlled` create it (`category` falls back to
  `"Grocery"`), and its image is resolved immediately via
  `ProductImageResolver` (a real Open Food Facts photo if it matches a
  branded product, an icon otherwise) — same treatment as the startup seed.
- The response (`ImportResult`) reports `productsCreated`,
  `supermarketsCreated`, `pricesCreated`, `pricesUpdated`, and any row
  errors — nothing fails silently.

### 3. The manual-upload step, automated away — the inbox watcher

If a data partner's easiest option is "we'll just email you a CSV
periodically" (often true — it needs zero engineering on their end),
`EmailImportWatcherService` removes the human from the loop entirely: it
polls an inbox on a schedule, finds `.csv` attachments from senders you've
explicitly trusted, and feeds them through the exact same import logic as
the HTTP endpoint above — no one has to open the email or click upload.

**Setup:**

```bash
export EMAIL_IMPORT_ENABLED=true
export EMAIL_IMAP_HOST=imap.gmail.com        # or your provider's IMAP host
export EMAIL_IMAP_PORT=993
export EMAIL_IMAP_USERNAME=prices@yourdomain.com
export EMAIL_IMAP_PASSWORD=your-app-password  # use an app password, not your real password
export EMAIL_IMPORT_ALLOWED_SENDERS=contact@piksou.com,consumerpu@govmu.org
```

**Security — read this before enabling it:** CSV import can create new
products, outlets and prices, so `EMAIL_IMPORT_ALLOWED_SENDERS` is not
optional decoration — with it empty, the watcher refuses to process
anything even if enabled, logging a warning instead. Only emails from
addresses on that exact list are processed; everything else is marked read
and skipped, logged as `Skipping email from untrusted sender: ...`. Add a
sender only once you've actually confirmed data is coming from them.

**How it behaves:**
- Runs on `trolley.email-import.poll-cron` (default: every 30 minutes).
- Only looks at *unread* messages, and marks every message it looks at as
  read afterward — processed, skipped-as-untrusted, or no-CSV-found — so
  nothing is ever reprocessed.
- Handles multiple attachments per email, and nested multipart messages.
- Every attempt (successful or not) is logged via `GET /api/admin/imports`,
  so "did this week's PikSou email actually load?" always has a real
  answer — check `source` (`email:contact@piksou.com` vs `http-upload`),
  `success`, and the row counts.
- Manual on-demand check, useful right after a partner says "just sent
  it": `POST /api/admin/sync/email-import` (also requires `X-Admin-Key`).

### Securing the admin endpoints

Both endpoints live under `/api/admin/**` and are gated by `AdminApiKeyFilter`,
which checks an `X-Admin-Key` header against the `ADMIN_API_KEY` environment
variable. **With no key set, admin endpoints are refused (503), not left
open** — set `ADMIN_API_KEY` before deploying:

```bash
export ADMIN_API_KEY=$(openssl rand -hex 32)

me-- $env:ADMIN_API_KEY = -join ((48..57) + (65..90) + (97..122) | Get-Random -Count 32 | % {[char]$_})
echo $env:ADMIN_API_KEY
```

This is a minimal shared-secret guard suitable for a small internal ops
tool. For anything more exposed, swap it for real authentication (Spring
Security + OAuth2/JWT or SSO) with proper roles instead of one shared key.

## Running locally

Requires **Java 17+** and **Maven 3.9+**.

```bash
mvn spring-boot:run
```

The app starts on **http://localhost:8080** with an in-memory H2 database,
auto-seeded with supermarkets/products/prices on first run. Open that URL in
a browser for the UI, or hit the API directly.

H2 console (dev only): http://localhost:8080/h2-console
(JDBC URL: `jdbc:h2:mem:trolleymu`, user `sa`, no password)

Swagger / OpenAPI docs: http://localhost:8080/swagger-ui.html

## Running with Postgres (production)

```bash
export DB_URL=jdbc:postgresql://localhost:5432/trolleymu
export DB_USERNAME=trolleymu
export DB_PASSWORD=yourpassword
mvn spring-boot:run -Dspring-boot.run.profiles=prod
```

Run your own schema migration (Flyway/Liquibase recommended) before switching
`ddl-auto` to `validate` in production — it's already set that way in the
`prod` profile in `application.yml`.

## Building a jar

```bash
mvn clean package
java -jar target/trolley-mu.jar
```

## Key API endpoints

| Method | Path | Description |
|---|---|---|
| GET | `/api/supermarkets` | List all outlets (filter by `?chain=` or `?region=`) |
| GET | `/api/supermarkets/chains` | Distinct chain names |
| GET | `/api/products?search=&category=&page=&size=` | Browse/search products |
| GET | `/api/products/categories` | Distinct categories actually in the catalog (drives UI filter chips) |
| GET | `/api/products/{id}/compare` | Compare one product's price across all outlets |
| GET | `/api/deals` | Everything currently on promotion |
| POST | `/api/baskets` | Create a basket |
| POST | `/api/baskets/{id}/items` | Add a product to a basket |
| DELETE | `/api/baskets/{id}/items/{itemId}` | Remove an item |
| GET | `/api/baskets/{id}/compare` | **Total basket cost at every supermarket, cheapest first** |
| POST | `/api/admin/prices/import` | CSV bulk price update (requires `X-Admin-Key`) |
| POST | `/api/admin/sync/controlled-prices` | Manually trigger the controlled-price sync (requires `X-Admin-Key`) |
| POST | `/api/admin/sync/email-import` | Manually trigger an inbox check (requires `X-Admin-Key`) |
| GET | `/api/admin/imports` | Import history — every upload/email attempt, success or fail (requires `X-Admin-Key`) |

## Extending it

- Add an admin API (or a CSV import) to keep prices current instead of
  relying on the seeded demo data.
- Add authentication if you want baskets tied to real user accounts
  (currently baskets are anonymous UUIDs, similar to a guest cart).
- Add a `region`/geolocation-based "nearest outlets" endpoint using the
  `latitude`/`longitude` fields already on `Supermarket`.
- Add scheduled price-scraping jobs per supermarket if they publish
  machine-readable catalogs, storing each scrape as a new `Price` row —
  the schema already supports full price history per outlet.
