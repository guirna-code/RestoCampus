package com.restocampus.file;

import com.google.gson.Gson;
import com.restocampus.dao.*;
import com.restocampus.dto.Inputs.*;
import com.restocampus.dto.Views.*;
import com.restocampus.enums.StatutCommande;
import com.restocampus.enums.StatutPaiement;
import com.restocampus.exception.FileImportException;
import com.restocampus.exception.ValidationException;
import com.restocampus.mapper.ViewsMapper;
import com.restocampus.model.*;
import com.restocampus.service.CatalogService;
import com.restocampus.service.InventoryService;
import com.restocampus.util.Check;
import org.hibernate.Session;
import java.io.*;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import java.util.function.*;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import static java.nio.charset.StandardCharsets.UTF_8;

public final class FileService {
    public static final int MAX_BYTES = 1_048_576;
    private final Transactions transactions;
    private final DataFiles files;
    private final Clock clock;
    private final Gson gson;

    public FileService(Transactions transactions, Path data, Clock clock, Gson gson) {
        this.transactions = transactions;
        this.files = new DataFiles(data);
        this.clock = clock;
        this.gson = gson;
    }

    /** The server owns the returned logger and closes its handlers at shutdown. */
    public static Logger logger(Path data) { return new DataFiles(data).logger(); }

