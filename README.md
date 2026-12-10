# ShopShip

ShopShip je web-aplikacija za upravljanje narudžbama, pošiljkama i povratima u online prodavnici. Spring Boot backend povezuje MySQL bazu sa EasyPost REST API-jem, a korisnički interfejs je izrađen pomoću HTML-a, CSS-a i JavaScripta.

> **English overview:** ShopShip manages ecommerce orders, shipping, tracking, customer return requests, and admin approvals. It integrates with EasyPost for supported routes and provides clearly marked local demo rates for domestic Bosnia and Herzegovina shipments.

## Tehnologije

- Java 21
- Spring Boot 4.1
- Maven Wrapper
- MySQL 8
- EasyPost REST API (testni račun za razvoj)
- HTML, CSS i JavaScript

## Funkcionalnosti

### Korisnički račun i narudžbe

- Prijava, odjava i provjera sesije kroz `/api/auth`.
- Uloge `ADMIN` i `USER`; korisničke narudžbe se vežu za kupca iz prijavljene sesije.
- Korisnički portal omogućava odabir proizvoda, količine i adrese dostave u BiH.
- Proizvodi imaju sačuvane podrazumijevane vrijednosti težine i dimenzija paketa. Pri izboru proizvoda forma ih popuni, ali korisnik može urediti sva polja prije slanja.
- Težina se vodi u uncama, dimenzije u inčima; težina prikazuje i približnu vrijednost u kilogramima.
- Narudžbe, statusi i detalji proizvoda učitavaju se iz baze.

### Pošiljke i praćenje

- Administrator kreira pošiljku na osnovu postojeće narudžbe.
- Za rute koje podržavaju EasyPost prikazuju se žive tarife; nakon izbora tarife kupuju se testna adresnica i tracking broj.
- Webhook endpoint obrađuje EasyPost događaje, uključujući duplikate i događaje pristigle pogrešnim redoslijedom.
- Za domaće pošiljke BA → BA, gdje EasyPost testni kuriri ne nude tarife, aplikacija prikazuje lokalne demonstracijske tarife:
  - BH Pošta — Brza pošta: 8,50 KM
  - EuroExpress: 11,00 KM
  - X Express: 10,00 KM
- Lokalne tracking oznake i adresnice su **samo za demonstraciju** i ne predstavljaju kupljenu poštarinu.

### Povrati i obavještenja

- Zahtjev za povrat podnosi korisnik iz svog portala. Backend provjerava evidentirani datum isporuke i prihvata zahtjev samo unutar roka od 14 dana.
- Razlog i opcionalna napomena čuvaju se uz zahtjev; status narudžbe se mijenja u `RETURN_REQUESTED`.
- Pri predaji zahtjeva automatski se kreira nepročitana administratorska notifikacija sa imenom kupca, brojem narudžbe i razlogom.
- Admin vidi zahtjeve na `returns.html` i može ih odbiti ili kliknuti **Approve and generate return label**. Odobrenje kreira povratnu pošiljku, kupuje najpovoljniju dostupnu tarifu i sačuva tracking broj i link adresnice.
- Povratne EasyPost pošiljke se šalju sa `is_return: true`; domaći BA povrati koriste lokalne demo tarife.

Rok od 14 dana je implementirano poslovno pravilo aplikacije; za pravno tumačenje i primjenu na konkretne slučajeve konsultovati važeće propise i stručnu osobu.

### Administratorski interfejs

- Dinamički dashboard sa statistikama narudžbi, pošiljki i zahtjeva za povrat.
- Pretraga, filteri, detalji narudžbi i zasebna kolona koja prikazuje da li postoji zahtjev za povrat i njegov razlog.
- Zvonce sa nepročitanim notifikacijama i linkovima ka povezanoj narudžbi ili povratu.
- BS/EN izbor jezika i Light/Dark tema; izbori se čuvaju u `localStorage`.

## Arhitektura i struktura projekta

Aktivni Spring Boot projekat je u korijenu foldera. `.env` se učitava iz tog foldera i sadrži lokalnu konfiguraciju, ali se ne čuva u Git repozitoriju.

```text
.
├── database/
│   ├── diagrams/                 # ER dijagrami (ako su dostupni)
│   └── scripts/                  # Šema, početni podaci i migracije 01–07
├── src/
│   ├── main/java/ba/edu/ecommerce_pracenje/
│   │   ├── auth/                 # Prijava, uloge i sesije
│   │   ├── customer/ address/    # Kupci i adrese
│   │   ├── dashboard/            # Administratorske statistike
│   │   ├── notification/         # Notifikacije za administratora
│   │   ├── order/ product/       # Narudžbe, stavke i proizvodi
│   │   ├── returns/              # Zahtjevi i odobravanje povrata
│   │   ├── shipment/             # EasyPost, tarife, tracking i adresnice
│   │   └── webhook/              # EasyPost webhook obrada
│   ├── main/resources/
│   │   ├── static/pages/         # HTML stranice aplikacije
│   │   ├── static/css/           # Stilovi
│   │   ├── static/js/            # Frontend API i UI logika
│   │   └── application.properties
│   └── test/java/                # JUnit testovi
├── .env                          # Lokalna konfiguracija; ne dijeliti
├── mvnw.cmd                      # Maven Wrapper za Windows
└── pom.xml
```

### Baza `prodavnica_db`

Glavne tabele su:

