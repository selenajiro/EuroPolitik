# EuroPolitik

**An interactive map of European politics.** Explore elections, parties, parliaments, MEPs, statistics and news for 47 countries on one map, compare countries side by side, and follow the ones you care about.


![Map view](docs/screenshots/map.png)

## About

EuroPolitik answers a simple question: what is going on politically in a given European country, and how does it compare with its neighbors? Political information is scattered across parliaments, statistics offices, encyclopedias and news sites, so the app collects it from open sources on a schedule, stores it in a spatial database, and presents it on a single map. Every country has a profile with its government, parliament, election history and key statistics, and a personalized feed brings together what is new for the countries you follow.

## Features

- **Interactive map.** Switch between layers: EU, Schengen, Eurozone and NATO membership, political leaning, population, unemployment and GDP per capita.
- **Country profiles.** Ruling parties and political leaning, parliament composition, election history with results, current MEPs for EU members, languages, bordering countries and statistics shown as charts.
- **Compare.** Put two countries side by side and save comparisons to your account.
- **Feed, timeline and news.** News from EU institutions and national outlets, newly discovered and upcoming elections, and updates to key statistics. Filter by country (or EU-level) and date range. Your personal feed tracks what you have already seen and has a refresh button.
- **Accounts.** Register and log in, follow countries, and keep saved comparisons.
- **Data you can trust.** Each section shows when its data was last updated, and a "report an issue" form lets visitors flag data that looks wrong or outdated.
- **Works on phones.** The layout adapts to narrow screens.

## Tech stack

| Area | Technology |
| --- | --- |
| Language and framework | Java 25, Spring Boot 4 (Web MVC, Data JPA, Security, Validation) |
| Database | PostgreSQL 17 with PostGIS 3.5, Hibernate Spatial, Flyway migrations |
| Frontend | Thymeleaf templates, vanilla JavaScript, Leaflet |
| Authentication | Stateless JWT, BCrypt password hashing |
| Data ingestion | Spring `@Scheduled` jobs, `RestClient` |
| Testing | JUnit 5, AssertJ, Testcontainers (real PostGIS) |
| Build and delivery | Maven, Docker, Docker Compose, GitHub Actions |

## Architecture

```mermaid
flowchart LR
    S["Open data sources<br/>Eurostat, Wikidata, Wikipedia,<br/>ParlGov, European Parliament, RSS feeds"] --> I["Scheduled importers<br/>(Spring @Scheduled)"]
    I --> D[("PostgreSQL + PostGIS")]
    I -.-> L["import_run audit log"]
    D --> A["Spring Boot<br/>REST API + Thymeleaf pages"]
    A --> B["Browser<br/>Leaflet map, charts, feed"]
```

The code is organized by feature (country, political party, election, MEP, news, security and so on) rather than by technical layer.

## Data sources

All data comes from open sources and belongs to its respective providers. 

- **European Parliament Open Data Portal**: current MEPs.
- **Eurostat**: population, unemployment and GDP per capita.
- **Wikidata** (CC0): parliament composition, languages and party identifiers.
- **Wikipedia** (CC BY-SA): ruling coalitions and discovery of recent and upcoming elections.
- **ParlGov**: parties, elections and election results.
- **Council of the EU and other RSS feeds**: press releases and news.
- **Natural Earth** (public domain): country boundaries.

## Getting started

### Run everything with Docker

Requires Docker with Compose.

```bash
git clone https://github.com/selenajiro/EuroPolitik.git
cd EuroPolitik
docker compose up --build
```

Open http://localhost:8080/map. On the first start the app creates the schema, loads the country boundaries and imports data from the sources above. This takes a few minutes, and the importers keep the data fresh afterwards.

### Run from source

Requires JDK 25 and Docker.

```bash
docker compose up -d postgres
./mvnw spring-boot:run
```

The default database settings match `docker-compose.yml` and are meant for local development only.

## Configuration

| Variable | Purpose |
| --- | --- |
| `JWT_SECRET` | Signing key for login tokens, at least 32 characters. A development default is used locally. |
| `SPRING_PROFILES_ACTIVE` | Set to `prod` in production. The app then refuses to start with the development secret. |
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | Database connection. |

Import schedules are cron expressions in `application.properties` under `europolitik.import.*`. Slow-changing data such as elections and statistics updates monthly or weekly, while MEPs and news refresh every few hours.

## Testing

```bash
./mvnw verify
```

Docker must be running: the integration tests start a real PostGIS database with Testcontainers. The suite covers the REST API, authentication, the importers (against fixture data, so no network is needed) and page smoke tests that check every page renders and that all stylesheets and scripts it references are reachable. GitHub Actions runs the same build on every push.

## Design decisions

- **Schema as code.** Flyway migrations define the database, and Hibernate only validates it, so the schema never drifts silently.
- **Independent, repeatable importers.** Each job reads one source, writes idempotently and records its outcome (status, timing, record counts) in an `import_run` table. If one source is down, the others keep working and the failed job tries again on its next schedule.
- **PostGIS where geometry matters.** Neighboring countries come from spatial queries on the real boundaries, and map geometry is simplified for delivery.
- **Security basics done properly.** Passwords are hashed with BCrypt, tokens are short-lived with refresh tokens in HttpOnly cookies, and the signing secret comes from the environment. A production start with the development secret is rejected.
- **Tests against the real thing.** Integration tests run against PostGIS in a container instead of an in-memory substitute.

## Known limitations

- Some data comes from community-maintained sources (Wikipedia and Wikidata) and can lag behind reality or contain mistakes. Use the "report an issue" form when something looks wrong.
- Upstream sources can rate-limit or change their formats. Importers log failures and retry on the next schedule.

## Ideas for later

- Sign in with Google
- More countries and regional elections
- Translations