    public int importCsv(String kind, byte[] bytes) throws FileImportException {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_BYTES)
            throw new FileImportException("Fichier vide ou supérieur à 1 Mio");
        try (var input = new ByteArrayInputStream(bytes);
             var reader = new BufferedReader(new InputStreamReader(input, UTF_8.newDecoder()))) {
            return read(kind, reader);
        } catch (IOException ex) {
            throw new FileImportException("Fichier UTF-8 illisible", ex);
        }
    }

    /** Optional local import from fixed sample paths. Uploaded content is never saved here. */
    public int importSample(String kind) throws FileImportException {
        String filename = switch (kind) {
            case "produits" -> "produits.csv";
            case "ingredients" -> "ingredients.csv";
            default -> throw new FileImportException("Import inconnu");
        };
        try (var reader = files.sample(filename, MAX_BYTES)) {
            return read(kind, reader);
        } catch (IOException ex) {
            throw new FileImportException("Exemple CSV illisible, absent ou trop volumineux", ex);
        }
    }

    private static BigDecimal decimal(String value) {
        Check.that(value.matches("[0-9]{1,8}(\\.[0-9]{1,3})?"));
        return new BigDecimal(value);
    }

    private static final FileImporter<ProductData> PRODUCTS = Csv.importer(
            List.of("nom", "prix", "categorieId"), row -> {
                Check.that(row.get(2).matches("[0-9]{1,19}"));
                var data = new ProductData(Check.text(row.get(0)), decimal(row.get(1)), Long.parseLong(row.get(2)), true);
                CatalogService.validate(data);
                return data;
            });
    private static final FileImporter<IngredientData> INGREDIENTS = Csv.importer(
            List.of("nom", "unite", "quantite", "seuil"), row -> {
                var data = new IngredientData(Check.text(row.get(0)), Check.text(row.get(1), 20),
                        decimal(row.get(2)), decimal(row.get(3)));
                InventoryService.validate(data);
                return data;
            });

    private int read(String kind, BufferedReader reader) throws IOException, FileImportException {
        try {
            return switch (kind) {
                case "produits" -> {
                    var rows = PRODUCTS.read(reader);
                    var categories = rows.stream().map(ProductData::categorieId).collect(Collectors.toSet());
                    yield save(rows, ProductData::nom, Produit.class, categories, CatalogService::create);
                }
                case "ingredients" -> save(INGREDIENTS.read(reader), IngredientData::nom, Ingredient.class,
                        Set.of(), InventoryService::create);
                default -> throw new FileImportException("Import inconnu");
            };
        } catch (ValidationException ex) {
            throw new FileImportException(ex.getMessage(), ex);
        }
    }

    private <T> int save(List<T> rows, Function<T, String> name, Class<? extends Reference> type,
                         Set<Long> categories, BiConsumer<Session, T> insert) throws FileImportException {
        Set<String> names = new HashSet<>();
        for (int i = 0; i < rows.size(); i++) {
            if (!names.add(name.apply(rows.get(i)).toLowerCase(Locale.ROOT)))
                throw new FileImportException("Nom en double à la ligne " + (i + 2));
        }
        return transactions.run(session -> {
            var refs = new ReferenceDAO(session);
            if (refs.existsAny(type, names)) throw new ValidationException("Nom déjà enregistré");
            if (!categories.isEmpty() && !refs.categoriesExist(categories))
                throw new ValidationException("Catégorie inconnue");
            rows.forEach(row -> insert.accept(session, row));
            return rows.size();
        });
    }

    // Explicit projection excludes customer IDs, employee IDs, payment references and ticket codes.
    private record Sale(long commandeId, long restaurantId, String date, StatutCommande statut, BigDecimal total) {}
    private record Snapshot(String jour, String genereLe, List<Product> produits, List<Supply> stocks,
                            List<Sale> commandes) {}

    private List<Sale> sales(Session session, LocalDate day) {
        var start = day.atStartOfDay(clock.getZone()).toInstant();
        var end = day.plusDays(1).atStartOfDay(clock.getZone()).toInstant();
        return new CommandeDAO(session).daily(start, end).stream()
                .map(c -> new Sale(c.getId(), c.getRestaurant().getId(), c.getDate().toString(),
                        c.getStatut(), c.getTotal())).toList();
    }

    public byte[] orders(LocalDate day) {
        List<Sale> rows = transactions.run(session -> sales(session, day));
        return files.publish("exports", "commandes-" + day + ".csv", rows,
                Csv.exporter(new String[]{"commandeId", "restaurantId", "date", "statut", "total"},
                        (Sale s) -> new Object[]{s.commandeId(), s.restaurantId(), s.date(), s.statut(), s.total()}));
    }

    public byte[] stats(ReportingDAO.Daily daily) {
        LocalDate day = LocalDate.parse(daily.jour());
        return files.publish("reports", "statistiques-" + day + ".csv", daily, (d, out) -> {
            Csv.row(out, "jour", "indicateur", "libelle", "valeur");
            Csv.row(out, day, "total", "", d.total());
            Csv.row(out, day, "moyenne", "", d.moyenne());
            Csv.row(out, day, "nombre", "", d.nombre());
            for (var mode : d.parMode().entrySet()) Csv.row(out, day, "mode", mode.getKey(), mode.getValue());
            for (var top : d.meilleuresVentes().entrySet()) Csv.row(out, day, "ventes", top.getKey(), top.getValue());
            for (var status : d.parStatut().entrySet()) Csv.row(out, day, "statut", status.getKey(), status.getValue());
        });
    }

    public byte[] lowStock() {
        var rows = transactions.run(session -> new StockDAO(session).findAll().stream()
                .filter(Stock::isBas).map(ViewsMapper::supply).toList());
        return files.publish("reports", "stocks-" + LocalDate.now(clock) + ".csv", rows,
                Csv.exporter(new String[]{"ingredientId", "nom", "unite", "quantite", "seuil"},
                        (Supply s) -> new Object[]{s.ingredientId(), s.nom(), s.unite(), s.quantite(), s.seuil()}));
    }

    public byte[] snapshot(LocalDate day) {
        var snapshot = transactions.run(s -> new Snapshot(day.toString(), clock.instant().toString(),
                new ProduitDAO(s).findAll().stream().map(ViewsMapper::product).toList(),
                new StockDAO(s).findAll().stream().map(ViewsMapper::supply).toList(), sales(s, day)));
        return files.publish("exports", "snapshot-" + day + ".json", snapshot, (data, out) -> gson.toJson(data, out));
    }

    /** Generate privately for the authenticated owner without retaining a server copy. */
    public byte[] receipt(Order order, Payment payment) {
        Check.that(order.id() == payment.commandeId() && payment.statut() == StatutPaiement.ACCEPTE
                && order.total().compareTo(payment.montant()) == 0);
        var text = new StringBuilder("RestoCampus • Reçu de paiement simulé\nCommande #")
                .append(order.id()).append("\nRéférence : ").append(payment.reference())
                .append("\nDate : ").append(payment.date()).append("\nMode : ").append(payment.mode()).append("\n\n");
        BigDecimal subtotal = BigDecimal.ZERO;
        for (var item : order.lignes()) {
            var line = item.prix().multiply(BigDecimal.valueOf(item.quantite()));
            subtotal = subtotal.add(line);
            text.append(item.quantite()).append(" × ").append(item.nom()).append(" : ").append(line).append('\n');
        }
        text.append("\nSous-total : ").append(subtotal).append("\nRemise : ").append(subtotal.subtract(order.total()))
                .append("\nTotal payé : ").append(payment.montant().toPlainString()).append(" MAD\n");
        return text.toString().getBytes(UTF_8);
    }
}
