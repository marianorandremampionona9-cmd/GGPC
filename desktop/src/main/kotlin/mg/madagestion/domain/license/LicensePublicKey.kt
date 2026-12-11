package mg.madagestion.domain.license

/**
 * Clé PUBLIQUE de vérification des licences (Ed25519, format X.509 en Base64). Elle n'est pas secrète.
 *
 * À remplir une seule fois : lancez `java tools/KeyGen.java init` (voir LICENCES.md), puis collez ici la ligne
 * « Clé publique » affichée. La clé PRIVÉE créée par la même commande ne doit JAMAIS être mise dans ce dépôt :
 * c'est elle qui permet de fabriquer des clés produit.
 *
 * Tant que cette valeur est vide, le logiciel fonctionne en essai mais ne peut activer aucune clé,
 * et le test LicenseConfigTest fait échouer la compilation pour que cette version ne soit pas publiée par erreur.
 */
const val LICENSE_PUBLIC_KEY_B64 = "MCowBQYDK2VwAyEAK+qlOXCsoJSWXVNboRh5nwj+c8O2mrhxTZKwJGXzlwQ="
