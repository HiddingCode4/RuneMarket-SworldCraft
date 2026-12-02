# SworldCraft — RuneMarket 0.1.2

Minecraft Java 26.3 · NeoForge 26.3.0.102 · Java 25 · RunePurse 0.1.1

Place RuneMarket et RunePurse dans le dossier `mods` du client et du serveur. En solo, le dossier du client suffit. La commande `/market` ouvre le Marché runique.

- **Acheter** affiche les lots des joueurs. Recherche par objet ou vendeur, trie par prix unitaire et défile à la molette ou via la barre latérale. Survole un lot pour voir ses détails.
- **Vendre** permet de choisir dans les 36 cases de l’inventaire et de saisir une quantité et un prix unitaire. Le marché conserve les composants de l’objet.
- **Mes annonces** permet d’annuler une annonce et de récupérer l’invendu dans **Retraits**.
- **Retraits** contient les achats, les invendus et les recettes des ventes. **Encaisser les recettes** transfère le montant dans ton portefeuille RunePurse, même si tu étais hors ligne pendant la vente.
- **Historique** affiche tes transactions, filtrables par achat ou vente. L’achat est débité du portefeuille RunePurse à la confirmation.

## Reproduire un échange de test

1. Un opérateur donne des pièces à l’acheteur avec `/give <acheteur> runepurse:rune_coin 64`. L’acheteur les dépose par clic droit et contrôle le solde via `/money`.
2. Un autre joueur publie un lot de 8 lingots à 3 runes l’unité.
3. L’acheteur achète le lot, vérifie le débit de 24 runes et récupère les lingots dans **Retraits**.
4. Le vendeur encaisse les 24 runes dans **Retraits**. Les deux joueurs retrouvent l’échange dans l’historique.
5. Redémarre le monde pour vérifier que les offres, l’historique et les retraits restants sont conservés.

Compile les sources avec `gradlew.bat build` sous Windows ou `./gradlew build` sous Linux avec Java 25. Le JAR apparaît dans `build/libs`.

## Ouvrir le projet dans VS Code

Décompresse l’archive et ouvre le dossier `RuneMarket` dans VS Code. Configure
le JDK 25 dans `JAVA_HOME` avant d’ouvrir le terminal. Sous Windows, lance
`.\gradlew.bat build` depuis la racine du projet.

Pour lancer Minecraft directement depuis les sources, place
`runepurse-0.1.1.jar` dans `run/mods`, puis lance `.\gradlew.bat runClient`.
Le dossier `run` sert uniquement aux essais depuis Gradle.
