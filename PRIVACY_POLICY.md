# Privacybeleid - DDA Live Transit

Laatst bijgewerkt: 2026-12-01

DDA Live Transit ("de app", "de webapp", "de dienst") toont openbaarvervoersinformatie voor Nederland en België, met focus op Zeeland (NL) en West-/Oost-Vlaanderen (BE). De dienst wordt aangeboden door Digital Dope Advisors / DDA.

## 1. Welke gegevens verwerken wij

### Locatiegegevens (optioneel, opt-in)
- De Android-app kan je locatie gebruiken om je positie op de kaart te tonen en afstand tot haltes/routes te berekenen.
- Locatie wordt alleen gebruikt als je daar toestemming voor geeft.
- Locatie wordt op het apparaat verwerkt voor kaartweergave; bij functies zoals "dichtstbijzijnde halte" kan de app een route/zoekopdracht openen via een externe kaarten-app.

### Gegevens op je apparaat
- Instellingen, favorieten, alarmen en lokaal opgeslagen historie/GTFS-cache worden op je apparaat opgeslagen.

### Netwerk- en servergegevens
- Wanneer je de app/webapp gebruikt, worden verzoeken gedaan naar onze backend (`transit.dda.network` / `api.transit.dda.network`) en/of directe databronnen.
- Hierbij kunnen technische gegevens worden verwerkt zoals IP-adres, tijdstip, aangevraagde URL, User-Agent, foutlogs en prestatiegegevens. Dit is nodig voor levering, beveiliging, misbruikdetectie en debugging.

### Gegevens die wij niet bewust verzamelen
- Geen account vereist.
- Geen verkoop van persoonsgegevens.
- Geen advertentieprofielen.
- Geen analytics/tracking-SDK’s in de app.

## 2. Doeleinden
Wij verwerken gegevens om:
- live OV-informatie, haltes, vertrektijden en kaarten te tonen;
- de dienst te beveiligen en storingen/misbruik te detecteren;
- prestaties en betrouwbaarheid te verbeteren.

## 3. Derde partijen en databronnen
De dienst kan data ophalen bij of doorsturen via:
- **OVapi/NDOV / gtfs.ovapi.nl** (NL OV/GTFS/GTFS-RT)
- **De Lijn** (BE, via geconfigureerde backend/proxy; API-sleutels blijven server-side)
- **drgl.nl** (zoek/halte/vertrekinfo via backend-adapter)
- **OpenStreetMap/kaarttegels** (kaartweergave)
- **GitHub** (hosting van GTFS-subsets/code)

Deze partijen kunnen eigen technische logs verwerken volgens hun beleid.

## 4. Bewaartermijnen
- App-data op je apparaat: totdat je de app-data wist of de app verwijdert.
- Serverlogs/cache: niet langer dan nodig voor werking, beveiliging en debugging. Realtime-cache is kortstondig; operationele logs worden beperkt bewaard.

## 5. Jouw rechten
Afhankelijk van toepasselijke wetgeving (zoals AVG) kun je verzoeken om inzage, correctie of verwijdering van persoonsgegevens die wij verwerken. Neem contact op via het onderstaande contactpunt. Omdat wij geen gebruikersaccounts hebben, kunnen wij soms vragen om aanvullende informatie om een verzoek te verifiëren.

## 6. Minderjarigen
De dienst is niet gericht op het bewust verzamelen van persoonsgegevens van kinderen jonger dan 16 jaar zonder ouderlijke toestemming. Neem contact op als je denkt dat dit wel is gebeurd.

## 7. Beveiliging
Wij nemen redelijke maatregelen om gegevens te beschermen (TLS/HTTPS, beperkte servertoegang, geen secrets in app/repo). Geen enkel systeem is 100% veilig.

## 8. Disclaimer
OV-informatie is afkomstig van externe bronnen en kan vertraagd, onvolledig of onjuist zijn. Controleer altijd officiële reisinformatie bij de vervoerder.

## 9. Contact
- Project: https://github.com/Deus73/DDA-Live-Transit
- Web: https://transit.dda.network
- Contact: info@digitaldopeadvisors.com
