import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Base64;

/**
 * Générateur de clés produit MadaGestion (outil du vendeur, jamais distribué aux clients).
 * Lancement (Java 17 ou plus, rien à installer) :
 *   java KeyGen.java init
 *   java KeyGen.java issue --machine XXXX-XXXX-XXXX-XXXX --plan annuel --name "Client SARL"   (liée à un ordinateur)
 *   java KeyGen.java issue --nif 1234567890 --plan annuel --name "Client SARL"                   (liée au NIF de l'entreprise)
 *   java KeyGen.java issue --machine XXXX-XXXX-XXXX-XXXX --plan mensuel|semestriel|annuel|vie
 *   java KeyGen.java issue --machine XXXX-XXXX-XXXX-XXXX --plan annuel --from 2027-03-01   (renouvellement : part de l'ancienne échéance)
 *   java KeyGen.java issue --machine XXXX-XXXX-XXXX-XXXX --days 45
 *   java KeyGen.java issue --any-pc --until 2027-12-31
 *   java KeyGen.java check CLE
 * Options communes : --dir DOSSIER (par défaut : MadaGestion-licences dans votre dossier personnel).
 *
 * Le format doit rester identique à LicenseCodec.kt (voir son commentaire).
 */
public class KeyGen {
    static final LocalDate EPOCH = LocalDate.of(2020, 1, 1);
    static final byte[] DOMAIN = "MadaGestion-PC-license-v1".getBytes(StandardCharsets.UTF_8);
    static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    static final int PAYLOAD = 16, SIGNATURE = 64, MACHINE = 10;

    public static void main(String[] args) throws Exception {
        if (args.length == 0) { usage(); return; }
        Path dir = Paths.get(System.getProperty("user.home"), "MadaGestion-licences");
        for (int i = 0; i < args.length - 1; i++) if (args[i].equals("--dir")) dir = Paths.get(args[i + 1]);
        switch (args[0]) {
            case "init" -> init(dir);
            case "issue" -> issue(dir, args);
            case "check" -> check(dir, args);
            default -> usage();
        }
    }

    static void usage() {
        System.out.println("Commandes : init | issue | check   (voir le commentaire en tête du fichier et LICENCES.md)");
    }

    // ---------- init ----------

    static void init(Path dir) throws Exception {
        Files.createDirectories(dir);
        Path priv = dir.resolve("private.key");
        if (Files.exists(priv)) {
            System.out.println("Une clé privée existe déjà : " + priv);
            System.out.println("Elle n'est PAS remplacée (ça rendrait invalides toutes les clés déjà vendues).");
            System.out.println("Clé publique correspondante : " + b64(loadPublic(dir).getEncoded()));
            return;
        }
        KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        Files.writeString(priv, b64(pair.getPrivate().getEncoded()) + "\n", StandardOpenOption.CREATE_NEW);
        Files.writeString(dir.resolve("public.key"), b64(pair.getPublic().getEncoded()) + "\n");
        System.out.println("Clé privée créée : " + priv);
        System.out.println("  -> GARDEZ-LA SECRÈTE et faites-en une copie de sauvegarde (clé USB). Ne la mettez jamais sur GitHub.");
        System.out.println("  -> Si vous la perdez, vous ne pourrez plus émettre de clés valides pour les logiciels déjà distribués.");
        System.out.println();
        System.out.println("Clé publique (à coller dans LicensePublicKey.kt, entre les guillemets) :");
        System.out.println(b64(pair.getPublic().getEncoded()));
    }

    // ---------- issue ----------

