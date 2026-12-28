package com.restocampus.services;

import com.restocampus.database.Transactions;
import com.restocampus.dto.Actor;
import com.restocampus.dto.Inputs.*;
import com.restocampus.dto.Views.*;
import com.restocampus.exceptions.*;
import com.restocampus.models.*;
import com.restocampus.repositories.ProduitRepository;
import com.restocampus.repositories.ReferenceRepository;
import com.restocampus.utils.ViewsMapper;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import static com.restocampus.enums.Role.*;
import static com.restocampus.utils.Check.*;

public class CatalogService {
    private final Transactions transactions;
    private final Clock clock;

    public CatalogService(Transactions transactions, Clock clock) {
        this.transactions = transactions;
        this.clock = clock;
    }

    public List<Ref> refs(Actor actor, Class<? extends Reference> type) {
        if (type == Fournisseur.class) actor.require(MANAGER);
        return transactions.run(connection -> new ReferenceRepository(connection).findAll(type)
                .stream().map(CatalogService::view).toList());
    }

    private static Ref view(Reference reference) {
        String detail = "";
        if (reference instanceof Restaurant restaurant) detail = restaurant.getAdresse();
        if (reference instanceof Fournisseur supplier) detail = supplier.getContact();
        if (reference instanceof Ingredient ingredient) detail = ingredient.getUnite();
        return new Ref(reference.getId(), reference.getNom(), detail);
    }

    public Ref saveRef(Actor actor, Class<? extends Reference> type, Long id, ReferenceData data) {
        actor.require(MANAGER);
        that(data != null);
        String name = text(data.nom());
        return transactions.run(connection -> {
            ReferenceRepository references = new ReferenceRepository(connection);
            Reference reference;
            if (id == null) {
                if (type == Restaurant.class) reference = new Restaurant(name, text(data.detail()));
                else if (type == Fournisseur.class) reference = new Fournisseur(name, text(data.detail()));
                else if (type == Categorie.class) reference = new Categorie(name);
                else throw new ValidationException();
                references.save(reference);
            } else {
                reference = references.require(type, id);
                reference.renommer(name);
                if (reference instanceof Restaurant restaurant) restaurant.setAdresse(text(data.detail()));
                if (reference instanceof Fournisseur supplier) supplier.setContact(text(data.detail()));
                references.update(reference);
            }
            return view(reference);
        });
    }

    public void delete(Actor actor, Class<?> type, long id) {
        if (type == Menu.class) actor.require(MANAGER, CHEF);
        else actor.require(MANAGER);

        transactions.run(connection -> {
            ProduitRepository products = new ProduitRepository(connection);
            if (type == Produit.class) {
                // On conserve les produits liés à l'historique des commandes.
                Produit product = product(products, id);
                product.retirer();
                products.save(product);
            } else if (type == Menu.class) {
                products.deleteMenu(id);
            } else {
                new ReferenceRepository(connection).delete(type, id);
            }
            return null;
        });
    }

    private Produit product(ProduitRepository products, long id) throws SQLException {
        return products.findById(id).orElseThrow(ProduitIntrouvableException::new);
    }

    public static void validate(ProductData data) {
        that(data != null);
        text(data.nom());
        amount(data.prix(), 2, false);
        that(data.categorieId() > 0);
    }

    public static Produit create(Connection connection, ProductData data) throws SQLException {
        validate(data);
        Categorie category = new ReferenceRepository(connection).require(Categorie.class, data.categorieId());
        Produit product = new Produit(data.nom(), data.prix(), category);
        if (Boolean.FALSE.equals(data.disponible())) product.retirer();
        return new ProduitRepository(connection).save(product);
    }

    public Product saveProduct(Actor actor, Long id, ProductData data) {
        actor.require(MANAGER);
        return transactions.run(connection -> {
            if (id == null) return ViewsMapper.product(create(connection, data));

            validate(data);
            ProduitRepository products = new ProduitRepository(connection);
            Produit product = product(products, id);
            Categorie category = new ReferenceRepository(connection).require(Categorie.class, data.categorieId());
            boolean available = data.disponible() == null ? product.isDisponible() : data.disponible();
            product.modifier(data.nom(), data.prix(), category, available);
            return ViewsMapper.product(products.save(product));
        });
    }

    public Recipe recipe(Actor actor, long productId) {
        actor.require(CHEF, CUISINIER, MANAGER);
        return transactions.run(connection -> {
            Produit product = product(new ProduitRepository(connection), productId);
            if (product.getRecette() == null) throw new NoSuchElementException();
            return ViewsMapper.recipe(product.getRecette());
        });
    }

    public Recipe recipe(Actor actor, long productId, RecipeData data) {
        actor.require(CHEF, MANAGER);
        that(data != null);
        that(data.ingredients() != null && !data.ingredients().isEmpty() && data.ingredients().size() <= 100);
        return transactions.run(connection -> {
            ProduitRepository products = new ProduitRepository(connection);
            Produit product = product(products, productId);
            Recette recipe = new Recette(text(data.instructions(), 2000));
            Map<Long, Ingredient> ingredients = new HashMap<>();
            for (Ingredient ingredient : new ReferenceRepository(connection).findAll(Ingredient.class)) {
                ingredients.put(ingredient.getId(), ingredient);
            }
            for (Component part : data.ingredients()) {
                that(part != null);
                Ingredient ingredient = ingredients.get(part.ingredientId());
                if (ingredient == null) throw new NoSuchElementException();
                recipe.ajouter(ingredient, amount(part.quantite(), 3, false));
            }
            products.saveRecipe(product, recipe);
            return ViewsMapper.recipe(recipe);
        });
    }

    private DailyMenu menu(Menu menu, boolean staff) {
        List<Product> products = menu.getProduits().stream()
                .filter(product -> staff || product.isDisponible())
                .map(ViewsMapper::product).toList();
        Restaurant restaurant = menu.getRestaurant();
        return new DailyMenu(menu.getId(), menu.getJour().toString(), restaurant.getId(), restaurant.getNom(), products);
    }

    public List<DailyMenu> menus(Actor actor, LocalDate day) {
        boolean staff = actor.role() != CLIENT;
        return transactions.run(connection -> new ProduitRepository(connection).menus(day)
                .stream().map(item -> menu(item, staff)).toList());
    }

    public DailyMenu saveMenu(Actor actor, Long id, MenuData data) {
        actor.require(MANAGER, CHEF);
        that(data != null);
        LocalDate day = LocalDate.parse(text(data.jour()));
        that(!day.isBefore(LocalDate.now(clock)));
        that(data.produitIds() != null && !data.produitIds().isEmpty() && data.produitIds().size() <= 200);
        that(data.produitIds().stream().allMatch(productId -> productId != null && productId > 0));

        return transactions.run(connection -> {
            Restaurant restaurant = new ReferenceRepository(connection).require(Restaurant.class, data.restaurantId());
            ProduitRepository products = new ProduitRepository(connection);
            Map<Long, Produit> catalog = new HashMap<>();
            for (Produit product : products.findAll()) {
                catalog.put(product.getId(), product);
            }
            List<Produit> selection = new ArrayList<>();
            for (long productId : data.produitIds()) {
                Produit product = catalog.get(productId);
                if (product == null) throw new ProduitIntrouvableException();
                selection.add(product);
            }
            Menu menu;
            if (id == null) {
                menu = new Menu(day, restaurant, selection);
            } else {
                menu = products.requireMenu(id);
                menu.modifier(day, restaurant, selection);
            }
            products.saveMenu(menu);
            return menu(menu, true);
        });
    }
}