| Tabela | Sadržaj |
| --- | --- |
| `customers`, `addresses` | Kupci i njihove adrese |
| `products` | Proizvodi, cijene i podrazumijevana težina/dimenzije paketa |
| `orders`, `order_items` | Narudžbe i njihove stavke |
| `shipments`, `tracking_events` | Pošiljke i historija praćenja |
| `return_requests` | Razlog, napomena, rok isporuke i status povrata |
| `users` | Korisnički računi, uloge i BCrypt lozinke |
| `notifications` | Obavještenja za administratora |
| `webhook_events` | Evidencija EasyPost webhook događaja |

## Pokretanje lokalno

### 1. Preduslovi

- JDK 21
- MySQL 8 i baza `prodavnica_db`
- Windows: koristite `.\mvnw.cmd` iz korijena projekta.

### 2. Baza podataka

Za **novu** bazu pokrenuti skripte redom:

1. `database/scripts/01_create_schema.sql`
2. `database/scripts/02_seed_data.sql`
3. `database/scripts/03_add_shipping_state.sql`
4. `database/scripts/04_add_return_notes.sql`
5. `database/scripts/05_auth_orders_returns_dashboard.sql`
6. `database/scripts/06_ba_shipping_and_demo_profiles.sql`
7. `database/scripts/07_product_parcel_defaults.sql`

`01_create_schema.sql` ponovo kreira tabele i briše postojeće podatke; **ne pokretati je nad bazom koja već sadrži važne podatke**. Na postojećoj bazi primijeniti samo nedostajuće migracije, redom. Skripte `03`–`07` su namijenjene nadogradnji postojeće strukture.

Skripta `07_product_parcel_defaults.sql` dodaje podrazumijevane vrijednosti paketa za postojeće proizvode. Novi proizvodi ih mogu navesti u `POST /api/products` poljima `defaultWeightOunces`, `defaultLengthInches`, `defaultWidthInches` i `defaultHeightInches`.

### 3. `.env` konfiguracija

Kreirati `.env` u korijenu projekta. Koristiti vlastite vrijednosti; ne kopirati stvarne API ključeve u README, Git ili javne poruke.

```properties
DB_URL=jdbc:mysql://localhost:3306/prodavnica_db
DB_USERNAME=root
DB_PASSWORD=<lokalna-mysql-lozinka>

EASYPOST_API_KEY=<easypost-testni-ključ>
EASYPOST_BASE_URL=https://api.easypost.com/v2
EASYPOST_WEBHOOK_SECRET=<tajna-za-webhook>

EASYPOST_SENDER_NAME=ShopShip
EASYPOST_SENDER_STREET=<ulica-i-broj>
EASYPOST_SENDER_CITY=Zenica
EASYPOST_SENDER_STATE=
EASYPOST_SENDER_ZIP=72000
EASYPOST_SENDER_COUNTRY=BA
EASYPOST_SENDER_PHONE=+38761123456
EASYPOST_SENDER_EMAIL=<email-prodavnice>
```

Za EasyPost koristiti testni API ključ. Za BA adrese potreban je petocifreni poštanski broj i telefonski broj u međunarodnom `+387` formatu; `state` se za BiH ne šalje.

### 4. Kompajliranje, testovi i pokretanje

```powershell
.\mvnw.cmd clean compile
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

Zatim otvoriti [http://localhost:8080/pages/login.html](http://localhost:8080/pages/login.html).

## Demo računi

Lozinke su u bazi sačuvane kao BCrypt hash vrijednosti. Ovi računi su samo za lokalnu demonstraciju i treba ih promijeniti prije javnog objavljivanja aplikacije.

| Uloga | Email | Lozinka |
| --- | --- | --- |
| Admin | `admin@prodavnica.ba` | `admin123` |
| Korisnik | `korisnik@prodavnica.ba` | `korisnik123` |
| Korisnik | `amina@prodavnica.ba` | `korisnik123` |
| Korisnik | `tarik@prodavnica.ba` | `korisnik123` |
| Korisnik | `lejla@prodavnica.ba` | `korisnik123` |
| Korisnik | `emir@prodavnica.ba` | `korisnik123` |

## API pregled

Svi endpointi aplikacije rade na istom originu kao web-interfejs. Zaštićeni endpointi koriste session cookie dobijen prijavom.

| Metoda i putanja | Namjena |
| --- | --- |
| `POST /api/auth/login` · `GET /api/auth/me` · `POST /api/auth/logout` | Sesija korisnika |
| `GET /api/products/active` | Proizvodi sa podrazumijevanim parcel vrijednostima |
| `GET /api/orders` · `POST /api/orders` | Pregled ili kreiranje narudžbi |
| `POST /api/shipments` · `POST /api/shipments/{id}/buy` | Kreiranje pošiljke i kupovina odabrane tarife |
| `GET /api/shipments` · `GET /api/shipments/{id}/events` | Pregled pošiljki i praćenja |
| `POST /api/returns` | Korisnik predaje zahtjev za povrat |
| `POST /api/returns/{id}/approve` | Admin odobrava zahtjev i generiše povratnu adresnicu |
| `POST /api/returns/{id}/reject` | Admin odbija zahtjev |
| `GET /api/notifications` · `POST /api/notifications/{id}/read` | Notifikacije administratora |
| `GET /api/dashboard/stats` | Statistike dashboarda |
| `POST /api/webhooks/easypost` | EasyPost statusni događaji |