    static void issue(Path dir, String[] a) throws Exception {
        String machine = null, nif = null, name = "", until = null, days = null, plan = null, from = null;
        boolean anyPc = false, lifetime = false;
        for (int i = 1; i < a.length; i++) {
            switch (a[i]) {
                case "--machine" -> machine = a[++i];
                case "--nif" -> nif = a[++i];
                case "--any-pc" -> anyPc = true;
                case "--days" -> days = a[++i];
                case "--until" -> until = a[++i];
                case "--lifetime" -> lifetime = true;
                case "--plan" -> plan = a[++i].toLowerCase();
                case "--from" -> from = a[++i];
                case "--name" -> name = a[++i];
                case "--dir" -> i++;
                default -> fail("Option inconnue : " + a[i]);
            }
        }
        int bindings = (machine != null ? 1 : 0) + (nif != null ? 1 : 0) + (anyPc ? 1 : 0);
        if (bindings != 1) fail("Indiquez une seule liaison : --machine CODE (un ordinateur), --nif NIF (une entreprise) ou --any-pc (valable partout).");
        if (plan != null && plan.equals("vie")) { lifetime = true; plan = null; }
        if (plan != null && !(plan.equals("mensuel") || plan.equals("semestriel") || plan.equals("annuel"))) {
            fail("Formule inconnue : " + plan + ". Choisissez mensuel, semestriel, annuel ou vie.");
        }
        int durations = (days != null ? 1 : 0) + (until != null ? 1 : 0) + (lifetime ? 1 : 0) + (plan != null ? 1 : 0);
        if (durations != 1) fail("Indiquez une seule durée : --plan mensuel|semestriel|annuel|vie, --days N, --until AAAA-MM-JJ ou --lifetime.");

        LocalDate today = LocalDate.now();
        // Renouvellement avant l'échéance : --from AAAA-MM-JJ (ancienne échéance) évite de faire perdre des jours au client.
        LocalDate base = from != null ? LocalDate.parse(from) : today;
        if (base.isBefore(today)) base = today;
        LocalDate expires = null;
        if (days != null) expires = base.plusDays(Long.parseLong(days));
        if (until != null) expires = LocalDate.parse(until);
        if (plan != null) expires = plan.equals("mensuel") ? base.plusMonths(1) : plan.equals("semestriel") ? base.plusMonths(6) : base.plusYears(1);
        if (expires != null && !expires.isAfter(today)) fail("La date d'expiration doit être dans le futur.");

        byte[] payload = new byte[PAYLOAD];
        payload[0] = 1;            // version
        int bindType = machine != null ? 1 : nif != null ? 2 : 0;   // 0 libre, 1 ordinateur, 2 entreprise (NIF)
        payload[1] = (byte) ((bindType << 4) | 1);                   // type de liaison + formule PRO (1)
        int exp = expires == null ? 0 : (int) ChronoUnit.DAYS.between(EPOCH, expires);
        int iss = (int) ChronoUnit.DAYS.between(EPOCH, today);
        if (exp < 0 || exp > 0xFFFF || iss < 0 || iss > 0xFFFF) fail("Date hors des limites gérées (2020 à 2199).");
        payload[2] = (byte) (exp >> 8); payload[3] = (byte) exp;
        payload[4] = (byte) (iss >> 8); payload[5] = (byte) iss;
        String shownMachine = "libre (tout ordinateur, toute entreprise)";
        if (machine != null) {
            String norm = normalize(machine);
            byte[] m = base32Decode(norm);
            if (norm.length() != 16 || m == null || m.length < MACHINE) fail("Code ordinateur invalide : il doit ressembler à XXXX-XXXX-XXXX-XXXX (16 caractères).");
            System.arraycopy(m, 0, payload, 6, MACHINE);
            shownMachine = "ordinateur " + group(norm, 4);
        }
        if (nif != null) {
            String n = normalizeNif(nif);
            if (n.isEmpty()) fail("NIF vide : indiquez le NIF de l'entreprise tel qu'il est saisi dans Paramètres > Entreprise.");
            byte[] h = sha256("MadaGestion-company-v1|" + n);
            System.arraycopy(h, 0, payload, 6, MACHINE);
            shownMachine = "entreprise NIF " + n + " (empreinte " + group(base32Encode(java.util.Arrays.copyOf(h, MACHINE)), 4) + ")";
        }

        Signature sig = Signature.getInstance("Ed25519");
        sig.initSign(loadPrivate(dir));
        sig.update(concat(DOMAIN, payload));
        String key = group(base32Encode(concat(payload, sig.sign())), 8);

        String shownExpiry = expires == null ? "à vie" : expires.toString();
        System.out.println("Client       : " + (name.isEmpty() ? "(sans nom)" : name));
        System.out.println("Liée à       : " + shownMachine);
        System.out.println("Valable      : " + shownExpiry);
        System.out.println();
        System.out.println("CLÉ PRODUIT (à envoyer au client) :");
        System.out.println(key);

        Path log = dir.resolve("licences-emises.csv");
        String line = String.join(";", today.toString(), csv(name), shownMachine, shownExpiry, key) + "\n";
        if (!Files.exists(log)) Files.writeString(log, "date;client;ordinateur;validite;cle\n");
        Files.writeString(log, line, StandardOpenOption.APPEND);
        System.out.println();
        System.out.println("(enregistrée dans " + log + ")");
    }

    // ---------- check ----------

