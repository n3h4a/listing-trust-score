# Listing Trust Score

[![CI](https://github.com/n3h4a/listing-trust-score/actions/workflows/ci.yml/badge.svg)](https://github.com/n3h4a/listing-trust-score/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-informational)
![Spring Boot 3.5](https://img.shields.io/badge/Spring%20Boot-3.5-informational)
![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-informational)
![Tests](https://img.shields.io/badge/tests-65%20passing-success)

**A trust score for every used-car listing, the moment it is posted.**

### ▶ [Try the live demo](https://n3h4a.github.io/listing-trust-score/)

<sub>Runs in your browser with the same price model and checks as the Spring Boot service; a build step verifies the two give identical results.</sub>

The service scores each dealer listing from 0 to 100 and explains every point it takes off:
- bait prices
- the same car listed by two dealers
- rolled-back odometers
- a missing RC
- dealers whose RC transfers are pending

It was built with CarDekho's marketplace in mind, and its price model is trained on **4,340 real CarDekho listings**.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/check-phantom-dark.png">
  <img alt="A phantom listing scored 0 out of 100: the asking price is 53% below fair value, the registration is already listed by another dealer, the RC is missing, and the dealer has pending RC transfers." src="docs/images/check-phantom-light.png">
</picture>

<sub>A second dealer lists a Creta that is already on the platform, at 53% below its fair price and without the RC. It is held back automatically, and the reasons are shown alongside the evidence for each.</sub>

## At a glance

| | |
|---|---|
| **Problem** | Since 2023, the used cars on CarDekho come from dealers and individuals the platform doesn't control. Buyers must trust supply that CarDekho doesn't own. |
| **What it does** | Scores each listing on price, odometer, duplicates, paperwork and dealer record. Then it decides: publish, send to review, or hold back. |
| **Evidence** | Trustmark dealers' listings: **0%** flagged. Regular dealers: **3.2%**. Individual sellers: **6.1%**. |
| **Price model** | **15.2%** median error and **R² 0.895** on 708 listings the model never saw. Plain Java, trains in under a second. |
| **Stack** | Java 21 · Spring Boot 3.5 · PostgreSQL 16 · Flyway · JPA · Testcontainers · Docker · GitHub Actions |

## Why CarDekho needs this

CarDekho closed its own used-car retail business in 2023 after heavy inventory and operating losses, and moved to an **asset-light** model. Listings now come from dealers and individual sellers, and Rupyy provides the financing ([Entrackr](https://entrackr.com/fintrackr/cardekho-groups-revenue-slips-due-to-closure-of-used-car-biz-insurancedekho-shines-7756977), [FY25 results](https://entrackr.com/news/cardekho-group-posts-rs-2795-cr-revenue-in-fy25-losses-narrow-marginally-10957603)). The catch with an asset-light model is supply you don't own ([Inc42](https://inc42.com/features/spinnys-pre-ipo-financial-turnaround-india-used-car-market-churn-profits)). Public complaints show where trust breaks:

- **RC transfers left pending for months** after a sale, so sellers keep getting the car's traffic challans ([consumercomplaints.in](https://www.consumercomplaints.in/bycompany/cardekho-a404098.html)).
- **Booked cars that are never delivered** ([consumer court order](https://www.livelaw.in/pdf_upload/case-324-rajesh-sharma-vs-cardekho-522786.pdf)).

CarDekho's **Trustmark** programme already handles this for certified dealers. This service brings a similar, automatic check to *every* listing.

## How a listing is scored

```mermaid
flowchart LR
    A[Dealer posts listing] --> B{Five checks}
    B --> P["Price<br/>vs fair-price model"]
    B --> O["Odometer<br/>km per year"]
    B --> D["Duplicates<br/>same RC or same car"]
    B --> R["Papers<br/>RC, insurance, service"]
    B --> H["Dealer record<br/>pending RC, complaints"]
    P & O & D & R & H --> S["Score = 100 − penalties<br/>HIGH 35 · MEDIUM 15 · LOW 5"]
    S --> T["≥ 80, no HIGH<br/>✓ TRUSTED: publish"]
    S --> V["50 – 79<br/>! REVIEW: publish + moderator"]
    S --> X["< 50<br/>✕ HIGH_RISK: hold back"]
```

| Check | What it catches | Severity |
|---|---|---|
| **Price** | Asking price outside the normal range for the same model, age, km, fuel, gearbox and owner count. Too cheap is a common bait in token-money scams; too expensive wastes buyers' time. | HIGH / MEDIUM |
| **Odometer** | Too few km for the car's age (possible rollback), or taxi-level usage. | HIGH / MEDIUM / LOW |
| **Duplicates** | The same registration listed by another dealer (a "phantom"), the same dealer reposting, or the same car (model, year, fuel, gearbox, odometer within 1%) listed without a registration. | HIGH / MEDIUM |
| **Documents** | RC not available, malformed registration number, expired insurance, no service history. | HIGH … INFO |
| **Dealer record** | Pending RC transfers, open complaints, a high share of past high-risk listings. | MEDIUM / LOW |

Every finding comes with its evidence (asking vs fair price, km per year, the ids of the matching listings), so a moderator can decide in seconds rather than investigate.

<img alt="A clean listing from a Trustmark dealer scoring 100, with its asking price inside the normal range" src="docs/images/check-clean-light.png" width="49%">
<img alt="The moderation queue with a high-risk listing expanded to show its seven findings" src="docs/images/queue-light.png" width="49%">

<sub>Left: a clean listing from a Trustmark dealer scores 100. Right: the moderation queue, where clicking a listing shows why it was held back.</sub>

## What it found in 4,340 real CarDekho listings

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/insights-dark.png">
  <img alt="Market insights: 4,340 listings analysed, 17.6% exact duplicate rows, 15.2% median price error, 0% of Trustmark listings flagged; bar charts of flag rate by seller type and finding counts; scatter of predicted vs actual price." src="docs/images/insights-light.png">
</picture>

| Seller type | Listings | With a price or odometer flag |
|---|---|---|
| Trustmark Dealer | 33 | **0%** |
| Dealer | 712 | 3.2% |
| Individual | 2,832 | 6.1% |

**Certification works.** Trustmark listings had no price or odometer problems at all, while individual sellers were flagged about twice as often as regular dealers. An automatic score is a cheap way to extend part of that assurance to every listing.

Across the 3,577 distinct listings, the checks found:
- **92** priced far below market
- **55** priced far above market
- **31** with odometers too low for the car's age
- **28** with taxi-level mileage

Separately, **763 rows (17.6%)** repeat an earlier row exactly, though some of that may come from how the dataset was scraped. The price model was trained on these same rows, so a flag means "far from what comparable cars on the same site were listed at".

## The fair-price model

The model is a linear regression on **log(price)**. Its inputs are:
- car age and age²
- log(km driven)
- number of owners
- one-hot columns for fuel, gearbox, seller type and model

Models with fewer than 5 listings fall back to a brand-level column, and the API says which level was used. Working on log(price) makes the error proportional to the price, so "15% off" means the same thing for a ₹3 lakh hatchback and a ₹30 lakh SUV.

Measured on a held-out 20% that the model never saw (`GET /api/v1/market/model-card`, fixed seed):

| Metric | Value |
|---|---|
| Training / held-out listings | 2,861 / 708 |
| R² on log price | **0.895** |
| Median error | **15.2%** |
| Held-out listings inside the normal range | **95.9%** |

The price check flags a listing only when it falls **outside the normal range**: the fair price divided or multiplied by e^(2σ), about 1.75. In other words, two standard deviations of the model's own error. Where prices are harder to predict, the range is wider. Brand-level estimates have their severity lowered by one step. The model is Apache Commons Math OLS in plain Java, so there's no separate Python service to deploy.

## Try it

**In the browser:** [n3h4a.github.io/listing-trust-score](https://n3h4a.github.io/listing-trust-score/). The static demo is built by `scripts/build-static-site.sh`: it exports the trained model and market data from the Java code, and a parity check confirms the browser engine prices every test car exactly like the Java `PriceModel` before each deploy.

**The full service:**

```bash
docker compose up --build
```

Then open:
- **http://localhost:8080**: the demo page. The three examples run the clean, phantom and rolled-back-odometer cases.
- **http://localhost:8080/swagger-ui.html**: interactive API docs.

Compose starts PostgreSQL and the app with the `demo` profile, which adds two dealers and four listings.

To run without Docker, against your own PostgreSQL:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo   # DB_URL / DB_USER / DB_PASSWORD override defaults
```

Run the tests:

```bash
./mvnw verify    # 65 tests: unit tests + API tests on a real PostgreSQL via Testcontainers (needs Docker)
```

## API

| Method | Path | |
|---|---|---|
| `POST` | `/api/v1/listings` | Publish a listing → listing + trust report |
| `POST` | `/api/v1/listings/check` | Dry run: score without saving, so a dealer can fix problems first |
| `GET` | `/api/v1/listings/{id}/trust-report` | Latest trust report (score, band, fair price, normal range, findings) |
| `GET` | `/api/v1/listings?band=HIGH_RISK` | Moderation queue, newest first, paginated |
| `POST` | `/api/v1/listings/{id}/remove` | Take a sold listing off the market, so it stops counting as a duplicate |
| `POST` / `GET` | `/api/v1/dealers`, `/api/v1/dealers/{id}` | Create and list dealers, with listing and high-risk counts |
| `PUT` | `/api/v1/dealers/{id}/signals` | Update open complaints and pending RC transfers from ops systems |
| `GET` | `/api/v1/market/price-estimate?make=&model=&year=&kmDriven=` | Fair price and normal range for any car |
| `GET` | `/api/v1/market/audit` | The dataset audit above |
| `GET` | `/api/v1/market/model-card` | Held-out accuracy and every prediction |

Errors are RFC 9457 problem details. Example request:

```bash
curl -X POST localhost:8080/api/v1/listings/check -H 'Content-Type: application/json' -d '{
  "dealerId": 2, "make": "Hyundai", "model": "Creta 1.6 SX", "year": 2019, "kmDriven": 21000,
  "fuel": "Diesel", "transmission": "Manual", "owners": "FIRST", "askingPrice": 350000,
  "registrationNumber": "RJ14 CX 4821", "rcAvailable": false,
  "insuranceValidUntil": "2027-03-31", "serviceHistoryAvailable": true }'
```

## Design

```mermaid
flowchart TB
    UI["Demo page<br/>(static HTML/JS)"] & Client[API clients] --> C[REST controllers]
    C --> LS[ListingService]
    LS -->|"1 · build ListingFacts once"| F{{"price estimate · duplicate lookups · dealer snapshot"}}
    F --> PM["PriceModel<br/>(in memory, trained at startup)"]
    F --> DB[(PostgreSQL)]
    LS -->|"2 · run checks"| TS[TrustScorer]
    TS --> CK["TrustCheck beans<br/>Price · Mileage · Duplicate · Document · DealerHistory"]
    LS -->|"3 · save"| DB
    DB --- T1["listing<br/>latest score + band"]
    DB --- T2["trust_report<br/>append-only, findings as JSONB"]
```

- **Checks are pure functions of `ListingFacts`.** Each one is unit-tested without a database. A new rule is a new `@Component`; the scorer picks it up automatically.
- **Reports are append-only.** A listing keeps every report, so moderators can see how its score changed.
- **Duplicate lookups use partial indexes** (`WHERE status = 'ACTIVE'`), so sold and removed cars drop out of the index.
- **Flyway owns the schema.** Hibernate only validates it.
- **Measured accuracy, not claimed.** The model card endpoint re-runs the held-out evaluation, so the numbers in this README can be checked against the running service.

## Limitations and next steps

- **Prices are at 2020 levels.** The market data is from 2020. `MARKET_INDEX` scales every estimate; in production the model would be retrained regularly on recent CarDekho listings.
- **The thresholds are starting points.** Once moderators label listings, the penalties and cut-offs can be tuned against their decisions.
- **Dealer signals come in through an API.** Complaint and RC-transfer counts would come from the support and RC-transfer systems.
- **Possible next checks:**
  - photo hashes, to catch the same car under different text
  - VAHAN lookups, to match the registration to the make and model
  - re-scoring when a dealer edits the price

## Data

`src/main/resources/data/cardekho_listings.csv` is the public "Vehicle dataset from CarDekho" (Kaggle, `CAR DETAILS FROM CAR DEKHO.csv`): 4,340 listings with name, year, selling price, km, fuel, seller type, transmission and owner.

## Licence

The code is released under the [MIT licence](LICENSE). The CarDekho dataset in `src/main/resources/data/` is third-party data and keeps its original licence from Kaggle.

---

An independent project by [Neha Karamchandani](https://github.com/n3h4a). Not affiliated with or endorsed by CarDekho Group.
