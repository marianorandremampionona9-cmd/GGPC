package mg.madagestion.domain.license

import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Base64

/** À quoi la clé est liée : rien (valable partout), un ordinateur, ou une entreprise (par son NIF). */
enum class BindType(val id: Int) {
    ANY(0), MACHINE(1), COMPANY(2);

    companion object {
        fun of(id: Int): BindType? = values().firstOrNull { it.id == id }
    }
}

/** Contenu d'une clé produit dont la signature a été vérifiée. */
data class LicenseData(
    val plan: Int,
    /** Dernier jour de validité ; null = licence à vie. */
    val expires: LocalDate?,
    val issued: LocalDate,
    val bindType: BindType,
    /** Empreinte XXXX-XXXX-XXXX-XXXX de l'ordinateur ou du NIF auquel la clé est liée ; null si la clé est libre. */
    val bindCode: String?
)

/** Résultat de la lecture d'une clé saisie par l'utilisateur. */
sealed interface LicenseParse {
    data class Ok(val data: LicenseData) : LicenseParse
    data class Bad(val reason: String) : LicenseParse
}

/**
 * Format de la clé produit (hors ligne, aucune connexion nécessaire) :
 *   clé = Base32( charge utile 16 octets + signature Ed25519 64 octets ), affichée par groupes de 8 caractères.
 * Charge utile : version (1) · type de liaison (4 bits de poids fort : 0 libre, 1 ordinateur, 2 entreprise/NIF)
 *   et formule (4 bits de poids faible) (1) · expiration en jours depuis le 01/01/2020, 0 = à vie (2) ·
 *   date d'émission (2) · empreinte de l'ordinateur ou du NIF (10 ; tout à zéro si libre).
 * La signature couvre « MadaGestion-PC-license-v1 » + la charge utile ; seule la clé privée du vendeur peut la produire.
 * Le même format est produit par l'outil tools/KeyGen.java : ne le modifiez pas d'un côté seulement.
 */
object LicenseCodec {
    const val VERSION = 1
    const val PLAN_PRO = 1
    const val PAYLOAD_SIZE = 16
    const val SIGNATURE_SIZE = 64
    const val MACHINE_SIZE = 10

    private val EPOCH: LocalDate = LocalDate.of(2020, 1, 1)
    private val DOMAIN = "MadaGestion-PC-license-v1".toByteArray(Charsets.UTF_8)
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    // ---------- Base32 ----------

