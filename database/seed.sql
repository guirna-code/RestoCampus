BEGIN;

-- 1. Restaurants
INSERT INTO restaurant (nom, adresse)
VALUES ('Le Patio', 'Campus central, Casablanca')
    ON CONFLICT (nom) DO NOTHING;

-- 2. Categories
INSERT INTO categorie (nom)
VALUES ('Plats'), ('Salades'), ('Boissons')
    ON CONFLICT (nom) DO NOTHING;

-- 3. Fournisseurs
INSERT INTO fournisseur (nom, contact)
VALUES ('Ferme du campus', 'livraisons@example.org')
    ON CONFLICT (nom) DO NOTHING;

-- 4. Ingredients
INSERT INTO ingredient (nom, unite)
VALUES
    ('Semoule', 'g'),
    ('Courgette', 'g'),
    ('Pois chiches', 'g'),
    ('Tomate', 'g'),
    ('Orange', 'pièce')
    ON CONFLICT (nom) DO NOTHING;

-- 5. Stock et mouvements de stock
WITH ouverture(nom, quantite, seuil) AS (
    VALUES
        ('Semoule', 15000, 2500),
        ('Courgette', 10000, 1500),
        ('Pois chiches', 12000, 2000),
        ('Tomate', 9000, 1500),
        ('Orange', 30, 30)
),
     nouveaux AS (
INSERT INTO stock (ingredient_id, quantite, seuil)
SELECT i.id, o.quantite, o.seuil
FROM ouverture o
         JOIN ingredient i ON i.nom = o.nom
ORDER BY i.id
    ON CONFLICT (ingredient_id) DO NOTHING
    RETURNING id, quantite
)
INSERT INTO mouvement_stock (
    stock_id,
    fournisseur_id,
    delta,
    type,
    created_at
)
SELECT n.id, f.id, n.quantite, 'ENTREE', CURRENT_TIMESTAMP
FROM nouveaux n
         CROSS JOIN fournisseur f
WHERE f.nom = 'Ferme du campus';

-- 6. Recettes et produits
WITH catalogue(nom, prix, categorie, instructions) AS (
    VALUES
        ('Couscous aux légumes', 18.00, 'Plats',
         'Cuire la semoule et ajouter les légumes.'),
        ('Salade de pois chiches', 9.50, 'Salades',
         'Mélanger les pois chiches et les tomates.'),
        ('Jus d''orange frais', 6.00, 'Boissons',
         'Presser les oranges.')
),
     nouvelles AS (
INSERT INTO recette (instructions)
SELECT c.instructions
FROM catalogue c
WHERE NOT EXISTS (
    SELECT 1
    FROM produit p
    WHERE p.nom = c.nom
)
    RETURNING id, instructions
)
INSERT INTO produit (nom, prix, categorie_id, recette_id)
SELECT c.nom, c.prix, cat.id, n.id
FROM catalogue c
         JOIN nouvelles n ON n.instructions = c.instructions
         JOIN categorie cat ON cat.nom = c.categorie;

-- 7. Lignes des recettes
WITH portions(produit, ingredient, quantite) AS (
    VALUES
        ('Couscous aux légumes', 'Semoule', 125),
        ('Couscous aux légumes', 'Courgette', 100),
        ('Couscous aux légumes', 'Pois chiches', 60),
        ('Salade de pois chiches', 'Pois chiches', 125),
        ('Salade de pois chiches', 'Tomate', 100),
        ('Jus d''orange frais', 'Orange', 3)
)
INSERT INTO ligne_recette (
    recette_id,
    ingredient_id,
    quantite
)
SELECT p.recette_id, i.id, x.quantite
FROM portions x
         JOIN produit p ON p.nom = x.produit
         JOIN ingredient i ON i.nom = x.ingredient
WHERE p.recette_id IS NOT NULL
    ON CONFLICT (recette_id, ingredient_id) DO NOTHING;

-- 8. Menu du jour
INSERT INTO menu (jour, restaurant_id)
SELECT CURRENT_DATE, id
FROM restaurant
WHERE nom = 'Le Patio'
    ON CONFLICT (jour, restaurant_id) DO NOTHING;

-- 9. Association des produits au menu
INSERT INTO menu_produit (menu_id, produit_id)
SELECT m.id, p.id
FROM menu m
         JOIN restaurant r ON r.id = m.restaurant_id
         CROSS JOIN produit p
WHERE r.nom = 'Le Patio'
  AND m.jour = CURRENT_DATE
  AND p.nom IN (
                'Couscous aux légumes',
                'Salade de pois chiches',
                'Jus d''orange frais'
    )
    ON CONFLICT DO NOTHING;

COMMIT;