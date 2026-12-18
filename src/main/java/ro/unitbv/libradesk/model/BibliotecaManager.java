package ro.unitbv.libradesk.model;

import ro.unitbv.libradesk.repository.CititorRepository;
import ro.unitbv.libradesk.repository.ImprumutRepository;
import ro.unitbv.libradesk.repository.PublicatieRepository;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Logica aplicatiei: sincronizeaza colectiile din memorie cu stratul repository,
 * ofera interogarile Stream API, importul CSV si exportul fisei de imprumut.
 * Interfata grafica apeleaza doar metodele acestei clase (nu lucreaza direct cu SQL).
 */
public class BibliotecaManager {

    /** Filtrele disponibile in JComboBox-ul din zona de cautare. */
    public enum FiltruCatalog {
        TOATE("Toate publicațiile", p -> true),
        DISPONIBILE("Doar disponibile", p -> p.getStatus() == StatusExemplar.DISPONIBIL),
        IMPRUMUTATE("Doar împrumutate", p -> p.getStatus() == StatusExemplar.IMPRUMUTAT),
        DETERIORATE("Doar deteriorate", p -> p.getStatus() == StatusExemplar.DETERIORAT),
        CARTI("Doar cărți", p -> p instanceof Carte),
        REVISTE("Doar reviste", p -> p instanceof Revista);

        private final String eticheta;
        private final Predicate<Publicatie> conditie;

        FiltruCatalog(String eticheta, Predicate<Publicatie> conditie) {
            this.eticheta = eticheta;
            this.conditie = conditie;
        }

        public Predicate<Publicatie> getConditie() {
            return conditie;
        }

        @Override
        public String toString() {
            return eticheta;
        }
    }

    /** Rezultatul unui import CSV. */
    public record RaportImport(int importate, int ignorate, List<String> erori) {
    }

    private static final DateTimeFormatter FORMAT_DATA = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final int COLOANE_CSV = 6;

    private final PublicatieRepository publicatieRepository;
    private final CititorRepository cititorRepository;
    private final ImprumutRepository imprumutRepository;

    // Colectiile din memorie
    private final List<Publicatie> publicatii = new ArrayList<>();
    private final Map<String, Publicatie> publicatiiDupaCota = new HashMap<>();
    private final List<Cititor> cititori = new ArrayList<>();
    private final List<Imprumut> imprumuturi = new ArrayList<>();

    public BibliotecaManager(PublicatieRepository publicatieRepository,
                             CititorRepository cititorRepository,
                             ImprumutRepository imprumutRepository) {
        this.publicatieRepository = publicatieRepository;
        this.cititorRepository = cititorRepository;
        this.imprumutRepository = imprumutRepository;
    }

    // ------------------------------------------------------------------ sincronizare

    /** Reincarca toate datele din PostgreSQL in colectiile din memorie. */
    public void incarcaDate() throws SQLException {
        List<Publicatie> dinBaza = publicatieRepository.findAll();
        List<Cititor> cititoriDinBaza = cititorRepository.findAll();
        List<Imprumut> imprumuturiDinBaza = imprumutRepository.findAll();

        publicatii.clear();
        publicatiiDupaCota.clear();
        dinBaza.forEach(this::adaugaInMemorie);

        cititori.clear();
        cititori.addAll(cititoriDinBaza);
        Map<Integer, Cititor> cititoriDupaId = cititori.stream()
                .collect(Collectors.toMap(Cititor::id, c -> c));

        // Legam imprumuturile de aceleasi instante de Publicatie/Cititor tinute in memorie
        imprumuturi.clear();
        for (Imprumut imp : imprumuturiDinBaza) {
            Publicatie p = publicatiiDupaCota.get(imp.getPublicatie().getCodCota());
            Cititor c = cititoriDupaId.getOrDefault(imp.getCititor().id(), imp.getCititor());
            imprumuturi.add(new Imprumut(imp.getId(), c, p, imp.getDataImprumut(),
                    imp.getDataScadenta(), imp.isRestituit()));
        }
    }

    private void adaugaInMemorie(Publicatie p) {
        publicatii.add(p);
        publicatiiDupaCota.put(p.getCodCota(), p);
    }

    // ------------------------------------------------------------------ operatii

    public Publicatie adaugaPublicatie(Publicatie p) throws SQLException {
        if (publicatiiDupaCota.containsKey(p.getCodCota())) {
            throw new IllegalArgumentException("Există deja o publicație cu codul de cotă " + p.getCodCota() + ".");
        }
        publicatieRepository.save(p);
        adaugaInMemorie(p);
        return p;
    }

