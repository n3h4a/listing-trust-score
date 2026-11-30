# Listing Trust Score

A Spring Boot service that gives every used-car dealer listing a **trust score from 0 to 100**. It also lists the reasons for the score in plain language, so a moderator, a buyer or the dealer can see what is wrong and fix it.

I built it with CarDekho's used-car marketplace in mind, and trained it on 4,340 real listings scraped from CarDekho.

```
POST /api/v1/listings   →   score 10 / HIGH_RISK
  HIGH    PRICE_TOO_LOW                       Asking ₹3,50,000 is 53% below the fair price of ₹7,52,609.
  HIGH    DUPLICATE_REGISTRATION_OTHER_DEALER This registration number is already listed by another dealer.
  HIGH    RC_NOT_AVAILABLE                    Without the RC, ownership cannot be transferred.
  MEDIUM  DEALER_PENDING_RC_TRANSFERS         Quick Cash Cars has 3 sold cars whose RC is still not transferred.
```

## Why

CarDekho closed its own used-car retail business in 2023 and moved to an asset-light model. The cars on the site now come from dealers and individual sellers, and Rupyy finances them ([Entrackr](https://entrackr.com/fintrackr/cardekho-groups-revenue-slips-due-to-closure-of-used-car-biz-insurancedekho-shines-7756977), [Entrackr FY25](https://entrackr.com/news/cardekho-group-posts-rs-2795-cr-revenue-in-fy25-losses-narrow-marginally-10957603)). The trade-off of an asset-light model is that **you have to trust supply you don't own** ([Inc42](https://inc42.com/features/spinnys-pre-ipo-financial-turnaround-india-used-car-market-churn-profits)).

Public complaints show where that trust breaks:
- RC transfers left pending for months after a sale, so sellers keep getting traffic challans ([consumercomplaints.in](https://www.consumercomplaints.in/bycompany/cardekho-a404098.html)).
- Booked cars that are never delivered ([consumer court order](https://www.livelaw.in/pdf_upload/case-324-rajesh-sharma-vs-cardekho-522786.pdf)).

CarDekho's Trustmark programme already addresses this for certified dealers. This service brings a similar, automatic check to **every** listing at the moment it is posted.

## What it checks

| Check | What it catches | Severity |
|---|---|---|
| **Price** | Asking price outside the normal range for the same model, age, km, fuel, gearbox and owner count. Too cheap is a common bait in token-money scams; too expensive wastes buyers' time. | HIGH / MEDIUM |
| **Odometer** | Too few km for the car's age (possible rollback), or taxi-level usage. | HIGH / MEDIUM / LOW |
| **Duplicates** | Same registration number listed by another dealer (a "phantom" listing); the same dealer reposting; the same car (model, year, fuel, gearbox, odometer within 1%) listed without a registration number. | HIGH / MEDIUM |
| **Documents** | RC not available, malformed registration number, expired insurance, no service history. | HIGH … INFO |
| **Dealer history** | Pending RC transfers, open complaints, a high share of past high-risk listings. | MEDIUM / LOW |

Each finding subtracts a penalty (HIGH 35, MEDIUM 15, LOW 5). The score then decides the band:
- **TRUSTED** (≥ 80 and no HIGH finding): publish normally.
- **REVIEW** (≥ 50): publish, and queue the listing for a moderator.
- **HIGH_RISK** (< 50): hold it back until a moderator clears it.

Every finding carries its evidence (asking vs fair price, km per year, matching listing ids), so a moderator can decide in seconds.

## What it found in 4,340 real CarDekho listings

`GET /api/v1/market/audit` runs the price and odometer checks over the whole dataset:

| | |
|---|---|
| Rows in the dataset | 4,340 |
| Rows identical to an earlier row in every column | **763 (17.6%)** |
| Distinct listings | 3,577 |
| Priced far **below** market | 92 |
| Priced far **above** market | 55 |
| Odometer suspiciously low for the car's age | 31 |
| Taxi-level mileage | 28 |

Share of listings with at least one price or odometer flag, by seller type:

| Seller type | Listings | Flagged |
|---|---|---|
| Trustmark Dealer | 33 | **0%** |
| Dealer | 712 | 3.2% |
| Individual | 2,832 | 6.1% |

Listings from Trustmark-certified dealers had no price or odometer problems at all, while those from individual sellers were flagged about twice as often as those from regular dealers. This suggests certification works, and an automatic score is a cheap way to extend some of that assurance to the listings it doesn't cover.

Caveats:
- The duplicate rows may partly come from how the dataset was scraped, not only from reposting.
- The price model was trained on these same rows, so a flag here means "far from what similar cars on the same site were listed at".

## How the fair price works

The price model is a linear regression on **log(price)**. Its inputs are:
- car age and age²
- log(km driven)
- number of owners
- one-hot columns for fuel, gearbox, seller type and model

Models with fewer than 5 listings fall back to a brand-level column, and the API reports which level was used. Working on log(price) makes the error proportional to the price, so "16% off" means the same for a ₹3 lakh hatchback and a ₹30 lakh SUV.

On a held-out 20% of the data, which the model never saw during training:
- **R² = 0.895** on log price
- **median error = 15.2%**

The price check flags a listing only when it is more than **two standard deviations** of the model's error from the fair price (roughly 0.58× to 1.71×). Where prices are harder to predict, the band is wider. When only a brand-level estimate is available, the severity is lowered one level.

The model is Apache Commons Math OLS in plain Java. It trains in under a second at startup, so there is no Python service to deploy.

## API

| Method | Path | |
|---|---|---|
| `POST` | `/api/v1/dealers` | Create a dealer |
| `GET` | `/api/v1/dealers/{id}` | Dealer with listing and high-risk counts |
| `PUT` | `/api/v1/dealers/{id}/signals` | Update open complaints and pending RC transfers (fed from ops systems) |
| `POST` | `/api/v1/listings` | Publish a listing → listing + trust report |
| `POST` | `/api/v1/listings/check` | Dry run: score without saving, so a dealer can fix problems first |
| `GET` | `/api/v1/listings/{id}` | Listing |
| `GET` | `/api/v1/listings/{id}/trust-report` | Latest trust report |
| `GET` | `/api/v1/listings?band=HIGH_RISK` | Moderation queue, newest first, paginated |
| `POST` | `/api/v1/listings/{id}/remove` | Take a sold listing off the market, so it stops counting as a duplicate |
| `GET` | `/api/v1/market/price-estimate?make=&model=&year=&kmDriven=` | Fair price and normal range |
| `GET` | `/api/v1/market/audit` | Dataset audit above |

Errors are returned as RFC 9457 problem details.

Example:

```bash
curl -X POST localhost:8080/api/v1/listings -H 'Content-Type: application/json' -d '{
  "dealerId": 1, "make": "Hyundai", "model": "Creta 1.6 SX", "year": 2019, "kmDriven": 58000,
  "fuel": "Diesel", "transmission": "Manual", "owners": "FIRST", "askingPrice": 1150000,
  "registrationNumber": "RJ14 CX 4821", "rcAvailable": true,
  "insuranceValidUntil": "2027-03-31", "serviceHistoryAvailable": true }'
```

## Design

```
HTTP ─► ListingController ─► ListingService
                               │  builds ListingFacts once:
                               │    • PriceModel.estimate()         (in memory)
                               │    • duplicate lookups             (partial indexes on ACTIVE listings)
                               │    • dealer snapshot               (counts + ops signals)
                               ▼
                           TrustScorer ── runs every TrustCheck (pure functions) ──► score + band
                               │
                               ▼
                 PostgreSQL: listing (latest score) + trust_report (history, findings as JSONB)
```

- **Checks are pure functions of `ListingFacts`.** Each one is unit-tested without a database. A new rule is a new `@Component`; the scorer picks it up automatically.
- **Reports are append-only.** A listing keeps every report, so a moderator can see how its score changed over time.
- **Duplicate detection uses partial indexes** (`WHERE status = 'ACTIVE'`), so sold and removed cars drop out of the index.
- **Schema is managed by Flyway.** Hibernate only validates it.

## Run it

```bash
docker compose up --build        # PostgreSQL + the API on :8080
```

Or with a local PostgreSQL:

```bash
./mvnw spring-boot:run           # DB_URL / DB_USER / DB_PASSWORD override the defaults
```

Tests:

```bash
./mvnw verify                    # 63 tests: unit tests + API tests on real PostgreSQL (Testcontainers, needs Docker)
```

## Limitations and next steps

- **The market data is from 2020.** Used-car prices have risen since then. `MARKET_INDEX` scales every estimate (for example `1.3`); in production the model would be retrained regularly on recent CarDekho listings instead.
- **The thresholds are starting points.** Once moderators label listings, the penalties and cut-offs can be tuned against their decisions.
- **Dealer signals come in through an API.** Complaint and RC-transfer counts would be fed from the support and RC-transfer systems.
- **Possible next checks:**
  - photo hashes, to catch the same car under different text
  - VAHAN lookups, to match the registration to the make and model
  - re-scoring when a dealer edits the price

## Data

`src/main/resources/data/cardekho_listings.csv` is the public "Vehicle dataset from CarDekho" (Kaggle, `CAR DETAILS FROM CAR DEKHO.csv`): 4,340 listings with name, year, selling price, km, fuel, seller type, transmission and owner.

---

An independent project by [Neha Karamchandani](https://github.com/n3h4a). Not affiliated with or endorsed by CarDekho Group.
