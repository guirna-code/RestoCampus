package com.restocampus.models;

import java.time.LocalDate;
import java.util.*;

public class Menu extends Entite {
    private LocalDate jour;
    private Restaurant restaurant;
    private List<Produit> produits = new ArrayList<>();

    public Menu() {}
    public Menu(LocalDate jour, Restaurant restaurant, List<Produit> produits) {
        modifier(jour, restaurant, produits);
    }
    public void modifier(LocalDate jour, Restaurant restaurant, List<Produit> produits) {
        if (produits.isEmpty()) throw new IllegalArgumentException("Menu vide");
        this.jour = jour;
        this.restaurant = restaurant;
        this.produits.clear();
        this.produits.addAll(produits.stream().distinct().toList());
    }
    public LocalDate getJour() { return jour; }
    public Restaurant getRestaurant() { return restaurant; }
    public List<Produit> getProduits() { return Collections.unmodifiableList(produits); }
}
