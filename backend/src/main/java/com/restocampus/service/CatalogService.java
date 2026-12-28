package com.restocampus.service;

import com.restocampus.dao.*;
import com.restocampus.dto.Inputs.*;
import com.restocampus.dto.Views.*;
import com.restocampus.exception.*;
import com.restocampus.mapper.ViewsMapper;
import com.restocampus.model.*;
import com.restocampus.security.Actor;
import org.hibernate.Session;
import java.time.*;
import java.util.*;
import static com.restocampus.util.Check.*;
import static com.restocampus.enums.Role.*;

public final class CatalogService {
    private final Transactions tx;
    private final Clock clock;
    public CatalogService(Transactions tx, Clock clock) { this.tx = tx; this.clock = clock; }

    public List<Ref> refs(Class<? extends Reference> type) {
        return tx.run(s -> new ReferenceDAO(s).of(type).findAll().stream().map(CatalogService::view).toList());
    }
    private static Ref view(Reference ref) {
        return new Ref(ref.getId(), ref.getNom(), switch (ref) {
            case Restaurant r -> r.getAdresse();
            case Fournisseur f -> f.getContact();
            case Ingredient i -> i.getUnite();
            default -> "";
        });
    }
    public Ref saveRef(Actor actor, Class<? extends Reference> type, Long id, ReferenceData data) {
        actor.require(MANAGER);
        String name = text(data.nom());
        return tx.run(s -> {
            var dao = new ReferenceDAO(s).of(type);
            Reference ref;
            if (id != null) {
                ref = dao.require(id);
                ref.renommer(name);
                if (ref instanceof Restaurant r) r.setAdresse(text(data.detail()));
                if (ref instanceof Fournisseur f) f.setContact(text(data.detail()));
            } else {
                if (type == Restaurant.class) ref = new Restaurant(name, text(data.detail()));
                else if (type == Fournisseur.class) ref = new Fournisseur(name, text(data.detail()));
                else if (type == Categorie.class) ref = new Categorie(name);
                else throw new ValidationException();
                s.persist(ref);
            }
            return view(ref);
        });
    }
    public void delete(Actor actor, Class<?> type, long id) {
        if (type == Menu.class) actor.require(MANAGER, CHEF);
        else actor.require(MANAGER);
        tx.run(s -> {
            if (type == Produit.class) product(s, id).retirer();
            else new ReferenceDAO(s).of(type).delete(id);
            return null;
        });
    }

    static Produit product(Session s, long id) {
        return new ProduitDAO(s).findById(id).orElseThrow(ProduitIntrouvableException::new);
    }

    public static void validate(ProductData d) {
        text(d.nom());
        amount(d.prix(), 2, false);
        that(d.categorieId() > 0);
    }
    public static Produit create(Session s, ProductData d) {
        validate(d);
        var c = new ReferenceDAO(s).of(Categorie.class).require(d.categorieId());
        var p = new Produit(d.nom(), d.prix(), c);
        if (Boolean.FALSE.equals(d.disponible())) p.retirer();
        return new ProduitDAO(s).save(p);
    }
    public Product saveProduct(Actor actor, Long id, ProductData d) {
        actor.require(MANAGER);
        validate(d);
        return tx.run(s -> {
            if (id == null) return ViewsMapper.product(create(s, d));
            var p = product(s, id);
            var c = new ReferenceDAO(s).of(Categorie.class).require(d.categorieId());
            p.modifier(d.nom(), d.prix(), c, d.disponible() == null ? p.isDisponible() : d.disponible());
            return ViewsMapper.product(p);
        });
    }

    public Recipe recipe(Actor actor, long product) {
        actor.require(CHEF, CUISINIER, MANAGER);
        return tx.run(s -> ViewsMapper.recipe(Optional.ofNullable(product(s, product).getRecette())
                .orElseThrow(NoSuchElementException::new)));
    }
    public Recipe recipe(Actor actor, long product, RecipeData d) {
        actor.require(CHEF, MANAGER);
        that(d.ingredients() != null && !d.ingredients().isEmpty() && d.ingredients().size() <= 100);
        return tx.run(s -> {
            var r = new Recette(text(d.instructions(), 2000));
            var dao = new ReferenceDAO(s).of(Ingredient.class);
            for (var part : d.ingredients()) {
                that(part != null);
                r.ajouter(dao.require(part.ingredientId()), amount(part.quantite(), 3, false));
            }
            product(s, product).setRecette(r);
            return ViewsMapper.recipe(r);
        });
    }
    private DailyMenu menu(Menu m, boolean staff) {
        return new DailyMenu(m.getId(), m.getJour().toString(), m.getRestaurant().getId(),
                m.getRestaurant().getNom(), m.getProduits().stream()
                .filter(p -> staff || p.isDisponible()).map(ViewsMapper::product).toList());
    }
    public List<DailyMenu> menus(Actor actor, LocalDate day) {
        return tx.run(s -> new ProduitDAO(s).menus(day).stream().map(m -> menu(m, actor.role()!=CLIENT)).toList());
    }
    public DailyMenu saveMenu(Actor actor, Long id, MenuData d) {
        actor.require(MANAGER, CHEF);
        var date = LocalDate.parse(text(d.jour()));
        that(!date.isBefore(LocalDate.now(clock)) && d.produitIds() != null && !d.produitIds().isEmpty()
                && d.produitIds().size() <= 200 && d.produitIds().stream().allMatch(i -> i != null && i > 0));
        return tx.run(s -> {
            var dao = new ReferenceDAO(s);
            var r = dao.of(Restaurant.class).require(d.restaurantId());
            List<Produit> products = d.produitIds().stream().distinct().map(i -> product(s, i)).toList();
            var menus = dao.of(Menu.class);
            var m = id == null ? menus.save(new Menu(date, r, products)) : menus.require(id);
            if (id != null) m.modifier(date, r, products);
            return menu(m, true);
        });
    }
}
