# LibraDesk – gestiunea unei biblioteci universitare

Proiect semestrial MIP (ID), UniTBv, 2026–2027. Aplicație desktop Java Swing, cu persistență în PostgreSQL prin JDBC.

## Cerințe

- JDK 25
- Maven 3.9+ (sau cel inclus în IntelliJ IDEA)
- PostgreSQL 14+ (testat pe PostgreSQL 16)

## 1. Configurarea bazei de date PostgreSQL

1. Instalați PostgreSQL și rețineți parola utilizatorului `postgres`.
2. Creați baza de date:
   ```bash
   psql -U postgres -c "CREATE DATABASE libradesk_db;"
   ```
3. (Opțional) Creați tabelele manual. Aplicația le creează oricum automat la pornire, în `DatabaseManager`:
   ```bash
   psql -U postgres -d libradesk_db -f schema.sql
   ```
4. Setați utilizatorul și parola în `src/main/resources/db.properties`:
   ```properties
   db.url=jdbc:postgresql://localhost:5432/libradesk_db
   db.user=postgres
   db.password=postgres
   ```
   Valorile pot fi date și la rulare, de exemplu `-Ddb.password=parolaMea`.

Pe Windows, cu pgAdmin: click dreapta pe *Databases* → *Create* → *Database...*, numele `libradesk_db`. Apoi *Query Tool* pe baza nouă, deschideți `schema.sql` și rulați-l.

## 2. Rularea aplicației

**IntelliJ IDEA:** *File → Open* pe folderul proiectului (se importă ca proiect Maven). Setați *Project SDK* la JDK 25 și rulați clasa `ro.unitbv.libradesk.MainApp`.

**Linie de comandă:**
```bash
mvn compile exec:java
```

La prima pornire, tabelele se creează automat și se adaugă 3 cititori demonstrativi.

## 3. Utilizare

| Zonă | Ce conține |
|---|---|
| Sus | Căutare după titlu, autor sau cotă; filtru după status sau tip; buton de resetare a filtrelor |
| Centru | Tabelul catalogului (`JTable` + `PublicatieTableModel`) |
| Dreapta | Alegerea cititorului, *Cititor nou*, *Împrumută*, *Restituie*, *Exportă fișă (.txt)*, *Deteriorat / Reparat*, *Importă catalog (.csv)*, *Împrumuturi întârziate* |
| Jos | Formular de adăugare a unei cărți sau reviste, plus statisticile calculate cu Stream API |

**Import CSV:** butonul *Importă catalog (.csv)*, apoi alegeți `catalog_import.csv`. Fișierul are 13 linii valide și 3 linii greșite puse intenționat (o coloană lipsă, un an invalid și un număr de ediție invalid). Acestea demonstrează că importul sare peste liniile invalide: ele apar pe consolă și în raportul final, iar restul liniilor se importă normal. Un al doilea import al aceluiași fișier sare peste cotele care există deja.

**Testarea împrumuturilor întârziate:** un împrumut nou are scadența în viitor. Ca să vedeți unul întârziat, mutați-i datele în trecut:
```sql
UPDATE imprumuturi SET data_imprumut = CURRENT_DATE - 30, data_scadenta = CURRENT_DATE - 9
WHERE restituit = FALSE AND id = 1;
```
apoi reporniți aplicația.

## 4. Structura proiectului

```
src/main/java/ro/unitbv/libradesk/
├── MainApp.java                   lansare pe EDT (SwingUtilities.invokeLater)
├── model/
│   ├── Publicatie.java            abstract sealed, permits Carte, Revista
│   ├── Carte.java                 final, termen 21 de zile
│   ├── Revista.java               final, termen 7 zile
│   ├── StatusExemplar.java        enum DISPONIBIL / IMPRUMUTAT / DETERIORAT
│   ├── Cititor.java               record cu compact constructor de validare
│   ├── Imprumut.java              scadența = data împrumutului + getTermenMaximZile()
│   ├── ExemplarIndisponibilException.java   excepție verificată
│   ├── BibliotecaManager.java     List + Map după cotă, Stream API, import CSV, export TXT
│   └── PublicatieTableModel.java  extends AbstractTableModel
├── repository/
│   ├── DatabaseManager.java       conexiune JDBC + creare tabele
│   ├── Repository.java            interfață generică Repository<T, ID>
│   ├── PublicatieRepository.java
│   ├── CititorRepository.java
│   └── ImprumutRepository.java    împrumut/retur + status publicație, în aceeași tranzacție
└── view/
    └── LibraDeskFrame.java        doar Swing; toate acțiunile merg prin BibliotecaManager
```

## 5. Corespondența cu baremul

- **POO (20p):** ierarhia sealed `Publicatie` → `Carte`/`Revista`, cu metodele polimorfice `getTermenMaximZile()` și `getDetaliiSpecifice()`. Atributele sunt private și validate în setteri. Proiectul include enum-ul `StatusExemplar`, record-ul `Cititor` cu validare și excepția verificată `ExemplarIndisponibilException`.
- **JDBC (20p):** cele 3 tabele, cu coloana discriminator `tip_publicatie`. Interfața `Repository<T, ID>` este implementată în 3 clase, numai cu `PreparedStatement` și try-with-resources. Împrumutul și returul actualizează statusul publicației în aceeași tranzacție. Un index unic parțial interzice două împrumuturi active pentru aceeași publicație.
- **Colecții și Stream API (20p):** `List<Publicatie>` și `Map<String, Publicatie>` în `BibliotecaManager`, cu cele 4 operații: `cautaDisponibile` (filter + sorted), `disponibilePeCategorie` (groupingBy + counting), `imprumuturiIntarziate` și `cititorCuCeleMaiMulteImprumuturiActive` (toMap + max).
- **I/O (10p):** `importaCatalog` citește cu `Files.newBufferedReader` și tolerează liniile invalide. `exportaFisa` scrie cu `Files.writeString`.
- **Swing (20p):** `BorderLayout` pentru fereastră, `FlowLayout` pentru căutare, `GridLayout` pentru formular și operații. Tabelul folosește `AbstractTableModel` cu `fireTableDataChanged()`. Erorile apar în `JOptionPane.showMessageDialog`. View-ul nu conține SQL.