    static void check(Path dir, String[] a) throws Exception {
        if (a.length < 2) fail("Indiquez la clé à vérifier : java KeyGen.java check CLE");
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < a.length; i++) if (a[i].equals("--dir")) i++; else sb.append(a[i]);
        byte[] raw = base32Decode(normalize(sb.toString()));
        if (raw == null || raw.length != PAYLOAD + SIGNATURE) fail("Clé incomplète ou mal recopiée.");
        byte[] payload = java.util.Arrays.copyOfRange(raw, 0, PAYLOAD);
        byte[] signature = java.util.Arrays.copyOfRange(raw, PAYLOAD, raw.length);
        Signature s = Signature.getInstance("Ed25519");
        s.initVerify(loadPublic(dir));
        s.update(concat(DOMAIN, payload));
        if (!s.verify(signature)) fail("Signature INVALIDE : cette clé n'a pas été émise avec votre clé privée.");
        int exp = ((payload[2] & 0xFF) << 8) | (payload[3] & 0xFF);
        int iss = ((payload[4] & 0xFF) << 8) | (payload[5] & 0xFF);
        byte[] m = java.util.Arrays.copyOfRange(payload, 6, PAYLOAD);
        int type = (payload[1] & 0xFF) >> 4;
        System.out.println("Signature valide.");
        System.out.println("Émise le    : " + EPOCH.plusDays(iss));
        System.out.println("Valable     : " + (exp == 0 ? "à vie" : "jusqu'au " + EPOCH.plusDays(exp)));
        System.out.println("Liée à      : " + (type == 0 ? "libre" : (type == 1 ? "ordinateur " : "entreprise, empreinte du NIF ") + group(base32Encode(m), 4)));
    }

    // ---------- outils ----------

    static PrivateKey loadPrivate(Path dir) throws Exception {
        Path f = dir.resolve("private.key");
        if (!Files.exists(f)) fail("Clé privée introuvable (" + f + "). Lancez d'abord : java KeyGen.java init");
        byte[] der = Base64.getDecoder().decode(Files.readString(f).trim());
        return KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(der));
    }

    static PublicKey loadPublic(Path dir) throws Exception {
        Path f = dir.resolve("public.key");
        if (!Files.exists(f)) fail("Clé publique introuvable (" + f + ").");
        byte[] der = Base64.getDecoder().decode(Files.readString(f).trim());
        return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(der));
    }

    /** NIF comparable : majuscules, lettres et chiffres seulement. Doit rester identique à LicenseCodec.normalizeNif. */
    static String normalizeNif(String nif) {
        StringBuilder sb = new StringBuilder();
        for (char c : nif.toUpperCase(java.util.Locale.ROOT).toCharArray()) if ((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')) sb.append(c);
        return sb.toString();
    }

    static byte[] sha256(String text) throws Exception {
        return java.security.MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
    }

    static String b64(byte[] d) { return Base64.getEncoder().encodeToString(d); }
    static String csv(String s) { return s.replace(";", ",").replace("\n", " "); }
    static byte[] concat(byte[] x, byte[] y) {
        byte[] r = new byte[x.length + y.length];
        System.arraycopy(x, 0, r, 0, x.length);
        System.arraycopy(y, 0, r, x.length, y.length);
        return r;
    }
    static void fail(String message) { System.err.println("Erreur : " + message); System.exit(1); }

    static String normalize(String text) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toUpperCase().toCharArray()) {
            if (c == '0') c = 'O'; else if (c == '1') c = 'I'; else if (c == '8') c = 'B';
            if (ALPHABET.indexOf(c) >= 0) sb.append(c);
        }
        return sb.toString();
    }

    static String group(String t, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < t.length(); i += n) {
            if (i > 0) sb.append('-');
            sb.append(t, i, Math.min(t.length(), i + n));
        }
        return sb.toString();
    }

    static String base32Encode(byte[] data) {
        StringBuilder out = new StringBuilder();
        int buffer = 0, bits = 0;
        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xFF);
            bits += 8;
            while (bits >= 5) { out.append(ALPHABET.charAt((buffer >> (bits - 5)) & 31)); bits -= 5; }
            buffer &= (1 << bits) - 1;
        }
        if (bits > 0) out.append(ALPHABET.charAt((buffer << (5 - bits)) & 31));
        return out.toString();
    }

    static byte[] base32Decode(String text) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int buffer = 0, bits = 0;
        for (char c : text.toCharArray()) {
            int v = ALPHABET.indexOf(c);
            if (v < 0) return null;
            buffer = (buffer << 5) | v;
            bits += 5;
            if (bits >= 8) { out.write((buffer >> (bits - 8)) & 0xFF); bits -= 8; }
            buffer &= (1 << bits) - 1;
        }
        return out.toByteArray();
    }
}