    fun base32Encode(data: ByteArray): String {
        val out = StringBuilder()
        var buffer = 0
        var bits = 0
        for (b in data) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bits += 8
            while (bits >= 5) {
                out.append(ALPHABET[(buffer shr (bits - 5)) and 31])
                bits -= 5
            }
            buffer = buffer and ((1 shl bits) - 1)
        }
        if (bits > 0) out.append(ALPHABET[(buffer shl (5 - bits)) and 31])
        return out.toString()
    }

    /** Décode un texte Base32 déjà normalisé ; null si un caractère n'est pas valide. */
    fun base32Decode(text: String): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        var buffer = 0
        var bits = 0
        for (ch in text) {
            val v = ALPHABET.indexOf(ch)
            if (v < 0) return null
            buffer = (buffer shl 5) or v
            bits += 5
            if (bits >= 8) {
                out.write((buffer shr (bits - 8)) and 0xFF)
                bits -= 8
            }
            buffer = buffer and ((1 shl bits) - 1)
        }
        return out.toByteArray()
    }

    /**
     * Rend la saisie tolérante : majuscules, tirets, espaces et sauts de ligne ignorés,
     * et les chiffres 0, 1 et 8 (absents de l'alphabet) lus comme O, I et B.
     */
    fun normalize(text: String): String =
        text.uppercase().map { c ->
            when (c) { '0' -> 'O'; '1' -> 'I'; '8' -> 'B'; else -> c }
        }.filter { it in ALPHABET }.joinToString("")

    fun group(text: String, size: Int): String = text.chunked(size).joinToString("-")

    // ---------- Codes de liaison ----------

    private fun shortCode(seed: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        return group(base32Encode(digest.copyOf(MACHINE_SIZE)), 4)
    }

    /** NIF comparable : majuscules, uniquement lettres et chiffres (espaces, points et tirets ignorés). */
    fun normalizeNif(nif: String): String = nif.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }

    /** Empreinte du NIF d'une entreprise ; null si le NIF est vide. Doit rester identique dans tools/KeyGen.java. */
    fun companyCodeFor(nif: String): String? {
        val n = normalizeNif(nif)
        return if (n.isEmpty()) null else shortCode("MadaGestion-company-v1|$n")
    }

    /** Code court et stable de l'ordinateur, à communiquer pour obtenir une clé : XXXX-XXXX-XXXX-XXXX. */
    fun machineCodeFor(rawMachineId: String): String = shortCode("MadaGestion-machine-v1|$rawMachineId")

    fun codeBytes(code: String): ByteArray? =
        base32Decode(normalize(code))?.takeIf { it.size >= MACHINE_SIZE }?.copyOf(MACHINE_SIZE)

    // ---------- Charge utile ----------

    fun encodePayload(plan: Int, expires: LocalDate?, issued: LocalDate, bindType: BindType, bindCode: String?): ByteArray {
        val p = ByteArray(PAYLOAD_SIZE)
        p[0] = VERSION.toByte()
        require(plan in 0..15) { "Formule hors limites" }
        p[1] = ((bindType.id shl 4) or plan).toByte()
        val exp = if (expires == null) 0 else ChronoUnit.DAYS.between(EPOCH, expires).toInt()
        require(exp in 0..0xFFFF) { "Date d'expiration hors limites" }
        p[2] = (exp shr 8).toByte(); p[3] = exp.toByte()
        val iss = ChronoUnit.DAYS.between(EPOCH, issued).toInt()
        require(iss in 0..0xFFFF) { "Date d'émission hors limites" }
        p[4] = (iss shr 8).toByte(); p[5] = iss.toByte()
        require((bindType == BindType.ANY) == (bindCode == null)) { "Code de liaison incohérent" }
        if (bindCode != null) {
            val m = requireNotNull(codeBytes(bindCode)) { "Code de liaison invalide" }
            m.copyInto(p, 6)
        }
        return p
    }

    private fun decodePayload(p: ByteArray): LicenseData? {
        if (p.size != PAYLOAD_SIZE || (p[0].toInt() and 0xFF) != VERSION) return null
        val exp = ((p[2].toInt() and 0xFF) shl 8) or (p[3].toInt() and 0xFF)
        val iss = ((p[4].toInt() and 0xFF) shl 8) or (p[5].toInt() and 0xFF)
        val bindType = BindType.of((p[1].toInt() and 0xFF) shr 4) ?: return null
        val bind = p.copyOfRange(6, PAYLOAD_SIZE)
        return LicenseData(
            plan = p[1].toInt() and 0x0F,
            expires = if (exp == 0) null else EPOCH.plusDays(exp.toLong()),
            issued = EPOCH.plusDays(iss.toLong()),
            bindType = bindType,
            bindCode = if (bindType == BindType.ANY) null else group(base32Encode(bind), 4)
        )
    }

    /** Message réellement signé : préfixe de domaine + charge utile. */
    fun signedMessage(payload: ByteArray): ByteArray = DOMAIN + payload

    /** Texte de la clé à remettre au client (charge utile + signature, groupes de 8). */
    fun format(payload: ByteArray, signature: ByteArray): String =
        group(base32Encode(payload + signature), 8)

    // ---------- Vérification ----------

    /** Lit la clé publique (format X.509 en Base64) ; null si elle est absente ou illisible. */
    fun publicKeyFromBase64(b64: String): PublicKey? {
        val text = b64.filter { !it.isWhitespace() }
        if (text.isEmpty()) return null
        return runCatching {
            KeyFactory.getInstance("Ed25519").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(text)))
        }.getOrNull()
    }

    fun parse(keyText: String, publicKey: PublicKey): LicenseParse {
        val raw = base32Decode(normalize(keyText))
        if (raw == null || raw.size != PAYLOAD_SIZE + SIGNATURE_SIZE) {
            return LicenseParse.Bad("Clé incomplète ou mal recopiée. Collez la clé en entier, telle que reçue.")
        }
        val payload = raw.copyOfRange(0, PAYLOAD_SIZE)
        val signature = raw.copyOfRange(PAYLOAD_SIZE, raw.size)
        val valid = runCatching {
            Signature.getInstance("Ed25519").run {
                initVerify(publicKey)
                update(signedMessage(payload))
                verify(signature)
            }
        }.getOrDefault(false)
        if (!valid) return LicenseParse.Bad("Clé non reconnue : vérifiez qu'elle est recopiée sans erreur.")
        val data = decodePayload(payload) ?: return LicenseParse.Bad("Cette clé vient d'une version incompatible du logiciel.")
        return LicenseParse.Ok(data)
    }
}
