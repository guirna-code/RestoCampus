package com.restocampus.repositories;

import com.restocampus.models.*;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

public class ProduitRepository {
    private final Connection connection;

    private static final String PRODUCT_COLUMNS = """
            p.id, p.version, p.nom, p.prix, p.disponible, p.categorie_id, c.nom AS categorie
            """;
    private static final String RECIPE_COLUMNS = """
            p.recette_id, r.instructions, l.ingredient_id, l.quantite, i.nom AS ingredient, i.unite
            """;
    private static final String RECIPE_JOINS = """
            LEFT JOIN recette r ON r.id = p.recette_id
            LEFT JOIN ligne_recette l ON l.recette_id = r.id
            LEFT JOIN ingredient i ON i.id = l.ingredient_id
            """;

    public ProduitRepository(Connection connection) {
        this.connection = connection;
    }

    private Produit readProduct(ResultSet rows) throws SQLException {
        Categorie category = new Categorie(rows.getString("categorie"));
        category.setId(rows.getLong("categorie_id"));
        Produit product = new Produit(rows.getString("nom"), rows.getBigDecimal("prix"), category);
        product.setId(rows.getLong("id"));
        product.setVersion(rows.getLong("version"));
        if (!rows.getBoolean("disponible")) product.retirer();
        return product;
    }

    // La jointure renvoie une ligne par ingrédient de la recette.
    private void readIngredient(Produit product, ResultSet rows) throws SQLException {
        Long recipeId = rows.getObject("recette_id", Long.class);
        if (recipeId == null) return;
        if (product.getRecette() == null) {
            Recette recipe = new Recette(rows.getString("instructions"));
            recipe.setId(recipeId);
            product.setRecette(recipe);
        }
        Long ingredientId = rows.getObject("ingredient_id", Long.class);
        if (ingredientId != null) {
            Ingredient ingredient = new Ingredient(rows.getString("ingredient"), rows.getString("unite"));
            ingredient.setId(ingredientId);
            product.getRecette().ajouter(ingredient, rows.getBigDecimal("quantite"));
        }
    }