    public Cititor adaugaCititor(Cititor c) throws SQLException {
        boolean marcaExistenta = cititori.stream()
                .anyMatch(existent -> existent.marcaStudent().equalsIgnoreCase(c.marcaStudent()));
        if (marcaExistenta) {
            throw new IllegalArgumentException("Există deja un cititor cu marca " + c.marcaStudent() + ".");
        }
        Cititor salvat = cititorRepository.save(c);
        cititori.add(salvat);
        cititori.sort(Comparator.comparing(Cititor::numeComplet));
        return salvat;
    }

    /** Inregistreaza un imprumut nou; arunca exceptia verificata daca exemplarul nu e disponibil. */
    public Imprumut imprumuta(Publicatie p, Cititor c) throws ExemplarIndisponibilException, SQLException {
        if (p == null || c == null) {
            throw new IllegalArgumentException("Selectați o publicație și un cititor.");
        }
        if (!p.esteDisponibila()) {
            throw new ExemplarIndisponibilException(p);
        }
        Imprumut imp = new Imprumut(c, p, LocalDate.now());
        imprumutRepository.save(imp);          // insert + status IMPRUMUTAT in aceeasi tranzactie
        p.setStatus(StatusExemplar.IMPRUMUTAT);
        imprumuturi.add(imp);
        return imp;
    }

    /** Marcheaza ca restituit imprumutul activ al publicatiei si o face din nou DISPONIBIL. */
    public Imprumut restituie(Publicatie p) throws SQLException {
        Imprumut imp = imprumutActiv(p).orElseThrow(() -> new IllegalArgumentException(
                "Publicația \"" + p.getTitlu() + "\" nu are niciun împrumut activ."));
        imp.setRestituit(true);
        try {
            imprumutRepository.update(imp);
        } catch (SQLException e) {
            imp.setRestituit(false);
            throw e;
        }
        p.setStatus(StatusExemplar.DISPONIBIL);
        return imp;
    }

    /** Comuta o publicatie intre DISPONIBIL si DETERIORAT (nu se aplica celor imprumutate). */
    public void comutaDeteriorat(Publicatie p) throws SQLException {
        if (p.getStatus() == StatusExemplar.IMPRUMUTAT) {
            throw new IllegalArgumentException("O publicație împrumutată trebuie mai întâi restituită.");
        }
        StatusExemplar vechi = p.getStatus();
        p.setStatus(vechi == StatusExemplar.DETERIORAT ? StatusExemplar.DISPONIBIL : StatusExemplar.DETERIORAT);
        try {
            publicatieRepository.update(p);
        } catch (SQLException e) {
            p.setStatus(vechi);
            throw e;
        }
    }

    public Optional<Imprumut> imprumutActiv(Publicatie p) {
        return imprumuturi.stream()
                .filter(Imprumut::esteActiv)
                .filter(i -> i.getPublicatie().equals(p))
                .findFirst();
    }

    /** Ultimul imprumut al publicatiei (activ sau nu), pentru exportul fisei. */
    public Optional<Imprumut> ultimulImprumut(Publicatie p) {
        return imprumuturi.stream()
                .filter(i -> i.getPublicatie().equals(p))
                .max(Comparator.comparing(Imprumut::getDataImprumut).thenComparing(Imprumut::getId));
    }

    public Optional<Publicatie> cautaDupaCota(String codCota) {
        return Optional.ofNullable(publicatiiDupaCota.get(codCota)); // regasire O(1)
    }

