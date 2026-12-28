package com.restocampus.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.*;

@Entity @Table(name="menu")
public class Menu extends Entite {
    @Column(nullable=false) private LocalDate jour;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="restaurant_id")
    private Restaurant restaurant;
    @ManyToMany
    @JoinTable(name="menu_produit", joinColumns=@JoinColumn(name="menu_id"),
               inverseJoinColumns=@JoinColumn(name="produit_id"))
    private List<Produit> produits = new ArrayList<>();

    protected Menu() {}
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