    public Optional<Produit> findById(long id) throws SQLException {
        String sql = "SELECT " + PRODUCT_COLUMNS + ", " + RECIPE_COLUMNS
                + " FROM produit p JOIN categorie c ON c.id = p.categorie_id "
                + RECIPE_JOINS + " WHERE p.id = ? ORDER BY l.id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) return Optional.empty();
                Produit product = readProduct(rows);
                do {
                    readIngredient(product, rows);
                } while (rows.next());
                return Optional.of(product);
            }
        }
    }

    public List<Produit> findAll() throws SQLException {
        String sql = "SELECT " + PRODUCT_COLUMNS
                + " FROM produit p JOIN categorie c ON c.id = p.categorie_id ORDER BY p.nom";
        List<Produit> products = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) products.add(readProduct(rows));
        }
        return products;
    }

    public Produit save(Produit product) throws SQLException {
        boolean insert = product.getId() == null;
        String sql;
        if (insert) {
            sql = "INSERT INTO produit (nom, prix, disponible, categorie_id) VALUES (?, ?, ?, ?) RETURNING id, version";
        } else {
            sql = """
                    UPDATE produit SET nom = ?, prix = ?, disponible = ?, categorie_id = ?, version = version + 1
                    WHERE id = ? AND version = ? RETURNING id, version
                    """;
        }
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, product.getNom());
            statement.setBigDecimal(2, product.getPrix());
            statement.setBoolean(3, product.isDisponible());
            statement.setLong(4, product.getCategorie().getId());
            if (!insert) {
                statement.setLong(5, product.getId());
                statement.setLong(6, product.getVersion());
            }
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) throw new IllegalStateException("Produit modifié entre-temps");
                product.setId(rows.getLong("id"));
                product.setVersion(rows.getLong("version"));
            }
        }
        return product;
    }

    public void saveRecipe(Produit product, Recette recipe) throws SQLException {
        String insert = "INSERT INTO recette (instructions) VALUES (?) RETURNING id";
        try (PreparedStatement statement = connection.prepareStatement(insert)) {
            statement.setString(1, recipe.getInstructions());
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                recipe.setId(rows.getLong("id"));
            }
        }
        String line = "INSERT INTO ligne_recette (recette_id, ingredient_id, quantite) VALUES (?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(line)) {
            for (LigneRecette part : recipe.getLignes()) {
                statement.setLong(1, recipe.getId());
                statement.setLong(2, part.getIngredient().getId());
                statement.setBigDecimal(3, part.getQuantite());
                statement.addBatch();
            }
            statement.executeBatch();
        }

        String update = "UPDATE produit SET recette_id = ?, version = version + 1 WHERE id = ? AND version = ?";
        try (PreparedStatement statement = connection.prepareStatement(update)) {
            statement.setLong(1, recipe.getId());
            statement.setLong(2, product.getId());
            statement.setLong(3, product.getVersion());
            if (statement.executeUpdate() == 0) throw new IllegalStateException("Produit modifié entre-temps");
        }
        // Les lignes de l'ancienne recette sont supprimées par la clé étrangère.
        if (product.getRecette() != null) {
            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM recette WHERE id = ?")) {
                statement.setLong(1, product.getRecette().getId());
                statement.executeUpdate();
            }
        }
        product.setRecette(recipe);
        product.setVersion(product.getVersion() + 1);
    }

    public Menu requireMenu(long id) throws SQLException {
        List<Menu> result = menusBy("m.id = ?", id);
        if (result.isEmpty()) throw new NoSuchElementException();
        return result.getFirst();
    }

    public List<Menu> menus(LocalDate day) throws SQLException {
        return menusBy("m.jour = ?", day);
    }

    private List<Menu> menusBy(String condition, Object value) throws SQLException {
        // Une seule lecture pour conserver les mêmes prix et recettes pendant la commande.
        String sql = """
                SELECT m.id AS menu_id, m.version AS menu_version, m.jour,
                       m.restaurant_id, s.nom AS restaurant, s.adresse,
                """ + PRODUCT_COLUMNS + ", " + RECIPE_COLUMNS + """
                FROM menu m JOIN restaurant s ON s.id = m.restaurant_id
                JOIN menu_produit mp ON mp.menu_id = m.id
                JOIN produit p ON p.id = mp.produit_id
                JOIN categorie c ON c.id = p.categorie_id
                """ + RECIPE_JOINS + " WHERE " + condition + " ORDER BY m.id, p.id, l.id";

        List<Menu> menus = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, value);
            try (ResultSet rows = statement.executeQuery()) {
                boolean hasRow = rows.next();
                while (hasRow) {
                    long menuId = rows.getLong("menu_id");
                    long version = rows.getLong("menu_version");
                    LocalDate day = rows.getObject("jour", LocalDate.class);
                    Restaurant restaurant = new Restaurant(rows.getString("restaurant"), rows.getString("adresse"));
                    restaurant.setId(rows.getLong("restaurant_id"));
                    List<Produit> products = new ArrayList<>();
                    Produit product = null;
                    // Les lignes d'un même menu et d'un même produit sont consécutives.
                    while (hasRow && rows.getLong("menu_id") == menuId) {
                        if (product == null || product.getId() != rows.getLong("id")) {
                            product = readProduct(rows);
                            products.add(product);
                        }
                        readIngredient(product, rows);
                        hasRow = rows.next();
                    }
                    Menu menu = new Menu(day, restaurant, products);
                    menu.setId(menuId);
                    menu.setVersion(version);
                    menus.add(menu);
                }
            }
        }
        return menus;
    }

    public void saveMenu(Menu menu) throws SQLException {
        boolean insert = menu.getId() == null;
        String sql;
        if (insert) {
            sql = "INSERT INTO menu (jour, restaurant_id) VALUES (?, ?) RETURNING id, version";
        } else {
            sql = """
                    UPDATE menu SET jour = ?, restaurant_id = ?, version = version + 1
                    WHERE id = ? AND version = ? RETURNING id, version
                    """;
        }
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, menu.getJour());
            statement.setLong(2, menu.getRestaurant().getId());
            if (!insert) {
                statement.setLong(3, menu.getId());
                statement.setLong(4, menu.getVersion());
            }
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) throw new IllegalStateException("Menu modifié entre-temps");
                menu.setId(rows.getLong("id"));
                menu.setVersion(rows.getLong("version"));
            }
        }
        if (!insert) {
            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM menu_produit WHERE menu_id = ?")) {
                statement.setLong(1, menu.getId());
                statement.executeUpdate();
            }
        }
        String link = "INSERT INTO menu_produit (menu_id, produit_id) VALUES (?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(link)) {
            for (Produit product : menu.getProduits()) {
                statement.setLong(1, menu.getId());
                statement.setLong(2, product.getId());
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    public void deleteMenu(long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM menu WHERE id = ?")) {
            statement.setLong(1, id);
            if (statement.executeUpdate() == 0) throw new NoSuchElementException();
        }
    }
}