    /** Lista afisata in tabel: filtrul din combo + textul cautat (titlu, autor sau cota). */
    public List<Publicatie> filtreaza(String text, FiltruCatalog filtru) {
        Predicate<Publicatie> contineText = potrivesteText(text)
                .or(p -> p.getCodCota().toLowerCase(Locale.ROOT).contains(normalizeaza(text)));
        return publicatii.stream()
                .filter(filtru.getConditie())
                .filter(contineText)
                .sorted(Comparator.comparing(Publicatie::getTitlu, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    // ------------------------------------------------------------------ Stream API (cerinta 3.1)

    /** 1. Publicatiile DISPONIBILE care contin textul in titlu sau autor, sortate dupa titlu. */
    public List<Publicatie> cautaDisponibile(String text) {
        return publicatii.stream()
                .filter(p -> p.getStatus() == StatusExemplar.DISPONIBIL)
                .filter(potrivesteText(text))
                .sorted(Comparator.comparing(Publicatie::getTitlu, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** 2. Numarul de publicatii disponibile pe gen literar (carti) sau pe tip (reviste). */
    public Map<String, Long> disponibilePeCategorie() {
        return publicatii.stream()
                .filter(Publicatie::esteDisponibila)
                .collect(Collectors.groupingBy(
                        p -> switch (p) {
                            case Carte c -> c.getGenLiterar();
                            case Revista r -> "Reviste";
                        },
                        TreeMap::new,
                        Collectors.counting()));
    }

    /** 3. Imprumuturile nerestituite a caror scadenta a trecut. */
    public List<Imprumut> imprumuturiIntarziate() {
        LocalDate azi = LocalDate.now();
        return imprumuturi.stream()
                .filter(i -> i.esteIntarziat(azi))
                .sorted(Comparator.comparing(Imprumut::getDataScadenta))
                .toList();
    }

    /** 4. Cititorul cu cele mai multe imprumuturi active (si numarul lor). */
    public Optional<Map.Entry<Cititor, Long>> cititorCuCeleMaiMulteImprumuturiActive() {
        Map<Cititor, Long> activePeCititor = imprumuturi.stream()
                .filter(Imprumut::esteActiv)
                .collect(Collectors.toMap(Imprumut::getCititor, i -> 1L, Long::sum));
        return activePeCititor.entrySet().stream()
                .max(Map.Entry.<Cititor, Long>comparingByValue()
                        .thenComparing(e -> e.getKey().numeComplet(), Comparator.reverseOrder()));
    }

    /** Rezumat afisat in panoul de statistici, construit din operatiile Stream de mai sus. */
    public String rezumatStatistici() {
        long disponibile = publicatii.stream().filter(Publicatie::esteDisponibila).count();
        long active = imprumuturi.stream().filter(Imprumut::esteActiv).count();
        String peCategorie = disponibilePeCategorie().entrySet().stream()
                .map(e -> e.getKey() + ": " + e.getValue())
                .collect(Collectors.joining(", "));
        String top = cititorCuCeleMaiMulteImprumuturiActive()
                .map(e -> e.getKey().numeComplet() + " (" + e.getValue() + ")")
                .orElse("-");
        return "<html>Publicații: <b>" + publicatii.size() + "</b> &nbsp; Disponibile: <b>" + disponibile
                + "</b> &nbsp; Împrumuturi active: <b>" + active
                + "</b> &nbsp; Întârziate: <b>" + imprumuturiIntarziate().size()
                + "</b><br>Disponibile pe categorie: " + (peCategorie.isEmpty() ? "-" : peCategorie)
                + "<br>Cititorul cu cele mai multe împrumuturi active: " + top + "</html>";
    }

    private static Predicate<Publicatie> potrivesteText(String text) {
        String cautat = normalizeaza(text);
        return p -> cautat.isEmpty()
                || p.getTitlu().toLowerCase(Locale.ROOT).contains(cautat)
                || (p instanceof Carte c && c.getAutor().toLowerCase(Locale.ROOT).contains(cautat));
    }

    private static String normalizeaza(String text) {
        return text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
    }

    // ------------------------------------------------------------------ I/O fisiere (cerinta 4.1)

    /**
     * Importa catalogul dintr-un fisier CSV cu antetul
     * TIP,COD_COTA,TITLU,AN_APARITIE,AUTOR_SAU_NR,GEN_SAU_PERIODICITATE.
     * Liniile invalide sunt raportate pe consola si sarite; restul importului continua.
     */
    public RaportImport importaCatalog(Path fisier) throws IOException, SQLException {
        int importate = 0;
        List<String> erori = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(fisier, StandardCharsets.UTF_8)) {
            String linie;
            int nrLinie = 0;
            while ((linie = reader.readLine()) != null) {
                nrLinie++;
                linie = linie.replace("\uFEFF", "").strip(); // eliminam BOM-ul pus de Excel
                if (linie.isEmpty() || (nrLinie == 1 && linie.toUpperCase(Locale.ROOT).startsWith("TIP,"))) {
                    continue; // linie goala sau antet
                }
                try {
                    Publicatie p = parseazaLinie(linie);
                    if (publicatiiDupaCota.containsKey(p.getCodCota())) {
                        throw new IllegalArgumentException("cota " + p.getCodCota() + " există deja în catalog");
                    }
                    publicatieRepository.save(p);
                    adaugaInMemorie(p);
                    importate++;
                } catch (IllegalArgumentException e) {
                    String mesaj = "Linia " + nrLinie + " ignorată (" + e.getMessage() + "): " + linie;
                    System.err.println("[IMPORT CSV] " + mesaj);
                    erori.add(mesaj);
                } catch (SQLException e) {
                    if (!"23505".equals(e.getSQLState())) { // altceva decat incalcarea unicitatii
                        throw e;
                    }
                    String mesaj = "Linia " + nrLinie + " ignorată (cotă duplicată în baza de date): " + linie;
                    System.err.println("[IMPORT CSV] " + mesaj);
                    erori.add(mesaj);
                }
            }
        }
        return new RaportImport(importate, erori.size(), Collections.unmodifiableList(erori));
    }

    private static Publicatie parseazaLinie(String linie) {
        String[] c = linie.split(",", -1);
        if (c.length != COLOANE_CSV) {
            throw new IllegalArgumentException("număr greșit de coloane: " + c.length + " în loc de " + COLOANE_CSV);
        }
        return creeazaPublicatie(c[0], c[1], c[2], c[3], c[4], c[5]);
    }

    /**
     * Construieste o Carte sau o Revista din valori text (folosit de importul CSV si de formularul din UI).
     * Arunca IllegalArgumentException cu un mesaj clar daca vreo valoare este invalida.
     */
    public static Publicatie creeazaPublicatie(String tip, String codCota, String titlu, String an,
                                               String autorSauNumar, String genSauPeriodicitate) {
        int anAparitie = parseazaIntreg(an, "an invalid '" + an + "'");
        return switch (normalizeaza(tip).toUpperCase(Locale.ROOT)) {
            case "CARTE" -> new Carte(codCota, titlu, anAparitie, autorSauNumar, genSauPeriodicitate);
            case "REVISTA" -> new Revista(codCota, titlu, anAparitie,
                    parseazaIntreg(autorSauNumar, "număr ediție invalid '" + autorSauNumar + "'"),
                    genSauPeriodicitate);
            default -> throw new IllegalArgumentException("tip necunoscut '" + tip + "'");
        };
    }

    private static int parseazaIntreg(String valoare, String mesajEroare) {
        try {
            return Integer.parseInt(valoare == null ? "" : valoare.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(mesajEroare);
        }
    }

    /** Genereaza fisa de imprumut in format text. */
    public String genereazaFisa(Imprumut imp) {
        Cititor c = imp.getCititor();
        Publicatie p = imp.getPublicatie();
        String tip = switch (p) {
            case Carte carte -> "Carte";
            case Revista revista -> "Revistă";
        };
        String specific = switch (p) {
            case Carte carte -> String.format("  Autor            : %s%n  Gen literar      : %s%n",
                    carte.getAutor(), carte.getGenLiterar());
            case Revista revista -> String.format("  Număr ediție     : %d%n  Periodicitate    : %s%n",
                    revista.getNumarEditie(), revista.getPeriodicitate());
        };
        String linie = "=".repeat(56);
        StringBuilder sb = new StringBuilder();
        sb.append(linie).append(System.lineSeparator());
        sb.append("              LibraDesk - FIȘĂ DE ÎMPRUMUT").append(System.lineSeparator());
        sb.append("        Biblioteca Universității Transilvania").append(System.lineSeparator());
        sb.append(linie).append(System.lineSeparator());
        sb.append(String.format("Nr. împrumut       : %d%n%n", imp.getId()));
        sb.append(String.format("CITITOR%n"));
        sb.append(String.format("  Nume complet     : %s%n", c.numeComplet()));
        sb.append(String.format("  Marcă student    : %s%n", c.marcaStudent()));
        sb.append(String.format("  E-mail           : %s%n%n", c.email()));
        sb.append(String.format("PUBLICAȚIE%n"));
        sb.append(String.format("  Tip              : %s%n", tip));
        sb.append(String.format("  Cod cotă         : %s%n", p.getCodCota()));
        sb.append(String.format("  Titlu            : %s%n", p.getTitlu()));
        sb.append(String.format("  An apariție      : %d%n", p.getAnAparitie()));
        sb.append(specific).append(System.lineSeparator());
        sb.append(String.format("ÎMPRUMUT%n"));
        sb.append(String.format("  Data împrumutului: %s%n", imp.getDataImprumut().format(FORMAT_DATA)));
        sb.append(String.format("  Termen restituire: %s (%d zile)%n", imp.getDataScadenta().format(FORMAT_DATA),
                ChronoUnit.DAYS.between(imp.getDataImprumut(), imp.getDataScadenta())));
        sb.append(String.format("  Situație         : %s%n", imp.isRestituit() ? "RESTITUIT"
                : imp.esteIntarziat(LocalDate.now()) ? "ÎNTÂRZIAT" : "ACTIV"));
        sb.append(linie).append(System.lineSeparator());
        sb.append(String.format("Generat la %s%n", LocalDate.now().format(FORMAT_DATA)));
        sb.append(System.lineSeparator()).append("Semnătură cititor: ____________________").append(System.lineSeparator());
        return sb.toString();
    }

    public void exportaFisa(Imprumut imp, Path destinatie) throws IOException {
        Files.writeString(destinatie, genereazaFisa(imp), StandardCharsets.UTF_8);
    }

    public String numeImplicitFisa(Imprumut imp) {
        return "fisa_imprumut_" + imp.getId() + "_" + imp.getPublicatie().getCodCota() + ".txt";
    }

    // ------------------------------------------------------------------ acces read-only

    public List<Publicatie> getPublicatii() {
        return Collections.unmodifiableList(publicatii);
    }

    public List<Cititor> getCititori() {
        return Collections.unmodifiableList(cititori);
    }

    public List<Imprumut> getImprumuturi() {
        return Collections.unmodifiableList(imprumuturi);
    }
}
